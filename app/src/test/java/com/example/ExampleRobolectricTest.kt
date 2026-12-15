package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ChatMessage
import com.example.data.model.FriendRequest
import com.example.data.model.NotificationItem
import com.example.data.model.Post
import com.example.data.model.SafetyReport
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.FriendsAndSearchScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReelsScreen
import com.example.ui.theme.ElifesTheme
import com.example.util.MediaUtils
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app name matches Elifes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Elifes", context.getString(R.string.app_name))
    }

    @Test
    fun `auth screen renders Elifes brand and sign in buttons`() {
        composeTestRule.setContent {
            ElifesTheme {
                AuthScreen(onAuthSuccess = {}, autoSignInEnabled = false)
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Elifes").assertIsDisplayed()
        composeTestRule.onNodeWithText("Connect • Share • Discover").assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("join_elifes_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Continue with Google").assertIsDisplayed()
    }

    @Test
    fun `profile screen switches between posts photos and videos tabs`() {
        val alice = UserProfile(userId = "u1", username = "alice", fullName = "Alice Vance")
        val photoPost = Post(
            id = "p_img",
            authorId = "u1",
            authorName = "Alice Vance",
            authorUsername = "alice",
            content = "Sunset photo",
            mediaUrl = "https://example.com/pic.jpg",
            mediaType = "image"
        )
        val videoPost = Post(
            id = "p_vid",
            authorId = "u1",
            authorName = "Alice Vance",
            authorUsername = "alice",
            content = "City reel clip",
            mediaUrl = "https://example.com/reel.mp4",
            mediaType = "reel"
        )

        composeTestRule.setContent {
            ElifesTheme {
                ProfileScreen(
                    profile = alice,
                    privateInfo = null,
                    isOwnProfile = true,
                    isAdmin = false,
                    isFriend = false,
                    isFollowing = false,
                    darkModeEnabled = false,
                    userPosts = listOf(photoPost, videoPost),
                    blockedUsers = emptyList(),
                    observeLikeState = { flowOf(false) },
                    onCompressImage = { _, _ -> null },
                    onSaveProfile = { _, _, _, _, _, _, _ -> },
                    onUpdateSettings = { _, _, _ -> },
                    onUnblockUser = {},
                    onOpenAdminDashboard = {},
                    onSignOut = {},
                    onSendFriendRequest = {},
                    onToggleFollow = { _, _ -> },
                    onMessageUser = {},
                    onBlockUser = {},
                    onReportUser = {},
                    onLikePost = { _, _ -> },
                    onCommentPost = {},
                    onSharePost = {},
                    onEditPost = {},
                    onDeletePost = {},
                    onReportPost = {},
                    onHashtagClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_list").performScrollToNode(hasText("Posts (2)"))
        composeTestRule.onNodeWithText("Posts (2)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Photos (1)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Videos (1)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Videos (1)").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_list").performScrollToNode(hasText("City reel clip"))
        composeTestRule.onNodeWithText("City reel clip").assertIsDisplayed()
    }

    @Test
    fun `feed screen displays posts and triggers like and comment actions`() {
        val alice = UserProfile(userId = "u1", username = "alice", fullName = "Alice Vance")
        val post = Post(
            id = "p1",
            authorId = "u2",
            authorName = "Bob Kim",
            authorUsername = "bob",
            content = "Morning coffee in Seattle #coffee",
            likesCount = 3,
            commentsCount = 1
        )
        var likedTriggered = false
        var commentTriggered = false

        composeTestRule.setContent {
            ElifesTheme {
                FeedScreen(
                    currentProfile = alice,
                    feedState = UiState.Success(listOf(post)),
                    activeUsersState = UiState.Success(listOf(alice)),
                    friendIds = emptySet(),
                    pendingRequestUserIds = emptySet(),
                    observeLikeState = { flowOf(false) },
                    onCreatePostClick = {},
                    onEditPostClick = {},
                    onDeletePostClick = {},
                    onLikeClick = { _, _ -> likedTriggered = true },
                    onCommentClick = { commentTriggered = true },
                    onShareClick = {},
                    onReportPostClick = {},
                    onBlockAuthorClick = {},
                    onHashtagClick = {},
                    onOpenUserProfile = {},
                    onSendFriendRequest = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("feed_list").performScrollToNode(hasText("Morning coffee in Seattle #coffee"))
        composeTestRule.onNodeWithText("Morning coffee in Seattle #coffee").assertIsDisplayed()
        composeTestRule.onNodeWithTag("like_button_p1").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("comment_button_p1").performScrollTo().performClick()
        assertEquals(true, likedTriggered)
        assertEquals(true, commentTriggered)
    }

    @Test
    fun `search and messaging screens accept user input and send messages`() {
        val bob = UserProfile(userId = "u2", username = "bob", fullName = "Bob Kim")
        var sentText = ""

        composeTestRule.setContent {
            ElifesTheme {
                ChatDetailScreen(
                    currentUserId = "u1",
                    recipient = bob,
                    messagesState = UiState.Success(
                        listOf(
                            ChatMessage(
                                id = "m1",
                                conversationId = "u1_u2",
                                senderId = "u2",
                                senderName = "Bob Kim",
                                participantIds = listOf("u1", "u2"),
                                text = "Hey there!"
                            )
                        )
                    ),
                    onBack = {},
                    onSendMessage = { sentText = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Hey there!").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_message_input").performTextInput("Hello Bob!")
        composeTestRule.onNodeWithTag("send_message_button").performClick()
        assertEquals("Hello Bob!", sentText)
    }

    @Test
    fun `discover screen filters people and hashtags`() {
        val bob = UserProfile(userId = "u2", username = "bob_k", fullName = "Bob Kim")
        val claire = UserProfile(userId = "u3", username = "claire_d", fullName = "Claire Diaz")
        var query = ""

        composeTestRule.setContent {
            ElifesTheme {
                FriendsAndSearchScreen(
                    currentUserId = "u1",
                    searchQuery = query,
                    onSearchQueryChange = { query = it },
                    activeUsersState = UiState.Success(listOf(bob, claire)),
                    postsState = UiState.Success(emptyList()),
                    friendRequests = emptyList(),
                    followingEdges = emptyList(),
                    trendingHashtags = listOf("travel" to 4),
                    observeLikeState = { flowOf(false) },
                    onSendFriendRequest = {},
                    onAcceptFriendRequest = {},
                    onDeclineOrRemoveFriend = {},
                    onToggleFollow = { _, _ -> },
                    onStartChat = {},
                    onOpenUserProfile = {},
                    onLikePost = { _, _ -> },
                    onCommentPost = {},
                    onSharePost = {},
                    onEditPost = {},
                    onDeletePost = {},
                    onReportPost = {},
                    onBlockAuthor = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Bob Kim").assertIsDisplayed()
        composeTestRule.onNodeWithText("Claire Diaz").assertIsDisplayed()
        composeTestRule.onNodeWithTag("search_input").performTextInput("Bob")
        assertEquals("Bob", query)
    }

    @Test
    fun `admin dashboard renders analytics and resolves reports`() {
        val report = SafetyReport(
            id = "rep_1",
            reporterId = "u2",
            reporterName = "Bob Kim",
            targetType = "post",
            targetId = "p1",
            targetOwnerId = "u3",
            reason = "Spam or scam",
            details = "Suspicious link",
            status = "pending"
        )
        var resolvedId = ""
        composeTestRule.setContent {
            ElifesTheme {
                AdminDashboardScreen(
                    usersState = UiState.Success(listOf(UserProfile(userId = "u2", username = "bob", fullName = "Bob Kim"))),
                    postsState = UiState.Success(emptyList()),
                    reportsState = UiState.Success(listOf(report)),
                    onUpdateUserStatus = { _, _ -> },
                    onUpdatePostStatus = { _, _ -> },
                    onResolveReport = { id, _ -> resolvedId = id },
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Admin Moderation Center").assertIsDisplayed()
        composeTestRule.onNodeWithText("Suspend User").assertIsDisplayed()
        composeTestRule.onNodeWithText("Resolve").performClick()
        assertEquals("rep_1", resolvedId)
    }

    @Test
    fun `admin dashboard switches to users and posts tabs and invokes moderation actions`() {
        val bob = UserProfile(userId = "u2", username = "bob", fullName = "Bob Kim", accountStatus = "active")
        val post = Post(id = "p9", authorId = "u2", authorName = "Bob Kim", content = "Reported video post", status = "active")
        var updatedUserStatus = ""
        var updatedPostStatus = ""

        composeTestRule.setContent {
            ElifesTheme {
                AdminDashboardScreen(
                    usersState = UiState.Success(listOf(bob)),
                    postsState = UiState.Success(listOf(post)),
                    reportsState = UiState.Success(emptyList()),
                    onUpdateUserStatus = { _, status -> updatedUserStatus = status },
                    onUpdatePostStatus = { _, status -> updatedPostStatus = status },
                    onResolveReport = { _, _ -> },
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Users (1)").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Suspend").performClick()
        assertEquals("suspended", updatedUserStatus)

        composeTestRule.onNodeWithText("Posts (1)").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Remove Content").performClick()
        assertEquals("removed", updatedPostStatus)
    }

    @Test
    fun `reels screen renders vertical reel actions and create button`() {
        val reel = Post(
            id = "r1",
            authorId = "u2",
            authorName = "Bob Kim",
            authorUsername = "bob_k",
            content = "Weekend hike #nature",
            mediaType = "reel",
            mediaUrl = "https://example.com/reel.mp4",
            likesCount = 12,
            commentsCount = 4,
            sharesCount = 2
        )
        var likeClicked = false
        var commentClicked = false
        var followClicked = false
        var createClicked = false

        composeTestRule.setContent {
            ElifesTheme {
                ReelsScreen(
                    reels = listOf(reel),
                    currentUserId = "u1",
                    observeLikeState = { flowOf(false) },
                    onCreateReelClick = { createClicked = true },
                    onLikeClick = { _, _ -> likeClicked = true },
                    onCommentClick = { commentClicked = true },
                    onShareClick = {},
                    onReportClick = {},
                    onAuthorClick = {},
                    onHashtagClick = {},
                    onFollowAuthor = { _, _ -> followClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Bob Kim").assertIsDisplayed()
        composeTestRule.onNodeWithText("Weekend hike #nature").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Like reel").performClick()
        composeTestRule.onNodeWithContentDescription("Comment on reel").performClick()
        composeTestRule.onNodeWithText("Follow").performClick()
        composeTestRule.onNodeWithTag("create_reel_fab").performClick()
        assertTrue(likeClicked)
        assertTrue(commentClicked)
        assertTrue(followClicked)
        assertTrue(createClicked)
    }

    @Test
    fun `notifications screen renders unread items and triggers mark all read`() {
        val unread = NotificationItem(
            id = "n1",
            recipientId = "u1",
            actorId = "u2",
            actorName = "Bob Kim",
            type = "like",
            targetId = "p1",
            previewText = "Bob Kim liked your post",
            read = false
        )
        var clickedId = ""
        var markAllCalled = false

        composeTestRule.setContent {
            ElifesTheme {
                NotificationsScreen(
                    notificationsState = UiState.Success(listOf(unread)),
                    onNotificationClick = { clickedId = it.id },
                    onMarkAllRead = { markAllCalled = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Bob Kim liked your post").performClick()
        composeTestRule.onNodeWithText("Mark all read").performClick()
        assertEquals("n1", clickedId)
        assertTrue(markAllCalled)
    }

    @Test
    fun `chat detail displays Seen indicator for read outgoing messages`() {
        val bob = UserProfile(userId = "u2", username = "bob", fullName = "Bob Kim")
        composeTestRule.setContent {
            ElifesTheme {
                ChatDetailScreen(
                    currentUserId = "u1",
                    recipient = bob,
                    messagesState = UiState.Success(
                        listOf(
                            ChatMessage(
                                id = "m_out",
                                conversationId = "u1_u2",
                                senderId = "u1",
                                senderName = "Alice",
                                participantIds = listOf("u1", "u2"),
                                text = "See you soon!",
                                read = true
                            )
                        )
                    ),
                    onBack = {},
                    onSendMessage = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Just now · Seen").assertIsDisplayed()
    }

    @Test
    fun `media utils validates urls and extracts unique lowercase hashtags`() {
        val tags = MediaUtils.extractHashtags("Hello #Elifes #Travel #elifes #2026_Launch!")
        assertEquals(listOf("elifes", "travel", "2026_launch"), tags)
        assertTrue(MediaUtils.isSafeMediaUrl("https://cdn.example.com/clip.mp4"))
        assertTrue(MediaUtils.isSafeMediaUrl("data:image/jpeg;base64,AAAA"))
        assertTrue(MediaUtils.isSafeMediaUrl("content://media/external/video/1"))
        assertFalse(MediaUtils.isSafeMediaUrl("javascript:alert(1)"))
    }

    @Test
    fun `feed Following filter shows followed user posts and hides unfollowed user posts`() {
        val alice = UserProfile(userId = "u1", username = "alice", fullName = "Alice Vance")
        val followedPost = Post(
            id = "p_fol",
            authorId = "u2",
            authorName = "Bob Kim",
            authorUsername = "bob",
            content = "Post from followed creator"
        )
        val otherPost = Post(
            id = "p_other",
            authorId = "u3",
            authorName = "Charlie Diaz",
            authorUsername = "charlie",
            content = "Post from unfollowed member"
        )

        composeTestRule.setContent {
            ElifesTheme {
                FeedScreen(
                    currentProfile = alice,
                    feedState = UiState.Success(listOf(followedPost, otherPost)),
                    activeUsersState = UiState.Success(listOf(alice)),
                    friendIds = emptySet(),
                    pendingRequestUserIds = emptySet(),
                    observeLikeState = { flowOf(false) },
                    onCreatePostClick = {},
                    onEditPostClick = {},
                    onDeletePostClick = {},
                    onLikeClick = { _, _ -> },
                    onCommentClick = {},
                    onShareClick = {},
                    onReportPostClick = {},
                    onBlockAuthorClick = {},
                    onHashtagClick = {},
                    onOpenUserProfile = {},
                    onSendFriendRequest = {},
                    followingUserIds = setOf("u2")
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Following").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("feed_list").performScrollToNode(hasText("Post from followed creator"))
        composeTestRule.onNodeWithText("Post from followed creator").assertIsDisplayed()
        composeTestRule.onNodeWithText("Post from unfollowed member").assertDoesNotExist()
    }

    @Test
    fun `friends screen handles accept reject cancel remove and displays mutual friends`() {
        val bob = UserProfile(userId = "u2", username = "bob_k", fullName = "Bob Kim")
        val incoming = FriendRequest(
            id = "u2_u1",
            fromUserId = "u2",
            toUserId = "u1",
            fromName = "Bob Kim",
            toName = "Alice",
            participants = listOf("u2", "u1"),
            status = "pending"
        )
        val outgoing = FriendRequest(
            id = "u1_u3",
            fromUserId = "u1",
            toUserId = "u3",
            fromName = "Alice",
            toName = "Claire Diaz",
            participants = listOf("u1", "u3"),
            status = "pending"
        )
        val accepted = FriendRequest(
            id = "u1_u4",
            fromUserId = "u1",
            toUserId = "u4",
            fromName = "Alice",
            toName = "David Lee",
            participants = listOf("u1", "u4"),
            status = "accepted"
        )
        var acceptedId = ""
        var declinedOrRemovedIds = mutableListOf<String>()

        composeTestRule.setContent {
            ElifesTheme {
                FriendsAndSearchScreen(
                    currentUserId = "u1",
                    searchQuery = "",
                    onSearchQueryChange = {},
                    activeUsersState = UiState.Success(listOf(bob)),
                    postsState = UiState.Success(emptyList()),
                    friendRequests = listOf(incoming, outgoing, accepted),
                    followingEdges = emptyList(),
                    trendingHashtags = emptyList(),
                    observeLikeState = { flowOf(false) },
                    onSendFriendRequest = {},
                    onAcceptFriendRequest = { acceptedId = it.id },
                    onDeclineOrRemoveFriend = { declinedOrRemovedIds.add(it.id) },
                    onToggleFollow = { _, _ -> },
                    onStartChat = {},
                    onOpenUserProfile = {},
                    onLikePost = { _, _ -> },
                    onCommentPost = {},
                    onSharePost = {},
                    onEditPost = {},
                    onDeletePost = {},
                    onReportPost = {},
                    onBlockAuthor = {},
                    mutualFriendCounts = mapOf("u2" to 2)
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("2 mutual friends").assertIsDisplayed()

        composeTestRule.onNodeWithText("Requests (1)").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("accept_request_u2_u1").performClick()
        composeTestRule.onNodeWithTag("decline_request_u2_u1").performClick()
        composeTestRule.onNodeWithTag("cancel_request_u1_u3").performClick()
        assertEquals("u2_u1", acceptedId)
        assertTrue(declinedOrRemovedIds.containsAll(listOf("u2_u1", "u1_u3")))

        composeTestRule.onNodeWithText("Friends (1)").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("remove_friend_u1_u4").performClick()
        assertTrue(declinedOrRemovedIds.contains("u1_u4"))
    }

    @Test
    fun `other user profile displays mutual friends section`() {
        val bob = UserProfile(userId = "u2", username = "bob", fullName = "Bob Kim")
        val charlie = UserProfile(userId = "u3", username = "charlie", fullName = "Charlie Diaz")

        composeTestRule.setContent {
            ElifesTheme {
                ProfileScreen(
                    profile = bob,
                    privateInfo = null,
                    isOwnProfile = false,
                    isAdmin = false,
                    isFriend = false,
                    isFollowing = false,
                    darkModeEnabled = false,
                    userPosts = emptyList(),
                    blockedUsers = emptyList(),
                    observeLikeState = { flowOf(false) },
                    onCompressImage = { _, _ -> null },
                    onSaveProfile = { _, _, _, _, _, _, _ -> },
                    onUpdateSettings = { _, _, _ -> },
                    onUnblockUser = {},
                    onOpenAdminDashboard = {},
                    onSignOut = {},
                    onSendFriendRequest = {},
                    onToggleFollow = { _, _ -> },
                    onMessageUser = {},
                    onBlockUser = {},
                    onReportUser = {},
                    onLikePost = { _, _ -> },
                    onCommentPost = {},
                    onSharePost = {},
                    onEditPost = {},
                    onDeletePost = {},
                    onReportPost = {},
                    onHashtagClick = {},
                    mutualFriends = listOf(charlie)
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_list").performScrollToNode(hasText("1 Mutual Friend"))
        composeTestRule.onNodeWithText("1 Mutual Friend").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_list").performScrollToNode(hasText("Charlie Diaz"))
        composeTestRule.onNodeWithText("Charlie Diaz").assertIsDisplayed()
    }
}
