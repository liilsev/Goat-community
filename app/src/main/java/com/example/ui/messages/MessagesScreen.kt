package com.example.ui.messages

import com.example.data.buildConversationId
import com.example.data.SecureFiles
import com.example.data.HiddenMessages
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import com.example.notify.MessageAlerts
import androidx.compose.foundation.shape.CircleShape
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import kotlinx.coroutines.launch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Conversation
import com.example.data.DirectMessage
import com.example.data.MemberProfile
import com.example.data.UiState
import com.example.ui.components.ClearBlurGlassPanel
import com.example.ui.components.GlassAmbientBackdrop
import com.example.ui.components.MemberAvatar
import com.example.ui.components.clearGlassCard
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.glassBackdropSource
import com.example.ui.components.rememberGlassBackdropState
import com.example.ui.theme.LocalGlassTokens

@Composable
fun MessagesInboxScreen(
    conversationsState: UiState<List<Conversation>>,
    currentUserId: String,
    onOpenConversation: (Conversation) -> Unit,
    onFindPeopleClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (conversationsState) {
            is UiState.Loading -> {
                item(key = "conv_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item(key = "conv_error") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clearGlassCard(shape = RoundedCornerShape(22.dp))
                            .padding(18.dp),
                    ) {
                        Text(
                            text = conversationsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            is UiState.Success -> {
                if (conversationsState.data.isEmpty()) {
                    item(key = "conv_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clearGlassCard(shape = RoundedCornerShape(28.dp), elevated = true)
                                .padding(28.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ChatBubbleOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                                Text(
                                    text = "No messages yet",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Search for fellow Goat Community members, visit their profile, and start a 1-on-1 chat.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Button(
                                    onClick = onFindPeopleClick,
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("empty_messages_find_people"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Find Members")
                                }
                            }
                        }
                    }
                } else {
                    item(key = "conv_header") {
                        Text(
                            text = "Direct Messages",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }

                    items(conversationsState.data, key = { it.id }) { conversation ->
                        val otherName = conversation.otherUserName(currentUserId)
                        val otherHandle = conversation.otherUserHandle(currentUserId)
                        val unread = MessageAlerts.isUnread(conversation, currentUserId)
                        val hidden = HiddenMessages.isPreviewHidden(
                            currentUserId, conversation.id, conversation.lastMessageAt?.toDate()?.time ?: 0L,
                        )
                        val preview = if (hidden) {
                            "Message deleted"
                        } else if (conversation.lastSenderId == currentUserId) {
                            "You: ${conversation.lastMessageText}"
                        } else {
                            conversation.lastMessageText
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clearGlassCard(shape = RoundedCornerShape(22.dp))
                                .clickable { onOpenConversation(conversation) }
                                .testTag("conversation_card_${conversation.id}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                MemberAvatar(name = otherName, size = 48.dp, userId = conversation.otherUserId(currentUserId))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = otherName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = formatRelativeTime(conversation.lastMessageAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (otherHandle.isNotBlank()) {
                                        Text(
                                            text = otherHandle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = preview.ifBlank { "Tap to open chat" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal,
                                        color = if (unread) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (unread) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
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

@Composable
fun DirectChatScreen(
    target: MemberProfile,
    messagesState: UiState<List<DirectMessage>>,
    currentUserId: String,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onVisitProfile: () -> Unit,
    onSendMessage: (String, () -> Unit) -> Unit,
    onSendImageMessage: (imageBase64: String, caption: String, onSuccess: () -> Unit) -> Unit,
    onSendVoiceMessage: (audioBase64: String, durationSec: Int, onSuccess: () -> Unit) -> Unit,
    onLoadVoiceAudio: suspend (DirectMessage) -> Result<String>,
    onNotice: (String) -> Unit,
    onDeleteForEveryone: (DirectMessage, Boolean) -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val backdropState = rememberGlassBackdropState()
    val listState = rememberLazyListState()
    val tokens = LocalGlassTokens.current

    var messageDraft by remember { mutableStateOf("") }
    var showEmojiPicker by remember { mutableStateOf(false) }
    var pendingImageBase64 by remember { mutableStateOf<String?>(null) }
    var isEncodingImage by remember { mutableStateOf(false) }
    var viewerMessage by remember { mutableStateOf<DirectMessage?>(null) }
    var inlineNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(inlineNotice) {
        if (inlineNotice != null) {
            kotlinx.coroutines.delay(3200L)
            inlineNotice = null
        }
    }

    val showNotice: (String) -> Unit = { msg ->
        inlineNotice = msg
        onNotice(msg)
    }

    // Voice recorder + player lifecycle
    val voiceRecorder = remember(context) { com.example.data.VoiceRecorder(context) }
    val voicePlayer = remember(context) { com.example.data.VoicePlayer(context) }
    var isRecording by remember { mutableStateOf(false) }
    var recordElapsedSec by remember { mutableStateOf(0) }
    var recordAmplitudes by remember { mutableStateOf(List(16) { 0.14f }) }

    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var loadingVoiceMessageId by remember { mutableStateOf<String?>(null) }
    var playingProgress by remember { mutableStateOf(0f) }
    var playingElapsedSec by remember { mutableStateOf(0) }

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            voiceRecorder.cancel()
            voicePlayer.stop()
        }
    }

    val stopAndSendVoice: () -> Unit = {
        if (isRecording) {
            isRecording = false
            scope.launch {
                voiceRecorder.stopAndEncode()
                    .onSuccess { clip ->
                        onSendVoiceMessage(clip.audio, clip.durationSec) {}
                    }
                    .onFailure { err ->
                        showNotice(err.message ?: "Could not save voice note.")
                    }
            }
        }
    }

    val startRecording: () -> Unit = {
        voicePlayer.stop()
        playingMessageId = null
        showEmojiPicker = false
        voiceRecorder.start()
            .onSuccess {
                isRecording = true
                recordElapsedSec = 0
                recordAmplitudes = List(16) { 0.14f }
            }
            .onFailure {
                showNotice("Microphone unavailable on this device.")
            }
    }

    // Android silences the microphone once the screen goes off, so keep it on while recording.
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(isRecording) {
        view.keepScreenOn = isRecording
        onDispose { view.keepScreenOn = false }
    }

    // Live amplitude & elapsed timer ticker while recording
    LaunchedEffect(isRecording) {
        while (isRecording) {
            recordElapsedSec = voiceRecorder.elapsedSeconds()
            val amp = voiceRecorder.pollAmplitude()
            recordAmplitudes = recordAmplitudes.drop(1) + amp
            kotlinx.coroutines.delay(140L)
        }
    }

    // Smooth playback progress ticker while playing a voice bubble
    LaunchedEffect(playingMessageId) {
        while (playingMessageId != null) {
            playingProgress = voicePlayer.progressFraction()
            playingElapsedSec = voicePlayer.currentPositionSec()
            kotlinx.coroutines.delay(150L)
        }
    }

    val audioPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startRecording()
        } else {
            showNotice("Allow microphone access to record voice messages.")
        }
    }

    val photoPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null && context.contentResolver.getType(uri)?.startsWith("video/") == true) {
            if (SecureFiles.videoFits(context, uri)) {
                pendingImageBase64 = SecureFiles.pickedVideo(uri)
                showEmojiPicker = false
            } else {
                showNotice("Videos can be up to 90 MB.")
            }
        } else if (uri != null) {
            scope.launch {
                isEncodingImage = true
                com.example.data.ImageEncoder.encodeUriToBase64(context, uri)
                    .onSuccess { base64 ->
                        pendingImageBase64 = base64
                        showEmojiPicker = false
                    }
                    .onFailure { err ->
                        showNotice(err.message ?: "Could not attach selected picture.")
                    }
                isEncodingImage = false
            }
        }
    }

    var messageToDelete by remember { mutableStateOf<DirectMessage?>(null) }
    val convId = buildConversationId(currentUserId, target.userId)
    val allMessages = (messagesState as? UiState.Success)?.data.orEmpty()
    val messagesList = allMessages.filterNot { HiddenMessages.isHidden(currentUserId, convId, it.id) }
    LaunchedEffect(messagesList.size) {
        if (messagesList.isNotEmpty()) {
            listState.animateScrollToItem(messagesList.lastIndex)
        }
    }

    val canSend = (messageDraft.trim().isNotEmpty() || pendingImageBase64 != null) && !isSubmitting && !isEncodingImage

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        // Source layer: ambient backdrop + scrollable messages
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassBackdropSource(backdropState),
        ) {
            GlassAmbientBackdrop()

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 78.dp,
                    bottom = if (showEmojiPicker) 320.dp else if (pendingImageBase64 != null) 186.dp else 104.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (messagesState) {
                    is UiState.Loading -> {
                        item(key = "chat_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 40.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    is UiState.Error -> {
                        item(key = "chat_error") {
                            Text(
                                text = messagesState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }

                    is UiState.Success -> {
                        if (messagesList.isEmpty()) {
                            item(key = "chat_empty") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 32.dp)
                                        .clearGlassCard(shape = RoundedCornerShape(24.dp))
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        MemberAvatar(name = target.displayName.ifBlank { "Goat Member" }, size = 56.dp, userId = target.userId)
                                        Text(
                                            text = "Say hi to ${target.displayName.ifBlank { "this member" }}!",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "Send texts, emojis, pictures, or voice notes privately.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        } else {
                            items(messagesList, key = { it.id }) { msg ->
                                val isPlayingThis = playingMessageId == msg.id
                                val isLoadingThis = loadingVoiceMessageId == msg.id
                                DirectMessageBubble(
                                    message = msg,
                                    isMine = msg.senderId == currentUserId,
                                    isPlaying = isPlayingThis,
                                    isLoadingVoice = isLoadingThis,
                                    playbackProgress = if (isPlayingThis) playingProgress else 0f,
                                    playbackElapsedSec = if (isPlayingThis) playingElapsedSec else 0,
                                    onImageClick = { viewerMessage = msg },
                                    onLongPress = { messageToDelete = msg },
                                    onToggleVoicePlay = {
                                        if (isPlayingThis) {
                                            voicePlayer.stop()
                                            playingMessageId = null
                                            playingProgress = 0f
                                            playingElapsedSec = 0
                                        } else if (voicePlayer.hasCachedClip(msg.id)) {
                                            voicePlayer.play(
                                                messageId = msg.id,
                                                audioBase64 = null,
                                                onPrepared = {
                                                    playingMessageId = msg.id
                                                    playingProgress = 0f
                                                    playingElapsedSec = 0
                                                },
                                                onCompleted = {
                                                    playingMessageId = null
                                                    playingProgress = 0f
                                                    playingElapsedSec = 0
                                                },
                                                onError = { err ->
                                                    playingMessageId = null
                                                    showNotice(err)
                                                },
                                            )
                                        } else if (msg.audioBase64.isNotBlank() && !SecureFiles.isRef(msg.audioBase64)) {
                                            voicePlayer.play(
                                                messageId = msg.id,
                                                audioBase64 = msg.audioBase64,
                                                onPrepared = {
                                                    playingMessageId = msg.id
                                                    playingProgress = 0f
                                                    playingElapsedSec = 0
                                                },
                                                onCompleted = {
                                                    playingMessageId = null
                                                    playingProgress = 0f
                                                    playingElapsedSec = 0
                                                },
                                                onError = { err ->
                                                    playingMessageId = null
                                                    showNotice(err)
                                                },
                                            )
                                        } else {
                                            scope.launch {
                                                loadingVoiceMessageId = msg.id
                                                onLoadVoiceAudio(msg)
                                                    .onSuccess { b64 ->
                                                        loadingVoiceMessageId = null
                                                        voicePlayer.play(
                                                            messageId = msg.id,
                                                            audioBase64 = b64,
                                                            onPrepared = {
                                                                playingMessageId = msg.id
                                                                playingProgress = 0f
                                                                playingElapsedSec = 0
                                                            },
                                                            onCompleted = {
                                                                playingMessageId = null
                                                                playingProgress = 0f
                                                                playingElapsedSec = 0
                                                            },
                                                            onError = { err ->
                                                                playingMessageId = null
                                                                showNotice(err)
                                                            },
                                                        )
                                                    }
                                                    .onFailure { err ->
                                                        loadingVoiceMessageId = null
                                                        showNotice(err.message ?: "Could not load voice note.")
                                                    }
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sibling floating clear blur glass top bar
        ClearBlurGlassPanel(
            shape = RoundedCornerShape(24.dp),
            backdropState = backdropState,
            blurRadius = 24.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("chat_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onVisitProfile)
                        .padding(vertical = 4.dp, horizontal = 4.dp),
                ) {
                    MemberAvatar(name = target.displayName.ifBlank { "Goat Member" }, size = 36.dp, userId = target.userId)
                    Column {
                        Text(
                            text = target.displayName.ifBlank { "Goat Member" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = target.farmName.ifBlank { "Tap to view profile" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Sibling sticky clear blur glass rich composer (emojis, photos, voice notes)
        ClearBlurGlassPanel(
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            backdropState = backdropState,
            blurRadius = 26.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                // Pending attached picture preview
                androidx.compose.animation.AnimatedVisibility(visible = pendingImageBase64 != null) {
                    pendingImageBase64?.let { previewB64 ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, top = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(modifier = Modifier.size(68.dp)) {
                                com.example.ui.components.Base64PhotoImage(
                                    base64 = previewB64,
                                    cacheKey = "pending_${previewB64.length}",
                                    contentDescription = stringResource(R.string.cd_goat_photo),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(1.dp, tokens.specularBorderTop, RoundedCornerShape(14.dp)),
                                )
                            }
                            Text(
                                text = if (SecureFiles.isVideo(previewB64)) "Video ready to send" else "Picture ready to send",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { pendingImageBase64 = null },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("chat_remove_image"),
                            ) {
                                Icon(
                                    imageVector = androidx.compose.material.icons.Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_remove_picture),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Expandable clear-glass Emoji Picker Drawer
                androidx.compose.animation.AnimatedVisibility(visible = showEmojiPicker && !isRecording) {
                    com.example.ui.components.EmojiPickerPanel(
                        onEmojiSelected = { emoji ->
                            if (messageDraft.length + emoji.length <= 1000) {
                                messageDraft += emoji
                            }
                        },
                    )
                }

                if (isRecording) {
                    ChatRecordingBar(
                        elapsedSec = recordElapsedSec,
                        amplitudes = recordAmplitudes,
                        onCancel = {
                            isRecording = false
                            voiceRecorder.cancel()
                        },
                        onStopAndSend = stopAndSendVoice,
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        IconButton(
                            onClick = { showEmojiPicker = !showEmojiPicker },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_emoji_toggle"),
                        ) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Rounded.SentimentSatisfiedAlt,
                                contentDescription = stringResource(R.string.cd_toggle_emojis),
                                tint = if (showEmojiPicker) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }

                        IconButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    androidx.activity.result.PickVisualMediaRequest(
                                        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageAndVideo
                                    )
                                )
                            },
                            enabled = !isEncodingImage && !isSubmitting,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_attach_image"),
                        ) {
                            if (isEncodingImage) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    imageVector = androidx.compose.material.icons.Icons.Rounded.Image,
                                    contentDescription = stringResource(R.string.cd_attach_picture),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        OutlinedTextField(
                            value = messageDraft,
                            onValueChange = { messageDraft = it.take(1000) },
                            placeholder = {
                                Text(if (pendingImageBase64 != null) "Add caption..." else "Message...")
                            },
                            maxLines = 4,
                            shape = RoundedCornerShape(22.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = tokens.pillTint,
                                unfocusedContainerColor = tokens.chipUnselectedTint,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = tokens.chipBorder,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_message_input"),
                        )

                        Spacer(modifier = Modifier.width(4.dp))

                        if (canSend || pendingImageBase64 != null || messageDraft.trim().isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    val img = pendingImageBase64
                                    val text = messageDraft.trim()
                                    if (img != null) {
                                        showEmojiPicker = false
                                        onSendImageMessage(img, text) {
                                            pendingImageBase64 = null
                                            messageDraft = ""
                                        }
                                    } else if (text.isNotEmpty()) {
                                        showEmojiPicker = false
                                        onSendMessage(text) { messageDraft = "" }
                                    }
                                },
                                enabled = canSend,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("chat_send_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = stringResource(R.string.action_send),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    val hasPermission = androidx.core.content.ContextCompat.checkSelfPermission(
                                        context,
                                        android.Manifest.permission.RECORD_AUDIO,
                                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                    if (hasPermission) {
                                        startRecording()
                                    } else {
                                        audioPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary,
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("chat_mic_button"),
                            ) {
                                Icon(
                                    imageVector = androidx.compose.material.icons.Icons.Rounded.Mic,
                                    contentDescription = stringResource(R.string.cd_record_voice),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Inline floating glass notice pill for mic permission / media errors
        androidx.compose.animation.AnimatedVisibility(
            visible = inlineNotice != null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 74.dp, start = 20.dp, end = 20.dp),
        ) {
            inlineNotice?.let { noticeText ->
                ClearBlurGlassPanel(
                    shape = RoundedCornerShape(18.dp),
                    backdropState = backdropState,
                    blurRadius = 22.dp,
                    shadowElevation = 10.dp,
                ) {
                    Text(
                        text = noticeText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }

    messageToDelete?.let { msg ->
        val isLatest = allMessages.lastOrNull()?.id == msg.id
        val close = { messageToDelete = null }
        AlertDialog(
            onDismissRequest = close,
            title = { Text("Delete message?") },
            text = {
                Column {
                    if (msg.senderId == currentUserId) {
                        TextButton(
                            onClick = {
                                voicePlayer.stop()
                                onDeleteForEveryone(msg, isLatest)
                                close()
                            },
                            modifier = Modifier.fillMaxWidth().testTag("delete_for_everyone"),
                        ) { Text("Delete for everyone") }
                    }
                    TextButton(
                        onClick = {
                            voicePlayer.stop()
                            HiddenMessages.hide(
                                context, currentUserId, convId, msg.id,
                                latestSentAt = msg.createdAt?.toDate()?.time.takeIf { isLatest },
                            )
                            close()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("delete_for_me"),
                    ) { Text("Delete for me") }
                }
            },
            confirmButton = { TextButton(onClick = close) { Text("Cancel") } },
        )
    }

    viewerMessage?.let { imgMsg ->
        FullScreenImageViewerDialog(
            imageBase64 = imgMsg.imageBase64,
            cacheKey = imgMsg.id,
            caption = imgMsg.text,
            onDismiss = { viewerMessage = null },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DirectMessageBubble(
    message: DirectMessage,
    isMine: Boolean,
    isPlaying: Boolean,
    isLoadingVoice: Boolean,
    playbackProgress: Float,
    playbackElapsedSec: Int,
    onImageClick: () -> Unit,
    onLongPress: () -> Unit,
    onToggleVoicePlay: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (isMine) 20.dp else 6.dp,
        bottomEnd = if (isMine) 6.dp else 20.dp,
    )
    val type = message.parsedType
    val bigEmojiOnly = type == com.example.data.DirectMessageType.TEXT && isEmojiOnlyShortText(message.text)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
    ) {
        if (bigEmojiOnly) {
            Text(
                text = message.text.trim(),
                fontSize = androidx.compose.ui.unit.TextUnit(42f, androidx.compose.ui.unit.TextUnitType.Sp),
                modifier = Modifier
                    .combinedClickable(onClick = {}, onLongClick = onLongPress)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        } else {
            val bubbleModifier = if (isMine) {
                Modifier
                    .widthIn(max = 286.dp)
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                primary.copy(alpha = 0.90f),
                                primary.copy(alpha = 0.74f),
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.42f),
                        shape = shape,
                    )
            } else {
                Modifier
                    .widthIn(max = 286.dp)
                    .clearGlassCard(shape = shape)
            }

            Box(modifier = bubbleModifier.combinedClickable(onClick = {}, onLongClick = onLongPress)) {
                when (type) {
                    com.example.data.DirectMessageType.IMAGE -> {
                        Column(modifier = Modifier.padding(6.dp)) {
                            com.example.ui.components.Base64PhotoImage(
                                base64 = message.imageBase64,
                                cacheKey = message.id,
                                contentDescription = message.text.ifBlank { stringResource(R.string.cd_goat_photo) },
                                modifier = Modifier
                                    .width(232.dp)
                                    .height(196.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .combinedClickable(onClick = onImageClick, onLongClick = onLongPress)
                                    .testTag("chat_image_${message.id}"),
                            )
                            if (message.text.isNotBlank()) {
                                Text(
                                    text = message.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }

                    com.example.data.DirectMessageType.VOICE -> {
                        VoiceMessageBubbleContent(
                            messageId = message.id,
                            durationSec = message.audioDurationSec.coerceAtLeast(1),
                            isMine = isMine,
                            isPlaying = isPlaying,
                            isLoading = isLoadingVoice,
                            progress = playbackProgress,
                            elapsedSec = playbackElapsedSec,
                            onTogglePlay = onToggleVoicePlay,
                        )
                    }

                    com.example.data.DirectMessageType.TEXT -> {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = formatRelativeTime(message.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}
