package com.example

import com.example.media.Uploads
import kotlinx.coroutines.launch
import com.example.data.HiddenMessages
import com.example.data.SecureFiles
import com.example.notify.MessageAlerts
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.os.Build
import android.content.Intent
import android.Manifest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import com.example.ui.components.MemberPhotos
import com.example.data.ImageEncoder
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AccountLink
import com.example.data.CapraRepository
import com.example.data.CarePostType
import com.example.data.CareTip
import com.example.data.EssentialGuide
import com.example.data.MemberProfile
import com.example.data.PhotoPost
import com.example.data.UiState
import com.example.ui.CapraViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.openGoatAccount
import com.example.ui.auth.signOutFromCapra
import com.example.ui.care.CareTipDetailScreen
import com.example.ui.care.CareTipsScreen
import com.example.ui.care.CreateCareTipSheet
import com.example.ui.care.EssentialGuideSheet
import com.example.ui.components.ClearBlurGlassPanel
import com.example.ui.components.GlassAmbientBackdrop
import com.example.ui.components.GlassBackdropState
import com.example.ui.components.LocalDrawableAsyncImage
import com.example.ui.components.glassBackdropSource
import com.example.ui.components.rememberGlassBackdropState
import com.example.ui.feed.CreatePhotoSheet
import com.example.ui.feed.EditPhotoPostDialog
import com.example.ui.feed.PhotoDetailScreen
import com.example.ui.feed.PhotoFeedScreen
import com.example.ui.members.MemberProfileVisitScreen
import com.example.ui.members.MembersSearchScreen
import com.example.ui.messages.DirectChatScreen
import com.example.ui.messages.MessagesInboxScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.store.StoreFeedScreen
import com.example.ui.theme.CapraTheme
import com.example.ui.theme.LocalGlassTokens
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class CapraTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    FEED(R.string.tab_feed, Icons.Rounded.PhotoLibrary, Icons.Outlined.PhotoLibrary, "nav_feed"),
    CARE(R.string.tab_care, Icons.Rounded.MenuBook, Icons.Outlined.MenuBook, "nav_care"),
    SEARCH(R.string.tab_search, Icons.Rounded.Search, Icons.Outlined.Search, "nav_search"),
    MESSAGES(R.string.tab_messages, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_messages"),
    PROFILE(R.string.tab_profile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile"),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        SecureFiles.init(this)
        Uploads.init(this)
        HiddenMessages.load(this)
        if (savedInstanceState == null) readNotificationTap(intent)
        setContent {
            CapraTheme {
                AppContent()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readNotificationTap(intent)
    }

    private fun readNotificationTap(intent: Intent?) {
        if (intent?.getBooleanExtra(MessageAlerts.EXTRA_OPEN_CHATS, false) == true) {
            MessageAlerts.openChatsRequested = true
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        val signedOutContext = LocalContext.current
        LaunchedEffect(Unit) {
            MessageAlerts.stop(signedOutContext)
            SecureFiles.clearCache()
        }
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val credentialManager = remember(context) { CredentialManager.create(context) }
        var verifyTrigger by remember { mutableStateOf(0) }
        var shouldRecheckOnResume by remember { mutableStateOf(false) }

        LaunchedEffect(user.uid, verifyTrigger) {
            if (!AccountLink.isInstalled(context)) {
                signOutFromCapra(credentialManager = credentialManager, scope = scope)
                return@LaunchedEffect
            }
            val linked = AccountLink.readOrNull(context) ?: return@LaunchedEffect
            val emailMismatch = linked.isActive &&
                linked.email.isNotBlank() &&
                !user.email.isNullOrBlank() &&
                !linked.email.equals(user.email, ignoreCase = true)
            if (!linked.isActive || emailMismatch) {
                signOutFromCapra(credentialManager = credentialManager, scope = scope)
            }
        }

        LifecycleResumeEffect(user.uid) {
            if (shouldRecheckOnResume) {
                verifyTrigger++
            }
            onPauseOrDispose {
                shouldRecheckOnResume = true
            }
        }

        key(user.uid) {
            CapraAuthenticatedApp(
                currentUserId = user.uid,
                initialDisplayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Goat Member",
            )
        }
    }
}

@Composable
private fun CapraAuthenticatedApp(
    currentUserId: String,
    initialDisplayName: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: CapraViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CapraViewModel(
                    repository = CapraRepository(db),
                    currentUserId = currentUserId,
                    initialDisplayName = initialDisplayName,
                )
            }
        },
    )

    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val postsState by viewModel.photoPosts.collectAsStateWithLifecycle()
    val likedPostIds by viewModel.likedPostIds.collectAsStateWithLifecycle()
    val postReactions by viewModel.postReactions.collectAsStateWithLifecycle()
    val tipsState by viewModel.careTips.collectAsStateWithLifecycle()
    val helpfulTipIds by viewModel.helpfulTipIds.collectAsStateWithLifecycle()
    val membersState by viewModel.members.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversations.collectAsStateWithLifecycle()
    val activeChatMessages by viewModel.activeChatMessages.collectAsStateWithLifecycle()
    val visitedMemberId by viewModel.visitedMemberId.collectAsStateWithLifecycle()
    val activeChatTarget by viewModel.activeChatTarget.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val selectedPostId by viewModel.selectedPhotoPostId.collectAsStateWithLifecycle()
    val selectedTipId by viewModel.selectedCareTipId.collectAsStateWithLifecycle()
    val commentsState by viewModel.selectedPostComments.collectAsStateWithLifecycle()
    val repliesState by viewModel.selectedCareReplies.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            // A toast, because a snackbar is hidden behind open bottom sheets such as the post editor.
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    // Sign-in carries no name, so members were listed as "Goat Member" and couldn't be searched.
    val needsName = userProfile?.let { it.displayName.isBlank() || it.displayName == "Goat Member" } == true
    LaunchedEffect(needsName) {
        if (!needsName) return@LaunchedEffect
        val name = AccountLink.readProfile(context)?.displayName?.takeIf { it.isNotBlank() }
            ?: AccountLink.readOrNull(context)?.name
        if (!name.isNullOrBlank()) viewModel.adoptAccountName(name)
    }

    // Share the Goat Account picture; runs again after a name change so the card stays current.
    LaunchedEffect(userProfile?.displayName) {
        if (userProfile == null) return@LaunchedEffect
        AccountLink.readProfile(context)?.avatar?.let { bytes ->
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let {
                MemberPhotos.mine = currentUserId to it.asImageBitmap()
            }
            viewModel.publishAvatar(bytes)
        }
    }

    LaunchedEffect(membersState) {
        val members = (membersState as? UiState.Success)?.data ?: return@LaunchedEffect
        MemberPhotos.byId = withContext(Dispatchers.Default) {
            members.mapNotNull { member ->
                val bytes = ImageEncoder.decodeBase64(member.avatarBase64) ?: return@mapNotNull null
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { member.userId to it.asImageBitmap() }
            }.toMap()
        }
    }

    var currentTab by remember { mutableStateOf(CapraTab.FEED) }
    var showStoreFeed by remember { mutableStateOf(false) }
    var showCreatePhotoSheet by remember { mutableStateOf(false) }
    var editingPhotoPost by remember { mutableStateOf<PhotoPost?>(null) }
    var showCreateCareSheet by remember { mutableStateOf<CarePostType?>(null) }
    var editingCareTip by remember { mutableStateOf<CareTip?>(null) }
    var activeGuide by remember { mutableStateOf<EssentialGuide?>(null) }

    val askToNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(currentUserId) {
        MessageAlerts.start(context, currentUserId)
        launch { SecureFiles.retryDeletes() }
        if (Build.VERSION.SDK_INT >= 33) askToNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val unreadChats = conversations.count { MessageAlerts.isUnread(it, currentUserId) }

    // While a chat is on screen it counts as read and raises no notification.
    val openChatId = activeChatTarget?.let { MessageAlerts.conversationIdWith(currentUserId, it.userId) }
    val openChat = conversations.firstOrNull { it.id == openChatId }
    LifecycleResumeEffect(openChatId, openChat?.lastMessageAt) {
        MessageAlerts.openConversationId = openChatId
        openChat?.let { MessageAlerts.markRead(context, it, currentUserId) }
        onPauseOrDispose { MessageAlerts.openConversationId = null }
    }

    LaunchedEffect(MessageAlerts.openChatsRequested) {
        if (!MessageAlerts.openChatsRequested) return@LaunchedEffect
        viewModel.openDirectChat(null)
        viewModel.openPhotoComments(null)
        viewModel.openCareReplies(null)
        viewModel.openMemberProfile(null)
        currentTab = CapraTab.MESSAGES
        MessageAlerts.openChatsRequested = false
    }

    val visitMember: (String) -> Unit = { uid ->
        if (uid.isNotBlank()) {
            viewModel.openDirectChat(null)
            viewModel.openPhotoComments(null)
            viewModel.openCareReplies(null)
            if (uid == currentUserId) {
                viewModel.openMemberProfile(null)
                currentTab = CapraTab.PROFILE
            } else {
                viewModel.openMemberProfile(uid)
            }
        }
    }

    activeChatTarget?.let { chatTarget ->
        DirectChatScreen(
            target = chatTarget,
            messagesState = activeChatMessages,
            currentUserId = currentUserId,
            isSubmitting = isSubmitting,
            onBack = { viewModel.openDirectChat(null) },
            onVisitProfile = { visitMember(chatTarget.userId) },
            onSendMessage = { text, onDone ->
                viewModel.sendDirectMessage(chatTarget, text, onDone)
            },
            onSendImageMessage = { imageBase64, caption, onDone ->
                viewModel.sendImageMessage(chatTarget, imageBase64, caption, onDone)
            },
            onSendVoiceMessage = { audioBase64, durationSec, onDone ->
                viewModel.sendVoiceMessage(chatTarget, audioBase64, durationSec, onDone)
            },
            onLoadVoiceAudio = { msg -> viewModel.loadVoiceMessageAudio(chatTarget.userId, msg) },
            onNotice = { msg -> viewModel.emitNotice(msg) },
            onDeleteForEveryone = { msg, isLatest ->
                viewModel.deleteMessageForEveryone(chatTarget, msg, isLatest)
            },
        )
        return
    }

    val selectedPost = (postsState as? UiState.Success)?.data?.firstOrNull { it.id == selectedPostId }
    if (selectedPost != null) {
        PhotoDetailScreen(
            post = selectedPost,
            isLiked = selectedPost.id in likedPostIds,
            selectedReaction = postReactions[selectedPost.id],
            commentsState = commentsState,
            currentUserId = currentUserId,
            isSubmitting = isSubmitting,
            onBack = { viewModel.openPhotoComments(null) },
            onToggleLike = { viewModel.togglePostLike(selectedPost.id) },
            onReact = { reaction -> viewModel.reactToPost(selectedPost.id, reaction) },
            onVisitUser = { uid, _, _ -> visitMember(uid) },
            onSendComment = { text, onDone ->
                viewModel.postComment(selectedPost.id, text, onDone)
            },
            onDeleteComment = { commentId ->
                viewModel.deleteComment(selectedPost.id, commentId)
            },
        )
        return
    }

    val selectedTip = (tipsState as? UiState.Success)?.data?.firstOrNull { it.id == selectedTipId }
    if (selectedTip != null) {
        CareTipDetailScreen(
            tip = selectedTip,
            isHelpful = selectedTip.id in helpfulTipIds,
            repliesState = repliesState,
            currentUserId = currentUserId,
            isSubmitting = isSubmitting,
            onBack = { viewModel.openCareReplies(null) },
            onToggleHelpful = { viewModel.toggleTipHelpful(selectedTip.id) },
            onSendReply = { text, onDone ->
                viewModel.postCareReply(selectedTip.id, text, onDone)
            },
            onDeleteReply = { replyId ->
                viewModel.deleteCareReply(selectedTip.id, replyId)
            },
            onVisitAuthor = visitMember,
        )
        return
    }

    if (visitedMemberId != null) {
        val targetUid = visitedMemberId!!
        val memberFromDirectory = (membersState as? UiState.Success)?.data?.firstOrNull { it.userId == targetUid }
        val fallbackPost = (postsState as? UiState.Success)?.data?.firstOrNull { it.authorId == targetUid }
        val fallbackTip = (tipsState as? UiState.Success)?.data?.firstOrNull { it.authorId == targetUid }
        val visitedMember = memberFromDirectory ?: MemberProfile(
            id = targetUid,
            userId = targetUid,
            displayName = fallbackPost?.authorName ?: fallbackTip?.authorName ?: "Goat Member",
            farmName = fallbackPost?.authorFarm ?: fallbackTip?.authorFarm ?: "",
        )
        MemberProfileVisitScreen(
            member = visitedMember,
            postsState = postsState,
            tipsState = tipsState,
            helpfulTipIds = helpfulTipIds,
            currentUserId = currentUserId,
            onBack = { viewModel.openMemberProfile(null) },
            onMessageClick = { viewModel.openDirectChat(visitedMember) },
            onOpenPost = { viewModel.openPhotoComments(it.id) },
            onOpenTip = { viewModel.openCareReplies(it.id) },
            onToggleTipHelpful = { viewModel.toggleTipHelpful(it) },
        )
        return
    }

    val backdropState = rememberGlassBackdropState()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val listTopPadding = statusBarTop + 82.dp
        val listBottomPadding = if (useRail) navBarBottom + 96.dp else navBarBottom + 162.dp

        // Recorded background + scrollable feed layer (blurred live underneath floating glass bars)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassBackdropSource(backdropState),
        ) {
            GlassAmbientBackdrop()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = if (useRail) 96.dp else 0.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                AnimatedContent(
                    targetState = currentTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "tab_content",
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize(),
                ) { tab ->
                    when (tab) {
                        CapraTab.FEED -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = listTopPadding),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FilterChip(
                                        selected = !showStoreFeed,
                                        onClick = { showStoreFeed = false },
                                        label = { Text("Community") },
                                    )
                                    FilterChip(
                                        selected = showStoreFeed,
                                        onClick = { showStoreFeed = true },
                                        label = { Text("Goat Store") },
                                        modifier = Modifier.testTag("feed_goat_store"),
                                    )
                                }
                                if (showStoreFeed) {
                                    StoreFeedScreen(
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 8.dp,
                                            bottom = listBottomPadding,
                                        ),
                                    )
                                } else {
                                    PhotoFeedScreen(
                                        postsState = postsState,
                                        likedPostIds = likedPostIds,
                                        postReactions = postReactions,
                                        currentUserId = currentUserId,
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 8.dp,
                                            bottom = listBottomPadding,
                                        ),
                                        onSharePhotoClick = { showCreatePhotoSheet = true },
                                        onOpenPost = { viewModel.openPhotoComments(it.id) },
                                        onEditPost = { editingPhotoPost = it },
                                        onDeletePost = { viewModel.deletePhotoPost(it.id) },
                                        onToggleLike = { viewModel.togglePostLike(it) },
                                        onReact = { postId, reaction -> viewModel.reactToPost(postId, reaction) },
                                        onVisitAuthor = visitMember,
                                    )
                                }
                            }
                        }

                        CapraTab.CARE -> {
                            CareTipsScreen(
                                tipsState = tipsState,
                                helpfulTipIds = helpfulTipIds,
                                currentUserId = currentUserId,
                                topPadding = listTopPadding,
                                bottomPadding = listBottomPadding,
                                onCreateTipClick = { type -> showCreateCareSheet = type },
                                onOpenTip = { viewModel.openCareReplies(it.id) },
                                onEditTip = { editingCareTip = it },
                                onDeleteTip = { viewModel.deleteCareTip(it.id) },
                                onToggleHelpful = { viewModel.toggleTipHelpful(it) },
                                onOpenGuide = { activeGuide = it },
                                onVisitAuthor = visitMember,
                            )
                        }

                        CapraTab.SEARCH -> {
                            MembersSearchScreen(
                                membersState = membersState,
                                currentUserId = currentUserId,
                                postsState = postsState,
                                tipsState = tipsState,
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = listTopPadding,
                                    bottom = if (useRail) navBarBottom + 32.dp else navBarBottom + 108.dp,
                                ),
                                onVisitMember = { member -> visitMember(member.userId) },
                                onMessageMember = { member -> viewModel.openDirectChat(member) },
                            )
                        }

                        CapraTab.MESSAGES -> {
                            MessagesInboxScreen(
                                conversationsState = conversationsState,
                                currentUserId = currentUserId,
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = listTopPadding,
                                    bottom = if (useRail) navBarBottom + 32.dp else navBarBottom + 108.dp,
                                ),
                                onOpenConversation = { conv -> viewModel.openDirectChatFromConversation(conv) },
                                onFindPeopleClick = { currentTab = CapraTab.SEARCH },
                            )
                        }

                        CapraTab.PROFILE -> {
                            ProfileScreen(
                                userProfile = userProfile,
                                fallbackDisplayName = initialDisplayName,
                                currentUserId = currentUserId,
                                postsState = postsState,
                                tipsState = tipsState,
                                likedPostIds = likedPostIds,
                                helpfulTipIds = helpfulTipIds,
                                isSubmitting = isSubmitting,
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = listTopPadding,
                                    bottom = if (useRail) navBarBottom + 32.dp else navBarBottom + 108.dp,
                                ),
                                onSaveProfile = { name, farm, bio, breed, onDone ->
                                    viewModel.updateProfile(name, farm, bio, breed, onDone)
                                },
                                onOpenPost = { viewModel.openPhotoComments(it.id) },
                                onOpenTip = { viewModel.openCareReplies(it.id) },
                                onToggleTipHelpful = { viewModel.toggleTipHelpful(it) },
                                onDeleteTip = { viewModel.deleteCareTip(it.id) },
                                onEditTip = { editingCareTip = it },
                                onSignOut = {
                                    if (!openGoatAccount(context)) {
                                        signOutFromCapra(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        // Floating Clear Blur Glass Navigation Rail for tablets/foldables
        if (useRail) {
            ClearBlurGlassPanel(
                shape = RoundedCornerShape(28.dp),
                backdropState = backdropState,
                blurRadius = 26.dp,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(start = 12.dp, top = 12.dp, bottom = 12.dp)
                    .width(80.dp)
                    .fillMaxHeight(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LocalDrawableAsyncImage(
                        resId = R.drawable.img_goat_hub_icon_1798720981055,
                        contentDescription = stringResource(R.string.cd_app_logo),
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                1.dp,
                                LocalGlassTokens.current.specularBorderTop,
                                RoundedCornerShape(14.dp),
                            ),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    CapraTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                BadgedBox(badge = {
                                    if (tab == CapraTab.MESSAGES && unreadChats > 0) Badge { Text("$unreadChats") }
                                }) {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                }
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                indicatorColor = LocalGlassTokens.current.activeNavPill,
                            ),
                            modifier = Modifier.testTag(tab.testTag),
                        )
                    }
                }
            }
        }

        // Floating Clear Blur Glass Top Bar Pill
        CapraFloatingGlassTopBar(
            subtitle = when (currentTab) {
                CapraTab.FEED -> "App Feed & Screenshots"
                CapraTab.CARE -> "Tips, Updates & Q&A"
                CapraTab.SEARCH -> "Search & Visit Members"
                CapraTab.MESSAGES -> "Direct Messages"
                CapraTab.PROFILE -> "Member Profile"
            },
            backdropState = backdropState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(
                    start = if (useRail) 112.dp else 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                ),
        )

        // Floating Glass Action Button
        when (currentTab) {
            CapraTab.FEED -> if (!showStoreFeed) {
                GlassActionFab(
                    icon = Icons.Rounded.AddPhotoAlternate,
                    label = stringResource(R.string.action_share_photo),
                    accentColor = MaterialTheme.colorScheme.secondary,
                    onClick = { showCreatePhotoSheet = true },
                    testTag = "fab_share_photo",
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(
                            end = 18.dp,
                            bottom = if (useRail) 20.dp else 90.dp,
                        ),
                )
            }

            CapraTab.CARE -> {
                GlassActionFab(
                    icon = Icons.Rounded.Add,
                    label = "Tip or Question",
                    accentColor = MaterialTheme.colorScheme.primary,
                    onClick = { showCreateCareSheet = CarePostType.ADVICE },
                    testTag = "fab_create_care",
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(
                            end = 18.dp,
                            bottom = if (useRail) 20.dp else 90.dp,
                        ),
                )
            }

            CapraTab.SEARCH,
            CapraTab.MESSAGES,
            CapraTab.PROFILE -> Unit
        }

        // Floating Clear Blur Glass Bottom Navigation Dock (phone portrait)
        if (!useRail) {
            CapraFloatingGlassNavBar(
                currentTab = currentTab,
                unreadChats = unreadChats,
                onSelectTab = { currentTab = it },
                backdropState = backdropState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            )
        }

        // Snackbar floating cleanly above the dock
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (useRail) 24.dp else 156.dp,
                ),
        ) { data ->
            val tokens = LocalGlassTokens.current
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(18.dp),
                containerColor = tokens.modalTint,
                contentColor = MaterialTheme.colorScheme.onSurface,
            )
        }
    }

    if (showCreatePhotoSheet) {
        CreatePhotoSheet(
            isSubmitting = isSubmitting,
            onDismiss = { showCreatePhotoSheet = false },
            onPublish = { goatName, breed, caption, photoBase64 ->
                viewModel.sharePhotoPost(
                    goatName = goatName,
                    breed = breed,
                    caption = caption,
                    photoBase64 = photoBase64,
                    onSuccess = { showCreatePhotoSheet = false },
                )
            },
        )
    }

    editingPhotoPost?.let { post ->
        EditPhotoPostDialog(
            post = post,
            isSubmitting = isSubmitting,
            onDismiss = { editingPhotoPost = null },
            onSave = { caption, goatName, breed ->
                viewModel.editPhotoPost(
                    postId = post.id,
                    caption = caption,
                    goatName = goatName,
                    breed = breed,
                    onSuccess = { editingPhotoPost = null },
                )
            },
        )
    }

    showCreateCareSheet?.let { initialType ->
        CreateCareTipSheet(
            initialPostType = initialType,
            isSubmitting = isSubmitting,
            onDismiss = { showCreateCareSheet = null },
            onSubmit = { type, category, title, body ->
                viewModel.publishCareTip(
                    postType = type,
                    category = category,
                    title = title,
                    body = body,
                    onSuccess = { showCreateCareSheet = null },
                )
            },
        )
    }

    editingCareTip?.let { tip ->
        CreateCareTipSheet(
            initialPostType = tip.parsedType,
            editingTip = tip,
            isSubmitting = isSubmitting,
            onDismiss = { editingCareTip = null },
            onSubmit = { type, category, title, body ->
                viewModel.editCareTip(
                    tipId = tip.id,
                    postType = type,
                    category = category,
                    title = title,
                    body = body,
                    onSuccess = { editingCareTip = null },
                )
            },
        )
    }

    activeGuide?.let { guide ->
        EssentialGuideSheet(
            guide = guide,
            onDismiss = { activeGuide = null },
            onAskQuestion = {
                activeGuide = null
                showCreateCareSheet = CarePostType.QUESTION
            },
        )
    }
}

