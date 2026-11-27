package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.ChatRepository
import com.example.data.firebase.UserMessageRepository
import com.example.data.model.AdminConfig
import com.example.data.model.CallLog
import com.example.data.model.ChatMessage
import com.example.data.model.ChatRoom
import com.example.data.model.ModerationReport
import com.example.data.model.PendingOnboardingProfile
import com.example.data.model.PublicProfile
import com.example.data.model.StatusUpdate
import com.example.data.model.UserPrivate
import com.example.data.model.VoiceCallSession
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

enum class FeedFilterTab {
  CHATS,
  GROUPS,
  STATUS,
  CALLS,
}

enum class BottomNavDestination {
  HOME,
  PEOPLE,
  SETTINGS,
  PROFILE,
}

@OptIn(ExperimentalCoroutinesApi::class)
class ChatFeedViewModel(
  private val repository: ChatRepository,
  private val messageRepository: UserMessageRepository,
  val currentUserId: String,
) : ViewModel() {

  private val _selectedTab = MutableStateFlow(FeedFilterTab.CHATS)
  val selectedTab: StateFlow<FeedFilterTab> = _selectedTab.asStateFlow()

  private val _bottomNav = MutableStateFlow(BottomNavDestination.HOME)
  val bottomNav: StateFlow<BottomNavDestination> = _bottomNav.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _isSearchVisible = MutableStateFlow(false)
  val isSearchVisible: StateFlow<Boolean> = _isSearchVisible.asStateFlow()

  private val _activeRoom = MutableStateFlow<ChatRoom?>(null)
  val activeRoom: StateFlow<ChatRoom?> = _activeRoom.asStateFlow()

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  private val _isActionBusy = MutableStateFlow(false)
  val isActionBusy: StateFlow<Boolean> = _isActionBusy.asStateFlow()

  private val _isAppUnlockedThisSession = MutableStateFlow(false)
  val isAppUnlockedThisSession: StateFlow<Boolean> = _isAppUnlockedThisSession.asStateFlow()

  private val _isAdminAlertsChatOpen = MutableStateFlow(false)
  val isAdminAlertsChatOpen: StateFlow<Boolean> = _isAdminAlertsChatOpen.asStateFlow()

  init {
    Firebase.auth.currentUser?.let { user ->
      viewModelScope.launch {
        repository.ensureUserBootstrap(user).onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Failed to sync account"
        }
      }
    }
  }

  fun applyOnboarding(profile: PendingOnboardingProfile) {
    val user = Firebase.auth.currentUser ?: return
    viewModelScope.launch {
      _isActionBusy.value = true
      val bootstrapResult = repository.ensureUserBootstrap(user)
      if (bootstrapResult.isSuccess) {
        repository
          .applyOnboardingProfile(
            userId = currentUserId,
            fullName = profile.fullName,
            username = profile.username,
            dateOfBirth = profile.dateOfBirth,
            appLockPin = profile.appLockPin,
          )
          .onSuccess { notice ->
            if (!notice.isNullOrBlank()) {
              _feedbackMessage.value = notice
            } else if (
              !profile.fullName.isNullOrBlank() ||
                !profile.username.isNullOrBlank() ||
                !profile.dateOfBirth.isNullOrBlank() ||
                !profile.appLockPin.isNullOrBlank()
            ) {
              _feedbackMessage.value = "Profile & security settings synced"
            }
          }
          .onFailure { err ->
            _feedbackMessage.value = err.localizedMessage ?: "Failed to save onboarding details"
          }
      } else {
        _feedbackMessage.value =
          bootstrapResult.exceptionOrNull()?.localizedMessage ?: "Failed to sync account"
      }
      _isActionBusy.value = false
    }
  }

  val publicProfiles: StateFlow<UiState<List<PublicProfile>>> =
    repository
      .observePublicProfiles()
      .toUiState("Failed to load people directory")

  val privateSettings: StateFlow<UiState<UserPrivate?>> =
    repository
      .observePrivateSettings(currentUserId)
      .toUiState("Failed to load account settings")

  val currentUserEmail: StateFlow<String?> =
    privateSettings
      .map { state ->
        (state as? UiState.Success)?.data?.email ?: Firebase.auth.currentUser?.email
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = Firebase.auth.currentUser?.email,
      )

  val isAdmin: StateFlow<Boolean> =
    currentUserEmail
      .map { email -> AdminConfig.isAdminEmail(email) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = AdminConfig.isAdminEmail(Firebase.auth.currentUser?.email),
      )

  val moderationReports: StateFlow<UiState<List<ModerationReport>>> =
    isAdmin
      .flatMapLatest { admin ->
        if (!admin) {
          flowOf(UiState.Success(emptyList()))
        } else {
          repository
            .observeModerationReports()
            .map<List<ModerationReport>, UiState<List<ModerationReport>>> { UiState.Success(it) }
            .catch { error ->
              emit(unwrapFirestoreError(error, "Failed to load moderation alerts"))
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Success(emptyList()),
      )

  val chatRooms: StateFlow<UiState<List<ChatRoom>>> =
    repository
      .observeChatRooms(currentUserId)
      .toUiState("Failed to load chat rooms")

  val statuses: StateFlow<UiState<List<StatusUpdate>>> =
    repository
      .observeStatuses()
      .toUiState("Failed to load stories & status feed")

  val callLogs: StateFlow<UiState<List<CallLog>>> =
    repository
      .observeCallLogs(currentUserId)
      .toUiState("Failed to load call logs")

  val voiceCalls: StateFlow<UiState<List<VoiceCallSession>>> =
    repository
      .observeVoiceCalls(currentUserId)
      .toUiState("Failed to sync voice calls")

  val activeVoiceCall: StateFlow<VoiceCallSession?> =
    voiceCalls
      .map { state ->
        (state as? UiState.Success)?.data?.firstOrNull {
          it.status == VoiceCallSession.STATUS_RINGING ||
            it.status == VoiceCallSession.STATUS_CONNECTED
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
      )

  val activeMessages: StateFlow<UiState<List<ChatMessage>>> =
    _activeRoom
      .flatMapLatest { room ->
        if (room == null) {
          flowOf(UiState.Success(emptyList()))
        } else {
          messageRepository
            .observeMessages(room.id, room.visibility, currentUserId)
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
            .catch { error ->
              emit(unwrapFirestoreError(error, "Failed to load messages"))
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  fun selectFilterTab(tab: FeedFilterTab) {
    _selectedTab.value = tab
    _bottomNav.value = BottomNavDestination.HOME
  }

  fun selectBottomNav(dest: BottomNavDestination) {
    _bottomNav.value = dest
  }

  fun toggleSearch() {
    val next = !_isSearchVisible.value
    _isSearchVisible.value = next
    if (!next) _searchQuery.value = ""
  }

  fun updateSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun isMyAccountBanned(): Boolean {
    val profiles = (publicProfiles.value as? UiState.Success)?.data.orEmpty()
    return profiles.firstOrNull { it.userId == currentUserId }?.banned == true
  }

  fun isRoomOrPeerBanned(room: ChatRoom): Boolean {
    if (isMyAccountBanned()) return true
    val profiles = (publicProfiles.value as? UiState.Success)?.data.orEmpty()
    val byId = profiles.associateBy { it.userId }
    return when (room.type) {
      ChatRoom.TYPE_DIRECT -> {
        val otherUid = room.memberUids.firstOrNull { it != currentUserId }
        otherUid != null && byId[otherUid]?.banned == true
      }
      ChatRoom.TYPE_GROUP -> byId[room.createdBy]?.banned == true
      else -> false
    }
  }

  fun openRoom(room: ChatRoom) {
    if (isRoomOrPeerBanned(room)) {
      _feedbackMessage.value = BANNED_CHAT_MESSAGE
      return
    }
    _isAdminAlertsChatOpen.value = false
    _activeRoom.value = room
  }

  fun closeRoom() {
    _activeRoom.value = null
  }

  fun openAdminAlertsChat() {
    if (!isAdmin.value) {
      _feedbackMessage.value = "Only ${AdminConfig.ADMIN_EMAIL} can access Admin Moderation Alerts"
      return
    }
    _activeRoom.value = null
    _isAdminAlertsChatOpen.value = true
  }

  fun closeAdminAlertsChat() {
    _isAdminAlertsChatOpen.value = false
  }

  fun showFeedback(message: String) {
    _feedbackMessage.value = message
  }

  fun clearFeedback() {
    _feedbackMessage.value = null
  }

  fun openGlobalCommunityRoom() {
    if (isMyAccountBanned()) {
      _feedbackMessage.value = BANNED_CHAT_MESSAGE
      return
    }
    val rooms = (chatRooms.value as? UiState.Success)?.data.orEmpty()
    val existing = rooms.firstOrNull { it.id == ChatRoom.GLOBAL_ROOM_ID }
    if (existing != null) {
      _activeRoom.value = existing
    } else {
      Firebase.auth.currentUser?.let { user ->
        viewModelScope.launch {
          _isActionBusy.value = true
          repository.ensureUserBootstrap(user)
          _isActionBusy.value = false
          val refreshed =
            (chatRooms.value as? UiState.Success)?.data?.firstOrNull {
              it.id == ChatRoom.GLOBAL_ROOM_ID
            }
              ?: ChatRoom(
                id = ChatRoom.GLOBAL_ROOM_ID,
                type = ChatRoom.TYPE_GLOBAL,
                title = "Global Community",
                createdBy = currentUserId,
                memberUids = listOf(currentUserId),
                visibility = ChatRoom.VISIBILITY_PUBLIC,
              )
          _activeRoom.value = refreshed
        }
      }
    }
  }

  fun startDirectChat(peer: PublicProfile) {
    if (peer.banned || isMyAccountBanned()) {
      _feedbackMessage.value = BANNED_CHAT_MESSAGE
      return
    }
    val myProfile = currentMyProfile()
    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .createOrOpenDirectRoom(
          userId = currentUserId,
          peer = peer,
          myProfile = myProfile,
          enforceDuplicateHandleCheck = false,
        )
        .onSuccess { room ->
          _isAdminAlertsChatOpen.value = false
          _activeRoom.value = room
        }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Unable to open chat"
        }
      _isActionBusy.value = false
    }
  }

  fun addUserByUsername(username: String, note: String?, onSuccessClose: () -> Unit) {
    val myProfile = currentMyProfile()
    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .findProfileByUsername(username)
        .onSuccess { profile ->
          if (profile == null) {
            _feedbackMessage.value = "No user found with username @$username"
          } else {
            repository
              .createOrOpenDirectRoom(
                userId = currentUserId,
                peer = profile,
                initialNote = note,
                myProfile = myProfile,
                enforceDuplicateHandleCheck = true,
              )
              .onSuccess { room ->
                onSuccessClose()
                if (profile.banned || isMyAccountBanned()) {
                  _feedbackMessage.value = BANNED_CHAT_MESSAGE
                } else {
                  _isAdminAlertsChatOpen.value = false
                  _activeRoom.value = room
                }
              }
              .onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Unable to open chat"
              }
          }
        }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Username search failed"
        }
      _isActionBusy.value = false
    }
  }

  fun createGroup(title: String, selectedMemberUids: List<String>, isPublicGroup: Boolean) {
    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .createGroupRoom(currentUserId, title, selectedMemberUids, isPublicGroup)
        .onSuccess { room ->
          _selectedTab.value = FeedFilterTab.GROUPS
          _bottomNav.value = BottomNavDestination.HOME
          _activeRoom.value = room
        }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Unable to create group"
        }
      _isActionBusy.value = false
    }
  }

  fun sendMessage(text: String, messageType: String = ChatMessage.TYPE_TEXT) {
    val room = _activeRoom.value ?: return
    val myProfile =
      (publicProfiles.value as? UiState.Success)?.data?.firstOrNull { it.userId == currentUserId }
    val senderName =
      myProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: Firebase.auth.currentUser?.displayName
        ?: "Chat User"
    val senderAvatar = myProfile?.avatarUrl ?: Firebase.auth.currentUser?.photoUrl?.toString()

    viewModelScope.launch {
      messageRepository
        .createMessage(
          room = room,
          senderName = senderName,
          senderAvatarUrl = senderAvatar,
          text = text,
          messageType = messageType,
        )
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Message failed to send"
        }
    }
  }

  fun updateMessage(messageId: String, newText: String) {
    val room = _activeRoom.value ?: return
    viewModelScope.launch {
      messageRepository
        .updateMessage(room.id, messageId, newText)
        .onSuccess { _feedbackMessage.value = "Message updated" }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Could not update message"
        }
    }
  }

  fun deleteMessage(messageId: String) {
    val room = _activeRoom.value ?: return
    viewModelScope.launch {
      messageRepository
        .deleteMessage(room.id, messageId)
        .onSuccess { _feedbackMessage.value = "Message deleted" }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Could not delete message"
        }
    }
  }

  fun updateProfile(
    displayName: String,
    username: String,
    bio: String,
    avatarUrl: String?,
    bannerUrl: String? = null,
    dateOfBirth: String? = null,
  ) {
    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .updateProfile(currentUserId, displayName, username, bio, avatarUrl, bannerUrl, dateOfBirth)
        .onSuccess { _feedbackMessage.value = "Profile synced to cloud" }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Could not update profile"
        }
      _isActionBusy.value = false
    }
  }

  fun updateBanner(bannerUrl: String) {
    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .updateBannerUrl(currentUserId, bannerUrl)
        .onSuccess { _feedbackMessage.value = "Banner updated" }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Could not update banner"
        }
      _isActionBusy.value = false
    }
  }

  fun updateDateOfBirth(dob: String) {
    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .updateDateOfBirth(currentUserId, dob)
        .onSuccess { _feedbackMessage.value = "Date of birth updated" }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Could not update date of birth"
        }
      _isActionBusy.value = false
    }
  }

  fun postStory(
    authorNameOverride: String,
    caption: String,
    moodTag: String?,
    mediaUri: String?,
    mediaType: String,
    cropZoom: Double,
  ) {
    val myProfile =
      (publicProfiles.value as? UiState.Success)?.data?.firstOrNull { it.userId == currentUserId }
    val authorName =
      authorNameOverride.trim().takeIf { it.isNotEmpty() }
        ?: myProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: Firebase.auth.currentUser?.displayName
        ?: "Chat User"
    val authorAvatar = myProfile?.avatarUrl ?: Firebase.auth.currentUser?.photoUrl?.toString()

    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .postStatus(
          userId = currentUserId,
          authorName = authorName,
          authorAvatarUrl = authorAvatar,
          caption = caption,
          moodTag = moodTag,
          mediaUri = mediaUri,
          mediaType = mediaType,
          cropZoom = cropZoom,
        )
        .onSuccess { _feedbackMessage.value = "Story posted live!" }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Could not post story"
        }
      _isActionBusy.value = false
    }
  }

  fun incrementStoryView(statusId: String) {
    viewModelScope.launch {
      repository.incrementStatusViewCount(statusId)
    }
  }

  fun deleteStatus(statusId: String) {
    viewModelScope.launch {
      repository.deleteStatus(statusId).onFailure { err ->
        _feedbackMessage.value = err.localizedMessage ?: "Could not remove story"
      }
    }
  }

  fun logCall(
    peerId: String,
    peerName: String,
    peerAvatarUrl: String?,
    callType: String,
    durationSeconds: Long = 0L,
  ) {
    viewModelScope.launch {
      repository
        .logCall(currentUserId, peerId, peerName, peerAvatarUrl, callType, durationSeconds)
        .onSuccess {
          _feedbackMessage.value =
            "${if (callType == CallLog.CALL_VIDEO) "Video" else "Voice"} call logged with $peerName"
        }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Could not save call record"
        }
    }
  }

  fun startVoiceCall(
    peerId: String,
    peerName: String,
    peerAvatarUrl: String?,
    roomId: String,
  ) {
    val profiles = (publicProfiles.value as? UiState.Success)?.data.orEmpty()
    val peerProfile = profiles.firstOrNull { it.userId == peerId }
    if (isMyAccountBanned() || peerProfile?.banned == true) {
      _feedbackMessage.value = BANNED_CHAT_MESSAGE
      return
    }
    if (peerId.isBlank() || peerId == currentUserId) {
      _feedbackMessage.value = "Select a user to start a voice call"
      return
    }
    val myProfile = currentMyProfile()
    val callerName =
      myProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: Firebase.auth.currentUser?.displayName
        ?: "Chat User"
    val callerAvatar = myProfile?.avatarUrl ?: Firebase.auth.currentUser?.photoUrl?.toString()

    viewModelScope.launch {
      repository
        .startVoiceCall(
          userId = currentUserId,
          callerName = callerName,
          callerAvatarUrl = callerAvatar,
          peerId = peerId,
          peerName = peerName,
          peerAvatarUrl = peerAvatarUrl,
          roomId = roomId,
        )
        .onSuccess {
          repository.logCall(
            userId = currentUserId,
            peerId = peerId,
            peerName = peerName,
            peerAvatarUrl = peerAvatarUrl,
            callType = CallLog.CALL_VOICE,
          )
        }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Unable to start voice call"
        }
    }
  }

  fun acceptVoiceCall(callId: String) {
    viewModelScope.launch {
      repository
        .updateVoiceCall(callId = callId, status = VoiceCallSession.STATUS_CONNECTED)
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Failed to answer call"
        }
    }
  }

  fun declineVoiceCall(callId: String) {
    viewModelScope.launch {
      repository
        .updateVoiceCall(callId = callId, status = VoiceCallSession.STATUS_DECLINED)
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Failed to decline call"
        }
    }
  }

  fun endVoiceCall(callId: String) {
    viewModelScope.launch {
      repository
        .updateVoiceCall(callId = callId, status = VoiceCallSession.STATUS_ENDED)
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Failed to end call"
        }
    }
  }

  fun toggleVoiceCallMute(session: VoiceCallSession) {
    val isCaller = session.callerUid == currentUserId
    viewModelScope.launch {
      repository.updateVoiceCall(
        callId = session.id,
        callerMuted = if (isCaller) !session.callerMuted else null,
        calleeMuted = if (!isCaller) !session.calleeMuted else null,
      )
    }
  }

  fun toggleVoiceCallSpeaker(session: VoiceCallSession) {
    viewModelScope.launch {
      repository.updateVoiceCall(
        callId = session.id,
        speakerOn = !session.speakerOn,
      )
    }
  }

  private fun currentMyProfile(): PublicProfile? =
    (publicProfiles.value as? UiState.Success)?.data?.firstOrNull { it.userId == currentUserId }

  fun updatePermissionPreferences(
    notificationsEnabled: Boolean,
    cameraEnabled: Boolean,
    micEnabled: Boolean,
  ) {
    viewModelScope.launch {
      repository
        .updatePermissionPreferences(
          userId = currentUserId,
          notificationsEnabled = notificationsEnabled,
          cameraEnabled = cameraEnabled,
          micEnabled = micEnabled,
        )
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Failed to save preference"
        }
    }
  }

  fun updateSecuritySettings(
    fingerprintLockEnabled: Boolean,
    passkeyEnabled: Boolean,
    appLockEnabled: Boolean,
    appLockPin: String? = null,
    feedbackLabel: String? = null,
  ) {
    viewModelScope.launch {
      repository
        .updateSecuritySettings(
          userId = currentUserId,
          fingerprintLockEnabled = fingerprintLockEnabled,
          passkeyEnabled = passkeyEnabled,
          appLockEnabled = appLockEnabled,
          appLockPin = appLockPin,
        )
        .onSuccess {
          if (appLockEnabled) {
            _isAppUnlockedThisSession.value = true
          }
          if (!feedbackLabel.isNullOrBlank()) {
            _feedbackMessage.value = feedbackLabel
          }
        }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Failed to save security setting"
        }
    }
  }

  fun unlockAppSession() {
    _isAppUnlockedThisSession.value = true
  }

  fun lockAppNow() {
    _isAppUnlockedThisSession.value = false
  }

  fun submitReport(
    targetUserId: String,
    targetDisplayName: String,
    targetUsername: String?,
    roomId: String?,
    reason: String,
  ) {
    val myProfile =
      (publicProfiles.value as? UiState.Success)?.data?.firstOrNull { it.userId == currentUserId }
    val reporterName =
      myProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: Firebase.auth.currentUser?.displayName
        ?: "Chat User"
    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .submitReport(
          reporterName = reporterName,
          reporterUsername = myProfile?.username,
          targetUserId = targetUserId,
          targetDisplayName = targetDisplayName,
          targetUsername = targetUsername,
          roomId = roomId,
          reason = reason,
        )
        .onSuccess {
          _feedbackMessage.value = "Report sent to Admin Moderation Alerts"
        }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Could not submit report"
        }
      _isActionBusy.value = false
    }
  }

  fun ignoreReport(reportId: String) {
    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .ignoreReport(reportId)
        .onSuccess { _feedbackMessage.value = "Report marked as ignored" }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Failed to ignore report"
        }
      _isActionBusy.value = false
    }
  }

  fun banUser(targetUserId: String, reportId: String? = null) {
    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .setUserBanStatus(targetUserId = targetUserId, banned = true, reportId = reportId)
        .onSuccess { _feedbackMessage.value = "User account and chat marked as banned" }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Failed to ban user"
        }
      _isActionBusy.value = false
    }
  }

  fun recoverUser(targetUserId: String, reportId: String? = null) {
    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .setUserBanStatus(targetUserId = targetUserId, banned = false, reportId = reportId)
        .onSuccess { _feedbackMessage.value = "User account recovered to active" }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Failed to recover user"
        }
      _isActionBusy.value = false
    }
  }

  suspend fun markOfflineBeforeSignOut() {
    repository.setOfflinePresence(currentUserId)
  }

  private fun <T> Flow<T>.toUiState(fallbackError: String): StateFlow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
      .catch { error -> emit(unwrapFirestoreError(error, fallbackError)) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  private fun <T> unwrapFirestoreError(error: Throwable, fallback: String): UiState<T> {
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val rootError = firestoreError ?: error
    Log.w(TAG, fallback, rootError)
    return UiState.Error(rootError.localizedMessage ?: fallback)
  }

  private companion object {
    const val TAG = "ChatFeedVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
    const val BANNED_CHAT_MESSAGE = "This account/chat is banned"
  }
}
