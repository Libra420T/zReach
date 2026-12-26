package com.zreach.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.zreach.app.data.ThemeBitmapCache
import com.zreach.app.model.CursorStyle
import com.zreach.app.model.OrbitPillStyle
import com.zreach.app.model.PadAction
import com.zreach.app.model.PadCursorTheme
import com.zreach.app.model.PadVisualStyle
import com.zreach.app.model.ZReachConfig
import com.zreach.app.model.ZReachThemes
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

fun ZReachConfig.asDisplayTheme(): PadCursorTheme = PadCursorTheme(
  id = activeThemeId,
  name = "Current",
  subtitle = "${padVisualStyle.label} • ${cursorStyle.label}",
  isBuiltIn = false,
  padVisualStyle = padVisualStyle,
  padFillColorArgb = padFillColorArgb,
  padSecondaryColorArgb = padSecondaryColorArgb,
  padAccentColorArgb = padAccentColorArgb,
  padActiveOpacity = padActiveOpacity,
  padIdleOpacity = padIdleOpacity,
  padShowCrosshair = padShowCrosshair,
  padShowOrbitButtons = padShowOrbitButtons,
  orbitPillStyle = orbitPillStyle,
  cursorStyle = cursorStyle,
  cursorColorArgb = cursorColorArgb,
  cursorOutlineColorArgb = cursorOutlineColorArgb,
  cursorGlowEnabled = cursorGlowEnabled,
  cursorOpacity = cursorOpacity,
  padImagePath = padImagePath,
  padImageOpacity = padImageOpacity,
  padImageTintAlpha = padImageTintAlpha,
  padImageZoom = padImageZoom,
  cursorImagePath = cursorImagePath,
)

@Composable
fun rememberCachedThemeImageBitmap(path: String?): ImageBitmap? {
  return remember(path) {
    ThemeBitmapCache.getBitmap(path)?.asImageBitmap()
  }
}

