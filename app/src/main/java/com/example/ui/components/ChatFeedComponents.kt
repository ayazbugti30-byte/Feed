package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.StatusUpdate
import com.example.ui.theme.DeepPlum
import com.example.ui.theme.LightBlueAccent
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.OnlineTeal
import com.example.ui.theme.PaleBlueBorder
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SlateDivider
import com.example.ui.theme.SoftBlueTint
import com.example.ui.viewmodel.BottomNavDestination
import com.example.ui.viewmodel.FeedFilterTab
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun ChatFeedBrandTitle(
  style: TextStyle = MaterialTheme.typography.titleLarge,
  onDarkBackground: Boolean = false,
  modifier: Modifier = Modifier,
) {
  Text(
    text =
      buildAnnotatedString {
        withStyle(
          SpanStyle(
            color = if (onDarkBackground) Color.White else DeepPlum,
            fontWeight = FontWeight.Bold,
          )
        ) {
          append(stringResource(R.string.brand_title_chat))
        }
        withStyle(
          SpanStyle(
            color = if (onDarkBackground) Color.White.copy(alpha = 0.92f) else PrimaryBlue,
            fontWeight = FontWeight.Bold,
          )
        ) {
          append(stringResource(R.string.brand_title_feed))
        }
      },
    style = style,
    modifier = modifier,
  )
}

private val StoryRingFourColors =
  listOf(
    Color(0xFFF59E0B), // Warm Amber
    Color(0xFFEC4899), // Vibrant Pink
    Color(0xFF8B5CF6), // Vivid Violet
    Color(0xFF06B6D4), // Bright Cyan
    Color(0xFFF59E0B), // Seamless wrap back to Amber
  )

@Composable
fun RotatingStoryRing(
  strokeWidth: Dp = 3.5.dp,
  modifier: Modifier = Modifier,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "story_ring_rotation")
  val rotationAngle by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 3000, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "story_ring_angle",
    )

  Canvas(
    modifier =
      modifier
        .graphicsLayer { rotationZ = rotationAngle }
        .testTag("active_story_ring")
  ) {
    val strokePx = strokeWidth.toPx()
    drawCircle(
      brush = Brush.sweepGradient(StoryRingFourColors),
      radius = (size.minDimension - strokePx) / 2f,
      style = Stroke(width = strokePx),
    )
  }
}

@Composable
fun UserAvatar(
  name: String,
  avatarUrl: String?,
  size: Dp = 50.dp,
  showOnlineDot: Boolean = false,
  isGroup: Boolean = false,
  hasActiveStory: Boolean = false,
  borderColor: Color = PaleBlueBorder,
  modifier: Modifier = Modifier,
) {
  val initials =
    name
      .trim()
      .split(" ")
      .filter { it.isNotBlank() }
      .take(2)
      .joinToString("") { it.first().uppercaseChar().toString() }
      .ifEmpty { "CF" }

  val presetGradient =
    when (avatarUrl) {
      "preset:orchid" -> listOf(PrimaryBlue, LightBlueAccent)
      "preset:teal" -> listOf(Color(0xFF0D9488), OnlineTeal)
      "preset:plum" -> listOf(DeepPlum, RoyalBlue)
      else -> listOf(RoyalBlue, SkyBlue)
    }

  val ringStroke = if (size >= 72.dp) 3.5.dp else 2.5.dp
  val innerInset = if (hasActiveStory) (if (size >= 72.dp) 6.dp else 4.5.dp) else 0.dp

  Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
    if (hasActiveStory) {
      RotatingStoryRing(
        strokeWidth = ringStroke,
        modifier = Modifier.fillMaxSize(),
      )
    }

    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerInset)
          .clip(CircleShape)
          .background(Brush.linearGradient(presetGradient))
          .then(
            if (hasActiveStory) Modifier
            else Modifier.border(2.dp, borderColor, CircleShape)
          ),
      contentAlignment = Alignment.Center,
    ) {
      if (isGroup) {
        Icon(
          imageVector = Icons.Filled.Group,
          contentDescription = name,
          tint = Color.White,
          modifier = Modifier.size(size * 0.5f),
        )
      } else if (!avatarUrl.isNullOrBlank() && !avatarUrl.startsWith("preset:")) {
        CloudSafeImage(
          model = avatarUrl,
          contentDescription = name,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize().clip(CircleShape),
        )
      } else {
        Text(
          text = initials,
          color = Color.White,
          style =
            if (size >= 64.dp) MaterialTheme.typography.titleLarge
            else MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      }
    }

    if (showOnlineDot) {
      Box(
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .size(13.dp)
            .clip(CircleShape)
            .background(OnlineTeal)
            .border(2.dp, Color.White, CircleShape)
      )
    }
  }
}

