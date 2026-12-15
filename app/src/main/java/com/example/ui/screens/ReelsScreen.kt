package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Post
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.VerveAvatar
import com.example.ui.components.VerveVideoPlayer
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReelsScreen(
    reels: List<Post>,
    currentUserId: String,
    observeLikeState: (String) -> Flow<Boolean>,
    onCreateReelClick: () -> Unit,
    onLikeClick: (Post, Boolean) -> Unit,
    onCommentClick: (Post) -> Unit,
    onShareClick: (Post) -> Unit,
    onReportClick: (Post) -> Unit,
    onAuthorClick: (String) -> Unit,
    onHashtagClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    followingUserIds: Set<String> = emptySet(),
    onFollowAuthor: ((Post, Boolean) -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF070A14))
    ) {
        if (reels.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    title = "No Elifes Reels Yet",
                    subtitle = "Upload a short video or paste a video link to kick off the Reels stream.",
                    illustrationRes = R.drawable.img_reel_backdrop,
                    actionLabel = "Upload Reel",
                    onAction = onCreateReelClick
                )
            }
        } else {
            val pagerState = rememberPagerState(pageCount = { reels.size })
            VerticalPager(
                state = pagerState,
                beyondViewportPageCount = 0,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val reel = reels[page]
                val isLiked by observeLikeState(reel.id).collectAsStateWithLifecycle(initialValue = false)
                val isFollowing = reel.authorId in followingUserIds

                Box(modifier = Modifier.fillMaxSize()) {
                    VerveVideoPlayer(
                        videoUrl = reel.mediaUrl,
                        autoPlay = pagerState.currentPage == page,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Gradient overlay for legibility
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color.Transparent,
                                        Color(0xCC05070E)
                                    )
                                )
                            )
                    )

                    // Right action rail
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ReelActionIcon(
                            icon = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            tint = if (isLiked) MaterialTheme.colorScheme.secondary else Color.White,
                            label = "${reel.likesCount}",
                            contentDescription = "Like reel",
                            onClick = { onLikeClick(reel, isLiked) }
                        )
                        ReelActionIcon(
                            icon = Icons.Filled.ChatBubbleOutline,
                            tint = Color.White,
                            label = "${reel.commentsCount}",
                            contentDescription = "Comment on reel",
                            onClick = { onCommentClick(reel) }
                        )
                        ReelActionIcon(
                            icon = Icons.Filled.Share,
                            tint = Color.White,
                            label = "${reel.sharesCount}",
                            contentDescription = "Share reel",
                            onClick = { onShareClick(reel) }
                        )
                        if (reel.authorId != currentUserId) {
                            ReelActionIcon(
                                icon = Icons.Filled.Flag,
                                tint = Color.White,
                                label = "Report",
                                contentDescription = "Report reel",
                                onClick = { onReportClick(reel) }
                            )
                        }
                    }

                    // Bottom left author, follow CTA & caption
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 16.dp, end = 84.dp, bottom = 28.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clickable { onAuthorClick(reel.authorId) }
                            ) {
                                VerveAvatar(
                                    avatarUrl = reel.authorAvatar,
                                    fullName = reel.authorName,
                                    size = 40.dp,
                                    showRing = true
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = reel.authorName,
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "@${reel.authorUsername}",
                                        color = Color.White.copy(alpha = 0.78f),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            if (reel.authorId != currentUserId && onFollowAuthor != null) {
                                Spacer(Modifier.width(10.dp))
                                OutlinedButton(
                                    onClick = { onFollowAuthor(reel, isFollowing) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text(
                                        text = if (isFollowing) "Following" else "Follow",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                        if (reel.content.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = reel.content,
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (reel.hashtags.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                reel.hashtags.forEach { tag ->
                                    Surface(
                                        color = Color.White.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.clickable { onHashtagClick("#$tag") }
                                    ) {
                                        Text(
                                            text = "#$tag",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onCreateReelClick,
            containerColor = MaterialTheme.colorScheme.secondary,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
                .testTag("create_reel_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Upload reel", tint = Color.White)
        }
    }
}

@Composable
private fun ReelActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    label: String,
    contentDescription: String,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(48.dp)
                .background(Color.Black.copy(alpha = 0.4f), CircleShape)
        ) {
            Icon(imageVector = icon, contentDescription = contentDescription, tint = tint)
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}
