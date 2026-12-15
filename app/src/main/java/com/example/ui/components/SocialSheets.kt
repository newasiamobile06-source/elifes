package com.example.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import com.example.data.model.Comment
import com.example.data.model.Post
import com.example.data.model.PostMediaType
import com.example.data.model.PostVisibility
import com.example.data.model.UiState
import com.example.util.MediaUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateOrEditPostSheet(
    editingPost: Post? = null,
    defaultMediaType: PostMediaType = PostMediaType.TEXT,
    isBusy: Boolean,
    onCompressImage: suspend (android.content.Context, android.net.Uri) -> String?,
    onDismiss: () -> Unit,
    onSubmit: (content: String, mediaUrl: String?, mediaType: PostMediaType, visibility: PostVisibility) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var content by remember(editingPost) { mutableStateOf(editingPost?.content ?: "") }
    var mediaUrl by remember(editingPost) { mutableStateOf(editingPost?.mediaUrl ?: "") }
    var mediaType by remember(editingPost, defaultMediaType) {
        mutableStateOf(editingPost?.resolvedMediaType ?: defaultMediaType)
    }
    var visibility by remember(editingPost) {
        mutableStateOf(editingPost?.resolvedVisibility ?: PostVisibility.PUBLIC)
    }
    var isProcessingImage by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingImage = true
                val compressed = onCompressImage(context, uri)
                if (compressed != null) {
                    mediaUrl = compressed
                    mediaType = PostMediaType.IMAGE
                }
                isProcessingImage = false
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            mediaUrl = uri.toString()
            if (mediaType != PostMediaType.REEL) {
                mediaType = PostMediaType.VIDEO
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                text = when {
                    editingPost != null -> "Edit Post"
                    mediaType == PostMediaType.REEL -> "Create Short Reel"
                    else -> "Create Post"
                },
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PostMediaType.entries.forEach { type ->
                    FilterChip(
                        selected = mediaType == type,
                        onClick = { mediaType = type },
                        label = { Text(type.raw.replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = content,
                onValueChange = { if (it.length <= 2000) content = it },
                label = { Text("Share an update, thoughts, or #hashtags...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 100.dp)
                    .testTag("post_content_input"),
                maxLines = 6,
                supportingText = { Text("${content.length} / 2000") }
            )

            if (mediaType != PostMediaType.TEXT) {
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (mediaType == PostMediaType.IMAGE) {
                        OutlinedButton(
                            onClick = {
                                imagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Pick Photo")
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                videoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            }
                        ) {
                            Icon(Icons.Filled.VideoLibrary, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Pick Video")
                        }
                    }
                    if (mediaUrl.isNotBlank()) {
                        TextButton(onClick = { mediaUrl = "" }) {
                            Text("Clear media")
                        }
                    }
                }

                if (!mediaUrl.startsWith("data:image/")) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = mediaUrl,
                        onValueChange = { mediaUrl = it },
                        label = {
                            Text(
                                if (mediaType == PostMediaType.IMAGE) "Or paste image URL (https://...)"
                                else "Video URL (https://...mp4) or picked video"
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if ((mediaType == PostMediaType.VIDEO || mediaType == PostMediaType.REEL) &&
                        mediaUrl.startsWith("content://")
                    ) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Device-local video selected. Cross-device video upload needs Firebase Storage; paste an https:// video URL for all members to stream.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Spacer(Modifier.height(8.dp))
                    VerveImage(
                        model = mediaUrl,
                        contentDescription = "Selected photo preview",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = visibility == PostVisibility.PUBLIC,
                        onClick = { visibility = PostVisibility.PUBLIC },
                        label = { Text("Public") }
                    )
                    FilterChip(
                        selected = visibility == PostVisibility.FRIENDS,
                        onClick = { visibility = PostVisibility.FRIENDS },
                        label = { Text("Friends") }
                    )
                }

                Button(
                    onClick = {
                        onSubmit(
                            content,
                            mediaUrl.takeIf { mediaType != PostMediaType.TEXT && it.isNotBlank() },
                            mediaType,
                            visibility
                        )
                    },
                    enabled = !isBusy && !isProcessingImage &&
                        (content.isNotBlank() || (mediaType != PostMediaType.TEXT && mediaUrl.isNotBlank())),
                    modifier = Modifier.testTag("publish_post_button")
                ) {
                    if (isBusy || isProcessingImage) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(if (editingPost != null) "Save" else "Publish")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsSheet(
    post: Post,
    commentsState: UiState<List<Comment>>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onSubmitComment: (content: String, replyTo: Comment?) -> Unit,
    onDeleteComment: (String) -> Unit,
    onReportComment: (Comment) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<Comment?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "Comments (${post.commentsCount})",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(8.dp))
            HorizontalDivider()

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 360.dp)
            ) {
                when (commentsState) {
                    is UiState.Loading -> LoadingStateBox("Loading comments...")
                    is UiState.Error -> ErrorStateCard(commentsState.message)
                    is UiState.Success -> {
                        val comments = commentsState.data
                        if (comments.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "No comments yet. Start the conversation!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(vertical = 10.dp)
                            ) {
                                items(comments, key = { it.id }) { comment ->
                                    val isReply = comment.parentCommentId.isNotBlank()
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = if (isReply) 28.dp else 0.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        VerveAvatar(
                                            avatarUrl = comment.authorAvatar,
                                            fullName = comment.authorName,
                                            size = 34.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = comment.authorName,
                                                        style = MaterialTheme.typography.labelLarge
                                                    )
                                                    Text(
                                                        text = MediaUtils.formatRelativeTime(comment.createdAt),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (comment.replyToName.isNotBlank()) {
                                                    Text(
                                                        text = "Replying to ${comment.replyToName}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = comment.content,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    TextButton(onClick = { replyTarget = comment }) {
                                                        Icon(
                                                            Icons.AutoMirrored.Filled.Reply,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Reply")
                                                    }
                                                    if (comment.authorId == currentUserId) {
                                                        IconButton(onClick = { onDeleteComment(comment.id) }) {
                                                            Icon(
                                                                Icons.Filled.Delete,
                                                                contentDescription = "Delete comment",
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    } else {
                                                        IconButton(onClick = { onReportComment(comment) }) {
                                                            Icon(
                                                                Icons.Filled.Flag,
                                                                contentDescription = "Report comment",
                                                                modifier = Modifier.size(18.dp)
                                                            )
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

            if (replyTarget != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Replying to ${replyTarget?.authorName}",
                            style = MaterialTheme.typography.labelMedium
                        )
                        IconButton(onClick = { replyTarget = null }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel reply", modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 1000) draft = it },
                    placeholder = { Text("Write a comment...") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("comment_input")
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val trimmed = draft.trim()
                        if (trimmed.isNotEmpty()) {
                            onSubmitComment(trimmed, replyTarget)
                            draft = ""
                            replyTarget = null
                        }
                    },
                    enabled = draft.isNotBlank(),
                    modifier = Modifier.testTag("submit_comment_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send comment")
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun SharePostDialog(
    post: Post,
    onDismiss: () -> Unit,
    onConfirmShare: (String) -> Unit
) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share Post") },
        text = {
            Column {
                Text(
                    text = "Sharing ${post.authorName}'s post to your feed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 500) note = it },
                    label = { Text("Add a thought (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirmShare(note) }) {
                Text("Share Now")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ReportDialog(
    targetLabel: String,
    onDismiss: () -> Unit,
    onSubmitReport: (reason: String, details: String) -> Unit
) {
    val reasons = listOf("Spam or scam", "Harassment or hate", "Inappropriate content", "Impersonation")
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report $targetLabel") },
        text = {
            Column {
                reasons.forEach { reason ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason }
                        )
                        Text(reason, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = details,
                    onValueChange = { if (it.length <= 1000) details = it },
                    label = { Text("Additional details (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmitReport(selectedReason, details) }) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
