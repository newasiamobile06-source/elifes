package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.BlockedUser
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UserRepository(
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

    suspend fun ensureUserInitialized(firebaseUser: FirebaseUser): Result<Unit> {
        val uid = firebaseUser.uid
        val userRef = db.collection("users").document(uid)
        val privateRef = userRef.collection("private").document("account")
        return try {
            val existing = userRef.get().await()
            if (!existing.exists()) {
                val rawName = firebaseUser.displayName?.trim().takeIf { !it.isNullOrBlank() } ?: "Elifes Member"
                val safeFullName = rawName.take(60)
                val baseHandle = rawName.lowercase()
                    .replace(Regex("[^a-z0-9_]"), "")
                    .ifBlank { "elifes" }
                    .take(20)
                val suffix = uid.take(6).lowercase()
                val username = "${baseHandle}_$suffix".take(30).padEnd(3, '0')
                val avatarUrl = firebaseUser.photoUrl?.toString()?.take(190_000).orEmpty()

                val profilePayload = mapOf(
                    "userId" to uid,
                    "username" to username,
                    "fullName" to safeFullName,
                    "bio" to "Exploring Elifes",
                    "location" to "",
                    "avatarUrl" to avatarUrl,
                    "coverUrl" to "",
                    "privateAccount" to false,
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "friendsCount" to 0L,
                    "accountStatus" to "active",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(profilePayload).await()
            }

            val privateSnap = privateRef.get().await()
            if (!privateSnap.exists()) {
                val privatePayload = mapOf(
                    "userId" to uid,
                    "email" to (firebaseUser.email ?: ""),
                    "darkModeEnabled" to false,
                    "allowFriendRequests" to true,
                    "showActivityStatus" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                privateRef.set(privatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userRef.path)
            Result.failure(e)
        }
    }

    fun observeProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observePrivateInfo(userId: String): Flow<UserPrivateInfo?> =
        db.collection("users").document(userId)
            .collection("private").document("account")
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(UserPrivateInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeActiveUsers(): Flow<List<UserProfile>> =
        db.collection("users")
            .whereEqualTo("accountStatus", "active")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeBlockedUsers(userId: String): Flow<List<BlockedUser>> =
        db.collection("users").document(userId)
            .collection("blocked")
            .snapshots()
            .map { snap ->
                snap.toObjects(BlockedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeIsAdmin(userId: String, email: String?, emailVerified: Boolean): Flow<Boolean> {
        val isBootstrapped = email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) && emailVerified
        if (isBootstrapped) {
            return flow { emit(true) }
        }
        return db.collection("admins").document(userId)
            .snapshots()
            .map { it.exists() }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(false)
            }
    }

    suspend fun updateProfile(
        userId: String,
        fullName: String,
        username: String,
        bio: String,
        location: String,
        avatarUrl: String,
        coverUrl: String,
        privateAccount: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cannot edit another user's profile" }
            val cleanName = fullName.trim()
            val cleanUsername = username.trim().lowercase().replace(Regex("[^a-z0-9_.]"), "_")
            require(cleanName.length in 1..60) { "Full name must be 1 to 60 characters" }
            require(cleanUsername.length in 3..30) { "Username must be 3 to 30 characters" }
            require(bio.length <= 240) { "Bio must be 240 characters or less" }
            require(location.length <= 80) { "Location must be 80 characters or less" }
            require(avatarUrl.length <= 200_000) { "Avatar image is too large" }
            require(coverUrl.length <= 200_000) { "Cover image is too large" }

            db.collection("users").document(uid).update(
                mapOf(
                    "fullName" to cleanName,
                    "username" to cleanUsername,
                    "bio" to bio.trim(),
                    "location" to location.trim(),
                    "avatarUrl" to avatarUrl.trim(),
                    "coverUrl" to coverUrl.trim(),
                    "privateAccount" to privateAccount,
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

    suspend fun updatePrivateSettings(
        userId: String,
        darkModeEnabled: Boolean,
        allowFriendRequests: Boolean,
        showActivityStatus: Boolean
    ): Result<Unit> {
        val path = "users/$userId/private/account"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cannot edit another user's private settings" }
            db.document(path).update(
                mapOf(
                    "darkModeEnabled" to darkModeEnabled,
                    "allowFriendRequests" to allowFriendRequests,
                    "showActivityStatus" to showActivityStatus,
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

    suspend fun blockUser(blockerId: String, targetUser: UserProfile): Result<Unit> {
        val path = "users/$blockerId/blocked/${targetUser.userId}"
        return try {
            val uid = requireUserId()
            check(uid == blockerId) { "Invalid blocker ID" }
            require(uid != targetUser.userId) { "You cannot block yourself" }
            db.document(path).set(
                mapOf(
                    "blockerId" to uid,
                    "blockedUserId" to targetUser.userId,
                    "blockedName" to targetUser.fullName.take(60).ifBlank { "User" },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(blockerId: String, blockedUserId: String): Result<Unit> {
        val path = "users/$blockerId/blocked/$blockedUserId"
        return try {
            val uid = requireUserId()
            check(uid == blockerId) { "Invalid blocker ID" }
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "newasiamobile06@gmail.com"
    }
}