@Composable
private fun CapraFloatingGlassTopBar(
    subtitle: String,
    backdropState: GlassBackdropState,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalGlassTokens.current
    ClearBlurGlassPanel(
        shape = RoundedCornerShape(24.dp),
        backdropState = backdropState,
        blurRadius = 24.dp,
        shadowElevation = 12.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LocalDrawableAsyncImage(
                    resId = R.drawable.img_goat_hub_icon_1798720981055,
                    contentDescription = stringResource(R.string.cd_app_logo),
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, tokens.specularBorderTop, RoundedCornerShape(12.dp)),
                )
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CapraFloatingGlassNavBar(
    currentTab: CapraTab,
    unreadChats: Int,
    onSelectTab: (CapraTab) -> Unit,
    backdropState: GlassBackdropState,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalGlassTokens.current
    ClearBlurGlassPanel(
        shape = RoundedCornerShape(30.dp),
        backdropState = backdropState,
        blurRadius = 28.dp,
        shadowElevation = 18.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CapraTab.entries.forEach { tab ->
                val selected = currentTab == tab
                val itemShape = RoundedCornerShape(22.dp)
                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(itemShape)
                        .then(
                            if (selected) {
                                Modifier
                                    .background(tokens.activeNavPill, itemShape)
                                    .border(1.dp, tokens.activeNavBorder, itemShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(bounded = true),
                            onClick = { onSelectTab(tab) },
                        )
                        .testTag(tab.testTag),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        BadgedBox(badge = {
                            if (tab == CapraTab.MESSAGES && unreadChats > 0) Badge { Text("$unreadChats") }
                        }) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = stringResource(tab.labelRes),
                                tint = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassActionFab(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.88f),
                        accentColor.copy(alpha = 0.72f),
                    )
                ),
                shape = shape,
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.75f),
                        Color.White.copy(alpha = 0.22f),
                    )
                ),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
        }
    }
}