@Composable
fun PadThemeCanvasPreview(
  theme: PadCursorTheme,
  modifier: Modifier = Modifier,
  showRimDash: Boolean = true,
  isTouching: Boolean = false,
  thumbLocalX: Float = -1f,
  thumbLocalY: Float = -1f,
  isOnRightHalf: Boolean = true,
  orbitTopAction: PadAction = PadAction.MINIMIZE_PAD,
  orbitSideAction: PadAction = PadAction.NAV_BACK,
  orbitBottomAction: PadAction = PadAction.TOGGLE_SCROLL_MODE,
  padRadiusFraction: Float = 0.38f,
) {
  val padImageBitmap = rememberCachedThemeImageBitmap(theme.padImagePath)

  Canvas(modifier = modifier) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val center = Offset(cx, cy)
    val r = (size.minDimension * padRadiusFraction).coerceAtLeast(6f)
    val fill = Color(theme.padFillColorArgb)
    val secondary = Color(theme.padSecondaryColorArgb)
    val accent = Color(theme.padAccentColorArgb)
    val alpha = theme.padActiveOpacity.coerceIn(0.25f, 1.0f)

    // 1. Interior fill (custom circular photo + tint scrim, OR refined style finish)
    if (padImageBitmap != null) {
      drawCircle(color = fill.copy(alpha = 0.85f * alpha), radius = r, center = center)
      val clipOval = Path().apply {
        addOval(Rect(cx - r, cy - r, cx + r, cy + r))
      }
      clipPath(clipOval) {
        val diameter = (r * 2f).roundToInt().coerceAtLeast(1)
        val topLeft = IntOffset((cx - r).roundToInt(), (cy - r).roundToInt())
        withTransform({
          scale(
            scaleX = theme.padImageZoom.coerceIn(1f, 2.5f),
            scaleY = theme.padImageZoom.coerceIn(1f, 2.5f),
            pivot = center,
          )
        }) {
          drawImage(
            image = padImageBitmap,
            dstOffset = topLeft,
            dstSize = IntSize(diameter, diameter),
            alpha = (theme.padImageOpacity.coerceIn(0.15f, 1f) * alpha),
          )
        }
      }
      if (theme.padImageTintAlpha > 0.01f) {
        drawCircle(
          color = fill.copy(alpha = theme.padImageTintAlpha.coerceIn(0f, 0.80f) * alpha),
          radius = r,
          center = center,
        )
      }
    } else {
      when (theme.padVisualStyle) {
        PadVisualStyle.FROSTED_RING -> {
          val brush = Brush.verticalGradient(
            colors = listOf(
              lerp(fill, Color.White, 0.09f).copy(alpha = 0.86f * alpha),
              fill.copy(alpha = 0.84f * alpha),
              secondary.copy(alpha = 0.88f * alpha),
            ),
            startY = cy - r,
            endY = cy + r,
          )
          drawCircle(brush = brush, radius = r, center = center)
        }

        PadVisualStyle.SOLID_TONAL -> {
          drawCircle(color = fill.copy(alpha = 0.96f * alpha), radius = r, center = center)
        }

        PadVisualStyle.NEON_GLOW -> {
          val brush = Brush.linearGradient(
            colors = listOf(
              fill.copy(alpha = 0.92f * alpha),
              lerp(secondary, accent, 0.14f).copy(alpha = 0.94f * alpha),
            ),
            start = Offset(cx - r, cy - r),
            end = Offset(cx + r, cy + r),
          )
          drawCircle(brush = brush, radius = r, center = center)
        }

        PadVisualStyle.GRADIENT_AURORA -> {
          val brush = Brush.linearGradient(
            colors = listOf(
              fill.copy(alpha = 0.94f * alpha),
              secondary.copy(alpha = 0.94f * alpha),
              lerp(secondary, accent, 0.28f).copy(alpha = 0.92f * alpha),
            ),
            start = Offset(cx - r * 0.8f, cy - r * 0.8f),
            end = Offset(cx + r * 0.85f, cy + r * 0.85f),
          )
          drawCircle(brush = brush, radius = r, center = center)
        }

        PadVisualStyle.ORBITAL_SHEEN -> {
          val brush = Brush.verticalGradient(
            colors = listOf(
              lerp(secondary, Color.White, 0.14f).copy(alpha = 0.95f * alpha),
              fill.copy(alpha = 0.94f * alpha),
              secondary.copy(alpha = 0.95f * alpha),
            ),
            startY = cy - r,
            endY = cy + r,
          )
          drawCircle(brush = brush, radius = r, center = center)
        }

        PadVisualStyle.MINIMAL_OUTLINE -> {
          drawCircle(color = fill.copy(alpha = 0.24f * alpha), radius = r, center = center)
        }
      }
    }

    // 2. Neon halo glow & top glass sheen
    if (theme.padVisualStyle == PadVisualStyle.NEON_GLOW || isTouching) {
      drawCircle(
        color = accent.copy(alpha = if (theme.padVisualStyle == PadVisualStyle.NEON_GLOW) 0.34f * alpha else 0.24f * alpha),
        radius = r,
        center = center,
        style = Stroke(width = 4.2.dp.toPx()),
      )
    }

    if (
      theme.padVisualStyle == PadVisualStyle.FROSTED_RING ||
      theme.padVisualStyle == PadVisualStyle.GRADIENT_AURORA ||
      theme.padVisualStyle == PadVisualStyle.ORBITAL_SHEEN
    ) {
      val inset = 2.5.dp.toPx().coerceAtMost(r * 0.2f)
      drawArc(
        color = Color.White.copy(alpha = if (theme.padVisualStyle == PadVisualStyle.ORBITAL_SHEEN) 0.38f else 0.24f),
        startAngle = -140f,
        sweepAngle = 82f,
        useCenter = false,
        topLeft = Offset(cx - r + inset, cy - r + inset),
        size = androidx.compose.ui.geometry.Size((r - inset) * 2f, (r - inset) * 2f),
        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
      )
    }

    // 3. Rim dash & crosshair
    if (showRimDash && r >= 18.dp.toPx()) {
      drawCircle(
        color = accent.copy(alpha = 0.36f),
        radius = r * 0.84f,
        center = center,
        style = Stroke(
          width = 1.1.dp.toPx(),
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
        ),
      )
    }

    if (theme.padShowCrosshair) {
      val gAlpha = if (padImageBitmap != null) 0.40f else 0.26f
      drawCircle(
        color = accent.copy(alpha = gAlpha),
        radius = r * 0.42f,
        center = center,
        style = Stroke(width = 1.dp.toPx()),
      )
      val len = r * 0.24f
      drawLine(accent.copy(alpha = gAlpha), Offset(cx - len, cy), Offset(cx + len, cy), 1.dp.toPx())
      drawLine(accent.copy(alpha = gAlpha), Offset(cx, cy - len), Offset(cx, cy + len), 1.dp.toPx())
    }

    // 4. Outer border ring
    val strokeW = when (theme.padVisualStyle) {
      PadVisualStyle.ORBITAL_SHEEN -> 2.5.dp.toPx()
      PadVisualStyle.NEON_GLOW, PadVisualStyle.SOLID_TONAL -> 2.2.dp.toPx()
      else -> 1.8.dp.toPx()
    }
    if (theme.padVisualStyle == PadVisualStyle.ORBITAL_SHEEN) {
      val chromeRing = Brush.sweepGradient(
        colors = listOf(
          accent,
          lerp(accent, Color.White, 0.45f),
          lerp(secondary, accent, 0.45f),
          accent,
          lerp(accent, Color.White, 0.35f),
          accent,
        ),
        center = center,
      )
      drawCircle(brush = chromeRing, radius = r, center = center, style = Stroke(width = strokeW))
    } else {
      drawCircle(color = accent.copy(alpha = alpha), radius = r, center = center, style = Stroke(width = strokeW))
    }

    // 5. Live touch indicator
    if (isTouching && thumbLocalX >= 0f && thumbLocalY >= 0f) {
      val touchPt = Offset(thumbLocalX, thumbLocalY)
      drawCircle(color = accent.copy(alpha = 0.30f), radius = 15.dp.toPx(), center = touchPt)
      drawCircle(color = accent.copy(alpha = 0.92f), radius = 5.dp.toPx(), center = touchPt)
    }

    // 6. Orbit satellite pills
    if (theme.padShowOrbitButtons) {
      val orbitR = r + (r * 0.24f).coerceIn(4.dp.toPx(), 8.dp.toPx())
      val pillR = (r * 0.16f).coerceIn(3.dp.toPx(), 5.5.dp.toPx())
      val angles = if (isOnRightHalf) listOf(-122.0, 180.0, 122.0) else listOf(-58.0, 0.0, 58.0)
      val actions = listOf(orbitTopAction, orbitSideAction, orbitBottomAction)
      val resolvedOrbitStyle = when (theme.orbitPillStyle) {
        OrbitPillStyle.MATCH_THEME -> when (theme.padVisualStyle) {
          PadVisualStyle.NEON_GLOW -> OrbitPillStyle.NEON_OUTLINE
          PadVisualStyle.SOLID_TONAL -> OrbitPillStyle.SOLID_CHIP
          else -> OrbitPillStyle.FROSTED_CAPSULE
        }
        else -> theme.orbitPillStyle
      }
      val lightAccent = ZReachThemes.isLightColor(theme.padAccentColorArgb)
      actions.forEachIndexed { idx, act ->
        if (act != PadAction.NONE) {
          val rad = Math.toRadians(angles[idx])
          val oc = Offset(cx + (cos(rad) * orbitR).toFloat(), cy + (sin(rad) * orbitR).toFloat())
          val pillBg = if (resolvedOrbitStyle == OrbitPillStyle.SOLID_CHIP) {
            accent
          } else {
            fill.copy(alpha = 0.92f)
          }
          val pillStroke = if (resolvedOrbitStyle == OrbitPillStyle.SOLID_CHIP) {
            if (lightAccent) Color.White else Color.White.copy(alpha = 0.6f)
          } else {
            accent
          }
          drawCircle(color = pillBg, radius = pillR, center = oc)
          drawCircle(color = pillStroke, radius = pillR, center = oc, style = Stroke(width = 1.1.dp.toPx()))
        }
      }
    }
  }
}

