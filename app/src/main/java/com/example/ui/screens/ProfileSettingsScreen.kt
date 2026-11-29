package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdminConfig
import com.example.data.model.PublicProfile
import com.example.data.model.UserPrivate
import com.example.ui.components.CloudSafeImage
import com.example.ui.components.UserAvatar
import com.example.ui.components.bannerPresetGradientColors
import com.example.ui.components.encodeImageUriToDataUrl
import com.example.ui.theme.DeepPlum
import com.example.ui.theme.OnlineTeal
import com.example.ui.theme.PaleBlueBorder
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SoftBlueTint
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.launch

private enum class QuickEditMode {
  BANNER,
  AVATAR,
  BIO,
  USERNAME,
  DOB,
  PIN,
}

@Composable
fun ProfileSettingsScreen(
  myProfile: PublicProfile?,
  privateSettingsState: UiState<UserPrivate?>,
  fallbackName: String,
  isExclusiveVerified: Boolean = false,
  isAdmin: Boolean = false,
  pendingModerationCount: Int = 0,
  hasActiveStory: Boolean = false,
  onOpenActiveStory: () -> Unit = {},
  isDarkTheme: Boolean = false,
  onToggleTheme: () -> Unit = {},
  onOpenAdminModeration: () -> Unit = {},
  onBack: () -> Unit,
  onSaveProfile: (String, String, String, String?, String?, String?) -> Unit,
  onSaveBanner: (String) -> Unit,
  onSaveDob: (String) -> Unit,
  onUpdateSecuritySettings: (Boolean, Boolean, Boolean, String?, String?) -> Unit,
  onLockNow: () -> Unit,
  onAccountLogin: (String, String) -> Unit = { _, _ -> },
  onChangeAccountPassword: (String?, String) -> Unit = { _, _ -> },
  onSignOut: () -> Unit,
  onShowFeedback: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val settings = (privateSettingsState as? UiState.Success)?.data

  val displayName = myProfile?.displayName?.takeIf { it.isNotBlank() } ?: fallbackName
  val username = myProfile?.username?.takeIf { it.isNotBlank() } ?: "chatfeed_user"
  val bio = myProfile?.bio?.takeIf { it.isNotBlank() } ?: "Hey there! Using Chat Feed."
  val dob = myProfile?.dateOfBirth?.takeIf { it.isNotBlank() } ?: "Not set"
  val bannerUrl = myProfile?.bannerUrl

  var showFullEditDialog by remember { mutableStateOf(false) }
  var showAccountLoginDialog by remember { mutableStateOf(false) }
  var showChangePasswordDialog by remember { mutableStateOf(false) }
  var showSetupPinDialog by remember { mutableStateOf(false) }
  var quickEditMode by remember { mutableStateOf<QuickEditMode?>(null) }
  var pendingBannerPreview by remember(bannerUrl) { mutableStateOf<String?>(null) }
  val displayedBannerUrl = pendingBannerPreview ?: bannerUrl

  val bannerPhotoLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        coroutineScope.launch {
          val encoded =
            encodeImageUriToDataUrl(context, uri, maxDimPx = 760, maxChars = 110_000)
          if (encoded != null) {
            pendingBannerPreview = encoded
            onSaveBanner(encoded)
          } else {
            onShowFeedback("Could not read selected banner image. Please try another photo.")
          }
        }
      }
    }

  val avatarPhotoLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        coroutineScope.launch {
          val encoded =
            encodeImageUriToDataUrl(context, uri, maxDimPx = 480, maxChars = 110_000)
          if (encoded != null) {
            onSaveProfile(
              displayName,
              username,
              bio,
              encoded,
              myProfile?.bannerUrl,
              myProfile?.dateOfBirth,
            )
          } else {
            onShowFeedback("Could not read selected profile photo. Please try another image.")
          }
        }
      }
    }

  val fingerprintEnabled = settings?.fingerprintLockEnabled == true
  val passkeyEnabled = settings?.passkeyEnabled == true
  val appLockEnabled = settings?.appLockEnabled == true
  val currentPin = settings?.appLockPin

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
  ) {
    // Sticky top header matching Profile - Chat Feed design
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shadowElevation = 3.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("profile_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = "Profile",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = { showFullEditDialog = true }) {
            Icon(
              imageVector = Icons.Filled.Search,
              contentDescription = "Edit profile details",
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }

    Column(
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(bottom = 96.dp),
    ) {
      // Slimmer Banner section matching Second Reference Layout
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 14.dp)
            .padding(top = 12.dp)
            .height(114.dp)
            .shadow(4.dp, RoundedCornerShape(16.dp), spotColor = PrimaryBlue.copy(alpha = 0.16f))
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1D4ED8), SkyBlue)))
            .clickable { quickEditMode = QuickEditMode.BANNER }
            .testTag("profile_banner_box"),
      ) {
        if (!displayedBannerUrl.isNullOrBlank()) {
          CloudSafeImage(
            model = displayedBannerUrl,
            contentDescription = "Profile banner",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }

        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color(0xFF0F172A).copy(alpha = 0.74f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
          modifier =
            Modifier.align(Alignment.BottomEnd)
              .padding(10.dp)
              .clip(RoundedCornerShape(10.dp))
              .clickable { quickEditMode = QuickEditMode.BANNER }
              .testTag("change_banner_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.PhotoLibrary,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = "Change Banner",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
              fontWeight = FontWeight.Medium,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Second Reference Layout: larger circular photo on left + straight & cleanly aligned Name, @username, Online beside it
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(modifier = Modifier.size(104.dp)) {
          UserAvatar(
            name = displayName,
            avatarUrl = myProfile?.avatarUrl,
            size = 104.dp,
            hasActiveStory = hasActiveStory,
            borderColor = Color.White,
            modifier =
              Modifier.clip(CircleShape)
                .clickable(enabled = hasActiveStory) { onOpenActiveStory() },
          )
          Box(
            modifier =
              Modifier.align(Alignment.BottomEnd)
                .size(30.dp)
                .clip(CircleShape)
                .background(PrimaryBlue)
                .border(2.5.dp, Color.White, CircleShape)
                .clickable { quickEditMode = QuickEditMode.AVATAR }
                .testTag("change_avatar_badge"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.CameraAlt,
              contentDescription = "Change Photo",
              tint = Color.White,
              modifier = Modifier.size(15.dp),
            )
          }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = displayName,
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (isExclusiveVerified) {
              Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = "Verified account",
                tint = PrimaryBlue,
                modifier = Modifier.size(20.dp).testTag("profile_exclusive_blue_tick"),
              )
            }
          }

          Text(
            text = "@$username",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )

          Spacer(modifier = Modifier.height(2.dp))

          // Bright Blue Online Status Pill (or BANNED pill if suspended)
          if (myProfile?.banned == true) {
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = Color(0xFFFEE2E2),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(9.dp)
                      .clip(CircleShape)
                      .background(Color(0xFFDC2626))
                )
                Text(
                  text = "BANNED",
                  style = MaterialTheme.typography.labelMedium,
                  color = Color(0xFFB91C1C),
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          } else {
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = Color(0xFFDBEAFE),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(9.dp)
                      .clip(CircleShape)
                      .background(PrimaryBlue)
                )
                Text(
                  text = "Online",
                  style = MaterialTheme.typography.labelMedium,
                  color = Color(0xFF1D4ED8),
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      if (isAdmin) {
        ProfileSectionCard {
          ProfileActionRow(
            icon = Icons.Filled.AdminPanelSettings,
            title = "Admin Moderation Alerts",
            subtitle =
              if (pendingModerationCount > 0) {
                "$pendingModerationCount pending report alert(s) • Tap to manage"
              } else {
                "View reports, ignore alerts, ban or recover users"
              },
            onClick = onOpenAdminModeration,
            testTag = "profile_admin_moderation_row",
          )
        }
        Spacer(modifier = Modifier.height(14.dp))
      }

      // Card 1: Edit Profile, Bio, Username, Date of Birth
      ProfileSectionCard {
        ProfileActionRow(
          icon = Icons.Filled.Person,
          title = "Edit Profile",
          subtitle = "Change your name, photo and bio",
          onClick = { showFullEditDialog = true },
          testTag = "open_edit_profile_button",
        )
        HorizontalDivider(color = Color(0xFFF1F5F9))
        ProfileActionRow(
          icon = Icons.Filled.Edit,
          title = "Bio",
          subtitle = bio,
          onClick = { quickEditMode = QuickEditMode.BIO },
          testTag = "edit_bio_row",
        )
        HorizontalDivider(color = Color(0xFFF1F5F9))
        ProfileActionRow(
          icon = Icons.Filled.AlternateEmail,
          title = "Username",
          subtitle = "@$username",
          onClick = { quickEditMode = QuickEditMode.USERNAME },
          testTag = "edit_username_row",
        )
        HorizontalDivider(color = Color(0xFFF1F5F9))
        ProfileActionRow(
          icon = Icons.Filled.Cake,
          title = "Date of Birth",
          subtitle = dob,
          onClick = { quickEditMode = QuickEditMode.DOB },
          testTag = "edit_dob_row",
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Card 2: Chat Theme, App Lock Password, Fingerprint Lock, Passkey, App Lock
      ProfileSectionCard {
        ProfileToggleRow(
          icon = Icons.Filled.Shield,
          title = "Black Theme",
          subtitle = if (isDarkTheme) "Black theme active in chat & feed" else "White theme active in chat & feed",
          checked = isDarkTheme,
          testTag = "toggle_dark_theme",
          onCheckedChange = { onToggleTheme() },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ProfileActionRow(
          icon = Icons.Filled.Person,
          title = "Account Login",
          subtitle = "Log into another username account or restore credentials",
          onClick = { showAccountLoginDialog = true },
          testTag = "profile_account_login_row",
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ProfileActionRow(
          icon = Icons.Filled.Key,
          title = "Account Password Change",
          subtitle = "Change or set your account login password",
          onClick = { showChangePasswordDialog = true },
          testTag = "profile_change_password_row",
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ProfileToggleRow(
          icon = Icons.Filled.Fingerprint,
          title = "Fingerprint Lock",
          subtitle = "Enable quick fingerprint unlock option",
          checked = fingerprintEnabled,
          testTag = "toggle_fingerprint",
          onCheckedChange = { checked ->
            onUpdateSecuritySettings(
              checked,
              passkeyEnabled,
              appLockEnabled,
              currentPin,
              if (checked) "Fingerprint Lock enabled" else "Fingerprint Lock disabled",
            )
          },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ProfileToggleRow(
          icon = Icons.Filled.Shield,
          title = "Passkey",
          subtitle = "Fast passkey sign-in & verification",
          checked = passkeyEnabled,
          testTag = "toggle_passkey",
          onCheckedChange = { checked ->
            onUpdateSecuritySettings(
              fingerprintEnabled,
              checked,
              appLockEnabled,
              currentPin,
              if (checked) "Passkey verification enabled" else "Passkey verification disabled",
            )
          },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ProfileToggleRow(
          icon = Icons.Filled.Lock,
          title = "App Lock",
          subtitle = if (appLockEnabled) "App locked on open with PIN" else "Enable PIN to protect app on open",
          checked = appLockEnabled,
          testTag = "toggle_applock",
          onCheckedChange = { checked ->
            if (checked && currentPin.isNullOrBlank()) {
              showSetupPinDialog = true
            } else {
              onUpdateSecuritySettings(
                fingerprintEnabled,
                passkeyEnabled,
                checked,
                currentPin,
                if (checked) "App Lock enabled" else "App Lock disabled",
              )
            }
          },
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Card 3: Google Account info (permission rows removed per request)
      val userEmail = settings?.email
      if (!userEmail.isNullOrBlank()) {
        ProfileSectionCard {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column {
              Text(
                text = "Google Account",
                style = MaterialTheme.typography.titleSmall,
                color = DeepPlum,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = userEmail,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF475569),
              )
              if (isAdmin) {
                Text(
                  text = "${AdminConfig.ADMIN_IDENTIFIER} • Authorized Moderator",
                  style = MaterialTheme.typography.labelSmall,
                  color = PrimaryBlue,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
            Icon(
              imageVector = Icons.Filled.CheckCircle,
              contentDescription = "Connected",
              tint = OnlineTeal,
              modifier = Modifier.size(20.dp),
            )
          }
        }

        Spacer(modifier = Modifier.height(14.dp))
      }

      // Blue Logout button matching HTML prototype
      OutlinedButton(
        onClick = onSignOut,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, Color(0xFF93C5FD)),
        colors =
          ButtonDefaults.outlinedButtonColors(
            containerColor = SoftBlueTint,
            contentColor = Color(0xFF1D4ED8),
          ),
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 14.dp)
            .height(50.dp)
            .testTag("profile_sign_out_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.Logout,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Logout", fontWeight = FontWeight.Bold)
      }
    }
  }

  if (showFullEditDialog) {
    EditProfileDialog(
      profile = myProfile,
      fallbackName = fallbackName,
      onShowFeedback = onShowFeedback,
      onDismiss = { showFullEditDialog = false },
      onSave = { name, handle, bioText, avatar, banner, birthDate ->
        if (!banner.isNullOrBlank()) {
          pendingBannerPreview = banner
        }
        onSaveProfile(name, handle, bioText, avatar, banner, birthDate)
      },
    )
  }

  quickEditMode?.let { mode ->
    QuickProfileEditDialog(
      mode = mode,
      initialBio = bio,
      initialUsername = username,
      initialDob = myProfile?.dateOfBirth.orEmpty(),
      initialBannerUrl = displayedBannerUrl.orEmpty(),
      initialPin = currentPin.orEmpty(),
      onPickBannerPhoto = {
        quickEditMode = null
        bannerPhotoLauncher.launch(
          PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
      },
      onPickAvatarPhoto = {
        quickEditMode = null
        avatarPhotoLauncher.launch(
          PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
      },
      onDismiss = { quickEditMode = null },
      onSaveText = { value ->
        when (mode) {
          QuickEditMode.BANNER -> {
            pendingBannerPreview = value
            onSaveBanner(value)
          }
          QuickEditMode.AVATAR ->
            onSaveProfile(displayName, username, bio, value, bannerUrl, myProfile?.dateOfBirth)
          QuickEditMode.BIO ->
            onSaveProfile(displayName, username, value, myProfile?.avatarUrl, bannerUrl, myProfile?.dateOfBirth)
          QuickEditMode.USERNAME ->
            onSaveProfile(displayName, value, bio, myProfile?.avatarUrl, bannerUrl, myProfile?.dateOfBirth)
          QuickEditMode.DOB -> onSaveDob(value)
          QuickEditMode.PIN ->
            onUpdateSecuritySettings(
              fingerprintEnabled,
              passkeyEnabled,
              appLockEnabled,
              value,
              "App Lock Password updated",
            )
        }
        quickEditMode = null
      },
    )
  }

  if (showAccountLoginDialog) {
    AccountLoginDialog(
      onDismiss = { showAccountLoginDialog = false },
      onLogin = onAccountLogin,
    )
  }

  if (showChangePasswordDialog) {
    AccountPasswordChangeDialog(
      onDismiss = { showChangePasswordDialog = false },
      onChangePassword = onChangeAccountPassword,
    )
  }

  if (showSetupPinDialog) {
    SetupPinDialog(
      onDismiss = { showSetupPinDialog = false },
      onSavePin = { pin ->
        onUpdateSecuritySettings(
          fingerprintEnabled,
          passkeyEnabled,
          true,
          pin,
          "App Lock enabled with PIN",
        )
      },
    )
  }
}

@Composable
private fun ProfileSectionCard(
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
    shadowElevation = 2.dp,
    modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp),
  ) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
      content()
    }
  }
}

@Composable
private fun ProfileActionRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  testTag: String,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .testTag(testTag)
        .padding(horizontal = 16.dp, vertical = 13.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        Modifier.size(38.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = title,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
    }
    Spacer(modifier = Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Icon(
      imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(20.dp),
    )
  }
}

@Composable
private fun ProfileToggleRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable { onCheckedChange(!checked) }
        .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        Modifier.size(38.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = title,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
    }
    Spacer(modifier = Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = Color.White,
          checkedTrackColor = PrimaryBlue,
        ),
      modifier = Modifier.testTag(testTag),
    )
  }
}



@Composable
private fun QuickProfileEditDialog(
  mode: QuickEditMode,
  initialBio: String,
  initialUsername: String,
  initialDob: String,
  initialBannerUrl: String,
  initialPin: String,
  onPickBannerPhoto: () -> Unit,
  onPickAvatarPhoto: () -> Unit,
  onDismiss: () -> Unit,
  onSaveText: (String) -> Unit,
) {
  val initialValue =
    when (mode) {
      QuickEditMode.BIO -> initialBio
      QuickEditMode.USERNAME -> initialUsername
      QuickEditMode.DOB -> initialDob
      QuickEditMode.BANNER ->
        if (initialBannerUrl.startsWith("data:image", ignoreCase = true) ||
          initialBannerUrl.startsWith("preset:", ignoreCase = true)
        ) {
          ""
        } else {
          initialBannerUrl
        }
      QuickEditMode.AVATAR -> ""
      QuickEditMode.PIN -> initialPin
    }
  var input by remember(mode) { mutableStateOf(initialValue) }
  var selectedBannerPreset by remember(mode) {
    mutableStateOf(
      if (mode == QuickEditMode.BANNER && initialBannerUrl.startsWith("preset:banner_")) {
        initialBannerUrl
      } else {
        null
      }
    )
  }
  var showPassword by remember(mode) { mutableStateOf(false) }

  val title =
    when (mode) {
      QuickEditMode.BANNER -> "Change Banner"
      QuickEditMode.AVATAR -> "Change Profile Photo"
      QuickEditMode.BIO -> "Update Bio"
      QuickEditMode.USERNAME -> "Update Username"
      QuickEditMode.DOB -> "Update Date of Birth"
      QuickEditMode.PIN -> "Update App Lock Password"
    }

  val hint =
    when (mode) {
      QuickEditMode.BANNER -> "Paste banner image URL or choose preset/gallery"
      QuickEditMode.AVATAR -> "Paste photo URL or pick from gallery"
      QuickEditMode.BIO -> "Write something about yourself..."
      QuickEditMode.USERNAME -> "Enter username (without spaces)"
      QuickEditMode.DOB -> "YYYY-MM-DD (e.g. 1995-08-08)"
      QuickEditMode.PIN -> "Enter 4 to 32 character password"
    }

  val isValid =
    when (mode) {
      QuickEditMode.PIN -> input.trim().length in 4..32
      QuickEditMode.BANNER -> input.trim().isNotEmpty() || selectedBannerPreset != null
      else -> input.trim().isNotEmpty()
    }

  val bannerPresets =
    listOf(
      "preset:banner_royal" to "Royal",
      "preset:banner_ocean" to "Ocean",
      "preset:banner_sunset" to "Sunset",
      "preset:banner_midnight" to "Night",
    )

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = Color.White,
    title = { Text(title, color = DeepPlum, fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (mode == QuickEditMode.BANNER || mode == QuickEditMode.AVATAR) {
          OutlinedButton(
            onClick = {
              if (mode == QuickEditMode.BANNER) onPickBannerPhoto() else onPickAvatarPhoto()
            },
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, PaleBlueBorder),
            modifier =
              Modifier.fillMaxWidth()
                .height(46.dp)
                .testTag(
                  if (mode == QuickEditMode.BANNER) "pick_banner_gallery_button"
                  else "pick_avatar_gallery_button"
                ),
          ) {
            Icon(
              imageVector = Icons.Filled.PhotoLibrary,
              contentDescription = null,
              tint = PrimaryBlue,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Choose Photo from Gallery", color = DeepPlum)
          }
        }
        if (mode == QuickEditMode.BANNER) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            bannerPresets.forEach { (token, label) ->
              val colors = bannerPresetGradientColors(token) ?: listOf(RoyalBlue, SkyBlue)
              val isSelected = selectedBannerPreset == token
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier =
                  Modifier.weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                      selectedBannerPreset = token
                      input = ""
                    }
                    .testTag("banner_preset_$label"),
              ) {
                Box(
                  modifier =
                    Modifier.fillMaxWidth()
                      .height(34.dp)
                      .clip(RoundedCornerShape(10.dp))
                      .background(Brush.linearGradient(colors))
                      .border(
                        width = if (isSelected) 2.5.dp else 1.dp,
                        color = if (isSelected) Color(0xFF0F172A) else Color.White.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(10.dp),
                      )
                )
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelSmall,
                  color = if (isSelected) PrimaryBlue else Color(0xFF475569),
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                )
              }
            }
          }
        }
        OutlinedTextField(
          value = input,
          onValueChange = {
            val max =
              when (mode) {
                QuickEditMode.BANNER,
                QuickEditMode.AVATAR -> 500
                QuickEditMode.PIN -> 32
                else -> 160
              }
            input = it.take(max)
            if (mode == QuickEditMode.BANNER && it.isNotBlank()) {
              selectedBannerPreset = null
            }
          },
          placeholder = { Text(hint, color = Color(0xFF64748B)) },
          singleLine = mode != QuickEditMode.BIO,
          maxLines = if (mode == QuickEditMode.BIO) 3 else 1,
          trailingIcon =
            if (mode == QuickEditMode.PIN) {
              {
                IconButton(
                  onClick = { showPassword = !showPassword },
                  modifier = Modifier.testTag("quick_edit_password_visibility_toggle"),
                ) {
                  Icon(
                    imageVector =
                      if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription =
                      if (showPassword) "Hide Password" else "Show Password",
                    tint = Color(0xFF475569),
                  )
                }
              }
            } else null,
          visualTransformation =
            if (mode == QuickEditMode.PIN && !showPassword) PasswordVisualTransformation()
            else VisualTransformation.None,
          keyboardOptions =
            if (mode == QuickEditMode.PIN) KeyboardOptions(keyboardType = KeyboardType.Password)
            else KeyboardOptions.Default,
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = Color(0xFF0F172A),
              unfocusedTextColor = Color(0xFF0F172A),
              cursorColor = PrimaryBlue,
              focusedContainerColor = Color(0xFFF8FAFC),
              unfocusedContainerColor = Color(0xFFF8FAFC),
              focusedBorderColor = PrimaryBlue,
              unfocusedBorderColor = PaleBlueBorder,
            ),
          modifier = Modifier.fillMaxWidth().testTag("quick_edit_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val resolved =
            if (mode == QuickEditMode.BANNER) {
              input.trim().ifEmpty { selectedBannerPreset.orEmpty() }
            } else {
              input.trim()
            }
          if (resolved.isNotEmpty()) {
            onSaveText(resolved)
          }
        },
        enabled = isValid,
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
        modifier = Modifier.testTag("quick_edit_save_button"),
      ) {
        Text("Save & Sync")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
fun EditProfileDialog(
  profile: PublicProfile?,
  fallbackName: String,
  onShowFeedback: (String) -> Unit = {},
  onDismiss: () -> Unit,
  onSave: (String, String, String, String?, String?, String?) -> Unit,
) {
  var displayName by remember {
    mutableStateOf(profile?.displayName?.takeIf { it.isNotBlank() } ?: fallbackName)
  }
  var username by remember {
    mutableStateOf(profile?.username?.takeIf { it.isNotBlank() } ?: "chat_user")
  }
  var bio by remember { mutableStateOf(profile?.bio.orEmpty()) }
  var dateOfBirth by remember { mutableStateOf(profile?.dateOfBirth.orEmpty()) }
  var avatarValue by remember { mutableStateOf(profile?.avatarUrl.orEmpty()) }
  var bannerValue by remember { mutableStateOf(profile?.bannerUrl.orEmpty()) }

  var avatarUrlInput by remember {
    mutableStateOf(
      if (avatarValue.startsWith("data:image", ignoreCase = true) ||
        avatarValue.startsWith("preset:", ignoreCase = true)
      ) "" else avatarValue
    )
  }
  var bannerUrlInput by remember {
    mutableStateOf(
      if (bannerValue.startsWith("data:image", ignoreCase = true) ||
        bannerValue.startsWith("preset:", ignoreCase = true)
      ) "" else bannerValue
    )
  }

  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        coroutineScope.launch {
          val encoded =
            encodeImageUriToDataUrl(context, uri, maxDimPx = 480, maxChars = 110_000)
          if (encoded != null) {
            avatarValue = encoded
            avatarUrlInput = ""
          } else {
            onShowFeedback("Could not read selected profile photo. Try another image.")
          }
        }
      }
    }

  val bannerPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        coroutineScope.launch {
          val encoded =
            encodeImageUriToDataUrl(context, uri, maxDimPx = 760, maxChars = 110_000)
          if (encoded != null) {
            bannerValue = encoded
            bannerUrlInput = ""
          } else {
            onShowFeedback("Could not read selected banner photo. Try another image.")
          }
        }
      }
    }

  val presets =
    listOf(
      "preset:violet" to RoyalBlue,
      "preset:orchid" to PrimaryBlue,
      "preset:teal" to OnlineTeal,
      "preset:plum" to DeepPlum,
    )

  val bannerPresets =
    listOf(
      "preset:banner_royal",
      "preset:banner_ocean",
      "preset:banner_sunset",
      "preset:banner_midnight",
    )

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.profile_edit_title)) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (bannerValue.isNotBlank()) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(RoyalBlue, SkyBlue)))
          ) {
            CloudSafeImage(
              model = bannerValue,
              contentDescription = "Banner preview",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          }
        }

        UserAvatar(
          name = displayName.ifBlank { "CF" },
          avatarUrl = avatarValue.takeIf { it.isNotBlank() },
          size = 76.dp,
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          presets.forEach { (token, color) ->
            Box(
              modifier =
                Modifier.size(30.dp)
                  .clip(CircleShape)
                  .background(color)
                  .border(
                    width = if (avatarValue == token) 2.5.dp else 1.dp,
                    color = if (avatarValue == token) Color.Black else Color.White,
                    shape = CircleShape,
                  )
                  .clickable {
                    avatarValue = token
                    avatarUrlInput = ""
                  }
            )
          }
          OutlinedButton(
            onClick = {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Icon(
              Icons.Filled.PhotoLibrary,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.profile_pick_photo), style = MaterialTheme.typography.labelSmall)
          }
        }

        OutlinedTextField(
          value = displayName,
          onValueChange = { displayName = it.take(50) },
          label = { Text(stringResource(R.string.profile_display_name_label)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("edit_display_name_input"),
        )
        OutlinedTextField(
          value = username,
          onValueChange = { username = it.take(30) },
          label = { Text(stringResource(R.string.profile_username_label)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("edit_username_input"),
        )
        OutlinedTextField(
          value = bio,
          onValueChange = { bio = it.take(160) },
          label = { Text(stringResource(R.string.profile_bio_label)) },
          maxLines = 2,
          modifier = Modifier.fillMaxWidth().testTag("edit_bio_input"),
        )
        OutlinedTextField(
          value = dateOfBirth,
          onValueChange = { dateOfBirth = it.take(30) },
          label = { Text("Date of Birth (optional)") },
          placeholder = { Text("1995-08-08") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("edit_dob_input"),
        )
        OutlinedTextField(
          value = avatarUrlInput,
          onValueChange = {
            avatarUrlInput = it.take(500)
            avatarValue = avatarUrlInput
          },
          label = { Text(stringResource(R.string.profile_photo_url_label)) },
          placeholder = {
            Text(
              if (avatarValue.startsWith("data:image", ignoreCase = true)) "Gallery photo attached"
              else "https://..."
            )
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("edit_photo_url_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          bannerPresets.forEach { token ->
            val colors = bannerPresetGradientColors(token) ?: listOf(RoyalBlue, SkyBlue)
            Box(
              modifier =
                Modifier.size(width = 34.dp, height = 24.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .background(Brush.linearGradient(colors))
                  .border(
                    width = if (bannerValue == token) 2.dp else 1.dp,
                    color = if (bannerValue == token) Color.Black else Color.White,
                    shape = RoundedCornerShape(8.dp),
                  )
                  .clickable {
                    bannerValue = token
                    bannerUrlInput = ""
                  }
            )
          }
          OutlinedButton(
            onClick = {
              bannerPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.testTag("edit_pick_banner_button"),
          ) {
            Icon(
              Icons.Filled.PhotoLibrary,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Pick Banner", style = MaterialTheme.typography.labelSmall)
          }
        }

        OutlinedTextField(
          value = bannerUrlInput,
          onValueChange = {
            bannerUrlInput = it.take(500)
            bannerValue = bannerUrlInput
          },
          label = { Text("Banner Image URL (optional)") },
          placeholder = {
            Text(
              if (bannerValue.startsWith("data:image", ignoreCase = true)) "Gallery banner attached"
              else "https://..."
            )
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("edit_banner_url_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (displayName.isNotBlank() && username.isNotBlank()) {
            onSave(
              displayName,
              username,
              bio,
              avatarValue.takeIf { it.isNotBlank() },
              bannerValue.takeIf { it.isNotBlank() },
              dateOfBirth.takeIf { it.isNotBlank() },
            )
            onDismiss()
          }
        },
        enabled = displayName.isNotBlank() && username.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
        modifier = Modifier.testTag("save_profile_button"),
      ) {
        Text(stringResource(R.string.profile_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    },
  )
}

@Composable
fun AppLockOverlay(
  expectedPin: String,
  fingerprintEnabled: Boolean,
  onUnlock: () -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(enabled = true) {}
  var pinInput by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Brush.verticalGradient(listOf(DeepPlum, PrimaryBlue)))
        .safeDrawingPadding()
        .padding(24.dp)
        .testTag("app_lock_overlay"),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().widthIn(max = 340.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Lock,
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.size(52.dp),
      )
      Text(
        text = "Chat Feed Locked",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = Color.White,
      )
      Text(
        text = "Enter App Lock Password to continue (default: 1234)",
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.88f),
        textAlign = TextAlign.Center,
      )

      OutlinedTextField(
        value = pinInput,
        onValueChange = {
          pinInput = it.take(32)
          errorText = null
        },
        placeholder = { Text("Enter App Lock Password", color = Color(0xFF64748B)) },
        singleLine = true,
        trailingIcon = {
          IconButton(
            onClick = { showPassword = !showPassword },
            modifier = Modifier.testTag("app_lock_visibility_toggle"),
          ) {
            Icon(
              imageVector =
                if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
              contentDescription = if (showPassword) "Hide Password" else "Show Password",
              tint = Color(0xFF475569),
            )
          }
        },
        visualTransformation =
          if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        shape = RoundedCornerShape(14.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
            focusedTextColor = Color(0xFF0F172A),
            unfocusedTextColor = Color(0xFF0F172A),
            cursorColor = PrimaryBlue,
            focusedBorderColor = Color.White,
            unfocusedBorderColor = PaleBlueBorder,
          ),
        modifier = Modifier.fillMaxWidth().testTag("app_lock_pin_input"),
      )

      if (errorText != null) {
        Text(
          text = errorText.orEmpty(),
          style = MaterialTheme.typography.bodySmall,
          color = Color(0xFFFEE2E2),
          fontWeight = FontWeight.SemiBold,
        )
      }

      Button(
        onClick = {
          val resolvedPin = expectedPin.ifBlank { "1234" }
          if (pinInput.trim() == resolvedPin) {
            onUnlock()
          } else {
            errorText = "Incorrect password. Try again."
          }
        },
        shape = RoundedCornerShape(14.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = Color(0xFF1D4ED8),
          ),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("app_lock_unlock_button"),
      ) {
        Text("Unlock App", fontWeight = FontWeight.Bold)
      }

      if (fingerprintEnabled) {
        OutlinedButton(
          onClick = onUnlock,
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Fingerprint,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Unlock with Fingerprint")
        }
      }

      TextButton(onClick = onSignOut) {
        Text(
          text = stringResource(R.string.action_sign_out),
          color = Color.White.copy(alpha = 0.85f),
        )
      }
    }
  }
}

@Composable
fun AccountLoginDialog(
  onDismiss: () -> Unit,
  onLogin: (String, String) -> Unit,
) {
  var username by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }
  var showPassword by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = "Account Login",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Enter your registered @username and password to restore or switch accounts.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = username,
          onValueChange = {
            username = it.take(32)
            errorText = null
          },
          label = { Text("Username") },
          placeholder = { Text("@username") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("login_dialog_username_input"),
        )
        OutlinedTextField(
          value = password,
          onValueChange = {
            password = it.take(32)
            errorText = null
          },
          label = { Text("Password") },
          placeholder = { Text("Account password") },
          singleLine = true,
          visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { showPassword = !showPassword }) {
              Icon(
                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                contentDescription = null,
              )
            }
          },
          modifier = Modifier.fillMaxWidth().testTag("login_dialog_password_input"),
        )
        if (!errorText.isNullOrBlank()) {
          Text(
            text = errorText.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val cleanUser = username.trim().removePrefix("@")
          val cleanPass = password.trim()
          if (cleanUser.isEmpty()) {
            errorText = "Enter your username"
            return@Button
          }
          if (cleanPass.length < 4) {
            errorText = "Password must be at least 4 characters"
            return@Button
          }
          onLogin(cleanUser, cleanPass)
          onDismiss()
        },
        modifier = Modifier.testTag("login_dialog_confirm_button"),
      ) {
        Text("Login")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@Composable
fun AccountPasswordChangeDialog(
  onDismiss: () -> Unit,
  onChangePassword: (String?, String) -> Unit,
) {
  var currentPassword by remember { mutableStateOf("") }
  var newPassword by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }
  var showNewPassword by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = "Change Account Password",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Set a new password for account logins and PIN unlocks.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = currentPassword,
          onValueChange = {
            currentPassword = it.take(32)
            errorText = null
          },
          label = { Text("Current Password (if set)") },
          placeholder = { Text("Leave blank if not set") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("change_pw_current_input"),
        )
        OutlinedTextField(
          value = newPassword,
          onValueChange = {
            newPassword = it.take(32)
            errorText = null
          },
          label = { Text("New Password") },
          placeholder = { Text("4 to 32 characters") },
          singleLine = true,
          visualTransformation = if (showNewPassword) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { showNewPassword = !showNewPassword }) {
              Icon(
                imageVector = if (showNewPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                contentDescription = null,
              )
            }
          },
          modifier = Modifier.fillMaxWidth().testTag("change_pw_new_input"),
        )
        OutlinedTextField(
          value = confirmPassword,
          onValueChange = {
            confirmPassword = it.take(32)
            errorText = null
          },
          label = { Text("Confirm New Password") },
          placeholder = { Text("Re-enter new password") },
          singleLine = true,
          visualTransformation = if (showNewPassword) VisualTransformation.None else PasswordVisualTransformation(),
          modifier = Modifier.fillMaxWidth().testTag("change_pw_confirm_input"),
        )
        if (!errorText.isNullOrBlank()) {
          Text(
            text = errorText.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val cleanNew = newPassword.trim()
          if (cleanNew.length < 4) {
            errorText = "New password must be at least 4 characters"
            return@Button
          }
          if (cleanNew != confirmPassword.trim()) {
            errorText = "Passwords do not match"
            return@Button
          }
          onChangePassword(currentPassword.trim().takeIf { it.isNotEmpty() }, cleanNew)
          onDismiss()
        },
        modifier = Modifier.testTag("change_pw_confirm_button"),
      ) {
        Text("Save Password")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@Composable
fun SetupPinDialog(
  onDismiss: () -> Unit,
  onSavePin: (String) -> Unit,
) {
  var pinInput by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Set App Lock PIN") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          "Enter a 4-to-32 character PIN or password to enable App Lock.",
          style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedTextField(
          value = pinInput,
          onValueChange = {
            pinInput = it.take(32)
            errorText = null
          },
          label = { Text("App Lock PIN") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("setup_pin_input"),
        )
        if (!errorText.isNullOrBlank()) {
          Text(
            text = errorText.orEmpty(),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val clean = pinInput.trim()
          if (clean.length < 4) {
            errorText = "PIN must be at least 4 characters"
            return@Button
          }
          onSavePin(clean)
          onDismiss()
        },
        modifier = Modifier.testTag("setup_pin_confirm_button"),
      ) {
        Text("Enable Lock")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}
