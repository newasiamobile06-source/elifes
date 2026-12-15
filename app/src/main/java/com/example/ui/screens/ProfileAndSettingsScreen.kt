package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.BlockedUser
import com.example.data.model.Post
import com.example.data.model.PostMediaType
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PostCard
import com.example.ui.components.VerveAvatar
import com.example.ui.components.VerveImage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    privateInfo: UserPrivateInfo?,
    isOwnProfile: Boolean,
    isAdmin: Boolean,
    isFriend: Boolean,
    isFollowing: Boolean,
    darkModeEnabled: Boolean,
    userPosts: List<Post>,
    blockedUsers: List<BlockedUser>,
    observeLikeState: (String) -> Flow<Boolean>,
    onBack: (() -> Unit)? = null,
    onCompressImage: suspend (Context, Uri) -> String?,
    onSaveProfile: (
        fullName: String,
        username: String,
        bio: String,
        location: String,
        avatarUrl: String,
        coverUrl: String,
        privateAccount: Boolean
    ) -> Unit,
    onUpdateSettings: (darkMode: Boolean, allowFriendRequests: Boolean, showActivityStatus: Boolean) -> Unit,
    onUnblockUser: (String) -> Unit,
    onOpenAdminDashboard: () -> Unit,
    onSignOut: () -> Unit,
    onSendFriendRequest: (UserProfile) -> Unit,
    onToggleFollow: (UserProfile, Boolean) -> Unit,
    onMessageUser: (UserProfile) -> Unit,
    onBlockUser: (UserProfile) -> Unit,
    onReportUser: (UserProfile) -> Unit,
    onLikePost: (Post, Boolean) -> Unit,
    onCommentPost: (Post) -> Unit,
    onSharePost: (Post) -> Unit,
    onEditPost: (Post) -> Unit,
    onDeletePost: (Post) -> Unit,
    onReportPost: (Post) -> Unit,
    onHashtagClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    mutualFriends: List<UserProfile> = emptyList(),
    onOpenMutualFriend: (String) -> Unit = {}
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    var showEditSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }

    if (profile == null) {
        EmptyStateCard(
            title = "Loading profile...",
            subtitle = "Setting up your Elifes identity."
        )
        return
    }

    val photoPosts = remember(userPosts) {
        userPosts.filter { it.resolvedMediaType == PostMediaType.IMAGE && it.mediaUrl.isNotBlank() }
    }
    val videoPosts = remember(userPosts) {
        userPosts.filter { it.resolvedMediaType == PostMediaType.VIDEO || it.resolvedMediaType == PostMediaType.REEL }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("profile_list"),
        contentPadding = PaddingValues(bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Cover + Avatar Header
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    VerveImage(
                        model = profile.coverUrl,
                        contentDescription = "${profile.fullName} cover photo",
                        fallbackRes = R.drawable.img_default_cover,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp),
                        contentScale = ContentScale.Crop
                    )
                    if (onBack != null) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                        ) {
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                    if (isOwnProfile) {
                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .testTag("profile_settings_button")
                        ) {
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)) {
                                Icon(
                                    Icons.Filled.Settings,
                                    contentDescription = "Privacy and app settings",
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                }

                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        VerveAvatar(
                            avatarUrl = profile.avatarUrl,
                            fullName = profile.fullName,
                            size = 86.dp,
                            showRing = true,
                            modifier = Modifier.offset(y = (-34).dp)
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 10.dp)
                        ) {
                            if (isOwnProfile) {
                                OutlinedButton(
                                    onClick = { showEditSheet = true },
                                    modifier = Modifier.testTag("edit_profile_button")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Edit Profile")
                                }
                                if (isAdmin) {
                                    Button(
                                        onClick = onOpenAdminDashboard,
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                        modifier = Modifier.testTag("admin_dashboard_button")
                                    ) {
                                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Admin")
                                    }
                                }
                            } else {
                                OutlinedButton(onClick = { onToggleFollow(profile, isFollowing) }) {
                                    Text(if (isFollowing) "Following" else "Follow")
                                }
                                if (!isFriend) {
                                    Button(onClick = { onSendFriendRequest(profile) }) {
                                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add")
                                    }
                                } else {
                                    Button(onClick = { onMessageUser(profile) }) {
                                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Message")
                                    }
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = profile.fullName,
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = if (profile.privateAccount) Icons.Filled.Lock else Icons.Filled.Public,
                            contentDescription = if (profile.privateAccount) "Private account" else "Public account",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "@${profile.username}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (profile.isSuspendedOrBanned) {
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Account ${profile.accountStatus.uppercase()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (profile.bio.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(text = profile.bio, style = MaterialTheme.typography.bodyLarge)
                    }
                    if (profile.location.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = profile.location,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            StatPill("Followers", profile.followersCount)
                            StatPill("Following", profile.followingCount)
                            StatPill("Friends", profile.friendsCount)
                        }
                    }

                    if (!isOwnProfile && mutualFriends.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (mutualFriends.size == 1) "1 Mutual Friend" else "${mutualFriends.size} Mutual Friends",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(mutualFriends, key = { it.userId }) { mutual ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { onOpenMutualFriend(mutual.userId) }
                                        .padding(end = 6.dp)
                                ) {
                                    VerveAvatar(
                                        avatarUrl = mutual.avatarUrl,
                                        fullName = mutual.fullName,
                                        size = 30.dp
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = mutual.fullName,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }

                    if (!isOwnProfile) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { onReportUser(profile) }) {
                                Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Report User")
                            }
                            TextButton(onClick = { onBlockUser(profile) }) {
                                Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Block User")
                            }
                        }
                    }
                }
            }
        }

        // Posts / Photos / Videos Tabs
        item {
            val tabLabels = listOf(
                "Posts (${userPosts.size})",
                "Photos (${photoPosts.size})",
                "Videos (${videoPosts.size})"
            )
            TabRow(selectedTabIndex = selectedTab) {
                tabLabels.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, style = MaterialTheme.typography.labelLarge) }
                    )
                }
            }
        }

        if (profile.privateAccount && !isOwnProfile && !isFriend) {
            item {
                EmptyStateCard(
                    title = "Private Account",
                    subtitle = "Add ${profile.fullName} as a friend to see their posts, photos, and videos."
                )
            }
        } else {
            val displayedPosts = when (selectedTab) {
                1 -> photoPosts
                2 -> videoPosts
                else -> userPosts
            }
            if (displayedPosts.isEmpty()) {
                item {
                    val emptyLabel = when (selectedTab) {
                        1 -> "No photos yet"
                        2 -> "No videos or reels yet"
                        else -> "No posts yet"
                    }
                    EmptyStateCard(
                        title = emptyLabel,
                        subtitle = if (isOwnProfile) "Share your first update from the Home feed." else "${profile.fullName} hasn't shared anything in this tab yet."
                    )
                }
            } else if (selectedTab == 1) {
                val chunked = photoPosts.chunked(2)
                items(chunked, key = { row -> row.joinToString("_") { it.id } }) { rowItems ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { photo ->
                            VerveImage(
                                model = photo.mediaUrl,
                                contentDescription = "Photo by ${profile.fullName}",
                                modifier = Modifier
                                    .weight(1f)
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(displayedPosts, key = { it.id }) { post ->
                    val isLiked by observeLikeState(post.id).collectAsStateWithLifecycle(initialValue = false)
                    PostCard(
                        post = post,
                        isLiked = isLiked,
                        isOwnPost = isOwnProfile,
                        onAuthorClick = {},
                        onLikeClick = { onLikePost(post, isLiked) },
                        onCommentClick = { onCommentPost(post) },
                        onShareClick = { onSharePost(post) },
                        onHashtagClick = onHashtagClick,
                        onEditClick = { onEditPost(post) },
                        onDeleteClick = { onDeletePost(post) },
                        onReportClick = { onReportPost(post) },
                        onBlockAuthorClick = { onBlockUser(profile) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }

    if (showEditSheet) {
        EditProfileSheet(
            profile = profile,
            onCompressImage = onCompressImage,
            onDismiss = { showEditSheet = false },
            onSave = { name, username, bio, location, avatar, cover, priv ->
                onSaveProfile(name, username, bio, location, avatar, cover, priv)
                showEditSheet = false
            }
        )
    }

    if (showSettingsSheet) {
        SettingsAndPrivacySheet(
            privateInfo = privateInfo,
            darkModeEnabled = darkModeEnabled,
            blockedUsers = blockedUsers,
            isAdmin = isAdmin,
            onDismiss = { showSettingsSheet = false },
            onUpdateSettings = onUpdateSettings,
            onUnblockUser = onUnblockUser,
            onOpenAdminDashboard = {
                showSettingsSheet = false
                onOpenAdminDashboard()
            },
            onSignOut = {
                showSettingsSheet = false
                showSignOutConfirm = true
            }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("Sign Out of Elifes?") },
            text = { Text("You can sign back in anytime with your Google account.") },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    }
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StatPill(label: String, count: Long) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = "$count", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileSheet(
    profile: UserProfile,
    onCompressImage: suspend (Context, Uri) -> String?,
    onDismiss: () -> Unit,
    onSave: (
        fullName: String,
        username: String,
        bio: String,
        location: String,
        avatarUrl: String,
        coverUrl: String,
        privateAccount: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fullName by remember(profile) { mutableStateOf(profile.fullName) }
    var username by remember(profile) { mutableStateOf(profile.username) }
    var bio by remember(profile) { mutableStateOf(profile.bio) }
    var location by remember(profile) { mutableStateOf(profile.location) }
    var avatarUrl by remember(profile) { mutableStateOf(profile.avatarUrl) }
    var coverUrl by remember(profile) { mutableStateOf(profile.coverUrl) }
    var privateAccount by remember(profile) { mutableStateOf(profile.privateAccount) }
    var isProcessingPhoto by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingPhoto = true
                onCompressImage(context, uri)?.let { avatarUrl = it }
                isProcessingPhoto = false
            }
        }
    }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingPhoto = true
                onCompressImage(context, uri)?.let { coverUrl = it }
                isProcessingPhoto = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Edit Profile", style = MaterialTheme.typography.headlineSmall)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VerveAvatar(
                    avatarUrl = avatarUrl,
                    fullName = fullName.ifBlank { profile.fullName },
                    size = 56.dp,
                    showRing = true
                )
                VerveImage(
                    model = coverUrl,
                    contentDescription = "Cover photo preview",
                    fallbackRes = R.drawable.img_default_cover,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !isProcessingPhoto,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Change Avatar")
                }
                OutlinedButton(
                    onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !isProcessingPhoto,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Change Cover")
                }
            }

            OutlinedTextField(
                value = fullName,
                onValueChange = { if (it.length <= 60) fullName = it },
                label = { Text("Full Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = username,
                onValueChange = { if (it.length <= 30) username = it },
                label = { Text("Username") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = bio,
                onValueChange = { if (it.length <= 240) bio = it },
                label = { Text("Bio") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = location,
                onValueChange = { if (it.length <= 80) location = it },
                label = { Text("Location") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Private Profile", style = MaterialTheme.typography.titleSmall)
                    Text("Only friends can see your posts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = privateAccount, onCheckedChange = { privateAccount = it })
            }

            Button(
                onClick = { onSave(fullName, username, bio, location, avatarUrl, coverUrl, privateAccount) },
                enabled = !isProcessingPhoto && fullName.isNotBlank() && username.trim().length >= 3,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isProcessingPhoto) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Save Changes")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsAndPrivacySheet(
    privateInfo: UserPrivateInfo?,
    darkModeEnabled: Boolean,
    blockedUsers: List<BlockedUser>,
    isAdmin: Boolean,
    onDismiss: () -> Unit,
    onUpdateSettings: (darkMode: Boolean, allowFriendRequests: Boolean, showActivityStatus: Boolean) -> Unit,
    onUnblockUser: (String) -> Unit,
    onOpenAdminDashboard: () -> Unit,
    onSignOut: () -> Unit
) {
    val allowRequests = privateInfo?.allowFriendRequests ?: true
    val showActivity = privateInfo?.showActivityStatus ?: true

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Settings & Privacy", style = MaterialTheme.typography.headlineSmall)

            if (privateInfo != null && privateInfo.email.isNotBlank()) {
                Text(
                    text = "Signed in as ${privateInfo.email}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.DarkMode, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("Dark Mode", style = MaterialTheme.typography.titleSmall)
                }
                Switch(
                    checked = darkModeEnabled,
                    onCheckedChange = { onUpdateSettings(it, allowRequests, showActivity) },
                    modifier = Modifier.testTag("dark_mode_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Allow Friend Requests", style = MaterialTheme.typography.titleSmall)
                    Text("Let members send you connection requests", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = allowRequests,
                    onCheckedChange = { onUpdateSettings(darkModeEnabled, it, showActivity) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Show Activity Status", style = MaterialTheme.typography.titleSmall)
                    Text("Display active status in chats", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = showActivity,
                    onCheckedChange = { onUpdateSettings(darkModeEnabled, allowRequests, it) }
                )
            }

            HorizontalDivider()
            Text("Blocked Users (${blockedUsers.size})", style = MaterialTheme.typography.titleSmall)
            if (blockedUsers.isEmpty()) {
                Text("No blocked users.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                blockedUsers.forEach { blocked ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(blocked.blockedName, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { onUnblockUser(blocked.blockedUserId) }) {
                            Text("Unblock")
                        }
                    }
                }
            }

            if (isAdmin) {
                HorizontalDivider()
                Button(
                    onClick = onOpenAdminDashboard,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open Admin Moderation Dashboard")
                }
            }

            HorizontalDivider()
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
