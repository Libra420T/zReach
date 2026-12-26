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

          PadThemeCanvasPreview(
            theme = config.asDisplayTheme(),
            showRimDash = config.rimScrollEnabled,
            isTouching = isTouching,
            thumbLocalX = thumbLocalX,
            thumbLocalY = thumbLocalY,
            orbitTopAction = PadAction.NONE,
            orbitSideAction = PadAction.NONE,
            orbitBottomAction = PadAction.NONE,
            padRadiusFraction = 0.48f,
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
          )

          // Virtual live cursor overlay inside sandbox
          val cursorPt = Offset(
            sandboxCursorX.coerceIn(8f, (boxW - 8f).coerceAtLeast(8f)),
            sandboxCursorY.coerceIn(8f, (boxH - 8f).coerceAtLeast(8f)),
          )
          CursorThemeCanvasPreview(
            theme = config.asDisplayTheme(),
            cursorSizeDp = (config.cursorSizeDp * 0.85f).coerceIn(14f, 44f),
            dragLock = dragLock,
            scrollMode = scrollMode,
            hotspotOffset = cursorPt,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
    }
  }
}
