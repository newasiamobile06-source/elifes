package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Post
import com.example.data.model.SafetyReport
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.VerveAvatar
import com.example.util.MediaUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminDashboardScreen(
    usersState: UiState<List<UserProfile>>,
    postsState: UiState<List<Post>>,
    reportsState: UiState<List<SafetyReport>>,
    onUpdateUserStatus: (userId: String, status: String) -> Unit,
    onUpdatePostStatus: (postId: String, status: String) -> Unit,
    onResolveReport: (reportId: String, status: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }

    val users = (usersState as? UiState.Success)?.data ?: emptyList()
    val posts = (postsState as? UiState.Success)?.data ?: emptyList()
    val reports = (reportsState as? UiState.Success)?.data ?: emptyList()

    val pendingReportsCount = reports.count { it.status == "pending" }
    val suspendedUsersCount = users.count { it.accountStatus != "active" }
    val removedPostsCount = posts.count { it.status == "removed" }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Icon(
                    Icons.Filled.AdminPanelSettings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Admin Moderation Center", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Server-protected governance & analytics",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Analytics Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnalyticsCard("Users", "${users.size}", "$suspendedUsersCount restricted", Modifier.weight(1f))
            AnalyticsCard("Posts", "${posts.size}", "$removedPostsCount removed", Modifier.weight(1f))
            AnalyticsCard("Reports", "$pendingReportsCount", "${reports.size} total", Modifier.weight(1f))
        }

        val tabs = listOf("Reports ($pendingReportsCount)", "Users (${users.size})", "Posts (${posts.size})")
        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        when (selectedTab) {
            0 -> {
                when (reportsState) {
                    is UiState.Loading -> LoadingStateBox("Loading reports...")
                    is UiState.Error -> ErrorStateCard(reportsState.message)
                    is UiState.Success -> {
                        if (reports.isEmpty()) {
                            EmptyStateCard("No safety reports", "Reported posts, comments, and users appear here.")
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(reports, key = { it.id }) { report ->
                                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "${report.targetType.uppercase()} · ${report.reason}",
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                                Text(
                                                    text = report.status.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (report.status == "pending") MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
                                                )
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text("Reported by ${report.reporterName} · ${MediaUtils.formatRelativeTime(report.createdAt)}", style = MaterialTheme.typography.bodySmall)
                                            if (report.details.isNotBlank()) {
                                                Spacer(Modifier.height(4.dp))
                                                Text(report.details, style = MaterialTheme.typography.bodyMedium)
                                            }
                                            if (report.status == "pending") {
                                                Spacer(Modifier.height(10.dp))
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    if (report.targetType == "post") {
                                                        Button(
                                                            onClick = {
                                                                onUpdatePostStatus(report.targetId, "removed")
                                                                onResolveReport(report.id, "resolved")
                                                            },
                                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                                        ) {
                                                            Text("Remove Post")
                                                        }
                                                    }
                                                    if (report.targetOwnerId.isNotBlank()) {
                                                        OutlinedButton(
                                                            onClick = {
                                                                onUpdateUserStatus(report.targetOwnerId, "suspended")
                                                                onResolveReport(report.id, "resolved")
                                                            }
                                                        ) {
                                                            Text("Suspend User")
                                                        }
                                                    }
                                                    OutlinedButton(onClick = { onResolveReport(report.id, "resolved") }) {
                                                        Icon(Icons.Filled.CheckCircle, contentDescription = null)
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Resolve")
                                                    }
                                                    TextButton(onClick = { onResolveReport(report.id, "dismissed") }) {
                                                        Text("Dismiss")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                when (usersState) {
                    is UiState.Loading -> LoadingStateBox("Loading users...")
                    is UiState.Error -> ErrorStateCard(usersState.message)
                    is UiState.Success -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(users, key = { it.userId }) { user ->
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            VerveAvatar(avatarUrl = user.avatarUrl, fullName = user.fullName, size = 44.dp)
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(user.fullName, style = MaterialTheme.typography.titleSmall)
                                                Text("@${user.username} · ${user.accountStatus.uppercase()}", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (user.accountStatus != "active") {
                                                Button(onClick = { onUpdateUserStatus(user.userId, "active") }) {
                                                    Icon(Icons.Filled.Restore, contentDescription = null)
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Activate")
                                                }
                                            }
                                            if (user.accountStatus != "suspended") {
                                                OutlinedButton(onClick = { onUpdateUserStatus(user.userId, "suspended") }) {
                                                    Icon(Icons.Filled.Gavel, contentDescription = null)
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Suspend")
                                                }
                                            }
                                            if (user.accountStatus != "banned") {
                                                Button(
                                                    onClick = { onUpdateUserStatus(user.userId, "banned") },
                                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                                ) {
                                                    Text("Ban")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                when (postsState) {
                    is UiState.Loading -> LoadingStateBox("Loading posts...")
                    is UiState.Error -> ErrorStateCard(postsState.message)
                    is UiState.Success -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(posts, key = { it.id }) { post ->
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(post.authorName, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = post.status.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (post.status == "active") MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = post.content.ifBlank { "[Media post: ${post.mediaType}]" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        if (post.status == "active") {
                                            Button(
                                                onClick = { onUpdatePostStatus(post.id, "removed") },
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                            ) {
                                                Icon(Icons.Filled.DeleteForever, contentDescription = null)
                                                Spacer(Modifier.width(4.dp))
                                                Text("Remove Content")
                                            }
                                        } else {
                                            OutlinedButton(onClick = { onUpdatePostStatus(post.id, "active") }) {
                                                Icon(Icons.Filled.Restore, contentDescription = null)
                                                Spacer(Modifier.width(4.dp))
                                                Text("Restore Post")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}
