package com.example.data.local

import android.content.Context
import com.example.data.model.AdminConfig
import com.example.data.model.ChatMessage
import com.example.data.model.ChatRoom
import com.example.data.model.PendingOnboardingProfile
import com.example.data.model.PublicProfile
import com.example.data.model.UserPrivate
import com.google.firebase.Timestamp
import java.util.Date
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class LocalUsernameAccount(
  val userId: String,
  val fullName: String,
  val username: String,
  val dateOfBirth: String? = null,
  val password: String? = null,
  val bio: String = "Hey there! Using Chat Feed.",
  val avatarUrl: String? = null,
  val bannerUrl: String? = null,
  val fingerprintEnabled: Boolean = false,
  val passkeyEnabled: Boolean = false,
  val appLockEnabled: Boolean = false,
  val appLockPin: String? = null,
) {
  fun toPublicProfile(): PublicProfile =
    PublicProfile(
      id = userId,
      userId = userId,
      displayName = fullName.ifBlank { username },
      username = username,
      bio = bio,
      avatarUrl = avatarUrl,
      bannerUrl = bannerUrl,
      dateOfBirth = dateOfBirth,
      verified = false,
      banned = false,
      online = true,
      discoverable = true,
    )

  fun toUserPrivate(): UserPrivate =
    UserPrivate(
      id = userId,
      userId = userId,
      email = null,
      fingerprintLockEnabled = fingerprintEnabled,
      passkeyEnabled = passkeyEnabled,
      appLockEnabled = appLockEnabled,
      appLockPin = appLockPin,
    )

  fun toPendingOnboarding(): PendingOnboardingProfile =
    PendingOnboardingProfile(
      fullName = fullName.takeIf { it.isNotBlank() },
      username = username.takeIf { it.isNotBlank() },
      dateOfBirth = dateOfBirth?.takeIf { it.isNotBlank() },
      appLockPin = password?.takeIf { it.length >= 4 },
    )
}

