package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.ChatRepository
import com.example.data.firebase.UserMessageRepository
import com.example.data.local.LocalAccountStore
import com.example.data.local.LocalUsernameAccount
import com.example.data.model.AdminConfig
import com.example.data.model.BannedUserRecord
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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
  private val localAccountStore: LocalAccountStore? = null,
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

  private val _usernamePopupError = MutableStateFlow<String?>(null)
  val usernamePopupError: StateFlow<String?> = _usernamePopupError.asStateFlow()

  private val _pendingOutgoingCall = MutableStateFlow<VoiceCallSession?>(null)
  private val _callStartWithVideo = MutableStateFlow(false)
  val callStartWithVideo: StateFlow<Boolean> = _callStartWithVideo.asStateFlow()

  private val _optimisticBannerUrl = MutableStateFlow<String?>(null)

  private var typingClearJob: Job? = null
  private var activeTypingRoomId: String? = null
  private var lastTypingHeartbeatMs: Long = 0L
  private val recordedStoryViewKeys = mutableSetOf<String>()

  private val loggedIncomingCallIds = mutableSetOf<String>()
  private val markedSeenCallLogIds = mutableSetOf<String>()

  fun clearUsernamePopupError() {
    _usernamePopupError.value = null
  }

  init {
    Firebase.auth.currentUser?.let { user ->
      viewModelScope.launch {
        repository.ensureUserBootstrap(user).onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Failed to sync account"
        }
      }
    }
    viewModelScope.launch {
      voiceCalls.collect { state ->
        val list = (state as? UiState.Success)?.data ?: return@collect
        val pending = _pendingOutgoingCall.value
        if (pending != null && list.any { it.id == pending.id }) {
          _pendingOutgoingCall.value = null
        }
        list.forEach { call ->
          if (call.calleeUid == currentUserId && call.status == VoiceCallSession.STATUS_RINGING) {
            if (!call.seenByCallee) {
              launch { repository.updateVoiceCall(call.id, seenByCallee = true) }
            }
            if (call.id !in loggedIncomingCallIds) {
              loggedIncomingCallIds.add(call.id)
              launch {
                repository.logCall(
                  userId = currentUserId,
                  peerId = call.callerUid,
                  peerName = call.callerName,
                  peerAvatarUrl = call.callerAvatarUrl,
                  callType = CallLog.CALL_VOICE,
                  direction = CallLog.DIRECTION_INCOMING,
                  seen = true,
                  voiceCallId = call.id,
                  customDocId = "in_${call.id}",
                )
              }
            }
          }
          if (call.callerUid == currentUserId && call.seenByCallee) {
            val logs = (callLogs.value as? UiState.Success)?.data.orEmpty()
            val match = logs.firstOrNull { it.voiceCallId == call.id && !it.seen }
            if (match != null && match.id !in markedSeenCallLogIds) {
              markedSeenCallLogIds.add(match.id)
              launch { repository.markCallLogSeen(currentUserId, match.id) }
            }
          }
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
        if (profile.isReturningLogin && !profile.username.isNullOrBlank() && !profile.appLockPin.isNullOrBlank()) {
          repository
            .recoverAccountByCredentials(
              userId = currentUserId,
              rawUsername = profile.username,
              password = profile.appLockPin,
            )
            .onSuccess { restored ->
              _feedbackMessage.value = "Account @${restored.username} recovered successfully!"
            }
            .onFailure { err ->
              _feedbackMessage.value = err.localizedMessage ?: "Could not recover account with credentials"
            }
        } else {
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

  private val myProfileDirect: StateFlow<PublicProfile?> =
    repository
      .observeMyProfile(currentUserId)
      .catch { emit(null) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
      )

  val myBanRecord: StateFlow<BannedUserRecord?> =
    repository
      .observeMyBanRecord(currentUserId)
      .catch { emit(null) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
      )

  val bannedUsers: StateFlow<UiState<List<BannedUserRecord>>> =
    repository
      .observeBannedUsers()
      .toUiState("Failed to load banned users feed")

  val effectiveMyProfile: StateFlow<PublicProfile?> =
    combine(publicProfiles, myProfileDirect, _optimisticBannerUrl) { profilesState, direct, optimisticBanner ->
        val listMatch =
          (profilesState as? UiState.Success)?.data?.firstOrNull { it.userId == currentUserId }
        val base = direct ?: listMatch
        if (!optimisticBanner.isNullOrBlank()) {
          if (base != null) {
            base.copy(bannerUrl = optimisticBanner)
          } else {
            val user = Firebase.auth.currentUser
            PublicProfile(
              userId = currentUserId,
              displayName = user?.displayName?.takeIf { it.isNotBlank() } ?: "Chat User",
              username = user?.email?.substringBefore("@").orEmpty().ifBlank { "user" },
              bannerUrl = optimisticBanner,
            )
          }
        } else {
          base
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
      )

  val isStrictIdBanned: StateFlow<Boolean> =
    combine(myProfileDirect, myBanRecord, publicProfiles) { direct, banRecord, profilesState ->
        val listMatch =
          (profilesState as? UiState.Success)?.data?.firstOrNull { it.userId == currentUserId }
        val activeProfile = direct ?: listMatch
        val backendBanned = (activeProfile?.banned == true) || (banRecord != null)
        if (backendBanned) {
          localAccountStore?.markUserIdBanned(
            userId = currentUserId,
            username = activeProfile?.username ?: banRecord?.username,
            banned = true,
          )
          _activeRoom.value = null
          _isAdminAlertsChatOpen.value = false
          true
        } else if (activeProfile != null) {
          localAccountStore?.markUserIdBanned(
            userId = currentUserId,
            username = activeProfile.username,
            banned = false,
          )
          false
        } else {
          localAccountStore?.isUserIdBanned(currentUserId) == true
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = localAccountStore?.isUserIdBanned(currentUserId) == true,
      )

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

  val deletedRoomIds: StateFlow<Set<String>> =
    privateSettings
      .map { state ->
        (state as? UiState.Success)?.data?.deletedRoomIds?.toSet().orEmpty()
      }
      .distinctUntilChanged()
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptySet(),
      )

  val blockedUserIds: StateFlow<Set<String>> =
    privateSettings
      .map { state ->
        (state as? UiState.Success)?.data?.blockedUserIds?.toSet().orEmpty()
      }
      .distinctUntilChanged()
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptySet(),
      )

  val renamedRooms: StateFlow<Map<String, String>> =
    privateSettings
      .map { state ->
        (state as? UiState.Success)?.data?.renamedRooms.orEmpty()
      }
      .distinctUntilChanged()
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyMap(),
      )

  val chatRooms: StateFlow<UiState<List<ChatRoom>>> =
    combine(repository.observeChatRooms(currentUserId), deletedRoomIds) { rooms, deleted ->
        rooms.filter { it.id !in deleted }
      }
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
    combine(voiceCalls, _pendingOutgoingCall) { state, pending ->
        val nowMs = System.currentTimeMillis()
        val list = (state as? UiState.Success)?.data.orEmpty()
        val liveConnected =
          list.firstOrNull { it.status == VoiceCallSession.STATUS_CONNECTED }
        val liveRinging =
          list.firstOrNull { session ->
            session.status == VoiceCallSession.STATUS_RINGING &&
              ((session.updatedAt ?: session.createdAt)?.toDate()?.time?.let { ts ->
                nowMs - ts <= 5 * 60_000L
              } ?: true)
          }
        val live = liveConnected ?: liveRinging
        when {
          live != null -> live
          pending != null && list.any { it.id == pending.id } -> null
          else -> pending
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
    if (isStrictIdBanned.value) return true
    if (myBanRecord.value != null) return true
    val direct = myProfileDirect.value
    if (direct != null) return direct.banned
    val profiles = (publicProfiles.value as? UiState.Success)?.data.orEmpty()
    return profiles.firstOrNull { it.userId == currentUserId }?.banned == true
  }

  fun isRoomOrPeerBanned(room: ChatRoom): Boolean {
    if (isMyAccountBanned()) return true
    val profiles = (publicProfiles.value as? UiState.Success)?.data.orEmpty()
    val byId = profiles.associateBy { it.userId }
    val bannedIds = (bannedUsers.value as? UiState.Success)?.data.orEmpty().map { it.userId }.toSet()
    return when (room.type) {
      ChatRoom.TYPE_DIRECT -> {
        val otherUid = room.memberUids.firstOrNull { it != currentUserId }
        otherUid != null && (byId[otherUid]?.banned == true || otherUid in bannedIds)
      }
      ChatRoom.TYPE_GROUP ->
        byId[room.createdBy]?.banned == true || room.createdBy in bannedIds
      else -> false
    }
  }

  fun blockTargetIdForRoom(room: ChatRoom): String {
    return if (room.type == ChatRoom.TYPE_DIRECT) {
      room.memberUids.firstOrNull { it != currentUserId } ?: room.id
    } else {
      room.id
    }
  }

  fun isRoomOrPeerBlocked(room: ChatRoom): Boolean {
    val targetId = blockTargetIdForRoom(room)
    return targetId in blockedUserIds.value || room.id in blockedUserIds.value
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
    clearTypingStatus(_activeRoom.value?.id)
    _activeRoom.value = null
  }

  fun deleteChat(room: ChatRoom) {
    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .setRoomDeletedForUser(currentUserId, room.id, deleted = true)
        .onSuccess {
          if (_activeRoom.value?.id == room.id) {
            closeRoom()
          }
          _feedbackMessage.value = "Chat deleted"
        }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Could not delete chat"
        }
      _isActionBusy.value = false
    }
  }

  fun permanentlyDeleteChat(room: ChatRoom) {
    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .permanentlyDeleteChat(currentUserId, room)
        .onSuccess {
          if (_activeRoom.value?.id == room.id) {
            closeRoom()
          }
          _feedbackMessage.value = "Chat permanently deleted"
        }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Could not permanently delete chat"
        }
      _isActionBusy.value = false
    }
  }

  fun loginWithAccountCredentials(
    rawUsername: String,
    password: String,
    onSuccess: () -> Unit = {},
  ) {
    val cleanUsername = rawUsername.trim().removePrefix("@").lowercase()
    if (cleanUsername.isBlank() || password.isBlank()) {
      _feedbackMessage.value = "Please enter your username and password"
      return
    }
    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .recoverAccountByCredentials(
          userId = currentUserId,
          rawUsername = cleanUsername,
          password = password,
        )
        .onSuccess { restoredProfile ->
          localAccountStore?.saveAccount(
            LocalUsernameAccount(
              userId = currentUserId,
              fullName = restoredProfile.displayName,
              username = restoredProfile.username,
              dateOfBirth = restoredProfile.dateOfBirth,
              password = password,
              bio = restoredProfile.bio ?: "Hey there! Using Chat Feed.",
              avatarUrl = restoredProfile.avatarUrl,
              bannerUrl = restoredProfile.bannerUrl,
              appLockPin = null,
              appLockEnabled = false,
            ),
            makeActive = true,
          )
          _feedbackMessage.value = "Logged in as @${restoredProfile.username} successfully!"
          onSuccess()
        }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Invalid username or password"
        }
      _isActionBusy.value = false
    }
  }

  fun changeAccountPassword(
    currentPassword: String?,
    newPassword: String,
    onSuccess: () -> Unit = {},
  ) {
    val myProfile = currentMyProfile()
    val username = myProfile?.username.orEmpty()
    if (username.isBlank()) {
      _feedbackMessage.value = "Create a username before setting a password"
      return
    }
    if (newPassword.trim().length < 4) {
      _feedbackMessage.value = "New password must be at least 4 characters"
      return
    }
    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .changeAccountPassword(
          userId = currentUserId,
          username = username,
          currentPassword = currentPassword,
          newPassword = newPassword,
          profile = myProfile,
        )
        .onSuccess {
          localAccountStore?.activeAccount?.value?.let { localAcct ->
            localAccountStore.saveAccount(
              localAcct.copy(password = newPassword.trim()),
              makeActive = true,
            )
          }
          _feedbackMessage.value = "Account password changed successfully"
          onSuccess()
        }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Failed to change password"
        }
      _isActionBusy.value = false
    }
  }

  fun renameChat(room: ChatRoom, newTitle: String) {
    val cleanTitle = newTitle.trim().take(60)
    if (cleanTitle.isEmpty()) {
      _feedbackMessage.value = "Enter a valid chat name"
      return
    }
    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .renameChatForUser(currentUserId, room, cleanTitle)
        .onSuccess { _feedbackMessage.value = "Chat renamed to $cleanTitle" }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Could not rename chat"
        }
      _isActionBusy.value = false
    }
  }

  fun toggleBlockUser(targetId: String, block: Boolean) {
    if (targetId.isBlank() || targetId == currentUserId) return
    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .setUserBlocked(currentUserId, targetId, block)
        .onSuccess {
          _feedbackMessage.value = if (block) "User blocked" else "User unblocked"
        }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Could not update block status"
        }
      _isActionBusy.value = false
    }
  }

  fun onMessageInputChanged(roomId: String, input: String) {
    if (roomId.isBlank()) return
    if (input.isNotBlank()) {
      val now = System.currentTimeMillis()
      if (activeTypingRoomId != roomId || now - lastTypingHeartbeatMs >= 3000L) {
        activeTypingRoomId = roomId
        lastTypingHeartbeatMs = now
        viewModelScope.launch { repository.setTypingStatus(roomId, true) }
      }
      typingClearJob?.cancel()
      typingClearJob =
        viewModelScope.launch {
          delay(3500L)
          clearTypingStatus(roomId)
        }
    } else {
      clearTypingStatus(roomId)
    }
  }

  fun clearTypingStatus(roomId: String? = activeTypingRoomId) {
    typingClearJob?.cancel()
    typingClearJob = null
    val targetRoomId = roomId ?: return
    if (activeTypingRoomId == targetRoomId) {
      activeTypingRoomId = null
      lastTypingHeartbeatMs = 0L
      viewModelScope.launch { repository.setTypingStatus(targetRoomId, false) }
    }
  }

  fun openAdminAlertsChat() {
    if (!isAdmin.value) {
      _feedbackMessage.value = "Admin moderation is restricted to ${AdminConfig.ADMIN_EMAIL}"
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
    val myProfile = currentMyProfile()
    viewModelScope.launch {
      _isActionBusy.value = true
      val isMeBanned =
        repository.verifyUserBanStatus(currentUserId).getOrDefault(isMyAccountBanned())
      val isPeerBanned =
        repository.verifyUserBanStatus(peer.userId).getOrDefault(peer.banned)
      if (isMeBanned || isPeerBanned) {
        _feedbackMessage.value = BANNED_CHAT_MESSAGE
        _isActionBusy.value = false
        return@launch
      }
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

  fun addUserByUsername(username: String, onSuccessClose: () -> Unit) {
    _usernamePopupError.value = null
    val cleanHandle = username.trim().removePrefix("@").lowercase()
    if (cleanHandle.isBlank()) {
      _usernamePopupError.value = "Please enter a username."
      return
    }

    viewModelScope.launch {
      _isActionBusy.value = true
      try {
        val cachedProfiles = (publicProfiles.value as? UiState.Success)?.data.orEmpty()
        val liveLookupResult = repository.findProfileByUsername(cleanHandle)
        val matchedProfile =
          if (liveLookupResult.isSuccess) {
            liveLookupResult.getOrNull()
              ?: cachedProfiles.firstOrNull { it.username.equals(cleanHandle, ignoreCase = true) }
          } else {
            cachedProfiles.firstOrNull { it.username.equals(cleanHandle, ignoreCase = true) }
          }

        if (matchedProfile == null) {
          _usernamePopupError.value =
            if (liveLookupResult.isFailure && cachedProfiles.isEmpty()) {
              liveLookupResult.exceptionOrNull()?.localizedMessage ?: "Username search failed"
            } else {
              "Username @$cleanHandle does not exist."
            }
          return@launch
        }

        if (matchedProfile.userId == currentUserId) {
          _usernamePopupError.value = "You cannot add your own username (@${matchedProfile.username})."
          return@launch
        }

        val myBanned =
          repository.verifyUserBanStatus(currentUserId).getOrDefault(isMyAccountBanned())
        val peerBanned =
          repository.verifyUserBanStatus(matchedProfile.userId).getOrDefault(matchedProfile.banned)
        if (myBanned || peerBanned) {
          _usernamePopupError.value = BANNED_CHAT_MESSAGE
          _feedbackMessage.value = BANNED_CHAT_MESSAGE
          return@launch
        }

        val myProfile = currentMyProfile()
        val roomId = ChatRepository.directRoomIdFor(currentUserId, matchedProfile.userId)
        val existingRoom = (chatRooms.value as? UiState.Success)?.data?.firstOrNull { it.id == roomId }
        val peerToken =
          "${matchedProfile.username.lowercase()}#${matchedProfile.usernameVersion.coerceAtLeast(1L)}"
        if (existingRoom != null) {
          val recordedToken = existingRoom.addedHandles[currentUserId]
          if (
            recordedToken == peerToken ||
              (recordedToken == null && matchedProfile.usernameVersion <= 1L)
          ) {
            _usernamePopupError.value = "@${matchedProfile.username} is already added in chat."
            return@launch
          }
        }

        repository
          .createOrOpenDirectRoom(
            userId = currentUserId,
            peer = matchedProfile,
            myProfile = myProfile,
            enforceDuplicateHandleCheck = true,
          )
          .onSuccess { _ ->
            _usernamePopupError.value = null
            _isAdminAlertsChatOpen.value = false
            _selectedTab.value = FeedFilterTab.CHATS
            _bottomNav.value = BottomNavDestination.HOME
            _feedbackMessage.value = "Added @${matchedProfile.username} to chats"
            onSuccessClose()
          }
          .onFailure { err ->
            val msg = err.localizedMessage ?: "Unable to add user to chat"
            _usernamePopupError.value = msg
            _feedbackMessage.value = msg
          }
      } finally {
        _isActionBusy.value = false
      }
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
    val cleanBanner = bannerUrl?.trim()?.takeIf { it.isNotEmpty() }
    if (cleanBanner != null) {
      _optimisticBannerUrl.value = cleanBanner
    }
    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .updateProfile(currentUserId, displayName, username, bio, avatarUrl, bannerUrl, dateOfBirth)
        .onSuccess { _feedbackMessage.value = "Profile synced to cloud" }
        .onFailure { err ->
          if (cleanBanner != null) _optimisticBannerUrl.value = null
          _feedbackMessage.value = err.localizedMessage ?: "Could not update profile"
        }
      _isActionBusy.value = false
    }
  }

  fun updateBanner(bannerUrl: String) {
    val cleanBanner = bannerUrl.trim()
    if (cleanBanner.isEmpty()) {
      _feedbackMessage.value = "Select a banner photo or enter a valid URL"
      return
    }
    _optimisticBannerUrl.value = cleanBanner
    viewModelScope.launch {
      _isActionBusy.value = true
      repository
        .updateBannerUrl(currentUserId, cleanBanner)
        .onSuccess { _feedbackMessage.value = "Banner saved & synced to cloud" }
        .onFailure { err ->
          _optimisticBannerUrl.value = null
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
    fontPresetId: Int = 1,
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
          fontPresetId = fontPresetId,
        )
        .onSuccess { _feedbackMessage.value = "Story posted live!" }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Could not post story"
        }
      _isActionBusy.value = false
    }
  }

  fun incrementStoryView(statusId: String) {
    if (statusId.isBlank()) return
    val story = (statuses.value as? UiState.Success)?.data?.firstOrNull { it.id == statusId }
    if (story != null && (story.userId == currentUserId || currentUserId in story.viewedBy)) {
      return
    }
    val viewKey = "$currentUserId:$statusId"
    if (!recordedStoryViewKeys.add(viewKey)) return
    viewModelScope.launch {
      repository.incrementStatusViewCount(statusId).onFailure {
        recordedStoryViewKeys.remove(viewKey)
      }
    }
  }

  fun sendStoryReply(recipientUserId: String, text: String) {
    val peer = (publicProfiles.value as? UiState.Success)?.data?.firstOrNull { it.userId == recipientUserId }
    if (peer == null) {
      _feedbackMessage.value = "Could not send reply: user not found"
      return
    }
    val myProfile = currentMyProfile()
    val senderName =
      myProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: Firebase.auth.currentUser?.displayName
        ?: "Chat User"
    val senderAvatar = myProfile?.avatarUrl ?: Firebase.auth.currentUser?.photoUrl?.toString()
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
          messageRepository
            .createMessage(
              room = room,
              senderName = senderName,
              senderAvatarUrl = senderAvatar,
              text = text,
              messageType = ChatMessage.TYPE_TEXT,
            )
            .onSuccess { _feedbackMessage.value = "Reply sent successfully!" }
            .onFailure { err ->
              _feedbackMessage.value = err.localizedMessage ?: "Reply failed to send"
            }
        }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Could not send reply"
        }
      _isActionBusy.value = false
    }
  }

  fun refreshData() {
    viewModelScope.launch {
      _isActionBusy.value = true
      delay(600L)
      _feedbackMessage.value = "Chat feed synced live from Firestore!"
      _isActionBusy.value = false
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
    startWithVideo: Boolean = false,
  ) {
    val profiles = (publicProfiles.value as? UiState.Success)?.data.orEmpty()
    val peerProfile = profiles.firstOrNull { it.userId == peerId }
    val bannedIds = (bannedUsers.value as? UiState.Success)?.data.orEmpty().map { it.userId }.toSet()
    if (isMyAccountBanned() || peerProfile?.banned == true || peerId in bannedIds) {
      _feedbackMessage.value = BANNED_CHAT_MESSAGE
      return
    }
    if (peerId in blockedUserIds.value || roomId in blockedUserIds.value) {
      _feedbackMessage.value = "User is blocked. Unblock from chat options first."
      return
    }
    if (peerId.isBlank() || peerId == currentUserId) {
      _feedbackMessage.value = "Select a user to start a call"
      return
    }
    val myProfile = currentMyProfile()
    val callerName =
      myProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: Firebase.auth.currentUser?.displayName
        ?: "Chat User"
    val callerAvatar = myProfile?.avatarUrl ?: Firebase.auth.currentUser?.photoUrl?.toString()

    _callStartWithVideo.value = startWithVideo
    val optimistic =
      VoiceCallSession(
        id = "pending_${System.currentTimeMillis()}",
        callerUid = currentUserId,
        callerName = callerName,
        callerAvatarUrl = callerAvatar,
        calleeUid = peerId,
        calleeName = peerName,
        calleeAvatarUrl = peerAvatarUrl,
        roomId = roomId,
        status = VoiceCallSession.STATUS_RINGING,
      )
    _pendingOutgoingCall.value = optimistic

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
        .onSuccess { created ->
          if (_pendingOutgoingCall.value != null) {
            _pendingOutgoingCall.value = created
          }
          repository.logCall(
            userId = currentUserId,
            peerId = peerId,
            peerName = peerName,
            peerAvatarUrl = peerAvatarUrl,
            callType = if (startWithVideo) CallLog.CALL_VIDEO else CallLog.CALL_VOICE,
            direction = CallLog.DIRECTION_OUTGOING,
            seen = false,
            voiceCallId = created.id,
          )
        }
        .onFailure { err ->
          _pendingOutgoingCall.value = null
          _feedbackMessage.value = err.localizedMessage ?: "Unable to start call"
        }
    }
  }

  fun acceptVoiceCall(callId: String) {
    if (callId.startsWith("pending_")) return
    if (isMyAccountBanned()) {
      _feedbackMessage.value = BANNED_CHAT_MESSAGE
      return
    }
    _pendingOutgoingCall.value = null
    viewModelScope.launch {
      repository
        .updateVoiceCall(
          callId = callId,
          status = VoiceCallSession.STATUS_CONNECTED,
          seenByCallee = true,
        )
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Failed to answer call"
        }
    }
  }

  fun declineVoiceCall(callId: String) {
    _pendingOutgoingCall.value = null
    _callStartWithVideo.value = false
    if (callId.startsWith("pending_")) return
    viewModelScope.launch {
      repository
        .updateVoiceCall(
          callId = callId,
          status = VoiceCallSession.STATUS_DECLINED,
          seenByCallee = true,
        )
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Failed to decline call"
        }
    }
  }

  fun endVoiceCall(callId: String) {
    _pendingOutgoingCall.value = null
    _callStartWithVideo.value = false
    if (callId.startsWith("pending_")) return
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
    if (session.id.startsWith("pending_")) {
      _pendingOutgoingCall.value =
        if (isCaller) session.copy(callerMuted = !session.callerMuted)
        else session.copy(calleeMuted = !session.calleeMuted)
      return
    }
    viewModelScope.launch {
      repository.updateVoiceCall(
        callId = session.id,
        callerMuted = if (isCaller) !session.callerMuted else null,
        calleeMuted = if (!isCaller) !session.calleeMuted else null,
      )
    }
  }

  fun toggleVoiceCallSpeaker(session: VoiceCallSession) {
    if (session.id.startsWith("pending_")) {
      _pendingOutgoingCall.value = session.copy(speakerOn = !session.speakerOn)
      return
    }
    viewModelScope.launch {
      repository.updateVoiceCall(
        callId = session.id,
        speakerOn = !session.speakerOn,
      )
    }
  }

  private fun currentMyProfile(): PublicProfile? =
    effectiveMyProfile.value
      ?: myProfileDirect.value
      ?: (publicProfiles.value as? UiState.Success)?.data?.firstOrNull { it.userId == currentUserId }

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
    if (!isAdmin.value) {
      _feedbackMessage.value = "Admin moderation is restricted to ${AdminConfig.ADMIN_EMAIL}"
      return
    }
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

  fun banUser(targetUserId: String, reportId: String? = null, reason: String? = null) {
    if (!isAdmin.value) {
      _feedbackMessage.value = "Admin moderation is restricted to ${AdminConfig.ADMIN_EMAIL}"
      return
    }
    viewModelScope.launch {
      _isActionBusy.value = true
      val profiles = (publicProfiles.value as? UiState.Success)?.data.orEmpty()
      val targetHandle = profiles.firstOrNull { it.userId == targetUserId }?.username
      repository
        .setUserBanStatus(
          targetUserId = targetUserId,
          banned = true,
          reportId = reportId,
          reason = reason,
        )
        .onSuccess {
          localAccountStore?.markUserIdBanned(targetUserId, targetHandle, banned = true)
          _feedbackMessage.value = "Account ID strictly banned & synced"
        }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Failed to ban user"
        }
      _isActionBusy.value = false
    }
  }

  fun banUserByIdOrHandle(query: String, reason: String? = null) {
    if (!isAdmin.value) {
      _feedbackMessage.value = "Admin moderation is restricted to ${AdminConfig.ADMIN_EMAIL}"
      return
    }
    val cleanQuery = query.trim()
    if (cleanQuery.isEmpty()) {
      _feedbackMessage.value = "Enter a User ID or @username to ban"
      return
    }
    viewModelScope.launch {
      _isActionBusy.value = true
      val normalizedHandle = cleanQuery.removePrefix("@").lowercase()
      val profiles = (publicProfiles.value as? UiState.Success)?.data.orEmpty()
      val matchedProfile =
        profiles.firstOrNull {
          it.userId.equals(cleanQuery, ignoreCase = false) ||
            it.username.equals(normalizedHandle, ignoreCase = true)
        } ?: repository.findProfileByUsername(normalizedHandle).getOrNull()

      val targetUserId = matchedProfile?.userId ?: cleanQuery.removePrefix("@")
      if (targetUserId == currentUserId) {
        _feedbackMessage.value = "Cannot ban your own currently signed-in account."
        _isActionBusy.value = false
        return@launch
      }
      repository
        .setUserBanStatus(
          targetUserId = targetUserId,
          banned = true,
          reportId = null,
          reason = reason,
        )
        .onSuccess {
          localAccountStore?.markUserIdBanned(
            userId = targetUserId,
            username = matchedProfile?.username,
            banned = true,
          )
          _feedbackMessage.value = "Account ID $targetUserId strictly banned"
        }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Failed to ban account ID"
        }
      _isActionBusy.value = false
    }
  }

  fun recoverUser(targetUserId: String, reportId: String? = null) {
    if (!isAdmin.value) {
      _feedbackMessage.value = "Admin moderation is restricted to ${AdminConfig.ADMIN_EMAIL}"
      return
    }
    viewModelScope.launch {
      _isActionBusy.value = true
      val profiles = (publicProfiles.value as? UiState.Success)?.data.orEmpty()
      val targetHandle = profiles.firstOrNull { it.userId == targetUserId }?.username
      repository
        .setUserBanStatus(targetUserId = targetUserId, banned = false, reportId = reportId)
        .onSuccess {
          localAccountStore?.markUserIdBanned(targetUserId, targetHandle, banned = false)
          _feedbackMessage.value = "Account ID recovered to active"
        }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Failed to recover user"
        }
      _isActionBusy.value = false
    }
  }

  suspend fun markOfflineBeforeSignOut() {
    clearTypingStatus()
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