@Composable
fun FilterTabsRow(
  selectedTab: FeedFilterTab,
  onSelectTab: (FeedFilterTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val tabs =
    listOf(
      Triple(FeedFilterTab.CHATS, stringResource(R.string.tab_chats), Icons.AutoMirrored.Filled.Chat),
      Triple(FeedFilterTab.GROUPS, stringResource(R.string.tab_groups), Icons.Filled.Group),
      Triple(FeedFilterTab.STATUS, stringResource(R.string.tab_status), Icons.Filled.RadioButtonChecked),
      Triple(FeedFilterTab.CALLS, stringResource(R.string.tab_calls), Icons.Filled.Call),
    )

  Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      tabs.forEach { (tab, label, icon) ->
        val active = tab == selectedTab
        val shape = RoundedCornerShape(20.dp)
        Box(
          modifier =
            Modifier.clip(shape)
              .then(
                if (active) {
                  Modifier.shadow(3.dp, shape, spotColor = PrimaryBlue.copy(alpha = 0.35f))
                    .background(PrimaryBlue, shape)
                } else {
                  Modifier.background(MaterialTheme.colorScheme.surfaceVariant, shape)
                }
              )
              .clickable { onSelectTab(tab) }
              .testTag("tab_${tab.name.lowercase()}")
              .padding(horizontal = 14.dp, vertical = 8.dp),
          contentAlignment = Alignment.Center,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = label,
              color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }
    }
    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
  }
}

