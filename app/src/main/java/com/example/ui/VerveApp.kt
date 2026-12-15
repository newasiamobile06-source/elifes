package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.model.Comment
import com.example.data.model.NotificationType
import com.example.data.model.Post
import com.example.data.model.PostMediaType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.remote.signOut
import com.example.data.repository.FeedRepository
import com.example.data.repository.MessagingRepository
import com.example.data.repository.ModerationRepository
import com.example.data.repository.SocialGraphRepository
import com.example.data.repository.UserRepository
import com.example.ui.components.CommentsSheet
import com.example.ui.components.CreateOrEditPostSheet
import com.example.ui.components.ElifesBrandHeader
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ReportDialog
import com.example.ui.components.SharePostDialog
import com.example.ui.components.VerveAvatar
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ConversationsScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.FriendsAndSearchScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReelsScreen
import com.example.ui.theme.ElifesTheme
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.SocialViewModel
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore

enum class VerveTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    FEED("Feed", Icons.Filled.Home, Icons.Outlined.Home),
    REELS("Reels", Icons.Filled.PlayCircle, Icons.Outlined.PlayCircleOutline),
    DISCOVER("Discover", Icons.Filled.Explore, Icons.Outlined.Explore),
    MESSAGES("Chat", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    ALERTS("Alerts", Icons.Filled.Notifications, Icons.Outlined.Notifications),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person)
}

