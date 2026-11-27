package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * WhatsApp-style subtle tiled doodle wallpaper supporting both White (light) and Black (dark) themes.
 */
@Composable
fun ChatDoodleWallpaper(
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
) {
  val bgColor = if (isDarkTheme) Color(0xFF0B141A) else Color(0xFFEFEAE2)
  val patternColor =
    if (isDarkTheme) Color(0xFF8696A0).copy(alpha = 0.085f)
    else Color(0xFF667781).copy(alpha = 0.095f)

  Box(modifier = modifier.fillMaxSize().background(bgColor)) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cellPx = 82.dp.toPx()
      val strokePx = 1.35.dp.toPx()
      val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
      val cols = (size.width / cellPx).toInt() + 2
      val rows = (size.height / cellPx).toInt() + 2

      for (row in 0..rows) {
        val xOffset = if (row % 2 == 1) cellPx * 0.45f else 0f
        for (col in 0..cols) {
          val cx = col * cellPx + xOffset
          val cy = row * cellPx
          val motif = (row * 5 + col * 3) % 8
          drawDoodleMotif(
            motif = motif,
            center = Offset(cx, cy),
            unit = cellPx * 0.24f,
            color = patternColor,
            stroke = stroke,
          )
        }
      }
    }
  }
}

private fun DrawScope.drawDoodleMotif(
  motif: Int,
  center: Offset,
  unit: Float,
  color: Color,
  stroke: Stroke,
) {
  when (motif) {
    0 -> {
      // Speech bubble
      drawRoundRect(
        color = color,
        topLeft = Offset(center.x - unit, center.y - unit * 0.72f),
        size = Size(unit * 2f, unit * 1.4f),
        cornerRadius = CornerRadius(unit * 0.45f, unit * 0.45f),
        style = stroke,
      )
      val tail =
        Path().apply {
          moveTo(center.x - unit * 0.4f, center.y + unit * 0.68f)
          lineTo(center.x - unit * 0.65f, center.y + unit * 1.05f)
          lineTo(center.x - unit * 0.05f, center.y + unit * 0.68f)
        }
      drawPath(tail, color = color, style = stroke)
    }
    1 -> {
      // Musical note
      drawCircle(
        color = color,
        radius = unit * 0.28f,
        center = Offset(center.x - unit * 0.35f, center.y + unit * 0.45f),
        style = stroke,
      )
      drawCircle(
        color = color,
        radius = unit * 0.28f,
        center = Offset(center.x + unit * 0.45f, center.y + unit * 0.3f),
        style = stroke,
      )
      val stem =
        Path().apply {
          moveTo(center.x - unit * 0.08f, center.y + unit * 0.42f)
          lineTo(center.x - unit * 0.08f, center.y - unit * 0.65f)
          lineTo(center.x + unit * 0.72f, center.y - unit * 0.8f)
          lineTo(center.x + unit * 0.72f, center.y + unit * 0.28f)
        }
      drawPath(stem, color = color, style = stroke)
    }
    2 -> {
      // Headphones
      drawArc(
        color = color,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(center.x - unit * 0.85f, center.y - unit * 0.85f),
        size = Size(unit * 1.7f, unit * 1.55f),
        style = stroke,
      )
      drawRoundRect(
        color = color,
        topLeft = Offset(center.x - unit * 1.0f, center.y - unit * 0.05f),
        size = Size(unit * 0.42f, unit * 0.72f),
        cornerRadius = CornerRadius(unit * 0.2f),
        style = stroke,
      )
      drawRoundRect(
        color = color,
        topLeft = Offset(center.x + unit * 0.58f, center.y - unit * 0.05f),
        size = Size(unit * 0.42f, unit * 0.72f),
        cornerRadius = CornerRadius(unit * 0.2f),
        style = stroke,
      )
    }
    3 -> {
      // Paper plane
      val plane =
        Path().apply {
          moveTo(center.x - unit * 0.9f, center.y)
          lineTo(center.x + unit * 0.9f, center.y - unit * 0.65f)
          lineTo(center.x + unit * 0.35f, center.y + unit * 0.75f)
          close()
          moveTo(center.x - unit * 0.1f, center.y + unit * 0.2f)
          lineTo(center.x + unit * 0.9f, center.y - unit * 0.65f)
        }
      drawPath(plane, color = color, style = stroke)
    }
    4 -> {
      // 5-point star outline
      val star = Path()
      val outer = unit * 0.85f
      val inner = unit * 0.38f
      for (i in 0 until 10) {
        val r = if (i % 2 == 0) outer else inner
        val angle = Math.toRadians((i * 36.0) - 90.0)
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
      }
      star.close()
      drawPath(star, color = color, style = stroke)
    }
    5 -> {
      // Smiley circle
      drawCircle(color = color, radius = unit * 0.82f, center = center, style = stroke)
      drawCircle(
        color = color,
        radius = unit * 0.09f,
        center = Offset(center.x - unit * 0.28f, center.y - unit * 0.18f),
      )
      drawCircle(
        color = color,
        radius = unit * 0.09f,
        center = Offset(center.x + unit * 0.28f, center.y - unit * 0.18f),
      )
      drawArc(
        color = color,
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(center.x - unit * 0.42f, center.y - unit * 0.12f),
        size = Size(unit * 0.84f, unit * 0.58f),
        style = stroke,
      )
    }
    6 -> {
      // Mini camera
      drawRoundRect(
        color = color,
        topLeft = Offset(center.x - unit * 0.9f, center.y - unit * 0.55f),
        size = Size(unit * 1.8f, unit * 1.15f),
        cornerRadius = CornerRadius(unit * 0.25f),
        style = stroke,
      )
      drawCircle(
        color = color,
        radius = unit * 0.35f,
        center = Offset(center.x, center.y + unit * 0.02f),
        style = stroke,
      )
    }
    else -> {
      // Heart outline
      val heart =
        Path().apply {
          moveTo(center.x, center.y + unit * 0.72f)
          cubicTo(
            center.x - unit * 1.15f,
            center.y + unit * 0.05f,
            center.x - unit * 0.8f,
            center.y - unit * 0.85f,
            center.x,
            center.y - unit * 0.25f,
          )
          cubicTo(
            center.x + unit * 0.8f,
            center.y - unit * 0.85f,
            center.x + unit * 1.15f,
            center.y + unit * 0.05f,
            center.x,
            center.y + unit * 0.72f,
          )
        }
      drawPath(heart, color = color, style = stroke)
    }
  }
}