@Composable
fun StoriesStrip(
  stories: List<StatusUpdate>,
  onAddStoryClick: () -> Unit,
  onStoryClick: (StatusUpdate) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
  ) {
    LazyRow(
      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().testTag("stories_strip"),
    ) {
      item(key = "add_story") {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier =
            Modifier.width(68.dp)
              .clip(RoundedCornerShape(14.dp))
              .clickable(onClick = onAddStoryClick)
              .testTag("add_story_button")
              .padding(vertical = 2.dp),
        ) {
          Box(
            modifier =
              Modifier.size(58.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(2.dp, PrimaryBlue, CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.Add,
              contentDescription = "Add Story",
              tint = PrimaryBlue,
              modifier = Modifier.size(26.dp),
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Add Story",
            style = MaterialTheme.typography.labelSmall,
            color = PrimaryBlue,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      items(stories, key = { it.id }) { story ->
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier =
            Modifier.width(68.dp)
              .clip(RoundedCornerShape(14.dp))
              .clickable { onStoryClick(story) }
              .testTag("story_ring_${story.id}")
              .padding(vertical = 2.dp),
        ) {
          Box(modifier = Modifier.size(58.dp), contentAlignment = Alignment.Center) {
            RotatingStoryRing(
              strokeWidth = 2.5.dp,
              modifier = Modifier.fillMaxSize(),
            )
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .padding(4.5.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.surface),
              contentAlignment = Alignment.Center,
            ) {
              if (
                !story.mediaUri.isNullOrBlank() &&
                  story.mediaType == StatusUpdate.MEDIA_IMAGE
              ) {
                CloudSafeImage(
                  model = story.mediaUri,
                  contentDescription = story.authorName,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
              } else {
                UserAvatar(
                  name = story.authorName,
                  avatarUrl = story.authorAvatarUrl,
                  size = 49.dp,
                  borderColor = Color.Transparent,
                )
              }
            }
            if (story.mediaType == StatusUpdate.MEDIA_VIDEO) {
              Box(
                modifier =
                  Modifier.align(Alignment.BottomEnd)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(PrimaryBlue)
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.PlayArrow,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(11.dp),
                )
              }
            } else if (story.viewCount > 0) {
              Box(
                modifier =
                  Modifier.align(Alignment.BottomEnd)
                    .clip(RoundedCornerShape(10.dp))
                    .background(PrimaryBlue)
                    .border(1.5.dp, Color.White, RoundedCornerShape(10.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "${story.viewCount}",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = story.authorName,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
  }
}

@Composable
fun VerifiedBlueTickBadge(
  modifier: Modifier = Modifier,
  size: Dp = 17.dp,
) {
  Icon(
    imageVector = Icons.Filled.Verified,
    contentDescription = "Verified account",
    tint = PrimaryBlue,
    modifier = modifier.size(size).testTag("exclusive_blue_tick_badge"),
  )
}

@Composable
fun BannedStatusChip(modifier: Modifier = Modifier) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = Color(0xFFFEE2E2),
    border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
    modifier = modifier,
  ) {
    Text(
      text = "BANNED",
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.Bold,
      color = Color(0xFFB91C1C),
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
    )
  }
}

@Composable
fun ActiveStatusChip(modifier: Modifier = Modifier) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = Color(0xFFCCFBF1),
    border = BorderStroke(1.dp, Color(0xFF99F6E4)),
    modifier = modifier,
  ) {
    Text(
      text = "Active",
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.SemiBold,
      color = Color(0xFF0F766E),
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
    )
  }
}

@Composable
fun BlockedStatusChip(modifier: Modifier = Modifier) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = Color(0xFFFEF3C7),
    border = BorderStroke(1.dp, Color(0xFFFCD34D)),
    modifier = modifier,
  ) {
    Text(
      text = "BLOCKED",
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.Bold,
      color = Color(0xFF92400E),
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
    )
  }
}

@Composable
fun ChatRoomCard(
  title: String,
  lastMessage: String,
  timestampLabel: String,
  avatarUrl: String?,
  isOnline: Boolean,
  isGroup: Boolean,
  isVerified: Boolean = false,
  isBanned: Boolean = false,
  isBlocked: Boolean = false,
  hasActiveStory: Boolean = false,
  badgeText: String? = null,
  onAvatarClick: (() -> Unit)? = null,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color =
      when {
        isBanned -> MaterialTheme.colorScheme.error.copy(alpha = 0.08f)
        isBlocked -> Color(0xFFFFFBEB)
        else -> MaterialTheme.colorScheme.surface
      },
    border =
      BorderStroke(
        1.dp,
        when {
          isBanned -> Color(0xFFFCA5A5)
          isBlocked -> Color(0xFFFDE68A)
          else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        },
      ),
    shadowElevation = 1.dp,
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      UserAvatar(
        name = title,
        avatarUrl = avatarUrl,
        size = 54.dp,
        showOnlineDot = isOnline && !isBanned && !isBlocked,
        isGroup = isGroup,
        hasActiveStory = hasActiveStory,
        modifier =
          if (onAvatarClick != null) {
            Modifier.clip(CircleShape)
              .clickable(onClick = onAvatarClick)
              .testTag("room_avatar_button")
          } else {
            Modifier
          },
      )
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (isVerified) {
            VerifiedBlueTickBadge(size = 19.dp)
          }
          if (isBanned) {
            BannedStatusChip()
          } else if (isBlocked) {
            BlockedStatusChip()
          }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
          text =
            when {
              isBanned -> "Account / chat is banned"
              isBlocked -> "Blocked — tap to unblock"
              else -> lastMessage
            },
          style = MaterialTheme.typography.bodyLarge,
          color =
            when {
              isBanned -> Color(0xFFB91C1C)
              isBlocked -> Color(0xFF92400E)
              else -> MutedSlate
            },
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = timestampLabel,
          style = MaterialTheme.typography.labelMedium,
          color = MutedSlate,
        )
        if (!badgeText.isNullOrBlank()) {
          Box(
            modifier =
              Modifier.clip(CircleShape)
                .background(
                  when {
                    isBanned -> Color(0xFFDC2626)
                    isBlocked -> Color(0xFFD97706)
                    else -> PrimaryBlue
                  }
                )
                .padding(horizontal = 8.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = badgeText,
              style = MaterialTheme.typography.labelMedium,
              color = Color.White,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }
    }
  }
}

data class ProfilePreviewTarget(
  val userId: String,
  val displayName: String,
  val username: String? = null,
  val bio: String? = null,
  val photoUrl: String? = null,
  val bannerUrl: String? = null,
  val isVerified: Boolean = false,
  val isBanned: Boolean = false,
  val isBlocked: Boolean = false,
  val isGroup: Boolean = false,
)

@Composable
fun ProfilePreviewPopup(
  target: ProfilePreviewTarget,
  onDismiss: () -> Unit,
  onExpandFullScreen: () -> Unit,
  onOpenChat: (() -> Unit)? = null,
) {
  val cleanPhoto = target.photoUrl?.takeIf { it.isNotBlank() && !it.startsWith("preset:") }
    ?: target.bannerUrl?.takeIf { it.isNotBlank() && !it.startsWith("preset:") }
  val initials =
    target.displayName
      .trim()
      .split(" ")
      .filter { it.isNotBlank() }
      .take(2)
      .joinToString("") { it.first().uppercaseChar().toString() }
      .ifEmpty { "CF" }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = Color.White,
      shadowElevation = 12.dp,
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 24.dp)
          .widthIn(max = 340.dp)
          .testTag("profile_preview_popup"),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        // Pure clean main background/profile photo — NO center circular overlay photo on top
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(250.dp)
              .background(Brush.linearGradient(listOf(RoyalBlue, PrimaryBlue, SkyBlue)))
              .clickable(onClick = onExpandFullScreen)
              .testTag("profile_preview_photo"),
          contentAlignment = Alignment.Center,
        ) {
          if (cleanPhoto != null) {
            CloudSafeImage(
              model = cleanPhoto,
              contentDescription = "${target.displayName} profile photo",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            Text(
              text = initials,
              fontSize = 54.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White.copy(alpha = 0.92f),
            )
          }

          // Top bar buttons (Close & Expand Full Screen)
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = CircleShape,
              color = Color.Black.copy(alpha = 0.42f),
              modifier = Modifier.size(36.dp),
            ) {
              IconButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxSize().testTag("profile_preview_close"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Close,
                  contentDescription = "Close preview",
                  tint = Color.White,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            Surface(
              shape = CircleShape,
              color = Color.Black.copy(alpha = 0.42f),
              modifier = Modifier.size(36.dp),
            ) {
              IconButton(
                onClick = onExpandFullScreen,
                modifier = Modifier.fillMaxSize().testTag("profile_preview_expand_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.OpenInFull,
                  contentDescription = "Expand photo full screen",
                  tint = Color.White,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }

          // Subtle bottom gradient caption strip over the main photo
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                  Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                  )
                )
                .padding(horizontal = 16.dp, vertical = 12.dp)
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = target.displayName,
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                if (target.isVerified) {
                  VerifiedBlueTickBadge(size = 18.dp)
                }
                if (target.isBanned) {
                  BannedStatusChip()
                } else if (target.isBlocked) {
                  BlockedStatusChip()
                }
              }
              if (!target.username.isNullOrBlank()) {
                Text(
                  text = "@${target.username}",
                  style = MaterialTheme.typography.labelMedium,
                  color = Color.White.copy(alpha = 0.88f),
                )
              }
            }
          }
        }

        // Bottom info & restricted/active action area
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (!target.bio.isNullOrBlank()) {
            Text(
              text = target.bio,
              style = MaterialTheme.typography.bodyMedium,
              color = Color(0xFF475569),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Text(
            text = "Tap photo to expand full screen",
            style = MaterialTheme.typography.labelSmall,
            color = MutedSlate,
          )
          when {
            target.isBanned -> {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFFEF2F2),
                border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                modifier = Modifier.fillMaxWidth().testTag("profile_preview_banned_notice"),
              ) {
                Text(
                  text = "Banned account — active chat and calls are disabled.",
                  style = MaterialTheme.typography.labelMedium,
                  color = Color(0xFFB91C1C),
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
              }
            }
            target.isBlocked -> {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFFFFBEB),
                border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "Blocked contact — unblock from chat options to resume chatting.",
                  style = MaterialTheme.typography.labelMedium,
                  color = Color(0xFF92400E),
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
              }
            }
            onOpenChat != null -> {
              Button(
                onClick = {
                  onDismiss()
                  onOpenChat()
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                modifier = Modifier.fillMaxWidth().testTag("profile_preview_open_chat"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.Chat,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Chat", color = Color.White, fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun FullScreenPhotoViewerDialog(
  title: String,
  username: String? = null,
  photoUrl: String?,
  isBanned: Boolean = false,
  onDismiss: () -> Unit,
) {
  val cleanPhoto = photoUrl?.takeIf { it.isNotBlank() && !it.startsWith("preset:") }
  val initials =
    title
      .trim()
      .split(" ")
      .filter { it.isNotBlank() }
      .take(2)
      .joinToString("") { it.first().uppercaseChar().toString() }
      .ifEmpty { "CF" }

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
      ),
  ) {
    BackHandler(onBack = onDismiss)
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(Color(0xFF0A0A0E))
          .clickable(onClick = onDismiss)
          .testTag("fullscreen_photo_viewer"),
      contentAlignment = Alignment.Center,
    ) {
      if (cleanPhoto != null) {
        CloudSafeImage(
          model = cleanPhoto,
          contentDescription = "$title full screen photo",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Box(
          modifier =
            Modifier.size(220.dp)
              .clip(RoundedCornerShape(32.dp))
              .background(Brush.linearGradient(listOf(RoyalBlue, PrimaryBlue, SkyBlue))),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = initials,
            fontSize = 72.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
          )
        }
      }

      Row(
        modifier =
          Modifier.fillMaxWidth()
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = CircleShape,
          color = Color.Black.copy(alpha = 0.55f),
          modifier = Modifier.size(48.dp),
        ) {
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.fillMaxSize().testTag("fullscreen_photo_back"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
              tint = Color.White,
            )
          }
        }
        if (isBanned) {
          BannedStatusChip()
        }
      }

      Column(
        modifier =
          Modifier.fillMaxWidth()
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .background(
              Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)))
            )
            .padding(horizontal = 20.dp, vertical = 18.dp),
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = Color.White,
        )
        if (!username.isNullOrBlank()) {
          Text(
            text = "@$username",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.85f),
          )
        }
      }
    }
  }
}

