package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.AdminConfig
import com.example.data.model.CallLog
import com.example.data.model.PublicProfile
import com.example.data.model.StatusUpdate
import com.example.data.model.UserPrivate
import com.example.ui.components.BannedStatusChip
import com.example.ui.components.CloudSafeImage
import com.example.ui.components.EmptyFeedState
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBlueTickBadge
import com.example.ui.components.encodeImageUriToDataUrl
import com.example.ui.components.formatChatTimestamp
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DeepPlum
import com.example.ui.theme.InputFill
import com.example.ui.theme.LightBlueAccent
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.OnlineTeal
import com.example.ui.theme.PaleBlueBorder
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SoftBlueTint
import com.example.ui.viewmodel.UiState
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun PeopleDirectoryView(
  profilesState: UiState<List<PublicProfile>>,
  currentUserId: String,
  searchQuery: String,
  bannedIds: Set<String> = emptySet(),
  onStartChat: (PublicProfile) -> Unit,
  onReportUser: (PublicProfile) -> Unit = {},
  onPreviewProfile: ((PublicProfile) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  when (profilesState) {
    is UiState.Loading -> CenteredProgress(modifier)
    is UiState.Error -> CenteredError(profilesState.message, modifier)
    is UiState.Success -> {
      val filtered =
        profilesState.data
          .filter { it.userId != currentUserId }
          .filter {
            searchQuery.isBlank() ||
              it.displayName.contains(searchQuery, ignoreCase = true) ||
              it.username.contains(searchQuery, ignoreCase = true)
          }

      if (filtered.isEmpty()) {
        EmptyFeedState(
          title = "No other people online yet",
          subtitle = "Invite friends to sign in with Google, or tap the pencil button to add by @username!",
          modifier = modifier.fillMaxSize(),
        )
      } else {
        LazyColumn(
          contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 96.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = modifier.fillMaxSize(),
        ) {
          items(filtered, key = { it.userId }) { person ->
            val isPersonBanned = person.banned || person.userId in bannedIds
            val isVerified =
              AdminConfig.hasExclusiveBlueTick(
                verified = person.verified,
                username = person.username,
              )
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = if (isPersonBanned) Color(0xFFFFF5F5) else MaterialTheme.colorScheme.surface,
              border =
                BorderStroke(
                  1.dp,
                  if (isPersonBanned) Color(0xFFFCA5A5) else PaleBlueBorder.copy(alpha = 0.65f),
                ),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                UserAvatar(
                  name = person.displayName,
                  avatarUrl = person.avatarUrl,
                  size = 50.dp,
                  showOnlineDot = person.online && !isPersonBanned,
                  modifier =
                    if (onPreviewProfile != null) {
                      Modifier.clip(CircleShape)
                        .clickable { onPreviewProfile(person) }
                        .testTag("people_avatar_${person.userId}")
                    } else {
                      Modifier
                    },
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                  ) {
                    Text(
                      text = person.displayName,
                      style = MaterialTheme.typography.titleMedium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isVerified) {
                      VerifiedBlueTickBadge()
                    }
                    if (isPersonBanned) {
                      BannedStatusChip()
                    }
                  }
                  Text(
                    text = "@${person.username}",
                    style = MaterialTheme.typography.labelMedium,
                    color = PrimaryBlue,
                  )
                  if (isPersonBanned) {
                    Text(
                      text = "Account banned",
                      style = MaterialTheme.typography.bodySmall,
                      color = Color(0xFFB91C1C),
                    )
                  } else if (!person.bio.isNullOrBlank()) {
                    Text(
                      text = person.bio,
                      style = MaterialTheme.typography.bodyMedium,
                      color = MutedSlate,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                IconButton(
                  onClick = { onReportUser(person) },
                  modifier = Modifier.testTag("report_user_${person.userId}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Flag,
                    contentDescription = "Report ${person.displayName}",
                    tint = Color(0xFF64748B),
                  )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Button(
                  onClick = { onStartChat(person) },
                  shape = RoundedCornerShape(20.dp),
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = if (isPersonBanned) Color(0xFF94A3B8) else PrimaryBlue
                    ),
                  contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                  modifier = Modifier.testTag("chat_with_${person.userId}"),
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Filled.Chat,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = if (isPersonBanned) "Banned" else "Chat",
                    style = MaterialTheme.typography.labelMedium,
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
fun StatusFeedView(
  statusesState: UiState<List<StatusUpdate>>,
  currentUserId: String,
  searchQuery: String,
  onOpenNewStatus: () -> Unit,
  onStoryClick: (StatusUpdate) -> Unit,
  onDeleteStatus: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxSize()) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = SoftBlueTint,
      border = BorderStroke(1.dp, PaleBlueBorder),
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 10.dp)
          .clip(RoundedCornerShape(20.dp))
          .clickable(onClick = onOpenNewStatus)
          .testTag("share_status_banner"),
    ) {
      Row(
        modifier = Modifier.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.size(42.dp)
              .clip(CircleShape)
              .background(Brush.linearGradient(listOf(RoyalBlue, SkyBlue))),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = null,
            tint = Color.White,
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Create Photo, Video, or Text Story",
            style = MaterialTheme.typography.titleMedium,
            color = DeepPlum,
          )
          Text(
            text = "Share a cropped story moment live with everyone",
            style = MaterialTheme.typography.bodyMedium,
            color = MutedSlate,
          )
        }
      }
    }

    when (statusesState) {
      is UiState.Loading -> CenteredProgress(Modifier.weight(1f))
      is UiState.Error -> CenteredError(statusesState.message, Modifier.weight(1f))
      is UiState.Success -> {
        val list =
          statusesState.data.filter {
            searchQuery.isBlank() ||
              it.caption.contains(searchQuery, ignoreCase = true) ||
              it.authorName.contains(searchQuery, ignoreCase = true)
          }
        if (list.isEmpty()) {
          EmptyFeedState(
            title = "No stories or status updates yet",
            subtitle = "Tap above or press + to post the first live story!",
            modifier = Modifier.weight(1f),
          )
        } else {
          LazyColumn(
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            items(list, key = { it.id }) { status ->
              Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, PaleBlueBorder.copy(alpha = 0.65f)),
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onStoryClick(status) },
              ) {
                Row(
                  modifier = Modifier.padding(14.dp),
                  verticalAlignment = Alignment.Top,
                ) {
                  UserAvatar(
                    name = status.authorName,
                    avatarUrl = status.authorAvatarUrl,
                    size = 46.dp,
                    showOnlineDot = true,
                  )
                  Spacer(modifier = Modifier.width(12.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Text(
                        text = status.authorName,
                        style = MaterialTheme.typography.titleMedium,
                      )
                      if (!status.moodTag.isNullOrBlank()) {
                        Surface(
                          shape = RoundedCornerShape(12.dp),
                          color = PrimaryBlue.copy(alpha = 0.12f),
                        ) {
                          Text(
                            text = status.moodTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = PrimaryBlue,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                          )
                        }
                      }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                      text = status.caption,
                      style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      Text(
                        text = formatChatTimestamp(status.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate,
                      )
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.Visibility,
                          contentDescription = null,
                          tint = PrimaryBlue,
                          modifier = Modifier.size(13.dp),
                        )
                        val uniqueViews =
                          status.viewedBy.filter { it.isNotBlank() && it != status.userId }.distinct().size.toLong()
                        val displayViewCount =
                          if (status.viewedBy.isNotEmpty()) uniqueViews else status.viewCount
                        Text(
                          text = "$displayViewCount ${if (displayViewCount == 1L) "view" else "views"}",
                          style = MaterialTheme.typography.labelSmall,
                          color = PrimaryBlue,
                        )
                      }
                      if (status.mediaType != StatusUpdate.MEDIA_NONE) {
                        Text(
                          text =
                            if (status.mediaType == StatusUpdate.MEDIA_VIDEO) "Video" else "Photo",
                          style = MaterialTheme.typography.labelSmall,
                          color = DeepPlum,
                          fontWeight = FontWeight.SemiBold,
                        )
                      }
                    }
                  }
                  if (status.userId == currentUserId) {
                    IconButton(onClick = { onDeleteStatus(status.id) }) {
                      Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete story",
                        tint = MutedSlate,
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

@Composable
fun CallsHistoryView(
  callLogsState: UiState<List<CallLog>>,
  profilesState: UiState<List<PublicProfile>>,
  currentUserId: String,
  onStartVoiceCall: (PublicProfile) -> Unit = {},
  onStartVideoCall: (PublicProfile) -> Unit = {},
  onLogCall: (PublicProfile, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val peers =
    (profilesState as? UiState.Success)?.data?.filter { it.userId != currentUserId }.orEmpty()

  when (callLogsState) {
    is UiState.Loading -> CenteredProgress(modifier)
    is UiState.Error -> CenteredError(callLogsState.message, modifier)
    is UiState.Success -> {
      val logs = callLogsState.data
      if (logs.isEmpty() && peers.isEmpty()) {
        EmptyFeedState(
          title = "No call history yet",
          subtitle = "Start a voice or video call from any chat room or contact.",
          modifier = modifier.fillMaxSize(),
        )
      } else {
        LazyColumn(
          contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 96.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = modifier.fillMaxSize(),
        ) {
          if (peers.isNotEmpty()) {
            item {
              Text(
                text = "Quick Call",
                style = MaterialTheme.typography.labelLarge,
                color = PrimaryBlue,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
              )
            }
            items(peers.take(4), key = { "quick_${it.userId}" }) { peer ->
              Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, PaleBlueBorder.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  UserAvatar(
                    name = peer.displayName,
                    avatarUrl = peer.avatarUrl,
                    size = 44.dp,
                    showOnlineDot = peer.online && !peer.banned,
                  )
                  Spacer(modifier = Modifier.width(12.dp))
                  Text(
                    text = peer.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                  )
                  IconButton(onClick = { onStartVoiceCall(peer) }) {
                    Icon(
                      imageVector = Icons.Filled.Call,
                      contentDescription = "Voice call ${peer.displayName}",
                      tint = PrimaryBlue,
                    )
                  }
                  IconButton(onClick = { onStartVideoCall(peer) }) {
                    Icon(
                      imageVector = Icons.Filled.Videocam,
                      contentDescription = "Video call ${peer.displayName}",
                      tint = PrimaryBlue,
                    )
                  }
                }
              }
            }
          }

          if (logs.isNotEmpty()) {
            item {
              Text(
                text = "Recent Logs",
                style = MaterialTheme.typography.labelLarge,
                color = MutedSlate,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
              )
            }
            items(logs, key = { it.id }) { log ->
              Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, PaleBlueBorder.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  UserAvatar(
                    name = log.peerName,
                    avatarUrl = log.peerAvatarUrl,
                    size = 46.dp,
                  )
                  Spacer(modifier = Modifier.width(12.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(log.peerName, style = MaterialTheme.typography.titleMedium)
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Icon(
                        imageVector = Icons.AutoMirrored.Filled.CallMade,
                        contentDescription = null,
                        tint = OnlineTeal,
                        modifier = Modifier.size(14.dp),
                      )
                      Text(
                        text = "${log.callType.lowercase().replaceFirstChar { it.uppercase() }} • ${formatChatTimestamp(log.createdAt)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSlate,
                      )
                    }
                  }
                  Icon(
                    imageVector =
                      if (log.callType == CallLog.CALL_VIDEO) Icons.Filled.Videocam
                      else Icons.Filled.Call,
                    contentDescription = log.callType,
                    tint = PrimaryBlue,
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
fun NewGroupDialog(
  profiles: List<PublicProfile>,
  currentUserId: String,
  onDismiss: () -> Unit,
  onCreate: (String, List<String>, Boolean) -> Unit,
) {
  var title by remember { mutableStateOf("") }
  var isPublic by remember { mutableStateOf(false) }
  val selectedUids = remember { mutableStateListOf<String>() }
  val peers = profiles.filter { it.userId != currentUserId }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.new_group_title)) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it.take(60) },
          placeholder = { Text(stringResource(R.string.new_group_name_hint)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("new_group_title_input"),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Public Community Group", style = MaterialTheme.typography.bodyMedium)
            Text(
              "Anyone on Chat Feed can join",
              style = MaterialTheme.typography.labelSmall,
              color = MutedSlate,
            )
          }
          Switch(checked = isPublic, onCheckedChange = { isPublic = it })
        }
        if (peers.isNotEmpty()) {
          Text("Add Members", style = MaterialTheme.typography.labelLarge, color = PrimaryBlue)
          peers.forEach { peer ->
            val checked = peer.userId in selectedUids
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable {
                    if (checked) selectedUids.remove(peer.userId)
                    else selectedUids.add(peer.userId)
                  }
                  .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = checked,
                onCheckedChange = {
                  if (it) selectedUids.add(peer.userId) else selectedUids.remove(peer.userId)
                },
              )
              Text(peer.displayName, style = MaterialTheme.typography.bodyMedium)
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (title.isNotBlank()) {
            onCreate(title, selectedUids.toList(), isPublic)
            onDismiss()
          }
        },
        enabled = title.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
        modifier = Modifier.testTag("create_group_confirm_button"),
      ) {
        Text(stringResource(R.string.action_create))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    },
  )
}

@Composable
fun GlassUsernamePopup(
  errorMessage: String?,
  onClearError: () -> Unit,
  onDismiss: () -> Unit,
  onAddUsername: (String) -> Unit,
) {
  var username by remember { mutableStateOf("") }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(Color(0xFF0F172A).copy(alpha = 0.45f))
          .clickable(onClick = onDismiss)
          .padding(20.dp),
      contentAlignment = Alignment.Center,
    ) {
      Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color.White.copy(alpha = 0.90f),
        border = BorderStroke(1.5.dp, PaleBlueBorder),
        shadowElevation = 18.dp,
        modifier =
          Modifier.fillMaxWidth()
            .widthIn(max = 400.dp)
            .clickable(enabled = false, onClick = {})
            .testTag("glass_username_popup"),
      ) {
        Column(
          modifier = Modifier.padding(22.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Box(
                modifier =
                  Modifier.size(38.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(RoyalBlue, PrimaryBlue))),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.AlternateEmail,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(20.dp),
                )
              }
              Column {
                Text(
                  text = "Add by @username",
                  style = MaterialTheme.typography.titleMedium,
                  color = DeepPlum,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "Start a live blue chat instantly",
                  style = MaterialTheme.typography.labelSmall,
                  color = MutedSlate,
                )
              }
            }
            IconButton(onClick = onDismiss) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.action_cancel),
                tint = MutedSlate,
              )
            }
          }

          OutlinedTextField(
            value = username,
            onValueChange = {
              username = it.take(30)
              if (!errorMessage.isNullOrBlank()) onClearError()
            },
            label = { Text("Username (e.g. alex_chat)") },
            prefix = { Text("@", color = PrimaryBlue, fontWeight = FontWeight.Bold) },
            isError = !errorMessage.isNullOrBlank(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedContainerColor = InputFill,
                unfocusedContainerColor = InputFill,
                focusedBorderColor = PrimaryBlue,
                unfocusedBorderColor = PaleBlueBorder,
                errorBorderColor = Color(0xFFDC2626),
                errorContainerColor = Color(0xFFFEF2F2),
              ),
            modifier = Modifier.fillMaxWidth().testTag("add_username_input"),
          )

          if (!errorMessage.isNullOrBlank()) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = Color(0xFFFEF2F2),
              border = BorderStroke(1.dp, Color(0xFFFECACA)),
              modifier = Modifier.fillMaxWidth().testTag("username_error_message"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.ErrorOutline,
                  contentDescription = null,
                  tint = Color(0xFFDC2626),
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = errorMessage,
                  style = MaterialTheme.typography.bodySmall,
                  color = Color(0xFFB91C1C),
                  fontWeight = FontWeight.Medium,
                )
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = onDismiss,
              shape = RoundedCornerShape(18.dp),
              border = BorderStroke(1.dp, PaleBlueBorder),
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Text(stringResource(R.string.action_cancel), color = DeepPlum)
            }
            Button(
              onClick = {
                if (username.isNotBlank()) {
                  onAddUsername(username.trim())
                }
              },
              enabled = username.isNotBlank(),
              shape = RoundedCornerShape(18.dp),
              colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
              modifier = Modifier.weight(1.2f).height(48.dp).testTag("confirm_add_username_button"),
            ) {
              Text("Start Chat")
            }
          }
        }
      }
    }
  }
}

@Composable
fun StoryCreatorDialog(
  defaultAuthorName: String,
  onDismiss: () -> Unit,
  onPost: (String, String, String?, String?, String, Double) -> Unit,
) {
  var authorName by remember { mutableStateOf(defaultAuthorName) }
  var caption by remember { mutableStateOf("") }
  var moodTag by remember { mutableStateOf("") }
  var mediaUri by remember { mutableStateOf<String?>(null) }
  var mediaType by remember { mutableStateOf(StatusUpdate.MEDIA_NONE) }
  var cropZoom by remember { mutableFloatStateOf(1.0f) }

  val quickMoods = listOf("Happy", "Coding", "Chilling", "Music", "Travel")

  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val imagePickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        coroutineScope.launch {
          val encoded = encodeImageUriToDataUrl(context, uri, maxDimPx = 640, maxChars = 110_000)
          mediaUri = encoded ?: uri.toString()
          mediaType = StatusUpdate.MEDIA_IMAGE
        }
      }
    }

  val videoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        mediaUri = uri.toString()
        mediaType = StatusUpdate.MEDIA_VIDEO
      }
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, PaleBlueBorder),
      shadowElevation = 14.dp,
      modifier =
        Modifier.fillMaxWidth()
          .padding(16.dp)
          .widthIn(max = 460.dp)
          .testTag("story_creator_dialog"),
    ) {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "Create Blue Story",
            style = MaterialTheme.typography.titleLarge,
            color = DeepPlum,
            fontWeight = FontWeight.Bold,
          )
          IconButton(onClick = onDismiss) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = stringResource(R.string.action_cancel),
            )
          }
        }

        // Gallery photo / video picker buttons (zero-permission PickVisualMedia)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = {
              imagePickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, PaleBlueBorder),
            modifier = Modifier.weight(1f).height(48.dp).testTag("pick_story_photo_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.PhotoLibrary,
              contentDescription = null,
              tint = PrimaryBlue,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Gallery Photo", color = DeepPlum, style = MaterialTheme.typography.labelMedium)
          }
          OutlinedButton(
            onClick = {
              videoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
              )
            },
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, PaleBlueBorder),
            modifier = Modifier.weight(1f).height(48.dp).testTag("pick_story_video_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Videocam,
              contentDescription = null,
              tint = PrimaryBlue,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Gallery Video", color = DeepPlum, style = MaterialTheme.typography.labelMedium)
          }
        }

        // Live preview with Crop / Zoom scaling
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(180.dp)
              .clip(RoundedCornerShape(20.dp))
              .clipToBounds()
              .background(Brush.linearGradient(listOf(RoyalBlue, PrimaryBlue, SkyBlue))),
          contentAlignment = Alignment.Center,
        ) {
          when (mediaType) {
            StatusUpdate.MEDIA_IMAGE if !mediaUri.isNullOrBlank() -> {
              CloudSafeImage(
                model = mediaUri,
                contentDescription = "Story preview",
                contentScale = ContentScale.Crop,
                modifier =
                  Modifier.fillMaxSize().graphicsLayer(
                    scaleX = cropZoom,
                    scaleY = cropZoom,
                  ),
              )
            }
            StatusUpdate.MEDIA_VIDEO -> {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier =
                  Modifier.graphicsLayer(
                    scaleX = cropZoom,
                    scaleY = cropZoom,
                  ),
              ) {
                Icon(
                  imageVector = Icons.Filled.PlayCircleFilled,
                  contentDescription = "Video story selected",
                  tint = Color.White,
                  modifier = Modifier.size(56.dp),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = "Video Ready for Story",
                  color = Color.White,
                  style = MaterialTheme.typography.titleMedium,
                )
              }
            }
            else -> {
              Text(
                text = caption.ifBlank { "Live Blue Story Preview" },
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier =
                  Modifier.padding(20.dp).graphicsLayer(
                    scaleX = cropZoom,
                    scaleY = cropZoom,
                  ),
              )
            }
          }

          if (mediaType != StatusUpdate.MEDIA_NONE) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = Color.Black.copy(alpha = 0.55f),
              modifier =
                Modifier.align(Alignment.TopEnd)
                  .padding(8.dp)
                  .clickable {
                    mediaUri = null
                    mediaType = StatusUpdate.MEDIA_NONE
                  },
            ) {
              Text(
                text = "Clear Media",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }
          }
        }

        // Crop / Zoom slider
        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "Crop / Zoom: ${String.format(Locale.US, "%.1fx", cropZoom)}",
            style = MaterialTheme.typography.labelMedium,
            color = PrimaryBlue,
            fontWeight = FontWeight.SemiBold,
          )
          Slider(
            value = cropZoom,
            onValueChange = { cropZoom = it },
            valueRange = 1.0f..2.5f,
            colors =
              SliderDefaults.colors(
                thumbColor = PrimaryBlue,
                activeTrackColor = PrimaryBlue,
                inactiveTrackColor = PaleBlueBorder,
              ),
            modifier = Modifier.fillMaxWidth().testTag("story_zoom_slider"),
          )
        }

        OutlinedTextField(
          value = authorName,
          onValueChange = { authorName = it.take(50) },
          label = { Text("Author Name") },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().testTag("story_author_input"),
        )

        OutlinedTextField(
          value = caption,
          onValueChange = { caption = it.take(280) },
          label = { Text("Caption") },
          placeholder = { Text(stringResource(R.string.new_status_hint)) },
          maxLines = 3,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().testTag("story_caption_input"),
        )

        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          quickMoods.forEach { mood ->
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = if (moodTag == mood) PrimaryBlue else SoftBlueTint,
              border = BorderStroke(1.dp, if (moodTag == mood) PrimaryBlue else PaleBlueBorder),
              modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable {
                moodTag = if (moodTag == mood) "" else mood
              },
            ) {
              Text(
                text = mood,
                style = MaterialTheme.typography.labelSmall,
                color = if (moodTag == mood) Color.White else DeepPlum,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              )
            }
          }
        }

        Button(
          onClick = {
            if (caption.isNotBlank() || mediaUri != null) {
              val finalCaption = caption.trim().ifEmpty { "Shared a moment" }
              onPost(
                authorName.trim(),
                finalCaption,
                moodTag.takeIf { it.isNotBlank() },
                mediaUri,
                mediaType,
                cropZoom.toDouble(),
              )
              onDismiss()
            }
          },
          enabled = caption.isNotBlank() || mediaUri != null,
          shape = RoundedCornerShape(20.dp),
          colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("post_story_confirm_button"),
        ) {
          Text("Post Story Live", fontWeight = FontWeight.SemiBold)
        }
      }
    }
  }
}

