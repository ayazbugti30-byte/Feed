package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Compresses and Base64-encodes a gallery image Uri into a Firestore-syncable `data:image/jpeg;base64,...`
 * URL so profile banners, avatars, and story images render live across all devices.
 */
suspend fun encodeImageUriToDataUrl(
  context: Context,
  uri: Uri,
  maxDimPx: Int = 720,
  maxChars: Int = 110_000,
): String? =
  withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, boundsOptions)
        }
        val origW = boundsOptions.outWidth
        val origH = boundsOptions.outHeight
        if (origW <= 0 || origH <= 0) return@runCatching null

        var sampleSize = 1
        while (max(origW, origH) / sampleSize > maxDimPx * 2) {
          sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded =
          resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
          } ?: return@runCatching null

        val maxSide = max(decoded.width, decoded.height)
        val baseScaled =
          if (maxSide > maxDimPx) {
            val scale = maxDimPx.toFloat() / maxSide.toFloat()
            val targetW = (decoded.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (decoded.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
              if (it !== decoded) decoded.recycle()
            }
          } else {
            decoded
          }

        val scaleFactors = listOf(1.0f, 0.72f, 0.50f, 0.35f, 0.25f)
        val qualitySteps = listOf(80, 66, 52, 38)
        var encodedDataUrl: String? = null

        outer@ for (factor in scaleFactors) {
          val candidateBmp =
            if (factor >= 0.99f) {
              baseScaled
            } else {
              val w = (baseScaled.width * factor).roundToInt().coerceAtLeast(1)
              val h = (baseScaled.height * factor).roundToInt().coerceAtLeast(1)
              Bitmap.createScaledBitmap(baseScaled, w, h, true)
            }
          for (q in qualitySteps) {
            val baos = ByteArrayOutputStream()
            candidateBmp.compress(Bitmap.CompressFormat.JPEG, q, baos)
            val candidate =
              "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            if (candidate.length <= maxChars) {
              encodedDataUrl = candidate
              if (candidateBmp !== baseScaled) candidateBmp.recycle()
              break@outer
            }
          }
          if (candidateBmp !== baseScaled) candidateBmp.recycle()
        }

        baseScaled.recycle()
        encodedDataUrl
      }
      .getOrNull()
  }

private fun decodeDataImageBitmap(dataUrl: String): ImageBitmap? =
  runCatching {
      val commaIdx = dataUrl.indexOf(',')
      val base64Part = if (commaIdx >= 0) dataUrl.substring(commaIdx + 1) else dataUrl
      val bytes = Base64.decode(base64Part, Base64.DEFAULT)
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }
    .getOrNull()

fun bannerPresetGradientColors(model: String): List<Color>? =
  when (model) {
    "preset:banner_royal" -> listOf(Color(0xFF1E3A8A), Color(0xFF2563EB), Color(0xFF38BDF8))
    "preset:banner_ocean" -> listOf(Color(0xFF0F766E), Color(0xFF06B6D4), Color(0xFF3B82F6))
    "preset:banner_sunset" -> listOf(Color(0xFF7C3AED), Color(0xFFEC4899), Color(0xFFF59E0B))
    "preset:banner_midnight" -> listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF3B82F6))
    else -> null
  }

/**
 * Renders preset gradients, synced Base64 `data:image/...` strings, and standard `https://` / `content://` URIs.
 */
@Composable
fun CloudSafeImage(
  model: String?,
  contentDescription: String?,
  contentScale: ContentScale = ContentScale.Crop,
  modifier: Modifier = Modifier,
) {
  if (model.isNullOrBlank()) return

  val presetColors = bannerPresetGradientColors(model)
  if (presetColors != null) {
    Box(modifier = modifier.background(Brush.linearGradient(presetColors)))
    return
  }

  if (model.startsWith("data:image", ignoreCase = true)) {
    val bitmap = remember(model) { decodeDataImageBitmap(model) }
    if (bitmap != null) {
      Image(
        bitmap = bitmap,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier,
      )
    }
  } else {
    AsyncImage(
      model = model,
      contentDescription = contentDescription,
      contentScale = contentScale,
      modifier = modifier,
    )
  }
}