@Composable
fun ChatItemCompactMenuDialog(
  title: String,
  avatarUrl: String?,
  isGroup: Boolean,
  isBanned: Boolean,
  isBlocked: Boolean,
  onDismiss: () -> Unit,
  onOpenChat: () -> Unit,
  onViewContact: () -> Unit,
  onRename: () -> Unit,
  onToggleBlock: () -> Unit,
  onDelete: () -> Unit,
  onReport: () -> Unit = {},
  onPermanentlyDelete: () -> Unit = {},
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = Color.White,
      shadowElevation = 10.dp,
      border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 32.dp)
          .widthIn(max = 310.dp)
          .testTag("chat_item_compact_menu"),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
      ) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          UserAvatar(
            name = title,
            avatarUrl = avatarUrl,
            size = 44.dp,
            isGroup = isGroup,
            modifier = Modifier.clip(CircleShape).clickable {
              onDismiss()
              onViewContact()
            },
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = title,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF0F172A),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                when {
                  isBanned -> "Banned account"
                  isBlocked -> "Blocked"
                  isGroup -> "Group conversation"
                  else -> "Chat options"
                },
              style = MaterialTheme.typography.labelSmall,
              color =
                when {
                  isBanned -> Color(0xFFB91C1C)
                  isBlocked -> Color(0xFFD97706)
                  else -> MutedSlate
                },
            )
          }
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isBanned) Color(0xFFE2E8F0) else PrimaryBlue,
            modifier =
              Modifier.clip(RoundedCornerShape(12.dp))
                .clickable {
                  onDismiss()
                  onOpenChat()
                }
                .testTag("chat_menu_open_chat"),
          ) {
            Text(
              text = if (isBanned) "Banned" else "Open",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = if (isBanned) Color(0xFF64748B) else Color.White,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            )
          }
        }

        HorizontalDivider(color = Color(0xFFF1F5F9), modifier = Modifier.padding(vertical = 4.dp))

        CompactWhiteMenuRow(
          icon = Icons.Filled.Person,
          label = "View Contact",
          tint = Color(0xFF0F172A),
          testTag = "chat_menu_view_contact",
          onClick = {
            onDismiss()
            onViewContact()
          },
        )
        CompactWhiteMenuRow(
          icon = Icons.Filled.Flag,
          label = "Report",
          tint = Color(0xFFEF4444),
          testTag = "chat_menu_report",
          onClick = {
            onDismiss()
            onReport()
          },
        )
        CompactWhiteMenuRow(
          icon = Icons.Filled.Edit,
          label = "Rename",
          tint = PrimaryBlue,
          testTag = "chat_menu_rename",
          onClick = {
            onDismiss()
            onRename()
          },
        )
        CompactWhiteMenuRow(
          icon = Icons.Filled.Block,
          label = if (isBlocked) "Unblock" else "Block",
          tint = Color(0xFFD97706),
          testTag = "chat_menu_block",
          onClick = {
            onDismiss()
            onToggleBlock()
          },
        )
        CompactWhiteMenuRow(
          icon = Icons.Filled.DeleteOutline,
          label = "Delete",
          tint = Color(0xFFDC2626),
          testTag = "chat_menu_delete",
          onClick = {
            onDismiss()
            onDelete()
          },
        )
        CompactWhiteMenuRow(
          icon = Icons.Filled.DeleteForever,
          label = "Permanently Delete",
          tint = Color(0xFF991B1B),
          testTag = "chat_menu_permanently_delete",
          onClick = {
            onDismiss()
            onPermanentlyDelete()
          },
        )
      }
    }
  }
}

