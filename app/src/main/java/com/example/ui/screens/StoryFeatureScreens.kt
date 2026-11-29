package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.PublicProfile
import com.example.data.model.StatusUpdate
import com.example.ui.components.CloudSafeImage
import com.example.ui.components.UserAvatar
import com.example.ui.components.encodeImageUriToDataUrl
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.StylishFonts
import kotlinx.coroutines.launch

private fun isVideoUri(context: Context, uri: Uri): Boolean {
  val mimeType = context.contentResolver.getType(uri).orEmpty()
  if (mimeType.startsWith("video/", ignoreCase = true)) return true
  if (mimeType.startsWith("image/", ignoreCase = true)) return false
  val lower = uri.toString().lowercase()
  val ext = MimeTypeMap.getFileExtensionFromUrl(lower).lowercase()
  return ext in setOf("mp4", "mkv", "mov", "3gp", "webm", "avi", "m4v") ||
    lower.contains("/video/") ||
    lower.contains("video%3a")
}

@Composable
fun StoryCreatorDialog(
  onDismiss: () -> Unit,
  onPostStory: (mediaUri: String?, mediaType: String, caption: String, fontPresetId: Int) -> Unit,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  var selectedUri by remember { mutableStateOf<Uri?>(null) }
  var isVideo by remember { mutableStateOf(false) }
  var isVideoError by remember { mutableStateOf(false) }
  var isVideoPaused by remember { mutableStateOf(false) }
  var caption by remember { mutableStateOf("") }
  var selectedFontId by remember { mutableIntStateOf(1) }
  var selectedMoodSticker by remember { mutableStateOf<String?>(null) }
  var showFontPicker by remember { mutableStateOf(false) }
  var showStickerBar by remember { mutableStateOf(false) }
  var isPosting by remember { mutableStateOf(false) }

  val galleryPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
      if (uri != null) {
        selectedUri = uri
        isVideo = isVideoUri(context, uri)
        isVideoError = false
        isVideoPaused = false
      }
    }

  val fileManagerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri != null) {
        runCatching {
          context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
          )
        }
        selectedUri = uri
        isVideo = isVideoUri(context, uri)
        isVideoError = false
        isVideoPaused = false
      }
    }

  LaunchedEffect(Unit) {
    galleryPickerLauncher.launch(
      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
    )
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    BackHandler(onBack = onDismiss)
    Surface(
      modifier = Modifier.fillMaxSize().testTag("story_creator_fullscreen"),
      color = Color.Black,
    ) {
      Box(modifier = Modifier.fillMaxSize()) {
        // Full-screen Media Preview
        val currentUri = selectedUri
        if (currentUri != null) {
          if (isVideo && !isVideoError) {
            key(currentUri.toString()) {
              var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
              DisposableEffect(currentUri) {
                onDispose {
                  runCatching { videoViewRef?.stopPlayback() }
                }
              }
              AndroidView(
                factory = { ctx ->
                  VideoView(ctx).apply {
                    videoViewRef = this
                    setVideoURI(currentUri)
                    setOnPreparedListener { mp ->
                      mp.isLooping = true
                      if (!isVideoPaused) mp.start()
                    }
                    setOnErrorListener { _, _, _ ->
                      isVideoError = true
                      true
                    }
                    start()
                  }
                },
                update = { view ->
                  if (isVideoPaused && view.isPlaying) {
                    runCatching { view.pause() }
                  } else if (!isVideoPaused && !view.isPlaying) {
                    runCatching { view.start() }
                  }
                },
                modifier =
                  Modifier.fillMaxSize().clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                  ) {
                    isVideoPaused = !isVideoPaused
                  },
              )
            }
            if (isVideoPaused) {
              Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.6f),
                modifier = Modifier.align(Alignment.Center).size(64.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Paused",
                    tint = Color.White,
                    modifier = Modifier.size(36.dp),
                  )
                }
              }
            }
          } else if (isVideo) {
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .background(
                    Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color.Black))
                  ),
              contentAlignment = Alignment.Center,
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(24.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Videocam,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(56.dp),
                )
                Text(
                  text = "Video selected for your Story",
                  color = Color.White,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = currentUri.lastPathSegment ?: "Ready to post",
                  color = Color.White.copy(alpha = 0.7f),
                  style = MaterialTheme.typography.bodySmall,
                  textAlign = TextAlign.Center,
                )
              }
            }
          } else {
            CloudSafeImage(
              model = currentUri.toString(),
              contentDescription = "Story Media Preview",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          }
        } else {
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF111827), Color.Black))
                ),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier.padding(horizontal = 24.dp),
            ) {
              Surface(
                shape = CircleShape,
                color = PrimaryBlue.copy(alpha = 0.18f),
                modifier = Modifier.size(84.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Filled.PhotoLibrary,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(40.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.height(16.dp))
              Text(
                text = "Pick a Photo or Video",
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = "Choose media from your gallery or device file manager, or write a text story below.",
                color = Color.White.copy(alpha = 0.72f),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
              )
              Spacer(modifier = Modifier.height(20.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                  onClick = {
                    galleryPickerLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                  modifier = Modifier.testTag("story_pick_gallery_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Gallery")
                }
                OutlinedButton(
                  onClick = { fileManagerLauncher.launch(arrayOf("image/*", "video/*")) },
                  border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                  modifier = Modifier.testTag("story_pick_files_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Files")
                }
              }
            }
          }
        }

        // Subtle dark top scrim for readability
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(110.dp)
              .align(Alignment.TopCenter)
              .background(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent))
              )
        )

        // Top action bar
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .statusBarsPadding()
              .padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("story_editor_close_button"),
          ) {
            Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(
              onClick = {
                galleryPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                )
              },
              modifier = Modifier.testTag("story_tool_gallery"),
            ) {
              Icon(Icons.Filled.PhotoLibrary, contentDescription = "Pick Gallery Media", tint = Color.White)
            }
            IconButton(
              onClick = { fileManagerLauncher.launch(arrayOf("image/*", "video/*")) },
              modifier = Modifier.testTag("story_tool_files"),
            ) {
              Icon(Icons.Filled.FolderOpen, contentDescription = "Pick File Manager Media", tint = Color.White)
            }
            IconButton(
              onClick = {
                showStickerBar = !showStickerBar
                if (showStickerBar) showFontPicker = false
              },
              modifier = Modifier.testTag("story_tool_sticker"),
            ) {
              Icon(Icons.Filled.EmojiEmotions, contentDescription = "Sticker", tint = Color.White)
            }
            IconButton(
              onClick = {
                showFontPicker = !showFontPicker
                if (showFontPicker) showStickerBar = false
              },
              modifier = Modifier.testTag("story_tool_fonts"),
            ) {
              Icon(Icons.Filled.TextFields, contentDescription = "Text Fonts", tint = Color.White)
            }
          }
        }

        if (!selectedMoodSticker.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.Black.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = selectedMoodSticker!!,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
              )
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Remove sticker",
                tint = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.size(16.dp).clickable { selectedMoodSticker = null },
              )
            }
          }
        }

        if (showStickerBar) {
          Surface(
            color = Color.Black.copy(alpha = 0.8f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
            modifier =
              Modifier.align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 62.dp, start = 16.dp, end = 16.dp)
                .fillMaxWidth(),
          ) {
            LazyRow(
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              items(listOf("❤️ Love", "🔥 Fire", "✨ Vibe", "🎉 Party", "😎 Chill", "🎵 Music")) { tag ->
                Surface(
                  onClick = {
                    selectedMoodSticker = tag
                    showStickerBar = false
                  },
                  shape = RoundedCornerShape(14.dp),
                  color = Color.White.copy(alpha = 0.14f),
                ) {
                  Text(
                    text = tag,
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                  )
                }
              }
            }
          }
        }

        // Font picker overlay
        if (showFontPicker) {
          Surface(
            modifier =
              Modifier.align(Alignment.Center)
                .fillMaxWidth(0.9f)
                .heightIn(max = 360.dp)
                .clip(RoundedCornerShape(18.dp)),
            color = Color(0xFF0B1120).copy(alpha = 0.92f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Select Stylish Font (${StylishFonts.presets.size} Available)",
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                  style = MaterialTheme.typography.titleSmall,
                )
                IconButton(onClick = { showFontPicker = false }) {
                  Icon(Icons.Filled.Close, contentDescription = "Close fonts", tint = Color.White)
                }
              }
              Spacer(modifier = Modifier.height(8.dp))
              LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f, fill = false),
              ) {
                items(StylishFonts.presets) { preset ->
                  val isSelected = preset.id == selectedFontId
                  Surface(
                    onClick = {
                      selectedFontId = preset.id
                      showFontPicker = false
                    },
                    color = if (isSelected) PrimaryBlue else Color.White.copy(alpha = 0.12f),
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

        // Bottom caption & send bar matching dark story editor
        Column(
          modifier =
            Modifier.align(Alignment.BottomCenter)
              .fillMaxWidth()
              .background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))
              )
              .navigationBarsPadding()
              .imePadding()
              .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
          val preset = StylishFonts.getPreset(selectedFontId)
          OutlinedTextField(
            value = caption,
            onValueChange = { caption = it.take(280) },
            placeholder = { Text("Add a caption...", color = Color.White.copy(alpha = 0.72f)) },
            textStyle =
              LocalTextStyle.current.copy(
                color = Color.White,
                fontFamily = preset.fontFamily,
                fontWeight = preset.fontWeight,
                fontStyle = preset.fontStyle,
              ),
            shape = RoundedCornerShape(24.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White.copy(alpha = 0.1f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.08f),
                focusedBorderColor = Color.White,
                unfocusedBorderColor = Color.White.copy(alpha = 0.45f),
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
            Surface(
              onClick = { showFontPicker = true },
              shape = RoundedCornerShape(16.dp),
              color = Color.White.copy(alpha = 0.14f),
            ) {
              Text(
                text = "Font: ${preset.name}",
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              )
            }
            Button(
              enabled = !isPosting,
              onClick = {
                isPosting = true
                coroutineScope.launch {
                  val encodedUri =
                    selectedUri?.let { uri ->
                      if (isVideo) uri.toString()
                      else encodeImageUriToDataUrl(context, uri, maxDimPx = 1000, maxChars = 115_000)
                        ?: uri.toString()
                    }
                  val finalType =
                    when {
                      encodedUri == null -> StatusUpdate.MEDIA_NONE
                      isVideo -> StatusUpdate.MEDIA_VIDEO
                      else -> StatusUpdate.MEDIA_IMAGE
                    }
                  val baseCaption = caption.trim().ifEmpty {
                    selectedMoodSticker ?: if (encodedUri != null) "My Story" else "Story Update"
                  }
                  onPostStory(
                    encodedUri,
                    finalType,
                    baseCaption,
                    selectedFontId,
                  )
                  onDismiss()
                }
              },
              shape = RoundedCornerShape(24.dp),
              colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
              modifier = Modifier.testTag("send_story_button"),
            ) {
              if (isPosting) {
                CircularProgressIndicator(
                  color = Color.White,
                  strokeWidth = 2.dp,
                  modifier = Modifier.size(16.dp),
                )
              } else {
                Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Send Story", fontWeight = FontWeight.SemiBold)
              }
            }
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
  val isOwner = story.userId == currentUserId
  val uniqueViewers =
    remember(story.viewedBy, story.userId) {
      story.viewedBy.filter { it.isNotBlank() && it != story.userId }.distinct()
    }
  val uniqueViewCount =
    if (story.viewedBy.isNotEmpty()) uniqueViewers.size.toLong() else story.viewCount

  LaunchedEffect(story.id, isOwner) {
    if (!isOwner && currentUserId.isNotBlank() && currentUserId !in story.viewedBy) {
      onIncrementView(story.id)
    }
  }

  var replyText by remember { mutableStateOf("") }
  var showViewerListModal by remember { mutableStateOf(false) }
  var isVideoError by remember(story.id) { mutableStateOf(false) }
  var isVideoPaused by remember(story.id) { mutableStateOf(false) }
  val preset = StylishFonts.getPreset(story.fontPresetId)

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    BackHandler(onBack = onDismiss)
    Surface(
      modifier = Modifier.fillMaxSize().testTag("story_viewer_fullscreen"),
      color = Color.Black,
    ) {
      Box(modifier = Modifier.fillMaxSize()) {
        // Media content
        if (!story.mediaUri.isNullOrBlank() && story.mediaType == StatusUpdate.MEDIA_VIDEO && !isVideoError) {
          key(story.id, story.mediaUri) {
            var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
            DisposableEffect(story.mediaUri) {
              onDispose {
                runCatching { videoViewRef?.stopPlayback() }
              }
            }
            AndroidView(
              factory = { ctx ->
                VideoView(ctx).apply {
                  videoViewRef = this
                  setVideoURI(Uri.parse(story.mediaUri))
                  setOnPreparedListener { mp ->
                    mp.isLooping = true
                    if (!isVideoPaused) mp.start()
                  }
                  setOnErrorListener { _, _, _ ->
                    isVideoError = true
                    true
                  }
                  start()
                }
              },
              update = { view ->
                if (isVideoPaused && view.isPlaying) {
                  runCatching { view.pause() }
                } else if (!isVideoPaused && !view.isPlaying) {
                  runCatching { view.start() }
                }
              },
              modifier =
                Modifier.fillMaxSize().clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                ) {
                  isVideoPaused = !isVideoPaused
                },
            )
          }
        } else if (!story.mediaUri.isNullOrBlank() && story.mediaType != StatusUpdate.MEDIA_VIDEO) {
          CloudSafeImage(
            model = story.mediaUri,
            contentDescription = story.caption,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Brush.verticalGradient(listOf(PrimaryBlue.copy(alpha = 0.42f), Color(0xFF0F172A)))
                ),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = story.caption,
              color = Color.White,
              style = MaterialTheme.typography.headlineMedium,
              fontFamily = preset.fontFamily,
              fontWeight = preset.fontWeight,
              fontStyle = preset.fontStyle,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(horizontal = 24.dp),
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
                text = if (story.mediaType == StatusUpdate.MEDIA_VIDEO) "Video Story" else "Story",
                color = Color.White.copy(alpha = 0.72f),
                style = MaterialTheme.typography.labelSmall,
              )
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            if (isOwner) {
              IconButton(
                onClick = {
                  onDeleteStory(story.id)
                  onDismiss()
                },
              ) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete Story", tint = Color.White)
              }
            }
            IconButton(onClick = onDismiss) {
              Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
            }
          }
        }

        // Caption overlay if visual media is visible
        if (!story.mediaUri.isNullOrBlank() &&
          (story.mediaType != StatusUpdate.MEDIA_VIDEO || !isVideoError) &&
          story.caption.isNotBlank()
        ) {
          Box(
            modifier =
              Modifier.align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .background(Color.Black.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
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
              textAlign = TextAlign.Center,
            )
          }
        }

        // Bottom bar
        Box(
          modifier =
            Modifier.align(Alignment.BottomCenter)
              .fillMaxWidth()
              .background(Color.Black.copy(alpha = 0.65f))
              .navigationBarsPadding()
              .imePadding()
              .padding(16.dp)
        ) {
          if (isOwner) {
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
                  Icon(
                    Icons.Filled.Visibility,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = "$uniqueViewCount ${if (uniqueViewCount == 1L) "view" else "views"}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium,
                  )
                }
              }

              OutlinedButton(
                onClick = { showViewerListModal = true },
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.8f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
              ) {
                Icon(Icons.Filled.People, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Viewers")
              }
            }
          } else {
            Column(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                listOf("❤️", "😍", "😂", "🔥", "👏").forEach { emoji ->
                  Text(
                    text = emoji,
                    fontSize = 30.sp,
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
                  placeholder = {
                    Text("Reply to ${story.authorName}...", color = Color.White.copy(alpha = 0.7f))
                  },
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
                      onReply(story.userId, replyText.trim())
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
  }

  // Unique viewer list modal for owner
  if (showViewerListModal) {
    AlertDialog(
      onDismissRequest = { showViewerListModal = false },
      title = { Text("Unique Viewers (${uniqueViewers.size})") },
      text = {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(250.dp)) {
          items(uniqueViewers) { uid ->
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
          if (uniqueViewers.isEmpty()) {
            item {
              Text(
                text = "No unique views yet. Views count once per user.",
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
