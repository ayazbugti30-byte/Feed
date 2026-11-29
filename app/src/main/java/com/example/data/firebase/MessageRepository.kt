package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.ChatRoom
import com.example.data.model.MessageReaction
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Repository leveraging Firestore collections for real-time message streaming via callbackFlow
 * and CRUD operations including adding new message documents.
 */
class MessageRepository(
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
      ?: throw IllegalStateException("User must be signed in with Google before accessing messages.")
  }

  private fun extractRoomId(collectionPath: String): String {
    val segments = collectionPath.trim('/').split('/')
    require(segments.size == 3 && segments[0] == "chat_rooms" && segments[2] == "messages") {
      "Messages collectionPath must target chat_rooms/{roomId}/messages."
    }
    return segments[1]
  }

  fun observeMessages(
    collectionPath: String,
    roomVisibility: String,
    userId: String,
  ): Flow<List<ChatMessage>> = callbackFlow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user message stream observation." }
    extractRoomId(collectionPath)

    val collectionRef = db.collection(collectionPath)
    val query =
      if (roomVisibility == ChatRoom.VISIBILITY_PUBLIC) {
        collectionRef.whereEqualTo("roomVisibility", ChatRoom.VISIBILITY_PUBLIC)
      } else {
        collectionRef.whereArrayContains("memberUids", userId)
      }

    val registration =
      query.addSnapshotListener { snapshot, error ->
        if (error != null) {
          logStreamErrorIfActive(error, OperationType.LIST, collectionPath, uid)
          close(error)
          return@addSnapshotListener
        }
        val list =
          snapshot
            ?.toObjects(
              ChatMessage::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            ?.sortedBy { (it.createdAt ?: Timestamp(Long.MAX_VALUE / 1000, 0)).toDate().time }
            .orEmpty()
        trySend(list)
      }

    awaitClose { registration.remove() }
  }

  /**
   * Directly uses Firestore's collection().addSnapshotListener to expose a callbackFlow of messages.
   */
  fun getMessagesFlow(
    collectionPath: String = "chat_rooms/global_community/messages"
  ): Flow<List<ChatMessage>> = callbackFlow {
    val registration = db.collection(collectionPath).addSnapshotListener { snapshot, error ->
      if (error != null) {
        close(error)
        return@addSnapshotListener
      }
      val messages = snapshot
        ?.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        ?.sortedBy { (it.createdAt ?: Timestamp(Long.MAX_VALUE / 1000, 0)).toDate().time }
        .orEmpty()
      trySend(messages)
    }
    awaitClose { registration.remove() }
  }

  /**
   * Observes emoji reactions stored in `chat_rooms/{roomId}/messages/{messageId}/reactions`
   * subcollections for active messages in real time.
   */
  fun observeReactionsForMessages(
    collectionPath: String,
    roomVisibility: String,
    userId: String,
    messageIdsFlow: Flow<List<String>>,
  ): Flow<Map<String, List<MessageReaction>>> = callbackFlow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user reaction stream observation." }
    extractRoomId(collectionPath)

    val normalizedCollection = collectionPath.trimEnd('/')
    val listeners = mutableMapOf<String, ListenerRegistration>()
    val reactionsMap = ConcurrentHashMap<String, List<MessageReaction>>()

    val collectorJob = launch {
      messageIdsFlow.collect { rawIds ->
        val targetIds = rawIds.filter { it.isNotBlank() }.distinct().takeLast(60).toSet()
        val staleIds = listeners.keys.filter { it !in targetIds }
        staleIds.forEach { msgId ->
          listeners.remove(msgId)?.remove()
          reactionsMap.remove(msgId)
        }

        targetIds.forEach { msgId ->
          if (!listeners.containsKey(msgId)) {
            val reactionsPath = "$normalizedCollection/$msgId/reactions"
            val subColRef = db.collection(reactionsPath)
            val query =
              if (roomVisibility == ChatRoom.VISIBILITY_PUBLIC) {
                subColRef.whereEqualTo("roomVisibility", ChatRoom.VISIBILITY_PUBLIC)
              } else {
                subColRef.whereArrayContains("memberUids", userId)
              }
            val registration =
              query.addSnapshotListener { snapshot, error ->
                if (error != null) {
                  logStreamErrorIfActive(error, OperationType.LIST, reactionsPath, uid)
                  return@addSnapshotListener
                }
                val list =
                  snapshot
                    ?.toObjects(
                      MessageReaction::class.java,
                      DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                    ?.sortedBy { (it.createdAt ?: Timestamp(0, 0)).toDate().time }
                    .orEmpty()
                if (list.isEmpty()) {
                  reactionsMap.remove(msgId)
                } else {
                  reactionsMap[msgId] = list
                }
                trySend(reactionsMap.toMap())
              }
            listeners[msgId] = registration
          }
        }
        trySend(reactionsMap.toMap())
      }
    }

    awaitClose {
      collectorJob.cancel()
      listeners.values.forEach { it.remove() }
      listeners.clear()
    }
  }

  /**
   * Adds, updates, or removes the user's emoji reaction inside
   * `chat_rooms/{roomId}/messages/{messageId}/reactions/{userId}`.
   */
  suspend fun toggleMessageReaction(
    collectionPath: String,
    messageId: String,
    emoji: String,
    userName: String,
    roomVisibility: String,
    memberUids: List<String>,
  ): Result<Unit> {
    val path = "${collectionPath.trimEnd('/')}/$messageId/reactions"
    return try {
      val uid = requireUserId()
      val roomId = extractRoomId(collectionPath)
      require(messageId.isNotBlank()) { "Message ID is required." }
      val cleanEmoji = emoji.trim().take(16)
      require(cleanEmoji.isNotEmpty()) { "Emoji is required." }
      val cleanName = userName.trim().take(50).ifEmpty { "Chat User" }
      val safeMembers = memberUids.ifEmpty { listOf(uid) }.distinct().take(50)

      val reactionRef = db.collection(path).document(uid)
      val existing = reactionRef.get().await()
      if (existing.exists()) {
        val currentEmoji = existing.getString("emoji")
        if (currentEmoji == cleanEmoji) {
          reactionRef.delete().await()
        } else {
          reactionRef
            .update(
              mapOf(
                "emoji" to cleanEmoji,
                "userName" to cleanName,
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            )
            .await()
        }
      } else {
        reactionRef
          .set(
            mapOf(
              "messageId" to messageId,
              "roomId" to roomId,
              "userId" to uid,
              "userName" to cleanName,
              "emoji" to cleanEmoji,
              "roomVisibility" to roomVisibility,
              "memberUids" to safeMembers,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  /**
   * Adds new message document using a raw Map<String, Any>.
   */
  suspend fun sendMessage(data: Map<String, Any>): Result<String> {
    val collectionPath = data["collectionPath"] as? String
      ?: (data["roomId"] as? String)?.let { "chat_rooms/$it/messages" }
      ?: "chat_rooms/global_community/messages"
    return sendMessage(collectionPath, data)
  }

  suspend fun sendMessage(collectionPath: String, data: Map<String, Any>): Result<String> {
    return try {
      val uid = requireUserId()
      val roomId = (data["roomId"] as? String)?.takeIf { it.isNotBlank() } ?: extractRoomId(collectionPath)
      val mutableData = data.toMutableMap()
      mutableData.remove("collectionPath")
      mutableData.putIfAbsent("roomId", roomId)
      mutableData.putIfAbsent("senderId", uid)
      mutableData.putIfAbsent("senderName", auth.currentUser?.displayName?.take(50) ?: "Chat User")
      mutableData.putIfAbsent("messageType", ChatMessage.TYPE_TEXT)
      mutableData.putIfAbsent("edited", false)
      mutableData.putIfAbsent(
        "roomVisibility",
        if (roomId == ChatRoom.GLOBAL_ROOM_ID) ChatRoom.VISIBILITY_PUBLIC else ChatRoom.VISIBILITY_PRIVATE,
      )
      mutableData.putIfAbsent("memberUids", listOf(uid))
      mutableData.putIfAbsent("readBy", listOf(uid))
      if (!mutableData.containsKey("createdAt")) {
        mutableData["createdAt"] = FieldValue.serverTimestamp()
      }
      if (!mutableData.containsKey("updatedAt")) {
        mutableData["updatedAt"] = FieldValue.serverTimestamp()
      }
      val docRef = db.collection(collectionPath).add(mutableData).await()
      val text = (mutableData["text"] as? String)?.take(500) ?: ""
      val senderName = (mutableData["senderName"] as? String)?.take(60) ?: "Chat User"
      db.collection("chat_rooms")
        .document(roomId)
        .update(
          mapOf(
            "lastMessageText" to text,
            "lastMessageSenderName" to senderName,
            "lastMessageAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, collectionPath)
      Result.failure(e)
    }
  }

  suspend fun addMessage(
    collectionPath: String,
    roomVisibility: String,
    memberUids: List<String>,
    senderName: String,
    senderAvatarUrl: String?,
    text: String,
    messageType: String = ChatMessage.TYPE_TEXT,
    audioBase64: String? = null,
    audioDurationMs: Long? = null,
    replyToMessageId: String? = null,
    replyToSenderName: String? = null,
    replyToText: String? = null,
    replyToMessageType: String? = null,
  ): Result<String> =
    sendMessage(
      collectionPath = collectionPath,
      roomVisibility = roomVisibility,
      memberUids = memberUids,
      senderName = senderName,
      senderAvatarUrl = senderAvatarUrl,
      text = text,
      messageType = messageType,
      audioBase64 = audioBase64,
      audioDurationMs = audioDurationMs,
      replyToMessageId = replyToMessageId,
      replyToSenderName = replyToSenderName,
      replyToText = replyToText,
      replyToMessageType = replyToMessageType,
    )

  suspend fun sendMessage(
    collectionPath: String,
    roomVisibility: String,
    memberUids: List<String>,
    senderName: String,
    senderAvatarUrl: String?,
    text: String,
    messageType: String = ChatMessage.TYPE_TEXT,
    audioBase64: String? = null,
    audioDurationMs: Long? = null,
    replyToMessageId: String? = null,
    replyToSenderName: String? = null,
    replyToText: String? = null,
    replyToMessageType: String? = null,
  ): Result<String> {
    var path = collectionPath
    return try {
      val uid = requireUserId()
      val roomId = extractRoomId(collectionPath)
      val cleanText = text.trim().take(1000)
      require(cleanText.isNotEmpty()) { "Message text cannot be empty." }
      val cleanSenderName = senderName.trim().take(50).ifEmpty { "Chat User" }
      val safeMembers = memberUids.ifEmpty { listOf(uid) }.take(50)
      val cleanAudio = audioBase64?.trim()?.take(160_000)?.takeIf { it.isNotEmpty() }
      val cleanDuration = audioDurationMs?.coerceIn(0L, 60_000L)
      val cleanReplyId = replyToMessageId?.trim()?.take(128)?.takeIf { it.isNotEmpty() }
      val cleanReplySender = replyToSenderName?.trim()?.take(50)?.takeIf { it.isNotEmpty() }
      val cleanReplyText = replyToText?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
      val cleanReplyType =
        replyToMessageType?.takeIf {
          it == ChatMessage.TYPE_TEXT ||
            it == ChatMessage.TYPE_PHOTO_NOTE ||
            it == ChatMessage.TYPE_VOICE
        }

      val payload =
        mapOf(
            "roomId" to roomId,
            "senderId" to uid,
            "senderName" to cleanSenderName,
            "senderAvatarUrl" to senderAvatarUrl?.trim()?.take(120_000)?.takeIf { it.isNotEmpty() },
            "text" to cleanText,
            "messageType" to messageType,
            "audioBase64" to cleanAudio,
            "audioDurationMs" to cleanDuration,
            "replyToMessageId" to cleanReplyId,
            "replyToSenderName" to cleanReplySender,
            "replyToText" to cleanReplyText,
            "replyToMessageType" to cleanReplyType,
            "edited" to false,
            "readBy" to listOf(uid),
            "roomVisibility" to roomVisibility,
            "memberUids" to safeMembers,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
          .filterValues { it != null }

      val docRef = db.collection(collectionPath).add(payload).await()
      path = docRef.path

      db.collection("chat_rooms")
        .document(roomId)
        .update(
          mapOf(
            "lastMessageText" to cleanText.take(500),
            "lastMessageSenderName" to cleanSenderName,
            "lastMessageAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateMessage(
    collectionPath: String,
    messageId: String,
    newText: String,
  ): Result<Unit> {
    val path = "${collectionPath.trimEnd('/')}/$messageId"
    return try {
      requireUserId()
      extractRoomId(collectionPath)
      require(messageId.isNotBlank()) { "Message ID is required." }
      val cleanText = newText.trim().take(1000)
      require(cleanText.isNotEmpty()) { "Updated message text cannot be empty." }

      db.collection(collectionPath)
        .document(messageId)
        .update(
          mapOf(
            "text" to cleanText,
            "edited" to true,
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

  suspend fun markMessagesAsRead(
    collectionPath: String,
    messageIds: List<String>,
  ): Result<Unit> {
    return try {
      val uid = requireUserId()
      extractRoomId(collectionPath)
      val distinctIds = messageIds.distinct().take(50)
      if (distinctIds.isEmpty()) return Result.success(Unit)
      val collectionRef = db.collection(collectionPath)
      distinctIds.forEach { msgId ->
        runCatching {
          collectionRef
            .document(msgId)
            .update(
              mapOf(
                "readBy" to FieldValue.arrayUnion(uid),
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
      Result.failure(e)
    }
  }

  suspend fun deleteMessage(
    collectionPath: String,
    messageId: String,
  ): Result<Unit> {
    val path = "${collectionPath.trimEnd('/')}/$messageId"
    return try {
      val uid = requireUserId()
      val roomId = extractRoomId(collectionPath)
      require(messageId.isNotBlank()) { "Message ID is required." }
      runCatching {
        db.collection("${collectionPath.trimEnd('/')}/$messageId/reactions")
          .document(uid)
          .delete()
          .await()
      }
      db.collection(collectionPath).document(messageId).delete().await()

      // Refresh room last message preview cleanly if readable
      runCatching {
        val roomRef = db.collection("chat_rooms").document(roomId)
        val roomSnap = roomRef.get().await()
        val visibility = roomSnap.getString("visibility") ?: ChatRoom.VISIBILITY_PRIVATE
        val query =
          if (visibility == ChatRoom.VISIBILITY_PUBLIC) {
            db.collection(collectionPath).whereEqualTo("roomVisibility", ChatRoom.VISIBILITY_PUBLIC)
          } else {
            db.collection(collectionPath).whereArrayContains("memberUids", uid)
          }
        val latest =
          query
            .get()
            .await()
            .toObjects(
              ChatMessage::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .maxByOrNull { (it.createdAt ?: Timestamp(0, 0)).toDate().time }
        roomRef
          .update(
            mapOf(
              "lastMessageText" to (latest?.text?.take(500) ?: "Message deleted"),
              "lastMessageSenderName" to (latest?.senderName?.take(60) ?: "Chat Feed"),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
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
}
