package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Post
import com.example.data.model.PostMediaType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.FeedLoadingSkeleton
import com.example.ui.components.PostCard
import com.example.ui.components.VerveAvatar
import com.example.ui.components.VerveImage
import com.example.util.MediaUtils
import kotlinx.coroutines.flow.Flow

enum class FeedFilter(val label: String) {
    ALL("Latest"),
    FOLLOWING("Following"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    FRIENDS("Friends")
}

@Composable
fun FeedScreen(
    currentProfile: UserProfile?,
    feedState: UiState<List<Post>>,
    activeUsersState: UiState<List<UserProfile>>,
    friendIds: Set<String>,
    pendingRequestUserIds: Set<String>,
    observeLikeState: (String) -> Flow<Boolean>,
    onCreatePostClick: (PostMediaType) -> Unit,
    onEditPostClick: (Post) -> Unit,
    onDeletePostClick: (Post) -> Unit,
    onLikeClick: (Post, Boolean) -> Unit,
    onCommentClick: (Post) -> Unit,
    onShareClick: (Post) -> Unit,
    onReportPostClick: (Post) -> Unit,
    onBlockAuthorClick: (Post) -> Unit,
    onHashtagClick: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onSendFriendRequest: (UserProfile) -> Unit,
    modifier: Modifier = Modifier,
    followingUserIds: Set<String> = emptySet()
) {
    var selectedFilter by remember { mutableStateOf(FeedFilter.ALL) }
    var activeStoryPost by remember { mutableStateOf<Post?>(null) }

    val suggestedPeople = remember(activeUsersState, currentProfile, friendIds, pendingRequestUserIds) {
        val users = (activeUsersState as? UiState.Success)?.data ?: emptyList()
        users.filter {
            it.userId != currentProfile?.userId &&
                it.userId !in friendIds &&
                it.userId !in pendingRequestUserIds
        }.take(8)
    }

    val storyPosts = remember(feedState) {
        val posts = (feedState as? UiState.Success)?.data ?: emptyList()
        posts.filter { it.mediaUrl.isNotBlank() || it.content.isNotBlank() }
            .distinctBy { it.authorId }
            .take(12)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onCreatePostClick(PostMediaType.TEXT) },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("create_post_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create post", tint = Color.White)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("feed_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Stories-style live moments rail from real Firestore posts/users
            item {
                Column {
                    Text(
                        text = "Moments & Stories",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(76.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onCreatePostClick(PostMediaType.IMAGE) }
                                    .padding(vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.primary,
                                                    MaterialTheme.colorScheme.secondary
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Add,
                                        contentDescription = "Add moment",
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Your Story",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        items(storyPosts, key = { "story_${it.id}" }) { story ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(76.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { activeStoryPost = story }
                                    .padding(vertical = 4.dp)
                            ) {
                                VerveAvatar(
                                    avatarUrl = story.authorAvatar,
                                    fullName = story.authorName,
                                    size = 60.dp,
                                    showRing = true
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = story.authorName.split(" ").firstOrNull() ?: story.authorName,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Quick Composer Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onCreatePostClick(PostMediaType.TEXT) }
                                .padding(4.dp)
                                .testTag("quick_composer_card")
                        ) {
                            VerveAvatar(
                                avatarUrl = currentProfile?.avatarUrl,
                                fullName = currentProfile?.fullName ?: "You",
                                size = 42.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "What's on your mind, ${currentProfile?.fullName?.split(" ")?.firstOrNull() ?: "friend"}?",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            TextButton(onClick = { onCreatePostClick(PostMediaType.IMAGE) }) {
                                Icon(Icons.Filled.Image, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                Spacer(Modifier.width(6.dp))
                                Text("Photo")
                            }
                            TextButton(onClick = { onCreatePostClick(PostMediaType.VIDEO) }) {
                                Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(6.dp))
                                Text("Video / Reel")
                            }
                        }
                    }
                }
            }

            // Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(FeedFilter.entries) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.label) }
                        )
                    }
                }
            }

            // Suggested Friends Rail
            if (suggestedPeople.isNotEmpty()) {
                item {
                    Column {
                        Text(
                            text = "People You May Know",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(suggestedPeople, key = { it.userId }) { person ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .width(156.dp)
                                        .clickable { onOpenUserProfile(person.userId) }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        VerveAvatar(
                                            avatarUrl = person.avatarUrl,
                                            fullName = person.fullName,
                                            size = 52.dp,
                                            showRing = true
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = person.fullName,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "@${person.username}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        TextButton(onClick = { onSendFriendRequest(person) }) {
                                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Add")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Feed Items
            when (feedState) {
                is UiState.Loading -> {
                    item { FeedLoadingSkeleton() }
                }
                is UiState.Error -> {
                    item { ErrorStateCard(feedState.message) }
                }
                is UiState.Success -> {
                    val filtered = feedState.data.filter { post ->
                        when (selectedFilter) {
                            FeedFilter.ALL -> true
                            FeedFilter.FOLLOWING -> post.authorId in followingUserIds || post.authorId == currentProfile?.userId
                            FeedFilter.PHOTOS -> post.resolvedMediaType == PostMediaType.IMAGE
                            FeedFilter.VIDEOS -> post.resolvedMediaType == PostMediaType.VIDEO || post.resolvedMediaType == PostMediaType.REEL
                            FeedFilter.FRIENDS -> post.authorId in friendIds || post.authorId == currentProfile?.userId
                        }
                    }
                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = if (selectedFilter == FeedFilter.FOLLOWING) "No posts from followed creators" else "Your feed is quiet",
                                subtitle = if (selectedFilter == FeedFilter.FOLLOWING) {
                                    "Follow members on Reels or Discover to see their latest posts here."
                                } else {
                                    "Share your first photo, story, or reel — or connect with friends to see live updates here."
                                },
                                illustrationRes = R.drawable.img_empty_feed,
                                actionLabel = "Create First Post",
                                onAction = { onCreatePostClick(PostMediaType.TEXT) }
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { post ->
                            val isLiked by observeLikeState(post.id)
                                .collectAsStateWithLifecycle(initialValue = false)
                            PostCard(
                                post = post,
                                isLiked = isLiked,
                                isOwnPost = post.authorId == currentProfile?.userId,
                                onAuthorClick = onOpenUserProfile,
                                onLikeClick = { onLikeClick(post, isLiked) },
                                onCommentClick = { onCommentClick(post) },
                                onShareClick = { onShareClick(post) },
                                onHashtagClick = onHashtagClick,
                                onEditClick = { onEditPostClick(post) },
                                onDeleteClick = { onDeletePostClick(post) },
                                onReportClick = { onReportPostClick(post) },
                                onBlockAuthorClick = { onBlockAuthorClick(post) }
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    // Story Preview Modal
    val viewingStory = activeStoryPost
    if (viewingStory != null) {
        AlertDialog(
            onDismissRequest = { activeStoryPost = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VerveAvatar(
                        avatarUrl = viewingStory.authorAvatar,
                        fullName = viewingStory.authorName,
                        size = 36.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(viewingStory.authorName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = MediaUtils.formatRelativeTime(viewingStory.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (viewingStory.mediaUrl.isNotBlank() && viewingStory.resolvedMediaType == PostMediaType.IMAGE) {
                        VerveImage(
                            model = viewingStory.mediaUrl,
                            contentDescription = "Story image",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                    if (viewingStory.content.isNotBlank()) {
                        Text(viewingStory.content, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val uid = viewingStory.authorId
                        activeStoryPost = null
                        onOpenUserProfile(uid)
                    }
                ) {
                    Text("View Profile")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeStoryPost = null }) { Text("Close") }
            }
        )
    }
}
