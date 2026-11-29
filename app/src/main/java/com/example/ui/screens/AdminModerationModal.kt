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
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AdminConfig
import com.example.data.model.BannedUserRecord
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
  bannedUsers: List<BannedUserRecord> = emptyList(),
  initialReport: ModerationReport? = null,
  onBanByIdOrHandle: (query: String, reason: String?) -> Unit = { _, _ -> },
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    if (!AdminConfig.isAdminEmail(currentUserEmail)) {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.White,
        shadowElevation = 16.dp,
        modifier = Modifier.fillMaxWidth(0.9f).widthIn(max = 420.dp),
      ) {
        Column(
          modifier = Modifier.padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Shield,
            contentDescription = null,
            tint = Color(0xFFDC2626),
            modifier = Modifier.size(40.dp),
          )
          Text(
            text = "Admin Access Restricted",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = DeepPlum,
          )
          Text(
            text = "Only the authorized admin account can access moderation alerts and ban controls.",
            style = MaterialTheme.typography.bodySmall,
            color = MutedSlate,
            textAlign = TextAlign.Center,
          )
          Button(onClick = onDismiss) {
            Text("Close")
          }
        }
      }
      return@Dialog
    }

    val profilesById = remember(profiles) { profiles.associateBy { it.userId } }
    val reports = (reportsState as? UiState.Success)?.data.orEmpty()
    val pendingCount = reports.count { it.status == ModerationReport.STATUS_PENDING }
    val nonSelfUsers = remember(profiles, currentUserId) {
      profiles.filter { it.userId != currentUserId }
    }
    val recentAccounts =
      remember(nonSelfUsers) {
        nonSelfUsers.sortedByDescending {
          (it.createdAt ?: it.updatedAt ?: it.lastSeenAt)?.toDate()?.time ?: 0L
        }
      }
    val bannedIdsSet =
      remember(nonSelfUsers, bannedUsers) {
        (nonSelfUsers.filter { it.banned }.map { it.userId } + bannedUsers.map { it.userId })
          .toSet()
      }
    val mergedBannedEntries =
      remember(nonSelfUsers, bannedUsers, profilesById) {
        val byId = LinkedHashMap<String, BannedUserRecord>()
        bannedUsers.forEach { rec ->
          val uid = rec.userId.ifBlank { rec.id }
          if (uid.isNotBlank() && uid != currentUserId) {
            val profile = profilesById[uid]
            byId[uid] =
              rec.copy(
                userId = uid,
                displayName = profile?.displayName ?: rec.displayName.ifBlank { "Account ${uid.take(8)}" },
                username = profile?.username ?: rec.username,
              )
          }
        }
        nonSelfUsers
          .filter { it.banned && !byId.containsKey(it.userId) }
          .forEach { prof ->
            byId[prof.userId] =
              BannedUserRecord(
                id = prof.userId,
                userId = prof.userId,
                displayName = prof.displayName,
                username = prof.username,
                reason = "Account suspended",
                bannedAt = prof.updatedAt,
                updatedAt = prof.updatedAt,
              )
          }
        byId.values.toList()
      }

    var selectedTabIndex by remember(initialReport?.id) {
      mutableIntStateOf(if (initialReport != null) 1 else 0)
    }
    var searchFilter by remember { mutableStateOf("") }
    var directBanTargetInput by remember { mutableStateOf("") }
    var directBanReasonInput by remember { mutableStateOf("") }

    Surface(
      shape = RoundedCornerShape(28.dp),
      color = Color.White,
      shadowElevation = 20.dp,
      modifier =
        Modifier.fillMaxWidth(0.96f)
          .fillMaxHeight(0.93f)
          .widthIn(max = 560.dp)
          .testTag("admin_moderation_modal"),
    ) {

      Column(modifier = Modifier.fillMaxSize()) {
        // Mobile-style Top Header with drag indicator & LIVE badge
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .background(Brush.horizontalGradient(listOf(DeepPlum, RoyalBlue, PrimaryBlue)))
              .padding(start = 18.dp, end = 12.dp, top = 10.dp, bottom = 16.dp)
        ) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Box(
              modifier =
                Modifier.width(42.dp)
                  .height(4.dp)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.45f))
            )
            Spacer(modifier = Modifier.height(10.dp))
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
                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Text(
                      text = "Admin Control Panel",
                      style = MaterialTheme.typography.titleLarge,
                      fontWeight = FontWeight.Bold,
                      color = Color.White,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = Color(0xFF10B981),
                    ) {
                      Text(
                        text = "LIVE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                      )
                    }
                  }
                  Text(
                    text = "${AdminConfig.ADMIN_IDENTIFIER} • ${currentUserEmail ?: AdminConfig.ADMIN_EMAIL}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
        }

        // Summary Stats Row (New Accounts, Banned IDs, Alerts, Users)
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(Color(0xFFF8FAFF))
              .padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ModerationStatPill(
            label = "New Accounts",
            value = recentAccounts.size.toString(),
            containerColor = SoftBlueTint,
            contentColor = PrimaryBlue,
            modifier = Modifier.weight(1f),
          )
          ModerationStatPill(
            label = "Banned IDs",
            value = mergedBannedEntries.size.toString(),
            containerColor = if (mergedBannedEntries.isNotEmpty()) Color(0xFFFEE2E2) else Color(0xFFF1F5F9),
            contentColor = if (mergedBannedEntries.isNotEmpty()) Color(0xFFB91C1C) else Color(0xFF334155),
            modifier = Modifier.weight(1f),
          )
          ModerationStatPill(
            label = "Pending",
            value = pendingCount.toString(),
            containerColor = if (pendingCount > 0) Color(0xFFFEF3C7) else SoftBlueTint,
            contentColor = if (pendingCount > 0) Color(0xFF92400E) else DeepPlum,
            modifier = Modifier.weight(1f),
          )
          ModerationStatPill(
            label = "Users",
            value = nonSelfUsers.size.toString(),
            containerColor = Color(0xFFE0F2FE),
            contentColor = Color(0xFF0369A1),
            modifier = Modifier.weight(1f),
          )
        }

        // 3-Tab Switcher + Filter Input
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            AdminModalTabButton(
              text = "Live Feed",
              selected = selectedTabIndex == 0,
              onClick = { selectedTabIndex = 0 },
              modifier = Modifier.weight(1f).testTag("admin_tab_live_feed"),
            )
            AdminModalTabButton(
              text = "Reports (${reports.size})",
              selected = selectedTabIndex == 1,
              onClick = { selectedTabIndex = 1 },
              modifier = Modifier.weight(1f).testTag("admin_tab_reports"),
            )
            AdminModalTabButton(
              text = "Users (${nonSelfUsers.size})",
              selected = selectedTabIndex == 2,
              onClick = { selectedTabIndex = 2 },
              modifier = Modifier.weight(1f).testTag("admin_tab_users"),
            )
          }

          OutlinedTextField(
            value = searchFilter,
            onValueChange = { searchFilter = it.take(60) },
            placeholder = {
              Text(
                text = "Search live feed by name, @username, user ID, or reason...",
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
          when (selectedTabIndex) {
            0 -> {
              val filteredNewAccounts =
                recentAccounts.filter { profile ->
                  searchFilter.isBlank() ||
                    profile.displayName.contains(searchFilter, ignoreCase = true) ||
                    profile.username.contains(searchFilter, ignoreCase = true) ||
                    profile.userId.contains(searchFilter, ignoreCase = true)
                }
              val filteredBanned =
                mergedBannedEntries.filter { rec ->
                  searchFilter.isBlank() ||
                    rec.displayName.contains(searchFilter, ignoreCase = true) ||
                    (rec.username?.contains(searchFilter, ignoreCase = true) == true) ||
                    rec.userId.contains(searchFilter, ignoreCase = true) ||
                    (rec.reason?.contains(searchFilter, ignoreCase = true) == true)
                }

              LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().testTag("admin_live_feed_list"),
              ) {
                item(key = "strict_ban_by_id_box") {
                  Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFFFFF5F5),
                    border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Column(
                      modifier = Modifier.padding(14.dp),
                      verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.Shield,
                          contentDescription = null,
                          tint = Color(0xFFDC2626),
                          modifier = Modifier.size(18.dp),
                        )
                        Text(
                          text = "Strict ID Ban Enforcement",
                          style = MaterialTheme.typography.titleSmall,
                          fontWeight = FontWeight.Bold,
                          color = Color(0xFF991B1B),
                        )
                      }
                      OutlinedTextField(
                        value = directBanTargetInput,
                        onValueChange = { directBanTargetInput = it.take(128) },
                        placeholder = {
                          Text("Enter User ID or @username", color = Color(0xFF64748B))
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors =
                          OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color(0xFF0F172A),
                            unfocusedTextColor = Color(0xFF0F172A),
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = Color(0xFFDC2626),
                            unfocusedBorderColor = Color(0xFFFCA5A5),
                          ),
                        modifier = Modifier.fillMaxWidth().testTag("admin_direct_ban_input"),
                      )
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        OutlinedTextField(
                          value = directBanReasonInput,
                          onValueChange = { directBanReasonInput = it.take(160) },
                          placeholder = {
                            Text("Reason (optional)", color = Color(0xFF64748B))
                          },
                          singleLine = true,
                          shape = RoundedCornerShape(12.dp),
                          colors =
                            OutlinedTextFieldDefaults.colors(
                              focusedTextColor = Color(0xFF0F172A),
                              unfocusedTextColor = Color(0xFF0F172A),
                              focusedContainerColor = Color.White,
                              unfocusedContainerColor = Color.White,
                              focusedBorderColor = PrimaryBlue,
                              unfocusedBorderColor = PaleBlueBorder,
                            ),
                          modifier = Modifier.weight(1f),
                        )
                        Button(
                          onClick = {
                            val target = directBanTargetInput.trim()
                            if (target.isNotEmpty()) {
                              onBanByIdOrHandle(
                                target,
                                directBanReasonInput.trim().takeIf { it.isNotEmpty() },
                              )
                              directBanTargetInput = ""
                              directBanReasonInput = ""
                            }
                          },
                          enabled = !isBusy && directBanTargetInput.trim().isNotEmpty(),
                          shape = RoundedCornerShape(12.dp),
                          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                          modifier = Modifier.height(50.dp).testTag("admin_direct_ban_button"),
                        ) {
                          Text("Ban ID", fontWeight = FontWeight.Bold)
                        }
                      }
                    }
                  }
                }

                item(key = "live_new_accounts_header") {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = null,
                        tint = PrimaryBlue,
                        modifier = Modifier.size(18.dp),
                      )
                      Text(
                        text = "Newly Created Accounts (Live)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = DeepPlum,
                      )
                    }
                    Text(
                      text = "${filteredNewAccounts.size} live",
                      style = MaterialTheme.typography.labelMedium,
                      color = PrimaryBlue,
                      fontWeight = FontWeight.SemiBold,
                    )
                  }
                }

                if (filteredNewAccounts.isEmpty()) {
                  item(key = "no_live_accounts") {
                    Text(
                      text = "No newly created accounts matching filter yet.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MutedSlate,
                    )
                  }
                } else {
                  items(filteredNewAccounts, key = { "new_acct_${it.userId}" }) { user ->
                    val isStrictlyBanned = user.banned || user.userId in bannedIdsSet
                    AdminLiveAccountFeedCard(
                      profile = user,
                      isStrictlyBanned = isStrictlyBanned,
                      isBusy = isBusy,
                      onBan = { onBanUser(user.userId, null) },
                      onRecover = { onRecoverUser(user.userId, null) },
                    )
                  }
                }

                item(key = "live_banned_ids_header") {
                  Spacer(modifier = Modifier.height(4.dp))
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.Block,
                        contentDescription = null,
                        tint = Color(0xFFDC2626),
                        modifier = Modifier.size(18.dp),
                      )
                      Text(
                        text = "Banned IDs Feed (Live)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF991B1B),
                      )
                    }
                    Text(
                      text = "${filteredBanned.size} locked",
                      style = MaterialTheme.typography.labelMedium,
                      color = Color(0xFFDC2626),
                      fontWeight = FontWeight.SemiBold,
                    )
                  }
                }

                if (filteredBanned.isEmpty()) {
                  item(key = "no_banned_ids") {
                    Surface(
                      shape = RoundedCornerShape(14.dp),
                      color = Color(0xFFF8FAFC),
                      border = BorderStroke(1.dp, PaleBlueBorder),
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Text(
                        text = "No accounts are currently strictly ID-banned.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate,
                        modifier = Modifier.padding(14.dp),
                      )
                    }
                  }
                } else {
                  items(filteredBanned, key = { "banned_rec_${it.userId}" }) { rec ->
                    val linkedProfile = profilesById[rec.userId]
                    AdminBannedIdCard(
                      record = rec,
                      avatarUrl = linkedProfile?.avatarUrl,
                      isBusy = isBusy,
                      onRecover = { onRecoverUser(rec.userId, null) },
                    )
                  }
                }
              }
            }
            1 -> {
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
                  val orderedReports =
                    if (initialReport != null) {
                      val focused = filteredReports.firstOrNull { it.id == initialReport.id }
                      if (focused != null) listOf(focused) + filteredReports.filterNot { it.id == focused.id }
                      else filteredReports
                    } else {
                      filteredReports
                    }

                  LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize().testTag("admin_reports_list"),
                  ) {
                    if (orderedReports.isEmpty()) {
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
                            text = "Submitted user & chat reports appear here in real time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate,
                          )
                        }
                      }
                    } else {
                      items(orderedReports, key = { it.id }) { report ->
                        val targetProfile = profilesById[report.targetUserId]
                        val isTargetBanned =
                          targetProfile?.banned == true || report.targetUserId in bannedIdsSet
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
                  }
                }
              }
            }
            else -> {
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
                contentPadding = PaddingValues(14.dp),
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
                    val isStrictlyBanned = user.banned || user.userId in bannedIdsSet
                    AdminUserEntryCard(
                      profile = user.copy(banned = isStrictlyBanned),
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
                  val isRoomBanned =
                    peerProfile?.banned == true || (targetUid != null && targetUid in bannedIdsSet)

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
            "Send a private moderation alert${
              targetUsername?.let { " regarding @$it" }.orEmpty()
            }. The admin team will review this report.",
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
  if (!isSoleAdmin) {
    Box(
      modifier = modifier.fillMaxSize().background(Color(0xFFF1F5FE)),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(24.dp),
      ) {
        Text(
          text = "Admin Access Restricted",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = DeepPlum,
        )
        Button(onClick = onBack) { Text("Back") }
      }
    }
    return
  }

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
            text = "Real-time safety and moderation alerts",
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
    AdminModerationModal(
      currentUserId = currentUserId,
      currentUserEmail = currentUserEmail,
      reportsState = reportsState,
      profiles = profilesById.values.toList(),
      chatRooms = emptyList(),
      isBusy = isBusy,
      initialReport = liveAlert,
      onDismiss = { selectedAlert = null },
      onIgnoreReport = onIgnoreReport,
      onBanUser = onBanUser,
      onRecoverUser = onRecoverUser,
    )
  }
}

