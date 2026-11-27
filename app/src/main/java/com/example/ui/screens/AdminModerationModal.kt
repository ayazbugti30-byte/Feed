package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AdminConfig
import com.example.data.model.ChatRoom
import com.example.data.model.ModerationReport
import com.example.data.model.PublicProfile
import com.example.ui.components.ActiveStatusChip
import com.example.ui.components.BannedStatusChip
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBlueTickBadge
import com.example.ui.components.formatChatTimestamp
import com.example.ui.theme.DeepPlum
import com.example.ui.theme.InputFill
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.OnlineTeal
import com.example.ui.theme.PaleBlueBorder
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SoftBlueTint
import com.example.ui.viewmodel.UiState

@Composable
fun AdminModerationModal(
  currentUserId: String,
  currentUserEmail: String?,
  reportsState: UiState<List<ModerationReport>>,
  profiles: List<PublicProfile>,
  chatRooms: List<ChatRoom>,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onIgnoreReport: (String) -> Unit,
  onBanUser: (targetUserId: String, reportId: String?) -> Unit,
  onRecoverUser: (targetUserId: String, reportId: String?) -> Unit,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    val isSoleAdmin = AdminConfig.isAdminEmail(currentUserEmail)
    val profilesById = remember(profiles) { profiles.associateBy { it.userId } }
    val reports = (reportsState as? UiState.Success)?.data.orEmpty()
    val pendingCount = reports.count { it.status == ModerationReport.STATUS_PENDING }
    val nonSelfUsers = remember(profiles, currentUserId) {
      profiles.filter { it.userId != currentUserId }
    }
    val bannedUsersCount = nonSelfUsers.count { it.banned }

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var searchFilter by remember { mutableStateOf("") }

    Surface(
      shape = RoundedCornerShape(24.dp),
      color = Color.White,
      shadowElevation = 16.dp,
      modifier =
        Modifier.fillMaxWidth(0.95f)
          .fillMaxHeight(0.90f)
          .widthIn(max = 680.dp)
          .testTag("admin_moderation_modal"),
    ) {
      if (!isSoleAdmin) {
        Column(
          modifier = Modifier.fillMaxSize().padding(28.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.Block,
            contentDescription = null,
            tint = Color(0xFFDC2626),
            modifier = Modifier.size(48.dp),
          )
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = "Admin Access Restricted",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = DeepPlum,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Only ${AdminConfig.ADMIN_EMAIL} can open Admin Moderation Alerts.",
            style = MaterialTheme.typography.bodyMedium,
            color = MutedSlate,
          )
          Spacer(modifier = Modifier.height(18.dp))
          Button(onClick = onDismiss) { Text("Close") }
        }
        return@Surface
      }

      Column(modifier = Modifier.fillMaxSize()) {
        // Spacious Gradient Header
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .background(Brush.horizontalGradient(listOf(DeepPlum, RoyalBlue, PrimaryBlue)))
              .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f),
            ) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.16f),
                modifier = Modifier.size(44.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Filled.AdminPanelSettings,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column {
                Text(
                  text = "Admin Moderation Alerts",
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                )
                Text(
                  text = "Sole Admin: ${AdminConfig.ADMIN_EMAIL}",
                  style = MaterialTheme.typography.labelMedium,
                  color = Color.White.copy(alpha = 0.88f),
                )
              }
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("close_admin_moderation_modal"),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Close",
                tint = Color.White,
              )
            }
          }
        }

        // Summary Stats Row
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(Color(0xFFF8FAFF))
              .padding(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          ModerationStatPill(
            label = "Pending Alerts",
            value = pendingCount.toString(),
            containerColor = if (pendingCount > 0) Color(0xFFFEF3C7) else SoftBlueTint,
            contentColor = if (pendingCount > 0) Color(0xFF92400E) else DeepPlum,
            modifier = Modifier.weight(1f),
          )
          ModerationStatPill(
            label = "Banned Users",
            value = bannedUsersCount.toString(),
            containerColor = if (bannedUsersCount > 0) Color(0xFFFEE2E2) else Color(0xFFF1F5F9),
            contentColor = if (bannedUsersCount > 0) Color(0xFFB91C1C) else Color(0xFF334155),
            modifier = Modifier.weight(1f),
          )
          ModerationStatPill(
            label = "Total Users",
            value = nonSelfUsers.size.toString(),
            containerColor = SoftBlueTint,
            contentColor = PrimaryBlue,
            modifier = Modifier.weight(1f),
          )
        }

        // Tab Switcher + Filter Input
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            AdminModalTabButton(
              text = "Report Alerts (${reports.size})",
              selected = selectedTabIndex == 0,
              onClick = { selectedTabIndex = 0 },
              modifier = Modifier.weight(1f).testTag("admin_tab_reports"),
            )
            AdminModalTabButton(
              text = "Users & Chats (${nonSelfUsers.size + chatRooms.size})",
              selected = selectedTabIndex == 1,
              onClick = { selectedTabIndex = 1 },
              modifier = Modifier.weight(1f).testTag("admin_tab_users"),
            )
          }

          OutlinedTextField(
            value = searchFilter,
            onValueChange = { searchFilter = it.take(60) },
            placeholder = {
              Text(
                text = "Filter by name, @username, user ID, or reason...",
                color = Color(0xFF64748B),
              )
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color(0xFF0F172A),
                unfocusedTextColor = Color(0xFF0F172A),
                focusedContainerColor = InputFill,
                unfocusedContainerColor = InputFill,
                focusedBorderColor = PrimaryBlue,
                unfocusedBorderColor = PaleBlueBorder,
              ),
            modifier = Modifier.fillMaxWidth(),
          )
        }

        HorizontalDivider(color = Color(0xFFE2E8F0))

        // Main Scrollable Area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          if (selectedTabIndex == 0) {
            when (reportsState) {
              is UiState.Loading -> {
                CircularProgressIndicator(
                  color = PrimaryBlue,
                  modifier = Modifier.align(Alignment.Center),
                )
              }
              is UiState.Error -> {
                Text(
                  text = reportsState.message,
                  color = MaterialTheme.colorScheme.error,
                  modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
              }
              is UiState.Success -> {
                val filteredReports =
                  reports.filter { report ->
                    searchFilter.isBlank() ||
                      report.targetDisplayName.contains(searchFilter, ignoreCase = true) ||
                      (report.targetUsername?.contains(searchFilter, ignoreCase = true) == true) ||
                      report.targetUserId.contains(searchFilter, ignoreCase = true) ||
                      report.reason.contains(searchFilter, ignoreCase = true) ||
                      report.reporterName.contains(searchFilter, ignoreCase = true)
                  }
                val filteredStatusUsers =
                  nonSelfUsers.filter { profile ->
                    searchFilter.isBlank() ||
                      profile.displayName.contains(searchFilter, ignoreCase = true) ||
                      profile.username.contains(searchFilter, ignoreCase = true) ||
                      profile.userId.contains(searchFilter, ignoreCase = true)
                  }

                LazyColumn(
                  contentPadding = PaddingValues(16.dp),
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                  modifier = Modifier.fillMaxSize().testTag("admin_reports_list"),
                ) {
                  if (filteredReports.isEmpty()) {
                    item(key = "no_reports_banner") {
                      Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                      ) {
                        Icon(
                          imageVector = Icons.Filled.CheckCircle,
                          contentDescription = null,
                          tint = OnlineTeal,
                          modifier = Modifier.size(40.dp),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                          text = "No moderation reports",
                          style = MaterialTheme.typography.titleMedium,
                          fontWeight = FontWeight.SemiBold,
                          color = DeepPlum,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                          text =
                            "When any user submits a report, alerts trigger here exclusively for ${AdminConfig.ADMIN_EMAIL}.",
                          style = MaterialTheme.typography.bodySmall,
                          color = MutedSlate,
                        )
                      }
                    }
                  } else {
                    items(filteredReports, key = { it.id }) { report ->
                      val targetProfile = profilesById[report.targetUserId]
                      val isTargetBanned = targetProfile?.banned == true
                      val isTargetVerified =
                        AdminConfig.hasExclusiveBlueTick(
                          verified = targetProfile?.verified == true,
                          username = targetProfile?.username ?: report.targetUsername,
                        )
                      val isTargetSelf = report.targetUserId == currentUserId

                      ReportModerationCard(
                        report = report,
                        isTargetBanned = isTargetBanned,
                        isTargetVerified = isTargetVerified,
                        isTargetSelf = isTargetSelf,
                        isBusy = isBusy,
                        onIgnore = { onIgnoreReport(report.id) },
                        onBan = { onBanUser(report.targetUserId, report.id) },
                        onRecover = { onRecoverUser(report.targetUserId, report.id) },
                      )
                    }
                  }

                  item(key = "section_live_user_statuses") {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                      text = "User Statuses — Active / Banned (${filteredStatusUsers.size})",
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.Bold,
                      color = DeepPlum,
                    )
                  }
                  if (filteredStatusUsers.isEmpty()) {
                    item(key = "no_status_users") {
                      Text(
                        text = "No other registered users yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate,
                      )
                    }
                  } else {
                    items(filteredStatusUsers, key = { "status_user_${it.userId}" }) { user ->
                      AdminUserEntryCard(
                        profile = user,
                        isBusy = isBusy,
                        onBan = { onBanUser(user.userId, null) },
                        onRecover = { onRecoverUser(user.userId, null) },
                      )
                    }
                  }
                }
              }
            }
          } else {
            val filteredUsers =
              nonSelfUsers.filter { profile ->
                searchFilter.isBlank() ||
                  profile.displayName.contains(searchFilter, ignoreCase = true) ||
                  profile.username.contains(searchFilter, ignoreCase = true) ||
                  profile.userId.contains(searchFilter, ignoreCase = true)
              }
            val filteredRooms =
              chatRooms.filter { room ->
                searchFilter.isBlank() ||
                  room.title.contains(searchFilter, ignoreCase = true) ||
                  room.id.contains(searchFilter, ignoreCase = true)
              }

            LazyColumn(
              contentPadding = PaddingValues(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.fillMaxSize().testTag("admin_users_chats_list"),
            ) {
              item(key = "section_users") {
                Text(
                  text = "Registered Users (${filteredUsers.size})",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = DeepPlum,
                )
              }
              if (filteredUsers.isEmpty()) {
                item(key = "no_users") {
                  Text(
                    text = "No matching users found.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSlate,
                  )
                }
              } else {
                items(filteredUsers, key = { "user_${it.userId}" }) { user ->
                  AdminUserEntryCard(
                    profile = user,
                    isBusy = isBusy,
                    onBan = { onBanUser(user.userId, null) },
                    onRecover = { onRecoverUser(user.userId, null) },
                  )
                }
              }

              item(key = "section_chats") {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = "Chats & Rooms (${filteredRooms.size})",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = DeepPlum,
                )
              }
              items(filteredRooms, key = { "room_${it.id}" }) { room ->
                val targetUid =
                  when (room.type) {
                    ChatRoom.TYPE_DIRECT -> room.memberUids.firstOrNull { it != currentUserId }
                    ChatRoom.TYPE_GROUP -> room.createdBy.takeIf { it != currentUserId }
                    else -> null
                  }
                val peerProfile = targetUid?.let { profilesById[it] }
                val roomTitle = peerProfile?.displayName ?: room.title
                val isRoomBanned = peerProfile?.banned == true

                AdminChatRoomEntryCard(
                  room = room,
                  displayTitle = roomTitle,
                  avatarUrl = peerProfile?.avatarUrl ?: room.avatarUrl,
                  targetUserId = targetUid,
                  isBanned = isRoomBanned,
                  isBusy = isBusy,
                  onBan = { uid -> onBanUser(uid, null) },
                  onRecover = { uid -> onRecoverUser(uid, null) },
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ModerationStatPill(
  label: String,
  value: String,
  containerColor: Color,
  contentColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = containerColor,
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = contentColor,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = contentColor.copy(alpha = 0.88f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun AdminModalTabButton(
  text: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = if (selected) PrimaryBlue else SoftBlueTint,
    modifier = modifier.height(44.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick),
  ) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
      Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = if (selected) Color.White else DeepPlum,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun ReportModerationCard(
  report: ModerationReport,
  isTargetBanned: Boolean,
  isTargetVerified: Boolean,
  isTargetSelf: Boolean,
  isBusy: Boolean,
  onIgnore: () -> Unit,
  onBan: () -> Unit,
  onRecover: () -> Unit,
) {
  val statusColors =
    when (report.status) {
      ModerationReport.STATUS_BANNED -> Color(0xFFFEE2E2) to Color(0xFFB91C1C)
      ModerationReport.STATUS_RECOVERED -> Color(0xFFCCFBF1) to Color(0xFF0F766E)
      ModerationReport.STATUS_IGNORED -> Color(0xFFF1F5F9) to Color(0xFF475569)
      else -> Color(0xFFFEF3C7) to Color(0xFF92400E)
    }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = Color(0xFFFAFBFD),
    border = BorderStroke(1.dp, if (isTargetBanned) Color(0xFFFCA5A5) else PaleBlueBorder),
    modifier = Modifier.fillMaxWidth().testTag("report_card_${report.id}"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          Text(
            text = report.targetDisplayName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (isTargetVerified) {
            VerifiedBlueTickBadge()
          }
          if (isTargetBanned) {
            BannedStatusChip()
          } else {
            ActiveStatusChip()
          }
        }
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = statusColors.first,
        ) {
          Text(
            text = report.status,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = statusColors.second,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      Text(
        text =
          buildString {
            if (!report.targetUsername.isNullOrBlank()) {
              append("@${report.targetUsername} • ")
            }
            append("ID: ${report.targetUserId}")
          },
        style = MaterialTheme.typography.labelMedium,
        color = MutedSlate,
      )

      Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "Reason: ${report.reason}",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF0F172A),
          )
          Text(
            text =
              "Reported by ${report.reporterName}${
                report.reporterUsername?.let { " (@$it)" }.orEmpty()
              } • ${formatChatTimestamp(report.createdAt)}",
            style = MaterialTheme.typography.labelSmall,
            color = MutedSlate,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onIgnore,
          enabled = !isBusy && report.status != ModerationReport.STATUS_IGNORED,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
          modifier = Modifier.weight(1f).height(44.dp).testTag("ignore_report_${report.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.DoNotDisturbOn,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text("Ignore", style = MaterialTheme.typography.labelMedium)
        }

        Button(
          onClick = onBan,
          enabled = !isBusy && !isTargetBanned && !isTargetSelf,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
          modifier = Modifier.weight(1f).height(44.dp).testTag("ban_report_${report.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.Block,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text("Ban", style = MaterialTheme.typography.labelMedium)
        }

        Button(
          onClick = onRecover,
          enabled = !isBusy && isTargetBanned,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = OnlineTeal),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
          modifier = Modifier.weight(1f).height(44.dp).testTag("recover_report_${report.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.Restore,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text("Recover", style = MaterialTheme.typography.labelMedium)
        }
      }
    }
  }
}

@Composable
private fun AdminUserEntryCard(
  profile: PublicProfile,
  isBusy: Boolean,
  onBan: () -> Unit,
  onRecover: () -> Unit,
) {
  val isVerified =
    AdminConfig.hasExclusiveBlueTick(verified = profile.verified, username = profile.username)
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFFFAFBFD),
    border = BorderStroke(1.dp, if (profile.banned) Color(0xFFFCA5A5) else PaleBlueBorder),
    modifier = Modifier.fillMaxWidth().testTag("admin_user_card_${profile.userId}"),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      UserAvatar(
        name = profile.displayName,
        avatarUrl = profile.avatarUrl,
        size = 46.dp,
        showOnlineDot = profile.online && !profile.banned,
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = profile.displayName,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (isVerified) {
            VerifiedBlueTickBadge()
          }
          if (profile.banned) {
            BannedStatusChip()
          } else {
            ActiveStatusChip()
          }
        }
        Text(
          text = "@${profile.username} • ID: ${profile.userId}",
          style = MaterialTheme.typography.labelSmall,
          color = MutedSlate,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      if (profile.banned) {
        Button(
          onClick = onRecover,
          enabled = !isBusy,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = OnlineTeal),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          modifier = Modifier.height(40.dp).testTag("recover_user_${profile.userId}"),
        ) {
          Text("Recover", style = MaterialTheme.typography.labelMedium)
        }
      } else {
        Button(
          onClick = onBan,
          enabled = !isBusy,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          modifier = Modifier.height(40.dp).testTag("ban_user_${profile.userId}"),
        ) {
          Text("Ban", style = MaterialTheme.typography.labelMedium)
        }
      }
    }
  }
}

@Composable
private fun AdminChatRoomEntryCard(
  room: ChatRoom,
  displayTitle: String,
  avatarUrl: String?,
  targetUserId: String?,
  isBanned: Boolean,
  isBusy: Boolean,
  onBan: (String) -> Unit,
  onRecover: (String) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFFFAFBFD),
    border = BorderStroke(1.dp, if (isBanned) Color(0xFFFCA5A5) else PaleBlueBorder),
    modifier = Modifier.fillMaxWidth().testTag("admin_room_card_${room.id}"),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      UserAvatar(
        name = displayTitle,
        avatarUrl = avatarUrl,
        size = 44.dp,
        isGroup = room.type != ChatRoom.TYPE_DIRECT,
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = displayTitle,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (isBanned) {
            BannedStatusChip()
          } else {
            ActiveStatusChip()
          }
        }
        Text(
          text = "${room.type} • ${room.memberUids.size} members • ${room.id}",
          style = MaterialTheme.typography.labelSmall,
          color = MutedSlate,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (targetUserId != null) {
        Spacer(modifier = Modifier.width(8.dp))
        if (isBanned) {
          Button(
            onClick = { onRecover(targetUserId) },
            enabled = !isBusy,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = OnlineTeal),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier.height(40.dp),
          ) {
            Text("Recover", style = MaterialTheme.typography.labelMedium)
          }
        } else {
          Button(
            onClick = { onBan(targetUserId) },
            enabled = !isBusy,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier = Modifier.height(40.dp),
          ) {
            Text("Ban", style = MaterialTheme.typography.labelMedium)
          }
        }
      }
    }
  }
}

