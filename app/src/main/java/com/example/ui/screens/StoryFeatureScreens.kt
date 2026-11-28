package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import android.widget.VideoView
import com.example.data.model.StatusUpdate
import com.example.data.model.PublicProfile
import com.example.ui.components.CloudSafeImage
import com.example.ui.components.UserAvatar
import com.example.ui.components.encodeImageUriToDataUrl
import com.example.ui.theme.StylishFonts
import com.example.ui.theme.StylishFontPreset
import com.example.ui.theme.PrimaryBlue
import kotlinx.coroutines.launch

@Composable
fun StoryCreatorDialog(
  onDismiss: () -> Unit,
  onPostStory: (mediaUri: String?, mediaType: String, caption: String, fontPresetId: Int) -> Unit,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  var selectedUri by remember { mutableStateOf<Uri?>(null) }
  var isVideo by remember { mutableStateOf(false) }
  var caption by remember { mutableStateOf("") }
  var selectedFontId by remember { mutableStateOf(1) }
  var showFontPicker by remember { mutableStateOf(false) }
  var activeTool by remember { mutableStateOf<String?>(null) } // "music", "sticker", "text", "draw"

  val galleryLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
      if (uri != null) {
        selectedUri = uri
        val mimeType = context.contentResolver.getType(uri) ?: ""
        isVideo = mimeType.startsWith("video") || uri.toString().contains("video", ignoreCase = true)
      }
    }

  LaunchedEffect(Unit) {
    galleryLauncher.launch("image/*,video/*")
  }

  Surface(
    modifier = Modifier.fillMaxSize(),
    color = Color.Black,
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      // Media preview
      if (selectedUri != null) {
        if (isVideo) {
          AndroidView(
            factory = { ctx ->
              VideoView(ctx).apply {
                setVideoURI(selectedUri)
                setOnPreparedListener { mp ->
                  mp.isLooping = true
                  mp.start()
                }
                start()
              }
            },
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          CloudSafeImage(
            model = selectedUri.toString(),
            contentDescription = "Story Media",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
      } else {
        Box(
          modifier = Modifier.fillMaxSize().background(Color(0xFF1E1E2F)),
          contentAlignment = Alignment.Center,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
              imageVector = Icons.Filled.PhotoLibrary,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(64.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
              text = "Select Photo or Video for Story",
              color = Color.White,
              style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
              onClick = {
                galleryLauncher.launch("image/*,video/*")
              },
              colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
            ) {
              Text("Open Gallery")
            }
          }
        }
      }

      // Top action tools
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .statusBarsPadding()
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onDismiss) {
          Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
          IconButton(onClick = { activeTool = "music" }) {
            Icon(Icons.Filled.MusicNote, contentDescription = "Music", tint = Color.White)
          }
          IconButton(onClick = { activeTool = "sticker" }) {
            Icon(Icons.Filled.EmojiEmotions, contentDescription = "Sticker", tint = Color.White)
          }
          IconButton(onClick = { showFontPicker = !showFontPicker }) {
            Icon(Icons.Filled.TextFields, contentDescription = "Text Fonts", tint = Color.White)
          }
          IconButton(onClick = { activeTool = "draw" }) {
            Icon(Icons.Filled.Brush, contentDescription = "Draw", tint = Color.White)
          }
        }
      }

      // Font picker overlay
      if (showFontPicker) {
        Surface(
          modifier =
            Modifier.align(Alignment.Center)
              .fillMaxWidth(0.9f)
              .heightIn(max = 350.dp)
              .clip(RoundedCornerShape(16.dp)),
          color = Color.Black.copy(alpha = 0.85f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Text(
              text = "Select Stylish Font (${StylishFonts.presets.size} Available)",
              color = Color.White,
              fontWeight = FontWeight.Bold,
              style = MaterialTheme.typography.titleSmall,
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f, fill = false),
            ) {
              items(StylishFonts.presets) { preset ->
                val isSelected = preset.id == selectedFontId
                Surface(
                  onClick = { selectedFontId = preset.id; showFontPicker = false },
                  color = if (isSelected) PrimaryBlue else Color.DarkGray.copy(alpha = 0.6f),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = "${preset.id}. ${preset.name} (Aa)",
                    fontFamily = preset.fontFamily,
                    fontWeight = preset.fontWeight,
                    fontStyle = preset.fontStyle,
                    color = Color.White,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                  )
                }
              }
            }
          }
        }
      }

      // Bottom caption & send bar
      Column(
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.5f))
            .navigationBarsPadding()
            .padding(16.dp),
      ) {
        val preset = StylishFonts.getPreset(selectedFontId)
        OutlinedTextField(
          value = caption,
          onValueChange = { caption = it },
          placeholder = { Text("Add a caption...", color = Color.White.copy(alpha = 0.7f)) },
          textStyle =
            LocalTextStyle.current.copy(
              color = Color.White,
              fontFamily = preset.fontFamily,
              fontWeight = preset.fontWeight,
              fontStyle = preset.fontStyle,
            ),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = Color.White,
              unfocusedBorderColor = Color.White.copy(alpha = 0.5f),
              cursorColor = Color.White,
            ),
          modifier = Modifier.fillMaxWidth().testTag("story_caption_input"),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Font: ${preset.name}",
            color = Color.White.copy(alpha = 0.8f),
            style = MaterialTheme.typography.labelMedium,
          )
          Button(
            onClick = {
              coroutineScope.launch {
                val encodedUri =
                  selectedUri?.let { uri ->
                    if (isVideo) uri.toString()
                    else encodeImageUriToDataUrl(context, uri, maxDimPx = 1000, maxChars = 115_000)
                      ?: uri.toString()
                  }
                onPostStory(
                  encodedUri,
                  if (isVideo) StatusUpdate.MEDIA_VIDEO else StatusUpdate.MEDIA_IMAGE,
                  caption.ifEmpty { "My Story" },
                  selectedFontId,
                )
                onDismiss()
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
            modifier = Modifier.testTag("send_story_button"),
          ) {
            Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Send Story")
          }
        }
      }
    }
  }
}