class LocalAccountStore(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _activeAccount = MutableStateFlow(loadActiveAccount())
  val activeAccount: StateFlow<LocalUsernameAccount?> = _activeAccount.asStateFlow()

  private val _messages = MutableStateFlow(loadMessagesFor(_activeAccount.value?.userId))
  val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

  fun normalizeUsername(raw: String): String =
    raw.trim().removePrefix("@").lowercase().replace(Regex("[^a-z0-9_]"), "_").trim('_').take(30)

  fun createOrConfirmAccount(
    fullName: String,
    rawUsername: String,
    dateOfBirth: String?,
    password: String?,
  ): Result<LocalUsernameAccount> {
    val cleanHandle = normalizeUsername(rawUsername)
    if (cleanHandle.isEmpty()) {
      return Result.failure(IllegalArgumentException("Please enter a valid @username."))
    }
    val cleanPassword = password?.trim()?.take(32)?.takeIf { it.isNotEmpty() }
    if (cleanPassword != null && cleanPassword.length < 4) {
      return Result.failure(IllegalArgumentException("Password must be 4 to 32 characters."))
    }
    val cleanName =
      fullName.trim().take(50).ifEmpty {
        cleanHandle.replace('_', ' ').replaceFirstChar { it.uppercase() }
      }
    val cleanDob = dateOfBirth?.trim()?.take(30)?.takeIf { it.isNotEmpty() }

    val existing = loadAccountByUsername(cleanHandle)
    if (isUsernameBanned(cleanHandle) || (existing != null && isUserIdBanned(existing.userId))) {
      return Result.failure(
        IllegalStateException("This account ID is strictly banned and cannot be accessed or reopened.")
      )
    }
    val account =
      LocalUsernameAccount(
        userId = existing?.userId ?: "local_${cleanHandle}_${UUID.randomUUID().toString().take(6)}",
        fullName = cleanName,
        username = cleanHandle,
        dateOfBirth = cleanDob ?: existing?.dateOfBirth,
        password = cleanPassword ?: existing?.password,
        bio = existing?.bio ?: "Hey there! Using Chat Feed.",
        avatarUrl = existing?.avatarUrl,
        bannerUrl = existing?.bannerUrl,
        fingerprintEnabled = existing?.fingerprintEnabled ?: false,
        passkeyEnabled = existing?.passkeyEnabled ?: false,
        appLockEnabled = existing?.appLockEnabled ?: false,
        appLockPin = existing?.appLockPin,
      )
    saveAccount(account, makeActive = true)
    return Result.success(account)
  }

  fun loginWithUsername(rawUsername: String, password: String?): Result<LocalUsernameAccount> {
    val cleanHandle = normalizeUsername(rawUsername)
    if (cleanHandle.isEmpty()) {
      return Result.failure(IllegalArgumentException("Please enter your @username."))
    }
    val cleanPassword = password?.trim()?.take(32)?.takeIf { it.isNotEmpty() }
    if (cleanPassword != null && cleanPassword.length < 4) {
      return Result.failure(IllegalArgumentException("Password must be 4 to 32 characters."))
    }
    val existing = loadAccountByUsername(cleanHandle)
    if (existing == null) {
      if (isUsernameBanned(cleanHandle)) {
        return Result.failure(
          IllegalStateException("This account ID is strictly banned and cannot be accessed or reopened.")
        )
      }
      return Result.failure(
        IllegalArgumentException(
          "No account found for @$cleanHandle on this device. Switch to Sign Up or use Sign in with Google."
        )
      )
    }
    if (isUserIdBanned(existing.userId) || isUsernameBanned(existing.username)) {
      return Result.failure(
        IllegalStateException("This account ID is strictly banned and cannot be accessed or reopened.")
      )
    }
    if (!existing.password.isNullOrBlank()) {
      if (cleanPassword == null) {
        return Result.failure(IllegalArgumentException("Please enter your password for @$cleanHandle."))
      }
      if (existing.password != cleanPassword) {
        return Result.failure(IllegalArgumentException("Incorrect password for @$cleanHandle."))
      }
    }
    saveAccount(existing, makeActive = true)
    return Result.success(existing)
  }

  fun updateProfile(
    displayName: String,
    username: String,
    bio: String,
    avatarUrl: String?,
    bannerUrl: String?,
    dateOfBirth: String?,
  ): Result<LocalUsernameAccount> {
    val current =
      _activeAccount.value
        ?: return Result.failure(IllegalStateException("No active username session."))
    val cleanName = displayName.trim().take(50)
    val cleanHandle = normalizeUsername(username)
    if (cleanName.isEmpty()) {
      return Result.failure(IllegalArgumentException("Display name cannot be empty."))
    }
    if (cleanHandle.isEmpty()) {
      return Result.failure(IllegalArgumentException("Username cannot be empty."))
    }
    val updated =
      current.copy(
        fullName = cleanName,
        username = cleanHandle,
        bio = bio.trim().take(160).ifEmpty { current.bio },
        avatarUrl = avatarUrl?.trim()?.take(120_000)?.takeIf { it.isNotEmpty() } ?: current.avatarUrl,
        bannerUrl = bannerUrl?.trim()?.take(120_000)?.takeIf { it.isNotEmpty() } ?: current.bannerUrl,
        dateOfBirth = dateOfBirth?.trim()?.take(30)?.takeIf { it.isNotEmpty() } ?: current.dateOfBirth,
      )
    if (!current.username.equals(cleanHandle, ignoreCase = true)) {
      prefs.edit().remove("$KEY_ACCOUNT_PREFIX${current.username}").apply()
    }
    saveAccount(updated, makeActive = true)
    return Result.success(updated)
  }

  fun updateBanner(bannerUrl: String): Result<LocalUsernameAccount> {
    val current =
      _activeAccount.value
        ?: return Result.failure(IllegalStateException("No active username session."))
    val clean = bannerUrl.trim().take(120_000)
    if (clean.isEmpty()) {
      return Result.failure(IllegalArgumentException("Banner cannot be empty."))
    }
    val updated = current.copy(bannerUrl = clean)
    saveAccount(updated, makeActive = true)
    return Result.success(updated)
  }

  fun updateDateOfBirth(dob: String): Result<LocalUsernameAccount> {
    val current =
      _activeAccount.value
        ?: return Result.failure(IllegalStateException("No active username session."))
    val clean = dob.trim().take(30)
    if (clean.isEmpty()) {
      return Result.failure(IllegalArgumentException("Date of birth cannot be empty."))
    }
    val updated = current.copy(dateOfBirth = clean)
    saveAccount(updated, makeActive = true)
    return Result.success(updated)
  }

  fun updateSecuritySettings(
    fingerprintEnabled: Boolean,
    passkeyEnabled: Boolean,
    appLockEnabled: Boolean,
    appLockPin: String?,
  ): LocalUsernameAccount? {
    val current = _activeAccount.value ?: return null
    val cleanPin = appLockPin?.trim()?.take(32)?.takeIf { it.length >= 4 } ?: current.appLockPin
    val updated =
      current.copy(
        fingerprintEnabled = fingerprintEnabled,
        passkeyEnabled = passkeyEnabled,
        appLockEnabled = appLockEnabled && !cleanPin.isNullOrBlank(),
        appLockPin = cleanPin,
      )
    saveAccount(updated, makeActive = true)
    return updated
  }

  fun changePassword(currentPassword: String?, newPassword: String): Result<LocalUsernameAccount> {
    val current =
      _activeAccount.value
        ?: return Result.failure(IllegalStateException("No active account session."))
    val cleanNew = newPassword.trim().take(32)
    if (cleanNew.length < 4) {
      return Result.failure(IllegalArgumentException("New password must be 4 to 32 characters."))
    }
    if (!current.password.isNullOrBlank()) {
      if (currentPassword?.trim() != current.password) {
        return Result.failure(IllegalArgumentException("Current password is incorrect."))
      }
    }
    val updated = current.copy(password = cleanNew)
    saveAccount(updated, makeActive = true)
    return Result.success(updated)
  }

  fun addMessage(
    text: String,
    messageType: String = ChatMessage.TYPE_TEXT,
    audioBase64: String? = null,
    audioDurationMs: Long = 0L,
    replyToMessageId: String? = null,
    replyToSenderName: String? = null,
    replyToText: String? = null,
    replyToMessageType: String? = null,
  ) {
    val account = _activeAccount.value ?: return
    val cleanText = text.trim().take(1000)
    if (cleanText.isEmpty()) return
    val now = Timestamp(Date())
    val msg =
      ChatMessage(
        id = "local_msg_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
        roomId = localRoomId(account.userId),
        senderId = account.userId,
        senderName = account.fullName,
        senderAvatarUrl = account.avatarUrl,
        text = cleanText,
        messageType = messageType,
        audioBase64 = audioBase64,
        audioDurationMs = audioDurationMs,
        replyToMessageId = replyToMessageId,
        replyToSenderName = replyToSenderName,
        replyToText = replyToText,
        replyToMessageType = replyToMessageType,
        edited = false,
        readBy = listOf(account.userId),
        roomVisibility = ChatRoom.VISIBILITY_PRIVATE,
        memberUids = listOf(account.userId),
        createdAt = now,
        updatedAt = now,
      )
    val next = _messages.value + msg
    saveMessagesFor(account.userId, next)
    _messages.value = next
  }

  fun updateMessage(messageId: String, newText: String) {
    val account = _activeAccount.value ?: return
    val cleanText = newText.trim().take(1000)
    if (cleanText.isEmpty()) return
    val now = Timestamp(Date())
    val next =
      _messages.value.map { msg ->
        if (msg.id == messageId) msg.copy(text = cleanText, edited = true, updatedAt = now) else msg
      }
    saveMessagesFor(account.userId, next)
    _messages.value = next
  }

  fun deleteMessage(messageId: String) {
    val account = _activeAccount.value ?: return
    val next = _messages.value.filterNot { it.id == messageId }
    saveMessagesFor(account.userId, next)
    _messages.value = next
  }

  fun signOutActiveSession() {
    prefs.edit().remove(KEY_ACTIVE_USERNAME).apply()
    _activeAccount.value = null
    _messages.value = emptyList()
  }

  fun markUserIdBanned(userId: String, username: String? = null, banned: Boolean) {
    val cleanId = userId.trim()
    if (cleanId.isEmpty()) return
    val currentIds = prefs.getStringSet(KEY_BANNED_USER_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
    val currentHandles =
      prefs.getStringSet(KEY_BANNED_USERNAMES, emptySet())?.toMutableSet() ?: mutableSetOf()
    val cleanHandle = username?.let { normalizeUsername(it) }?.takeIf { it.isNotEmpty() }

    if (banned) {
      currentIds.add(cleanId)
      if (cleanHandle != null) currentHandles.add(cleanHandle)
    } else {
      currentIds.remove(cleanId)
      if (cleanHandle != null) currentHandles.remove(cleanHandle)
    }
    prefs
      .edit()
      .putStringSet(KEY_BANNED_USER_IDS, currentIds)
      .putStringSet(KEY_BANNED_USERNAMES, currentHandles)
      .apply()
  }

  fun isUserIdBanned(userId: String?): Boolean {
    if (userId.isNullOrBlank()) return false
    return prefs.getStringSet(KEY_BANNED_USER_IDS, emptySet())?.contains(userId.trim()) == true
  }

  fun isUsernameBanned(rawUsername: String?): Boolean {
    if (rawUsername.isNullOrBlank()) return false
    val clean = normalizeUsername(rawUsername)
    return clean.isNotEmpty() &&
      prefs.getStringSet(KEY_BANNED_USERNAMES, emptySet())?.contains(clean) == true
  }

  private fun loadActiveAccount(): LocalUsernameAccount? {
    val activeHandle = prefs.getString(KEY_ACTIVE_USERNAME, null) ?: return null
    return loadAccountByUsername(activeHandle)
  }

  private fun loadAccountByUsername(cleanHandle: String): LocalUsernameAccount? {
    val raw = prefs.getString("$KEY_ACCOUNT_PREFIX$cleanHandle", null) ?: return null
    return runCatching {
      val json = JSONObject(raw)
      LocalUsernameAccount(
        userId = json.optString("userId"),
        fullName = json.optString("fullName"),
        username = json.optString("username"),
        dateOfBirth = json.optString("dateOfBirth").takeIf { it.isNotBlank() },
        password = json.optString("password").takeIf { it.isNotBlank() },
        bio = json.optString("bio").ifBlank { "Hey there! Using Chat Feed." },
        avatarUrl = json.optString("avatarUrl").takeIf { it.isNotBlank() },
        bannerUrl = json.optString("bannerUrl").takeIf { it.isNotBlank() },
        fingerprintEnabled = json.optBoolean("fingerprintEnabled", false),
        passkeyEnabled = json.optBoolean("passkeyEnabled", false),
        appLockEnabled = json.optBoolean("appLockEnabled", false),
        appLockPin = json.optString("appLockPin").takeIf { it.isNotBlank() },
      )
    }.getOrNull()
  }

  fun saveAccount(account: LocalUsernameAccount, makeActive: Boolean = true) {
    val json =
      JSONObject()
        .put("userId", account.userId)
        .put("fullName", account.fullName)
        .put("username", account.username)
        .put("dateOfBirth", account.dateOfBirth.orEmpty())
        .put("password", account.password.orEmpty())
        .put("bio", account.bio)
        .put("avatarUrl", account.avatarUrl.orEmpty())
        .put("bannerUrl", account.bannerUrl.orEmpty())
        .put("fingerprintEnabled", account.fingerprintEnabled)
        .put("passkeyEnabled", account.passkeyEnabled)
        .put("appLockEnabled", account.appLockEnabled)
        .put("appLockPin", account.appLockPin.orEmpty())

    val editor = prefs.edit().putString("$KEY_ACCOUNT_PREFIX${account.username}", json.toString())
    if (makeActive) {
      editor.putString(KEY_ACTIVE_USERNAME, account.username)
    }
    editor.apply()
    if (makeActive) {
      _activeAccount.value = account
      _messages.value = loadMessagesFor(account.userId)
    }
  }

  private fun loadMessagesFor(userId: String?): List<ChatMessage> {
    if (userId.isNullOrBlank()) return emptyList()
    val raw = prefs.getString("$KEY_MESSAGES_PREFIX$userId", null) ?: return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.getJSONObject(i)
          val createdAt = Timestamp(Date(obj.optLong("createdAtMs", System.currentTimeMillis())))
          add(
            ChatMessage(
              id = obj.optString("id"),
              roomId = obj.optString("roomId"),
              senderId = obj.optString("senderId"),
              senderName = obj.optString("senderName"),
              senderAvatarUrl = obj.optString("senderAvatarUrl").takeIf { it.isNotBlank() },
              text = obj.optString("text"),
              messageType = obj.optString("messageType", ChatMessage.TYPE_TEXT),
              audioBase64 = obj.optString("audioBase64").takeIf { it.isNotBlank() },
              audioDurationMs = obj.optLong("audioDurationMs", 0L),
              replyToMessageId = obj.optString("replyToMessageId").takeIf { it.isNotBlank() },
              replyToSenderName = obj.optString("replyToSenderName").takeIf { it.isNotBlank() },
              replyToText = obj.optString("replyToText").takeIf { it.isNotBlank() },
              replyToMessageType = obj.optString("replyToMessageType").takeIf { it.isNotBlank() },
              edited = obj.optBoolean("edited", false),
              readBy = listOf(userId),
              roomVisibility = ChatRoom.VISIBILITY_PRIVATE,
              memberUids = listOf(userId),
              createdAt = createdAt,
              updatedAt = createdAt,
            )
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  private fun saveMessagesFor(userId: String, messages: List<ChatMessage>) {
    val arr = JSONArray()
    messages.takeLast(100).forEach { msg ->
      arr.put(
        JSONObject()
          .put("id", msg.id)
          .put("roomId", msg.roomId)
          .put("senderId", msg.senderId)
          .put("senderName", msg.senderName)
          .put("senderAvatarUrl", msg.senderAvatarUrl.orEmpty())
          .put("text", msg.text)
          .put("messageType", msg.messageType)
          .put("audioBase64", msg.audioBase64.orEmpty())
          .put("audioDurationMs", msg.audioDurationMs)
          .put("replyToMessageId", msg.replyToMessageId.orEmpty())
          .put("replyToSenderName", msg.replyToSenderName.orEmpty())
          .put("replyToText", msg.replyToText.orEmpty())
          .put("replyToMessageType", msg.replyToMessageType.orEmpty())
          .put("edited", msg.edited)
          .put("createdAtMs", msg.createdAt?.toDate()?.time ?: System.currentTimeMillis())
      )
    }
    prefs.edit().putString("$KEY_MESSAGES_PREFIX$userId", arr.toString()).apply()
  }

  companion object {
    private const val PREFS_NAME = "chatfeed_local_accounts"
    private const val KEY_ACTIVE_USERNAME = "active_username"
    private const val KEY_ACCOUNT_PREFIX = "account_"
    private const val KEY_MESSAGES_PREFIX = "messages_"
    private const val KEY_BANNED_USER_IDS = "banned_user_ids"
    private const val KEY_BANNED_USERNAMES = "banned_usernames"

    fun localRoomId(userId: String): String = "local_notes_$userId"
  }
}
