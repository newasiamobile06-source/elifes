package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BlockedUser
import com.example.data.model.ChatMessage
import com.example.data.model.Comment
import com.example.data.model.Conversation
import com.example.data.model.FollowEdge
import com.example.data.model.FriendEdge
import com.example.data.model.FriendRequest
import com.example.data.model.NotificationItem
import com.example.data.model.Post
import com.example.data.model.PostMediaType
import com.example.data.model.PostVisibility
import com.example.data.model.UiState
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.data.remote.friendlyFirestoreMessage
import com.example.data.repository.FeedRepository
import com.example.data.repository.MessagingRepository
import com.example.data.repository.ModerationRepository
import com.example.data.repository.SocialGraphRepository
import com.example.data.repository.UserRepository
import com.example.util.MediaUtils
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SocialViewModel(
    private val userRepo: UserRepository,
    private val socialRepo: SocialGraphRepository,
    private val feedRepo: FeedRepository,
    private val messagingRepo: MessagingRepository,
    private val moderationRepo: ModerationRepository,
    val currentUserId: String,
    private val firebaseUser: FirebaseUser
) : ViewModel() {

    private val _statusMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val statusMessages = _statusMessages.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _selectedPostIdForComments = MutableStateFlow<String?>(null)
    val selectedPostIdForComments: StateFlow<String?> = _selectedPostIdForComments.asStateFlow()

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _viewingUserId = MutableStateFlow<String?>(null)

    private val _mutualFriendCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val mutualFriendCounts: StateFlow<Map<String, Int>> = _mutualFriendCounts.asStateFlow()

    init {
        viewModelScope.launch {
            val initResult = userRepo.ensureUserInitialized(firebaseUser)
            if (initResult.isFailure) {
                val err = initResult.exceptionOrNull()
                if (err != null) {
                    _statusMessages.tryEmit(friendlyFirestoreMessage(err, "Failed to initialize profile"))
                }
            }
        }
        viewModelScope.launch {
            _activeConversationId.flatMapLatest { convId ->
                if (convId.isNullOrBlank()) {
                    flowOf(Unit)
                } else {
                    combine(conversations, activeMessages) { convState, msgState ->
                        val conv = (convState as? UiState.Success)?.data?.firstOrNull { it.id == convId }
                        if (conv != null && currentUserId in conv.unreadBy) {
                            messagingRepo.markConversationRead(convId, currentUserId, conv.unreadBy)
                        }
                        val unreadMsgIds = (msgState as? UiState.Success)?.data
                            ?.filter { !it.read && it.senderId != currentUserId }
                            ?.map { it.id }
                            .orEmpty()
                        if (unreadMsgIds.isNotEmpty()) {
                            messagingRepo.markMessagesAsRead(convId, currentUserId, unreadMsgIds)
                        }
                    }
                }
            }.collect {}
        }
    }

    val currentProfile: StateFlow<UiState<UserProfile?>> =
        userRepo.observeProfile(currentUserId)
            .toUiState("Failed to load profile")

    val privateInfo: StateFlow<UserPrivateInfo?> =
        userRepo.observePrivateInfo(currentUserId)
            .catch { error ->
                if (error is CancellationException && unwrapFirestore(error) == null) throw error
                emit(null)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val isAdmin: StateFlow<Boolean> =
        userRepo.observeIsAdmin(
            userId = currentUserId,
            email = firebaseUser.email,
            emailVerified = firebaseUser.isEmailVerified
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val activeUsers: StateFlow<UiState<List<UserProfile>>> =
        userRepo.observeActiveUsers()
            .toUiState("Failed to load members")

    val blockedUsers: StateFlow<List<BlockedUser>> =
        userRepo.observeBlockedUsers(currentUserId)
            .catch { error ->
                if (error is CancellationException && unwrapFirestore(error) == null) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val friendRequests: StateFlow<List<FriendRequest>> =
        socialRepo.observeFriendRequests(currentUserId)
            .catch { error ->
                if (error is CancellationException && unwrapFirestore(error) == null) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val followingEdges: StateFlow<List<FollowEdge>> =
        socialRepo.observeFollowing(currentUserId)
            .catch { error ->
                if (error is CancellationException && unwrapFirestore(error) == null) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val viewingUserFriends: StateFlow<List<FriendEdge>> =
        _viewingUserId.flatMapLatest { targetUid ->
            if (targetUid.isNullOrBlank() || targetUid == currentUserId) flowOf(emptyList())
            else socialRepo.observeUserFriends(targetUid)
                .catch { error ->
                    if (error is CancellationException && unwrapFirestore(error) == null) throw error
                    emit(emptyList())
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val rawFeedPosts: StateFlow<UiState<List<Post>>> =
        feedRepo.observeActivePosts()
            .toUiState("Failed to load feed")

    val feedPosts: StateFlow<UiState<List<Post>>> = combine(
        rawFeedPosts,
        blockedUsers,
        friendRequests,
        activeUsers
    ) { postsState, blocked, requests, usersState ->
        when (postsState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> postsState
            is UiState.Success -> {
                val blockedIds = blocked.map { it.blockedUserId }.toSet()
                val friendIds = requests.filter { it.status == "accepted" }
                    .map { if (it.fromUserId == currentUserId) it.toUserId else it.fromUserId }
                    .toSet()
                val privateOwnerIds = (usersState as? UiState.Success)?.data
                    ?.filter { it.privateAccount }
                    ?.map { it.userId }
                    ?.toSet() ?: emptySet()

                val visible = postsState.data.filter { post ->
                    if (post.authorId in blockedIds) return@filter false
                    if (post.authorId == currentUserId) return@filter true
                    val isFriend = post.authorId in friendIds
                    if (post.visibility == PostVisibility.FRIENDS.raw && !isFriend) return@filter false
                    if (post.authorId in privateOwnerIds && !isFriend) return@filter false
                    true
                }
                UiState.Success(visible)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val reelsPosts: StateFlow<List<Post>> = feedPosts.map { state ->
        (state as? UiState.Success)?.data
            ?.filter { it.mediaType == PostMediaType.REEL.raw || it.mediaType == PostMediaType.VIDEO.raw }
            ?: emptyList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val conversations: StateFlow<UiState<List<Conversation>>> =
        messagingRepo.observeConversations(currentUserId)
            .toUiState("Failed to load conversations")

    val unreadMessagesCount: StateFlow<Int> = conversations.map { state ->
        (state as? UiState.Success)?.data?.count { currentUserId in it.unreadBy } ?: 0
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val activeMessages: StateFlow<UiState<List<ChatMessage>>> =
        _activeConversationId.flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else messagingRepo.observeMessages(convId, currentUserId).toUiStateFlow("Failed to load messages")
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val activeComments: StateFlow<UiState<List<Comment>>> =
        _selectedPostIdForComments.flatMapLatest { postId ->
            if (postId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else feedRepo.observeComments(postId).toUiStateFlow("Failed to load comments")
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val notifications: StateFlow<UiState<List<NotificationItem>>> =
        moderationRepo.observeNotifications(currentUserId)
            .toUiState("Failed to load notifications")

    val unreadNotificationsCount: StateFlow<Int> = notifications.map { state ->
        (state as? UiState.Success)?.data?.count { !it.read } ?: 0
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val trendingHashtags: StateFlow<List<Pair<String, Int>>> = feedPosts.map { state ->
        val posts = (state as? UiState.Success)?.data ?: emptyList()
        posts.flatMap { it.hashtags }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(10)
            .map { it.key to it.value }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun observeLikeState(postId: String): Flow<Boolean> =
        feedRepo.observeUserLikeForPost(postId, currentUserId)
            .catch { error ->
                if (error is CancellationException && unwrapFirestore(error) == null) throw error
                emit(false)
            }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setViewingUserId(userId: String?) {
        _viewingUserId.value = userId
    }

    fun refreshMutualFriendCounts(candidateUserIds: List<String>, myFriendIds: Set<String>) {
        if (myFriendIds.isEmpty() || candidateUserIds.isEmpty()) {
            _mutualFriendCounts.value = emptyMap()
            return
        }
        viewModelScope.launch {
            val usersMap = ((activeUsers.value as? UiState.Success)?.data ?: emptyList())
                .associateBy { it.userId }
            val accepted = friendRequests.value.filter { it.status == "accepted" }
            socialRepo.backfillMyFriendEdges(currentUserId, accepted, usersMap)

            val counts = mutableMapOf<String, Int>()
            candidateUserIds.filter { it != currentUserId }.take(30).forEach { uid ->
                val theirFriends = socialRepo.fetchUserFriendIds(uid)
                val mutual = myFriendIds.intersect(theirFriends).size
                if (mutual > 0) {
                    counts[uid] = mutual
                }
            }
            _mutualFriendCounts.value = counts
        }
    }

    fun emitStatusMessage(message: String) {
        _statusMessages.tryEmit(message)
    }

    fun openComments(postId: String?) {
        _selectedPostIdForComments.value = postId
    }

    fun openConversation(conversationId: String?) {
        _activeConversationId.value = conversationId
        if (!conversationId.isNullOrBlank()) {
            val conv = (conversations.value as? UiState.Success)?.data?.firstOrNull { it.id == conversationId }
            if (conv != null && currentUserId in conv.unreadBy) {
                viewModelScope.launch {
                    messagingRepo.markConversationRead(conversationId, currentUserId, conv.unreadBy)
                }
            }
        }
    }

    fun startOrOpenChatWith(targetUser: UserProfile, onOpened: (String) -> Unit) {
        val convId = messagingRepo.conversationIdFor(currentUserId, targetUser.userId)
        openConversation(convId)
        onOpened(convId)
    }

    private fun currentProfileOrNotify(): UserProfile? {
        val profile = (currentProfile.value as? UiState.Success)?.data
        if (profile == null) {
            _statusMessages.tryEmit("Profile is still loading, please try again.")
            return null
        }
        if (profile.isSuspendedOrBanned) {
            _statusMessages.tryEmit("Your account is currently ${profile.accountStatus}. Actions are restricted.")
            return null
        }
        return profile
    }

    fun createPost(
        content: String,
        mediaUrl: String?,
        mediaType: PostMediaType,
        visibility: PostVisibility,
        onComplete: () -> Unit = {}
    ) {
        val author = currentProfileOrNotify() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = feedRepo.createPost(author, content, mediaUrl, mediaType, visibility)
            _isBusy.value = false
            res.onSuccess {
                _statusMessages.tryEmit(if (mediaType == PostMediaType.REEL) "Reel published!" else "Post shared!")
                onComplete()
            }.onFailure { err ->
                _statusMessages.tryEmit(friendlyFirestoreMessage(err, "Could not publish post"))
            }
        }
    }

    fun sharePost(original: Post, commentary: String) {
        val author = currentProfileOrNotify() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = feedRepo.createPost(
                author = author,
                content = commentary.ifBlank { "Shared a post from ${original.authorName}" },
                mediaUrl = original.mediaUrl.takeIf { it.isNotBlank() },
                mediaType = original.resolvedMediaType,
                visibility = PostVisibility.PUBLIC,
                sharedPost = original
            )
            _isBusy.value = false
            res.onSuccess {
                _statusMessages.tryEmit("Shared to your feed")
            }.onFailure { err ->
                _statusMessages.tryEmit(friendlyFirestoreMessage(err, "Failed to share post"))
            }
        }
    }

    fun editPost(
        postId: String,
        content: String,
        mediaUrl: String?,
        mediaType: PostMediaType,
        visibility: PostVisibility,
        onComplete: () -> Unit = {}
    ) {
        currentProfileOrNotify() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = feedRepo.editPost(postId, content, mediaUrl, mediaType, visibility)
            _isBusy.value = false
            res.onSuccess {
                _statusMessages.tryEmit("Post updated")
                onComplete()
            }.onFailure { err ->
                _statusMessages.tryEmit(friendlyFirestoreMessage(err, "Failed to update post"))
            }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            val res = feedRepo.deletePost(postId)
            res.onSuccess { _statusMessages.tryEmit("Post deleted") }
                .onFailure { _statusMessages.tryEmit(friendlyFirestoreMessage(it, "Failed to delete post")) }
        }
    }

    fun toggleLike(post: Post, currentlyLiked: Boolean) {
        val actor = currentProfileOrNotify() ?: return
        viewModelScope.launch {
            feedRepo.toggleLike(post, actor, currentlyLiked)
                .onFailure { _statusMessages.tryEmit(friendlyFirestoreMessage(it, "Could not update like")) }
        }
    }

    fun addComment(post: Post, content: String, replyTo: Comment? = null, onComplete: () -> Unit = {}) {
        val author = currentProfileOrNotify() ?: return
        viewModelScope.launch {
            val res = feedRepo.addComment(post, author, content, replyTo)
            res.onSuccess { onComplete() }
                .onFailure { _statusMessages.tryEmit(friendlyFirestoreMessage(it, "Could not post comment")) }
        }
    }

    fun deleteComment(postId: String, commentId: String) {
        viewModelScope.launch {
            feedRepo.deleteComment(postId, commentId)
                .onFailure { _statusMessages.tryEmit(friendlyFirestoreMessage(it, "Could not delete comment")) }
        }
    }

    fun sendFriendRequest(targetUser: UserProfile) {
        val me = currentProfileOrNotify() ?: return
        viewModelScope.launch {
            socialRepo.sendFriendRequest(me, targetUser)
                .onSuccess { _statusMessages.tryEmit("Friend request sent to ${targetUser.fullName}") }
                .onFailure { _statusMessages.tryEmit(friendlyFirestoreMessage(it, "Failed to send request")) }
        }
    }

    fun acceptFriendRequest(request: FriendRequest) {
        val me = currentProfileOrNotify() ?: return
        viewModelScope.launch {
            socialRepo.acceptFriendRequest(request, me)
                .onSuccess { _statusMessages.tryEmit("You and ${request.fromName} are now friends!") }
                .onFailure { _statusMessages.tryEmit(friendlyFirestoreMessage(it, "Failed to accept request")) }
        }
    }

    fun declineOrRemoveFriend(request: FriendRequest) {
        viewModelScope.launch {
            socialRepo.declineOrRemoveFriend(request)
                .onSuccess { _statusMessages.tryEmit("Updated friend connection") }
                .onFailure { _statusMessages.tryEmit(friendlyFirestoreMessage(it, "Failed to update connection")) }
        }
    }

    fun toggleFollow(target: UserProfile, currentlyFollowing: Boolean) {
        val me = currentProfileOrNotify() ?: return
        viewModelScope.launch {
            socialRepo.toggleFollow(me, target, currentlyFollowing)
                .onFailure { _statusMessages.tryEmit(friendlyFirestoreMessage(it, "Failed to update follow")) }
        }
    }

    fun sendMessage(
        recipient: UserProfile,
        text: String,
        imageUrl: String? = null,
        onSent: (String) -> Unit = {}
    ) {
        val me = currentProfileOrNotify() ?: return
        viewModelScope.launch {
            val res = messagingRepo.sendMessage(me, recipient, text, imageUrl)
            res.onSuccess { convId ->
                _activeConversationId.value = convId
                onSent(convId)
            }.onFailure {
                _statusMessages.tryEmit(friendlyFirestoreMessage(it, "Failed to send message"))
            }
        }
    }

    fun updateProfile(
        fullName: String,
        username: String,
        bio: String,
        location: String,
        avatarUrl: String,
        coverUrl: String,
        privateAccount: Boolean,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = userRepo.updateProfile(
                currentUserId, fullName, username, bio, location, avatarUrl, coverUrl, privateAccount
            )
            _isBusy.value = false
            res.onSuccess {
                _statusMessages.tryEmit("Profile saved")
                onComplete()
            }.onFailure {
                _statusMessages.tryEmit(friendlyFirestoreMessage(it, "Could not update profile"))
            }
        }
    }

    fun updatePrivacyAndTheme(
        darkModeEnabled: Boolean,
        allowFriendRequests: Boolean,
        showActivityStatus: Boolean
    ) {
        viewModelScope.launch {
            userRepo.updatePrivateSettings(
                currentUserId, darkModeEnabled, allowFriendRequests, showActivityStatus
            ).onFailure {
                _statusMessages.tryEmit(friendlyFirestoreMessage(it, "Failed to update settings"))
            }
        }
    }

    fun blockUser(target: UserProfile) {
        viewModelScope.launch {
            userRepo.blockUser(currentUserId, target)
                .onSuccess { _statusMessages.tryEmit("Blocked ${target.fullName}") }
                .onFailure { _statusMessages.tryEmit(friendlyFirestoreMessage(it, "Failed to block user")) }
        }
    }

    fun unblockUser(blockedUserId: String) {
        viewModelScope.launch {
            userRepo.unblockUser(currentUserId, blockedUserId)
                .onSuccess { _statusMessages.tryEmit("User unblocked") }
                .onFailure { _statusMessages.tryEmit(friendlyFirestoreMessage(it, "Failed to unblock user")) }
        }
    }

    fun submitReport(
        targetType: String,
        targetId: String,
        targetOwnerId: String,
        reason: String,
        details: String
    ) {
        val me = (currentProfile.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            moderationRepo.submitReport(me, targetType, targetId, targetOwnerId, reason, details)
                .onSuccess { _statusMessages.tryEmit("Report submitted for admin review") }
                .onFailure { _statusMessages.tryEmit(friendlyFirestoreMessage(it, "Failed to submit report")) }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            moderationRepo.markNotificationRead(currentUserId, notificationId)
        }
    }

    fun markAllNotificationsRead() {
        val unreadIds = (notifications.value as? UiState.Success)?.data
            ?.filter { !it.read }
            ?.map { it.id }
            ?: emptyList()
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            moderationRepo.markAllNotificationsRead(currentUserId, unreadIds)
                .onSuccess { _statusMessages.tryEmit("All notifications marked as read") }
        }
    }

    suspend fun compressPickedImage(context: Context, uri: Uri): String? {
        val result = MediaUtils.compressImageUriToDataUri(context, uri)
        result.onFailure {
            _statusMessages.tryEmit("Could not process image: ${it.localizedMessage ?: "error"}")
        }
        return result.getOrNull()
    }

    private fun unwrapFirestore(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private fun <T> Flow<T>.toUiStateFlow(fallbackMessage: String): Flow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestore(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, fallbackMessage, root)
                emit(UiState.Error(friendlyFirestoreMessage(root, fallbackMessage)))
            }

    private fun <T> Flow<T>.toUiState(fallbackMessage: String): StateFlow<UiState<T>> =
        toUiStateFlow(fallbackMessage).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    companion object {
        private const val TAG = "SocialVM"
    }
}
