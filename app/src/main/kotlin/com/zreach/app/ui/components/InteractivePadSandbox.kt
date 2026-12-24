package com.zreach.app.ui.components

import android.view.MotionEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.zreach.app.engine.EngineEvent
import com.zreach.app.engine.TouchpadGestureEngine
import com.zreach.app.model.CursorStyle
import com.zreach.app.model.PadAction
import com.zreach.app.model.PadVisualStyle
import com.zreach.app.model.ZReachConfig
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Interactive live playground simulating the round thumb pad + cursor inside the app,
 * reflecting size, color, opacity, cursor style, speed, and gesture actions in real time.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun InteractivePadSandboxCard(
  config: ZReachConfig,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current.density.coerceAtLeast(1f)
  var lastFeedback by remember { mutableStateOf("Slide inside the circle to steer the pointer") }
  var targetHitCount by remember { mutableIntStateOf(0) }
  var sandboxCursorX by remember { mutableFloatStateOf(240f) }
  var sandboxCursorY by remember { mutableFloatStateOf(160f) }
  var isTouching by remember { mutableStateOf(false) }
  var thumbLocalX by remember { mutableFloatStateOf(-1f) }
  var thumbLocalY by remember { mutableFloatStateOf(-1f) }
  var dragLock by remember { mutableStateOf(false) }
  var scrollMode by remember { mutableStateOf(false) }
  var pulseKey by remember { mutableIntStateOf(0) }

  val engine = remember { TouchpadGestureEngine() }

  var sandboxWidthPx by remember { mutableFloatStateOf(400f) }
  var cursorInitialized by remember { mutableStateOf(false) }

  // Target zones normalized in sandbox
  var target1Hits by remember { mutableIntStateOf(0) }
  var target2Hits by remember { mutableIntStateOf(0) }

  LaunchedEffect(config) {
    // Keep tick responsive for deferred double-tap and long-press inside sandbox
    while (true) {
      delay(24L)
      val events = engine.onTick(android.os.SystemClock.uptimeMillis(), config)
      events.forEach { ev ->
        when (ev) {
          is EngineEvent.MoveCursor -> {
            sandboxCursorX = ev.x
            sandboxCursorY = ev.y
          }
          is EngineEvent.StartScroll -> {
            lastFeedback = "Smooth Scrolling..."
          }
          is EngineEvent.MoveScroll -> {
            lastFeedback = "Scrolling (${ev.dy.roundToInt()}px)"
          }
          is EngineEvent.EndScroll -> {
            lastFeedback = "Slide inside the circle to steer the pointer"
          }
          is EngineEvent.ExecuteAction -> {
            pulseKey++
            lastFeedback = "Triggered: ${ev.action.label}"
            if (ev.action == PadAction.TAP_AT_CURSOR || ev.action == PadAction.DOUBLE_TAP_AT_CURSOR) {
              targetHitCount++
              if (ev.cursorX < sandboxWidthPx * 0.5f) target1Hits++ else target2Hits++
            }
          }
          is EngineEvent.StartDrag -> {
            dragLock = true
            lastFeedback = "Drag Started!"
          }
          is EngineEvent.EndDrag -> {
            dragLock = false
            lastFeedback = "Drag Released!"
          }
          is EngineEvent.StateChanged -> {
            dragLock = ev.dragLockActive
            scrollMode = ev.scrollModeActive
          }
          else -> Unit
        }
      }
    }
  }

  ExpressiveSettingCard(
    title = "Live Interactive Playground",
    subtitle = lastFeedback,
    icon = Icons.Rounded.TouchApp,
    trailingBadge = {
      StatusPillBadge(
        text = "$targetHitCount taps",
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
      )
    },
    modifier = modifier,
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxWidth()
        .height(276.dp)
        .clip(RoundedCornerShape(22.dp))
        .border(
          1.dp,
          MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
          RoundedCornerShape(22.dp),
        ),
    ) {
      val boxW = constraints.maxWidth.toFloat()
      val boxH = constraints.maxHeight.toFloat()
      // Scale pad nicely into sandbox (62% of real dp size so even 260dp fits cleanly)
      val previewPadDp = (config.padDiameterDp * 0.62f).coerceIn(76f, 150f)
      val previewPadPx = previewPadDp * density

      LaunchedEffect(boxW, boxH, previewPadDp) {
        sandboxWidthPx = boxW
        engine.updateDimensions(
          screenWidthPx = boxW,
          screenHeightPx = boxH,
          density = density,
          padDiameterDp = previewPadDp,
        )
        if (!cursorInitialized && boxW > 0f && boxH > 0f) {
          cursorInitialized = true
          engine.setCursorPosition(boxW * 0.42f, boxH * 0.36f)
        }
        sandboxCursorX = engine.cursorX
        sandboxCursorY = engine.cursorY
      }

      // Background virtual screen surface
      Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
      ) {
        Box(modifier = Modifier.fillMaxSize()) {
          // Virtual top reach target pill
          val topHitBg by animateColorAsState(
            targetValue = if (target1Hits > 0) {
              MaterialTheme.colorScheme.primaryContainer
            } else {
              MaterialTheme.colorScheme.surface
            },
            label = "t1",
          )
          Surface(
            shape = CircleShape,
            color = topHitBg,
            modifier = Modifier
              .align(Alignment.TopStart)
              .padding(14.dp),
          ) {
            Text(
              text = "Top Reach Target ($target1Hits)",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            )
          }

          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
              .align(Alignment.TopEnd)
              .padding(14.dp),
          ) {
            Text(
              text = "Split Handle ($target2Hits)",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            )
          }

          // Interactive Round Thumb Pad positioned inside sandbox
          val padXOffset = ((boxW - previewPadPx) * config.padXPct).roundToInt()
            .coerceIn(12, (boxW - previewPadPx - 12).roundToInt().coerceAtLeast(12))
          val padYOffset = ((boxH - previewPadPx) * config.padYPct).roundToInt()
            .coerceIn(12, (boxH - previewPadPx - 12).roundToInt().coerceAtLeast(12))

          val padFill = Color(config.padFillColorArgb)
          val padAccent = Color(config.padAccentColorArgb)
          val padAlpha = if (isTouching) config.padActiveOpacity else config.padActiveOpacity * 0.92f

          Canvas(
            modifier = Modifier
              .offset { IntOffset(padXOffset, padYOffset) }
              .size(previewPadDp.dp)
              .pointerInteropFilter { event ->
                val radius = previewPadPx * 0.5f
                when (event.actionMasked) {
                  MotionEvent.ACTION_DOWN -> {
                    if (hypot(event.x - radius, event.y - radius) > radius + 6f) return@pointerInteropFilter false
                    isTouching = true
                    thumbLocalX = event.x
                    thumbLocalY = event.y
                    val evs = engine.onDown(event.x, event.y, event.rawX, event.rawY, event.eventTime, config)
                    evs.forEach {
                      if (it is EngineEvent.MoveCursor) {
                        sandboxCursorX = it.x
                        sandboxCursorY = it.y
                      }
                    }
                    true
                  }

                  MotionEvent.ACTION_MOVE -> {
                    thumbLocalX = event.x
                    thumbLocalY = event.y
                    val evs = engine.onMove(event.x, event.y, event.rawX, event.rawY, event.eventTime, config)
                    evs.forEach { ev ->
                      when (ev) {
                        is EngineEvent.MoveCursor -> {
                          sandboxCursorX = ev.x
                          sandboxCursorY = ev.y
                        }
                        is EngineEvent.StartScroll -> {
                          lastFeedback = "Smooth Scrolling..."
                        }
                        is EngineEvent.MoveScroll -> {
                          lastFeedback = "Rim/Mode Scrolling (${ev.dy.roundToInt()}px)"
                        }
                        is EngineEvent.DispatchScroll -> {
                          lastFeedback = "Rim/Mode Scrolling (${ev.dy.roundToInt()}px)"
                        }
                        else -> Unit
                      }
                    }
                    true
                  }

                  MotionEvent.ACTION_UP -> {
                    isTouching = false
                    val evs = engine.onUp(event.x, event.y, event.eventTime, config)
                    evs.forEach { ev ->
                      if (ev is EngineEvent.ExecuteAction) {
                        pulseKey++
                        lastFeedback = "Triggered: ${ev.action.label}"
                        if (ev.action == PadAction.TAP_AT_CURSOR || ev.action == PadAction.DOUBLE_TAP_AT_CURSOR) {
                          targetHitCount++
                          if (ev.cursorX < boxW * 0.5f) target1Hits++ else target2Hits++
                        }
                      }
                    }
                    true
                  }

                  MotionEvent.ACTION_CANCEL -> {
                    isTouching = false
                    engine.onCancel()
                    true
                  }

                  else -> false
                }
              },
          ) {
            val r = size.minDimension * 0.5f - 2.dp.toPx()
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            val effectiveFillAlpha = when (config.padVisualStyle) {
              PadVisualStyle.MINIMAL_OUTLINE -> 0.24f * padAlpha
              else -> 0.84f * padAlpha
            }

            drawCircle(color = padFill.copy(alpha = effectiveFillAlpha), radius = r, center = c)

            if (config.padVisualStyle == PadVisualStyle.NEON_GLOW) {
              drawCircle(
                color = padAccent.copy(alpha = 0.35f * padAlpha),
                radius = r,
                center = c,
                style = Stroke(width = 5.dp.toPx()),
              )
            }

            if (config.rimScrollEnabled) {
              drawCircle(
                color = padAccent.copy(alpha = 0.32f),
                radius = r * 0.84f,
                center = c,
                style = Stroke(
                  width = 1.2.dp.toPx(),
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
                ),
              )
            }

            if (config.padShowCrosshair) {
              drawCircle(
                color = padAccent.copy(alpha = 0.25f),
                radius = r * 0.42f,
                center = c,
                style = Stroke(width = 1.dp.toPx()),
              )
              val len = r * 0.24f
              drawLine(padAccent.copy(alpha = 0.25f), Offset(c.x - len, c.y), Offset(c.x + len, c.y), 1.dp.toPx())
              drawLine(padAccent.copy(alpha = 0.25f), Offset(c.x, c.y - len), Offset(c.x, c.y + len), 1.dp.toPx())
            }

            drawCircle(
              color = padAccent.copy(alpha = padAlpha),
              radius = r,
              center = c,
              style = Stroke(width = 2.dp.toPx()),
            )

            if (isTouching && thumbLocalX >= 0f) {
              drawCircle(
                color = padAccent.copy(alpha = 0.3f),
                radius = 16.dp.toPx(),
                center = Offset(thumbLocalX, thumbLocalY),
              )
              drawCircle(
                color = padAccent,
                radius = 5.dp.toPx(),
                center = Offset(thumbLocalX, thumbLocalY),
              )
            }
          }

          // Virtual live cursor overlay inside sandbox
          val cursorColor = Color(config.cursorColorArgb).copy(alpha = config.cursorOpacity)
          val outlineColor = Color(config.cursorOutlineColorArgb).copy(alpha = config.cursorOpacity)
          Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = sandboxCursorX.coerceIn(8f, size.width - 8f)
            val cy = sandboxCursorY.coerceIn(8f, size.height - 8f)
            val s = (config.cursorSizeDp * 0.85f).dp.toPx()

            if (dragLock) {
              drawCircle(
                color = Color(0xFFFF7A8A),
                radius = s * 0.56f,
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx()),
              )
            }

            when (config.cursorStyle) {
              CursorStyle.POINTER_ARROW -> {
                val h = s * 0.92f
                val w = s * 0.66f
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
                drawPath(p, color = cursorColor)
                drawPath(p, color = outlineColor, style = Stroke(width = 1.6.dp.toPx()))
              }

              CursorStyle.PRECISION_RING -> {
                drawCircle(outlineColor, radius = s * 0.4f, center = Offset(cx, cy), style = Stroke(3.4.dp.toPx()))
                drawCircle(cursorColor, radius = s * 0.4f, center = Offset(cx, cy), style = Stroke(2.dp.toPx()))
                drawCircle(cursorColor, radius = s * 0.12f, center = Offset(cx, cy))
              }

              CursorStyle.CROSSHAIR -> {
                val r = s * 0.44f
                val g = s * 0.14f
                drawLine(outlineColor, Offset(cx - r, cy), Offset(cx - g, cy), 3.2.dp.toPx())
                drawLine(outlineColor, Offset(cx + g, cy), Offset(cx + r, cy), 3.2.dp.toPx())
                drawLine(outlineColor, Offset(cx, cy - r), Offset(cx, cy - g), 3.2.dp.toPx())
                drawLine(outlineColor, Offset(cx, cy + g), Offset(cx, cy + r), 3.2.dp.toPx())
                drawLine(cursorColor, Offset(cx - r, cy), Offset(cx - g, cy), 1.8.dp.toPx())
                drawLine(cursorColor, Offset(cx + g, cy), Offset(cx + r, cy), 1.8.dp.toPx())
                drawLine(cursorColor, Offset(cx, cy - r), Offset(cx, cy - g), 1.8.dp.toPx())
                drawLine(cursorColor, Offset(cx, cy + g), Offset(cx, cy + r), 1.8.dp.toPx())
              }

              CursorStyle.MINIMAL_DOT -> {
                drawCircle(cursorColor, radius = s * 0.25f, center = Offset(cx, cy))
                drawCircle(outlineColor, radius = s * 0.25f, center = Offset(cx, cy), style = Stroke(1.8.dp.toPx()))
              }
            }
          }
        }
      }
    }
  }
}
