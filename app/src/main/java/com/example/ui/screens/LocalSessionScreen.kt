package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.firebase.onGoogleSignInClicked
import com.example.data.local.LocalAccountStore
import com.example.data.local.LocalUsernameAccount
import com.example.data.model.ChatMessage
import com.example.data.model.ChatRoom
import com.example.data.model.PendingOnboardingProfile
import com.example.ui.components.ChatFeedBottomBar
import com.example.ui.components.ChatFeedBrandTitle
import com.example.ui.components.ChatRoomCard
import com.example.ui.components.formatChatTimestamp
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SoftBlueTint
import com.example.ui.viewmodel.BottomNavDestination
import com.example.ui.viewmodel.FeedFilterTab
import com.example.ui.viewmodel.UiState

@Composable
fun LocalSessionScreen(
  account: LocalUsernameAccount,
  accountStore: LocalAccountStore,
  isDarkTheme: Boolean,
  onToggleTheme: () -> Unit,
  onGoogleSyncConnected: (PendingOnboardingProfile) -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val localMessages by accountStore.messages.collectAsStateWithLifecycle()
  var selectedTab by remember { mutableStateOf(FeedFilterTab.CHATS) }
  var bottomNav by remember { mutableStateOf(BottomNavDestination.HOME) }
  var isRoomOpen by remember { mutableStateOf(false) }
  var isSearchVisible by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var showOverflowMenu by remember { mutableStateOf(false) }
  var showEditProfileDialog by remember { mutableStateOf(false) }
  var showStoryCreatorDialog by remember { mutableStateOf(false) }
  var showUsernamePopup by remember { mutableStateOf(false) }
  var feedbackMessage by remember { mutableStateOf<String?>(null) }
  var isAppUnlockedThisSession by remember(account.userId) { mutableStateOf(true) }

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(feedbackMessage) {
    val msg = feedbackMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    feedbackMessage = null
  }

  fun triggerGoogleSync() {
    onGoogleSignInClicked(
      context = context,
      credentialManager = credentialManager,
      onAuthSuccess = { onGoogleSyncConnected(account.toPendingOnboarding()) },
      onAuthError = { err -> feedbackMessage = err },
      scope = scope,
    )
  }

  val myProfile = remember(account) { account.toPublicProfile() }
  val privateSettings = remember(account) { account.toUserPrivate() }
  val lastMsg = localMessages.lastOrNull()
  val notesRoom =
    remember(account, lastMsg) {
      ChatRoom(
        id = LocalAccountStore.localRoomId(account.userId),
        type = ChatRoom.TYPE_DIRECT,
        title = "${account.fullName} (Notes)",
        avatarUrl = account.avatarUrl,
        createdBy = account.userId,
        memberUids = listOf(account.userId),
        visibility = ChatRoom.VISIBILITY_PRIVATE,
        lastMessageText = lastMsg?.text ?: "Tap to write a personal note or message",
        lastMessageSenderName = lastMsg?.senderName ?: account.fullName,
        lastMessageAt = lastMsg?.createdAt,
      )
    }

  if (bottomNav != BottomNavDestination.HOME && !isRoomOpen) {
    BackHandler { bottomNav = BottomNavDestination.HOME }
  }

  if (isRoomOpen) {
    ChatRoomScreen(
      room = notesRoom,
      displayTitle = notesRoom.title,
      displayAvatarUrl = account.avatarUrl,
      displayBannerUrl = account.bannerUrl,
      currentUserId = account.userId,
      profilesById = mapOf(account.userId to myProfile),
      isPeerVerified = false,
      isPeerHasActiveStory = false,
      isRoomBanned = false,
      canReport = false,
      isNetworkOnline = true,
      isDarkTheme = isDarkTheme,
      onToggleTheme = onToggleTheme,
      messagesState = UiState.Success(localMessages),
      feedbackMessage = feedbackMessage,
      onClearFeedback = { feedbackMessage = null },
      onBack = { isRoomOpen = false },
      onSendMessage = { text, type, replyQuote ->
        accountStore.addMessage(
          text = text,
          messageType = type,
          replyToMessageId = replyQuote?.messageId,
          replyToSenderName = replyQuote?.senderName,
          replyToText = replyQuote?.text,
          replyToMessageType = replyQuote?.messageType,
        )
      },
      onSendVoiceMessage = { audioBase64, durationMs, text, replyQuote ->
        accountStore.addMessage(
          text = text,
          messageType = ChatMessage.TYPE_VOICE,
          audioBase64 = audioBase64,
          audioDurationMs = durationMs,
          replyToMessageId = replyQuote?.messageId,
          replyToSenderName = replyQuote?.senderName,
          replyToText = replyQuote?.text,
          replyToMessageType = replyQuote?.messageType,
        )
      },
      onUpdateMessage = { msgId, newText ->
        accountStore.updateMessage(msgId, newText)
        feedbackMessage = "Message updated"
      },
      onDeleteMessage = { msgId ->
        accountStore.deleteMessage(msgId)
        feedbackMessage = "Message deleted"
      },
      onLogCall = { _, _, _, _ ->
        feedbackMessage = "Connect Google for live voice & video calls"
      },
      onNotify = { msg -> feedbackMessage = msg },
      modifier = modifier.fillMaxSize(),
    )
    return
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = {
      ChatFeedBottomBar(
        selectedTab = selectedTab,
        selectedBottomNav = bottomNav,
        onSelectChats = {
          selectedTab = FeedFilterTab.CHATS
          bottomNav = BottomNavDestination.HOME
        },
        onSelectGroups = {
          selectedTab = FeedFilterTab.GROUPS
          bottomNav = BottomNavDestination.HOME
        },
        onCenterClick = { showStoryCreatorDialog = true },
        onSelectCalls = {
          selectedTab = FeedFilterTab.CALLS
          bottomNav = BottomNavDestination.HOME
        },
        onSelectSettings = { bottomNav = BottomNavDestination.SETTINGS },
      )
    },
    floatingActionButton = {
      if (bottomNav == BottomNavDestination.HOME) {
        FloatingActionButton(
          onClick = {
            if (selectedTab == FeedFilterTab.STATUS) {
              showStoryCreatorDialog = true
            } else {
              showUsernamePopup = true
            }
          },
          shape = CircleShape,
          containerColor = PrimaryBlue,
          contentColor = Color.White,
          elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
          modifier = Modifier.size(54.dp).testTag("local_fab_compose"),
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
                  IconButton(
                    onClick = {
                      isSearchVisible = !isSearchVisible
                      if (!isSearchVisible) searchQuery = ""
                    },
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
                      DropdownMenuItem(
                        text = { Text(stringResource(R.string.nav_profile)) },
                        onClick = {
                          showOverflowMenu = false
                          bottomNav = BottomNavDestination.PROFILE
                        },
                      )
                      DropdownMenuItem(
                        text = { Text(if (isDarkTheme) "White Theme" else "Black Theme") },
                        leadingIcon = {
                          Icon(
                            imageVector =
                              if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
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
                  onValueChange = { searchQuery = it },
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

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          when (bottomNav) {
            BottomNavDestination.SETTINGS,
            BottomNavDestination.PROFILE -> {
              ProfileSettingsScreen(
                myProfile = myProfile,
                privateSettingsState = UiState.Success(privateSettings),
                fallbackName = account.fullName,
                isExclusiveVerified = false,
                isAdmin = false,
                pendingModerationCount = 0,
                hasActiveStory = false,
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
                onBack = { bottomNav = BottomNavDestination.HOME },
                onSaveProfile = { name, username, bio, avatar, banner, dob ->
                  accountStore
                    .updateProfile(name, username, bio, avatar, banner, dob)
                    .onSuccess { feedbackMessage = "Profile updated" }
                    .onFailure { err -> feedbackMessage = err.localizedMessage }
                },
                onSaveBanner = { bannerUrl ->
                  accountStore
                    .updateBanner(bannerUrl)
                    .onSuccess { feedbackMessage = "Banner updated" }
                    .onFailure { err -> feedbackMessage = err.localizedMessage }
                },
                onSaveDob = { dob ->
                  accountStore
                    .updateDateOfBirth(dob)
                    .onSuccess { feedbackMessage = "Date of birth updated" }
                    .onFailure { err -> feedbackMessage = err.localizedMessage }
                },
                onUpdateSecuritySettings = { fingerprint, passkey, appLock, pin, label ->
                  accountStore.updateSecuritySettings(fingerprint, passkey, appLock, pin)
                  if (appLock) isAppUnlockedThisSession = true
                  if (!label.isNullOrBlank()) feedbackMessage = label
                },
                onLockNow = { isAppUnlockedThisSession = false },
                onSignOut = onSignOut,
              )
            }
            else -> {
              LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize().testTag("local_feed_list"),
              ) {
                if (
                  searchQuery.isBlank() ||
                    notesRoom.title.contains(searchQuery, ignoreCase = true) ||
                    (notesRoom.lastMessageText?.contains(searchQuery, ignoreCase = true) == true)
                ) {
                  item(key = notesRoom.id) {
                    ChatRoomCard(
                      title = notesRoom.title,
                      lastMessage = notesRoom.lastMessageText.orEmpty(),
                      timestampLabel = formatChatTimestamp(notesRoom.lastMessageAt),
                      avatarUrl = account.avatarUrl,
                      isOnline = true,
                      isGroup = false,
                      badgeText = "@${account.username}",
                      onClick = { isRoomOpen = true },
                      modifier = Modifier.testTag("local_notes_room_card"),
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

  if (showStoryCreatorDialog) {
    StoryCreatorDialog(
      onDismiss = { showStoryCreatorDialog = false },
      onPostStory = { uri, type, caption, fontId ->
        feedbackMessage = "Story posted successfully!"
      },
    )
  }

  if (showUsernamePopup) {
    GlassUsernamePopup(
      errorMessage = null,
      onClearError = {},
      onDismiss = { showUsernamePopup = false },
      onAddUsername = { username ->
        feedbackMessage = "Added @$username to local chat"
        showUsernamePopup = false
      },
    )
  }

  if (account.appLockEnabled && !account.appLockPin.isNullOrBlank() && !isAppUnlockedThisSession) {
    AppLockOverlay(
      expectedPin = account.appLockPin ?: "1234",
      fingerprintEnabled = account.fingerprintEnabled,
      onUnlock = { isAppUnlockedThisSession = true },
      onSignOut = onSignOut,
    )
  }
}
