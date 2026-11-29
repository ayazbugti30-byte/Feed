package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserPrivate(
  @DocumentId val id: String = "",
  val userId: String = "",
  val email: String? = null,
  val notificationsEnabled: Boolean = false,
  val cameraPermissionEnabled: Boolean = false,
  val micPermissionEnabled: Boolean = false,
  val fingerprintLockEnabled: Boolean = false,
  val passkeyEnabled: Boolean = false,
  val appLockEnabled: Boolean = false,
  val appLockPin: String? = null,
  val accountPasswordHash: String? = null,
  val deletedRoomIds: List<String> = emptyList(),
  val blockedUserIds: List<String> = emptyList(),
  val renamedRooms: Map<String, String> = emptyMap(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AccountCredentialRecord(
  @DocumentId val id: String = "",
  val username: String = "",
  val ownerUid: String = "",
  val displayName: String = "",
  val dateOfBirth: String? = null,
  val bio: String? = null,
  val avatarUrl: String? = null,
  val bannerUrl: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val username: String = "",
  val usernameVersion: Long = 1L,
  val bio: String? = null,
  val avatarUrl: String? = null,
  val bannerUrl: String? = null,
  val dateOfBirth: String? = null,
  val verified: Boolean = false,
  val banned: Boolean = false,
  val online: Boolean = true,
  val discoverable: Boolean = true,
  @ServerTimestamp val lastSeenAt: Timestamp? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatRoom(
  @DocumentId val id: String = "",
  val type: String = TYPE_DIRECT,
  val title: String = "",
  val avatarUrl: String? = null,
  val createdBy: String = "",
  val memberUids: List<String> = emptyList(),
  val visibility: String = VISIBILITY_PRIVATE,
  val addedHandles: Map<String, String> = emptyMap(),
  val typingUsers: Map<String, Timestamp?> = emptyMap(),
  val lastMessageText: String? = null,
  val lastMessageSenderName: String? = null,
  @ServerTimestamp val lastMessageAt: Timestamp? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  companion object {
    const val TYPE_DIRECT = "DIRECT"
    const val TYPE_GROUP = "GROUP"
    const val TYPE_GLOBAL = "GLOBAL"
    const val VISIBILITY_PUBLIC = "PUBLIC"
    const val VISIBILITY_PRIVATE = "PRIVATE"
    const val GLOBAL_ROOM_ID = "global_community"
    const val ADMIN_ALERTS_ROOM_ID = "admin_moderation_alerts"
  }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
  @DocumentId val id: String = "",
  val roomId: String = "",
  val senderId: String = "",
  val senderName: String = "",
  val senderAvatarUrl: String? = null,
  val text: String = "",
  val messageType: String = TYPE_TEXT,
  val audioBase64: String? = null,
  val audioDurationMs: Long = 0L,
  val replyToMessageId: String? = null,
  val replyToSenderName: String? = null,
  val replyToText: String? = null,
  val replyToMessageType: String? = null,
  val edited: Boolean = false,
  val readBy: List<String> = emptyList(),
  val roomVisibility: String = ChatRoom.VISIBILITY_PRIVATE,
  val memberUids: List<String> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  companion object {
    const val TYPE_TEXT = "TEXT"
    const val TYPE_PHOTO_NOTE = "PHOTO_NOTE"
    const val TYPE_VOICE = "VOICE"
  }
}

@Keep
@IgnoreExtraProperties
data class MessageReaction(
  @DocumentId val id: String = "",
  val messageId: String = "",
  val roomId: String = "",
  val userId: String = "",
  val userName: String = "",
  val emoji: String = "",
  val roomVisibility: String = ChatRoom.VISIBILITY_PRIVATE,
  val memberUids: List<String> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StatusUpdate(
  @DocumentId val id: String = "",
  val userId: String = "",
  val authorName: String = "",
  val authorAvatarUrl: String? = null,
  val caption: String = "",
  val moodTag: String? = null,
  val mediaUri: String? = null,
  val mediaType: String = MEDIA_NONE,
  val cropZoom: Double = 1.0,
  val viewCount: Long = 0L,
  val viewedBy: List<String> = emptyList(),
  val fontPresetId: Int = 1,
  val visibility: String = ChatRoom.VISIBILITY_PUBLIC,
  @ServerTimestamp val createdAt: Timestamp? = null,
) {
  companion object {
    const val MEDIA_NONE = "NONE"
    const val MEDIA_IMAGE = "IMAGE"
    const val MEDIA_VIDEO = "VIDEO"
  }
}

@Keep
@IgnoreExtraProperties
data class CallLog(
  @DocumentId val id: String = "",
  val userId: String = "",
  val peerId: String = "",
  val peerName: String = "",
  val peerAvatarUrl: String? = null,
  val callType: String = CALL_VOICE,
  val direction: String = DIRECTION_OUTGOING,
  val durationSeconds: Long = 0L,
  val seen: Boolean = false,
  val voiceCallId: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
) {
  companion object {
    const val CALL_VOICE = "VOICE"
    const val CALL_VIDEO = "VIDEO"
    const val DIRECTION_OUTGOING = "OUTGOING"
    const val DIRECTION_INCOMING = "INCOMING"
  }
}

data class PendingOnboardingProfile(
  val fullName: String? = null,
  val username: String? = null,
  val dateOfBirth: String? = null,
  val appLockPin: String? = null,
  val isReturningLogin: Boolean = false,
)

object AdminConfig {
  const val ADMIN_EMAIL = "ayazbugti100@gmail.com"
  const val ADMIN_IDENTIFIER = "Ayaz Bugti 100"
  const val ADMIN_DISPLAY_NAME = "Ayaz Bugti"
  const val ADMIN_HANDLE = "ayaz_bugti"

  fun isAdminEmail(email: String?): Boolean =
    email?.trim()?.equals(ADMIN_EMAIL, ignoreCase = true) == true

  fun hasExclusiveBlueTick(
    verified: Boolean = false,
    username: String? = null,
    email: String? = null,
  ): Boolean =
    verified ||
      isAdminEmail(email) ||
      username?.trim()?.removePrefix("@")?.equals(ADMIN_HANDLE, ignoreCase = true) == true
}

@Keep
@IgnoreExtraProperties
data class ModerationReport(
  @DocumentId val id: String = "",
  val reporterUid: String = "",
  val reporterName: String = "",
  val reporterUsername: String? = null,
  val targetUserId: String = "",
  val targetDisplayName: String = "",
  val targetUsername: String? = null,
  val roomId: String? = null,
  val reason: String = "",
  val status: String = STATUS_PENDING,
  val reviewedByEmail: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  companion object {
    const val STATUS_PENDING = "PENDING"
    const val STATUS_IGNORED = "IGNORED"
    const val STATUS_BANNED = "BANNED"
    const val STATUS_RECOVERED = "RECOVERED"
  }
}

@Keep
@IgnoreExtraProperties
data class VoiceCallSession(
  @DocumentId val id: String = "",
  val callerUid: String = "",
  val callerName: String = "",
  val callerAvatarUrl: String? = null,
  val calleeUid: String = "",
  val calleeName: String = "",
  val calleeAvatarUrl: String? = null,
  val roomId: String = "",
  val status: String = STATUS_RINGING,
  val callerMuted: Boolean = false,
  val calleeMuted: Boolean = false,
  val speakerOn: Boolean = false,
  val seenByCallee: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  companion object {
    const val STATUS_RINGING = "RINGING"
    const val STATUS_CONNECTED = "CONNECTED"
    const val STATUS_DECLINED = "DECLINED"
    const val STATUS_ENDED = "ENDED"
  }
}

@Keep
@IgnoreExtraProperties
data class BannedUserRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val username: String? = null,
  val reason: String? = null,
  val bannedBy: String? = null,
  @ServerTimestamp val bannedAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)