@Composable
fun ReportModerationDialog(
  targetDisplayName: String,
  targetUsername: String?,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onSubmit: (String) -> Unit,
) {
  var reason by remember { mutableStateOf("") }
  val quickReasons =
    listOf(
      "Spam or scam",
      "Harassment or abuse",
      "Impersonation",
      "Inappropriate content",
    )

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = Color.White,
    icon = {
      Icon(
        imageVector = Icons.Filled.Flag,
        contentDescription = null,
        tint = Color(0xFFDC2626),
      )
    },
    title = {
      Text(
        text = "Report $targetDisplayName",
        color = DeepPlum,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text =
            "Send a private moderation alert to ${AdminConfig.ADMIN_EMAIL}${
              targetUsername?.let { " regarding @$it" }.orEmpty()
            }. Regular users will never see this report.",
          style = MaterialTheme.typography.bodySmall,
          color = MutedSlate,
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          quickReasons.forEach { preset ->
            val selected = reason.equals(preset, ignoreCase = true)
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = if (selected) PrimaryBlue else SoftBlueTint,
              modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable { reason = preset },
            ) {
              Text(
                text = preset,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) Color.White else DeepPlum,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              )
            }
          }
        }
        OutlinedTextField(
          value = reason,
          onValueChange = { reason = it.take(400) },
          placeholder = {
            Text("Describe what happened...", color = Color(0xFF64748B))
          },
          maxLines = 3,
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = Color(0xFF0F172A),
              unfocusedTextColor = Color(0xFF0F172A),
              focusedContainerColor = Color(0xFFF8FAFC),
              unfocusedContainerColor = Color(0xFFF8FAFC),
              focusedBorderColor = PrimaryBlue,
              unfocusedBorderColor = PaleBlueBorder,
            ),
          modifier = Modifier.fillMaxWidth().testTag("report_reason_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSubmit(reason.trim()) },
        enabled = !isBusy && reason.trim().isNotEmpty(),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
        modifier = Modifier.testTag("submit_report_button"),
      ) {
        Text("Submit Report")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
fun CompactAlertActionDialog(
  report: ModerationReport,
  isTargetBanned: Boolean,
  isTargetSelf: Boolean,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onIgnore: () -> Unit,
  onBan: () -> Unit,
  onRecover: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = Color.White,
    modifier = Modifier.testTag("compact_alert_action_dialog"),
    icon = {
      Icon(
        imageVector = Icons.Filled.AdminPanelSettings,
        contentDescription = null,
        tint = PrimaryBlue,
        modifier = Modifier.size(28.dp),
      )
    },
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = report.targetDisplayName,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = DeepPlum,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (isTargetBanned) BannedStatusChip() else ActiveStatusChip()
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text =
            buildString {
              if (!report.targetUsername.isNullOrBlank()) {
                append("@${report.targetUsername} • ")
              }
              append("Status: ${report.status}")
            },
          style = MaterialTheme.typography.labelMedium,
          color = MutedSlate,
        )
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = Color(0xFFF8FAFC),
          border = BorderStroke(1.dp, PaleBlueBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "Reason: ${report.reason}",
              style = MaterialTheme.typography.bodyMedium,
              color = Color(0xFF0F172A),
            )
            Text(
              text =
                "From ${report.reporterName}${
                  report.reporterUsername?.let { " (@$it)" }.orEmpty()
                } • ${formatChatTimestamp(report.createdAt)}",
              style = MaterialTheme.typography.labelSmall,
              color = MutedSlate,
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              onIgnore()
              onDismiss()
            },
            enabled = !isBusy && report.status != ModerationReport.STATUS_IGNORED,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            modifier = Modifier.weight(1f).height(44.dp).testTag("compact_alert_ignore_button"),
          ) {
            Text("Ignore", style = MaterialTheme.typography.labelMedium)
          }
          Button(
            onClick = {
              onBan()
              onDismiss()
            },
            enabled = !isBusy && !isTargetBanned && !isTargetSelf,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            modifier = Modifier.weight(1f).height(44.dp).testTag("compact_alert_ban_button"),
          ) {
            Text("Ban", style = MaterialTheme.typography.labelMedium)
          }
          Button(
            onClick = {
              onRecover()
              onDismiss()
            },
            enabled = !isBusy && isTargetBanned,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = OnlineTeal),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            modifier = Modifier.weight(1f).height(44.dp).testTag("compact_alert_recover_button"),
          ) {
            Text("Recover", style = MaterialTheme.typography.labelMedium)
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}

