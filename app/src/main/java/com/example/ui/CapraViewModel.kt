package com.example.ui

import com.example.media.Uploads
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ImageEncoder
import com.example.data.CapraRepository
import com.example.data.CareCategory
import com.example.data.CarePostType
import com.example.data.CareReply
import com.example.data.CareTip
import com.example.data.Conversation
import com.example.data.DirectMessage
import com.example.data.DirectMessageType
import com.example.data.MemberProfile
import com.example.data.PhotoPost
import com.example.data.PostComment
import com.example.data.PostReaction
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.buildConversationId
import com.example.data.userFriendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class CapraViewModel(
    private val repository: CapraRepository,
    val currentUserId: String,
    private val initialDisplayName: String,
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _selectedPhotoPostId = MutableStateFlow<String?>(null)
    val selectedPhotoPostId: StateFlow<String?> = _selectedPhotoPostId.asStateFlow()

    private val _selectedCareTipId = MutableStateFlow<String?>(null)
    val selectedCareTipId: StateFlow<String?> = _selectedCareTipId.asStateFlow()

    private val _visitedMemberId = MutableStateFlow<String?>(null)
    val visitedMemberId: StateFlow<String?> = _visitedMemberId.asStateFlow()

    private val _activeChatTarget = MutableStateFlow<MemberProfile?>(null)
    val activeChatTarget: StateFlow<MemberProfile?> = _activeChatTarget.asStateFlow()

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            unwrapFirestoreOrRethrow(error, "userProfile")
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null,
        )

    val photoPosts: StateFlow<UiState<List<PhotoPost>>> = repository.observePhotoPosts()
        .map<List<PhotoPost>, UiState<List<PhotoPost>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreOrRethrow(error, "photoPosts")
            emit(UiState.Error(userFriendlyFirestoreMessage(root, "Could not load photo feed.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val likedPostIds: StateFlow<Set<String>> = repository.observeLikedPostIds(currentUserId)
        .catch { error ->
            unwrapFirestoreOrRethrow(error, "likedPostIds")
            emit(emptySet())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet(),
        )

    val careTips: StateFlow<UiState<List<CareTip>>> = repository.observeCareTips()
        .map<List<CareTip>, UiState<List<CareTip>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreOrRethrow(error, "careTips")
            emit(UiState.Error(userFriendlyFirestoreMessage(root, "Could not load care tips.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val helpfulTipIds: StateFlow<Set<String>> = repository.observeHelpfulTipIds(currentUserId)
        .catch { error ->
            unwrapFirestoreOrRethrow(error, "helpfulTipIds")
            emit(emptySet())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet(),
        )

    val selectedPostComments: StateFlow<UiState<List<PostComment>>> =
        _selectedPhotoPostId
            .flatMapLatest { postId ->
                if (postId.isNullOrBlank()) {
                    flowOf<UiState<List<PostComment>>>(UiState.Success(emptyList()))
                } else {
                    repository.observePostComments(postId)
                        .map<List<PostComment>, UiState<List<PostComment>>> { UiState.Success(it) }
                        .catch { error ->
                            val root = unwrapFirestoreOrRethrow(error, "postComments")
                            emit(UiState.Error(userFriendlyFirestoreMessage(root, "Could not load comments.")))
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    val selectedCareReplies: StateFlow<UiState<List<CareReply>>> =
        _selectedCareTipId
            .flatMapLatest { tipId ->
                if (tipId.isNullOrBlank()) {
                    flowOf<UiState<List<CareReply>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeCareReplies(tipId)
                        .map<List<CareReply>, UiState<List<CareReply>>> { UiState.Success(it) }
                        .catch { error ->
                            val root = unwrapFirestoreOrRethrow(error, "careReplies")
                            emit(UiState.Error(userFriendlyFirestoreMessage(root, "Could not load replies.")))
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    val members: StateFlow<UiState<List<MemberProfile>>> = repository.observeMemberDirectory()
        .map<List<MemberProfile>, UiState<List<MemberProfile>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreOrRethrow(error, "members")
            emit(UiState.Error(userFriendlyFirestoreMessage(root, "Could not load members.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val postReactions: StateFlow<Map<String, PostReaction>> = repository.observePostReactions(currentUserId)
        .catch { error ->
            unwrapFirestoreOrRethrow(error, "postReactions")
            emit(emptyMap())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap(),
        )

    val conversations: StateFlow<UiState<List<Conversation>>> = repository.observeConversations(currentUserId)
        .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreOrRethrow(error, "conversations")
            emit(UiState.Error(userFriendlyFirestoreMessage(root, "Could not load messages.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val activeChatMessages: StateFlow<UiState<List<DirectMessage>>> =
        _activeChatTarget
            .flatMapLatest { target ->
                if (target == null || target.userId.isBlank()) {
                    flowOf<UiState<List<DirectMessage>>>(UiState.Success(emptyList()))
                } else {
                    val convId = buildConversationId(currentUserId, target.userId)
                    repository.observeMessages(convId)
                        .map<List<DirectMessage>, UiState<List<DirectMessage>>> { UiState.Success(it) }
                        // A chat can't be read until its first message exists: keep trying, so the
                        // thread appears once one is sent.
                        .retryWhen { error, _ ->
                            val denied = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                            if (denied) {
                                emit(UiState.Success(emptyList()))
                                delay(1_500)
                            }
                            denied
                        }
                        .catch { error ->
                            val root = unwrapFirestoreOrRethrow(error, "messages")
                            // Permission denied before first message exists is normal — render empty thread
                            if (root is FirebaseFirestoreException && root.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                                emit(UiState.Success(emptyList()))
                            } else {
                                emit(UiState.Error(userFriendlyFirestoreMessage(root, "Could not load chat.")))
                            }
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Success(emptyList()),
            )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(initialDisplayName)
                .onFailure { error ->
                    Log.w(TAG, "Profile init failed", error)
                }
        }
    }

    val effectiveDisplayName: String
        get() = userProfile.value?.displayName?.takeIf { it.isNotBlank() }
            ?: initialDisplayName.ifBlank { "Goat Member" }

    val effectiveFarmName: String
        get() = userProfile.value?.farmName.orEmpty()

    fun openPhotoComments(postId: String?) {
        _selectedPhotoPostId.value = postId
    }

    fun openCareReplies(tipId: String?) {
        _selectedCareTipId.value = tipId
    }

    fun openMemberProfile(memberId: String?) {
        if (memberId == currentUserId) {
            _visitedMemberId.value = null
        } else {
            _visitedMemberId.value = memberId
        }
    }

    fun openDirectChat(target: MemberProfile?) {
        if (target != null && target.userId == currentUserId) return
        _activeChatTarget.value = target
    }

    fun openDirectChatFromConversation(conversation: Conversation) {
        val otherId = conversation.otherUserId(currentUserId)
        if (otherId.isBlank()) return
        val known = (members.value as? UiState.Success)?.data?.firstOrNull { it.userId == otherId }
        _activeChatTarget.value = known ?: MemberProfile(
            id = otherId,
            userId = otherId,
            displayName = conversation.otherUserName(currentUserId),
            farmName = conversation.otherUserHandle(currentUserId),
        )
    }

    fun openDirectChatById(userId: String, fallbackName: String, fallbackHandle: String = "") {
        if (userId.isBlank() || userId == currentUserId) return
        val known = (members.value as? UiState.Success)?.data?.firstOrNull { it.userId == userId }
        _activeChatTarget.value = known ?: MemberProfile(
            id = userId,
            userId = userId,
            displayName = fallbackName.ifBlank { "Goat Member" },
            farmName = fallbackHandle,
        )
    }

    fun reactToPost(postId: String, reaction: PostReaction) {
        val current = postReactions.value[postId]
        viewModelScope.launch {
            repository.setPostReaction(postId, current, reaction)
                .onFailure { e ->
                    _events.tryEmit(userFriendlyFirestoreMessage(e, "Could not save reaction."))
                }
        }
    }

    fun sendDirectMessage(target: MemberProfile, text: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.sendDirectMessage(
                otherUserId = target.userId,
                otherUserName = target.displayName,
                otherUserHandle = target.farmName,
                myDisplayName = effectiveDisplayName,
                myHandle = effectiveFarmName,
                text = text,
                messageType = DirectMessageType.TEXT,
            ).onSuccess {
                onSuccess()
            }.onFailure { e ->
                _events.tryEmit(userFriendlyFirestoreMessage(e, "Could not send message."))
            }
            _isSubmitting.value = false
        }
    }

    fun sendImageMessage(
        target: MemberProfile,
        imageBase64: String,
        caption: String,
        onSuccess: () -> Unit,
    ) {
        val myName = effectiveDisplayName
        val myHandle = effectiveFarmName
        Uploads.start { progress ->
            repository.sendDirectMessage(
                otherUserId = target.userId,
                otherUserName = target.displayName,
                otherUserHandle = target.farmName,
                myDisplayName = myName,
                myHandle = myHandle,
                text = caption,
                messageType = DirectMessageType.IMAGE,
                imageBase64 = imageBase64,
                onProgress = progress,
            ).fold({ "" }, { userFriendlyFirestoreMessage(it, "Could not send the file.") })
        }
        // The upload carries on by itself, so the composer is free again.
        onSuccess()
    }

    fun sendVoiceMessage(
        target: MemberProfile,
        audioBase64: String,
        durationSec: Int,
        onSuccess: () -> Unit,
    ) {
        val myName = effectiveDisplayName
        val myHandle = effectiveFarmName
        Uploads.start { progress ->
            repository.sendDirectMessage(
                otherUserId = target.userId,
                otherUserName = target.displayName,
                otherUserHandle = target.farmName,
                myDisplayName = myName,
                myHandle = myHandle,
                text = "",
                messageType = DirectMessageType.VOICE,
                audioBase64 = audioBase64,
                audioDurationSec = durationSec,
                onProgress = progress,
            ).fold({ "" }, { userFriendlyFirestoreMessage(it, "Could not send voice note.") })
        }
        // The upload carries on by itself, so the composer is free again.
        onSuccess()
    }

    fun deleteMessageForEveryone(target: MemberProfile, message: DirectMessage, isLatest: Boolean) {
        viewModelScope.launch {
            repository.deleteMessageForEveryone(target.userId, message, isLatest)
                .onFailure { e -> _events.tryEmit(userFriendlyFirestoreMessage(e, "Could not delete message.")) }
        }
    }

    suspend fun loadVoiceMessageAudio(targetUserId: String, message: DirectMessage): Result<String> =
        repository.fetchVoiceAudioBase64(targetUserId, message)

    fun emitNotice(message: String) {
        _events.tryEmit(message)
    }

    fun updateProfile(
        displayName: String,
        farmName: String,
        bio: String,
        favoriteBreed: String,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.updateUserProfile(displayName, farmName, bio, favoriteBreed)
                .onSuccess {
                    _events.tryEmit("Profile updated")
                    onSuccess()
                }
                .onFailure { e ->
                    _events.tryEmit(userFriendlyFirestoreMessage(e, "Could not save profile."))
                }
            _isSubmitting.value = false
        }
    }

    fun publishAvatar(picture: ByteArray) {
        val name = userProfile.value?.displayName ?: return
        viewModelScope.launch {
            val encoded = ImageEncoder.encodeAvatar(picture) ?: return@launch
            repository.publishAvatar(name, encoded)
                .onFailure {
                    Log.w(TAG, "Could not share the profile picture", it)
                    _events.tryEmit("Friends can't see your picture: publish the new database rules.")
                }
        }
    }

    /** Replaces the placeholder member name with the one from Goat Account. */
    fun adoptAccountName(name: String) {
        val profile = userProfile.value ?: return
        viewModelScope.launch {
            repository.updateUserProfile(name, profile.farmName, profile.bio, profile.favoriteBreed)
                .onFailure { Log.w(TAG, "Could not save the account name", it) }
        }
    }

    fun sharePhotoPost(
        goatName: String,
        breed: String,
        caption: String,
        photoBase64: String,
        onSuccess: () -> Unit,
    ) {
        val myName = effectiveDisplayName
        val myFarm = effectiveFarmName
        Uploads.start { progress ->
            repository.createPhotoPost(
                authorName = myName,
                authorFarm = myFarm,
                goatName = goatName,
                breed = breed,
                caption = caption,
                photoBase64 = photoBase64,
                onProgress = progress,
            ).fold({ "Post shared to Goat Community!" }, { userFriendlyFirestoreMessage(it, "Could not share post.") })
        }
        onSuccess()
    }

    fun editPhotoPost(
        postId: String,
        caption: String,
        goatName: String,
        breed: String,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.updatePhotoPost(postId, caption, goatName, breed)
                .onSuccess {
                    _events.tryEmit("Post updated")
                    onSuccess()
                }
                .onFailure { e ->
                    _events.tryEmit(userFriendlyFirestoreMessage(e, "Could not update post."))
                }
            _isSubmitting.value = false
        }
    }

    fun deletePhotoPost(postId: String) {
        viewModelScope.launch {
            repository.deletePhotoPost(postId)
                .onSuccess {
                    if (_selectedPhotoPostId.value == postId) _selectedPhotoPostId.value = null
                    _events.tryEmit("Post removed")
                }
                .onFailure { e ->
                    _events.tryEmit(userFriendlyFirestoreMessage(e, "Could not delete post."))
                }
        }
    }

    fun togglePostLike(postId: String) {
        val currentlyLiked = postId in likedPostIds.value
        viewModelScope.launch {
            repository.togglePostLike(postId, currentlyLiked)
                .onFailure { e ->
                    _events.tryEmit(userFriendlyFirestoreMessage(e, "Could not update like."))
                }
        }
    }

    fun postComment(postId: String, text: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.addPostComment(postId, effectiveDisplayName, text)
                .onSuccess { onSuccess() }
                .onFailure { e ->
                    _events.tryEmit(userFriendlyFirestoreMessage(e, "Could not post comment."))
                }
            _isSubmitting.value = false
        }
    }

    fun deleteComment(postId: String, commentId: String) {
        viewModelScope.launch {
            repository.deletePostComment(postId, commentId)
                .onFailure { e ->
                    _events.tryEmit(userFriendlyFirestoreMessage(e, "Could not delete comment."))
                }
        }
    }

    fun publishCareTip(
        postType: CarePostType,
        category: CareCategory,
        title: String,
        body: String,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.createCareTip(
                authorName = effectiveDisplayName,
                authorFarm = effectiveFarmName,
                postType = postType,
                category = category,
                title = title,
                body = body,
            ).onSuccess {
                _events.tryEmit(
                    if (postType == CarePostType.ADVICE) "Tip posted to App Hub!" else "Question posted!"
                )
                onSuccess()
            }.onFailure { e ->
                _events.tryEmit(userFriendlyFirestoreMessage(e, "Could not publish post."))
            }
            _isSubmitting.value = false
        }
    }

    fun editCareTip(
        tipId: String,
        postType: CarePostType,
        category: CareCategory,
        title: String,
        body: String,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.updateCareTip(tipId, postType, category, title, body)
                .onSuccess {
                    _events.tryEmit("Care post updated")
                    onSuccess()
                }
                .onFailure { e ->
                    _events.tryEmit(userFriendlyFirestoreMessage(e, "Could not update care post."))
                }
            _isSubmitting.value = false
        }
    }

    fun deleteCareTip(tipId: String) {
        viewModelScope.launch {
            repository.deleteCareTip(tipId)
                .onSuccess {
                    if (_selectedCareTipId.value == tipId) _selectedCareTipId.value = null
                    _events.tryEmit("Care post deleted")
                }
                .onFailure { e ->
                    _events.tryEmit(userFriendlyFirestoreMessage(e, "Could not delete care post."))
                }
        }
    }

    fun toggleTipHelpful(tipId: String) {
        val currentlyHelpful = tipId in helpfulTipIds.value
        viewModelScope.launch {
            repository.toggleTipHelpful(tipId, currentlyHelpful)
                .onFailure { e ->
                    _events.tryEmit(userFriendlyFirestoreMessage(e, "Could not save vote."))
                }
        }
    }

    fun postCareReply(tipId: String, text: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.addCareReply(tipId, effectiveDisplayName, text)
                .onSuccess { onSuccess() }
                .onFailure { e ->
                    _events.tryEmit(userFriendlyFirestoreMessage(e, "Could not post reply."))
                }
            _isSubmitting.value = false
        }
    }

    fun deleteCareReply(tipId: String, replyId: String) {
        viewModelScope.launch {
            repository.deleteCareReply(tipId, replyId)
                .onFailure { e ->
                    _events.tryEmit(userFriendlyFirestoreMessage(e, "Could not delete reply."))
                }
        }
    }

    private fun unwrapFirestoreOrRethrow(error: Throwable, stream: String): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Error observing $stream", root)
        return root
    }

    private companion object {
        const val TAG = "CapraViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