@Composable
private fun AdminLiveAccountFeedCard(
  profile: PublicProfile,
  isStrictlyBanned: Boolean,
  isBusy: Boolean,
  onBan: () -> Unit,
  onRecover: () -> Unit,
) {
  val isVerified =
    AdminConfig.hasExclusiveBlueTick(verified = profile.verified, username = profile.username)
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = if (isStrictlyBanned) Color(0xFFFFF5F5) else Color(0xFFFAFBFD),
    border = BorderStroke(1.dp, if (isStrictlyBanned) Color(0xFFFCA5A5) else PaleBlueBorder),
    modifier = Modifier.fillMaxWidth().testTag("live_account_card_${profile.userId}"),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      UserAvatar(
        name = profile.displayName,
        avatarUrl = profile.avatarUrl,
        size = 46.dp,
        showOnlineDot = profile.online && !isStrictlyBanned,
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
            modifier = Modifier.weight(1f, fill = false),
          )
          if (isVerified) VerifiedBlueTickBadge()
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color(0xFFDBEAFE),
          ) {
            Text(
              text = "NEW",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF1D4ED8),
              modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
            )
          }
          if (isStrictlyBanned) BannedStatusChip() else ActiveStatusChip()
        }
        Text(
          text = "@${profile.username} • Joined ${formatChatTimestamp(profile.createdAt ?: profile.updatedAt)}",
          style = MaterialTheme.typography.labelSmall,
          color = MutedSlate,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "ID: ${profile.userId}",
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFF64748B),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      if (isStrictlyBanned) {
        Button(
          onClick = onRecover,
          enabled = !isBusy,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = OnlineTeal),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          modifier = Modifier.height(40.dp).testTag("live_recover_user_${profile.userId}"),
        ) {
          Text("Recover", style = MaterialTheme.typography.labelMedium)
        }
      } else {
        Button(
          onClick = onBan,
          enabled = !isBusy,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          modifier = Modifier.height(40.dp).testTag("live_ban_user_${profile.userId}"),
        ) {
          Text("Ban ID", style = MaterialTheme.typography.labelMedium)
        }
      }
    }
  }
}