@Composable
fun AdminAlertsChatScreen(
  currentUserId: String,
  currentUserEmail: String?,
  reportsState: UiState<List<ModerationReport>>,
  profilesById: Map<String, PublicProfile>,
  isBusy: Boolean,
  onBack: () -> Unit,
  onOpenFullModerationModal: () -> Unit,
  onIgnoreReport: (String) -> Unit,
  onBanUser: (targetUserId: String, reportId: String?) -> Unit,
  onRecoverUser: (targetUserId: String, reportId: String?) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  var selectedAlert by remember { mutableStateOf<ModerationReport?>(null) }
  val isSoleAdmin = AdminConfig.isAdminEmail(currentUserEmail)

  Column(
    modifier = modifier.fillMaxSize().background(Color(0xFFF1F5FE)).testTag("admin_alerts_chat_screen")
  ) {
    // Chat-style Admin Moderation Alerts header
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .background(Brush.horizontalGradient(listOf(DeepPlum, RoyalBlue, PrimaryBlue)))
          .statusBarsPadding()
          .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.testTag("admin_alerts_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            tint = Color.White,
          )
        }
        Surface(
          shape = CircleShape,
          color = Color.White.copy(alpha = 0.18f),
          modifier = Modifier.size(42.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Filled.NotificationsActive,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(22.dp),
            )
          }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Admin Moderation Alerts",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "Exclusive alerts for ${AdminConfig.ADMIN_EMAIL}",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        TextButton(
          onClick = onOpenFullModerationModal,
          modifier = Modifier.testTag("open_full_moderation_modal_button"),
        ) {
          Text("Manage All", color = Color.White, fontWeight = FontWeight.SemiBold)
        }
      }
    }

    if (!isSoleAdmin) {
      Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(
          text = "Only ${AdminConfig.ADMIN_EMAIL} can view moderation alert messages.",
          style = MaterialTheme.typography.bodyMedium,
          color = MutedSlate,
          modifier = Modifier.padding(24.dp),
        )
      }
      return
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      when (reportsState) {
        is UiState.Loading -> {
          CircularProgressIndicator(
            color = PrimaryBlue,
            modifier = Modifier.align(Alignment.Center),
          )
        }
        is UiState.Error -> {
          Text(
            text = reportsState.message,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.align(Alignment.Center).padding(24.dp),
          )
        }
        is UiState.Success -> {
          val reports = reportsState.data
          if (reports.isEmpty()) {
            Column(
              modifier = Modifier.fillMaxSize().padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = OnlineTeal,
                modifier = Modifier.size(52.dp),
              )
              Spacer(modifier = Modifier.height(10.dp))
              Text(
                text = "No Moderation Alerts Yet",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = DeepPlum,
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text =
                  "Incoming user & chat reports will arrive here as alert messages. Tap any alert to Ignore, Ban, or Recover.",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSlate,
              )
            }
          } else {
            LazyColumn(
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            ) {
              items(reports, key = { it.id }) { report ->
                val targetProfile = profilesById[report.targetUserId]
                val isTargetBanned = targetProfile?.banned == true

                Surface(
                  shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp),
                  color = Color.White,
                  border =
                    BorderStroke(
                      1.dp,
                      if (isTargetBanned) Color(0xFFFCA5A5) else PaleBlueBorder,
                    ),
                  shadowElevation = 2.dp,
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp))
                      .clickable { selectedAlert = report }
                      .testTag("alert_message_${report.id}"),
                ) {
                  Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.Flag,
                          contentDescription = null,
                          tint = Color(0xFFDC2626),
                          modifier = Modifier.size(16.dp),
                        )
                        Text(
                          text = "Report: ${report.targetDisplayName}",
                          style = MaterialTheme.typography.titleSmall,
                          fontWeight = FontWeight.Bold,
                          color = DeepPlum,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                          modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isTargetBanned) BannedStatusChip() else ActiveStatusChip()
                      }
                      Text(
                        text = report.status,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue,
                      )
                    }

                    Text(
                      text =
                        "${report.reporterName}${
                          report.reporterUsername?.let { " (@$it)" }.orEmpty()
                        } reported ${
                          report.targetUsername?.let { "@$it" } ?: report.targetDisplayName
                        }: \"${report.reason}\"",
                      style = MaterialTheme.typography.bodyMedium,
                      color = Color(0xFF0F172A),
                    )

                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Text(
                        text = formatChatTimestamp(report.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate,
                      )
                      Text(
                        text = "Tap for Ignore / Ban / Recover",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = PrimaryBlue,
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

  selectedAlert?.let { alert ->
    val liveAlert =
      (reportsState as? UiState.Success)?.data?.firstOrNull { it.id == alert.id } ?: alert
    val isTargetBanned = profilesById[liveAlert.targetUserId]?.banned == true
    val isTargetSelf = liveAlert.targetUserId == currentUserId

    CompactAlertActionDialog(
      report = liveAlert,
      isTargetBanned = isTargetBanned,
      isTargetSelf = isTargetSelf,
      isBusy = isBusy,
      onDismiss = { selectedAlert = null },
      onIgnore = { onIgnoreReport(liveAlert.id) },
      onBan = { onBanUser(liveAlert.targetUserId, liveAlert.id) },
      onRecover = { onRecoverUser(liveAlert.targetUserId, liveAlert.id) },
    )
  }
}