@Composable
fun FullScreenStoryViewer(
  story: StatusUpdate,
  currentUserId: String,
  onClose: () -> Unit,
  onDelete: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onClose)
  val zoom = story.cropZoom.toFloat().coerceIn(1.0f, 2.5f)

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(DarkSurface)
        .testTag("fullscreen_story_viewer")
  ) {
    // Background stage / zoomed media
    Box(
      modifier =
        Modifier.fillMaxSize()
          .clipToBounds()
          .background(Brush.verticalGradient(listOf(RoyalBlue, DarkSurface))),
      contentAlignment = Alignment.Center,
    ) {
      when (story.mediaType) {
        StatusUpdate.MEDIA_IMAGE if !story.mediaUri.isNullOrBlank() -> {
          CloudSafeImage(
            model = story.mediaUri,
            contentDescription = story.caption,
            contentScale = ContentScale.Crop,
            modifier =
              Modifier.fillMaxSize().graphicsLayer(
                scaleX = zoom,
                scaleY = zoom,
              ),
          )
        }
        StatusUpdate.MEDIA_VIDEO -> {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer(scaleX = zoom, scaleY = zoom),
          ) {
            Icon(
              imageVector = Icons.Filled.PlayCircleFilled,
              contentDescription = "Video Story",
              tint = Color.White,
              modifier = Modifier.size(84.dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = "Video Story",
              color = Color.White,
              style = MaterialTheme.typography.titleMedium,
            )
          }
        }
        else -> {
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(Brush.linearGradient(listOf(RoyalBlue, PrimaryBlue, LightBlueAccent)))
          )
        }
      }
    }

    // Top author bar
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .align(Alignment.TopCenter)
          .background(
            Brush.verticalGradient(
              listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
            )
          )
          .statusBarsPadding()
          .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(3.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.85f))
      )
      Spacer(modifier = Modifier.height(12.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        UserAvatar(
          name = story.authorName,
          avatarUrl = story.authorAvatarUrl,
          size = 42.dp,
          borderColor = Color.White,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = story.authorName,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
          )
          Text(
            text = formatChatTimestamp(story.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.8f),
          )
        }
        if (story.userId == currentUserId) {
          IconButton(
            onClick = {
              onDelete(story.id)
              onClose()
            }
          ) {
            Icon(
              imageVector = Icons.Filled.DeleteOutline,
              contentDescription = "Delete story",
              tint = Color.White,
            )
          }
        }
        IconButton(
          onClick = onClose,
          modifier = Modifier.testTag("close_story_viewer_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.cd_back),
            tint = Color.White,
          )
        }
      }
    }

    // Bottom caption + view counter
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .align(Alignment.BottomCenter)
          .background(
            Brush.verticalGradient(
              listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
            )
          )
          .navigationBarsPadding()
          .padding(horizontal = 18.dp, vertical = 22.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = PrimaryBlue.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          if (!story.moodTag.isNullOrBlank()) {
            Text(
              text = "#${story.moodTag}",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White.copy(alpha = 0.85f),
            )
            Spacer(modifier = Modifier.height(2.dp))
          }
          Text(
            text = story.caption,
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White,
            textAlign = TextAlign.Center,
          )
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.testTag("story_view_count"),
      ) {
        Icon(
          imageVector = Icons.Filled.Visibility,
          contentDescription = null,
          tint = Color.White.copy(alpha = 0.9f),
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = "${story.viewCount.coerceAtLeast(1)} views",
          style = MaterialTheme.typography.labelLarge,
          color = Color.White,
        )
      }
    }
  }
}

@Composable
fun CenteredProgress(modifier: Modifier = Modifier) {
  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    CircularProgressIndicator(color = PrimaryBlue)
  }
}

@Composable
fun CenteredError(message: String, modifier: Modifier = Modifier) {
  Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
    Text(
      text = message,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.error,
    )
  }
}
