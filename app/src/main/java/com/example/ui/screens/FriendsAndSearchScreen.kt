package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.FollowEdge
import com.example.data.model.FriendRequest
import com.example.data.model.Post
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.PostCard
import com.example.ui.components.VerveAvatar
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FriendsAndSearchScreen(
    currentUserId: String,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    activeUsersState: UiState<List<UserProfile>>,
    postsState: UiState<List<Post>>,
    friendRequests: List<FriendRequest>,
    followingEdges: List<FollowEdge>,
    trendingHashtags: List<Pair<String, Int>>,
    observeLikeState: (String) -> Flow<Boolean>,
    onSendFriendRequest: (UserProfile) -> Unit,
    onAcceptFriendRequest: (FriendRequest) -> Unit,
    onDeclineOrRemoveFriend: (FriendRequest) -> Unit,
    onToggleFollow: (UserProfile, Boolean) -> Unit,
    onStartChat: (UserProfile) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onLikePost: (Post, Boolean) -> Unit,
    onCommentPost: (Post) -> Unit,
    onSharePost: (Post) -> Unit,
    onEditPost: (Post) -> Unit,
    onDeletePost: (Post) -> Unit,
    onReportPost: (Post) -> Unit,
    onBlockAuthor: (Post) -> Unit,
    modifier: Modifier = Modifier,
    mutualFriendCounts: Map<String, Int> = emptyMap()
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    val users = (activeUsersState as? UiState.Success)?.data ?: emptyList()
    val posts = (postsState as? UiState.Success)?.data ?: emptyList()

    val incomingPending = remember(friendRequests, currentUserId) {
        friendRequests.filter { it.status == "pending" && it.toUserId == currentUserId }
    }
    val outgoingPending = remember(friendRequests, currentUserId) {
        friendRequests.filter { it.status == "pending" && it.fromUserId == currentUserId }
    }
    val acceptedRequests = remember(friendRequests) {
        friendRequests.filter { it.status == "accepted" }
    }

    val friendUidSet = remember(acceptedRequests, currentUserId) {
        acceptedRequests.map { if (it.fromUserId == currentUserId) it.toUserId else it.fromUserId }.toSet()
    }
    val pendingUidSet = remember(friendRequests) {
        friendRequests.filter { it.status == "pending" }
            .flatMap { it.participants }
            .toSet()
    }
    val followingSet = remember(followingEdges) {
        followingEdges.map { it.targetId }.toSet()
    }

    val q = searchQuery.trim().lowercase()
    val filteredUsers = remember(users, q, currentUserId) {
        users.filter { u ->
            u.userId != currentUserId && (
                q.isBlank() ||
                    u.fullName.lowercase().contains(q) ||
                    u.username.lowercase().contains(q) ||
                    u.location.lowercase().contains(q)
                )
        }
    }

    val filteredPosts = remember(posts, q) {
        if (q.isBlank()) posts
        else {
            val tagTerm = q.removePrefix("#")
            posts.filter { p ->
                p.content.lowercase().contains(q) ||
                    p.authorName.lowercase().contains(q) ||
                    p.hashtags.any { it.contains(tagTerm) }
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search people, posts, or #hashtags...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("search_input")
        )

        if (trendingHashtags.isNotEmpty() && searchQuery.isBlank()) {
            FlowRow(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                trendingHashtags.take(6).forEach { (tag, count) ->
                    AssistChip(
                        onClick = { onSearchQueryChange("#$tag") },
                        label = { Text("#$tag ($count)") }
                    )
                }
            }
        }

        val tabs = listOf(
            "People",
            "Requests (${incomingPending.size})",
            "Friends (${friendUidSet.size})",
            "Posts"
        )
        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                )
            }
        }

        when (selectedTab) {
            0 -> {
                if (activeUsersState is UiState.Loading) {
                    LoadingStateBox("Finding members...")
                } else if (filteredUsers.isEmpty()) {
                    EmptyStateCard(
                        title = "No matching members",
                        subtitle = "Try a different name, username, or location."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredUsers, key = { it.userId }) { user ->
                            val isFriend = user.userId in friendUidSet
                            val isPending = user.userId in pendingUidSet
                            val isFollowing = user.userId in followingSet
                            PersonRowCard(
                                user = user,
                                isFriend = isFriend,
                                isPending = isPending,
                                isFollowing = isFollowing,
                                mutualFriendsCount = mutualFriendCounts[user.userId] ?: 0,
                                onOpenProfile = { onOpenUserProfile(user.userId) },
                                onAddFriend = { onSendFriendRequest(user) },
                                onToggleFollow = { onToggleFollow(user, isFollowing) },
                                onMessage = { onStartChat(user) }
                            )
                        }
                    }
                }
            }

            1 -> {
                if (incomingPending.isEmpty() && outgoingPending.isEmpty()) {
                    EmptyStateCard(
                        title = "No pending requests",
                        subtitle = "Friend requests you receive or send will appear here."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (incomingPending.isNotEmpty()) {
                            item {
                                Text("Incoming Requests", style = MaterialTheme.typography.titleSmall)
                            }
                            items(incomingPending, key = { it.id }) { req ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        VerveAvatar(
                                            avatarUrl = req.fromAvatar,
                                            fullName = req.fromName,
                                            size = 46.dp
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(req.fromName, style = MaterialTheme.typography.titleSmall)
                                            Text("Wants to connect with you", style = MaterialTheme.typography.bodySmall)
                                        }
                                        IconButton(
                                            onClick = { onAcceptFriendRequest(req) },
                                            modifier = Modifier.testTag("accept_request_${req.id}")
                                        ) {
                                            Icon(Icons.Filled.Check, contentDescription = "Accept request", tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(
                                            onClick = { onDeclineOrRemoveFriend(req) },
                                            modifier = Modifier.testTag("decline_request_${req.id}")
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "Decline request", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                        if (outgoingPending.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(6.dp))
                                Text("Sent Requests", style = MaterialTheme.typography.titleSmall)
                            }
                            items(outgoingPending, key = { it.id }) { req ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        VerveAvatar(
                                            avatarUrl = req.toAvatar,
                                            fullName = req.toName,
                                            size = 44.dp
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(req.toName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        TextButton(
                                            onClick = { onDeclineOrRemoveFriend(req) },
                                            modifier = Modifier.testTag("cancel_request_${req.id}")
                                        ) {
                                            Text("Cancel")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                if (acceptedRequests.isEmpty()) {
                    EmptyStateCard(
                        title = "No friends added yet",
                        subtitle = "Browse the People tab to send friend requests and start chatting."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(acceptedRequests, key = { it.id }) { req ->
                            val friendId = if (req.fromUserId == currentUserId) req.toUserId else req.fromUserId
                            val friendProfile = users.firstOrNull { it.userId == friendId }
                            val displayName = friendProfile?.fullName
                                ?: if (req.fromUserId == currentUserId) req.toName else req.fromName
                            val avatar = friendProfile?.avatarUrl
                                ?: if (req.fromUserId == currentUserId) req.toAvatar else req.fromAvatar

                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.clickable { onOpenUserProfile(friendId) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    VerveAvatar(avatarUrl = avatar, fullName = displayName, size = 46.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(displayName, style = MaterialTheme.typography.titleSmall)
                                        if (friendProfile != null) {
                                            Text("@${friendProfile.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    if (friendProfile != null) {
                                        IconButton(onClick = { onStartChat(friendProfile) }) {
                                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Message $displayName")
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDeclineOrRemoveFriend(req) },
                                        modifier = Modifier.testTag("remove_friend_${req.id}")
                                    ) {
                                        Icon(Icons.Filled.PersonRemove, contentDescription = "Remove friend")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                if (filteredPosts.isEmpty()) {
                    EmptyStateCard(
                        title = "No posts found",
                        subtitle = "Try searching for another keyword or hashtag."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredPosts, key = { it.id }) { post ->
                            val isLiked by observeLikeState(post.id).collectAsStateWithLifecycle(initialValue = false)
                            PostCard(
                                post = post,
                                isLiked = isLiked,
                                isOwnPost = post.authorId == currentUserId,
                                onAuthorClick = onOpenUserProfile,
                                onLikeClick = { onLikePost(post, isLiked) },
                                onCommentClick = { onCommentPost(post) },
                                onShareClick = { onSharePost(post) },
                                onHashtagClick = { onSearchQueryChange(it) },
                                onEditClick = { onEditPost(post) },
                                onDeleteClick = { onDeletePost(post) },
                                onReportClick = { onReportPost(post) },
                                onBlockAuthorClick = { onBlockAuthor(post) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonRowCard(
    user: UserProfile,
    isFriend: Boolean,
    isPending: Boolean,
    isFollowing: Boolean,
    mutualFriendsCount: Int = 0,
    onOpenProfile: () -> Unit,
    onAddFriend: () -> Unit,
    onToggleFollow: () -> Unit,
    onMessage: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenProfile() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VerveAvatar(
                avatarUrl = user.avatarUrl,
                fullName = user.fullName,
                size = 48.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(user.fullName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("@${user.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (user.location.isNotBlank()) {
                    Text(user.location, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (mutualFriendsCount > 0) {
                    Text(
                        text = if (mutualFriendsCount == 1) "1 mutual friend" else "$mutualFriendsCount mutual friends",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onToggleFollow) {
                    Text(if (isFollowing) "Following" else "Follow")
                }
                if (isFriend) {
                    IconButton(onClick = onMessage) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Message ${user.fullName}")
                    }
                } else if (!isPending) {
                    Button(onClick = onAddFriend) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = "Add friend")
                    }
                } else {
                    Text(
                        text = "Pending",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }
        }
    }
}
