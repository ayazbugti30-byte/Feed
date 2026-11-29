package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AccountCredentialRecord
import com.example.data.model.AdminConfig
import com.example.data.model.BannedUserRecord
import com.example.data.model.CallLog
import com.example.data.model.ChatRoom
import com.example.data.model.ModerationReport
import com.example.data.model.PublicProfile
import com.example.data.model.StatusUpdate
import com.example.data.model.UserPrivate
import com.example.data.model.VoiceCallSession
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ChatRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(
    context: Context
  ) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  private fun sanitizeIdSegment(raw: String): String =
    Companion.sanitizeIdSegment(raw)

  private fun sha256Hex(input: String): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256")
    val bytes = digest.digest(input.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
  }

  suspend fun ensureUserBootstrap(firebaseUser: FirebaseUser): Result<Unit> {
    val uid = firebaseUser.uid
    return try {
      val checkedUid = requireUserId()
      check(checkedUid == uid) { "Signed-in user mismatch during bootstrap." }

      val userPrivateRef = db.collection("users").document(uid)
      val privateSnap = userPrivateRef.get().await()
      val firebaseEmail = firebaseUser.email?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
      if (!privateSnap.exists()) {
        val payload =
          mapOf(
              "userId" to uid,
              "email" to firebaseEmail,
              "notificationsEnabled" to false,
              "cameraPermissionEnabled" to false,
              "micPermissionEnabled" to false,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
            .filterValues { it != null }
        userPrivateRef.set(payload).await()
      } else if (privateSnap.getString("email").isNullOrBlank() && firebaseEmail != null) {
        userPrivateRef
          .update(
            mapOf(
              "email" to firebaseEmail,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }

      val isAdmin = AdminConfig.isAdminEmail(firebaseUser.email)
      val banRecordSnap = runCatching {
        db.collection("banned_users").document(uid).get().await()
      }.getOrNull()
      val isRecordedBanned = banRecordSnap?.exists() == true

      val profileRef = db.collection("public_profiles").document(uid)
      val profileSnap = profileRef.get().await()
      if (!profileSnap.exists()) {
        val rawName =
          firebaseUser.displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: if (isAdmin) AdminConfig.ADMIN_DISPLAY_NAME
            else firebaseUser.email?.substringBefore("@")?.takeIf { it.isNotEmpty() } ?: "Chat User"
        val displayName =
          if (isAdmin && rawName.equals("Chat User", ignoreCase = true)) {
            AdminConfig.ADMIN_DISPLAY_NAME
          } else {
            rawName.take(50)
          }
        val rawHandle =
          if (isAdmin) {
            AdminConfig.ADMIN_HANDLE
          } else {
            (firebaseUser.email?.substringBefore("@") ?: rawName)
              .lowercase()
              .replace(Regex("[^a-z0-9_]"), "_")
              .trim('_')
              .ifEmpty { "user_${uid.take(6)}" }
              .take(30)
          }
        val safeHandle =
          if (!isAdmin && rawHandle.equals(AdminConfig.ADMIN_HANDLE, ignoreCase = true)) {
            "${rawHandle}_${uid.take(4)}".take(30)
          } else {
            rawHandle
          }
        val avatarUrl = firebaseUser.photoUrl?.toString()?.take(120_000)
        val initialBio =
          if (isAdmin) "${AdminConfig.ADMIN_IDENTIFIER} • Verified Admin"
          else "Hey there! Using Chat Feed."
        val profilePayload =
          mapOf(
              "userId" to uid,
              "displayName" to displayName,
              "username" to safeHandle,
              "usernameVersion" to 1L,
              "bio" to initialBio,
              "avatarUrl" to avatarUrl,
              "verified" to isAdmin,
              "banned" to false,
              "online" to !isRecordedBanned,
              "discoverable" to true,
              "lastSeenAt" to FieldValue.serverTimestamp(),
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
            .filterValues { it != null }
        profileRef.set(profilePayload).await()
      } else {
        val existingProfile =
          profileSnap.toObject(
            PublicProfile::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        val isProfileBanned = existingProfile?.banned == true || isRecordedBanned
        val bootstrapUpdates =
          mutableMapOf<String, Any>(
            "verified" to isAdmin,
            "online" to !isProfileBanned,
            "lastSeenAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        if (existingProfile?.displayName.isNullOrBlank()) {
          bootstrapUpdates["displayName"] =
            if (isAdmin) AdminConfig.ADMIN_DISPLAY_NAME
            else firebaseUser.displayName?.trim()?.take(50)?.ifEmpty { "Chat User" } ?: "Chat User"
        }
        if (existingProfile?.avatarUrl.isNullOrBlank()) {
          firebaseUser.photoUrl?.toString()?.take(120_000)?.let { photo ->
            bootstrapUpdates["avatarUrl"] = photo
          }
        }
        profileRef.update(bootstrapUpdates).await()
      }

      val globalRoomRef = db.collection("chat_rooms").document(ChatRoom.GLOBAL_ROOM_ID)
      val globalSnap = globalRoomRef.get().await()
      if (!globalSnap.exists()) {
        val globalPayload =
          mapOf(
            "type" to ChatRoom.TYPE_GLOBAL,
            "title" to "Global Community",
            "createdBy" to uid,
            "memberUids" to listOf(uid),
            "visibility" to ChatRoom.VISIBILITY_PUBLIC,
            "lastMessageText" to "Welcome to Chat Feed Blue Edition!",
            "lastMessageSenderName" to "Chat Feed",
            "lastMessageAt" to FieldValue.serverTimestamp(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        globalRoomRef.set(globalPayload).await()
      } else {
        val existingRoom =
          globalSnap.toObject(
            ChatRoom::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        if (
          existingRoom != null &&
            uid !in existingRoom.memberUids &&
            existingRoom.memberUids.size < 50
        ) {
          globalRoomRef
            .update(
              mapOf(
                "memberUids" to FieldValue.arrayUnion(uid),
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            )
            .await()
        }
      }

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "bootstrap/$uid")
      Result.failure(e)
    }
  }

  suspend fun applyOnboardingProfile(
    userId: String,
    fullName: String?,
    username: String?,
    dateOfBirth: String?,
    appLockPin: String?,
  ): Result<String?> {
    val path = "public_profiles/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Session mismatch applying onboarding profile." }
      var notice: String? = null

      val cleanName = fullName?.trim()?.take(50)?.takeIf { it.isNotEmpty() }
      val cleanDob = dateOfBirth?.trim()?.take(30)?.takeIf { it.isNotEmpty() }
      val cleanHandle =
        username
          ?.trim()
          ?.removePrefix("@")
          ?.lowercase()
          ?.replace(Regex("[^a-z0-9_]"), "_")
          ?.trim('_')
          ?.take(30)
          ?.takeIf { it.isNotEmpty() }

      val isAdmin = AdminConfig.isAdminEmail(auth.currentUser?.email)
      val profileUpdates = mutableMapOf<String, Any>()
      if (cleanName != null) {
        profileUpdates["displayName"] = cleanName
      }
      if (cleanDob != null) {
        profileUpdates["dateOfBirth"] = cleanDob
      }
      if (cleanHandle != null) {
        if (!isAdmin && cleanHandle.equals(AdminConfig.ADMIN_HANDLE, ignoreCase = true)) {
          notice = "@${AdminConfig.ADMIN_HANDLE} is reserved. Keeping your current handle."
        } else {
          val snap =
            db.collection("public_profiles")
              .whereEqualTo("discoverable", true)
              .get()
              .await()
          val conflict =
            snap
              .toObjects(
                PublicProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              )
              .any { it.userId != uid && it.username.equals(cleanHandle, ignoreCase = true) }
          if (conflict) {
            notice = "@$cleanHandle is already taken. Keeping your current handle."
          } else {
            val currentSnap = db.collection("public_profiles").document(uid).get().await()
            val currentProfile =
              currentSnap.toObject(
                PublicProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              )
            val prevHandle = currentProfile?.username.orEmpty()
            val prevVersion = currentProfile?.usernameVersion ?: 1L
            profileUpdates["username"] = cleanHandle
            if (!prevHandle.equals(cleanHandle, ignoreCase = true)) {
              profileUpdates["usernameVersion"] = prevVersion + 1L
            }
          }
        }
      }

      if (profileUpdates.isNotEmpty()) {
        profileUpdates["verified"] = isAdmin
        profileUpdates["updatedAt"] = FieldValue.serverTimestamp()
        db.collection("public_profiles").document(uid).update(profileUpdates).await()
      }

      val cleanPassword = appLockPin?.trim()?.take(32)?.takeIf { it.length >= 4 }
      if (cleanPassword != null) {
        val pwdHash = sha256Hex(cleanPassword)
        db.collection("users")
          .document(uid)
          .update(
            mapOf(
              "accountPasswordHash" to pwdHash,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()

        val finalProfileSnap = db.collection("public_profiles").document(uid).get().await()
        val finalProfile =
          finalProfileSnap.toObject(
            PublicProfile::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        val finalHandle =
          finalProfile?.username?.takeIf { it.isNotBlank() } ?: cleanHandle ?: "user"
        val credId = sha256Hex("${finalHandle.lowercase()}:${cleanPassword}")
        val credRef = db.collection("account_credentials").document(credId)
        val credSnap = runCatching { credRef.get().await() }.getOrNull()
        if (credSnap != null && credSnap.exists()) {
          val updatePayload =
            mapOf(
              "ownerUid" to uid,
              "displayName" to (finalProfile?.displayName ?: cleanName ?: "Chat User").take(50),
              "bio" to finalProfile?.bio?.take(160),
              "avatarUrl" to finalProfile?.avatarUrl?.take(120_000),
              "bannerUrl" to finalProfile?.bannerUrl?.take(120_000),
              "dateOfBirth" to (finalProfile?.dateOfBirth ?: cleanDob)?.take(30),
              "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
          credRef.update(updatePayload).await()
        } else {
          val credPayload =
            mapOf(
              "username" to finalHandle.lowercase().take(30),
              "ownerUid" to uid,
              "displayName" to (finalProfile?.displayName ?: cleanName ?: "Chat User").take(50),
              "dateOfBirth" to (finalProfile?.dateOfBirth ?: cleanDob)?.take(30),
              "bio" to finalProfile?.bio?.take(160),
              "avatarUrl" to finalProfile?.avatarUrl?.take(120_000),
              "bannerUrl" to finalProfile?.bannerUrl?.take(120_000),
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
          credRef.set(credPayload).await()
        }
      }

      Result.success(notice)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun recoverAccountByCredentials(
    userId: String,
    rawUsername: String,
    password: String,
  ): Result<PublicProfile> {
    val cleanHandle =
      rawUsername.trim().removePrefix("@").lowercase().replace(Regex("[^a-z0-9_]"), "_").trim('_').take(30)
    val cleanPassword = password.trim().take(32)
    if (cleanHandle.isEmpty()) {
      return Result.failure(IllegalArgumentException("Please enter a valid @username."))
    }
    if (cleanPassword.length < 4) {
      return Result.failure(IllegalArgumentException("Password must be 4 to 32 characters."))
    }
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Session user mismatch." }
      val credId = sha256Hex("${cleanHandle}:${cleanPassword}")
      val credRef = db.collection("account_credentials").document(credId)
      val credSnap =
        try {
          credRef.get(Source.SERVER).await()
        } catch (_: Exception) {
          credRef.get().await()
        }
      if (!credSnap.exists()) {
        return Result.failure(IllegalArgumentException("Invalid @$cleanHandle username or password."))
      }
      val cred =
        credSnap.toObject(
          AccountCredentialRecord::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        ) ?: return Result.failure(IllegalArgumentException("Could not read credential data."))

      runCatching {
        credRef.update(
          mapOf(
            "ownerUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }

      val isAdmin = AdminConfig.isAdminEmail(auth.currentUser?.email)
      val targetHandle =
        if (!isAdmin && cred.username.equals(AdminConfig.ADMIN_HANDLE, ignoreCase = true)) {
          "user_${uid.take(6)}"
        } else {
          cred.username
        }
      val profileUpdates =
        mutableMapOf<String, Any>(
          "displayName" to cred.displayName.take(50).ifBlank { "Chat User" },
          "username" to targetHandle,
          "verified" to isAdmin,
          "online" to true,
          "discoverable" to true,
          "lastSeenAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      cred.bio?.take(160)?.let { profileUpdates["bio"] = it }
      cred.avatarUrl?.take(120_000)?.let { profileUpdates["avatarUrl"] = it }
      cred.bannerUrl?.take(120_000)?.let { profileUpdates["bannerUrl"] = it }
      cred.dateOfBirth?.take(30)?.let { profileUpdates["dateOfBirth"] = it }

      db.collection("public_profiles").document(uid).update(profileUpdates).await()

      db.collection("users").document(uid).update(
        mapOf(
          "accountPasswordHash" to sha256Hex(cleanPassword),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      val restoredProfile =
        db.collection("public_profiles").document(uid).get().await()
          .toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: PublicProfile(
            id = uid,
            userId = uid,
            displayName = cred.displayName,
            username = targetHandle,
            bio = cred.bio,
            avatarUrl = cred.avatarUrl,
            bannerUrl = cred.bannerUrl,
            dateOfBirth = cred.dateOfBirth,
          )

      Result.success(restoredProfile)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "account_credentials")
      Result.failure(e)
    }
  }

  suspend fun changeAccountPassword(
    userId: String,
    username: String,
    currentPassword: String?,
    newPassword: String,
    profile: PublicProfile?,
  ): Result<Unit> {
    val cleanNew = newPassword.trim().take(32)
    if (cleanNew.length < 4) {
      return Result.failure(IllegalArgumentException("New password must be 4 to 32 characters."))
    }
    val cleanHandle =
      username.trim().removePrefix("@").lowercase().replace(Regex("[^a-z0-9_]"), "_").trim('_').take(30)
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Session user mismatch." }

      val userSnap = db.collection("users").document(uid).get().await()
      val existingHash = userSnap.getString("accountPasswordHash")
      if (!existingHash.isNullOrBlank()) {
        val curClean = currentPassword?.trim().orEmpty()
        if (sha256Hex(curClean) != existingHash) {
          return Result.failure(IllegalArgumentException("Current password is incorrect."))
        }
      }

      val newCredId = sha256Hex("${cleanHandle}:${cleanNew}")
      val newCredRef = db.collection("account_credentials").document(newCredId)
      val newCredSnap = runCatching { newCredRef.get().await() }.getOrNull()
      if (newCredSnap != null && newCredSnap.exists()) {
        newCredRef.update(
          mapOf(
            "ownerUid" to uid,
            "displayName" to (profile?.displayName ?: "Chat User").take(50),
            "bio" to profile?.bio?.take(160),
            "avatarUrl" to profile?.avatarUrl?.take(120_000),
            "bannerUrl" to profile?.bannerUrl?.take(120_000),
            "dateOfBirth" to profile?.dateOfBirth?.take(30),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        ).await()
      } else {
        val payload =
          mapOf(
            "username" to cleanHandle,
            "ownerUid" to uid,
            "displayName" to (profile?.displayName ?: "Chat User").take(50),
            "bio" to profile?.bio?.take(160),
            "avatarUrl" to profile?.avatarUrl?.take(120_000),
            "bannerUrl" to profile?.bannerUrl?.take(120_000),
            "dateOfBirth" to profile?.dateOfBirth?.take(30),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        newCredRef.set(payload).await()
      }

      db.collection("users").document(uid).update(
        mapOf(
          "accountPasswordHash" to sha256Hex(cleanNew),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      if (!currentPassword.isNullOrBlank()) {
        val oldCredId = sha256Hex("${cleanHandle}:${currentPassword.trim()}")
        if (oldCredId != newCredId) {
          runCatching { db.collection("account_credentials").document(oldCredId).delete().await() }
        }
      }

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
      Result.failure(e)
    }
  }

  fun observePublicProfiles(): Flow<List<PublicProfile>> = flow {
    val uid = requireUserId()
    val path = "public_profiles"
    emitAll(
      db.collection(path)
        .whereEqualTo("discoverable", true)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(
              PublicProfile::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedByDescending { it.online }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  fun observeMyProfile(userId: String): Flow<PublicProfile?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user own-profile observation." }
    val path = "public_profiles/$userId"
    emitAll(
      db.collection("public_profiles")
        .document(userId)
        .snapshots()
        .map { snapshot ->
          snapshot.toObject(
            PublicProfile::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.GET, path, uid)
          throw error
        }
    )
  }

  fun observeMyBanRecord(userId: String): Flow<BannedUserRecord?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user ban observation." }
    val path = "banned_users/$userId"
    emitAll(
      db.collection("banned_users")
        .document(userId)
        .snapshots()
        .map { snapshot ->
          if (!snapshot.exists()) null
          else
            snapshot.toObject(
              BannedUserRecord::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.GET, path, uid)
          throw error
        }
    )
  }

  fun observeBannedUsers(): Flow<List<BannedUserRecord>> = flow {
    val uid = requireUserId()
    val path = "banned_users"
    emitAll(
      db.collection(path)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(
              BannedUserRecord::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedByDescending {
              (it.bannedAt ?: it.updatedAt ?: Timestamp(0, 0)).toDate().time
            }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  fun observePrivateSettings(userId: String): Flow<UserPrivate?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user private settings observation." }
    val path = "users/$userId"
    emitAll(
      db.collection("users")
        .document(userId)
        .snapshots()
        .map { snapshot ->
          snapshot.toObject(
            UserPrivate::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.GET, path, uid)
          throw error
        }
    )
  }

  fun observeChatRooms(userId: String): Flow<List<ChatRoom>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user room observation." }

    val publicRoomsFlow =
      db.collection("chat_rooms")
        .whereEqualTo("visibility", ChatRoom.VISIBILITY_PUBLIC)
        .snapshots()
        .map { snap ->
          snap.toObjects(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    val memberRoomsFlow =
      db.collection("chat_rooms")
        .whereArrayContains("memberUids", userId)
        .snapshots()
        .map { snap ->
          snap.toObjects(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    emitAll(
      combine(publicRoomsFlow, memberRoomsFlow) { publicRooms, memberRooms ->
          (publicRooms + memberRooms)
            .distinctBy { it.id }
            .sortedByDescending {
              (it.lastMessageAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0)).toDate().time
            }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.LIST, "chat_rooms", uid)
          throw error
        }
    )
  }

  fun observeStatuses(): Flow<List<StatusUpdate>> = flow {
    val uid = requireUserId()
    val path = "statuses"
    emitAll(
      db.collection(path)
        .whereEqualTo("visibility", ChatRoom.VISIBILITY_PUBLIC)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(
              StatusUpdate::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedByDescending { (it.createdAt ?: Timestamp(0, 0)).toDate().time }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  fun observeCallLogs(userId: String): Flow<List<CallLog>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user call log observation." }
    val path = "users/$userId/call_logs"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("call_logs")
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(CallLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { (it.createdAt ?: Timestamp(0, 0)).toDate().time }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  suspend fun findProfileByUsername(query: String): Result<PublicProfile?> {
    val path = "public_profiles"
    return try {
      requireUserId()
      val normalized = query.trim().removePrefix("@").lowercase()
      require(normalized.isNotEmpty()) { "Enter a username to search." }
      val baseQuery = db.collection(path).whereEqualTo("discoverable", true)
      val snap =
        try {
          baseQuery.get(Source.SERVER).await()
        } catch (_: Exception) {
          baseQuery.get().await()
        }
      val profiles =
        snap.toObjects(
          PublicProfile::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
      val matched =
        profiles.firstOrNull {
          it.username.equals(normalized, ignoreCase = true)
        }
      Result.success(matched)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, path)
      Result.failure(e)
    }
  }

  suspend fun fetchFreshProfile(userId: String): Result<PublicProfile?> {
    val path = "public_profiles/$userId"
    return try {
      requireUserId()
      require(userId.isNotBlank()) { "User ID is required." }
      val docRef = db.collection("public_profiles").document(userId)
      val snap =
        try {
          docRef.get(Source.SERVER).await()
        } catch (_: Exception) {
          docRef.get().await()
        }
      val profile =
        if (snap.exists()) {
          snap.toObject(
            PublicProfile::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        } else null
      Result.success(profile)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  suspend fun verifyUserBanStatus(userId: String): Result<Boolean> {
    val path = "public_profiles/$userId"
    return try {
      requireUserId()
      if (userId.isBlank()) return Result.success(false)
      val profileDocRef = db.collection("public_profiles").document(userId)
      val profileSnap =
        runCatching { profileDocRef.get(Source.SERVER).await() }
          .getOrElse { runCatching { profileDocRef.get().await() }.getOrNull() }
      val profileBanned =
        profileSnap?.exists() == true && profileSnap.getBoolean("banned") == true

      val banDocRef = db.collection("banned_users").document(userId)
      val banSnap =
        runCatching { banDocRef.get(Source.SERVER).await() }
          .getOrElse { runCatching { banDocRef.get().await() }.getOrNull() }
      val strictIdBanned = banSnap?.exists() == true

      Result.success(profileBanned || strictIdBanned)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  suspend fun updateProfile(
    userId: String,
    displayName: String,
    username: String,
    bio: String,
    avatarUrl: String?,
    bannerUrl: String? = null,
    dateOfBirth: String? = null,
  ): Result<Unit> {
    val path = "public_profiles/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Cannot edit another user's profile." }
      val isAdmin = AdminConfig.isAdminEmail(auth.currentUser?.email)
      val cleanName = displayName.trim().take(50)
      val cleanUsername =
        username.trim().removePrefix("@").lowercase().replace(Regex("[^a-z0-9_]"), "_").trim('_').take(30)
      require(cleanName.isNotEmpty()) { "Display name cannot be empty." }
      require(cleanUsername.isNotEmpty()) { "Username cannot be empty." }
      require(isAdmin || !cleanUsername.equals(AdminConfig.ADMIN_HANDLE, ignoreCase = true)) {
        "Username @${AdminConfig.ADMIN_HANDLE} is reserved for the verified admin."
      }
      val cleanBio = bio.trim().take(160)
      val cleanAvatar = avatarUrl?.trim()?.take(120_000)?.takeIf { it.isNotEmpty() }
      val cleanBanner = bannerUrl?.trim()?.take(120_000)?.takeIf { it.isNotEmpty() }
      val cleanDob = dateOfBirth?.trim()?.take(30)?.takeIf { it.isNotEmpty() }

      val currentSnap = db.collection("public_profiles").document(uid).get().await()
      val currentProfile =
        currentSnap.toObject(
          PublicProfile::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
      val prevUsername = currentProfile?.username.orEmpty()
      val prevVersion = (currentProfile?.usernameVersion ?: 1L).coerceAtLeast(1L)
      val nextVersion =
        if (prevUsername.isNotEmpty() && !prevUsername.equals(cleanUsername, ignoreCase = true)) {
          prevVersion + 1L
        } else {
          prevVersion
        }

      val updates =
        mutableMapOf<String, Any>(
          "displayName" to cleanName,
          "username" to cleanUsername,
          "usernameVersion" to nextVersion,
          "bio" to cleanBio,
          "verified" to isAdmin,
          "online" to true,
          "discoverable" to true,
          "lastSeenAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (cleanAvatar != null) {
        updates["avatarUrl"] = cleanAvatar
      }
      if (cleanBanner != null) {
        updates["bannerUrl"] = cleanBanner
      }
      if (cleanDob != null) {
        updates["dateOfBirth"] = cleanDob
      }
      db.collection("public_profiles").document(uid).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateBannerUrl(userId: String, bannerUrl: String): Result<Unit> {
    val path = "public_profiles/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Cannot edit another user's banner." }
      val cleanBanner = bannerUrl.trim().take(120_000)
      require(cleanBanner.isNotEmpty()) { "Banner image cannot be empty." }
      val profileRef = db.collection("public_profiles").document(uid)
      val currentSnap = profileRef.get().await()
      if (!currentSnap.exists()) {
        auth.currentUser?.let { ensureUserBootstrap(it) }
      }
      profileRef
        .update(
          mapOf(
            "bannerUrl" to cleanBanner,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateDateOfBirth(userId: String, dob: String): Result<Unit> {
    val path = "public_profiles/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Cannot edit another user's profile." }
      val cleanDob = dob.trim().take(30)
      require(cleanDob.isNotEmpty()) { "Date of birth cannot be empty." }
      db.collection("public_profiles")
        .document(uid)
        .update(
          mapOf(
            "dateOfBirth" to cleanDob,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updatePermissionPreferences(
    userId: String,
    notificationsEnabled: Boolean,
    cameraEnabled: Boolean,
    micEnabled: Boolean,
  ): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Cannot update another user's preferences." }
      db.collection("users")
        .document(uid)
        .update(
          mapOf(
            "notificationsEnabled" to notificationsEnabled,
            "cameraPermissionEnabled" to cameraEnabled,
            "micPermissionEnabled" to micEnabled,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateSecuritySettings(
    userId: String,
    fingerprintLockEnabled: Boolean,
    passkeyEnabled: Boolean,
    appLockEnabled: Boolean,
    appLockPin: String?,
  ): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Cannot update another user's security settings." }
      val updates =
        mutableMapOf<String, Any>(
          "fingerprintLockEnabled" to fingerprintLockEnabled,
          "passkeyEnabled" to passkeyEnabled,
          "appLockEnabled" to appLockEnabled,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      val cleanPin = appLockPin?.trim()?.take(32)?.takeIf { it.length >= 4 }
      if (cleanPin != null) {
        updates["appLockPin"] = cleanPin
      }
      db.collection("users").document(uid).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  private suspend fun unhideDeletedRoom(userId: String, roomId: String) {
    if (roomId.isBlank()) return
    runCatching {
      db.collection("users")
        .document(userId)
        .update(
          mapOf(
            "deletedRoomIds" to FieldValue.arrayRemove(roomId),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
    }
  }

  suspend fun setRoomDeletedForUser(
    userId: String,
    roomId: String,
    deleted: Boolean = true,
  ): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Cannot delete chats for another user." }
      require(roomId.isNotBlank()) { "Room ID is required." }
      val op =
        if (deleted) FieldValue.arrayUnion(roomId) else FieldValue.arrayRemove(roomId)
      db.collection("users")
        .document(uid)
        .update(
          mapOf(
            "deletedRoomIds" to op,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun setUserBlocked(
    userId: String,
    targetId: String,
    blocked: Boolean,
  ): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Cannot update block list for another user." }
      val cleanTarget = targetId.trim().take(128)
      require(cleanTarget.isNotBlank() && cleanTarget != uid) { "Invalid target user." }
      val op =
        if (blocked) FieldValue.arrayUnion(cleanTarget) else FieldValue.arrayRemove(cleanTarget)
      db.collection("users")
        .document(uid)
        .update(
          mapOf(
            "blockedUserIds" to op,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun renameChatForUser(
    userId: String,
    room: ChatRoom,
    newTitle: String,
  ): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Cannot rename chats for another user." }
      val cleanTitle = newTitle.trim().take(60)
      require(cleanTitle.isNotEmpty()) { "Chat name cannot be empty." }
      db.collection("users")
        .document(uid)
        .update(
          mapOf(
            "renamedRooms.${room.id}" to cleanTitle,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      if (room.createdBy == uid || (room.type == ChatRoom.TYPE_DIRECT && uid in room.memberUids)) {
        runCatching {
          db.collection("chat_rooms")
            .document(room.id)
            .update(
              mapOf(
                "title" to cleanTitle,
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            )
            .await()
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun permanentlyDeleteChat(
    userId: String,
    room: ChatRoom,
  ): Result<Unit> {
    if (room.type == ChatRoom.TYPE_GLOBAL) {
      return Result.failure(IllegalStateException("The global community room cannot be permanently deleted."))
    }
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Session user mismatch." }

      val messagesSnap = runCatching {
        db.collection("chat_rooms").document(room.id).collection("messages").get().await()
      }.getOrNull()
      messagesSnap?.documents?.forEach { msgDoc ->
        runCatching {
          val reactions = msgDoc.reference.collection("reactions").get().await()
          reactions.documents.forEach { rDoc ->
            runCatching { rDoc.reference.delete().await() }
          }
        }
        runCatching { msgDoc.reference.delete().await() }
      }

      db.collection("chat_rooms").document(room.id).delete().await()

      runCatching {
        db.collection("users").document(uid).update(
          mapOf(
            "deletedRoomIds" to FieldValue.arrayRemove(room.id),
            "renamedRooms.${room.id}" to FieldValue.delete(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, "chat_rooms/${room.id}")
      Result.failure(e)
    }
  }

  suspend fun createOrOpenDirectRoom(
    userId: String,
    peer: PublicProfile,
    initialNote: String? = null,
    myProfile: PublicProfile? = null,
    enforceDuplicateHandleCheck: Boolean = false,
  ): Result<ChatRoom> {
    val sorted = listOf(userId, peer.userId).sorted()
    val roomId = "dm_${sanitizeIdSegment(sorted[0])}_${sanitizeIdSegment(sorted[1])}".take(120)
    val path = "chat_rooms/$roomId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Session user changed." }
      require(peer.userId.isNotBlank() && peer.userId != uid) {
        "Select another user to chat with."
      }

      val isMyAccountBanned = verifyUserBanStatus(uid).getOrDefault(false)
      if (isMyAccountBanned) {
        return Result.failure(IllegalStateException("This account/chat is banned"))
      }
      val isPeerBanned = verifyUserBanStatus(peer.userId).getOrDefault(peer.banned)
      if (isPeerBanned) {
        return Result.failure(IllegalStateException("This account/chat is banned"))
      }

      val peerToken = "${peer.username.lowercase()}#${peer.usernameVersion.coerceAtLeast(1L)}"
      val myToken =
        myProfile?.let {
          "${it.username.lowercase()}#${it.usernameVersion.coerceAtLeast(1L)}"
        } ?: ""

      val roomRef = db.collection("chat_rooms").document(roomId)
      val existingSnap =
        runCatching { roomRef.get(Source.SERVER).await() }
          .getOrElse {
            runCatching {
              db.collection("chat_rooms")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
                .documents
                .firstOrNull { it.id == roomId }
            }.getOrNull()
          }
      if (existingSnap != null && existingSnap.exists()) {
        val room =
          existingSnap.toObject(
            ChatRoom::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        if (room != null) {
          if (enforceDuplicateHandleCheck) {
            val recordedToken = room.addedHandles[uid]
            if (recordedToken == peerToken || (recordedToken == null && peer.usernameVersion <= 1L)) {
              return Result.failure(
                IllegalStateException("@${peer.username} is already added in chat")
              )
            }
            val updatedHandles = room.addedHandles + (uid to peerToken)
            val reAddUpdates =
              mutableMapOf<String, Any>(
                "addedHandles" to updatedHandles,
                "title" to peer.displayName.take(60).ifBlank { "Direct Chat" },
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            peer.avatarUrl?.take(120_000)?.let { reAddUpdates["avatarUrl"] = it }
            initialNote?.trim()?.take(500)?.takeIf { it.isNotEmpty() }?.let { noteText ->
              reAddUpdates["lastMessageText"] = noteText
              reAddUpdates["lastMessageSenderName"] = "Chat Feed"
              reAddUpdates["lastMessageAt"] = FieldValue.serverTimestamp()
            }
            roomRef.update(reAddUpdates).await()
            val refreshed =
              roomRef
                .get()
                .await()
                .toObject(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: room.copy(addedHandles = updatedHandles, title = peer.displayName)
            unhideDeletedRoom(uid, refreshed.id)
            return Result.success(refreshed)
          }
          unhideDeletedRoom(uid, room.id)
          return Result.success(room)
        }
      }

      val initialHandles =
        buildMap {
          put(uid, peerToken)
          if (myToken.isNotBlank()) put(peer.userId, myToken)
        }
      val preview = initialNote?.trim()?.take(500)?.takeIf { it.isNotEmpty() } ?: "Say hello!"
      val payload =
        mapOf(
            "type" to ChatRoom.TYPE_DIRECT,
            "title" to peer.displayName.take(60).ifBlank { "Direct Chat" },
            "avatarUrl" to peer.avatarUrl?.take(120_000),
            "createdBy" to uid,
            "memberUids" to sorted,
            "visibility" to ChatRoom.VISIBILITY_PRIVATE,
            "addedHandles" to initialHandles,
            "lastMessageText" to preview,
            "lastMessageSenderName" to "Chat Feed",
            "lastMessageAt" to FieldValue.serverTimestamp(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
          .filterValues { it != null }

      roomRef.set(payload).await()
      val created =
        roomRef
          .get()
          .await()
          .toObject(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: ChatRoom(
            id = roomId,
            type = ChatRoom.TYPE_DIRECT,
            title = peer.displayName,
            avatarUrl = peer.avatarUrl,
            createdBy = uid,
            memberUids = sorted,
            visibility = ChatRoom.VISIBILITY_PRIVATE,
            addedHandles = initialHandles,
          )
      unhideDeletedRoom(uid, created.id)
      Result.success(created)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun createGroupRoom(
    userId: String,
    title: String,
    memberUids: List<String>,
    isPublicGroup: Boolean,
  ): Result<ChatRoom> {
    var path = "chat_rooms"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Session user changed." }
      val cleanTitle = title.trim().take(60)
      require(cleanTitle.isNotEmpty()) { "Group title cannot be empty." }
      val finalMembers = (listOf(uid) + memberUids).distinct().take(50)
      val visibility =
        if (isPublicGroup) ChatRoom.VISIBILITY_PUBLIC else ChatRoom.VISIBILITY_PRIVATE

      val roomRef = db.collection("chat_rooms").document()
      path = roomRef.path

      val payload =
        mapOf(
          "type" to ChatRoom.TYPE_GROUP,
          "title" to cleanTitle,
          "createdBy" to uid,
          "memberUids" to finalMembers,
          "visibility" to visibility,
          "lastMessageText" to "Group created! Start chatting.",
          "lastMessageSenderName" to "Chat Feed",
          "lastMessageAt" to FieldValue.serverTimestamp(),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      roomRef.set(payload).await()
      val created =
        roomRef
          .get()
          .await()
          .toObject(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: ChatRoom(
            id = roomRef.id,
            type = ChatRoom.TYPE_GROUP,
            title = cleanTitle,
            createdBy = uid,
            memberUids = finalMembers,
            visibility = visibility,
          )
      Result.success(created)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun postStatus(
    userId: String,
    authorName: String,
    authorAvatarUrl: String?,
    caption: String,
    moodTag: String?,
    mediaUri: String? = null,
    mediaType: String = StatusUpdate.MEDIA_NONE,
    cropZoom: Double = 1.0,
    fontPresetId: Int = 1,
  ): Result<Unit> {
    var path = "statuses"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Session user changed." }
      val cleanCaption = caption.trim().take(280)
      require(cleanCaption.isNotEmpty()) { "Story caption cannot be empty." }
      val cleanName = authorName.trim().take(50).ifEmpty { "Chat User" }
      val cleanMood = moodTag?.trim()?.take(30)?.takeIf { it.isNotEmpty() }
      val cleanMediaUri = mediaUri?.trim()?.take(120_000)?.takeIf { it.isNotEmpty() }
      val safeZoom = cropZoom.coerceIn(1.0, 2.5)

      val docRef = db.collection("statuses").document()
      path = docRef.path
      val payload =
        mapOf(
            "userId" to uid,
            "authorName" to cleanName,
            "authorAvatarUrl" to authorAvatarUrl?.trim()?.take(120_000)?.takeIf { it.isNotEmpty() },
            "caption" to cleanCaption,
            "moodTag" to cleanMood,
            "mediaUri" to cleanMediaUri,
            "mediaType" to mediaType,
            "cropZoom" to safeZoom,
            "viewCount" to 0L,
            "viewedBy" to emptyList<String>(),
            "fontPresetId" to fontPresetId,
            "visibility" to ChatRoom.VISIBILITY_PUBLIC,
            "createdAt" to FieldValue.serverTimestamp(),
          )
          .filterValues { it != null }
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun incrementStatusViewCount(statusId: String): Result<Unit> {
    val path = "statuses/$statusId"
    return try {
      val uid = requireUserId()
      require(statusId.isNotBlank())
      val docRef = db.collection("statuses").document(statusId)
      db.runTransaction { transaction ->
        val snapshot = transaction.get(docRef)
        if (!snapshot.exists()) return@runTransaction
        val authorId = snapshot.getString("userId")
        if (authorId == uid) return@runTransaction
        val existingViewers =
          (snapshot.get("viewedBy") as? List<*>?)
            ?.mapNotNull { it?.toString()?.trim() }
            ?.filter { it.isNotEmpty() && it != authorId }
            ?.distinct()
            .orEmpty()
        if (uid !in existingViewers) {
          val nextViewers = existingViewers + uid
          transaction.update(
            docRef,
            mapOf(
              "viewedBy" to nextViewers,
              "viewCount" to nextViewers.size.toLong(),
            ),
          )
        }
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteStatus(statusId: String): Result<Unit> {
    val path = "statuses/$statusId"
    return try {
      requireUserId()
      require(statusId.isNotBlank())
      db.collection("statuses").document(statusId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun logCall(
    userId: String,
    peerId: String,
    peerName: String,
    peerAvatarUrl: String?,
    callType: String,
    durationSeconds: Long = 0L,
    direction: String = CallLog.DIRECTION_OUTGOING,
    seen: Boolean = false,
    voiceCallId: String? = null,
    customDocId: String? = null,
  ): Result<String> {
    var path = "users/$userId/call_logs"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Session user changed." }
      val docRef =
        if (customDocId != null) {
          db.collection("users").document(uid).collection("call_logs").document(customDocId)
        } else {
          db.collection("users").document(uid).collection("call_logs").document()
        }
      path = docRef.path
      val payload =
        mapOf(
            "userId" to uid,
            "peerId" to peerId.take(128).ifBlank { "unknown" },
            "peerName" to peerName.trim().take(50).ifBlank { "Contact" },
            "peerAvatarUrl" to peerAvatarUrl?.trim()?.take(120_000)?.takeIf { it.isNotEmpty() },
            "callType" to callType,
            "direction" to direction,
            "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
            "seen" to seen,
            "voiceCallId" to voiceCallId?.trim()?.take(128)?.takeIf { it.isNotEmpty() },
            "createdAt" to FieldValue.serverTimestamp(),
          )
          .filterValues { it != null }
      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun markCallLogSeen(
    userId: String,
    logId: String,
    durationSeconds: Long? = null,
  ): Result<Unit> {
    val path = "users/$userId/call_logs/$logId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Session user changed." }
      val updates = mutableMapOf<String, Any>("seen" to true)
      if (durationSeconds != null) {
        updates["durationSeconds"] = durationSeconds.coerceIn(0L, 86400L)
      }
      db.collection("users").document(uid).collection("call_logs").document(logId).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  fun observeModerationReports(): Flow<List<ModerationReport>> = flow {
    val uid = requireUserId()
    if (!AdminConfig.isAdminEmail(auth.currentUser?.email)) {
      emit(emptyList())
      return@flow
    }
    val path = "reports"
    emitAll(
      db.collection(path)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(
              ModerationReport::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedByDescending { (it.updatedAt ?: it.createdAt ?: Timestamp(0, 0)).toDate().time }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  suspend fun submitReport(
    reporterName: String,
    reporterUsername: String?,
    targetUserId: String,
    targetDisplayName: String,
    targetUsername: String?,
    roomId: String?,
    reason: String,
  ): Result<Unit> {
    var path = "reports"
    return try {
      val uid = requireUserId()
      require(targetUserId.isNotBlank() && targetUserId != uid) {
        "Select another user or chat to report."
      }
      val cleanReason = reason.trim().take(400).ifEmpty { "Reported for policy violation" }
      val docRef = db.collection("reports").document()
      path = docRef.path
      val payload =
        mapOf(
            "reporterUid" to uid,
            "reporterName" to reporterName.trim().take(50).ifEmpty { "Chat User" },
            "reporterUsername" to
              reporterUsername?.trim()?.removePrefix("@")?.take(30)?.takeIf { it.isNotEmpty() },
            "targetUserId" to targetUserId.trim().take(128),
            "targetDisplayName" to targetDisplayName.trim().take(60).ifEmpty { "Reported User" },
            "targetUsername" to
              targetUsername?.trim()?.removePrefix("@")?.take(30)?.takeIf { it.isNotEmpty() },
            "roomId" to roomId?.trim()?.take(128)?.takeIf { it.isNotEmpty() },
            "reason" to cleanReason,
            "status" to ModerationReport.STATUS_PENDING,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
          .filterValues { it != null }
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun ignoreReport(reportId: String): Result<Unit> {
    val path = "reports/$reportId"
    return try {
      requireUserId()
      val reviewerEmail = auth.currentUser?.email
      require(AdminConfig.isAdminEmail(reviewerEmail)) {
        "Only authorized admin (${AdminConfig.ADMIN_EMAIL}) can ignore reports."
      }
      db.collection("reports")
        .document(reportId)
        .update(
          mapOf(
            "status" to ModerationReport.STATUS_IGNORED,
            "reviewedByEmail" to (reviewerEmail ?: AdminConfig.ADMIN_EMAIL),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun setUserBanStatus(
    targetUserId: String,
    banned: Boolean,
    reportId: String? = null,
    reason: String? = null,
  ): Result<Unit> {
    val path = "public_profiles/$targetUserId"
    return try {
      val uid = requireUserId()
      val reviewerEmail = auth.currentUser?.email
      require(AdminConfig.isAdminEmail(reviewerEmail)) {
        "Only authorized admin (${AdminConfig.ADMIN_EMAIL}) can ban or recover users."
      }
      val safeReviewerEmail = reviewerEmail ?: AdminConfig.ADMIN_EMAIL
      val cleanTargetId = targetUserId.trim().take(128)
      require(cleanTargetId.isNotBlank() && cleanTargetId != uid) {
        "Cannot ban your own account."
      }

      val targetProfileRef = db.collection("public_profiles").document(cleanTargetId)
      val targetProfileSnap = runCatching { targetProfileRef.get().await() }.getOrNull()
      val targetProfile =
        targetProfileSnap
          ?.takeIf { it.exists() }
          ?.toObject(
            PublicProfile::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )

      if (targetProfileSnap?.exists() == true) {
        targetProfileRef
          .update(
            mapOf(
              "banned" to banned,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }

      val bannedUserRef = db.collection("banned_users").document(cleanTargetId)
      if (banned) {
        val cleanReason =
          reason?.trim()?.take(400)?.takeIf { it.isNotEmpty() }
            ?: "Strictly suspended by moderation control panel"
        val banPayload =
          mapOf(
              "userId" to cleanTargetId,
              "displayName" to
                (targetProfile?.displayName?.takeIf { it.isNotBlank() }
                  ?: "Account ${cleanTargetId.take(8)}"),
              "username" to targetProfile?.username?.takeIf { it.isNotBlank() },
              "reason" to cleanReason,
              "bannedBy" to safeReviewerEmail.take(120),
              "bannedAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
            .filterValues { it != null }
        bannedUserRef.set(banPayload).await()
      } else {
        runCatching { bannedUserRef.delete().await() }
      }

      val nextStatus =
        if (banned) ModerationReport.STATUS_BANNED else ModerationReport.STATUS_RECOVERED
      val matchingReports =
        db.collection("reports").whereEqualTo("targetUserId", cleanTargetId).get().await()
      val reportIdsToUpdate =
        (matchingReports.documents.map { it.id } + listOfNotNull(reportId)).distinct()
      reportIdsToUpdate.forEach { id ->
        db.collection("reports")
          .document(id)
          .update(
            mapOf(
              "status" to nextStatus,
              "reviewedByEmail" to safeReviewerEmail,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  fun observeVoiceCalls(userId: String): Flow<List<VoiceCallSession>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user voice call observation." }
    val outgoing =
      db.collection("voice_calls")
        .whereEqualTo("callerUid", userId)
        .snapshots()
        .map { snap ->
          snap.toObjects(
            VoiceCallSession::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
    val incoming =
      db.collection("voice_calls")
        .whereEqualTo("calleeUid", userId)
        .snapshots()
        .map { snap ->
          snap.toObjects(
            VoiceCallSession::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }

    emitAll(
      combine(outgoing, incoming) { outList, inList ->
          (outList + inList)
            .distinctBy { it.id }
            .sortedByDescending {
              (it.updatedAt ?: it.createdAt ?: Timestamp(0, 0)).toDate().time
            }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.LIST, "voice_calls", uid)
          throw error
        }
    )
  }

  suspend fun startVoiceCall(
    userId: String,
    callerName: String,
    callerAvatarUrl: String?,
    peerId: String,
    peerName: String,
    peerAvatarUrl: String?,
    roomId: String,
  ): Result<VoiceCallSession> {
    var path = "voice_calls"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Session user changed." }
      require(peerId.isNotBlank() && peerId != uid) {
        "Select another user for a voice call."
      }
      runCatching {
        val existingCalls =
          db.collection("voice_calls")
            .whereEqualTo("callerUid", uid)
            .get()
            .await()
        existingCalls.documents.forEach { doc ->
          val st = doc.getString("status")
          if (st == VoiceCallSession.STATUS_RINGING || st == VoiceCallSession.STATUS_CONNECTED) {
            doc.reference.update(
              mapOf(
                "status" to VoiceCallSession.STATUS_ENDED,
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            ).await()
          }
        }
      }
      val docRef = db.collection("voice_calls").document()
      path = docRef.path
      val cleanCallerName = callerName.trim().take(50).ifEmpty { "Chat User" }
      val cleanPeerName = peerName.trim().take(50).ifEmpty { "Contact" }
      val payload =
        mapOf(
            "callerUid" to uid,
            "callerName" to cleanCallerName,
            "callerAvatarUrl" to callerAvatarUrl?.trim()?.take(120_000)?.takeIf { it.isNotEmpty() },
            "calleeUid" to peerId.trim().take(128),
            "calleeName" to cleanPeerName,
            "calleeAvatarUrl" to peerAvatarUrl?.trim()?.take(120_000)?.takeIf { it.isNotEmpty() },
            "roomId" to roomId.trim().take(128).ifEmpty { "voice_room" },
            "status" to VoiceCallSession.STATUS_RINGING,
            "callerMuted" to false,
            "calleeMuted" to false,
            "speakerOn" to false,
            "seenByCallee" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
          .filterValues { it != null }
      docRef.set(payload).await()
      val session =
        docRef
          .get()
          .await()
          .toObject(VoiceCallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: VoiceCallSession(
            id = docRef.id,
            callerUid = uid,
            callerName = cleanCallerName,
            callerAvatarUrl = callerAvatarUrl,
            calleeUid = peerId,
            calleeName = cleanPeerName,
            calleeAvatarUrl = peerAvatarUrl,
            roomId = roomId,
            status = VoiceCallSession.STATUS_RINGING,
            seenByCallee = false,
          )
      Result.success(session)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateVoiceCall(
    callId: String,
    status: String? = null,
    callerMuted: Boolean? = null,
    calleeMuted: Boolean? = null,
    speakerOn: Boolean? = null,
    seenByCallee: Boolean? = null,
  ): Result<Unit> {
    val path = "voice_calls/$callId"
    return try {
      requireUserId()
      require(callId.isNotBlank()) { "Call ID required." }
      val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
      if (status != null) updates["status"] = status
      if (callerMuted != null) updates["callerMuted"] = callerMuted
      if (calleeMuted != null) updates["calleeMuted"] = calleeMuted
      if (speakerOn != null) updates["speakerOn"] = speakerOn
      if (seenByCallee != null && seenByCallee) updates["seenByCallee"] = true
      db.collection("voice_calls").document(callId).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun setOfflinePresence(userId: String) {
    try {
      val uid = auth.currentUser?.uid ?: return
      if (uid != userId) return
      db.collection("public_profiles")
        .document(uid)
        .update(
          mapOf(
            "online" to false,
            "lastSeenAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "public_profiles/$userId")
    }
  }

  suspend fun setTypingStatus(roomId: String, isTyping: Boolean): Result<Unit> {
    return try {
      val uid = auth.currentUser?.uid ?: return Result.success(Unit)
      if (roomId.isBlank()) return Result.success(Unit)
      val typingValue: Any =
        if (isTyping) FieldValue.serverTimestamp() else FieldValue.delete()
      db.collection("chat_rooms")
        .document(roomId)
        .update(
          mapOf(
            "typingUsers.$uid" to typingValue,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private fun logStreamErrorIfActive(
    error: Throwable,
    operationType: OperationType,
    path: String,
    uid: String,
  ) {
    val firestoreError =
      generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    if (firestoreError == null && error is CancellationException) return
    if (auth.currentUser?.uid == uid) {
      handleFirestoreError(firestoreError ?: error, operationType, path)
    }
  }

  companion object {
    fun sanitizeIdSegment(raw: String): String =
      raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(50)

    fun directRoomIdFor(userA: String, userB: String): String {
      val sorted = listOf(userA, userB).sorted()
      return "dm_${sanitizeIdSegment(sorted[0])}_${sanitizeIdSegment(sorted[1])}".take(120)
    }
  }
}
