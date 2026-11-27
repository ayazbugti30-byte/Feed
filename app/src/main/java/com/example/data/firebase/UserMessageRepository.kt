package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.ChatRoom
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Repository dedicated to full CRUD operations and real-time snapshot listeners
 * for user messages stored in Firestore under `/chat_rooms/{roomId}/messages/{messageId}`.
 */
class UserMessageRepository(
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

  /**
   * CREATE: Adds a new message to `/chat_rooms/{roomId}/messages` and updates the parent room preview.
   * Returns the generated Firestore document ID on success.
   */
  suspend fun createMessage(
    room: ChatRoom,
    senderName: String,
    senderAvatarUrl: String?,
    text: String,
    messageType: String = ChatMessage.TYPE_TEXT,
  ): Result<String> {
    var path = "chat_rooms/${room.id}/messages"
    return try {
      val uid = requireUserId()
      require(room.id.isNotBlank()) { "Room ID must not be blank." }
      val cleanText = text.trim().take(1000)
      require(cleanText.isNotEmpty()) { "Message text cannot be empty." }
      val cleanSenderName = senderName.trim().take(50).ifEmpty { "Chat User" }
      val safeMembers = room.memberUids.ifEmpty { listOf(uid) }.take(50)

      val msgRef =
        db.collection("chat_rooms").document(room.id).collection("messages").document()
      path = msgRef.path

      val payload =
        mapOf(
            "roomId" to room.id,
            "senderId" to uid,
            "senderName" to cleanSenderName,
            "senderAvatarUrl" to senderAvatarUrl?.trim()?.take(120_000)?.takeIf { it.isNotEmpty() },
            "text" to cleanText,
            "messageType" to messageType,
            "edited" to false,
            "readBy" to listOf(uid),
            "roomVisibility" to room.visibility,
            "memberUids" to safeMembers,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
          .filterValues { it != null }

      msgRef.set(payload).await()

      db.collection("chat_rooms")
        .document(room.id)
        .update(
          mapOf(
            "lastMessageText" to cleanText.take(500),
            "lastMessageSenderName" to cleanSenderName,
            "lastMessageAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      Result.success(msgRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  /**
   * READ (Real-time Collection Listener): Streams live message updates for a room,
   * aligned with `firestore.rules` visibility and membership predicates.
   */
  fun observeMessages(
    roomId: String,
    roomVisibility: String,
    userId: String,
  ): Flow<List<ChatMessage>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user message observation." }
    require(roomId.isNotBlank()) { "Room ID must not be blank." }
    val path = "chat_rooms/$roomId/messages"

    val query =
      if (roomVisibility == ChatRoom.VISIBILITY_PUBLIC) {
        db.collection("chat_rooms")
          .document(roomId)
          .collection("messages")
          .whereEqualTo("roomVisibility", ChatRoom.VISIBILITY_PUBLIC)
      } else {
        db.collection("chat_rooms")
          .document(roomId)
          .collection("messages")
          .whereArrayContains("memberUids", userId)
      }

    emitAll(
      query
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(
              ChatMessage::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedBy { (it.createdAt ?: Timestamp(Long.MAX_VALUE / 1000, 0)).toDate().time }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  /**
   * READ (Real-time Single-Document Listener): Observes live updates for a specific message.
   */
  fun observeMessage(roomId: String, messageId: String): Flow<ChatMessage?> = flow {
    val uid = requireUserId()
    require(roomId.isNotBlank() && messageId.isNotBlank()) { "Room and message IDs required." }
    val path = "chat_rooms/$roomId/messages/$messageId"
    emitAll(
      db.collection("chat_rooms")
        .document(roomId)
        .collection("messages")
        .document(messageId)
        .snapshots()
        .map { snapshot ->
          snapshot.toObject(
            ChatMessage::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.GET, path, uid)
          throw error
        }
    )
  }

  /**
   * READ (One-shot): Fetches a single message document by ID.
   */
  suspend fun getMessage(roomId: String, messageId: String): Result<ChatMessage?> {
    val path = "chat_rooms/$roomId/messages/$messageId"
    return try {
      requireUserId()
      require(roomId.isNotBlank() && messageId.isNotBlank()) { "Room and message IDs required." }
      val snap =
        db.collection("chat_rooms")
          .document(roomId)
          .collection("messages")
          .document(messageId)
          .get()
          .await()
      val msg =
        snap.toObject(
          ChatMessage::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
      Result.success(msg)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  /**
   * UPDATE: Performs a partial update on an existing message's text, preserving immutable
   * metadata (`roomId`, `senderId`, `createdAt`, `roomVisibility`, `memberUids`).
   */
  suspend fun updateMessage(
    roomId: String,
    messageId: String,
    newText: String,
  ): Result<Unit> {
    val path = "chat_rooms/$roomId/messages/$messageId"
    return try {
      requireUserId()
      require(roomId.isNotBlank() && messageId.isNotBlank()) { "Room and message IDs required." }
      val cleanText = newText.trim().take(1000)
      require(cleanText.isNotEmpty()) { "Updated message text cannot be empty." }

      db.collection("chat_rooms")
        .document(roomId)
        .collection("messages")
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

  /**
   * DELETE: Deletes a message sent by the authenticated user.
   */
  suspend fun deleteMessage(roomId: String, messageId: String): Result<Unit> {
    val path = "chat_rooms/$roomId/messages/$messageId"
    return try {
      requireUserId()
      require(roomId.isNotBlank() && messageId.isNotBlank()) { "Room and message IDs required." }
      db.collection("chat_rooms")
        .document(roomId)
        .collection("messages")
        .document(messageId)
        .delete()
        .await()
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
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) return
    if (auth.currentUser?.uid == uid) {
      handleFirestoreError(firestoreError ?: error, operationType, path)
    }
  }
}