@Composable
private fun CompactWhiteMenuRow(
  icon: ImageVector,
  label: String,
  tint: Color,
  testTag: String,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clickable(onClick = onClick)
        .testTag(testTag)
        .padding(horizontal = 18.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = tint,
      modifier = Modifier.size(20.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.bodyLarge,
      fontWeight = FontWeight.Medium,
      color = tint,
    )
  }
}

@Composable
fun RenameChatDialog(
  initialTitle: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var titleInput by remember(initialTitle) { mutableStateOf(initialTitle) }
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = Color.White,
      shadowElevation = 10.dp,
      modifier = Modifier.fillMaxWidth().widthIn(max = 320.dp).testTag("rename_chat_dialog"),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Rename Chat",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = Color(0xFF0F172A),
        )
        OutlinedTextField(
          value = titleInput,
          onValueChange = { titleInput = it.take(60) },
          label = { Text("Chat name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("rename_chat_input"),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.action_cancel))
          }
          Spacer(modifier = Modifier.width(8.dp))
          Button(
            onClick = {
              val clean = titleInput.trim()
              if (clean.isNotEmpty()) {
                onConfirm(clean)
                onDismiss()
              }
            },
            enabled = titleInput.trim().isNotEmpty(),
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
            modifier = Modifier.testTag("rename_chat_save"),
          ) {
            Text("Save", color = Color.White)
          }
        }
      }
    }
  }
}

