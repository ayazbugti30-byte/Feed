package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.onGoogleSignInClicked
import com.example.data.local.LocalAccountStore
import com.example.data.local.LocalUsernameAccount
import com.example.data.model.PendingOnboardingProfile
import com.example.ui.components.ChatFeedBrandTitle
import com.example.ui.theme.IceBlueBackground
import com.example.ui.theme.InkSlate
import com.example.ui.theme.InputFill
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PaleBlueBorder
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SlateDivider
import com.example.ui.theme.SoftBlueTint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
  accountStore: LocalAccountStore,
  onAuthSuccess: (PendingOnboardingProfile?) -> Unit,
  onLocalAuthSuccess: (LocalUsernameAccount) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var isSignUpMode by remember { mutableStateOf(true) }
  var fullName by remember { mutableStateOf("") }
  var signUpUsername by remember { mutableStateOf("") }
  var dateOfBirth by remember { mutableStateOf("") }
  var signUpPin by remember { mutableStateOf("") }
  var confirmPin by remember { mutableStateOf("") }
  var showSignUpPin by remember { mutableStateOf(false) }
  var showConfirmPin by remember { mutableStateOf(false) }

  var loginUsername by remember { mutableStateOf("") }
  var loginPin by remember { mutableStateOf("") }
  var showLoginPin by remember { mutableStateOf(false) }

  var showDobPicker by remember { mutableStateOf(false) }
  var isLoading by remember { mutableStateOf(false) }
  var isAutoSigningIn by remember { mutableStateOf(true) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(Unit) {
    attemptAutoSignIn(
      context = context,
      credentialManager = credentialManager,
      onAuthSuccess = {
        isAutoSigningIn = false
        onAuthSuccess(null)
      },
      onUnauthenticated = { isAutoSigningIn = false },
      scope = scope,
    )
  }

  fun launchGoogleAuth(pendingProfile: PendingOnboardingProfile?) {
    errorMessage = null
    isLoading = true
    onGoogleSignInClicked(
      context = context,
      credentialManager = credentialManager,
      onAuthSuccess = {
        isLoading = false
        onAuthSuccess(pendingProfile)
      },
      onAuthError = { msg ->
        isLoading = false
        errorMessage = msg
      },
      scope = scope,
      onAuthCancelled = { isLoading = false },
    )
  }

  fun buildSignUpPendingProfileOrError(): Pair<Boolean, PendingOnboardingProfile?> {
    val cleanPassword = signUpPin.trim()
    val cleanConfirm = confirmPin.trim()
    if (cleanPassword.isNotEmpty() || cleanConfirm.isNotEmpty()) {
      if (cleanPassword.length < 4) {
        errorMessage = "Password must be 4 to 32 characters."
        return false to null
      }
      if (cleanPassword != cleanConfirm) {
        errorMessage = "Password and Confirm Password do not match."
        return false to null
      }
    }
    val hasAnyInput =
      fullName.isNotBlank() ||
        signUpUsername.isNotBlank() ||
        dateOfBirth.isNotBlank() ||
        cleanPassword.isNotEmpty()
    val profile =
      if (hasAnyInput) {
        PendingOnboardingProfile(
          fullName = fullName.trim().takeIf { it.isNotEmpty() },
          username = signUpUsername.trim().takeIf { it.isNotEmpty() },
          dateOfBirth = dateOfBirth.trim().takeIf { it.isNotEmpty() },
          appLockPin = cleanPassword.takeIf { it.isNotEmpty() },
        )
      } else {
        null
      }
    return true to profile
  }

  fun buildReturningLoginProfileOrError(): Pair<Boolean, PendingOnboardingProfile?> {
    val cleanPassword = loginPin.trim()
    if (cleanPassword.isNotEmpty() && cleanPassword.length < 4) {
      errorMessage = "Password must be 4 to 32 characters."
      return false to null
    }
    val cleanUsername = loginUsername.trim().removePrefix("@").takeIf { it.isNotEmpty() }
    val profile =
      if (cleanUsername != null || cleanPassword.isNotEmpty()) {
        PendingOnboardingProfile(
          username = cleanUsername,
          appLockPin = cleanPassword.takeIf { it.isNotEmpty() },
          isReturningLogin = true,
        )
      } else {
        null
      }
    return true to profile
  }

  fun continueDirectlyWithUsername() {
    errorMessage = null
    if (isSignUpMode) {
      val cleanHandle = accountStore.normalizeUsername(signUpUsername)
      if (cleanHandle.isEmpty()) {
        errorMessage = "Please enter a @username to continue."
        return
      }
      val (ok, _) = buildSignUpPendingProfileOrError()
      if (!ok) return
      accountStore
        .createOrConfirmAccount(
          fullName = fullName,
          rawUsername = signUpUsername,
          dateOfBirth = dateOfBirth,
          password = signUpPin,
        )
        .onSuccess { account -> onLocalAuthSuccess(account) }
        .onFailure { err -> errorMessage = err.localizedMessage ?: "Unable to create account." }
    } else {
      val (ok, _) = buildReturningLoginProfileOrError()
      if (!ok) return
      accountStore
        .loginWithUsername(rawUsername = loginUsername, password = loginPin)
        .onSuccess { account -> onLocalAuthSuccess(account) }
        .onFailure { err -> errorMessage = err.localizedMessage ?: "Unable to login." }
    }
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(listOf(Color(0xFFEAF2FF), IceBlueBackground, Color.White))
        )
  ) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .safeDrawingPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 18.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Top,
    ) {
      // Brand Header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(top = 6.dp),
      ) {
        Box(
          modifier =
            Modifier.size(40.dp)
              .shadow(6.dp, RoundedCornerShape(12.dp), spotColor = PrimaryBlue.copy(alpha = 0.35f))
              .clip(RoundedCornerShape(12.dp))
              .background(Brush.linearGradient(listOf(RoyalBlue, PrimaryBlue, SkyBlue))),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Chat,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp),
          )
        }
        Column {
          ChatFeedBrandTitle(style = MaterialTheme.typography.headlineSmall)
          Text(
            text = stringResource(R.string.brand_tagline),
            style = MaterialTheme.typography.labelSmall,
            color = MutedSlate,
          )
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      // Top Switcher: Sign Up | Returning Login
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFEEF4FF),
        border = BorderStroke(1.dp, Color(0xFFDBEAFE)),
        modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(4.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          ModeSwitcherTab(
            label = "Sign Up",
            selected = isSignUpMode,
            testTag = "auth_tab_signup",
            onClick = {
              isSignUpMode = true
              errorMessage = null
            },
            modifier = Modifier.weight(1f),
          )
          ModeSwitcherTab(
            label = "Returning Login",
            selected = !isSignUpMode,
            testTag = "auth_tab_login",
            onClick = {
              isSignUpMode = false
              errorMessage = null
            },
            modifier = Modifier.weight(1f),
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Main Card
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFDBEAFE)),
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
          horizontalAlignment = Alignment.Start,
        ) {
          Text(
            text = if (isSignUpMode) "Create Your Profile" else "Welcome back!",
            style = MaterialTheme.typography.titleLarge,
            color = InkSlate,
            fontWeight = FontWeight.Bold,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text =
              if (isSignUpMode) {
                "Enter your username and details to get started right away."
              } else {
                "Sign in with your username or Google account."
              },
            style = MaterialTheme.typography.bodySmall,
            color = MutedSlate,
          )

          Spacer(modifier = Modifier.height(18.dp))

          if (!errorMessage.isNullOrBlank()) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
              modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp).testTag("auth_error_banner"),
            ) {
              Text(
                text = errorMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(12.dp),
              )
            }
          }

          val textFieldColors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = InkSlate,
              unfocusedTextColor = InkSlate,
              cursorColor = PrimaryBlue,
              focusedPlaceholderColor = MutedSlate,
              unfocusedPlaceholderColor = MutedSlate,
              focusedContainerColor = Color(0xFFF8FAFC),
              unfocusedContainerColor = Color(0xFFF8FAFC),
              focusedBorderColor = PrimaryBlue,
              unfocusedBorderColor = PaleBlueBorder,
            )

          if (isSignUpMode) {
            AuthFieldLabel("Full Name")
            OutlinedTextField(
              value = fullName,
              onValueChange = { fullName = it.take(50) },
              placeholder = { Text("Your Name") },
              leadingIcon = {
                Icon(Icons.Filled.Person, contentDescription = null, tint = PrimaryBlue)
              },
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
              shape = RoundedCornerShape(14.dp),
              colors = textFieldColors,
              modifier = Modifier.fillMaxWidth().testTag("signup_fullname_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              AuthFieldLabel("Unique @username")
              Text(
                text = "${signUpUsername.length}/40",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSlate,
                modifier = Modifier.padding(bottom = 6.dp).testTag("signup_username_counter"),
              )
            }
            OutlinedTextField(
              value = signUpUsername,
              onValueChange = { raw ->
                signUpUsername = raw.take(40)
              },
              placeholder = { Text("username") },
              leadingIcon = {
                Icon(Icons.Filled.AlternateEmail, contentDescription = null, tint = PrimaryBlue)
              },
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
              shape = RoundedCornerShape(14.dp),
              colors = textFieldColors,
              modifier = Modifier.fillMaxWidth().testTag("signup_username_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            AuthFieldLabel("Date of Birth")
            OutlinedTextField(
              value = dateOfBirth,
              onValueChange = { dateOfBirth = it.take(20) },
              placeholder = { Text("YYYY-MM-DD") },
              trailingIcon = {
                IconButton(
                  onClick = { showDobPicker = true },
                  modifier = Modifier.testTag("signup_dob_calendar_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.CalendarToday,
                    contentDescription = "Pick date of birth",
                    tint = PrimaryBlue,
                  )
                }
              },
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
              shape = RoundedCornerShape(14.dp),
              colors = textFieldColors,
              modifier = Modifier.fillMaxWidth().testTag("signup_dob_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            AuthFieldLabel("Password (optional)")
            OutlinedTextField(
              value = signUpPin,
              onValueChange = { signUpPin = it.take(32) },
              placeholder = { Text("Enter Password") },
              leadingIcon = {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = PrimaryBlue)
              },
              trailingIcon = {
                IconButton(
                  onClick = { showSignUpPin = !showSignUpPin },
                  modifier = Modifier.testTag("signup_pin_visibility_toggle"),
                ) {
                  Icon(
                    imageVector =
                      if (showSignUpPin) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription =
                      if (showSignUpPin) "Hide Password" else "Show Password",
                    tint = Color(0xFF475569),
                  )
                }
              },
              visualTransformation =
                if (showSignUpPin) VisualTransformation.None else PasswordVisualTransformation(),
              singleLine = true,
              keyboardOptions =
                KeyboardOptions(
                  keyboardType = KeyboardType.Password,
                  imeAction = ImeAction.Next,
                ),
              shape = RoundedCornerShape(14.dp),
              colors = textFieldColors,
              modifier = Modifier.fillMaxWidth().testTag("signup_pin_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            AuthFieldLabel("Confirm Password")
            OutlinedTextField(
              value = confirmPin,
              onValueChange = { confirmPin = it.take(32) },
              placeholder = { Text("Confirm Password") },
              leadingIcon = {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = PrimaryBlue)
              },
              trailingIcon = {
                IconButton(
                  onClick = { showConfirmPin = !showConfirmPin },
                  modifier = Modifier.testTag("signup_confirm_pin_visibility_toggle"),
                ) {
                  Icon(
                    imageVector =
                      if (showConfirmPin) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription =
                      if (showConfirmPin) "Hide Confirm Password" else "Show Confirm Password",
                    tint = Color(0xFF475569),
                  )
                }
              },
              visualTransformation =
                if (showConfirmPin) VisualTransformation.None else PasswordVisualTransformation(),
              singleLine = true,
              keyboardOptions =
                KeyboardOptions(
                  keyboardType = KeyboardType.Password,
                  imeAction = ImeAction.Done,
                ),
              shape = RoundedCornerShape(14.dp),
              colors = textFieldColors,
              modifier = Modifier.fillMaxWidth().testTag("signup_confirm_pin_input"),
            )
          } else {
            AuthFieldLabel("Unique @username")
            OutlinedTextField(
              value = loginUsername,
              onValueChange = { loginUsername = it.take(40) },
              placeholder = { Text("@username") },
              leadingIcon = {
                Icon(Icons.Filled.AlternateEmail, contentDescription = null, tint = PrimaryBlue)
              },
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
              shape = RoundedCornerShape(14.dp),
              colors = textFieldColors,
              modifier = Modifier.fillMaxWidth().testTag("login_username_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            AuthFieldLabel("Password (optional)")
            OutlinedTextField(
              value = loginPin,
              onValueChange = { loginPin = it.take(32) },
              placeholder = { Text("Enter Password") },
              leadingIcon = {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = PrimaryBlue)
              },
              trailingIcon = {
                IconButton(
                  onClick = { showLoginPin = !showLoginPin },
                  modifier = Modifier.testTag("login_pin_visibility_toggle"),
                ) {
                  Icon(
                    imageVector =
                      if (showLoginPin) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription =
                      if (showLoginPin) "Hide Password" else "Show Password",
                    tint = Color(0xFF475569),
                  )
                }
              },
              visualTransformation =
                if (showLoginPin) VisualTransformation.None else PasswordVisualTransformation(),
              singleLine = true,
              keyboardOptions =
                KeyboardOptions(
                  keyboardType = KeyboardType.Password,
                  imeAction = ImeAction.Done,
                ),
              shape = RoundedCornerShape(14.dp),
              colors = textFieldColors,
              modifier = Modifier.fillMaxWidth().testTag("login_pin_input"),
            )
          }

          Spacer(modifier = Modifier.height(20.dp))

          val busy = isLoading || isAutoSigningIn
          val ctaShape = RoundedCornerShape(16.dp)
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(52.dp)
                .shadow(
                  elevation = 8.dp,
                  shape = ctaShape,
                  spotColor = PrimaryBlue.copy(alpha = 0.35f),
                )
                .clip(ctaShape)
                .background(Brush.horizontalGradient(listOf(RoyalBlue, PrimaryBlue, SkyBlue)))
                .clickable(enabled = !isLoading) {
                  continueDirectlyWithUsername()
                }
                .testTag(if (isSignUpMode) "signup_continue_button" else "login_continue_button"),
            contentAlignment = Alignment.Center,
          ) {
            if (isLoading) {
              CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(22.dp),
              )
            } else {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = if (isSignUpMode) "Continue to Chat Feed" else "Login to Chat Feed",
                  color = Color.White,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.Login,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(16.dp))

          // "or" divider
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = SlateDivider)
            Text(
              text = "or",
              style = MaterialTheme.typography.labelMedium,
              color = MutedSlate,
            )
            HorizontalDivider(modifier = Modifier.weight(1f), color = SlateDivider)
          }

          Spacer(modifier = Modifier.height(16.dp))

          // Secondary "Sign in with Google" Outlined Button
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            border = BorderStroke(1.5.dp, Color(0xFF93C5FD)),
            modifier =
              Modifier.fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(enabled = !busy) {
                  val (ok, pending) =
                    if (isSignUpMode) {
                      buildSignUpPendingProfileOrError()
                    } else {
                      buildReturningLoginProfileOrError()
                    }
                  if (ok) {
                    launchGoogleAuth(pending)
                  }
                }
                .testTag("google_sign_in_button"),
          ) {
            Row(
              modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              Box(
                modifier =
                  Modifier.size(24.dp)
                    .clip(CircleShape)
                    .background(SoftBlueTint)
                    .border(1.dp, PaleBlueBorder, CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "G",
                  color = PrimaryBlue,
                  fontWeight = FontWeight.Bold,
                  style = MaterialTheme.typography.labelLarge,
                )
              }
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = "Sign in with Google",
                color = InkSlate,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }

          Spacer(modifier = Modifier.height(18.dp))

          // Info Footer Box
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = SoftBlueTint,
            border = BorderStroke(1.dp, PaleBlueBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = PrimaryBlue,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text =
                  "Your chats, stories, and profile stay synced in real time via Google Identity & Cloud Firestore.",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF1E3A8A),
                textAlign = TextAlign.Start,
              )
            }
          }
        }
      }
    }
  }

  if (showDobPicker) {
    val datePickerState = rememberDatePickerState()
    DatePickerDialog(
      onDismissRequest = { showDobPicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            datePickerState.selectedDateMillis?.let { millis ->
              val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
              }
              dateOfBirth = formatter.format(Date(millis))
            }
            showDobPicker = false
          },
          modifier = Modifier.testTag("dob_picker_confirm"),
        ) {
          Text("Select", color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showDobPicker = false }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    ) {
      DatePicker(state = datePickerState)
    }
  }
}

@Composable
private fun ModeSwitcherTab(
  label: String,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tabShape = RoundedCornerShape(12.dp)
  Box(
    modifier =
      modifier
        .height(44.dp)
        .then(
          if (selected) {
            Modifier.shadow(4.dp, tabShape, spotColor = PrimaryBlue.copy(alpha = 0.28f))
              .clip(tabShape)
              .background(Brush.horizontalGradient(listOf(RoyalBlue, PrimaryBlue)))
          } else {
            Modifier.clip(tabShape)
          }
        )
        .clickable(onClick = onClick)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      color = if (selected) Color.White else Color(0xFF475569),
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
    )
  }
}

@Composable
private fun AuthFieldLabel(label: String) {
  Text(
    text = label,
    style = MaterialTheme.typography.labelMedium,
    color = InkSlate,
    fontWeight = FontWeight.SemiBold,
    modifier = Modifier.padding(bottom = 6.dp),
  )
}
