package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AdminConfig
import com.example.data.model.ChatMessage
import com.example.data.model.ChatRoom
import com.example.data.model.ModerationReport
import com.example.data.model.PublicProfile
import com.example.data.model.StatusUpdate
import com.example.data.model.VoiceCallSession
import com.example.ui.components.ChatFeedBottomBar
import com.example.ui.components.ChatFeedBrandTitle
import com.example.ui.components.ChatItemCompactMenuDialog
import com.example.ui.components.ChatRoomCard
import com.example.ui.components.EmptyFeedState
import com.example.ui.components.FullScreenPhotoViewerDialog
import com.example.ui.components.ProfilePreviewPopup
import com.example.ui.components.ProfilePreviewTarget
import com.example.ui.components.RenameChatDialog
import com.example.ui.components.StoriesStrip
import com.example.ui.components.formatChatTimestamp
import com.example.ui.theme.DeepPlum
import com.example.ui.theme.InputFill
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PaleBlueBorder
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SoftBlueTint
import com.example.ui.viewmodel.BottomNavDestination
import com.example.ui.viewmodel.ChatFeedViewModel
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.FeedFilterTab
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay

private data class ReportTarget(
  val userId: String,
  val displayName: String,
  val username: String?,
  val roomId: String?,
)

@Composable
fun HomeFeedScreen(
  viewModel: ChatFeedViewModel,
  chatViewModel: ChatViewModel,
  isNetworkOnline: Boolean = true,
  isDarkTheme: Boolean = false,
  onToggleTheme: () -> Unit = {},
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
  val bottomNav by viewModel.bottomNav.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val isSearchVisible by viewModel.isSearchVisible.collectAsStateWithLifecycle()
  val activeRoom by viewModel.activeRoom.collectAsStateWithLifecycle()
  val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
  val chatFeedbackMessage by chatViewModel.feedbackMessage.collectAsStateWithLifecycle()
  val isActionBusy by viewModel.isActionBusy.collectAsStateWithLifecycle()

  val chatRoomsState by viewModel.chatRooms.collectAsStateWithLifecycle()
  val profilesState by viewModel.publicProfiles.collectAsStateWithLifecycle()
  val statusesState by viewModel.statuses.collectAsStateWithLifecycle()
  val callLogsState by viewModel.callLogs.collectAsStateWithLifecycle()
  val privateSettingsState by viewModel.privateSettings.collectAsStateWithLifecycle()
  val currentUserEmail by viewModel.currentUserEmail.collectAsStateWithLifecycle()
  val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
  val moderationReportsState by viewModel.moderationReports.collectAsStateWithLifecycle()
  val bannedUsersState by viewModel.bannedUsers.collectAsStateWithLifecycle()
  val effectiveMyProfile by viewModel.effectiveMyProfile.collectAsStateWithLifecycle()
  val isStrictIdBanned by viewModel.isStrictIdBanned.collectAsStateWithLifecycle()
  val myBanRecord by viewModel.myBanRecord.collectAsStateWithLifecycle()
  val activeMessagesState by chatViewModel.messages.collectAsStateWithLifecycle()
  val reactionsByMessageId by chatViewModel.reactionsByMessageId.collectAsStateWithLifecycle()
  val blockedUserIds by viewModel.blockedUserIds.collectAsStateWithLifecycle()
  val renamedRooms by viewModel.renamedRooms.collectAsStateWithLifecycle()
  val isAppUnlockedThisSession by viewModel.isAppUnlockedThisSession.collectAsStateWithLifecycle()
  val isAdminAlertsChatOpen by viewModel.isAdminAlertsChatOpen.collectAsStateWithLifecycle()
  val activeVoiceCall by viewModel.activeVoiceCall.collectAsStateWithLifecycle()
  val callStartWithVideo by viewModel.callStartWithVideo.collectAsStateWithLifecycle()
  val usernamePopupError by viewModel.usernamePopupError.collectAsStateWithLifecycle()

  var callConnectedElapsedMs by remember(activeVoiceCall?.id) { mutableLongStateOf(0L) }
  LaunchedEffect(activeVoiceCall?.id, activeVoiceCall?.status) {
    if (activeVoiceCall?.status == VoiceCallSession.STATUS_CONNECTED) {
      while (true) {
        delay(1000L)
        callConnectedElapsedMs += 1000L
      }
    } else {
      callConnectedElapsedMs = 0L
    }
  }

  LaunchedEffect(activeRoom?.id) {
    chatViewModel.bindToRoom(activeRoom)
  }

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(feedbackMessage) {
    val msg = feedbackMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearFeedback()
  }

  var showOverflowMenu by remember { mutableStateOf(false) }
  var showEditProfileDialog by remember { mutableStateOf(false) }
  var showNewGroupDialog by remember { mutableStateOf(false) }
  var showStoryCreatorDialog by remember { mutableStateOf(false) }
  var showUsernamePopup by remember { mutableStateOf(false) }
  var showAdminModerationModal by remember { mutableStateOf(false) }
  var selectedReportForModal by remember { mutableStateOf<ModerationReport?>(null) }
  var reportTarget by remember { mutableStateOf<ReportTarget?>(null) }
  var viewingStoryId by remember { mutableStateOf<String?>(null) }
  var isCallMinimized by remember(activeVoiceCall?.id) { mutableStateOf(false) }
  var selectedRoomForMenu by remember { mutableStateOf<ChatRoom?>(null) }
  var renamingRoom by remember { mutableStateOf<ChatRoom?>(null) }
  var profilePreviewTarget by remember { mutableStateOf<ProfilePreviewTarget?>(null) }
  var fullScreenPhotoTarget by remember { mutableStateOf<ProfilePreviewTarget?>(null) }

  LaunchedEffect(activeVoiceCall?.id, activeVoiceCall?.status) {
    val call = activeVoiceCall ?: return@LaunchedEffect
    val isCaller = call.callerUid == viewModel.currentUserId
    if ((!isCaller && call.status == VoiceCallSession.STATUS_RINGING) ||
      call.status == VoiceCallSession.STATUS_CONNECTED
    ) {
      isCallMinimized = false
    }
  }

  val profilesList = (profilesState as? UiState.Success)?.data.orEmpty()
  val profilesById = remember(profilesList) { profilesList.associateBy { it.userId } }
  val myProfile = effectiveMyProfile ?: profilesById[viewModel.currentUserId]
  val fallbackName = Firebase.auth.currentUser?.displayName ?: "Chat User"
  val liveStories = (statusesState as? UiState.Success)?.data.orEmpty()
  val myActiveStory = liveStories.firstOrNull { it.userId == viewModel.currentUserId }
  val activeViewingStory = viewingStoryId?.let { id -> liveStories.firstOrNull { it.id == id } }
  val chatRoomsList = (chatRoomsState as? UiState.Success)?.data.orEmpty()
  val moderationReportsList = (moderationReportsState as? UiState.Success)?.data.orEmpty()
  val bannedUsersList = (bannedUsersState as? UiState.Success)?.data.orEmpty()
  val bannedIdsSet = remember(bannedUsersList) { bannedUsersList.map { it.userId }.toSet() }
  val latestPendingOnlyReport =
    moderationReportsList.firstOrNull { it.status == ModerationReport.STATUS_PENDING }
  val latestPendingReport = latestPendingOnlyReport ?: moderationReportsList.firstOrNull()
  val pendingModerationCount =
    moderationReportsList.count { it.status == ModerationReport.STATUS_PENDING }
  var lastAutoTriggeredReportId by remember { mutableStateOf<String?>(null) }

  if (isStrictIdBanned) {
    BannedAccountLockScreen(
      userId = viewModel.currentUserId,
      displayName = myProfile?.displayName ?: fallbackName,
      username = myProfile?.username,
      reason = myBanRecord?.reason,
      onSignOut = onSignOut,
      modifier = modifier,
    )
    return
  }

  LaunchedEffect(isAdmin, latestPendingOnlyReport?.id) {
    val pending = latestPendingOnlyReport ?: return@LaunchedEffect
    if (isAdmin && pending.id != lastAutoTriggeredReportId) {
      lastAutoTriggeredReportId = pending.id
      selectedReportForModal = pending
      showAdminModerationModal = true
    }
  }

  LaunchedEffect(activeRoom?.id, profilesList, bannedIdsSet) {
    val room = activeRoom ?: return@LaunchedEffect
    if (viewModel.isRoomOrPeerBanned(room)) {
      viewModel.closeRoom()
      viewModel.showFeedback("This account/chat is banned")
    }
  }

  if (bottomNav != BottomNavDestination.HOME && activeRoom == null && !isAdminAlertsChatOpen && activeViewingStory == null) {
    BackHandler { viewModel.selectBottomNav(BottomNavDestination.HOME) }
  }

  if (isAdmin && isAdminAlertsChatOpen) {
    Box(modifier = modifier.fillMaxSize()) {
      AdminAlertsChatScreen(
        currentUserId = viewModel.currentUserId,
        currentUserEmail = currentUserEmail,
        reportsState = moderationReportsState,
        profilesById = profilesById,
        isBusy = isActionBusy,
        onBack = { viewModel.closeAdminAlertsChat() },
        onOpenFullModerationModal = {
          selectedReportForModal = null
          showAdminModerationModal = true
        },
        onIgnoreReport = { reportId -> viewModel.ignoreReport(reportId) },
        onBanUser = { targetUid, reportId -> viewModel.banUser(targetUid, reportId) },
        onRecoverUser = { targetUid, reportId -> viewModel.recoverUser(targetUid, reportId) },
        modifier = Modifier.fillMaxSize(),
      )
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp),
      )
      if (showAdminModerationModal) {
        AdminModerationModal(
          currentUserId = viewModel.currentUserId,
          currentUserEmail = currentUserEmail,
          reportsState = moderationReportsState,
          profiles = profilesList,
          chatRooms = chatRoomsList,
          isBusy = isActionBusy,
          bannedUsers = bannedUsersList,
          initialReport = selectedReportForModal,
          onBanByIdOrHandle = { query, reason -> viewModel.banUserByIdOrHandle(query, reason) },
          onDismiss = {
            showAdminModerationModal = false
            selectedReportForModal = null
          },
          onIgnoreReport = { reportId -> viewModel.ignoreReport(reportId) },
          onBanUser = { targetUid, reportId -> viewModel.banUser(targetUid, reportId) },
          onRecoverUser = { targetUid, reportId -> viewModel.recoverUser(targetUid, reportId) },
        )
      }
      activeVoiceCall?.let { callSession ->
        if (isCallMinimized) {
          MinimizedCallBanner(
            session = callSession,
            currentUserId = viewModel.currentUserId,
            onExpand = { isCallMinimized = false },
            onAccept = { viewModel.acceptVoiceCall(it) },
            onEnd = { viewModel.endVoiceCall(it) },
            modifier = Modifier.align(Alignment.TopCenter),
          )
        } else {
          VoiceCallOverlay(
            session = callSession,
            currentUserId = viewModel.currentUserId,
            isDarkTheme = isDarkTheme,
            initialVideoEnabled = callStartWithVideo,
            connectedElapsedMs = callConnectedElapsedMs,
            availablePeers = profilesList,
            onAccept = { viewModel.acceptVoiceCall(it) },
            onDecline = { viewModel.declineVoiceCall(it) },
            onEnd = { viewModel.endVoiceCall(it) },
            onToggleMute = { viewModel.toggleVoiceCallMute(it) },
            onToggleSpeaker = { viewModel.toggleVoiceCallSpeaker(it) },
            onMinimize = { isCallMinimized = true },
            onToggleTheme = onToggleTheme,
            onNotify = { msg -> viewModel.showFeedback(msg) },
          )
        }
      }
    }
    return
  }

  val currentRoom = activeRoom
  if (currentRoom != null) {
    val liveRoom = chatRoomsList.firstOrNull { it.id == currentRoom.id } ?: currentRoom
    val (resolvedTitle, resolvedAvatar) =
      resolveRoomDisplay(liveRoom, viewModel.currentUserId, profilesById, renamedRooms)
    val otherUid =
      if (liveRoom.type == ChatRoom.TYPE_DIRECT) {
        liveRoom.memberUids.firstOrNull { it != viewModel.currentUserId }
      } else {
        liveRoom.createdBy.takeIf { it != viewModel.currentUserId }
          ?: liveRoom.memberUids.firstOrNull { it != viewModel.currentUserId }
      }
    val peerProfile = otherUid?.let { profilesById[it] }
    val isPeerVerified =
      liveRoom.type == ChatRoom.TYPE_DIRECT &&
        peerProfile != null &&
        AdminConfig.hasExclusiveBlueTick(
          verified = peerProfile.verified,
          username = peerProfile.username,
        )
    val isRoomBanned = viewModel.isRoomOrPeerBanned(liveRoom)
    val isPeerBlocked = viewModel.isRoomOrPeerBlocked(liveRoom)
    val canReport = otherUid != null && otherUid != viewModel.currentUserId

    val mySenderName = myProfile?.displayName?.takeIf { it.isNotBlank() } ?: fallbackName
    val mySenderAvatar = myProfile?.avatarUrl ?: Firebase.auth.currentUser?.photoUrl?.toString()
    Box(modifier = modifier.fillMaxSize()) {
      ChatRoomScreen(
        room = liveRoom,
        displayTitle = resolvedTitle,
        displayAvatarUrl = resolvedAvatar,
        displayBannerUrl = peerProfile?.bannerUrl,
        currentUserId = viewModel.currentUserId,
        profilesById = profilesById,
        isPeerVerified = isPeerVerified,
        isPeerHasActiveStory = otherUid != null && liveStories.any { it.userId == otherUid },
        isRoomBanned = isRoomBanned,
        isPeerBlocked = isPeerBlocked,
        canReport = canReport,
        isNetworkOnline = isNetworkOnline,
        isDarkTheme = isDarkTheme,
        onToggleTheme = onToggleTheme,
        messagesState = activeMessagesState,
        reactionsByMessageId = reactionsByMessageId,
        feedbackMessage = chatFeedbackMessage ?: feedbackMessage,
        onClearFeedback = {
          chatViewModel.clearFeedback()
          viewModel.clearFeedback()
        },
        onBack = { viewModel.closeRoom() },
        onSendMessage = { text, type, replyQuote ->
          viewModel.clearTypingStatus(liveRoom.id)
          when {
            viewModel.isRoomOrPeerBanned(liveRoom) ->
              viewModel.showFeedback("This account/chat is banned")
            viewModel.isRoomOrPeerBlocked(liveRoom) ->
              viewModel.showFeedback("This user is blocked. Unblock from chat options to message.")
            else -> {
              chatViewModel.sendMessage(
                collectionPath = "chat_rooms/${liveRoom.id}/messages",
                text = text,
                senderName = mySenderName,
                senderAvatarUrl = mySenderAvatar,
                roomVisibility = liveRoom.visibility,
                memberUids = liveRoom.memberUids,
                messageType = type,
                replyToMessageId = replyQuote?.messageId,
                replyToSenderName = replyQuote?.senderName,
                replyToText = replyQuote?.text,
                replyToMessageType = replyQuote?.messageType,
              )
            }
          }
        },
        onSendVoiceMessage = { audioBase64, durationMs, text, replyQuote ->
          viewModel.clearTypingStatus(liveRoom.id)
          when {
            viewModel.isRoomOrPeerBanned(liveRoom) ->
              viewModel.showFeedback("This account/chat is banned")
            viewModel.isRoomOrPeerBlocked(liveRoom) ->
              viewModel.showFeedback("This user is blocked. Unblock from chat options to message.")
            else -> {
              chatViewModel.sendMessage(
                collectionPath = "chat_rooms/${liveRoom.id}/messages",
                text = text,
                senderName = mySenderName,
                senderAvatarUrl = mySenderAvatar,
                roomVisibility = liveRoom.visibility,
                memberUids = liveRoom.memberUids,
                messageType = ChatMessage.TYPE_VOICE,
                audioBase64 = audioBase64,
                audioDurationMs = durationMs,
                replyToMessageId = replyQuote?.messageId,
                replyToSenderName = replyQuote?.senderName,
                replyToText = replyQuote?.text,
                replyToMessageType = replyQuote?.messageType,
              )
            }
          }
        },
        onUpdateMessage = { msgId, newText -> chatViewModel.updateMessage(msgId, newText) },
        onDeleteMessage = { msgId -> chatViewModel.deleteMessage(msgId) },
        onToggleReaction = { msg, emoji ->
          chatViewModel.toggleReaction(msg, emoji, mySenderName)
        },
        onMarkMessagesRead = { messageIds -> chatViewModel.markMessagesAsRead(messageIds) },
        onTypingInputChanged = { input -> viewModel.onMessageInputChanged(liveRoom.id, input) },
        onClearTyping = { viewModel.clearTypingStatus(liveRoom.id) },
        onHeaderAvatarClick = {
          profilePreviewTarget =
            buildProfilePreviewTarget(
              room = liveRoom,
              currentUserId = viewModel.currentUserId,
              profilesById = profilesById,
              renamedRooms = renamedRooms,
              isBanned = isRoomBanned,
              isBlocked = isPeerBlocked,
            )
        },
        onStartVoiceCall = { peerId, peerName, peerAvatar, startWithVideo ->
          viewModel.startVoiceCall(peerId, peerName, peerAvatar, liveRoom.id, startWithVideo)
        },
        onLogCall = { peerId, peerName, peerAvatar, callType ->
          viewModel.logCall(peerId, peerName, peerAvatar, callType)
        },
        onReportRoom = {
          if (otherUid != null && otherUid != viewModel.currentUserId) {
            reportTarget =
              ReportTarget(
                userId = otherUid,
                displayName = peerProfile?.displayName ?: resolvedTitle,
                username = peerProfile?.username,
                roomId = liveRoom.id,
              )
          }
        },
        onNotify = { msg -> viewModel.showFeedback(msg) },
        modifier = Modifier.fillMaxSize(),
      )

      activeVoiceCall?.let { callSession ->
        if (isCallMinimized) {
          MinimizedCallBanner(
            session = callSession,
            currentUserId = viewModel.currentUserId,
            onExpand = { isCallMinimized = false },
            onAccept = { viewModel.acceptVoiceCall(it) },
            onEnd = { viewModel.endVoiceCall(it) },
            modifier = Modifier.align(Alignment.TopCenter),
          )
        } else {
          VoiceCallOverlay(
            session = callSession,
            currentUserId = viewModel.currentUserId,
            isDarkTheme = isDarkTheme,
            initialVideoEnabled = callStartWithVideo,
            connectedElapsedMs = callConnectedElapsedMs,
            availablePeers = profilesList,
            onAccept = { viewModel.acceptVoiceCall(it) },
            onDecline = { viewModel.declineVoiceCall(it) },
            onEnd = { viewModel.endVoiceCall(it) },
            onToggleMute = { viewModel.toggleVoiceCallMute(it) },
            onToggleSpeaker = { viewModel.toggleVoiceCallSpeaker(it) },
            onMinimize = { isCallMinimized = true },
            onToggleTheme = onToggleTheme,
            onNotify = { msg -> viewModel.showFeedback(msg) },
          )
        }
      }
    }

    profilePreviewTarget?.let { target ->
      ProfilePreviewPopup(
        target = target,
        onDismiss = { profilePreviewTarget = null },
        onExpandFullScreen = {
          profilePreviewTarget = null
          fullScreenPhotoTarget = target
        },
        onOpenChat = null,
      )
    }

    fullScreenPhotoTarget?.let { target ->
      FullScreenPhotoViewerDialog(
        title = target.displayName,
        username = target.username,
        photoUrl = target.photoUrl ?: target.bannerUrl,
        isBanned = target.isBanned,
        onDismiss = { fullScreenPhotoTarget = null },
      )
    }

    reportTarget?.let { target ->
      ReportModerationDialog(
        targetDisplayName = target.displayName,
        targetUsername = target.username,
        isBusy = isActionBusy,
        onDismiss = { reportTarget = null },
        onSubmit = { reason ->
          viewModel.submitReport(
            targetUserId = target.userId,
            targetDisplayName = target.displayName,
            targetUsername = target.username,
            roomId = target.roomId,
            reason = reason,
          )
          reportTarget = null
        },
      )
    }
    return
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = {
      ChatFeedBottomBar(
        selectedTab = selectedTab,
        selectedBottomNav = bottomNav,
        onSelectChats = { viewModel.selectFilterTab(FeedFilterTab.CHATS) },
        onSelectGroups = { viewModel.selectFilterTab(FeedFilterTab.GROUPS) },
        onCenterClick = { showStoryCreatorDialog = true },
        onSelectCalls = { viewModel.selectFilterTab(FeedFilterTab.CALLS) },
        onSelectSettings = { viewModel.selectBottomNav(BottomNavDestination.SETTINGS) },
      )
    },
    floatingActionButton = {
      if (bottomNav == BottomNavDestination.HOME || bottomNav == BottomNavDestination.PEOPLE) {
        FloatingActionButton(
          onClick = {
            if (bottomNav == BottomNavDestination.HOME && selectedTab == FeedFilterTab.GROUPS) {
              showNewGroupDialog = true
            } else if (bottomNav == BottomNavDestination.HOME && selectedTab == FeedFilterTab.STATUS) {
              showStoryCreatorDialog = true
            } else {
              showUsernamePopup = true
            }
          },
          shape = CircleShape,
          containerColor = PrimaryBlue,
          contentColor = Color.White,
          elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
          modifier = Modifier.size(54.dp).testTag("fab_compose"),
        ) {
          Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = stringResource(R.string.cd_new_chat),
            modifier = Modifier.size(22.dp),
          )
        }
      }
    },
    modifier = modifier.fillMaxSize(),
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(bottom = innerPadding.calculateBottomPadding()),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(modifier = Modifier.fillMaxSize().widthIn(max = 720.dp)) {
        // Main Blue Edition Gradient Top Header (hidden on ProfileSettingsScreen which uses its own Profile header)
        if (bottomNav != BottomNavDestination.SETTINGS && bottomNav != BottomNavDestination.PROFILE) {
          Column(modifier = Modifier.fillMaxWidth()) {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .background(Brush.horizontalGradient(listOf(RoyalBlue, PrimaryBlue, SkyBlue)))
                  .statusBarsPadding()
                  .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("top_brand_row"),
              ) {
                Box(
                  modifier =
                    Modifier.size(34.dp)
                      .clip(RoundedCornerShape(10.dp))
                      .background(Color.White),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Filled.Chat,
                    contentDescription = null,
                    tint = PrimaryBlue,
                    modifier = Modifier.size(19.dp),
                  )
                }
                Spacer(modifier = Modifier.width(10.dp))
                ChatFeedBrandTitle(onDarkBackground = true)
              }

              Row(verticalAlignment = Alignment.CenterVertically) {
                if (isAdmin) {
                  Box {
                    IconButton(
                      onClick = {
                        selectedReportForModal = null
                        showAdminModerationModal = true
                      },
                      modifier = Modifier.testTag("top_admin_moderation_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.AdminPanelSettings,
                        contentDescription = "Admin Moderation Alerts",
                        tint = Color.White,
                      )
                    }
                    if (pendingModerationCount > 0) {
                      Box(
                        modifier =
                          Modifier.align(Alignment.TopEnd)
                            .padding(top = 4.dp, end = 4.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        contentAlignment = Alignment.Center,
                      ) {
                        Text(
                          text = pendingModerationCount.toString(),
                          style = MaterialTheme.typography.labelSmall,
                          color = Color.White,
                          fontWeight = FontWeight.Bold,
                        )
                      }
                    }
                  }
                }
                IconButton(
                  onClick = { viewModel.selectBottomNav(BottomNavDestination.PEOPLE) },
                  modifier = Modifier.testTag("top_people_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.People,
                    contentDescription = stringResource(R.string.nav_people),
                    tint = Color.White,
                  )
                }
                IconButton(
                  onClick = { viewModel.toggleSearch() },
                  modifier = Modifier.testTag("top_search_button"),
                ) {
                  Icon(
                    imageVector = if (isSearchVisible) Icons.Filled.Close else Icons.Filled.Search,
                    contentDescription = stringResource(R.string.cd_search),
                    tint = Color.White,
                  )
                }
                Box {
                  IconButton(
                    onClick = { showOverflowMenu = true },
                    modifier = Modifier.testTag("top_more_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.MoreVert,
                      contentDescription = stringResource(R.string.cd_more_options),
                      tint = Color.White,
                    )
                  }
                  DropdownMenu(
                    expanded = showOverflowMenu,
                    onDismissRequest = { showOverflowMenu = false },
                  ) {
                    if (isAdmin) {
                      DropdownMenuItem(
                        text = {
                          Text(
                            if (pendingModerationCount > 0) {
                              "Admin Moderation Alerts ($pendingModerationCount)"
                            } else {
                              "Admin Moderation Alerts"
                            }
                          )
                        },
                        onClick = {
                          showOverflowMenu = false
                          selectedReportForModal = null
                          showAdminModerationModal = true
                        },
                      )
                    }
                    DropdownMenuItem(
                      text = { Text("Global Community") },
                      onClick = {
                        showOverflowMenu = false
                        viewModel.openGlobalCommunityRoom()
                      },
                    )
                    DropdownMenuItem(
                      text = { Text("Add by @username") },
                      onClick = {
                        showOverflowMenu = false
                        showUsernamePopup = true
                      },
                    )
                    DropdownMenuItem(
                      text = { Text(stringResource(R.string.new_group_title)) },
                      onClick = {
                        showOverflowMenu = false
                        showNewGroupDialog = true
                      },
                    )
                    DropdownMenuItem(
                      text = { Text(stringResource(R.string.nav_profile)) },
                      onClick = {
                        showOverflowMenu = false
                        viewModel.selectBottomNav(BottomNavDestination.PROFILE)
                      },
                    )
                    DropdownMenuItem(
                      text = { Text(stringResource(R.string.profile_edit_title)) },
                      onClick = {
                        showOverflowMenu = false
                        showEditProfileDialog = true
                      },
                    )
                    DropdownMenuItem(
                      text = { Text(if (isDarkTheme) "White Theme" else "Black Theme") },
                      leadingIcon = {
                        Icon(
                          imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                          contentDescription = null,
                        )
                      },
                      onClick = {
                        showOverflowMenu = false
                        onToggleTheme()
                      },
                    )
                    DropdownMenuItem(
                      text = { Text(stringResource(R.string.action_sign_out)) },
                      onClick = {
                        showOverflowMenu = false
                        onSignOut()
                      },
                    )
                  }
                }
              }
            }
          }

          AnimatedVisibility(visible = isSearchVisible) {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
              OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.updateSearchQuery(it) },
                placeholder = { Text(stringResource(R.string.search_chats_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors =
                  OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedBorderColor = PrimaryBlue,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                  ),
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("search_input_field"),
              )
            }
          }
        }
        }

        AnimatedVisibility(visible = !isNetworkOnline) {
          Surface(
            color = Color(0xFFFEF3C7),
            modifier = Modifier.fillMaxWidth().testTag("offline_sync_banner"),
          ) {
            Text(
              text = "Offline — messages & edits will sync live when reconnected",
              style = MaterialTheme.typography.labelMedium,
              color = Color(0xFF92400E),
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
          }
        }

        // Main Content Body
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          when (bottomNav) {
            BottomNavDestination.HOME -> {
              when (selectedTab) {
                FeedFilterTab.CHATS,
                FeedFilterTab.GROUPS -> {
                  RoomsFeedContent(
                    roomsState = chatRoomsState,
                    stories = liveStories,
                    selectedTab = selectedTab,
                    currentUserId = viewModel.currentUserId,
                    profilesById = profilesById,
                    bannedIds = bannedIdsSet,
                    blockedIds = blockedUserIds,
                    renamedRooms = renamedRooms,
                    searchQuery = searchQuery,
                    isAdmin = isAdmin,
                    pendingModerationCount = pendingModerationCount,
                    latestModerationReport = latestPendingReport,
                    onOpenAdminAlertsChat = { viewModel.openAdminAlertsChat() },
                    onQuickActionReport = { report ->
                      selectedReportForModal = report
                      showAdminModerationModal = true
                    },
                    onOpenRoom = { viewModel.openRoom(it) },
                    onRoomMenuClick = { selectedRoomForMenu = it },
                    onAvatarPreview = { room ->
                      val isBannedRoom = viewModel.isRoomOrPeerBanned(room)
                      val isBlockedRoom = viewModel.isRoomOrPeerBlocked(room)
                      profilePreviewTarget =
                        buildProfilePreviewTarget(
                          room = room,
                          currentUserId = viewModel.currentUserId,
                          profilesById = profilesById,
                          renamedRooms = renamedRooms,
                          isBanned = isBannedRoom,
                          isBlocked = isBlockedRoom,
                        )
                    },
                    onAddStoryClick = { showStoryCreatorDialog = true },
                    onStoryClick = { story ->
                      viewingStoryId = story.id
                    },
                    onRefresh = { viewModel.refreshData() },
                    isRefreshing = isActionBusy,
                  )
                }
                FeedFilterTab.STATUS -> {
                  StatusFeedView(
                    statusesState = statusesState,
                    currentUserId = viewModel.currentUserId,
                    searchQuery = searchQuery,
                    onOpenNewStatus = { showStoryCreatorDialog = true },
                    onStoryClick = { story ->
                      viewingStoryId = story.id
                    },
                    onDeleteStatus = { viewModel.deleteStatus(it) },
                  )
                }
                FeedFilterTab.CALLS -> {
                  CallsHistoryView(
                    callLogsState = callLogsState,
                    profilesState = profilesState,
                    currentUserId = viewModel.currentUserId,
                    onStartVoiceCall = { peer ->
                      viewModel.startVoiceCall(
                        peerId = peer.userId,
                        peerName = peer.displayName,
                        peerAvatarUrl = peer.avatarUrl,
                        roomId = "call_${peer.userId}",
                        startWithVideo = false,
                      )
                    },
                    onStartVideoCall = { peer ->
                      viewModel.startVoiceCall(
                        peerId = peer.userId,
                        peerName = peer.displayName,
                        peerAvatarUrl = peer.avatarUrl,
                        roomId = "call_${peer.userId}",
                        startWithVideo = true,
                      )
                    },
                    onLogCall = { peer, callType ->
                      viewModel.logCall(
                        peerId = peer.userId,
                        peerName = peer.displayName,
                        peerAvatarUrl = peer.avatarUrl,
                        callType = callType,
                      )
                    },
                  )
                }
              }
            }
            BottomNavDestination.PEOPLE -> {
              PeopleDirectoryView(
                profilesState = profilesState,
                currentUserId = viewModel.currentUserId,
                searchQuery = searchQuery,
                bannedIds = bannedIdsSet,
                onStartChat = { peer -> viewModel.startDirectChat(peer) },
                onReportUser = { peer ->
                  reportTarget =
                    ReportTarget(
                      userId = peer.userId,
                      displayName = peer.displayName,
                      username = peer.username,
                      roomId = null,
                    )
                },
                onPreviewProfile = { peer ->
                  val isBannedPeer = peer.banned || peer.userId in bannedIdsSet
                  val isBlockedPeer = peer.userId in blockedUserIds
                  profilePreviewTarget =
                    ProfilePreviewTarget(
                      userId = peer.userId,
                      displayName = peer.displayName,
                      username = peer.username,
                      bio = peer.bio,
                      photoUrl = peer.avatarUrl,
                      bannerUrl = peer.bannerUrl,
                      isVerified =
                        AdminConfig.hasExclusiveBlueTick(
                          verified = peer.verified,
                          username = peer.username,
                        ),
                      isBanned = isBannedPeer,
                      isBlocked = isBlockedPeer,
                      isGroup = false,
                    )
                },
              )
            }
            BottomNavDestination.SETTINGS,
            BottomNavDestination.PROFILE -> {
              ProfileSettingsScreen(
                myProfile = myProfile,
                privateSettingsState = privateSettingsState,
                fallbackName = fallbackName,
                isExclusiveVerified =
                  AdminConfig.hasExclusiveBlueTick(
                    verified = myProfile?.verified == true,
                    username = myProfile?.username,
                    email = currentUserEmail,
                  ),
                isAdmin = isAdmin,
                pendingModerationCount = pendingModerationCount,
                hasActiveStory = myActiveStory != null,
                onOpenActiveStory = {
                  myActiveStory?.let { story ->
                    viewingStoryId = story.id
                  }
                },
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
                onOpenAdminModeration = { viewModel.openAdminAlertsChat() },
                onBack = { viewModel.selectBottomNav(BottomNavDestination.HOME) },
                onSaveProfile = { name, username, bio, avatar, banner, dob ->
                  viewModel.updateProfile(name, username, bio, avatar, banner, dob)
                },
                onSaveBanner = { bannerUrl -> viewModel.updateBanner(bannerUrl) },
                onSaveDob = { dob -> viewModel.updateDateOfBirth(dob) },
                onShowFeedback = { msg -> viewModel.showFeedback(msg) },
                onUpdateSecuritySettings = { fingerprint, passkey, appLock, pin, label ->
                  viewModel.updateSecuritySettings(fingerprint, passkey, appLock, pin, label)
                },
                onLockNow = { viewModel.lockAppNow() },
                onAccountLogin = { username, password ->
                  viewModel.loginWithAccountCredentials(username, password)
                },
                onChangeAccountPassword = { currentPassword, newPassword ->
                  viewModel.changeAccountPassword(currentPassword, newPassword)
                },
                onSignOut = onSignOut,
              )
            }
          }
        }
      }
    }
  }

  if (showEditProfileDialog) {
    EditProfileDialog(
      profile = myProfile,
      fallbackName = fallbackName,
      onDismiss = { showEditProfileDialog = false },
      onSave = { name, username, bio, avatar, banner, dob ->
        viewModel.updateProfile(name, username, bio, avatar, banner, dob)
      },
    )
  }

  if (showNewGroupDialog) {
    NewGroupDialog(
      profiles = profilesList,
      currentUserId = viewModel.currentUserId,
      onDismiss = { showNewGroupDialog = false },
      onCreate = { title, memberUids, isPublic ->
        viewModel.createGroup(title, memberUids, isPublic)
      },
    )
  }

  if (showUsernamePopup) {
    GlassUsernamePopup(
      errorMessage = usernamePopupError,
      onClearError = { viewModel.clearUsernamePopupError() },
      onDismiss = {
        viewModel.clearUsernamePopupError()
        showUsernamePopup = false
      },
      onAddUsername = { username ->
        viewModel.addUserByUsername(
          username = username,
          onSuccessClose = {
            viewModel.clearUsernamePopupError()
            showUsernamePopup = false
          },
        )
      },
    )
  }

  if (isAdmin && showAdminModerationModal) {
    AdminModerationModal(
      currentUserId = viewModel.currentUserId,
      currentUserEmail = currentUserEmail,
      reportsState = moderationReportsState,
      profiles = profilesList,
      chatRooms = chatRoomsList,
      isBusy = isActionBusy,
      bannedUsers = bannedUsersList,
      initialReport = selectedReportForModal,
      onBanByIdOrHandle = { query, reason -> viewModel.banUserByIdOrHandle(query, reason) },
      onDismiss = {
        showAdminModerationModal = false
        selectedReportForModal = null
      },
      onIgnoreReport = { reportId -> viewModel.ignoreReport(reportId) },
      onBanUser = { targetUid, reportId -> viewModel.banUser(targetUid, reportId) },
      onRecoverUser = { targetUid, reportId -> viewModel.recoverUser(targetUid, reportId) },
    )
  }

  reportTarget?.let { target ->
    ReportModerationDialog(
      targetDisplayName = target.displayName,
      targetUsername = target.username,
      isBusy = isActionBusy,
      onDismiss = { reportTarget = null },
      onSubmit = { reason ->
        viewModel.submitReport(
          targetUserId = target.userId,
          targetDisplayName = target.displayName,
          targetUsername = target.username,
          roomId = target.roomId,
          reason = reason,
        )
        reportTarget = null
      },
    )
  }

  activeVoiceCall?.let { callSession ->
    if (isCallMinimized) {
      MinimizedCallBanner(
        session = callSession,
        currentUserId = viewModel.currentUserId,
        onExpand = { isCallMinimized = false },
        onAccept = { viewModel.acceptVoiceCall(it) },
        onEnd = { viewModel.endVoiceCall(it) },
      )
    } else {
      VoiceCallOverlay(
        session = callSession,
        currentUserId = viewModel.currentUserId,
        isDarkTheme = isDarkTheme,
        initialVideoEnabled = callStartWithVideo,
        connectedElapsedMs = callConnectedElapsedMs,
        availablePeers = profilesList,
        onAccept = { viewModel.acceptVoiceCall(it) },
        onDecline = { viewModel.declineVoiceCall(it) },
        onEnd = { viewModel.endVoiceCall(it) },
        onToggleMute = { viewModel.toggleVoiceCallMute(it) },
        onToggleSpeaker = { viewModel.toggleVoiceCallSpeaker(it) },
        onMinimize = { isCallMinimized = true },
        onToggleTheme = onToggleTheme,
        onNotify = { msg -> viewModel.showFeedback(msg) },
      )
    }
  }

  val privateSettings = (privateSettingsState as? UiState.Success)?.data
  if (privateSettings?.appLockEnabled == true && !privateSettings.appLockPin.isNullOrBlank() && !isAppUnlockedThisSession) {
    AppLockOverlay(
      expectedPin = privateSettings.appLockPin,
      fingerprintEnabled = privateSettings.fingerprintLockEnabled,
      onUnlock = { viewModel.unlockAppSession() },
      onSignOut = onSignOut,
    )
  }

  if (showStoryCreatorDialog) {
    StoryCreatorDialog(
      onDismiss = { showStoryCreatorDialog = false },
      onPostStory = { uri, type, caption, fontId ->
        viewModel.postStory(
          authorNameOverride = myProfile?.displayName ?: "Chat User",
          caption = caption,
          moodTag = null,
          mediaUri = uri,
          mediaType = type,
          cropZoom = 1.0,
          fontPresetId = fontId,
        )
      },
    )
  }

  activeViewingStory?.let { story ->
    StoryViewerModal(
      story = story,
      currentUserId = viewModel.currentUserId,
      profilesById = profilesById,
      onDismiss = { viewingStoryId = null },
      onIncrementView = { id -> viewModel.incrementStoryView(id) },
      onReply = { recipientId, text -> viewModel.sendStoryReply(recipientId, text) },
      onDeleteStory = { id -> viewModel.deleteStatus(id) },
    )
  }

  selectedRoomForMenu?.let { room ->
    val (menuTitle, menuAvatar) =
      resolveRoomDisplay(room, viewModel.currentUserId, profilesById, renamedRooms)
    val isBannedRoom = viewModel.isRoomOrPeerBanned(room)
    val isBlockedRoom = viewModel.isRoomOrPeerBlocked(room)
    val blockTargetId = viewModel.blockTargetIdForRoom(room)
    ChatItemCompactMenuDialog(
      title = menuTitle,
      avatarUrl = menuAvatar,
      isGroup = room.type != ChatRoom.TYPE_DIRECT,
      isBanned = isBannedRoom,
      isBlocked = isBlockedRoom,
      onDismiss = { selectedRoomForMenu = null },
      onOpenChat = { viewModel.openRoom(room) },
      onViewContact = {
        profilePreviewTarget =
          buildProfilePreviewTarget(
            room = room,
            currentUserId = viewModel.currentUserId,
            profilesById = profilesById,
            renamedRooms = renamedRooms,
            isBanned = isBannedRoom,
            isBlocked = isBlockedRoom,
          )
      },
      onRename = { renamingRoom = room },
      onToggleBlock = { viewModel.toggleBlockUser(blockTargetId, !isBlockedRoom) },
      onDelete = { viewModel.deleteChat(room) },
      onReport = {
        val peerId = room.memberUids.firstOrNull { it != viewModel.currentUserId } ?: room.id
        reportTarget =
          ReportTarget(
            userId = peerId,
            displayName = menuTitle,
            username = menuTitle,
            roomId = room.id,
          )
      },
      onPermanentlyDelete = { viewModel.permanentlyDeleteChat(room) },
    )
  }

  renamingRoom?.let { room ->
    val (currentTitle, _) =
      resolveRoomDisplay(room, viewModel.currentUserId, profilesById, renamedRooms)
    RenameChatDialog(
      initialTitle = currentTitle,
      onDismiss = { renamingRoom = null },
      onConfirm = { newTitle -> viewModel.renameChat(room, newTitle) },
    )
  }

  profilePreviewTarget?.let { target ->
    val matchingRoom =
      chatRoomsList.firstOrNull { room ->
        room.id == target.userId ||
          (room.type == ChatRoom.TYPE_DIRECT && target.userId in room.memberUids)
      }
    val matchingPeer = profilesById[target.userId]
    ProfilePreviewPopup(
      target = target,
      onDismiss = { profilePreviewTarget = null },
      onExpandFullScreen = {
        profilePreviewTarget = null
        fullScreenPhotoTarget = target
      },
      onOpenChat = {
        when {
          matchingRoom != null -> viewModel.openRoom(matchingRoom)
          matchingPeer != null -> viewModel.startDirectChat(matchingPeer)
        }
      },
    )
  }

  fullScreenPhotoTarget?.let { target ->
    FullScreenPhotoViewerDialog(
      title = target.displayName,
      username = target.username,
      photoUrl = target.photoUrl ?: target.bannerUrl,
      isBanned = target.isBanned,
      onDismiss = { fullScreenPhotoTarget = null },
    )
  }
}

