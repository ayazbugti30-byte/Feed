package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
  maxChars: Int = 115_000,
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
        val scaled =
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

        var quality = 78
        var encodedDataUrl: String? = null
        while (quality >= 28) {
          val baos = ByteArrayOutputStream()
          scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
          val bytes = baos.toByteArray()
          val candidate =
            "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
          if (candidate.length <= maxChars) {
            encodedDataUrl = candidate
            break
          }
          quality -= 12
        }

        if (encodedDataUrl == null) {
          val tinyW = (scaled.width * 0.6f).roundToInt().coerceAtLeast(1)
          val tinyH = (scaled.height * 0.6f).roundToInt().coerceAtLeast(1)
          val tiny = Bitmap.createScaledBitmap(scaled, tinyW, tinyH, true)
          val baos = ByteArrayOutputStream()
          tiny.compress(Bitmap.CompressFormat.JPEG, 55, baos)
          val candidate =
            "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
          if (candidate.length <= maxChars) {
            encodedDataUrl = candidate
          }
          if (tiny !== scaled) tiny.recycle()
        }

        scaled.recycle()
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

/**
 * Renders both synced Base64 `data:image/...` strings and standard `https://` / `content://` image URIs.
 */
@Composable
fun CloudSafeImage(
  model: String?,
  contentDescription: String?,
  contentScale: ContentScale = ContentScale.Crop,
  modifier: Modifier = Modifier,
) {
  if (model.isNullOrBlank()) return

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