private data class ReportTarget(
    val type: String,
    val targetId: String,
    val ownerId: String,
    val label: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerveAuthenticatedShell(
    currentUserId: String,
    firebaseUser: FirebaseUser
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: SocialViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                SocialViewModel(
                    userRepo = UserRepository(db),
                    socialRepo = SocialGraphRepository(db),
                    feedRepo = FeedRepository(db),
                    messagingRepo = MessagingRepository(db),
                    moderationRepo = ModerationRepository(db),
                    currentUserId = currentUserId,
                    firebaseUser = firebaseUser
                )
            }
        }
    )

    val currentProfileState by viewModel.currentProfile.collectAsStateWithLifecycle()
    val privateInfo by viewModel.privateInfo.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val activeUsersState by viewModel.activeUsers.collectAsStateWithLifecycle()
    val feedState by viewModel.feedPosts.collectAsStateWithLifecycle()
    val reels by viewModel.reelsPosts.collectAsStateWithLifecycle()
    val friendRequests by viewModel.friendRequests.collectAsStateWithLifecycle()
    val followingEdges by viewModel.followingEdges.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversations.collectAsStateWithLifecycle()
    val activeMessagesState by viewModel.activeMessages.collectAsStateWithLifecycle()
    val activeCommentsState by viewModel.activeComments.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notifications.collectAsStateWithLifecycle()
    val unreadMessagesCount by viewModel.unreadMessagesCount.collectAsStateWithLifecycle()
    val unreadNotificationsCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val trendingHashtags by viewModel.trendingHashtags.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val selectedPostIdForComments by viewModel.selectedPostIdForComments.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val viewingUserFriends by viewModel.viewingUserFriends.collectAsStateWithLifecycle()
    val mutualFriendCounts by viewModel.mutualFriendCounts.collectAsStateWithLifecycle()

    val currentProfile = (currentProfileState as? UiState.Success)?.data
    val activeUsers = (activeUsersState as? UiState.Success)?.data ?: emptyList()
    val allFeedPosts = (feedState as? UiState.Success)?.data ?: emptyList()

    val darkModeEnabled = privateInfo?.darkModeEnabled ?: false

    var currentTab by remember { mutableStateOf(VerveTab.FEED) }
    var viewingUserId by remember { mutableStateOf<String?>(null) }
    var showAdminDashboard by remember { mutableStateOf(false) }

    var showCreatePostSheet by remember { mutableStateOf(false) }
    var defaultComposerType by remember { mutableStateOf(PostMediaType.TEXT) }
    var editingPost by remember { mutableStateOf<Post?>(null) }
    var shareTargetPost by remember { mutableStateOf<Post?>(null) }
    var reportTarget by remember { mutableStateOf<ReportTarget?>(null) }
    var confirmDeletePost by remember { mutableStateOf<Post?>(null) }
    var confirmBlockUser by remember { mutableStateOf<UserProfile?>(null) }
    var activeChatRecipient by remember { mutableStateOf<UserProfile?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.statusMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val friendIds = remember(friendRequests, currentUserId) {
        friendRequests.filter { it.status == "accepted" }
            .map { if (it.fromUserId == currentUserId) it.toUserId else it.fromUserId }
            .toSet()
    }
    val pendingRequestUserIds = remember(friendRequests) {
        friendRequests.filter { it.status == "pending" }
            .flatMap { it.participants }
            .toSet()
    }
    val followingUserIds = remember(followingEdges) {
        followingEdges.map { it.targetId }.toSet()
    }
    val blockedUserIds = remember(blockedUsers) {
        blockedUsers.map { it.blockedUserId }.toSet()
    }
    val visibleUsers = remember(activeUsers, blockedUserIds) {
        activeUsers.filter { it.userId !in blockedUserIds }
    }
    val visibleUsersState = remember(activeUsersState, visibleUsers) {
        when (activeUsersState) {
            is UiState.Success -> UiState.Success(visibleUsers)
            else -> activeUsersState
        }
    }

    LaunchedEffect(selectedPostIdForComments, feedState) {
        val targetId = selectedPostIdForComments
        if (targetId != null && feedState is UiState.Success && allFeedPosts.none { it.id == targetId }) {
            viewModel.openComments(null)
            viewModel.emitStatusMessage("Post is no longer available")
        }
    }

    LaunchedEffect(viewingUserId) {
        viewModel.setViewingUserId(viewingUserId)
    }

    LaunchedEffect(visibleUsers, friendIds) {
        viewModel.refreshMutualFriendCounts(visibleUsers.map { it.userId }, friendIds)
    }

    ElifesTheme(darkTheme = darkModeEnabled) {
        if (showAdminDashboard && isAdmin) {
            val adminViewModel: AdminViewModel = viewModel(
                key = "admin_$currentUserId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                        AdminViewModel(ModerationRepository(db), currentUserId)
                    }
                }
            )
            val adminUsersState by adminViewModel.allUsers.collectAsStateWithLifecycle()
            val adminPostsState by adminViewModel.allPosts.collectAsStateWithLifecycle()
            val adminReportsState by adminViewModel.allReports.collectAsStateWithLifecycle()

            LaunchedEffect(adminViewModel) {
                adminViewModel.adminMessages.collect { msg ->
                    snackbarHostState.showSnackbar(msg)
                }
            }

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { innerPadding ->
                AdminDashboardScreen(
                    usersState = adminUsersState,
                    postsState = adminPostsState,
                    reportsState = adminReportsState,
                    onUpdateUserStatus = adminViewModel::updateUserStatus,
                    onUpdatePostStatus = adminViewModel::updatePostStatus,
                    onResolveReport = adminViewModel::resolveReport,
                    onBack = { showAdminDashboard = false },
                    modifier = Modifier.padding(innerPadding)
                )
            }
        } else if (activeConversationId != null && activeChatRecipient != null) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                ChatDetailScreen(
                    currentUserId = currentUserId,
                    recipient = activeChatRecipient!!,
                    messagesState = activeMessagesState,
                    onBack = {
                        viewModel.openConversation(null)
                        activeChatRecipient = null
                    },
                    onSendMessage = { text ->
                        viewModel.sendMessage(activeChatRecipient!!, text)
                    },
                    onCompressImage = viewModel::compressPickedImage,
                    onSendMessageWithMedia = { text, img ->
                        viewModel.sendMessage(activeChatRecipient!!, text, img)
                    },
                    modifier = Modifier.padding(innerPadding)
                )
            }
        } else if (viewingUserId != null) {
            val targetProfile = visibleUsers.firstOrNull { it.userId == viewingUserId }
            val targetPosts = allFeedPosts.filter { it.authorId == viewingUserId }
            val isTargetFriend = viewingUserId in friendIds
            val isTargetFollowing = followingEdges.any { it.targetId == viewingUserId }

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                if (activeUsersState is UiState.Success && targetProfile == null) {
                    BackHandler { viewingUserId = null }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateCard(
                            title = "Profile unavailable",
                            subtitle = "This member is blocked, suspended, or no longer active.",
                            actionLabel = "Go Back",
                            onAction = { viewingUserId = null }
                        )
                    }
                } else {
                    val mutualFriends = remember(viewingUserFriends, friendIds, visibleUsers) {
                        val userMap = visibleUsers.associateBy { it.userId }
                        viewingUserFriends
                            .filter { it.friendId in friendIds }
                            .map { edge ->
                                userMap[edge.friendId] ?: UserProfile(
                                    userId = edge.friendId,
                                    fullName = edge.friendName,
                                    avatarUrl = edge.friendAvatar
                                )
                            }
                    }
                    ProfileScreen(
                        profile = targetProfile,
                        privateInfo = null,
                        isOwnProfile = viewingUserId == currentUserId,
                        isAdmin = false,
                        isFriend = isTargetFriend,
                        isFollowing = isTargetFollowing,
                        darkModeEnabled = darkModeEnabled,
                        userPosts = targetPosts,
                        blockedUsers = emptyList(),
                        observeLikeState = viewModel::observeLikeState,
                        onBack = { viewingUserId = null },
                        onCompressImage = viewModel::compressPickedImage,
                        onSaveProfile = { _, _, _, _, _, _, _ -> },
                        onUpdateSettings = { _, _, _ -> },
                        onUnblockUser = {},
                        onOpenAdminDashboard = {},
                        onSignOut = {},
                        onSendFriendRequest = viewModel::sendFriendRequest,
                        onToggleFollow = viewModel::toggleFollow,
                        onMessageUser = { user ->
                            viewingUserId = null
                            currentTab = VerveTab.MESSAGES
                            activeChatRecipient = user
                            viewModel.startOrOpenChatWith(user) {}
                        },
                        onBlockUser = { user -> confirmBlockUser = user },
                        onReportUser = { user ->
                            reportTarget = ReportTarget("user", user.userId, user.userId, user.fullName)
                        },
                        onLikePost = viewModel::toggleLike,
                        onCommentPost = { post -> viewModel.openComments(post.id) },
                        onSharePost = { post -> shareTargetPost = post },
                        onEditPost = { post -> editingPost = post },
                        onDeletePost = { post -> confirmDeletePost = post },
                        onReportPost = { post ->
                            reportTarget = ReportTarget("post", post.id, post.authorId, "Post by ${post.authorName}")
                        },
                        onHashtagClick = { tag ->
                            viewingUserId = null
                            viewModel.updateSearchQuery(tag)
                            currentTab = VerveTab.DISCOVER
                        },
                        modifier = Modifier.padding(innerPadding),
                        mutualFriends = mutualFriends,
                        onOpenMutualFriend = { uid -> viewingUserId = uid }
                    )
                }
            }
        } else {
            BackHandler(enabled = currentTab != VerveTab.FEED) {
                currentTab = VerveTab.FEED
            }
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isDesktopExpanded = maxWidth >= 960.dp
                val useRail = maxWidth in 600.dp..959.dp

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        if (currentTab != VerveTab.REELS) {
                            TopAppBar(
                                title = {
                                    ElifesBrandHeader(showTagline = isDesktopExpanded)
                                },
                                actions = {
                                    IconButton(
                                        onClick = { currentTab = VerveTab.DISCOVER },
                                        modifier = Modifier.testTag("top_search_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Search,
                                            contentDescription = "Search users, posts, and hashtags"
                                        )
                                    }
                                    if (isAdmin) {
                                        IconButton(
                                            onClick = { showAdminDashboard = true },
                                            modifier = Modifier.testTag("top_admin_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.AdminPanelSettings,
                                                contentDescription = "Admin moderation dashboard",
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.updatePrivacyAndTheme(
                                                darkModeEnabled = !darkModeEnabled,
                                                allowFriendRequests = privateInfo?.allowFriendRequests ?: true,
                                                showActivityStatus = privateInfo?.showActivityStatus ?: true
                                            )
                                        },
                                        modifier = Modifier.testTag("top_theme_toggle")
                                    ) {
                                        Icon(
                                            imageVector = if (darkModeEnabled) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                            contentDescription = "Toggle light or dark theme"
                                        )
                                    }
                                    if (currentProfile != null) {
                                        IconButton(onClick = { currentTab = VerveTab.PROFILE }) {
                                            VerveAvatar(
                                                avatarUrl = currentProfile.avatarUrl,
                                                fullName = currentProfile.fullName,
                                                size = 32.dp
                                            )
                                        }
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            )
                        }
                    },
                    bottomBar = {
                        if (!useRail && !isDesktopExpanded) {
                            NavigationBar {
                                VerveTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    val badgeCount = when (tab) {
                                        VerveTab.MESSAGES -> unreadMessagesCount
                                        VerveTab.ALERTS -> unreadNotificationsCount
                                        else -> 0
                                    }
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                        icon = {
                                            BadgedBox(
                                                badge = {
                                                    if (badgeCount > 0) {
                                                        Badge { Text("$badgeCount") }
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            }
                                        },
                                        label = { Text(tab.label) }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (isDesktopExpanded) {
                            // Desktop Left Navigation Sidebar
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .width(236.dp)
                                    .fillMaxHeight()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    VerveTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        val badgeCount = when (tab) {
                                            VerveTab.MESSAGES -> unreadMessagesCount
                                            VerveTab.ALERTS -> unreadNotificationsCount
                                            else -> 0
                                        }
                                        NavigationDrawerItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            badge = if (badgeCount > 0) {
                                                { Badge { Text("$badgeCount") } }
                                            } else null
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Button(
                                        onClick = {
                                            defaultComposerType = PostMediaType.TEXT
                                            showCreatePostSheet = true
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Create Post")
                                    }
                                    if (isAdmin) {
                                        Spacer(Modifier.height(6.dp))
                                        Button(
                                            onClick = { showAdminDashboard = true },
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Admin Panel")
                                        }
                                    }
                                }
                            }
                        } else if (useRail) {
                            NavigationRail {
                                VerveTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    val badgeCount = when (tab) {
                                        VerveTab.MESSAGES -> unreadMessagesCount
                                        VerveTab.ALERTS -> unreadNotificationsCount
                                        else -> 0
                                    }
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            BadgedBox(
                                                badge = {
                                                    if (badgeCount > 0) {
                                                        Badge { Text("$badgeCount") }
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            }
                                        },
                                        label = { Text(tab.label) }
                                    )
                                }
                            }
                        }

                        // Center Content Column
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (currentProfile?.isSuspendedOrBanned == true) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Account ${currentProfile.accountStatus}: posting, commenting, and messaging are restricted.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                            val contentModifier = if (currentTab == VerveTab.REELS) {
                                Modifier.fillMaxSize()
                            } else {
                                Modifier.widthIn(max = 740.dp).fillMaxSize()
                            }

                            when (currentTab) {
                                VerveTab.FEED -> FeedScreen(
                                    currentProfile = currentProfile,
                                    feedState = feedState,
                                    activeUsersState = visibleUsersState,
                                    friendIds = friendIds,
                                    pendingRequestUserIds = pendingRequestUserIds,
                                    observeLikeState = viewModel::observeLikeState,
                                    onCreatePostClick = { type ->
                                        defaultComposerType = type
                                        showCreatePostSheet = true
                                    },
                                    onEditPostClick = { post -> editingPost = post },
                                    onDeletePostClick = { post -> confirmDeletePost = post },
                                    onLikeClick = viewModel::toggleLike,
                                    onCommentClick = { post -> viewModel.openComments(post.id) },
                                    onShareClick = { post -> shareTargetPost = post },
                                    onReportPostClick = { post ->
                                        reportTarget = ReportTarget("post", post.id, post.authorId, "Post by ${post.authorName}")
                                    },
                                    onBlockAuthorClick = { post ->
                                        val target = activeUsers.firstOrNull { it.userId == post.authorId }
                                            ?: UserProfile(userId = post.authorId, fullName = post.authorName)
                                        confirmBlockUser = target
                                    },
                                    onHashtagClick = { tag ->
                                        viewModel.updateSearchQuery(tag)
                                        currentTab = VerveTab.DISCOVER
                                    },
                                    onOpenUserProfile = { uid ->
                                        if (uid == currentUserId) currentTab = VerveTab.PROFILE
                                        else viewingUserId = uid
                                    },
                                    onSendFriendRequest = viewModel::sendFriendRequest,
                                    modifier = contentModifier,
                                    followingUserIds = followingUserIds
                                )

                                VerveTab.REELS -> ReelsScreen(
                                    reels = reels,
                                    currentUserId = currentUserId,
                                    observeLikeState = viewModel::observeLikeState,
                                    onCreateReelClick = {
                                        defaultComposerType = PostMediaType.REEL
                                        showCreatePostSheet = true
                                    },
                                    onLikeClick = viewModel::toggleLike,
                                    onCommentClick = { post -> viewModel.openComments(post.id) },
                                    onShareClick = { post -> shareTargetPost = post },
                                    onReportClick = { post ->
                                        reportTarget = ReportTarget("post", post.id, post.authorId, "Reel by ${post.authorName}")
                                    },
                                    onAuthorClick = { uid ->
                                        if (uid == currentUserId) currentTab = VerveTab.PROFILE
                                        else viewingUserId = uid
                                    },
                                    onHashtagClick = { tag ->
                                        viewModel.updateSearchQuery(tag)
                                        currentTab = VerveTab.DISCOVER
                                    },
                                    followingUserIds = followingUserIds,
                                    onFollowAuthor = { post, currentlyFollowing ->
                                        val creator = activeUsers.firstOrNull { it.userId == post.authorId }
                                            ?: UserProfile(
                                                userId = post.authorId,
                                                fullName = post.authorName,
                                                username = post.authorUsername,
                                                avatarUrl = post.authorAvatar
                                            )
                                        viewModel.toggleFollow(creator, currentlyFollowing)
                                    },
                                    modifier = contentModifier
                                )

                                VerveTab.DISCOVER -> FriendsAndSearchScreen(
                                    currentUserId = currentUserId,
                                    searchQuery = searchQuery,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    activeUsersState = visibleUsersState,
                                    postsState = feedState,
                                    friendRequests = friendRequests,
                                    followingEdges = followingEdges,
                                    trendingHashtags = trendingHashtags,
                                    observeLikeState = viewModel::observeLikeState,
                                    onSendFriendRequest = viewModel::sendFriendRequest,
                                    onAcceptFriendRequest = viewModel::acceptFriendRequest,
                                    onDeclineOrRemoveFriend = viewModel::declineOrRemoveFriend,
                                    onToggleFollow = viewModel::toggleFollow,
                                    onStartChat = { user ->
                                        activeChatRecipient = user
                                        viewModel.startOrOpenChatWith(user) {}
                                    },
                                    onOpenUserProfile = { uid ->
                                        if (uid == currentUserId) currentTab = VerveTab.PROFILE
                                        else viewingUserId = uid
                                    },
                                    onLikePost = viewModel::toggleLike,
                                    onCommentPost = { post -> viewModel.openComments(post.id) },
                                    onSharePost = { post -> shareTargetPost = post },
                                    onEditPost = { post -> editingPost = post },
                                    onDeletePost = { post -> confirmDeletePost = post },
                                    onReportPost = { post ->
                                        reportTarget = ReportTarget("post", post.id, post.authorId, "Post by ${post.authorName}")
                                    },
                                    onBlockAuthor = { post ->
                                        val target = activeUsers.firstOrNull { it.userId == post.authorId }
                                            ?: UserProfile(userId = post.authorId, fullName = post.authorName)
                                        confirmBlockUser = target
                                    },
                                    modifier = contentModifier,
                                    mutualFriendCounts = mutualFriendCounts
                                )

                                VerveTab.MESSAGES -> ConversationsScreen(
                                    currentUserId = currentUserId,
                                    conversationsState = conversationsState,
                                    activeUsers = visibleUsers,
                                    onOpenConversation = { conv ->
                                        val otherId = conv.participantIds.firstOrNull { it != currentUserId }
                                        val otherUser = activeUsers.firstOrNull { it.userId == otherId }
                                            ?: UserProfile(
                                                userId = otherId.orEmpty(),
                                                fullName = conv.participantNames[otherId] ?: "Member",
                                                avatarUrl = conv.participantAvatars[otherId] ?: ""
                                            )
                                        activeChatRecipient = otherUser
                                        viewModel.openConversation(conv.id)
                                    },
                                    onStartNewChat = { user ->
                                        activeChatRecipient = user
                                        viewModel.startOrOpenChatWith(user) {}
                                    },
                                    modifier = contentModifier
                                )

                                VerveTab.ALERTS -> NotificationsScreen(
                                    notificationsState = notificationsState,
                                    onNotificationClick = { item ->
                                        if (!item.read) viewModel.markNotificationRead(item.id)
                                        when (item.resolvedType) {
                                            NotificationType.FRIEND_REQUEST,
                                            NotificationType.FRIEND_ACCEPT,
                                            NotificationType.FOLLOW -> currentTab = VerveTab.DISCOVER
                                            NotificationType.MESSAGE -> {
                                                if (item.targetId.isNotBlank() && item.actorId.isNotBlank()) {
                                                    val sender = activeUsers.firstOrNull { it.userId == item.actorId }
                                                        ?: UserProfile(
                                                            userId = item.actorId,
                                                            fullName = item.actorName.ifBlank { "Member" },
                                                            avatarUrl = item.actorAvatar
                                                        )
                                                    activeChatRecipient = sender
                                                    viewModel.openConversation(item.targetId)
                                                } else {
                                                    currentTab = VerveTab.MESSAGES
                                                }
                                            }
                                            NotificationType.LIKE,
                                            NotificationType.COMMENT -> {
                                                if (item.targetId.isNotBlank()) {
                                                    viewModel.openComments(item.targetId)
                                                }
                                            }
                                            NotificationType.SYSTEM -> Unit
                                        }
                                    },
                                    onMarkAllRead = viewModel::markAllNotificationsRead,
                                    modifier = contentModifier
                                )

                                VerveTab.PROFILE -> ProfileScreen(
                                    profile = currentProfile,
                                    privateInfo = privateInfo,
                                    isOwnProfile = true,
                                    isAdmin = isAdmin,
                                    isFriend = false,
                                    isFollowing = false,
                                    darkModeEnabled = darkModeEnabled,
                                    userPosts = allFeedPosts.filter { it.authorId == currentUserId },
                                    blockedUsers = blockedUsers,
                                    observeLikeState = viewModel::observeLikeState,
                                    onCompressImage = viewModel::compressPickedImage,
                                    onSaveProfile = { name, uname, bio, loc, av, cov, priv ->
                                        viewModel.updateProfile(name, uname, bio, loc, av, cov, priv)
                                    },
                                    onUpdateSettings = viewModel::updatePrivacyAndTheme,
                                    onUnblockUser = viewModel::unblockUser,
                                    onOpenAdminDashboard = { showAdminDashboard = true },
                                    onSignOut = {
                                        signOut(credentialManager, scope)
                                    },
                                    onSendFriendRequest = {},
                                    onToggleFollow = { _, _ -> },
                                    onMessageUser = {},
                                    onBlockUser = {},
                                    onReportUser = {},
                                    onLikePost = viewModel::toggleLike,
                                    onCommentPost = { post -> viewModel.openComments(post.id) },
                                    onSharePost = { post -> shareTargetPost = post },
                                    onEditPost = { post -> editingPost = post },
                                    onDeletePost = { post -> confirmDeletePost = post },
                                    onReportPost = {},
                                    onHashtagClick = { tag ->
                                        viewModel.updateSearchQuery(tag)
                                        currentTab = VerveTab.DISCOVER
                                    },
                                    modifier = contentModifier
                                )
                            }
                            }
                        }

                        if (isDesktopExpanded && currentTab != VerveTab.REELS) {
                            // Desktop Right Discovery Sidebar
                            DesktopRightSidebar(
                                currentUserId = currentUserId,
                                activeUsers = visibleUsers,
                                friendIds = friendIds,
                                pendingRequestUserIds = pendingRequestUserIds,
                                trendingHashtags = trendingHashtags,
                                onHashtagClick = { tag ->
                                    viewModel.updateSearchQuery(tag)
                                    currentTab = VerveTab.DISCOVER
                                },
                                onSendFriendRequest = viewModel::sendFriendRequest,
                                onOpenProfile = { uid -> viewingUserId = uid },
                                onMessageFriend = { user ->
                                    activeChatRecipient = user
                                    viewModel.startOrOpenChatWith(user) {}
                                }
                            )
                        }
                    }
                }
            }
        }

        // Global Modals & Confirmation Dialogs
        if (showCreatePostSheet || editingPost != null) {
            CreateOrEditPostSheet(
                editingPost = editingPost,
                defaultMediaType = defaultComposerType,
                isBusy = isBusy,
                onCompressImage = viewModel::compressPickedImage,
                onDismiss = {
                    showCreatePostSheet = false
                    editingPost = null
                },
                onSubmit = { content, mediaUrl, mediaType, visibility ->
                    val target = editingPost
                    if (target != null) {
                        viewModel.editPost(target.id, content, mediaUrl, mediaType, visibility) {
                            editingPost = null
                        }
                    } else {
                        viewModel.createPost(content, mediaUrl, mediaType, visibility) {
                            showCreatePostSheet = false
                        }
                    }
                }
            )
        }

        val commentsPost = selectedPostIdForComments?.let { id ->
            allFeedPosts.firstOrNull { it.id == id }
        }
        if (commentsPost != null) {
            CommentsSheet(
                post = commentsPost,
                commentsState = activeCommentsState,
                currentUserId = currentUserId,
                onDismiss = { viewModel.openComments(null) },
                onSubmitComment = { text, replyTo: Comment? ->
                    viewModel.addComment(commentsPost, text, replyTo)
                },
                onDeleteComment = { commentId ->
                    viewModel.deleteComment(commentsPost.id, commentId)
                },
                onReportComment = { comment ->
                    reportTarget = ReportTarget(
                        type = "comment",
                        targetId = comment.id,
                        ownerId = comment.authorId,
                        label = "Comment by ${comment.authorName}"
                    )
                }
            )
        }

        if (shareTargetPost != null) {
            SharePostDialog(
                post = shareTargetPost!!,
                onDismiss = { shareTargetPost = null },
                onConfirmShare = { note ->
                    viewModel.sharePost(shareTargetPost!!, note)
                    shareTargetPost = null
                }
            )
        }

        if (reportTarget != null) {
            val target = reportTarget!!
            ReportDialog(
                targetLabel = target.label,
                onDismiss = { reportTarget = null },
                onSubmitReport = { reason, details ->
                    viewModel.submitReport(target.type, target.targetId, target.ownerId, reason, details)
                    reportTarget = null
                }
            )
        }

        val postToDelete = confirmDeletePost
        if (postToDelete != null) {
            AlertDialog(
                onDismissRequest = { confirmDeletePost = null },
                title = { Text("Delete Post?") },
                text = { Text("This post will be permanently removed from Elifes.") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deletePost(postToDelete.id)
                            confirmDeletePost = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDeletePost = null }) { Text("Cancel") }
                }
            )
        }

        val userToBlock = confirmBlockUser
        if (userToBlock != null) {
            AlertDialog(
                onDismissRequest = { confirmBlockUser = null },
                title = { Text("Block ${userToBlock.fullName}?") },
                text = { Text("You won't see posts or messages from this member. You can unblock them anytime in Settings & Privacy.") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.blockUser(userToBlock)
                            if (viewingUserId == userToBlock.userId) {
                                viewingUserId = null
                            }
                            confirmBlockUser = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Block")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmBlockUser = null }) { Text("Cancel") }
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DesktopRightSidebar(
    currentUserId: String,
    activeUsers: List<UserProfile>,
    friendIds: Set<String>,
    pendingRequestUserIds: Set<String>,
    trendingHashtags: List<Pair<String, Int>>,
    onHashtagClick: (String) -> Unit,
    onSendFriendRequest: (UserProfile) -> Unit,
    onOpenProfile: (String) -> Unit,
    onMessageFriend: (UserProfile) -> Unit
) {
    val suggestions = remember(activeUsers, currentUserId, friendIds, pendingRequestUserIds) {
        activeUsers.filter {
            it.userId != currentUserId && it.userId !in friendIds && it.userId !in pendingRequestUserIds
        }.take(5)
    }
    val connectedFriends = remember(activeUsers, friendIds) {
        activeUsers.filter { it.userId in friendIds }.take(6)
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .width(290.dp)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Trending Topics
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Trending on Elifes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    if (trendingHashtags.isEmpty()) {
                        Text(
                            text = "Use #hashtags in posts to surface live trends.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            trendingHashtags.take(8).forEach { (tag, count) ->
                                AssistChip(
                                    onClick = { onHashtagClick("#$tag") },
                                    label = { Text("#$tag · $count") }
                                )
                            }
                        }
                    }
                }
            }

            // Friend Suggestions
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Suggested Friends", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (suggestions.isEmpty()) {
                        Text(
                            text = "No new suggestions right now.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        suggestions.forEach { person ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenProfile(person.userId) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VerveAvatar(person.avatarUrl, person.fullName, size = 36.dp)
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(person.fullName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("@${person.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onSendFriendRequest(person) }) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = "Add ${person.fullName}", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Friends Quick Chat
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Friends", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (connectedFriends.isEmpty()) {
                        Text(
                            text = "Connect with members to chat directly here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        connectedFriends.forEach { friend ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onMessageFriend(friend) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VerveAvatar(friend.avatarUrl, friend.fullName, size = 34.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(friend.fullName, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Chat", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
