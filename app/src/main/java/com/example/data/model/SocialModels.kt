package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val fullName: String = "",
    val bio: String = "",
    val location: String = "",
    val avatarUrl: String = "",
    val coverUrl: String = "",
    val privateAccount: Boolean = false,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val friendsCount: Long = 0L,
    val accountStatus: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isActive: Boolean get() = accountStatus == "active"
    val isSuspendedOrBanned: Boolean get() = accountStatus == "suspended" || accountStatus == "banned"
}

@Keep
@IgnoreExtraProperties
data class UserPrivateInfo(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val darkModeEnabled: Boolean = false,
    val allowFriendRequests: Boolean = true,
    val showActivityStatus: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class PostMediaType(val raw: String) {
    TEXT("text"),
    IMAGE("image"),
    VIDEO("video"),
    REEL("reel");

    companion object {
        fun fromRaw(value: String?): PostMediaType =
            entries.firstOrNull { it.raw == value } ?: TEXT
    }
}

enum class PostVisibility(val raw: String) {
    PUBLIC("public"),
    FRIENDS("friends");

    companion object {
        fun fromRaw(value: String?): PostVisibility =
            entries.firstOrNull { it.raw == value } ?: PUBLIC
    }
}

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorAvatar: String = "",
    val content: String = "",
    val mediaUrl: String = "",
    val mediaType: String = "text",
    val hashtags: List<String> = emptyList(),
    val visibility: String = "public",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    val sharedPostId: String = "",
    val sharedAuthorName: String = "",
    val sharedContent: String = "",
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedMediaType: PostMediaType get() = PostMediaType.fromRaw(mediaType)
    val resolvedVisibility: PostVisibility get() = PostVisibility.fromRaw(visibility)
}

@Keep
@IgnoreExtraProperties
data class Comment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorAvatar: String = "",
    val parentCommentId: String = "",
    val replyToName: String = "",
    val content: String = "",
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val fromUserId: String = "",
    val toUserId: String = "",
    val fromName: String = "",
    val fromAvatar: String = "",
    val toName: String = "",
    val toAvatar: String = "",
    val participants: List<String> = emptyList(),
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendEdge(
    @DocumentId val id: String = "",
    val userId: String = "",
    val friendId: String = "",
    val friendName: String = "",
    val friendAvatar: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowEdge(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val targetId: String = "",
    val participants: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantAvatars: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastSenderId: String = "",
    val unreadBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val participantIds: List<String> = emptyList(),
    val text: String = "",
    val imageUrl: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class NotificationType(val raw: String) {
    LIKE("like"),
    COMMENT("comment"),
    FRIEND_REQUEST("friend_request"),
    FRIEND_ACCEPT("friend_accept"),
    MESSAGE("message"),
    FOLLOW("follow"),
    SYSTEM("system");

    companion object {
        fun fromRaw(value: String?): NotificationType =
            entries.firstOrNull { it.raw == value } ?: SYSTEM
    }
}

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val actorAvatar: String = "",
    val type: String = "system",
    val targetId: String = "",
    val previewText: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val resolvedType: NotificationType get() = NotificationType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val blockerId: String = "",
    val blockedUserId: String = "",
    val blockedName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SafetyReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reporterName: String = "",
    val targetType: String = "post",
    val targetId: String = "",
    val targetOwnerId: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "pending",
    val reviewedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