@Composable
private fun RoomsFeedContent(
  roomsState: UiState<List<ChatRoom>>,
  stories: List<StatusUpdate>,
  selectedTab: FeedFilterTab,
  currentUserId: String,
  profilesById: Map<String, PublicProfile>,
  bannedIds: Set<String> = emptySet(),
  blockedIds: Set<String> = emptySet(),
  renamedRooms: Map<String, String> = emptyMap(),
  searchQuery: String,
  isAdmin: Boolean,
  pendingModerationCount: Int,
  latestModerationReport: ModerationReport?,
  onOpenAdminAlertsChat: () -> Unit,
  onQuickActionReport: (ModerationReport) -> Unit,
  onOpenRoom: (ChatRoom) -> Unit,
  onRoomMenuClick: (ChatRoom) -> Unit,
  onAvatarPreview: (ChatRoom) -> Unit,
  onAddStoryClick: () -> Unit,
  onStoryClick: (StatusUpdate) -> Unit,
  onRefresh: () -> Unit = {},
  isRefreshing: Boolean = false,
) {
  Column(modifier = Modifier.fillMaxSize()) {
    when (roomsState) {
      is UiState.Loading -> CenteredProgress(Modifier.weight(1f))
      is UiState.Error -> CenteredError(roomsState.message, Modifier.weight(1f))
      is UiState.Success -> {
        val filteredRooms =
          roomsState.data
            .filter { room ->
              when (selectedTab) {
                FeedFilterTab.GROUPS ->
                  room.type == ChatRoom.TYPE_GROUP || room.type == ChatRoom.TYPE_GLOBAL
                else -> true
              }
            }
            .filter { room ->
              if (searchQuery.isBlank()) true
              else {
                val (title, _) = resolveRoomDisplay(room, currentUserId, profilesById, renamedRooms)
                title.contains(searchQuery, ignoreCase = true) ||
                  (room.lastMessageText?.contains(searchQuery, ignoreCase = true) == true)
              }
            }

        val showAdminAlertsCard =
          isAdmin &&
            selectedTab == FeedFilterTab.CHATS &&
            (searchQuery.isBlank() ||
              "Admin Moderation Alerts".contains(searchQuery, ignoreCase = true))

        val showStoriesStrip = selectedTab == FeedFilterTab.CHATS && searchQuery.isBlank()

        if (filteredRooms.isEmpty() && !showAdminAlertsCard && !showStoriesStrip) {
          EmptyFeedState(
            title = stringResource(R.string.empty_chats_title),
            subtitle = "Tap the blue pencil button to add someone by @username or tap + to post a story",
            modifier = Modifier.weight(1f),
          )
        } else {
          LazyColumn(
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("chat_rooms_list"),
          ) {
            if (showStoriesStrip) {
              item(key = "stories_strip_header") {
                StoriesStrip(
                  stories = stories,
                  onAddStoryClick = onAddStoryClick,
                  onStoryClick = onStoryClick,
                )
              }
            }
            item(key = "pull_to_refresh_header") {
              Surface(
                onClick = onRefresh,
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth().testTag("pull_to_refresh_bar"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 12.dp),
                  horizontalArrangement = Arrangement.Center,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = PrimaryBlue,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = if (isRefreshing) "Syncing messages from Firestore..." else "Pull down or tap to sync messages",
                    style = MaterialTheme.typography.labelMedium,
                    color = PrimaryBlue,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
              }
            }
            if (showAdminAlertsCard) {
              item(key = ChatRoom.ADMIN_ALERTS_ROOM_ID) {
                AdminModerationAlertsChatCard(
                  pendingCount = pendingModerationCount,
                  latestReport = latestModerationReport,
                  onOpenChat = onOpenAdminAlertsChat,
                  onQuickAction = { report -> onQuickActionReport(report) },
                )
              }
            }

            items(filteredRooms, key = { it.id }) { room ->
              val (displayTitle, displayAvatar) =
                resolveRoomDisplay(room, currentUserId, profilesById, renamedRooms)
              val otherUid =
                if (room.type == ChatRoom.TYPE_DIRECT) {
                  room.memberUids.firstOrNull { it != currentUserId }
                } else null
              val peerProfile = otherUid?.let { profilesById[it] }
              val myProfileBanned =
                profilesById[currentUserId]?.banned == true || currentUserId in bannedIds
              val isRoomBanned =
                myProfileBanned ||
                  (room.type == ChatRoom.TYPE_DIRECT &&
                    (peerProfile?.banned == true || (otherUid != null && otherUid in bannedIds))) ||
                  (room.type == ChatRoom.TYPE_GROUP &&
                    (profilesById[room.createdBy]?.banned == true || room.createdBy in bannedIds))
              val isBlocked =
                (otherUid != null && otherUid in blockedIds) || room.id in blockedIds
              val isPeerVerified =
                room.type == ChatRoom.TYPE_DIRECT &&
                  peerProfile != null &&
                  AdminConfig.hasExclusiveBlueTick(
                    verified = peerProfile.verified,
                    username = peerProfile.username,
                  )
              val isOnline =
                if (otherUid != null) peerProfile?.online == true else true
              val preview =
                room.lastMessageText?.takeIf { it.isNotBlank() } ?: "Tap to start chatting..."
              val badge =
                when {
                  isRoomBanned -> "Banned"
                  isBlocked -> "Blocked"
                  room.type == ChatRoom.TYPE_GLOBAL -> "Live"
                  room.type == ChatRoom.TYPE_GROUP -> "${room.memberUids.size}"
                  else -> null
                }

              ChatRoomCard(
                title = displayTitle,
                lastMessage = preview,
                timestampLabel = formatChatTimestamp(room.lastMessageAt ?: room.updatedAt),
                avatarUrl = displayAvatar,
                isOnline = isOnline,
                isGroup = room.type != ChatRoom.TYPE_DIRECT,
                isVerified = isPeerVerified,
                isBanned = isRoomBanned,
                isBlocked = isBlocked,
                hasActiveStory = otherUid != null && stories.any { it.userId == otherUid },
                badgeText = badge,
                onClick = { onRoomMenuClick(room) },
                onAvatarClick = { onAvatarPreview(room) },
                modifier = Modifier.testTag("room_card_${room.id}"),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AdminModerationAlertsChatCard(
  pendingCount: Int,
  latestReport: ModerationReport?,
  onOpenChat: () -> Unit,
  onQuickAction: (ModerationReport) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = if (pendingCount > 0) Color(0xFFFFFBEB) else SoftBlueTint,
    border =
      BorderStroke(
        1.dp,
        if (pendingCount > 0) Color(0xFFF59E0B) else PaleBlueBorder,
      ),
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .clickable(onClick = onOpenChat)
        .testTag("admin_moderation_alerts_chat_row"),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = CircleShape,
        color = PrimaryBlue,
        modifier = Modifier.size(48.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Filled.NotificationsActive,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(24.dp),
          )
        }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "Admin Moderation Alerts",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = DeepPlum,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (pendingCount > 0) {
            Surface(shape = CircleShape, color = Color(0xFFDC2626)) {
              Text(
                text = pendingCount.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
              )
            }
          }
        }
        Text(
          text =
            latestReport?.let {
              "${it.reporterName} reported ${it.targetDisplayName}: ${it.reason}"
            } ?: "Private moderation & safety alerts inbox",
          style = MaterialTheme.typography.bodySmall,
          color = MutedSlate,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (latestReport != null && latestReport.status == ModerationReport.STATUS_PENDING) {
        TextButton(
          onClick = { onQuickAction(latestReport) },
          modifier = Modifier.testTag("admin_alert_quick_popup_button"),
        ) {
          Text("Actions", fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))
        }
      }
    }
  }
}

private fun resolveRoomDisplay(
  room: ChatRoom,
  currentUserId: String,
  profilesById: Map<String, PublicProfile>,
  renamedRooms: Map<String, String> = emptyMap(),
): Pair<String, String?> {
  val customTitle = renamedRooms[room.id]?.takeIf { it.isNotBlank() }
  if (room.type == ChatRoom.TYPE_DIRECT) {
    val otherUid = room.memberUids.firstOrNull { it != currentUserId }
    val peer = otherUid?.let { profilesById[it] }
    if (peer != null) {
      return (customTitle ?: peer.displayName) to peer.avatarUrl
    }
  }
  return (customTitle ?: room.title) to room.avatarUrl
}

private fun buildProfilePreviewTarget(
  room: ChatRoom,
  currentUserId: String,
  profilesById: Map<String, PublicProfile>,
  renamedRooms: Map<String, String>,
  isBanned: Boolean,
  isBlocked: Boolean,
): ProfilePreviewTarget {
  val (resolvedTitle, resolvedAvatar) =
    resolveRoomDisplay(room, currentUserId, profilesById, renamedRooms)
  return if (room.type == ChatRoom.TYPE_DIRECT) {
    val otherUid = room.memberUids.firstOrNull { it != currentUserId } ?: room.id
    val peer = profilesById[otherUid]
    val isVerified =
      peer != null &&
        AdminConfig.hasExclusiveBlueTick(
          verified = peer.verified,
          username = peer.username,
        )
    ProfilePreviewTarget(
      userId = otherUid,
      displayName = resolvedTitle,
      username = peer?.username,
      bio = peer?.bio,
      photoUrl = resolvedAvatar ?: peer?.avatarUrl,
      bannerUrl = peer?.bannerUrl,
      isVerified = isVerified,
      isBanned = isBanned,
      isBlocked = isBlocked,
      isGroup = false,
    )
  } else {
    ProfilePreviewTarget(
      userId = room.id,
      displayName = resolvedTitle,
      username = null,
      bio =
        if (room.type == ChatRoom.TYPE_GLOBAL) "Global public community"
        else "${room.memberUids.size} members",
      photoUrl = resolvedAvatar,
      bannerUrl = null,
      isVerified = false,
      isBanned = isBanned,
      isBlocked = isBlocked,
      isGroup = true,
    )
  }
}

@Composable
private fun MinimizedCallBanner(
  session: VoiceCallSession,
  currentUserId: String,
  onExpand: () -> Unit,
  onAccept: (String) -> Unit,
  onEnd: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val isCaller = session.callerUid == currentUserId
  val isIncomingRinging = !isCaller && session.status == VoiceCallSession.STATUS_RINGING
  val peerName = if (isCaller) session.calleeName else session.callerName
  val statusLabel =
    when {
      isIncomingRinging -> "Incoming call • Tap to open"
      session.status == VoiceCallSession.STATUS_CONNECTED -> "Connected • Tap to return"
      else -> "Calling • Tap to return"
    }

  Surface(
    color = Color(0xFF00A884),
    shadowElevation = 6.dp,
    modifier =
      modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 12.dp, vertical = 8.dp)
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onExpand)
        .testTag("minimized_call_banner"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.weight(1f),
      ) {
        Icon(
          imageVector = Icons.Filled.Call,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(20.dp),
        )
        Column {
          Text(
            text = peerName,
            style = MaterialTheme.typography.titleSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = statusLabel,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.9f),
          )
        }
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (isIncomingRinging) {
          IconButton(
            onClick = { onAccept(session.id) },
            modifier = Modifier.size(36.dp).clip(CircleShape).background(Color(0xFF16A34A)),
          ) {
            Icon(
              imageVector = Icons.Filled.Call,
              contentDescription = "Answer Call",
              tint = Color.White,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        IconButton(
          onClick = { onEnd(session.id) },
          modifier = Modifier.size(36.dp).clip(CircleShape).background(Color(0xFFE53935)),
        ) {
          Icon(
            imageVector = Icons.Filled.CallEnd,
            contentDescription = "End Call",
            tint = Color.White,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}
