package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.FollowEdge
import com.example.data.model.FriendEdge
import com.example.data.model.FriendRequest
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

class SocialGraphRepository(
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

    fun observeFriendRequests(userId: String): Flow<List<FriendRequest>> =
        db.collection("friend_requests")
            .whereArrayContains("participants", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeFollowing(userId: String): Flow<List<FollowEdge>> =
        db.collection("follows")
            .whereEqualTo("followerId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(FollowEdge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeUserFriends(userId: String): Flow<List<FriendEdge>> =
        db.collection("users").document(userId)
            .collection("friends")
            .snapshots()
            .map { snap ->
                snap.toObjects(FriendEdge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    suspend fun fetchUserFriendIds(userId: String): Set<String> =
        try {
            db.collection("users").document(userId)
                .collection("friends")
                .get()
                .await()
                .documents
                .mapNotNull { it.getString("friendId")?.takeIf { fid -> fid.isNotBlank() } ?: it.id }
                .toSet()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptySet()
        }

    suspend fun sendFriendRequest(fromUser: UserProfile, toUser: UserProfile): Result<Unit> {
        val pair = listOf(fromUser.userId, toUser.userId).sorted()
        val requestId = "${pair[0]}_${pair[1]}"
        val path = "friend_requests/$requestId"
        return try {
            val uid = requireUserId()
            check(uid == fromUser.userId) { "Invalid sender" }
            require(fromUser.userId != toUser.userId) { "Cannot send friend request to yourself" }

            val docRef = db.collection("friend_requests").document(requestId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val status = existing.getString("status") ?: "pending"
                val fromId = existing.getString("fromUserId") ?: ""
                if (status == "declined" && fromId == uid) {
                    docRef.update(
                        mapOf(
                            "status" to "pending",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    return Result.success(Unit)
                }
            } else {
                val payload = mapOf(
                    "fromUserId" to uid,
                    "toUserId" to toUser.userId,
                    "fromName" to fromUser.fullName.take(60).ifBlank { "Member" },
                    "fromAvatar" to fromUser.avatarUrl.take(190_000),
                    "toName" to toUser.fullName.take(60).ifBlank { "Member" },
                    "toAvatar" to toUser.avatarUrl.take(190_000),
                    "participants" to listOf(uid, toUser.userId),
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }

            // Notify recipient
            val notifRef = db.collection("users").document(toUser.userId)
                .collection("notifications").document()
            notifRef.set(
                mapOf(
                    "recipientId" to toUser.userId,
                    "actorId" to uid,
                    "actorName" to fromUser.fullName.take(60).ifBlank { "Member" },
                    "actorAvatar" to fromUser.avatarUrl.take(190_000),
                    "type" to "friend_request",
                    "targetId" to uid,
                    "previewText" to "${fromUser.fullName} sent you a friend request",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptFriendRequest(request: FriendRequest, currentUser: UserProfile): Result<Unit> {
        val path = "friend_requests/${request.id}"
        return try {
            val uid = requireUserId()
            check(uid == request.toUserId) { "Only recipient can accept friend request" }

            val reqRef = db.collection("friend_requests").document(request.id)
            val fromUserRef = db.collection("users").document(request.fromUserId)
            val toUserRef = db.collection("users").document(request.toUserId)

            val acceptedNow = db.runTransaction { tx ->
                val reqSnap = tx.get(reqRef)
                if (!reqSnap.exists() || reqSnap.getString("status") != "pending") {
                    return@runTransaction false
                }
                val fromSnap = tx.get(fromUserRef)
                val toSnap = tx.get(toUserRef)

                tx.update(
                    reqRef,
                    mapOf("status" to "accepted", "updatedAt" to FieldValue.serverTimestamp())
                )
                if (fromSnap.exists()) {
                    val count = fromSnap.getLong("friendsCount") ?: 0L
                    tx.update(
                        fromUserRef,
                        mapOf("friendsCount" to count + 1L, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                if (toSnap.exists()) {
                    val count = toSnap.getLong("friendsCount") ?: 0L
                    tx.update(
                        toUserRef,
                        mapOf("friendsCount" to count + 1L, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                true
            }.await()

            if (acceptedNow) {
                runCatching {
                    val batch = db.batch()
                    batch.set(
                        db.collection("users").document(request.fromUserId)
                            .collection("friends").document(request.toUserId),
                        mapOf(
                            "userId" to request.fromUserId,
                            "friendId" to request.toUserId,
                            "friendName" to currentUser.fullName.take(60).ifBlank { request.toName.ifBlank { "Member" } },
                            "friendAvatar" to currentUser.avatarUrl.take(190_000),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.set(
                        db.collection("users").document(request.toUserId)
                            .collection("friends").document(request.fromUserId),
                        mapOf(
                            "userId" to request.toUserId,
                            "friendId" to request.fromUserId,
                            "friendName" to request.fromName.take(60).ifBlank { "Member" },
                            "friendAvatar" to request.fromAvatar.take(190_000),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.commit().await()
                }
                runCatching {
                    db.collection("users").document(request.fromUserId)
                        .collection("notifications").document().set(
                            mapOf(
                                "recipientId" to request.fromUserId,
                                "actorId" to uid,
                                "actorName" to currentUser.fullName.take(60).ifBlank { "Member" },
                                "actorAvatar" to currentUser.avatarUrl.take(190_000),
                                "type" to "friend_accept",
                                "targetId" to uid,
                                "previewText" to "${currentUser.fullName} accepted your friend request",
                                "read" to false,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun declineOrRemoveFriend(request: FriendRequest): Result<Unit> {
        val path = "friend_requests/${request.id}"
        return try {
            requireUserId()
            val reqRef = db.collection("friend_requests").document(request.id)
            val fromUserRef = db.collection("users").document(request.fromUserId)
            val toUserRef = db.collection("users").document(request.toUserId)

            db.runTransaction { tx ->
                val reqSnap = tx.get(reqRef)
                if (!reqSnap.exists()) return@runTransaction
                val wasAccepted = reqSnap.getString("status") == "accepted"
                val fromSnap = if (wasAccepted) tx.get(fromUserRef) else null
                val toSnap = if (wasAccepted) tx.get(toUserRef) else null

                tx.delete(reqRef)
                if (wasAccepted) {
                    if (fromSnap != null && fromSnap.exists()) {
                        val count = fromSnap.getLong("friendsCount") ?: 0L
                        tx.update(
                            fromUserRef,
                            mapOf("friendsCount" to maxOf(0L, count - 1L), "updatedAt" to FieldValue.serverTimestamp())
                        )
                    }
                    if (toSnap != null && toSnap.exists()) {
                        val count = toSnap.getLong("friendsCount") ?: 0L
                        tx.update(
                            toUserRef,
                            mapOf("friendsCount" to maxOf(0L, count - 1L), "updatedAt" to FieldValue.serverTimestamp())
                        )
                    }
                }
            }.await()
            runCatching {
                val batch = db.batch()
                batch.delete(
                    db.collection("users").document(request.fromUserId)
                        .collection("friends").document(request.toUserId)
                )
                batch.delete(
                    db.collection("users").document(request.toUserId)
                        .collection("friends").document(request.fromUserId)
                )
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(
        follower: UserProfile,
        target: UserProfile,
        currentlyFollowing: Boolean
    ): Result<Unit> {
        val followId = "${follower.userId}_${target.userId}"
        val path = "follows/$followId"
        return try {
            val uid = requireUserId()
            check(uid == follower.userId) { "Invalid follower" }
            require(follower.userId != target.userId) { "Cannot follow yourself" }

            val followRef = db.collection("follows").document(followId)
            val followerRef = db.collection("users").document(uid)
            val targetRef = db.collection("users").document(target.userId)

            val didFollow = db.runTransaction { tx ->
                val followSnap = tx.get(followRef)
                val followerSnap = tx.get(followerRef)
                val targetSnap = tx.get(targetRef)

                if (followSnap.exists()) {
                    tx.delete(followRef)
                    if (followerSnap.exists()) {
                        val count = followerSnap.getLong("followingCount") ?: 0L
                        tx.update(
                            followerRef,
                            mapOf("followingCount" to maxOf(0L, count - 1L), "updatedAt" to FieldValue.serverTimestamp())
                        )
                    }
                    if (targetSnap.exists()) {
                        val count = targetSnap.getLong("followersCount") ?: 0L
                        tx.update(
                            targetRef,
                            mapOf("followersCount" to maxOf(0L, count - 1L), "updatedAt" to FieldValue.serverTimestamp())
                        )
                    }
                    false
                } else {
                    tx.set(
                        followRef,
                        mapOf(
                            "followerId" to uid,
                            "targetId" to target.userId,
                            "participants" to listOf(uid, target.userId),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (followerSnap.exists()) {
                        val count = followerSnap.getLong("followingCount") ?: 0L
                        tx.update(
                            followerRef,
                            mapOf("followingCount" to count + 1L, "updatedAt" to FieldValue.serverTimestamp())
                        )
                    }
                    if (targetSnap.exists()) {
                        val count = targetSnap.getLong("followersCount") ?: 0L
                        tx.update(
                            targetRef,
                            mapOf("followersCount" to count + 1L, "updatedAt" to FieldValue.serverTimestamp())
                        )
                    }
                    true
                }
            }.await()

            if (didFollow) {
                runCatching {
                    db.collection("users").document(target.userId)
                        .collection("notifications").document().set(
                            mapOf(
                                "recipientId" to target.userId,
                                "actorId" to uid,
                                "actorName" to follower.fullName.take(60).ifBlank { "Member" },
                                "actorAvatar" to follower.avatarUrl.take(190_000),
                                "type" to "follow",
                                "targetId" to uid,
                                "previewText" to "${follower.fullName} started following you",
                                "read" to false,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun backfillMyFriendEdges(
        myUserId: String,
        acceptedRequests: List<FriendRequest>,
        knownUsers: Map<String, UserProfile>
    ) {
        if (acceptedRequests.isEmpty()) return
        runCatching {
            val uid = requireUserId()
            if (uid != myUserId) return
            val existingEdges = fetchUserFriendIds(uid)
            acceptedRequests.forEach { req ->
                val otherId = if (req.fromUserId == uid) req.toUserId else req.fromUserId
                if (otherId.isNotBlank() && otherId !in existingEdges) {
                    val otherUser = knownUsers[otherId]
                    val otherName = otherUser?.fullName
                        ?: if (req.fromUserId == uid) req.toName else req.fromName
                    val otherAvatar = otherUser?.avatarUrl
                        ?: if (req.fromUserId == uid) req.toAvatar else req.fromAvatar
                    db.collection("users").document(uid)
                        .collection("friends").document(otherId)
                        .set(
                            mapOf(
                                "userId" to uid,
                                "friendId" to otherId,
                                "friendName" to otherName.take(60).ifBlank { "Member" },
                                "friendAvatar" to otherAvatar.take(190_000),
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
            }
        }
    }
}
