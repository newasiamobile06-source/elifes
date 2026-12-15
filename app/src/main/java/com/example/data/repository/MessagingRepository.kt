package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.UserProfile
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MessagingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun conversationIdFor(uidA: String, uidB: String): String {
        val sorted = listOf(uidA, uidB).sorted()
        return "${sorted[0]}_${sorted[1]}"
    }

    fun observeConversations(userId: String): Flow<List<Conversation>> =
        db.collection("conversations")
            .whereArrayContains("participantIds", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }

    fun observeMessages(conversationId: String, userId: String): Flow<List<ChatMessage>> =
        db.collection("conversations").document(conversationId)
            .collection("messages")
            .whereArrayContains("participantIds", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }

    suspend fun sendMessage(
        sender: UserProfile,
        recipient: UserProfile,
        text: String,
        imageUrl: String? = null
    ): Result<String> {
        val convId = conversationIdFor(sender.userId, recipient.userId)
        val convRef = db.collection("conversations").document(convId)
        return try {
            val uid = requireUserId()
            check(uid == sender.userId) { "Invalid sender" }
            require(sender.userId != recipient.userId) { "Cannot message yourself" }
            val cleanText = text.trim()
            val cleanImage = imageUrl?.trim()?.takeIf { it.isNotEmpty() }
            require(cleanText.length <= 2000 && (cleanText.isNotEmpty() || cleanImage != null)) {
                "Message must contain text or an image"
            }
            if (cleanImage != null) {
                require(cleanImage.length <= 200_000) { "Image payload is too large" }
            }

            val previewSummary = when {
                cleanText.isNotEmpty() && cleanImage != null -> "Photo · ${cleanText.take(900)}"
                cleanImage != null -> "Sent a photo"
                else -> cleanText.take(1000)
            }

            val participants = listOf(sender.userId, recipient.userId).sorted()
            val namesMap = mapOf(
                sender.userId to sender.fullName.take(60).ifBlank { "Member" },
                recipient.userId to recipient.fullName.take(60).ifBlank { "Member" }
            )
            val avatarsMap = mapOf(
                sender.userId to sender.avatarUrl.take(190_000),
                recipient.userId to recipient.avatarUrl.take(190_000)
            )

            val existing = convRef.get().await()
            if (!existing.exists()) {
                convRef.set(
                    mapOf(
                        "participantIds" to participants,
                        "participantNames" to namesMap,
                        "participantAvatars" to avatarsMap,
                        "lastMessage" to previewSummary,
                        "lastSenderId" to uid,
                        "unreadBy" to listOf(recipient.userId),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                convRef.update(
                    mapOf(
                        "participantNames" to namesMap,
                        "participantAvatars" to avatarsMap,
                        "lastMessage" to previewSummary,
                        "lastSenderId" to uid,
                        "unreadBy" to listOf(recipient.userId),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val msgRef = convRef.collection("messages").document()
            val msgData = mutableMapOf<String, Any>(
                "conversationId" to convId,
                "senderId" to uid,
                "senderName" to sender.fullName.take(60).ifBlank { "Member" },
                "participantIds" to participants,
                "text" to cleanText,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (cleanImage != null) {
                msgData["imageUrl"] = cleanImage
            }
            msgRef.set(msgData).await()

            db.collection("users").document(recipient.userId)
                .collection("notifications").document().set(
                    mapOf(
                        "recipientId" to recipient.userId,
                        "actorId" to uid,
                        "actorName" to sender.fullName.take(60).ifBlank { "Member" },
                        "actorAvatar" to sender.avatarUrl.take(190_000),
                        "type" to "message",
                        "targetId" to convId,
                        "previewText" to "${sender.fullName}: ${previewSummary.take(120)}",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(
        conversationId: String,
        userId: String,
        currentUnreadBy: List<String>
    ): Result<Unit> {
        if (!currentUnreadBy.contains(userId)) return Result.success(Unit)
        val path = "conversations/$conversationId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Invalid reader" }
            val updatedUnread = currentUnreadBy.filter { it != uid }
            db.collection("conversations").document(conversationId).update(
                mapOf(
                    "unreadBy" to updatedUnread,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessagesAsRead(
        conversationId: String,
        userId: String,
        unreadMessageIds: List<String>
    ): Result<Unit> {
        if (unreadMessageIds.isEmpty()) return Result.success(Unit)
        val path = "conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Invalid reader" }
            val batch = db.batch()
            unreadMessageIds.take(100).forEach { msgId ->
                batch.update(
                    db.collection("conversations").document(conversationId)
                        .collection("messages").document(msgId),
                    "read",
                    true
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
