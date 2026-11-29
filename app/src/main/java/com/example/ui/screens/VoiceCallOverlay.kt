package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.audio.VoiceAudioManager
import com.example.data.model.PublicProfile
import com.example.data.model.VoiceCallSession
import com.example.ui.components.ChatDoodleWallpaper
import com.example.ui.components.UserAvatar
import com.example.ui.theme.OnlineTeal
import kotlinx.coroutines.delay

@Composable
fun VoiceCallOverlay(
  session: VoiceCallSession,
  currentUserId: String,
  isDarkTheme: Boolean = false,
  initialVideoEnabled: Boolean = false,
  connectedElapsedMs: Long = 0L,
  availablePeers: List<PublicProfile> = emptyList(),
  onAccept: (String) -> Unit,
  onDecline: (String) -> Unit,
  onEnd: (String) -> Unit,
  onToggleMute: (VoiceCallSession) -> Unit,
  onToggleSpeaker: (VoiceCallSession) -> Unit,
  onMinimize: () -> Unit = {},
  onToggleTheme: () -> Unit = {},
  onNotify: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val voiceAudio = remember(context) { VoiceAudioManager(context) }

  val isCaller = session.callerUid == currentUserId
  val isIncomingRinging = !isCaller && session.status == VoiceCallSession.STATUS_RINGING
  val isConnected = session.status == VoiceCallSession.STATUS_CONNECTED
  val isMuted = if (isCaller) session.callerMuted else session.calleeMuted

  val peerName = if (isCaller) session.calleeName else session.callerName
  val peerAvatar = if (isCaller) session.calleeAvatarUrl else session.callerAvatarUrl

  var isVideoEnabled by remember(session.id) { mutableStateOf(initialVideoEnabled) }
  var showAddParticipantDialog by remember { mutableStateOf(false) }
  var showMoreMenu by remember { mutableStateOf(false) }
  var showEncryptionInfo by remember { mutableStateOf(false) }
  var invitedParticipantNames by remember(session.id) { mutableStateOf<List<String>>(emptyList()) }

  val audioPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (!granted) {
        onNotify("Microphone permission is off; tap Mute or enable mic in settings.")
      }
    }

  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        isVideoEnabled = true
      } else {
        isVideoEnabled = false
        onNotify("Camera permission is needed to switch to video.")
      }
    }

  LaunchedEffect(session.id) {
    val hasAudio =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    if (!hasAudio) {
      audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
    if (initialVideoEnabled) {
      val hasCamera =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
          PackageManager.PERMISSION_GRANTED
      if (!hasCamera) {
        isVideoEnabled = false
        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
      }
    }
  }

  LaunchedEffect(session.id, session.status) {
    if (session.status == VoiceCallSession.STATUS_RINGING) {
      while (true) {
        voiceAudio.playCallTone(ringing = true)
        delay(2600L)
      }
    } else if (session.status == VoiceCallSession.STATUS_CONNECTED) {
      voiceAudio.playCallTone(ringing = false)
    } else {
      voiceAudio.stopCallTone()
    }
  }

  LaunchedEffect(session.id, session.status, isMuted, session.speakerOn) {
    voiceAudio.configureCallAudio(
      inCall = isConnected,
      isMuted = isMuted,
      isSpeakerOn = session.speakerOn,
    )
  }

  DisposableEffect(session.id) {
    onDispose {
      voiceAudio.release()
    }
  }

  val overlayTextPrimary = if (isDarkTheme) Color(0xFFE9EDEF) else Color(0xFF111B21)
  val overlayTextSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF54656F)
  val topIconBg = if (isDarkTheme) Color(0xFF1F2C34) else Color.White.copy(alpha = 0.88f)
  val dockBg = if (isDarkTheme) Color(0xFF1F2C34) else Color.White.copy(alpha = 0.96f)
  val dockBtnBg = if (isDarkTheme) Color(0xFF2A3942) else Color(0xFFF1F5F9)
  val dockBtnActiveBg = if (isDarkTheme) Color(0xFFE9EDEF) else Color(0xFF111B21)
  val dockBtnIconColor = if (isDarkTheme) Color(0xFFE9EDEF) else Color(0xFF111B21)
  val dockBtnActiveIconColor = if (isDarkTheme) Color(0xFF111B21) else Color.White

  BackHandler(onBack = onMinimize)

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = {},
        )
        .testTag("voice_call_overlay")
  ) {
    // Subtle WhatsApp-style doodle wallpaper in light/dark theme behind the call screen
    ChatDoodleWallpaper(isDarkTheme = isDarkTheme)

    Column(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(horizontal = 16.dp, vertical = 14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      // Top Call Header: Collapse/Minimize, Contact Name + "End-to-end encrypted", Add Participant
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Surface(
          shape = CircleShape,
          color = topIconBg,
          shadowElevation = 2.dp,
          modifier = Modifier.size(44.dp),
        ) {
          IconButton(
            onClick = onMinimize,
            modifier = Modifier.fillMaxSize().testTag("voice_call_minimize_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.KeyboardArrowDown,
              contentDescription = "Minimize call",
              tint = overlayTextPrimary,
              modifier = Modifier.size(26.dp),
            )
          }
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
        ) {
          Text(
            text = peerName,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = overlayTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier =
              Modifier.clip(RoundedCornerShape(10.dp))
                .clickable { showEncryptionInfo = true }
                .padding(horizontal = 6.dp, vertical = 2.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Lock,
              contentDescription = null,
              tint = overlayTextSecondary,
              modifier = Modifier.size(12.dp),
            )
            Text(
              text = "End-to-end encrypted",
              style = MaterialTheme.typography.labelSmall,
              color = overlayTextSecondary,
              fontSize = 11.sp,
            )
          }
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text =
              when {
                isIncomingRinging -> "Incoming call..."
                isConnected -> VoiceAudioManager.formatDuration(connectedElapsedMs)
                else -> "Ringing..."
              },
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isConnected) Color(0xFF00A884) else overlayTextSecondary,
            modifier = Modifier.testTag("voice_call_status_text"),
          )
        }

        Surface(
          shape = CircleShape,
          color = topIconBg,
          shadowElevation = 2.dp,
          modifier = Modifier.size(44.dp),
        ) {
          IconButton(
            onClick = { showAddParticipantDialog = true },
            modifier = Modifier.fillMaxSize().testTag("voice_call_add_participant_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.PersonAddAlt1,
              contentDescription = "Add participant",
              tint = overlayTextPrimary,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }

      // Centered Large Circular Avatar (+ optional invited badges / video indicator)
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Box(
          modifier =
            Modifier.size(168.dp)
              .clip(CircleShape)
              .background(
                if (isConnected) Color(0xFF00A884).copy(alpha = 0.14f)
                else overlayTextSecondary.copy(alpha = 0.12f)
              )
              .border(
                width = 2.dp,
                color =
                  if (isConnected) Color(0xFF00A884).copy(alpha = 0.45f)
                  else overlayTextSecondary.copy(alpha = 0.25f),
                shape = CircleShape,
              ),
          contentAlignment = Alignment.Center,
        ) {
          UserAvatar(
            name = peerName,
            avatarUrl = peerAvatar,
            size = 148.dp,
            showOnlineDot = isConnected,
            borderColor = if (isDarkTheme) Color(0xFF1F2C34) else Color.White,
          )
        }

        if (isVideoEnabled) {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF00A884).copy(alpha = 0.16f),
            border = BorderStroke(1.dp, Color(0xFF00A884).copy(alpha = 0.35f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Videocam,
                contentDescription = null,
                tint = Color(0xFF00A884),
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "Camera preview enabled",
                style = MaterialTheme.typography.labelMedium,
                color = overlayTextPrimary,
                fontWeight = FontWeight.Medium,
              )
            }
          }
        }

        if (invitedParticipantNames.isNotEmpty()) {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = dockBg,
            shadowElevation = 1.dp,
          ) {
            Text(
              text = "Invited: ${invitedParticipantNames.joinToString(", ")}",
              style = MaterialTheme.typography.labelMedium,
              color = overlayTextPrimary,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
          }
        }
      }

      // Bottom Rounded Control Panel matching reference Call Screen layout
      if (isIncomingRinging) {
        Surface(
          shape = RoundedCornerShape(28.dp),
          color = dockBg,
          shadowElevation = 6.dp,
          modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Surface(
                shape = CircleShape,
                color = Color(0xFFE53935),
                shadowElevation = 4.dp,
                modifier = Modifier.size(62.dp),
              ) {
                IconButton(
                  onClick = { onDecline(session.id) },
                  modifier = Modifier.fillMaxSize().testTag("voice_call_decline_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.CallEnd,
                    contentDescription = "Decline",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                "Decline",
                color = overlayTextPrimary,
                style = MaterialTheme.typography.labelMedium,
              )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Surface(
                shape = CircleShape,
                color = OnlineTeal,
                shadowElevation = 4.dp,
                modifier = Modifier.size(62.dp),
              ) {
                IconButton(
                  onClick = { onAccept(session.id) },
                  modifier = Modifier.fillMaxSize().testTag("voice_call_accept_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Call,
                    contentDescription = "Answer",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                "Answer",
                color = overlayTextPrimary,
                style = MaterialTheme.typography.labelMedium,
              )
            }
          }
        }
      } else {
        Surface(
          shape = RoundedCornerShape(28.dp),
          color = dockBg,
          shadowElevation = 8.dp,
          modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            // 1. Speaker
            CallControlCircle(
              icon = if (session.speakerOn) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
              label = "Speaker",
              active = session.speakerOn,
              bgColor = if (session.speakerOn) dockBtnActiveBg else dockBtnBg,
              iconColor = if (session.speakerOn) dockBtnActiveIconColor else dockBtnIconColor,
              labelColor = overlayTextSecondary,
              testTag = "voice_call_speaker_button",
              onClick = { onToggleSpeaker(session) },
            )

            // 2. Video
            CallControlCircle(
              icon = if (isVideoEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
              label = "Video",
              active = isVideoEnabled,
              bgColor = if (isVideoEnabled) dockBtnActiveBg else dockBtnBg,
              iconColor = if (isVideoEnabled) dockBtnActiveIconColor else dockBtnIconColor,
              labelColor = overlayTextSecondary,
              testTag = "voice_call_video_button",
              onClick = {
                if (isVideoEnabled) {
                  isVideoEnabled = false
                } else {
                  val hasCamera =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                      PackageManager.PERMISSION_GRANTED
                  if (hasCamera) {
                    isVideoEnabled = true
                  } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                  }
                }
              },
            )

            // 3. Mute
            CallControlCircle(
              icon = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
              label = "Mute",
              active = isMuted,
              bgColor = if (isMuted) dockBtnActiveBg else dockBtnBg,
              iconColor = if (isMuted) dockBtnActiveIconColor else dockBtnIconColor,
              labelColor = overlayTextSecondary,
              testTag = "voice_call_mute_button",
              onClick = { onToggleMute(session) },
            )

            // 4. More
            Box {
              CallControlCircle(
                icon = Icons.Filled.MoreHoriz,
                label = "More",
                active = false,
                bgColor = dockBtnBg,
                iconColor = dockBtnIconColor,
                labelColor = overlayTextSecondary,
                testTag = "voice_call_more_button",
                onClick = { showMoreMenu = true },
              )
              DropdownMenu(
                expanded = showMoreMenu,
                onDismissRequest = { showMoreMenu = false },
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
                    showMoreMenu = false
                    onToggleTheme()
                  },
                )
                DropdownMenuItem(
                  text = { Text("Encryption details") },
                  leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                  onClick = {
                    showMoreMenu = false
                    showEncryptionInfo = true
                  },
                )
              }
            }

            // 5. Share
            CallControlCircle(
              icon = Icons.Filled.Share,
              label = "Share",
              active = false,
              bgColor = dockBtnBg,
              iconColor = dockBtnIconColor,
              labelColor = overlayTextSecondary,
              testTag = "voice_call_share_button",
              onClick = {
                val shareIntent =
                  Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                      Intent.EXTRA_TEXT,
                      "Join my call with $peerName on Chat Feed!",
                    )
                  }
                context.startActivity(Intent.createChooser(shareIntent, "Share call invite"))
              },
            )

            // 6. Red End Call button
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Surface(
                shape = CircleShape,
                color = Color(0xFFE53935),
                shadowElevation = 4.dp,
                modifier = Modifier.size(48.dp),
              ) {
                IconButton(
                  onClick = { onEnd(session.id) },
                  modifier = Modifier.fillMaxSize().testTag("voice_call_end_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.CallEnd,
                    contentDescription = "End Call",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "End",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = Color(0xFFE53935),
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }
    }
  }

  if (showAddParticipantDialog) {
    val inviteCandidates =
      availablePeers.filter {
        it.userId != currentUserId &&
          it.userId != session.callerUid &&
          it.userId != session.calleeUid &&
          !it.banned
      }
    AlertDialog(
      onDismissRequest = { showAddParticipantDialog = false },
      title = { Text("Add Participant") },
      text = {
        if (inviteCandidates.isEmpty()) {
          Text(
            "No additional contacts available right now. Use Share to invite someone to this call.",
            style = MaterialTheme.typography.bodyMedium,
          )
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().height(220.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(inviteCandidates, key = { it.userId }) { peer ->
              val alreadyInvited = peer.displayName in invitedParticipantNames
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = !alreadyInvited) {
                      invitedParticipantNames = invitedParticipantNames + peer.displayName
                      onNotify("Invited ${peer.displayName} to the call")
                      showAddParticipantDialog = false
                    },
              ) {
                Row(
                  modifier = Modifier.padding(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  UserAvatar(
                    name = peer.displayName,
                    avatarUrl = peer.avatarUrl,
                    size = 38.dp,
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(peer.displayName, fontWeight = FontWeight.SemiBold)
                    Text(
                      "@${peer.username}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(
                    text = if (alreadyInvited) "Invited" else "Invite",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (alreadyInvited) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF00A884),
                  )
                }
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showAddParticipantDialog = false }) {
          Text("Close")
        }
      },
    )
  }

  if (showEncryptionInfo) {
    AlertDialog(
      onDismissRequest = { showEncryptionInfo = false },
      title = { Text("End-to-End Encrypted") },
      text = {
        Text(
          "Your call audio and signaling with $peerName are secured with end-to-end call verification between participants.",
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        TextButton(onClick = { showEncryptionInfo = false }) {
          Text("OK")
        }
      },
    )
  }
}

@Composable
private fun CallControlCircle(
  icon: ImageVector,
  label: String,
  active: Boolean,
  bgColor: Color,
  iconColor: Color,
  labelColor: Color,
  testTag: String,
  onClick: () -> Unit,
) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Surface(
      shape = CircleShape,
      color = bgColor,
      modifier = Modifier.size(48.dp),
    ) {
      IconButton(
        onClick = onClick,
        modifier = Modifier.fillMaxSize().testTag(testTag),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint = iconColor,
          modifier = Modifier.size(22.dp),
        )
      }
    }
    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      fontSize = 10.sp,
      color = if (active) iconColor else labelColor,
      maxLines = 1,
    )
  }
}