@Composable
private fun AdminBannedIdCard(
  record: BannedUserRecord,
  avatarUrl: String?,
  isBusy: Boolean,
  onRecover: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFFFFF5F5),
    border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
    modifier = Modifier.fillMaxWidth().testTag("live_banned_card_${record.userId}"),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      UserAvatar(
        name = record.displayName.ifBlank { "Banned" },
        avatarUrl = avatarUrl,
        size = 44.dp,
        showOnlineDot = false,
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = record.displayName.ifBlank { "Suspended Account" },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF991B1B),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          BannedStatusChip()
        }
        Text(
          text =
            buildString {
              if (!record.username.isNullOrBlank()) append("@${record.username} • ")
              append("ID: ${record.userId}")
            },
          style = MaterialTheme.typography.labelSmall,
          color = MutedSlate,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (!record.reason.isNullOrBlank()) {
          Text(
            text = "Reason: ${record.reason} • ${formatChatTimestamp(record.bannedAt ?: record.updatedAt)}",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFB91C1C),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Spacer(modifier = Modifier.width(8.dp))
      Button(
        onClick = onRecover,
        enabled = !isBusy,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = OnlineTeal),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier.height(40.dp).testTag("banned_feed_recover_${record.userId}"),
      ) {
        Text("Recover", style = MaterialTheme.typography.labelMedium)
      }
    }
  }
}

