package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.VoiceAudioManager
import com.example.data.model.CallLog
import com.example.data.model.ChatMessage
import com.example.data.model.ChatRoom
import com.example.data.model.MessageReaction
import com.example.data.model.PublicProfile
import com.example.ui.components.ChatDoodleWallpaper
import com.example.ui.components.CloudSafeImage
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatChatTimestamp
import com.example.ui.theme.PrimaryBlue
import com.example.ui.viewmodel.UiState
import kotlin.math.abs

data class ReplyQuote(
  val messageId: String,
  val senderName: String,
  val text: String,
  val messageType: String,
)

private val WhatsAppAccentGreen = Color(0xFF00A884)
private val WhatsAppTickBlue = Color(0xFF53BDEB)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatRoomScreen(
  room: ChatRoom,
  displayTitle: String,
  displayAvatarUrl: String?,
  displayBannerUrl: String? = null,
  currentUserId: String,
  profilesById: Map<String, PublicProfile> = emptyMap(),
  isPeerVerified: Boolean = false,
  isPeerHasActiveStory: Boolean = false,
  isRoomBanned: Boolean = false,
  isPeerBlocked: Boolean = false,
  canReport: Boolean = false,
  isNetworkOnline: Boolean = true,
  isDarkTheme: Boolean = false,
  onToggleTheme: () -> Unit = {},
  messagesState: UiState<List<ChatMessage>>,
  reactionsByMessageId: Map<String, List<MessageReaction>> = emptyMap(),
  feedbackMessage: String?,
  onClearFeedback: () -> Unit,
  onBack: () -> Unit,
  onSendMessage: (String, String, ReplyQuote?) -> Unit,
  onSendVoiceMessage: (String, Long, String, ReplyQuote?) -> Unit = { _, _, _, _ -> },
  onUpdateMessage: (String, String) -> Unit,
  onDeleteMessage: (String) -> Unit,
  onToggleReaction: (ChatMessage, String) -> Unit = { _, _ -> },
  onMarkMessagesRead: (List<String>) -> Unit = {},
  onTypingInputChanged: (String) -> Unit = {},
  onClearTyping: () -> Unit = {},
  onHeaderAvatarClick: () -> Unit = {},
  onStartVoiceCall: (String, String, String?, Boolean) -> Unit = { _, _, _, _ -> },
  onLogCall: (String, String, String?, String) -> Unit,
  onReportRoom: () -> Unit = {},
  onNotify: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val voiceAudioManager = remember(context) { VoiceAudioManager(context) }
  val isRecording by voiceAudioManager.isRecording.collectAsStateWithLifecycle()
  val recordingElapsedMs by voiceAudioManager.recordingElapsedMs.collectAsStateWithLifecycle()
  val playingMessageId by voiceAudioManager.playingMessageId.collectAsStateWithLifecycle()
  val playbackProgressMs by voiceAudioManager.playbackProgressMs.collectAsStateWithLifecycle()
  val playbackDurationMs by voiceAudioManager.playbackDurationMs.collectAsStateWithLifecycle()

  DisposableEffect(room.id) {
    onDispose {
      onClearTyping()
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      voiceAudioManager.release()
    }
  }

  var messageInput by remember { mutableStateOf("") }
  var replyingToMessage by remember { mutableStateOf<ChatMessage?>(null) }
  var selectedActionMessage by remember { mutableStateOf<ChatMessage?>(null) }
  var isEditingMessage by remember { mutableStateOf(false) }
  var editText by remember { mutableStateOf("") }
  var showHeaderMenu by remember { mutableStateOf(false) }
  var showEmojiTray by remember { mutableStateOf(false) }
  var showAttachMenu by remember { mutableStateOf(false) }

  val listState = rememberLazyListState()
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(feedbackMessage) {
    val msg = feedbackMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    onClearFeedback()
  }

  fun currentReplyQuote(): ReplyQuote? =
    replyingToMessage?.let { target ->
      ReplyQuote(
        messageId = target.id,
        senderName = target.senderName.ifBlank { "User" },
        text =
          if (target.messageType == ChatMessage.TYPE_VOICE) {
            "Voice message (${VoiceAudioManager.formatDuration(target.audioDurationMs)})"
          } else {
            target.text
          },
        messageType = target.messageType,
      )
    }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        onSendMessage("Shared a photo from gallery", ChatMessage.TYPE_PHOTO_NOTE, currentReplyQuote())
        replyingToMessage = null
      }
    }

  val cameraPermLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        photoPickerLauncher.launch(
          PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
      } else {
        onNotify("Camera permission denied. You can still pick a photo from Settings.")
      }
    }

  val voiceNotePermLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        voiceAudioManager.startRecording().onFailure { err ->
          onNotify(err.localizedMessage ?: "Unable to record voice message")
        }
      } else {
        onNotify("Microphone permission is needed to record voice messages.")
      }
    }

  val messages = (messagesState as? UiState.Success)?.data.orEmpty()
  val markedMessageIds = remember(room.id) { mutableSetOf<String>() }
  LaunchedEffect(room.id, messages) {
    val unreadIds =
      messages
        .filter {
          it.senderId != currentUserId &&
            currentUserId !in it.readBy &&
            it.id !in markedMessageIds
        }
        .map { it.id }
    if (unreadIds.isNotEmpty()) {
      markedMessageIds.addAll(unreadIds)
      onMarkMessagesRead(unreadIds)
    }
  }

  LaunchedEffect(messages.size) {
    if (messages.isNotEmpty()) {
      listState.animateScrollToItem(messages.lastIndex)
    }
  }

  val hasOtherTypingEntries = room.typingUsers.any { (uid, _) -> uid != currentUserId }
  val typingTickMs by
    produceState(
      initialValue = System.currentTimeMillis(),
      key1 = room.id,
      key2 = room.typingUsers,
    ) {
      value = System.currentTimeMillis()
      while (hasOtherTypingEntries) {
        delay(1000L)
        value = System.currentTimeMillis()
      }
    }
  val activeTypingUids =
    remember(room.typingUsers, currentUserId, typingTickMs) {
      room.typingUsers
        .filter { (uid, ts) ->
          uid != currentUserId &&
            ts != null &&
            (typingTickMs - ts.toDate().time) <= 10_000L
        }
        .keys
        .toList()
    }
  val isInteractionDisabled = isRoomBanned || isPeerBlocked
  val isOtherUserTyping = !isInteractionDisabled && activeTypingUids.isNotEmpty()

  // Adaptive theme colors (White theme vs Black theme) + crisp white overlay when peer Profile Banner is set
  val hasHeaderBanner = !displayBannerUrl.isNullOrBlank()
  val headerBg = if (isDarkTheme) Color(0xFF1F2C34) else Color.White
  val headerContentColor =
    when {
      hasHeaderBanner -> Color.White
      isDarkTheme -> Color(0xFFE9EDEF)
      else -> Color(0xFF111B21)
    }
  val headerSubColor =
    when {
      hasHeaderBanner -> Color.White.copy(alpha = 0.88f)
      isDarkTheme -> Color(0xFF8696A0)
      else -> Color(0xFF667781)
    }
  val headerDivider =
    when {
      hasHeaderBanner -> Color.White.copy(alpha = 0.22f)
      isDarkTheme -> Color(0xFF2A3942)
      else -> Color(0xFFE2E8F0)
    }

  val myBubbleBg = if (isDarkTheme) Color(0xFF005C4B) else Color(0xFFD9FDD3)
  val peerBubbleBg = if (isDarkTheme) Color(0xFF202C33) else Color.White
  val bubbleTextColor = if (isDarkTheme) Color(0xFFE9EDEF) else Color(0xFF111B21)
  val bubbleMetaColor = if (isDarkTheme) Color(0xFFA0B3BA) else Color(0xFF667781)
  val peerBubbleBorder = if (isDarkTheme) Color(0xFF2A3942) else Color(0xFFE5E7EB)

  val composerPillBg = if (isDarkTheme) Color(0xFF1F2C34) else Color.White
  val composerTextColor = if (isDarkTheme) Color(0xFFE9EDEF) else Color(0xFF111B21)
  val composerIconColor = if (isDarkTheme) Color(0xFF8696A0) else Color(0xFF54656F)

  Column(modifier = modifier.fillMaxSize()) {
    // Top Header with synced Profile Banner background when available, adapting cleanly to White/Black themes
    Surface(
      color = headerBg,
      shadowElevation = 3.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Box(modifier = Modifier.fillMaxWidth()) {
        if (hasHeaderBanner) {
          CloudSafeImage(
            model = displayBannerUrl,
            contentDescription = "$displayTitle banner",
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize().testTag("chat_header_banner_image"),
          )
          Box(
            modifier =
              Modifier.matchParentSize()
                .background(
                  Brush.verticalGradient(
                    listOf(
                      Color.Black.copy(alpha = 0.42f),
                      Color.Black.copy(alpha = 0.65f),
                    )
                  )
                )
          )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = onBack,
              modifier = Modifier.testTag("chat_room_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                tint = headerContentColor,
              )
            }
            UserAvatar(
              name = displayTitle,
              avatarUrl = displayAvatarUrl,
              size = 42.dp,
              showOnlineDot = !isInteractionDisabled,
              isGroup = room.type != ChatRoom.TYPE_DIRECT,
              hasActiveStory = isPeerHasActiveStory,
              borderColor = if (hasHeaderBanner) Color.White.copy(alpha = 0.85f) else headerDivider,
              modifier =
                Modifier.clip(CircleShape)
                  .clickable(onClick = onHeaderAvatarClick)
                  .testTag("room_header_avatar_button"),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Text(
                  text = displayTitle,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = headerContentColor,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                if (isPeerVerified) {
                  Icon(
                    imageVector = Icons.Filled.Verified,
                    contentDescription = "Verified account",
                    tint = if (hasHeaderBanner) Color(0xFF60A5FA) else PrimaryBlue,
                    modifier = Modifier.size(17.dp).testTag("room_header_blue_tick"),
                  )
                }
              }
              val typingLabel =
                if (room.type != ChatRoom.TYPE_DIRECT && activeTypingUids.size == 1) {
                  val typerName =
                    profilesById[activeTypingUids.first()]?.displayName?.takeIf { it.isNotBlank() }
                  if (typerName != null) "$typerName is typing..." else "typing..."
                } else if (room.type != ChatRoom.TYPE_DIRECT && activeTypingUids.size > 1) {
                  "${activeTypingUids.size} people typing..."
                } else {
                  "typing..."
                }
              Text(
                text =
                  when {
                    isRoomBanned -> "This account/chat is banned"
                    isPeerBlocked -> "Blocked"
                    isOtherUserTyping -> typingLabel
                    isNetworkOnline -> "online"
                    else -> "Offline • Queued for sync"
                  },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isOtherUserTyping) FontWeight.SemiBold else FontWeight.Normal,
                color =
                  when {
                    isRoomBanned -> Color(0xFFFCA5A5)
                    isPeerBlocked -> Color(0xFFFCD34D)
                    isOtherUserTyping -> if (hasHeaderBanner) Color(0xFF6EE7B7) else WhatsAppAccentGreen
                    isNetworkOnline -> headerSubColor
                    else -> Color(0xFFFCD34D)
                  },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                  Modifier.testTag(
                    if (isOtherUserTyping) "room_header_typing_indicator" else "room_header_status_text"
                  ),
              )
            }

          IconButton(
            onClick = {
              if (isRoomBanned) {
                onNotify("This account/chat is banned")
                return@IconButton
              }
              if (isPeerBlocked) {
                onNotify("This user is blocked. Unblock from chat options to call.")
                return@IconButton
              }
              val peerId = room.memberUids.firstOrNull { it != currentUserId } ?: room.id
              if (peerId != room.id && peerId != currentUserId) {
                onStartVoiceCall(peerId, displayTitle, displayAvatarUrl, true)
              } else {
                onLogCall(peerId, displayTitle, displayAvatarUrl, CallLog.CALL_VIDEO)
              }
            },
            modifier = Modifier.testTag("room_video_call_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Videocam,
              contentDescription = "Video call",
              tint = headerContentColor,
            )
          }

          IconButton(
            onClick = {
              if (isRoomBanned) {
                onNotify("This account/chat is banned")
                return@IconButton
              }
              if (isPeerBlocked) {
                onNotify("This user is blocked. Unblock from chat options to call.")
                return@IconButton
              }
              val peerId = room.memberUids.firstOrNull { it != currentUserId } ?: room.id
              if (peerId != room.id && peerId != currentUserId) {
                onStartVoiceCall(peerId, displayTitle, displayAvatarUrl, false)
              } else {
                onLogCall(peerId, displayTitle, displayAvatarUrl, CallLog.CALL_VOICE)
              }
            },
            modifier = Modifier.testTag("room_voice_call_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Call,
              contentDescription = "Voice call",
              tint = headerContentColor,
            )
          }

          Box {
            IconButton(
              onClick = { showHeaderMenu = true },
              modifier = Modifier.testTag("room_menu_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = "Chat options",
                tint = headerContentColor,
              )
            }
            DropdownMenu(
              expanded = showHeaderMenu,
              onDismissRequest = { showHeaderMenu = false },
            ) {
              DropdownMenuItem(
                text = { Text(if (isDarkTheme) "White Theme" else "Black Theme") },
                leadingIcon = {
                  Icon(
                    imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                    contentDescription = null,
                  )
                },
                onClick = {
                  showHeaderMenu = false
                  onToggleTheme()
                },
                modifier = Modifier.testTag("chat_toggle_theme_item"),
              )
              if (canReport) {
                DropdownMenuItem(
                  text = { Text("Report user or chat") },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Filled.Flag,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.error,
                    )
                  },
                  onClick = {
                    showHeaderMenu = false
                    onReportRoom()
                  },
                  modifier = Modifier.testTag("report_chat_button"),
                )
              }
            }
          }
        }
          HorizontalDivider(thickness = 1.dp, color = headerDivider)
        }
      }
    }

    // Chat canvas with subtle WhatsApp-style doodle wallpaper
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      ChatDoodleWallpaper(isDarkTheme = isDarkTheme)

      Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          when (messagesState) {
            is UiState.Loading -> {
              CircularProgressIndicator(
                color = WhatsAppAccentGreen,
                modifier = Modifier.align(Alignment.Center),
              )
            }
            is UiState.Error -> {
              Text(
                text = messagesState.message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
              )
            }
            is UiState.Success -> {
              if (messages.isEmpty()) {
                Box(
                  modifier = Modifier.fillMaxSize().padding(24.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Surface(
                    shape = RoundedCornerShape(18.dp),
                    color =
                      if (isDarkTheme) Color(0xFF1F2C34).copy(alpha = 0.88f)
                      else Color.White.copy(alpha = 0.90f),
                    border =
                      BorderStroke(
                        1.dp,
                        if (isDarkTheme) Color(0xFF2A3942) else Color(0xFFE2E8F0),
                      ),
                    shadowElevation = 2.dp,
                    modifier = Modifier.testTag("empty_chat_name_display"),
                  ) {
                    Text(
                      text = displayTitle,
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.SemiBold,
                      color = if (isDarkTheme) Color(0xFFE9EDEF) else Color(0xFF111B21),
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                  }
                }
              } else {
                LazyColumn(
                  state = listState,
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.fillMaxSize().testTag("messages_list"),
                ) {
                  items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == currentUserId
                    val bubbleBg = if (isMine) myBubbleBg else peerBubbleBg
                    val bubbleShape =
                      if (isMine) {
                        RoundedCornerShape(14.dp, 4.dp, 14.dp, 14.dp)
                      } else {
                        RoundedCornerShape(4.dp, 14.dp, 14.dp, 14.dp)
                      }
                    val senderProfileAvatar =
                      profilesById[msg.senderId]?.avatarUrl
                        ?: msg.senderAvatarUrl
                        ?: if (!isMine) displayAvatarUrl else null

                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                    ) {
                      Surface(
                        shape = bubbleShape,
                        color = bubbleBg,
                        border = if (isMine) null else BorderStroke(0.5.dp, peerBubbleBorder),
                        shadowElevation = 1.dp,
                        modifier =
                          Modifier.widthIn(max = 304.dp)
                            .clip(bubbleShape)
                            .combinedClickable(
                              onClick = {
                                selectedActionMessage = msg
                                editText = msg.text
                                isEditingMessage = false
                              },
                              onLongClick = {
                                selectedActionMessage = msg
                                editText = msg.text
                                isEditingMessage = false
                              },
                            )
                            .testTag("message_bubble_${msg.id}"),
                      ) {
                        Column(
                          modifier =
                            Modifier.padding(
                              horizontal = 10.dp,
                              vertical = if (msg.messageType == ChatMessage.TYPE_VOICE) 8.dp else 7.dp,
                            )
                        ) {
                          // Group sender header
                          if (!isMine && room.type != ChatRoom.TYPE_DIRECT) {
                            Text(
                              text = msg.senderName,
                              style = MaterialTheme.typography.labelSmall,
                              color = WhatsAppAccentGreen,
                              fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                          }

                          // Quoted reply block
                          if (!msg.replyToMessageId.isNullOrBlank()) {
                            QuotedReplyInsideBubble(
                              senderName = msg.replyToSenderName ?: "User",
                              text = msg.replyToText.orEmpty(),
                              isVoice = msg.replyToMessageType == ChatMessage.TYPE_VOICE,
                              isDarkTheme = isDarkTheme,
                              isMineBubble = isMine,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                          }

                          when (msg.messageType) {
                            ChatMessage.TYPE_VOICE -> {
                              val isPlayingThis = playingMessageId == msg.id
                              val totalDuration =
                                if (isPlayingThis && playbackDurationMs > 0L) playbackDurationMs
                                else msg.audioDurationMs.coerceAtLeast(1000L)
                              val progressFraction =
                                if (isPlayingThis) {
                                  (playbackProgressMs.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)
                                } else {
                                  0f
                                }
                              val timeLabel =
                                if (isPlayingThis) VoiceAudioManager.formatDuration(playbackProgressMs)
                                else VoiceAudioManager.formatDuration(msg.audioDurationMs)

                              val isReadByRecipient = msg.readBy.any { it != currentUserId }
                              VoiceMessageBubbleContent(
                                msgId = msg.id,
                                senderName = msg.senderName.ifBlank { displayTitle },
                                avatarUrl = senderProfileAvatar,
                                isPlaying = isPlayingThis,
                                progressFraction = progressFraction,
                                durationLabel = timeLabel,
                                timestampLabel = formatChatTimestamp(msg.createdAt),
                                isMine = isMine,
                                isReadByRecipient = isReadByRecipient,
                                isDarkTheme = isDarkTheme,
                                onTogglePlay = {
                                  voiceAudioManager.togglePlayback(msg.id, msg.audioBase64).onFailure { err ->
                                    onNotify(err.localizedMessage ?: "Unable to play voice message")
                                  }
                                },
                              )
                            }
                            ChatMessage.TYPE_PHOTO_NOTE -> {
                              Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                              ) {
                                Icon(
                                  imageVector = Icons.Filled.PhotoLibrary,
                                  contentDescription = null,
                                  tint = WhatsAppAccentGreen,
                                  modifier = Modifier.size(16.dp),
                                )
                                Text(
                                  text = msg.text,
                                  style = MaterialTheme.typography.bodyMedium,
                                  color = bubbleTextColor,
                                )
                              }
                            }
                            else -> {
                              Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = bubbleTextColor,
                              )
                            }
                          }

                          if (msg.messageType != ChatMessage.TYPE_VOICE) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Row(
                              modifier = Modifier.align(Alignment.End),
                              horizontalArrangement = Arrangement.spacedBy(4.dp),
                              verticalAlignment = Alignment.CenterVertically,
                            ) {
                              if (msg.edited) {
                                Text(
                                  text = "Edited",
                                  style = MaterialTheme.typography.labelSmall,
                                  fontStyle = FontStyle.Italic,
                                  color = bubbleMetaColor,
                                  fontSize = 10.sp,
                                )
                              }
                              Text(
                                text = formatChatTimestamp(msg.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = bubbleMetaColor,
                                fontSize = 10.sp,
                              )
                              if (isMine) {
                                val isReadByRecipient = msg.readBy.any { it != currentUserId }
                                Icon(
                                  imageVector =
                                    if (isReadByRecipient) Icons.Filled.DoneAll else Icons.Filled.Done,
                                  contentDescription = if (isReadByRecipient) "Read" else "Sent",
                                  tint = if (isReadByRecipient) WhatsAppTickBlue else bubbleMetaColor,
                                  modifier =
                                    Modifier.size(14.dp).testTag("message_read_status_${msg.id}"),
                                )
                              }
                            }
                          }

                          val msgReactions = reactionsByMessageId[msg.id].orEmpty()
                          if (msgReactions.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(5.dp))
                            MessageReactionsRow(
                              messageId = msg.id,
                              reactions = msgReactions,
                              currentUserId = currentUserId,
                              isDarkTheme = isDarkTheme,
                              onReactionClick = { emoji -> onToggleReaction(msg, emoji) },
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

          SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp),
          )
        }

        // Quick Emoji tray
        AnimatedVisibility(visible = showEmojiTray && !isRecording && !isInteractionDisabled) {
          Surface(
            color = composerPillBg,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
            shape = RoundedCornerShape(20.dp),
          ) {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .horizontalScroll(rememberScrollState())
                  .padding(horizontal = 12.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              val quickEmojis = listOf("😀", "😂", "❤️", "👍", "🙏", "🔥", "🎉", "😎", "👏", "💯")
              quickEmojis.forEach { emoji ->
                Text(
                  text = emoji,
                  fontSize = 22.sp,
                  modifier =
                    Modifier.clip(CircleShape)
                      .clickable {
                        val updated = messageInput + emoji
                        messageInput = updated
                        onTypingInputChanged(updated)
                      }
                      .padding(4.dp),
                )
              }
            }
          }
        }

        // Quoted Reply Preview Banner above Composer
        AnimatedVisibility(visible = replyingToMessage != null && !isInteractionDisabled) {
          val replyMsg = replyingToMessage
          if (replyMsg != null) {
            Surface(
              color = composerPillBg,
              shape = RoundedCornerShape(16.dp),
              shadowElevation = 2.dp,
              modifier =
                Modifier.fillMaxWidth()
                  .padding(horizontal = 10.dp, vertical = 4.dp)
                  .testTag("reply_preview_banner"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier =
                    Modifier.width(4.dp)
                      .height(38.dp)
                      .clip(RoundedCornerShape(2.dp))
                      .background(WhatsAppAccentGreen)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = replyMsg.senderName.ifBlank { displayTitle },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = WhatsAppAccentGreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text =
                      if (replyMsg.messageType == ChatMessage.TYPE_VOICE) {
                        "Voice message (${VoiceAudioManager.formatDuration(replyMsg.audioDurationMs)})"
                      } else {
                        replyMsg.text
                      },
                    style = MaterialTheme.typography.bodySmall,
                    color = composerIconColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                IconButton(
                  onClick = { replyingToMessage = null },
                  modifier = Modifier.size(32.dp).testTag("cancel_reply_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Cancel reply",
                    tint = composerIconColor,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }

        // Bottom WhatsApp-style Composer Bar floating over the doodle wallpaper
        if (isRoomBanned) {
          Surface(
            color = composerPillBg,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
          ) {
            Text(
              text = "This account/chat is banned. Messaging is disabled.",
              style = MaterialTheme.typography.bodyMedium,
              color = Color(0xFFEF4444),
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
          }
        } else if (isPeerBlocked) {
          Surface(
            color = composerPillBg,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
          ) {
            Text(
              text = "This user is blocked. Unblock from chat options to message or call.",
              style = MaterialTheme.typography.bodyMedium,
              color = Color(0xFFD97706),
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("blocked_chat_composer_notice"),
            )
          }
        } else if (isRecording) {
          Surface(
            color = if (isDarkTheme) Color(0xFF2B1B1D) else Color(0xFFFEF2F2),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .navigationBarsPadding()
                  .imePadding()
                  .padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Box(
                  modifier = Modifier.size(12.dp).clip(CircleShape).background(Color(0xFFDC2626))
                )
                Text(
                  text = "Recording ${VoiceAudioManager.formatDuration(recordingElapsedMs)}",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFF991B1B),
                )
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                IconButton(
                  onClick = { voiceAudioManager.cancelRecording() },
                  modifier = Modifier.testTag("cancel_voice_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Cancel recording",
                    tint = composerIconColor,
                  )
                }
                Box(
                  modifier =
                    Modifier.size(48.dp).clip(CircleShape).background(WhatsAppAccentGreen),
                  contentAlignment = Alignment.Center,
                ) {
                  IconButton(
                    onClick = {
                      voiceAudioManager.stopAndBuildVoiceClip()
                        .onSuccess { clip ->
                          onSendVoiceMessage(
                            clip.audioBase64,
                            clip.durationMs,
                            "Voice message (${VoiceAudioManager.formatDuration(clip.durationMs)})",
                            currentReplyQuote(),
                          )
                          replyingToMessage = null
                        }
                        .onFailure { err ->
                          onNotify(err.localizedMessage ?: "Failed to save voice recording")
                        }
                    },
                    modifier = Modifier.testTag("send_voice_button"),
                  ) {
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.Send,
                      contentDescription = "Send voice message",
                      tint = Color.White,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
              }
            }
          }
        } else {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            // Pill input bar: Emoji, "Message" input, Attach, Camera
            Surface(
              shape = RoundedCornerShape(26.dp),
              color = composerPillBg,
              shadowElevation = 2.dp,
              modifier = Modifier.weight(1f),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                IconButton(
                  onClick = { showEmojiTray = !showEmojiTray },
                  modifier = Modifier.testTag("chat_emoji_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.SentimentSatisfiedAlt,
                    contentDescription = "Emoji",
                    tint = if (showEmojiTray) WhatsAppAccentGreen else composerIconColor,
                  )
                }

                Box(
                  modifier = Modifier.weight(1f).padding(vertical = 10.dp),
                  contentAlignment = Alignment.CenterStart,
                ) {
                  if (messageInput.isEmpty()) {
                    Text(
                      text = "Message",
                      style = MaterialTheme.typography.bodyLarge,
                      color = composerIconColor,
                    )
                  }
                  BasicTextField(
                    value = messageInput,
                    onValueChange = { next ->
                      messageInput = next
                      onTypingInputChanged(next)
                    },
                    textStyle =
                      MaterialTheme.typography.bodyLarge.copy(color = composerTextColor),
                    cursorBrush = SolidColor(WhatsAppAccentGreen),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions =
                      KeyboardActions(
                        onSend = {
                          val trimmed = messageInput.trim()
                          if (trimmed.isNotEmpty()) {
                            onSendMessage(trimmed, ChatMessage.TYPE_TEXT, currentReplyQuote())
                            onClearTyping()
                            messageInput = ""
                            replyingToMessage = null
                            showEmojiTray = false
                          }
                        }
                      ),
                    modifier = Modifier.fillMaxWidth().testTag("message_input_field"),
                  )
                }

                Box {
                  IconButton(
                    onClick = { showAttachMenu = true },
                    modifier = Modifier.testTag("chat_attach_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.AttachFile,
                      contentDescription = "Attach file",
                      tint = composerIconColor,
                    )
                  }
                  DropdownMenu(
                    expanded = showAttachMenu,
                    onDismissRequest = { showAttachMenu = false },
                  ) {
                    DropdownMenuItem(
                      text = { Text("Photo from Gallery") },
                      leadingIcon = {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                      },
                      onClick = {
                        showAttachMenu = false
                        photoPickerLauncher.launch(
                          PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                      },
                    )
                    DropdownMenuItem(
                      text = { Text("Record Voice Note") },
                      leadingIcon = { Icon(Icons.Filled.Mic, contentDescription = null) },
                      onClick = {
                        showAttachMenu = false
                        val hasAudio =
                          ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO,
                          ) == PackageManager.PERMISSION_GRANTED
                        if (hasAudio) {
                          voiceAudioManager.startRecording().onFailure { err ->
                            onNotify(err.localizedMessage ?: "Unable to start recording")
                          }
                        } else {
                          voiceNotePermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                      },
                    )
                  }
                }

                IconButton(
                  onClick = {
                    val hasCamera =
                      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                        PackageManager.PERMISSION_GRANTED
                    if (hasCamera) {
                      photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                      )
                    } else {
                      cameraPermLauncher.launch(Manifest.permission.CAMERA)
                    }
                  },
                  modifier = Modifier.testTag("attach_media_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.CameraAlt,
                    contentDescription = stringResource(R.string.cd_attach_media),
                    tint = composerIconColor,
                  )
                }
              }
            }

            // Right green circular Mic or Send button
            Surface(
              shape = CircleShape,
              color = WhatsAppAccentGreen,
              shadowElevation = 3.dp,
              modifier = Modifier.size(48.dp),
            ) {
              if (messageInput.isNotBlank()) {
                IconButton(
                  onClick = {
                    val trimmed = messageInput.trim()
                    if (trimmed.isNotEmpty()) {
                      onSendMessage(trimmed, ChatMessage.TYPE_TEXT, currentReplyQuote())
                      onClearTyping()
                      messageInput = ""
                      replyingToMessage = null
                      showEmojiTray = false
                    }
                  },
                  modifier = Modifier.fillMaxSize().testTag("send_message_button"),
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = stringResource(R.string.cd_send_message),
                    tint = Color.White,
                    modifier = Modifier.size(21.dp),
                  )
                }
              } else {
                IconButton(
                  onClick = {
                    val hasAudio =
                      ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                      ) == PackageManager.PERMISSION_GRANTED
                    if (hasAudio) {
                      voiceAudioManager.startRecording().onFailure { err ->
                        onNotify(err.localizedMessage ?: "Unable to start recording")
                      }
                    } else {
                      voiceNotePermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                  },
                  modifier = Modifier.fillMaxSize().testTag("record_voice_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = "Record voice message",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  // Compact Message Action Pop-Up (Quick Emoji Reactions Bar + Reply, Edit, Permanent Delete)
  selectedActionMessage?.let { target ->
    val isMine = target.senderId == currentUserId
    val canEdit = isMine && target.messageType == ChatMessage.TYPE_TEXT
    val reactionChoices = listOf("❤️", "😂", "😮", "😢", "🙏", "👍", "🔥")
    val existingMyEmoji =
      reactionsByMessageId[target.id]
        ?.firstOrNull { it.userId == currentUserId }
        ?.emoji
    val popupBg = if (isDarkTheme) Color(0xFF1F2C34) else Color.White
    val popupBorder = if (isDarkTheme) Color(0xFF2A3942) else Color(0xFFE2E8F0)
    val popupPrimaryText = if (isDarkTheme) Color(0xFFE9EDEF) else Color(0xFF0F172A)
    val popupMutedText = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    Dialog(
      onDismissRequest = {
        selectedActionMessage = null
        isEditingMessage = false
      },
      properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = popupBg,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, popupBorder),
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 28.dp)
            .widthIn(max = 300.dp)
            .testTag("message_action_popup"),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          // Quick Emoji Reaction Bar
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(if (isDarkTheme) Color(0xFF111B21) else Color(0xFFF8FAFC))
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            reactionChoices.forEach { emoji ->
              val isSelectedEmoji = existingMyEmoji == emoji
              Box(
                modifier =
                  Modifier.size(34.dp)
                    .clip(CircleShape)
                    .background(
                      if (isSelectedEmoji) WhatsAppAccentGreen.copy(alpha = 0.22f)
                      else Color.Transparent
                    )
                    .clickable {
                      onToggleReaction(target, emoji)
                      selectedActionMessage = null
                      isEditingMessage = false
                    }
                    .testTag("reaction_picker_$emoji"),
                contentAlignment = Alignment.Center,
              ) {
                Text(text = emoji, fontSize = 19.sp)
              }
            }
          }

          if (isEditingMessage) {
            OutlinedTextField(
              value = editText,
              onValueChange = { editText = it.take(2000) },
              label = { Text("Edit message") },
              maxLines = 4,
              modifier = Modifier.fillMaxWidth().testTag("edit_message_input"),
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.End,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              TextButton(
                onClick = {
                  selectedActionMessage = null
                  isEditingMessage = false
                }
              ) {
                Text(stringResource(R.string.action_cancel), color = popupMutedText)
              }
              Spacer(modifier = Modifier.width(6.dp))
              Button(
                onClick = {
                  val trimmed = editText.trim()
                  if (trimmed.isNotEmpty() && trimmed != target.text) {
                    onUpdateMessage(target.id, trimmed)
                  }
                  selectedActionMessage = null
                  isEditingMessage = false
                },
                enabled = editText.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppAccentGreen),
                modifier = Modifier.testTag("save_edited_message_button"),
              ) {
                Text("Save", color = Color.White)
              }
            }
          } else {
            Text(
              text =
                if (target.messageType == ChatMessage.TYPE_VOICE) {
                  "Voice note (${VoiceAudioManager.formatDuration(target.audioDurationMs)})"
                } else {
                  "\"${target.text}\""
                },
              style = MaterialTheme.typography.bodySmall,
              color = popupMutedText,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 4.dp),
            )

            HorizontalDivider(color = popupBorder)

            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable {
                    replyingToMessage = target
                    selectedActionMessage = null
                    isEditingMessage = false
                  }
                  .testTag("action_reply_message")
                  .padding(horizontal = 10.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.Reply,
                contentDescription = "Reply",
                tint = WhatsAppAccentGreen,
                modifier = Modifier.size(19.dp),
              )
              Text(
                text = "Reply",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = popupPrimaryText,
              )
            }

            if (canEdit) {
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { isEditingMessage = true }
                    .testTag("action_edit_message")
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Edit,
                  contentDescription = "Edit",
                  tint = PrimaryBlue,
                  modifier = Modifier.size(19.dp),
                )
                Text(
                  text = "Edit",
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = PrimaryBlue,
                )
              }
            }

            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable {
                    onDeleteMessage(target.id)
                    if (replyingToMessage?.id == target.id) {
                      replyingToMessage = null
                    }
                    selectedActionMessage = null
                    isEditingMessage = false
                  }
                  .testTag("action_delete_message")
                  .padding(horizontal = 10.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = "Delete",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(19.dp),
              )
              Text(
                text = "Delete",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MessageReactionsRow(
  messageId: String,
  reactions: List<MessageReaction>,
  currentUserId: String,
  isDarkTheme: Boolean,
  onReactionClick: (String) -> Unit,
) {
  val grouped =
    remember(reactions) {
      reactions
        .filter { it.emoji.isNotBlank() }
        .groupBy { it.emoji }
        .entries
        .toList()
    }
  if (grouped.isEmpty()) return

  Row(
    modifier =
      Modifier.horizontalScroll(rememberScrollState())
        .testTag("message_reactions_$messageId"),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    grouped.forEach { (emoji, list) ->
      val reactedByMe = list.any { it.userId == currentUserId }
      val pillBg =
        when {
          reactedByMe && isDarkTheme -> Color(0xFF00796B).copy(alpha = 0.45f)
          reactedByMe -> WhatsAppAccentGreen.copy(alpha = 0.18f)
          isDarkTheme -> Color(0xFF182229)
          else -> Color(0xFFF1F5F9)
        }
      val pillBorder =
        when {
          reactedByMe -> WhatsAppAccentGreen.copy(alpha = 0.7f)
          isDarkTheme -> Color(0xFF2A3942)
          else -> Color(0xFFCBD5E1)
        }
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = pillBg,
        border = BorderStroke(1.dp, pillBorder),
        modifier =
          Modifier.clip(RoundedCornerShape(14.dp))
            .clickable { onReactionClick(emoji) },
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Text(text = emoji, fontSize = 13.sp)
          if (list.size > 1) {
            Text(
              text = list.size.toString(),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = if (isDarkTheme) Color(0xFFE9EDEF) else Color(0xFF334155),
              fontSize = 11.sp,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun QuotedReplyInsideBubble(
  senderName: String,
  text: String,
  isVoice: Boolean,
  isDarkTheme: Boolean,
  isMineBubble: Boolean,
) {
  val quoteBg =
    when {
      isDarkTheme && isMineBubble -> Color(0xFF024B3E)
      isDarkTheme -> Color(0xFF182229)
      isMineBubble -> Color(0xFFC9F2C2)
      else -> Color(0xFFF1F5F9)
    }
  val titleColor = if (isDarkTheme) Color(0xFF53BDEB) else WhatsAppAccentGreen
  val subColor = if (isDarkTheme) Color(0xFFB0BEC5) else Color(0xFF54656F)

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(quoteBg)
        .padding(end = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        Modifier.width(4.dp)
          .height(42.dp)
          .background(titleColor)
    )
    Spacer(modifier = Modifier.width(8.dp))
    Column(modifier = Modifier.padding(vertical = 5.dp)) {
      Text(
        text = senderName,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = titleColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (isVoice) {
          Icon(
            imageVector = Icons.Filled.Mic,
            contentDescription = null,
            tint = subColor,
            modifier = Modifier.size(12.dp),
          )
        }
        Text(
          text = text,
          style = MaterialTheme.typography.bodySmall,
          color = subColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun VoiceMessageBubbleContent(
  msgId: String,
  senderName: String,
  avatarUrl: String?,
  isPlaying: Boolean,
  progressFraction: Float,
  durationLabel: String,
  timestampLabel: String,
  isMine: Boolean,
  isReadByRecipient: Boolean,
  isDarkTheme: Boolean,
  onTogglePlay: () -> Unit,
) {
  val activeColor = if (isDarkTheme || isMine) WhatsAppTickBlue else WhatsAppAccentGreen
  val inactiveBarColor =
    if (isDarkTheme) Color(0xFF8696A0).copy(alpha = 0.55f)
    else Color(0xFF8696A0).copy(alpha = 0.45f)
  val iconTint = if (isDarkTheme) Color(0xFFE9EDEF) else Color(0xFF54656F)
  val metaColor = if (isDarkTheme) Color(0xFFA0B3BA) else Color(0xFF667781)
  val badgeSurfaceColor = if (isDarkTheme) Color(0xFF005C4B) else Color.White

  val waveformHeights =
    remember(msgId) {
      val seed = abs(msgId.hashCode())
      List(26) { index ->
        val raw = ((seed shr (index % 16)) + index * 17 + 7) % 10
        0.24f + (raw / 10f) * 0.76f
      }
    }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.widthIn(min = 228.dp, max = 268.dp),
  ) {
    // Avatar + overlapping mic badge matching WhatsApp voice bubble design
    Box(modifier = Modifier.size(44.dp)) {
      UserAvatar(
        name = senderName,
        avatarUrl = avatarUrl,
        size = 42.dp,
        borderColor = Color.Transparent,
      )
      Box(
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .offset(x = 2.dp, y = 2.dp)
            .size(19.dp)
            .clip(CircleShape)
            .background(badgeSurfaceColor)
            .border(1.dp, activeColor.copy(alpha = 0.4f), CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Filled.Mic,
          contentDescription = null,
          tint = activeColor,
          modifier = Modifier.size(12.dp),
        )
      }
    }

    // Play/Stop toggle button
    IconButton(
      onClick = onTogglePlay,
      modifier = Modifier.size(36.dp).testTag("play_voice_$msgId"),
    ) {
      Icon(
        imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
        contentDescription = if (isPlaying) "Stop voice message" else "Play voice message",
        tint = iconTint,
        modifier = Modifier.size(28.dp),
      )
    }

    // Waveform bars + Duration / Timestamp footer
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Canvas(
        modifier = Modifier.fillMaxWidth().height(26.dp)
      ) {
        val barCount = waveformHeights.size
        val barWidth = 2.5.dp.toPx()
        val gap = ((size.width - barCount * barWidth) / (barCount - 1).coerceAtLeast(1)).coerceAtLeast(1.5.dp.toPx())
        val activeIndex = (progressFraction * barCount).toInt()

        waveformHeights.forEachIndexed { idx, amplitude ->
          val barHeight = (size.height * amplitude).coerceAtLeast(4.dp.toPx())
          val x = idx * (barWidth + gap)
          val y = (size.height - barHeight) / 2f
          drawRoundRect(
            color = if (idx <= activeIndex && (isPlaying || progressFraction > 0f)) activeColor else inactiveBarColor,
            topLeft = Offset(x, y),
            size = Size(barWidth, barHeight),
            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
          )
        }

        // Scrubber dot
        val dotX = (progressFraction * (size.width - 8.dp.toPx()) + 4.dp.toPx()).coerceIn(4.dp.toPx(), size.width - 4.dp.toPx())
        drawCircle(
          color = activeColor,
          radius = 4.5.dp.toPx(),
          center = Offset(dotX, size.height / 2f),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = durationLabel,
          style = MaterialTheme.typography.labelSmall,
          color = metaColor,
          fontSize = 11.sp,
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = timestampLabel,
            style = MaterialTheme.typography.labelSmall,
            color = metaColor,
            fontSize = 10.sp,
          )
          if (isMine) {
            Icon(
              imageVector = if (isReadByRecipient) Icons.Filled.DoneAll else Icons.Filled.Done,
              contentDescription = if (isReadByRecipient) "Read" else "Sent",
              tint = if (isReadByRecipient) WhatsAppTickBlue else metaColor,
              modifier = Modifier.size(14.dp).testTag("message_read_status_$msgId"),
            )
          }
        }
      }
    }
  }
}