@Composable
fun ChatFeedBottomBar(
  selectedTab: FeedFilterTab,
  selectedBottomNav: BottomNavDestination,
  onSelectChats: () -> Unit,
  onSelectGroups: () -> Unit,
  onCenterClick: () -> Unit,
  onSelectCalls: () -> Unit,
  onSelectSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shadowElevation = 8.dp,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
      HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .navigationBarsPadding()
            .height(64.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val chatsSelected =
          selectedBottomNav == BottomNavDestination.HOME && selectedTab == FeedFilterTab.CHATS
        val groupsSelected =
          selectedBottomNav == BottomNavDestination.HOME && selectedTab == FeedFilterTab.GROUPS
        val callsSelected =
          selectedBottomNav == BottomNavDestination.HOME && selectedTab == FeedFilterTab.CALLS
        val settingsSelected =
          selectedBottomNav == BottomNavDestination.SETTINGS ||
            selectedBottomNav == BottomNavDestination.PROFILE

        BottomNavItem(
          label = stringResource(R.string.tab_chats),
          icon =
            if (chatsSelected) Icons.AutoMirrored.Filled.Chat
            else Icons.AutoMirrored.Outlined.Chat,
          selected = chatsSelected,
          testTag = "nav_chats",
          onClick = onSelectChats,
          modifier = Modifier.weight(1f),
        )
        BottomNavItem(
          label = stringResource(R.string.tab_groups),
          icon = if (groupsSelected) Icons.Filled.Group else Icons.Outlined.Group,
          selected = groupsSelected,
          testTag = "nav_groups",
          onClick = onSelectGroups,
          modifier = Modifier.weight(1f),
        )

        // Strictly centered & vertically aligned blue "+" circular action button
        Box(
          modifier = Modifier.weight(1f),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier =
              Modifier.size(48.dp)
                .shadow(6.dp, CircleShape, spotColor = PrimaryBlue.copy(alpha = 0.38f))
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(RoyalBlue, PrimaryBlue, SkyBlue)))
                .clickable(onClick = onCenterClick)
                .testTag("nav_center_add_story_button"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.Add,
              contentDescription = "Create Story",
              tint = Color.White,
              modifier = Modifier.size(24.dp),
            )
          }
        }

        BottomNavItem(
          label = stringResource(R.string.tab_calls),
          icon = if (callsSelected) Icons.Filled.Call else Icons.Outlined.Call,
          selected = callsSelected,
          testTag = "nav_calls",
          onClick = onSelectCalls,
          modifier = Modifier.weight(1f),
        )
        BottomNavItem(
          label = stringResource(R.string.nav_settings),
          icon = if (settingsSelected) Icons.Filled.Settings else Icons.Outlined.Settings,
          selected = settingsSelected,
          testTag = "nav_settings",
          onClick = onSelectSettings,
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun BottomNavItem(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tint =
    if (selected) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.onSurfaceVariant
  Column(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onClick)
        .testTag(testTag)
        .padding(horizontal = 4.dp, vertical = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = tint,
      modifier = Modifier.size(22.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = tint,
      maxLines = 1,
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
    )
  }
}

@Composable
fun EmptyFeedState(
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(28.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_empty_chats_1795763749524),
      contentDescription = title,
      contentScale = ContentScale.Crop,
      modifier = Modifier.size(160.dp).clip(RoundedCornerShape(28.dp)),
    )
    Spacer(modifier = Modifier.height(16.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = MutedSlate,
      textAlign = TextAlign.Center,
    )
  }
}

fun formatChatTimestamp(timestamp: Timestamp?): String {
  val date = timestamp?.toDate() ?: return "Now"
  val nowCal = Calendar.getInstance()
  val msgCal = Calendar.getInstance().apply { time = date }
  return if (
    nowCal.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
      nowCal.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR)
  ) {
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
  } else {
    SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
  }
}