@Composable
fun CursorThemeCanvasPreview(
  theme: PadCursorTheme,
  cursorSizeDp: Float = 28f,
  dragLock: Boolean = false,
  scrollMode: Boolean = false,
  centeredHotspot: Boolean = false,
  hotspotOffset: Offset? = null,
  modifier: Modifier = Modifier,
) {
  val cursorImg = rememberCachedThemeImageBitmap(theme.cursorImagePath)

  Canvas(modifier = modifier) {
    val cFill = Color(theme.cursorColorArgb).copy(alpha = theme.cursorOpacity.coerceIn(0.2f, 1f))
    val cOutline = Color(theme.cursorOutlineColorArgb).copy(alpha = theme.cursorOpacity.coerceIn(0.2f, 1f))
    val s = cursorSizeDp.dp.toPx()

    val arrowOrigin = hotspotOffset ?: if (centeredHotspot) {
      Offset(size.width * 0.5f - s * 0.28f, size.height * 0.5f - s * 0.42f)
    } else {
      Offset(size.width * 0.38f, size.height * 0.26f)
    }
    val radialCenter = hotspotOffset ?: Offset(size.width * 0.5f, size.height * 0.5f)

    if (dragLock || scrollMode) {
      val modeColor = if (dragLock) Color(0xFFFF7A8A) else Color(0xFF5CE8B2)
      val haloCenter = if (
        theme.cursorStyle == CursorStyle.POINTER_ARROW ||
        theme.cursorStyle == CursorStyle.LUMINOUS_DART
      ) {
        arrowOrigin
      } else {
        radialCenter
      }
      drawCircle(
        color = modeColor,
        radius = s * 0.54f,
        center = haloCenter,
        style = Stroke(width = 2.dp.toPx()),
      )
    }

    when (theme.cursorStyle) {
      CursorStyle.POINTER_ARROW -> {
        val h = s * 0.92f
        val w = s * 0.66f
        val cx = arrowOrigin.x
        val cy = arrowOrigin.y
        val p = Path().apply {
          moveTo(cx, cy)
          lineTo(cx, cy + h)
          lineTo(cx + w * 0.36f, cy + h * 0.74f)
          lineTo(cx + w * 0.62f, cy + h * 1.05f)
          lineTo(cx + w * 0.80f, cy + h * 0.95f)
          lineTo(cx + w * 0.54f, cy + h * 0.65f)
          lineTo(cx + w, cy + h * 0.62f)
          close()
        }
        if (theme.cursorGlowEnabled) {
          drawPath(p, color = cFill.copy(alpha = 0.28f), style = Stroke(width = 4.2.dp.toPx(), join = StrokeJoin.Round))
        }
        drawPath(p, color = cFill)
        drawPath(p, color = cOutline, style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round))
      }

      CursorStyle.LUMINOUS_DART -> {
        val h = s * 0.94f
        val w = s * 0.72f
        val cx = arrowOrigin.x
        val cy = arrowOrigin.y
        val p = Path().apply {
          moveTo(cx, cy)
          lineTo(cx + w * 0.22f, cy + h)
          lineTo(cx + w * 0.44f, cy + h * 0.66f)
          lineTo(cx + w, cy + h * 0.50f)
          close()
        }
        if (theme.cursorGlowEnabled) {
          drawPath(p, color = cFill.copy(alpha = 0.34f), style = Stroke(width = 4.8.dp.toPx(), join = StrokeJoin.Round))
        }
        drawPath(p, color = cFill)
        drawPath(p, color = cOutline, style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round))
        drawLine(
          color = Color.White.copy(alpha = 0.60f),
          start = Offset(cx + 1.4.dp.toPx(), cy + 1.8.dp.toPx()),
          end = Offset(cx + w * 0.42f, cy + h * 0.60f),
          strokeWidth = 1.1.dp.toPx(),
          cap = StrokeCap.Round,
        )
      }

      CursorStyle.PRECISION_RING -> {
        if (theme.cursorGlowEnabled) {
          drawCircle(cFill.copy(alpha = 0.30f), radius = s * 0.40f, center = radialCenter, style = Stroke(5.dp.toPx()))
        }
        drawCircle(cOutline, radius = s * 0.40f, center = radialCenter, style = Stroke(3.2.dp.toPx()))
        drawCircle(cFill, radius = s * 0.40f, center = radialCenter, style = Stroke(1.9.dp.toPx()))
        drawCircle(cFill, radius = s * 0.12f, center = radialCenter)
      }

      CursorStyle.TARGET_RETICLE -> {
        val outerR = s * 0.44f
        val innerR = s * 0.21f
        val tickOuter = s * 0.55f
        val tickInner = s * 0.34f
        if (theme.cursorGlowEnabled) {
          drawCircle(cFill.copy(alpha = 0.28f), radius = outerR, center = radialCenter, style = Stroke(4.5.dp.toPx()))
        }
        drawCircle(cOutline, radius = outerR, center = radialCenter, style = Stroke(2.8.dp.toPx()))
        drawLine(cOutline, Offset(radialCenter.x - tickOuter, radialCenter.y), Offset(radialCenter.x - tickInner, radialCenter.y), 2.8.dp.toPx())
        drawLine(cOutline, Offset(radialCenter.x + tickInner, radialCenter.y), Offset(radialCenter.x + tickOuter, radialCenter.y), 2.8.dp.toPx())
        drawLine(cOutline, Offset(radialCenter.x, radialCenter.y - tickOuter), Offset(radialCenter.x, radialCenter.y - tickInner), 2.8.dp.toPx())
        drawLine(cOutline, Offset(radialCenter.x, radialCenter.y + tickInner), Offset(radialCenter.x, radialCenter.y + tickOuter), 2.8.dp.toPx())

        drawCircle(cFill, radius = outerR, center = radialCenter, style = Stroke(1.7.dp.toPx()))
        drawCircle(cFill, radius = innerR, center = radialCenter, style = Stroke(1.5.dp.toPx()))
        drawLine(cFill, Offset(radialCenter.x - tickOuter, radialCenter.y), Offset(radialCenter.x - tickInner, radialCenter.y), 1.7.dp.toPx())
        drawLine(cFill, Offset(radialCenter.x + tickInner, radialCenter.y), Offset(radialCenter.x + tickOuter, radialCenter.y), 1.7.dp.toPx())
        drawLine(cFill, Offset(radialCenter.x, radialCenter.y - tickOuter), Offset(radialCenter.x, radialCenter.y - tickInner), 1.7.dp.toPx())
        drawLine(cFill, Offset(radialCenter.x, radialCenter.y + tickInner), Offset(radialCenter.x, radialCenter.y + tickOuter), 1.7.dp.toPx())
        drawCircle(cFill, radius = s * 0.08f, center = radialCenter)
      }

      CursorStyle.CROSSHAIR -> {
        val r = s * 0.44f
        val g = s * 0.14f
        if (theme.cursorGlowEnabled) {
          drawLine(cFill.copy(alpha = 0.28f), Offset(radialCenter.x - r, radialCenter.y), Offset(radialCenter.x - g, radialCenter.y), 4.6.dp.toPx())
          drawLine(cFill.copy(alpha = 0.28f), Offset(radialCenter.x + g, radialCenter.y), Offset(radialCenter.x + r, radialCenter.y), 4.6.dp.toPx())
          drawLine(cFill.copy(alpha = 0.28f), Offset(radialCenter.x, radialCenter.y - r), Offset(radialCenter.x, radialCenter.y - g), 4.6.dp.toPx())
          drawLine(cFill.copy(alpha = 0.28f), Offset(radialCenter.x, radialCenter.y + g), Offset(radialCenter.x, radialCenter.y + r), 4.6.dp.toPx())
        }
        drawLine(cOutline, Offset(radialCenter.x - r, radialCenter.y), Offset(radialCenter.x - g, radialCenter.y), 3.1.dp.toPx())
        drawLine(cOutline, Offset(radialCenter.x + g, radialCenter.y), Offset(radialCenter.x + r, radialCenter.y), 3.1.dp.toPx())
        drawLine(cOutline, Offset(radialCenter.x, radialCenter.y - r), Offset(radialCenter.x, radialCenter.y - g), 3.1.dp.toPx())
        drawLine(cOutline, Offset(radialCenter.x, radialCenter.y + g), Offset(radialCenter.x, radialCenter.y + r), 3.1.dp.toPx())
        drawLine(cFill, Offset(radialCenter.x - r, radialCenter.y), Offset(radialCenter.x - g, radialCenter.y), 1.8.dp.toPx())
        drawLine(cFill, Offset(radialCenter.x + g, radialCenter.y), Offset(radialCenter.x + r, radialCenter.y), 1.8.dp.toPx())
        drawLine(cFill, Offset(radialCenter.x, radialCenter.y - r), Offset(radialCenter.x, radialCenter.y - g), 1.8.dp.toPx())
        drawLine(cFill, Offset(radialCenter.x, radialCenter.y + g), Offset(radialCenter.x, radialCenter.y + r), 1.8.dp.toPx())
        drawCircle(cFill, radius = 1.8.dp.toPx(), center = radialCenter)
      }

      CursorStyle.MINIMAL_DOT -> {
        val r = s * 0.25f
        if (theme.cursorGlowEnabled) {
          drawCircle(cFill.copy(alpha = 0.34f), radius = r, center = radialCenter, style = Stroke(4.5.dp.toPx()))
        }
        drawCircle(cFill, radius = r, center = radialCenter)
        drawCircle(cOutline, radius = r, center = radialCenter, style = Stroke(1.6.dp.toPx()))
      }

      CursorStyle.IMAGE_MEDALLION -> {
        val r = s * 0.43f
        if (theme.cursorGlowEnabled) {
          drawCircle(cFill.copy(alpha = 0.34f), radius = r, center = radialCenter, style = Stroke(5.dp.toPx()))
        }
        if (cursorImg != null) {
          val clipOval = Path().apply {
            addOval(Rect(radialCenter.x - r, radialCenter.y - r, radialCenter.x + r, radialCenter.y + r))
          }
          clipPath(clipOval) {
            val d = (r * 2f).roundToInt().coerceAtLeast(1)
            drawImage(
              image = cursorImg,
              dstOffset = IntOffset((radialCenter.x - r).roundToInt(), (radialCenter.y - r).roundToInt()),
              dstSize = IntSize(d, d),
              alpha = theme.cursorOpacity.coerceIn(0.2f, 1f),
            )
          }
        } else {
          drawCircle(cFill, radius = r, center = radialCenter)
          drawCircle(Color.White.copy(alpha = 0.55f), radius = r * 0.52f, center = radialCenter, style = Stroke(1.5.dp.toPx()))
        }
        drawCircle(cOutline, radius = r, center = radialCenter, style = Stroke(3.dp.toPx()))
        drawCircle(cFill, radius = r, center = radialCenter, style = Stroke(1.8.dp.toPx()))
        drawCircle(Color.White, radius = 1.9.dp.toPx(), center = radialCenter)
      }
    }
  }
}
