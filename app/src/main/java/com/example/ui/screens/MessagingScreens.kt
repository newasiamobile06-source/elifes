package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.VerveAvatar
import com.example.ui.components.VerveImage
import com.example.util.MediaUtils
import kotlinx.coroutines.launch

@Composable
fun ConversationsScreen(
    currentUserId: String,
    conversationsState: UiState<List<Conversation>>,
    activeUsers: List<UserProfile>,
    onOpenConversation: (Conversation) -> Unit,
    onStartNewChat: (UserProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    var showNewChatPicker by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewChatPicker = true },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Filled.AddComment, contentDescription = "Start new message")
            }
        }
    ) { innerPadding ->
        when (conversationsState) {
            is UiState.Loading -> LoadingStateBox("Loading chats...", Modifier.padding(innerPadding))
            is UiState.Error -> ErrorStateCard(conversationsState.message, Modifier.padding(innerPadding))
            is UiState.Success -> {
                val list = conversationsState.data
                if (list.isEmpty()) {
                    EmptyStateCard(
                        title = "No messages yet",
                        subtitle = "Start a private 1-to-1 conversation with anyone on Elifes.",
                        actionLabel = "New Message",
                        onAction = { showNewChatPicker = true },
                        modifier = Modifier.padding(innerPadding)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(list, key = { it.id }) { conv ->
                            val otherId = conv.participantIds.firstOrNull { it != currentUserId } ?: ""
                            val otherName = conv.participantNames[otherId] ?: "Member"
                            val otherAvatar = conv.participantAvatars[otherId]
                            val isUnread = currentUserId in conv.unreadBy

                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isUnread) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenConversation(conv) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    VerveAvatar(avatarUrl = otherAvatar, fullName = otherName, size = 48.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = otherName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold
                                            )
                                            Text(
                                                text = MediaUtils.formatRelativeTime(conv.updatedAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = conv.lastMessage.ifBlank { "Tap to chat" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isUnread) {
                                        Spacer(Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.secondary)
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

    if (showNewChatPicker) {
        val candidates = activeUsers.filter { it.userId != currentUserId }
        AlertDialog(
            onDismissRequest = { showNewChatPicker = false },
            title = { Text("Message Someone") },
            text = {
                if (candidates.isEmpty()) {
                    Text("No other active members available yet.")
                } else {
                    LazyColumn(
                        modifier = Modifier.height(260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(candidates, key = { it.userId }) { person ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        showNewChatPicker = false
                                        onStartNewChat(person)
                                    }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VerveAvatar(avatarUrl = person.avatarUrl, fullName = person.fullName, size = 40.dp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(person.fullName, style = MaterialTheme.typography.titleSmall)
                                    Text("@${person.username}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNewChatPicker = false }) { Text("Close") }
            }
        )
    }
}

@Composable
fun ChatDetailScreen(
    currentUserId: String,
    recipient: UserProfile,
    messagesState: UiState<List<ChatMessage>>,
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onCompressImage: (suspend (Context, Uri) -> String?)? = null,
    onSendMessageWithMedia: ((text: String, imageUrl: String?) -> Unit)? = null
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var draft by remember { mutableStateOf("") }
    var pendingImage by remember { mutableStateOf<String?>(null) }
    var isProcessingImage by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && onCompressImage != null) {
            scope.launch {
                isProcessingImage = true
                pendingImage = onCompressImage(context, uri)
                isProcessingImage = false
            }
        }
    }

    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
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
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to conversations")
                }
                VerveAvatar(avatarUrl = recipient.avatarUrl, fullName = recipient.fullName, size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(recipient.fullName, style = MaterialTheme.typography.titleMedium)
                    Text("@${recipient.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                is UiState.Loading -> LoadingStateBox("Loading chat...")
                is UiState.Error -> ErrorStateCard(messagesState.message)
                is UiState.Success -> {
                    if (messages.isEmpty()) {
                        EmptyStateCard(
                            title = "Say hello to ${recipient.fullName}",
                            subtitle = "Messages and photos sent here update in real time."
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                val isMine = msg.senderId == currentUserId
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(
                                            topStart = 18.dp,
                                            topEnd = 18.dp,
                                            bottomStart = if (isMine) 18.dp else 4.dp,
                                            bottomEnd = if (isMine) 4.dp else 18.dp
                                        ),
                                        color = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.widthIn(max = 290.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                            if (msg.imageUrl.isNotBlank()) {
                                                VerveImage(
                                                    model = msg.imageUrl,
                                                    contentDescription = "Shared photo",
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(180.dp)
                                                        .clip(RoundedCornerShape(12.dp)),
                                                    contentScale = ContentScale.Crop
                                                )
                                                if (msg.text.isNotBlank()) {
                                                    Spacer(Modifier.height(6.dp))
                                                }
                                            }
                                            if (msg.text.isNotBlank()) {
                                                Text(
                                                    text = msg.text,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = buildString {
                                                    append(MediaUtils.formatRelativeTime(msg.createdAt))
                                                    if (isMine && msg.read) {
                                                        append(" · Seen")
                                                    }
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isMine) {
                                                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                                                }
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

        if (pendingImage != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VerveImage(
                            model = pendingImage,
                            contentDescription = "Selected photo attachment",
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Photo attached", style = MaterialTheme.typography.labelLarge)
                    }
                    IconButton(onClick = { pendingImage = null }) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove photo")
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onCompressImage != null) {
                    IconButton(
                        onClick = {
                            imagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isProcessingImage,
                        modifier = Modifier.testTag("attach_chat_image_button")
                    ) {
                        if (isProcessingImage) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                Icons.Filled.Image,
                                contentDescription = "Attach image",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 2000) draft = it },
                    placeholder = { Text("Message ${recipient.fullName}...") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )
                Spacer(Modifier.width(8.dp))
                val canSend = (draft.isNotBlank() || pendingImage != null) && !isProcessingImage
                IconButton(
                    onClick = {
                        val trimmed = draft.trim()
                        val img = pendingImage
                        if (trimmed.isNotEmpty() || img != null) {
                            if (onSendMessageWithMedia != null) {
                                onSendMessageWithMedia(trimmed, img)
                            } else if (trimmed.isNotEmpty()) {
                                onSendMessage(trimmed)
                            }
                            draft = ""
                            pendingImage = null
                        }
                    },
                    enabled = canSend,
                    modifier = Modifier.testTag("send_message_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send message",
                        tint = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
