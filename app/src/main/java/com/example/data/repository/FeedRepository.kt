package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.Comment
import com.example.data.model.Post
import com.example.data.model.PostMediaType
import com.example.data.model.PostVisibility
import com.example.data.model.UserProfile
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.util.MediaUtils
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

class FeedRepository(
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

    fun observeActivePosts(): Flow<List<Post>> =
        db.collection("posts")
            .whereEqualTo("status", "active")
            .snapshots()
            .map { snap ->
                snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    fun observeUserLikeForPost(postId: String, userId: String): Flow<Boolean> =
        db.collection("posts").document(postId)
            .collection("likes").document(userId)
            .snapshots()
            .map { it.exists() }

    fun observeComments(postId: String): Flow<List<Comment>> =
        db.collection("posts").document(postId)
            .collection("comments")
            .whereEqualTo("status", "active")
            .snapshots()
            .map { snap ->
                snap.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }

    suspend fun createPost(
        author: UserProfile,
        content: String,
        mediaUrl: String?,
        mediaType: PostMediaType,
        visibility: PostVisibility,
        sharedPost: Post? = null
    ): Result<Unit> {
        val docRef = db.collection("posts").document()
        return try {
            val uid = requireUserId()
            check(uid == author.userId) { "Invalid author" }
            val cleanContent = content.trim()
            val cleanMedia = mediaUrl?.trim()?.takeIf { it.isNotEmpty() }
            require(cleanContent.isNotEmpty() || cleanMedia != null) {
                "Post must contain text or media"
            }
            require(cleanContent.length <= 2000) { "Post content cannot exceed 2000 characters" }
            if (cleanMedia != null) {
                require(cleanMedia.length <= 200_000) { "Media URL or image payload is too large" }
            }

            val hashtags = MediaUtils.extractHashtags(cleanContent)
            val payload = mutableMapOf<String, Any>(
                "authorId" to uid,
                "authorName" to author.fullName.take(60).ifBlank { "Member" },
                "authorUsername" to author.username.take(30).ifBlank { "member" },
                "authorAvatar" to author.avatarUrl.take(190_000),
                "content" to cleanContent,
                "mediaType" to mediaType.raw,
                "hashtags" to hashtags,
                "visibility" to visibility.raw,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "sharesCount" to 0L,
                "status" to "active",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanMedia != null) {
                payload["mediaUrl"] = cleanMedia
            }
            if (sharedPost != null) {
                payload["sharedPostId"] = sharedPost.id.take(128)
                payload["sharedAuthorName"] = sharedPost.authorName.take(60)
                payload["sharedContent"] = sharedPost.content.take(500)
            }

            docRef.set(payload).await()

            if (sharedPost != null && sharedPost.id.isNotBlank()) {
                runCatching {
                    db.collection("posts").document(sharedPost.id).update(
                        mapOf(
                            "sharesCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                if (sharedPost.authorId.isNotBlank() && sharedPost.authorId != uid) {
                    runCatching {
                        db.collection("users").document(sharedPost.authorId)
                            .collection("notifications").document().set(
                                mapOf(
                                    "recipientId" to sharedPost.authorId,
                                    "actorId" to uid,
                                    "actorName" to author.fullName.take(60).ifBlank { "Member" },
                                    "actorAvatar" to author.avatarUrl.take(190_000),
                                    "type" to "system",
                                    "targetId" to sharedPost.id.take(128),
                                    "previewText" to "${author.fullName} shared your post",
                                    "read" to false,
                                    "createdAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun editPost(
        postId: String,
        content: String,
        mediaUrl: String?,
        mediaType: PostMediaType,
        visibility: PostVisibility
    ): Result<Unit> {
        val path = "posts/$postId"
        return try {
            requireUserId()
            require(postId.isNotBlank()) { "Post ID missing" }
            val cleanContent = content.trim()
            val cleanMedia = mediaUrl?.trim().orEmpty()
            require(cleanContent.isNotEmpty() || cleanMedia.isNotEmpty()) {
                "Post cannot be empty"
            }
            require(cleanContent.length <= 2000) { "Post content cannot exceed 2000 characters" }
            require(cleanMedia.length <= 200_000) { "Media payload is too large" }

            db.collection("posts").document(postId).update(
                mapOf(
                    "content" to cleanContent,
                    "mediaUrl" to cleanMedia,
                    "mediaType" to mediaType.raw,
                    "hashtags" to MediaUtils.extractHashtags(cleanContent),
                    "visibility" to visibility.raw,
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

    suspend fun deletePost(postId: String): Result<Unit> {
        val path = "posts/$postId"
        return try {
            requireUserId()
            require(postId.isNotBlank()) { "Post ID missing" }
            db.collection("posts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(post: Post, actor: UserProfile, currentlyLiked: Boolean): Result<Unit> {
        val path = "posts/${post.id}/likes/${actor.userId}"
        return try {
            val uid = requireUserId()
            check(uid == actor.userId) { "Invalid actor" }
            val postRef = db.collection("posts").document(post.id)
            val likeRef = postRef.collection("likes").document(uid)

            val didCreateLike = db.runTransaction { tx ->
                val postSnap = tx.get(postRef)
                if (!postSnap.exists()) return@runTransaction false
                val currentLikes = postSnap.getLong("likesCount") ?: 0L
                val likeSnap = tx.get(likeRef)
                if (likeSnap.exists()) {
                    tx.delete(likeRef)
                    tx.update(
                        postRef,
                        mapOf(
                            "likesCount" to maxOf(0L, currentLikes - 1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    false
                } else {
                    tx.set(
                        likeRef,
                        mapOf(
                            "userId" to uid,
                            "postId" to post.id,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        postRef,
                        mapOf(
                            "likesCount" to currentLikes + 1L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    true
                }
            }.await()

            if (didCreateLike && post.authorId != uid) {
                runCatching {
                    db.collection("users").document(post.authorId)
                        .collection("notifications").document().set(
                            mapOf(
                                "recipientId" to post.authorId,
                                "actorId" to uid,
                                "actorName" to actor.fullName.take(60).ifBlank { "Member" },
                                "actorAvatar" to actor.avatarUrl.take(190_000),
                                "type" to "like",
                                "targetId" to post.id,
                                "previewText" to "${actor.fullName} liked your post",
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

    suspend fun addComment(
        post: Post,
        author: UserProfile,
        content: String,
        replyTo: Comment? = null
    ): Result<Unit> {
        val postRef = db.collection("posts").document(post.id)
        val commentRef = postRef.collection("comments").document()
        return try {
            val uid = requireUserId()
            check(uid == author.userId) { "Invalid comment author" }
            val clean = content.trim()
            require(clean.isNotEmpty() && clean.length <= 1000) {
                "Comment must be 1 to 1000 characters"
            }

            val payload = mutableMapOf<String, Any>(
                "postId" to post.id,
                "authorId" to uid,
                "authorName" to author.fullName.take(60).ifBlank { "Member" },
                "authorAvatar" to author.avatarUrl.take(190_000),
                "content" to clean,
                "status" to "active",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (replyTo != null) {
                payload["parentCommentId"] = replyTo.id.take(128)
                payload["replyToName"] = replyTo.authorName.take(60)
            }

            val batch = db.batch()
            batch.set(commentRef, payload)
            batch.update(
                postRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            val notifyTargetId = replyTo?.authorId ?: post.authorId
            if (notifyTargetId != uid) {
                db.collection("users").document(notifyTargetId)
                    .collection("notifications").document().set(
                        mapOf(
                            "recipientId" to notifyTargetId,
                            "actorId" to uid,
                            "actorName" to author.fullName.take(60).ifBlank { "Member" },
                            "actorAvatar" to author.avatarUrl.take(190_000),
                            "type" to "comment",
                            "targetId" to post.id,
                            "previewText" to "${author.fullName}: ${clean.take(120)}",
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, commentRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(postId: String, commentId: String): Result<Unit> {
        val path = "posts/$postId/comments/$commentId"
        return try {
            requireUserId()
            val postRef = db.collection("posts").document(postId)
            val commentRef = postRef.collection("comments").document(commentId)
            db.runTransaction { tx ->
                val commentSnap = tx.get(commentRef)
                if (!commentSnap.exists()) return@runTransaction
                val postSnap = tx.get(postRef)
                tx.delete(commentRef)
                if (postSnap.exists()) {
                    val currentComments = postSnap.getLong("commentsCount") ?: 0L
                    tx.update(
                        postRef,
                        mapOf(
                            "commentsCount" to maxOf(0L, currentComments - 1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
