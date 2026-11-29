package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.MessageRepository
import com.example.data.model.ChatMessage
import com.example.data.model.ChatRoom
import com.example.data.model.MessageReaction
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MessageCollectionTarget(
  val collectionPath: String,
  val roomId: String,
  val visibility: String,
  val memberUids: List<String>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
  private val messageRepository: MessageRepository,
  val currentUserId: String,
) : ViewModel() {

  private val _target = MutableStateFlow<MessageCollectionTarget?>(null)
  val target: StateFlow<MessageCollectionTarget?> = _target.asStateFlow()

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  val messages: StateFlow<UiState<List<ChatMessage>>> =
    _target
      .flatMapLatest { currentTarget ->
        if (currentTarget == null) {
          flowOf(UiState.Success(emptyList()))
        } else {
          messageRepository
            .observeMessages(
              collectionPath = currentTarget.collectionPath,
              roomVisibility = currentTarget.visibility,
              userId = currentUserId,
            )
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
            .catch { error ->
              val firestoreError =
                generateSequence(error) { it.cause }
                  .filterIsInstance<FirebaseFirestoreException>()
                  .firstOrNull()
              if (firestoreError == null && error is CancellationException) throw error
              val rootError = firestoreError ?: error
              Log.w(TAG, "Failed to stream messages", rootError)
              emit(UiState.Error(rootError.localizedMessage ?: "Failed to load messages"))
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val reactionsByMessageId: StateFlow<Map<String, List<MessageReaction>>> =
    _target
      .flatMapLatest { currentTarget ->
        if (currentTarget == null) {
          flowOf(emptyMap())
        } else {
          val messageIdsFlow =
            messages
              .map { state ->
                (state as? UiState.Success)?.data?.map { it.id }.orEmpty()
              }
              .distinctUntilChanged()
          messageRepository
            .observeReactionsForMessages(
              collectionPath = currentTarget.collectionPath,
              roomVisibility = currentTarget.visibility,
              userId = currentUserId,
              messageIdsFlow = messageIdsFlow,
            )
            .catch { error ->
              val firestoreError =
                generateSequence(error) { it.cause }
                  .filterIsInstance<FirebaseFirestoreException>()
                  .firstOrNull()
              if (firestoreError == null && error is CancellationException) throw error
              emit(emptyMap())
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyMap(),
      )

  fun bindToRoom(room: ChatRoom?) {
    _target.value =
      room?.let {
        MessageCollectionTarget(
          collectionPath = "chat_rooms/${it.id}/messages",
          roomId = it.id,
          visibility = it.visibility,
          memberUids = it.memberUids,
        )
      }
  }

  fun bindToCollection(
    collectionPath: String,
    roomId: String,
    visibility: String,
    memberUids: List<String>,
  ) {
    _target.value =
      MessageCollectionTarget(
        collectionPath = collectionPath,
        roomId = roomId,
        visibility = visibility,
        memberUids = memberUids,
      )
  }

  fun sendMessage(
    collectionPath: String,
    text: String,
    senderName: String,
    senderAvatarUrl: String? = null,
    roomVisibility: String = _target.value?.visibility ?: ChatRoom.VISIBILITY_PRIVATE,
    memberUids: List<String> = _target.value?.memberUids ?: listOf(currentUserId),
    messageType: String = ChatMessage.TYPE_TEXT,
    audioBase64: String? = null,
    audioDurationMs: Long? = null,
    replyToMessageId: String? = null,
    replyToSenderName: String? = null,
    replyToText: String? = null,
    replyToMessageType: String? = null,
  ) {
    viewModelScope.launch {
      messageRepository
        .sendMessage(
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
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Message failed to send"
        }
    }
  }

  fun sendMessageToActiveRoom(
    text: String,
    senderName: String,
    senderAvatarUrl: String? = null,
    messageType: String = ChatMessage.TYPE_TEXT,
    audioBase64: String? = null,
    audioDurationMs: Long? = null,
    replyToMessageId: String? = null,
    replyToSenderName: String? = null,
    replyToText: String? = null,
    replyToMessageType: String? = null,
  ) {
    val active = _target.value ?: return
    sendMessage(
      collectionPath = active.collectionPath,
      text = text,
      senderName = senderName,
      senderAvatarUrl = senderAvatarUrl,
      roomVisibility = active.visibility,
      memberUids = active.memberUids,
      messageType = messageType,
      audioBase64 = audioBase64,
      audioDurationMs = audioDurationMs,
      replyToMessageId = replyToMessageId,
      replyToSenderName = replyToSenderName,
      replyToText = replyToText,
      replyToMessageType = replyToMessageType,
    )
  }

  fun updateMessage(messageId: String, newText: String) {
    val active = _target.value ?: return
    viewModelScope.launch {
      messageRepository
        .updateMessage(active.collectionPath, messageId, newText)
        .onSuccess { _feedbackMessage.value = "Message updated" }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Could not update message"
        }
    }
  }

  fun deleteMessage(messageId: String) {
    val active = _target.value ?: return
    viewModelScope.launch {
      messageRepository
        .deleteMessage(active.collectionPath, messageId)
        .onSuccess { _feedbackMessage.value = "Message deleted" }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Could not delete message"
        }
    }
  }

  fun markMessagesAsRead(messageIds: List<String>) {
    val active = _target.value ?: return
    if (messageIds.isEmpty()) return
    viewModelScope.launch {
      messageRepository.markMessagesAsRead(active.collectionPath, messageIds)
    }
  }

  fun toggleReaction(message: ChatMessage, emoji: String, userName: String) {
    val active = _target.value ?: return
    viewModelScope.launch {
      messageRepository
        .toggleMessageReaction(
          collectionPath = active.collectionPath,
          messageId = message.id,
          emoji = emoji,
          userName = userName,
          roomVisibility = active.visibility,
          memberUids = active.memberUids,
        )
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Failed to update reaction"
        }
    }
  }

  fun clearFeedback() {
    _feedbackMessage.value = null
  }

  private companion object {
    const val TAG = "ChatViewModel"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