@Composable
fun BannedAccountLockScreen(
  userId: String,
  displayName: String?,
  username: String?,
  reason: String?,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(enabled = true) {}
  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Brush.verticalGradient(listOf(Color(0xFF7F1D1D), Color(0xFF991B1B), DeepPlum)))
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(24.dp)
        .testTag("banned_account_lock_screen"),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(26.dp),
      color = Color.White,
      shadowElevation = 18.dp,
      modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
    ) {
      Column(
        modifier = Modifier.padding(26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = Color(0xFFFEE2E2),
          modifier = Modifier.size(68.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Filled.Block,
              contentDescription = "Account strictly banned",
              tint = Color(0xFFDC2626),
              modifier = Modifier.size(36.dp),
            )
          }
        }
        Text(
          text = "Account ID Strictly Banned",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = Color(0xFF991B1B),
          textAlign = TextAlign.Center,
        )
        Text(
          text =
            "Access to Chat Feed is blocked for this account ID and cannot be reopened while suspended.",
          style = MaterialTheme.typography.bodyMedium,
          color = Color(0xFF334155),
          textAlign = TextAlign.Center,
        )
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = Color(0xFFFFF5F5),
          border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            if (!displayName.isNullOrBlank() || !username.isNullOrBlank()) {
              Text(
                text =
                  listOfNotNull(
                      displayName?.takeIf { it.isNotBlank() },
                      username?.takeIf { it.isNotBlank() }?.let { "@$it" },
                    )
                    .joinToString(" • "),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A),
              )
            }
            Text(
              text = "Locked ID: $userId",
              style = MaterialTheme.typography.labelMedium,
              color = Color(0xFF475569),
            )
            Text(
              text = "Reason: ${reason?.takeIf { it.isNotBlank() } ?: "Suspended by moderation policy"}",
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFFB91C1C),
            )
          }
        }
        Button(
          onClick = onSignOut,
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("banned_lock_sign_out_button"),
        ) {
          Text("Sign Out", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
