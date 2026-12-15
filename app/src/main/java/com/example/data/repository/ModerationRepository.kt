package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.NotificationItem
import com.example.data.model.Post
import com.example.data.model.SafetyReport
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

class ModerationRepository(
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

    fun observeNotifications(userId: String): Flow<List<NotificationItem>> =
        db.collection("users").document(userId)
            .collection("notifications")
            .snapshots()
            .map { snap ->
                snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    suspend fun markNotificationRead(userId: String, notificationId: String): Result<Unit> {
        val path = "users/$userId/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Invalid user" }
            db.document(path).update("read", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(userId: String, unreadIds: List<String>): Result<Unit> {
        if (unreadIds.isEmpty()) return Result.success(Unit)
        val path = "users/$userId/notifications"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Invalid user" }
            val batch = db.batch()
            unreadIds.take(400).forEach { id ->
                batch.update(
                    db.collection("users").document(uid).collection("notifications").document(id),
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

    suspend fun submitReport(
        reporter: UserProfile,
        targetType: String,
        targetId: String,
        targetOwnerId: String,
        reason: String,
        details: String
    ): Result<Unit> {
        val ref = db.collection("reports").document()
        return try {
            val uid = requireUserId()
            check(uid == reporter.userId) { "Invalid reporter" }
            require(targetType in listOf("post", "comment", "user")) { "Invalid report target" }
            val cleanReason = reason.trim().take(100)
            require(cleanReason.isNotEmpty()) { "Reason is required" }

            ref.set(
                mapOf(
                    "reporterId" to uid,
                    "reporterName" to reporter.fullName.take(60).ifBlank { "Member" },
                    "targetType" to targetType,
                    "targetId" to targetId.take(128),
                    "targetOwnerId" to targetOwnerId.take(128),
                    "reason" to cleanReason,
                    "details" to details.trim().take(1000),
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    // --- Admin-Only Queries & Moderation Actions (protected by firestore.rules isAdmin()) ---

    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeAllPostsForAdmin(): Flow<List<Post>> =
        db.collection("posts")
            .snapshots()
            .map { snap ->
                snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    fun observeAllReportsForAdmin(): Flow<List<SafetyReport>> =
        db.collection("reports")
            .snapshots()
            .map { snap ->
                snap.toObjects(SafetyReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    suspend fun adminUpdateUserStatus(targetUserId: String, newStatus: String): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            require(newStatus in listOf("active", "suspended", "banned")) { "Invalid account status" }
            db.document(path).update(
                mapOf(
                    "accountStatus" to newStatus,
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

    suspend fun adminUpdatePostStatus(postId: String, newStatus: String): Result<Unit> {
        val path = "posts/$postId"
        return try {
            requireUserId()
            require(newStatus in listOf("active", "removed")) { "Invalid post status" }
            db.document(path).update(
                mapOf(
                    "status" to newStatus,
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

    suspend fun adminResolveReport(reportId: String, adminUid: String, newStatus: String): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            val uid = requireUserId()
            check(uid == adminUid) { "Invalid admin ID" }
            require(newStatus in listOf("resolved", "dismissed")) { "Invalid report status" }
            db.document(path).update(
                mapOf(
                    "status" to newStatus,
                    "reviewedBy" to uid,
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
}
