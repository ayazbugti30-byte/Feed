package com.example.data.firebase

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.ChatRoom
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Permanently locked Firebase + Live Sync module bound to the provisioned
 * named Firestore database in firebase_applet_config.xml and real-time
 * Android network state monitoring via ACCESS_NETWORK_STATE.
 */
object FirebaseLockModule {

  @Volatile private var lockedDbInstance: FirebaseFirestore? = null

  fun lockedDatabase(context: Context): FirebaseFirestore {
    lockedDbInstance?.let { return it }
    return synchronized(this) {
      lockedDbInstance
        ?: run {
          val appContext = context.applicationContext
          val databaseId = appContext.getString(R.string.firestore_database_id)
          val instance = FirebaseFirestore.getInstance(databaseId)
          try {
            instance.firestoreSettings = firestoreSettings {
              setLocalCacheSettings(persistentCacheSettings {})
            }
          } catch (_: IllegalStateException) {
            // Firestore settings already locked after first use
          }
          lockedDbInstance = instance
          instance
        }
    }
  }

  private fun normalizeMessagesCollectionPath(roomPath: String): String {
    val clean = roomPath.trim('/').removePrefix("rooms/").removePrefix("chat_rooms/")
    val roomId = clean.substringBefore('/').ifBlank { ChatRoom.GLOBAL_ROOM_ID }
    return "chat_rooms/$roomId/messages"
  }

  suspend fun sendLiveMessage(
    context: Context,
    roomPath: String,
    senderName: String,
    text: String,
    senderAvatarUrl: String? = null,
    roomVisibility: String = ChatRoom.VISIBILITY_PUBLIC,
    memberUids: List<String> = emptyList(),
    messageType: String = ChatMessage.TYPE_TEXT,
  ): Result<String> {
    val db = lockedDatabase(context)
    val repo = MessageRepository(db)
    val collectionPath = normalizeMessagesCollectionPath(roomPath)
    val uid = Firebase.auth.currentUser?.uid
    val effectiveMembers =
      if (memberUids.isNotEmpty()) memberUids else listOfNotNull(uid)
    return repo.sendMessage(
      collectionPath = collectionPath,
      roomVisibility = roomVisibility,
      memberUids = effectiveMembers,
      senderName = senderName,
      senderAvatarUrl = senderAvatarUrl,
      text = text,
      messageType = messageType,
    )
  }

  fun listenLiveMessages(
    context: Context,
    roomPath: String,
    roomVisibility: String,
    userId: String,
  ): Flow<List<ChatMessage>> {
    val db = lockedDatabase(context)
    val repo = MessageRepository(db)
    val collectionPath = normalizeMessagesCollectionPath(roomPath)
    return repo.observeMessages(
      collectionPath = collectionPath,
      roomVisibility = roomVisibility,
      userId = userId,
    )
  }

  fun observeNetworkOnline(context: Context): Flow<Boolean> = callbackFlow {
    val appContext = context.applicationContext
    val connectivityManager =
      appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    if (connectivityManager == null) {
      trySend(true)
      close()
      return@callbackFlow
    }

    fun isCurrentlyConnected(): Boolean {
      val activeNetwork = connectivityManager.activeNetwork ?: return false
      val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
      return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    trySend(isCurrentlyConnected())

    val callback =
      object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
          trySend(true)
        }

        override fun onLost(network: Network) {
          trySend(isCurrentlyConnected())
        }

        override fun onCapabilitiesChanged(
          network: Network,
          networkCapabilities: NetworkCapabilities,
        ) {
          val hasInternet =
            networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
          trySend(hasInternet)
        }
      }

    val request =
      NetworkRequest.Builder()
        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .build()

    try {
      connectivityManager.registerNetworkCallback(request, callback)
    } catch (_: Exception) {
      trySend(isCurrentlyConnected())
    }

    awaitClose {
      try {
        connectivityManager.unregisterNetworkCallback(callback)
      } catch (_: Exception) {
        // Already unregistered
      }
    }
  }.distinctUntilChanged()
}
