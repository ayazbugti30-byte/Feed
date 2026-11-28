package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.ChatRepository
import com.example.data.firebase.FirebaseLockModule
import com.example.data.firebase.MessageRepository
import com.example.data.firebase.UserMessageRepository
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.signOutUser
import com.example.data.local.LocalAccountStore
import com.example.data.model.PendingOnboardingProfile
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BannedAccountLockScreen
import com.example.ui.screens.HomeFeedScreen
import com.example.ui.screens.LocalSessionScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.ChatFeedTheme
import com.example.ui.theme.ThemePreferences
import com.example.ui.viewmodel.ChatFeedViewModel
import com.example.ui.viewmodel.ChatViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val context = LocalContext.current
      val themePreferences = remember(context) { ThemePreferences(context) }
      val themeMode by themePreferences.themeMode.collectAsStateWithLifecycle()
      val isDarkTheme =
        when (themeMode) {
          AppThemeMode.LIGHT -> false
          AppThemeMode.DARK -> true
          AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        }
      ChatFeedTheme(darkTheme = isDarkTheme) {
        AppContent(
          isDarkTheme = isDarkTheme,
          onToggleTheme = { themePreferences.toggleLightDark(isDarkTheme) },
        )
      }
    }
  }
}

@Composable
fun AppContent(
  isDarkTheme: Boolean = false,
  onToggleTheme: () -> Unit = {},
) {
  val context = LocalContext.current
  val localAccountStore = remember(context) { LocalAccountStore(context) }
  val localAccount by localAccountStore.activeAccount.collectAsStateWithLifecycle()
  val auth = Firebase.auth
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  var pendingOnboarding by remember { mutableStateOf<PendingOnboardingProfile?>(null) }
  val user = currentUser

  if (user == null && localAccount == null) {
    AuthScreen(
      accountStore = localAccountStore,
      onAuthSuccess = { profile ->
        pendingOnboarding = profile
      },
      onLocalAuthSuccess = {
        pendingOnboarding = null
      },
    )
  } else if (user == null && localAccount != null) {
    val activeLocal = localAccount!!
    if (localAccountStore.isUserIdBanned(activeLocal.userId)) {
      BannedAccountLockScreen(
        userId = activeLocal.userId,
        displayName = activeLocal.fullName,
        username = activeLocal.username,
        reason = "Account ID strictly banned on this device",
        onSignOut = {
          localAccountStore.signOutActiveSession()
        },
      )
    } else {
      LocalSessionScreen(
        account = activeLocal,
        accountStore = localAccountStore,
        isDarkTheme = isDarkTheme,
        onToggleTheme = onToggleTheme,
        onGoogleSyncConnected = { profile ->
          pendingOnboarding = profile
          localAccountStore.signOutActiveSession()
        },
        onSignOut = {
          localAccountStore.signOutActiveSession()
        },
      )
    }
  } else {
    val uid = user!!.uid
    key(uid) {
      AuthenticatedChatApp(
        currentUserId = uid,
        localAccountStore = localAccountStore,
        pendingOnboarding = pendingOnboarding,
        onConsumeOnboarding = { pendingOnboarding = null },
        isDarkTheme = isDarkTheme,
        onToggleTheme = onToggleTheme,
      )
    }
  }
}

@Composable
private fun AuthenticatedChatApp(
  currentUserId: String,
  localAccountStore: LocalAccountStore,
  pendingOnboarding: PendingOnboardingProfile?,
  onConsumeOnboarding: () -> Unit,
  isDarkTheme: Boolean,
  onToggleTheme: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val isNetworkOnline by
    remember(context) { FirebaseLockModule.observeNetworkOnline(context) }
      .collectAsStateWithLifecycle(initialValue = true)

  val feedViewModel: ChatFeedViewModel =
    viewModel(
      key = currentUserId,
      factory =
        viewModelFactory {
          initializer {
            val app =
              checkNotNull(this[APPLICATION_KEY]) {
                "APPLICATION_KEY missing from CreationExtras"
              }
            val db = FirebaseLockModule.lockedDatabase(app)
            ChatFeedViewModel(
              repository = ChatRepository(db),
              messageRepository = UserMessageRepository(db),
              currentUserId = currentUserId,
              localAccountStore = localAccountStore,
            )
          }
        },
    )

  val chatViewModel: ChatViewModel =
    viewModel(
      key = "chat_$currentUserId",
      factory =
        viewModelFactory {
          initializer {
            val app =
              checkNotNull(this[APPLICATION_KEY]) {
                "APPLICATION_KEY missing from CreationExtras"
              }
            val db = FirebaseLockModule.lockedDatabase(app)
            ChatViewModel(
              messageRepository = MessageRepository(db),
              currentUserId = currentUserId,
            )
          }
        },
    )

  LaunchedEffect(pendingOnboarding) {
    val profile = pendingOnboarding ?: return@LaunchedEffect
    feedViewModel.applyOnboarding(profile)
    onConsumeOnboarding()
  }

  HomeFeedScreen(
    viewModel = feedViewModel,
    chatViewModel = chatViewModel,
    isNetworkOnline = isNetworkOnline,
    isDarkTheme = isDarkTheme,
    onToggleTheme = onToggleTheme,
    onSignOut = {
      signOutUser(
        credentialManager = credentialManager,
        scope = scope,
        beforeSignOut = { feedViewModel.markOfflineBeforeSignOut() },
      )
    },
  )
}