@Composable
fun StoryViewerModal(
  story: StatusUpdate,
  currentUserId: String,
  profilesById: Map<String, PublicProfile>,
  onDismiss: () -> Unit,
  onIncrementView: (String) -> Unit,
  onReply: (String, String) -> Unit,
  onDeleteStory: (String) -> Unit,
) {
  val context = LocalContext.current
  val isOwner = story.userId == currentUserId

  LaunchedEffect(story.id) {
    if (!isOwner) {
      onIncrementView(story.id)
    }
  }

  var replyText by remember { mutableStateOf("") }
  var showViewerListModal by remember { mutableStateOf(false) }
  val preset = StylishFonts.getPreset(story.fontPresetId)

  Surface(
    modifier = Modifier.fillMaxSize(),
    color = Color.Black,
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      // Media content
      if (!story.mediaUri.isNullOrBlank() && story.mediaType == StatusUpdate.MEDIA_VIDEO) {
        AndroidView(
          factory = { ctx ->
            VideoView(ctx).apply {
              setVideoURI(Uri.parse(story.mediaUri))
              setOnPreparedListener { mp ->
                mp.isLooping = true
                mp.start()
              }
              start()
            }
          },
          modifier = Modifier.fillMaxSize(),
        )
      } else if (!story.mediaUri.isNullOrBlank()) {
        CloudSafeImage(
          model = story.mediaUri,
          contentDescription = story.caption,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Box(
          modifier = Modifier.fillMaxSize().background(PrimaryBlue.copy(alpha = 0.3f)),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = story.caption,
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium,
            fontFamily = preset.fontFamily,
            fontWeight = preset.fontWeight,
          )
        }
      }

      // Top Header
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .statusBarsPadding()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          UserAvatar(
            name = story.authorName,
            avatarUrl = story.authorAvatarUrl,
            size = 38.dp,
            borderColor = Color.White,
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = story.authorName,
              color = Color.White,
              fontWeight = FontWeight.Bold,
              style = MaterialTheme.typography.bodyMedium,
            )
            Text(
              text = "Just now",
              color = Color.White.copy(alpha = 0.7f),
              style = MaterialTheme.typography.labelSmall,
            )
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (isOwner) {
            IconButton(onClick = { onDeleteStory(story.id) }) {
              Icon(Icons.Filled.Delete, contentDescription = "Delete Story", tint = Color.White)
            }
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
          }
        }
      }

      // Caption overlay if media present
      if (!story.mediaUri.isNullOrBlank() && story.caption.isNotBlank()) {
        Box(
          modifier =
            Modifier.align(Alignment.Center)
              .fillMaxWidth()
              .padding(horizontal = 24.dp)
              .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
              .padding(16.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = story.caption,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = preset.fontFamily,
            fontWeight = preset.fontWeight,
            fontStyle = preset.fontStyle,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
          )
        }
      }

      // Bottom bar
      Box(
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.6f))
            .navigationBarsPadding()
            .padding(16.dp)
      ) {
        if (isOwner) {
          // Owner view count & viewer list trigger + Boost & Share controls
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              onClick = { showViewerListModal = true },
              shape = RoundedCornerShape(20.dp),
              color = Color.White.copy(alpha = 0.2f),
              modifier = Modifier.testTag("story_view_count_pill"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(Icons.Filled.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "${story.viewCount} ${if (story.viewCount == 1L) "view" else "views"}",
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                  style = MaterialTheme.typography.bodyMedium,
                )
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = { /* Boost action */ },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
              ) {
                Icon(Icons.Filled.TrendingUp, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Boost")
              }
              OutlinedButton(
                onClick = { /* Share action */ },
                border = BorderStroke(1.dp, Color.White),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
              ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Share")
              }
            }
          }
        } else {
          // Other user: Reply bar & Quick Emoji reactions (❤️, 😍, 😂)
          Column(modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceAround,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              listOf("❤️", "😍", "😂", "🔥", "👏").forEach { emoji ->
                Text(
                  text = emoji,
                  fontSize = 32.sp,
                  modifier =
                    Modifier.clickable {
                      onReply(story.userId, "Reacted $emoji to your story")
                      onDismiss()
                    }.padding(6.dp),
                )
              }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedTextField(
                value = replyText,
                onValueChange = { replyText = it },
                placeholder = { Text("Reply to ${story.authorName}...", color = Color.White.copy(alpha = 0.7f)) },
                textStyle = LocalTextStyle.current.copy(color = Color.White),
                colors =
                  OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.5f),
                    cursorColor = Color.White,
                  ),
                modifier = Modifier.weight(1f).testTag("story_reply_input"),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Button(
                onClick = {
                  if (replyText.isNotBlank()) {
                    onReply(story.userId, replyText)
                    replyText = ""
                    onDismiss()
                  }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
              ) {
                Icon(Icons.Filled.Send, contentDescription = "Send Reply", modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }
    }
  }

  // Viewer list modal for owner
  if (showViewerListModal) {
    AlertDialog(
      onDismissRequest = { showViewerListModal = false },
      title = { Text("Story Viewers (${story.viewedBy.size})") },
      text = {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(250.dp)) {
          items(story.viewedBy) { uid ->
            val viewerProfile = profilesById[uid]
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              UserAvatar(
                name = viewerProfile?.displayName ?: "User",
                avatarUrl = viewerProfile?.avatarUrl,
                size = 36.dp,
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column {
                Text(
                  text = viewerProfile?.displayName ?: "Chat User",
                  fontWeight = FontWeight.SemiBold,
                  style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                  text = viewerProfile?.username?.let { "@$it" } ?: uid.take(8),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
          if (story.viewedBy.isEmpty()) {
            item {
              Text(
                text = "No unique views yet. Genuine views from actual users appear here live.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp),
              )
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showViewerListModal = false }) {
          Text("Close")
        }
      },
    )
  }
}
