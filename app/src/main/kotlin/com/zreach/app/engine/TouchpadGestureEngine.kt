package com.zreach.app.engine

import com.zreach.app.model.AccelerationCurve
import com.zreach.app.model.PadAction
import com.zreach.app.model.ZReachConfig
import kotlin.math.hypot

enum class HapticKind {
  CLICK,
  DOUBLE_CLICK,
  LONG_PRESS,
  DRAG_START,
  MODE_TOGGLE,
}

sealed interface EngineEvent {
  data class MoveCursor(val x: Float, val y: Float) : EngineEvent
  data class ExecuteAction(val action: PadAction, val cursorX: Float, val cursorY: Float) : EngineEvent
  data class StartDrag(val x: Float, val y: Float) : EngineEvent
  data class MoveDrag(val x: Float, val y: Float) : EngineEvent
  data class EndDrag(val x: Float, val y: Float) : EngineEvent
  data class StartScroll(val x: Float, val y: Float, val initialDx: Float, val initialDy: Float) : EngineEvent
  data class MoveScroll(val dx: Float, val dy: Float) : EngineEvent
  data class EndScroll(val flingDx: Float = 0f, val flingDy: Float = 0f) : EngineEvent
  data class DispatchScroll(val x: Float, val y: Float, val dx: Float, val dy: Float) : EngineEvent
  data class RepositionPadDelta(val screenDx: Float, val screenDy: Float) : EngineEvent
  data object CommitPadPosition : EngineEvent
  data class HapticPulse(val kind: HapticKind) : EngineEvent
  data class StateChanged(
    val isIdle: Boolean,
    val isTouching: Boolean,
    val dragLockActive: Boolean,
    val scrollModeActive: Boolean,
    val repositionModeActive: Boolean,
    val rimScrollActive: Boolean,
    val thumbLocalX: Float,
    val thumbLocalY: Float,
  ) : EngineEvent
}

/**
 * Pure Kotlin touchpad state machine for circular thumb pad tracking, tap/double-tap/hold,
 * drag-lock, double-tap-and-hold drag, continuous scroll with momentum, rim scrolling,
 * edge auto-glide, and idle fading.
 */
class TouchpadGestureEngine(
  initialScreenWidthPx: Float = 1800f,
  initialScreenHeightPx: Float = 2000f,
  initialDensity: Float = 3f,
) {
  private enum class GesturePhase {
    IDLE,
    PRESS_CANDIDATE,
    SECOND_TAP_CANDIDATE,
    RIM_SCROLL_PENDING,
    CURSOR_MOVING,
    SCROLL_MOVING,
    RIM_SCROLLING,
    ACTIVE_HOLD_DRAG,
    TRACKING_DRAG_LOCK,
    REPOSITIONING_PAD,
    LONG_PRESS_FIRED,
  }

  private var screenWidthPx = initialScreenWidthPx.coerceAtLeast(100f)
  private var screenHeightPx = initialScreenHeightPx.coerceAtLeast(100f)
  private var density = initialDensity.coerceAtLeast(1f)
  private var padRadiusPx = 82f * density

  var cursorX: Float = screenWidthPx * 0.5f
    private set
  var cursorY: Float = screenHeightPx * 0.42f
    private set

  var dragLockActive: Boolean = false
    private set
  var scrollModeActive: Boolean = false
    private set
  var repositionModeActive: Boolean = false
    private set
  var isIdle: Boolean = false
    private set

  private var phase: GesturePhase = GesturePhase.IDLE
  private var downLocalX = 0f
  private var downLocalY = 0f
  private var lastLocalX = 0f
  private var lastLocalY = 0f
  private var lastScreenX = 0f
  private var lastScreenY = 0f
  private var thumbLocalX = padRadiusPx
  private var thumbLocalY = padRadiusPx
  private var downTimeMs = 0L
  private var lastInteractionMs = 0L
  private var lastTickMs = 0L
  private var lastMoveSampleMs = 0L

  private var pendingSingleTapAtMs = 0L
  private var pendingDoubleTapReleaseMs = 0L

  private var activeContinuousScroll = false
  private var scrollAccumX = 0f
  private var scrollAccumY = 0f
  private var scrollVelXPerMs = 0f
  private var scrollVelYPerMs = 0f

  fun updateDimensions(
    screenWidthPx: Float,
    screenHeightPx: Float,
    density: Float,
    padDiameterDp: Float,
  ) {
    val prevW = this.screenWidthPx
    val prevH = this.screenHeightPx
    val nextW = screenWidthPx.coerceAtLeast(100f)
    val nextH = screenHeightPx.coerceAtLeast(100f)
    if (prevW > 0f && prevH > 0f && (prevW != nextW || prevH != nextH)) {
      val normX = (cursorX / prevW).coerceIn(0f, 1f)
      val normY = (cursorY / prevH).coerceIn(0f, 1f)
      cursorX = normX * nextW
      cursorY = normY * nextH
    }
    this.screenWidthPx = nextW
    this.screenHeightPx = nextH
    this.density = density.coerceAtLeast(1f)
    this.padRadiusPx = (padDiameterDp * 0.5f * this.density).coerceAtLeast(24f)
    cursorX = cursorX.coerceIn(0f, this.screenWidthPx)
    cursorY = cursorY.coerceIn(0f, this.screenHeightPx)
  }

  fun setCursorPosition(x: Float, y: Float): List<EngineEvent> {
    cursorX = x.coerceIn(0f, screenWidthPx)
    cursorY = y.coerceIn(0f, screenHeightPx)
    return listOf(EngineEvent.MoveCursor(cursorX, cursorY))
  }

  fun toggleDragLock(): List<EngineEvent> {
    val events = mutableListOf<EngineEvent>()
    if (activeContinuousScroll) {
      activeContinuousScroll = false
      events += EngineEvent.EndScroll()
    }
    if (dragLockActive) {
      dragLockActive = false
      events += EngineEvent.EndDrag(cursorX, cursorY)
      events += EngineEvent.HapticPulse(HapticKind.MODE_TOGGLE)
    } else {
      dragLockActive = true
      scrollModeActive = false
      events += EngineEvent.StartDrag(cursorX, cursorY)
      events += EngineEvent.HapticPulse(HapticKind.DRAG_START)
    }
    events += currentStateEvent()
    return events
  }

  fun toggleScrollMode(): List<EngineEvent> {
    val events = mutableListOf<EngineEvent>()
    scrollModeActive = !scrollModeActive
    if (!scrollModeActive && activeContinuousScroll) {
      activeContinuousScroll = false
      events += EngineEvent.EndScroll()
    }
    events += EngineEvent.HapticPulse(HapticKind.MODE_TOGGLE)
    events += currentStateEvent()
    return events
  }

  fun setRepositionMode(active: Boolean): List<EngineEvent> {
    repositionModeActive = active
    return listOf(
      EngineEvent.HapticPulse(HapticKind.MODE_TOGGLE),
      currentStateEvent(),
    )
  }

  fun clearActiveModes(): List<EngineEvent> {
    val events = mutableListOf<EngineEvent>()
    if (dragLockActive) {
      dragLockActive = false
      events += EngineEvent.EndDrag(cursorX, cursorY)
    }
    if (activeContinuousScroll) {
      activeContinuousScroll = false
      events += EngineEvent.EndScroll()
    }
    scrollModeActive = false
    repositionModeActive = false
    isIdle = false
    lastInteractionMs = 0L
    phase = GesturePhase.IDLE
    events += currentStateEvent()
    return events
  }

  fun onDown(
    localX: Float,
    localY: Float,
    rawScreenX: Float,
    rawScreenY: Float,
    nowMs: Long,
    config: ZReachConfig,
  ): List<EngineEvent> {
    val events = mutableListOf<EngineEvent>()
    isIdle = false
    lastInteractionMs = nowMs
    lastTickMs = nowMs
    lastMoveSampleMs = nowMs
    downTimeMs = nowMs
    downLocalX = localX
    downLocalY = localY
    lastLocalX = localX
    lastLocalY = localY
    lastScreenX = rawScreenX
    lastScreenY = rawScreenY
    thumbLocalX = localX
    thumbLocalY = localY
    scrollAccumX = 0f
    scrollAccumY = 0f
    scrollVelXPerMs = 0f
    scrollVelYPerMs = 0f
    activeContinuousScroll = false

    val normDist = normalizedDistanceFromCenter(localX, localY)

    // Cancel any deferred single-tap if second tap arrives in time
    val isSecondTap = pendingDoubleTapReleaseMs > 0L &&
      (nowMs - pendingDoubleTapReleaseMs) <= config.doubleTapWindowMs
    if (isSecondTap && pendingSingleTapAtMs > 0L) {
      pendingSingleTapAtMs = 0L
    }

    phase = when {
      repositionModeActive -> GesturePhase.REPOSITIONING_PAD
      dragLockActive -> GesturePhase.TRACKING_DRAG_LOCK
      isSecondTap -> GesturePhase.SECOND_TAP_CANDIDATE
      config.rimScrollEnabled && normDist >= 0.84f -> GesturePhase.RIM_SCROLL_PENDING
      else -> GesturePhase.PRESS_CANDIDATE
    }

    events += currentStateEvent()
    return events
  }

  fun onMove(
    localX: Float,
    localY: Float,
    rawScreenX: Float,
    rawScreenY: Float,
    nowMs: Long,
    config: ZReachConfig,
  ): List<EngineEvent> {
    val events = mutableListOf<EngineEvent>()
    val moveDtMs = (nowMs - lastMoveSampleMs).coerceIn(1L, 120L)
    lastMoveSampleMs = nowMs
    lastInteractionMs = nowMs
    thumbLocalX = localX
    thumbLocalY = localY

    val stepDx = localX - lastLocalX
    val stepDy = localY - lastLocalY
    val screenDx = rawScreenX - lastScreenX
    val screenDy = rawScreenY - lastScreenY
    lastLocalX = localX
    lastLocalY = localY
    lastScreenX = rawScreenX
    lastScreenY = rawScreenY

    val slopPx = config.tapSlopDp * density
    val totalDx = localX - downLocalX
    val totalDy = localY - downLocalY
    val totalDist = hypot(totalDx, totalDy)
    var startedScrollThisMove = false

    when (phase) {
      GesturePhase.PRESS_CANDIDATE -> {
        if (totalDist > slopPx) {
          pendingDoubleTapReleaseMs = 0L
          if (scrollModeActive) {
            phase = GesturePhase.SCROLL_MOVING
            startedScrollThisMove = true
            beginContinuousScroll(totalDx, totalDy, moveDtMs, config, events)
          } else {
            phase = GesturePhase.CURSOR_MOVING
          }
        }
      }

      GesturePhase.RIM_SCROLL_PENDING -> {
        if (totalDist > slopPx) {
          pendingDoubleTapReleaseMs = 0L
          phase = GesturePhase.RIM_SCROLLING
          startedScrollThisMove = true
          beginContinuousScroll(totalDx, totalDy, moveDtMs, config, events)
        }
      }

      GesturePhase.SECOND_TAP_CANDIDATE -> {
        if (totalDist > slopPx) {
          pendingDoubleTapReleaseMs = 0L
          if (config.doubleTapAndHoldDrag) {
            phase = GesturePhase.ACTIVE_HOLD_DRAG
            events += EngineEvent.StartDrag(cursorX, cursorY)
            events += EngineEvent.HapticPulse(HapticKind.DRAG_START)
          } else if (scrollModeActive) {
            phase = GesturePhase.SCROLL_MOVING
            startedScrollThisMove = true
            beginContinuousScroll(totalDx, totalDy, moveDtMs, config, events)
          } else {
            phase = GesturePhase.CURSOR_MOVING
          }
        }
      }

      else -> Unit
    }

    when (phase) {
      GesturePhase.CURSOR_MOVING -> {
        applyCursorDelta(stepDx, stepDy, config)
        events += EngineEvent.MoveCursor(cursorX, cursorY)
      }

      GesturePhase.TRACKING_DRAG_LOCK,
      GesturePhase.ACTIVE_HOLD_DRAG -> {
        applyCursorDelta(stepDx, stepDy, config)
        events += EngineEvent.MoveCursor(cursorX, cursorY)
        events += EngineEvent.MoveDrag(cursorX, cursorY)
      }

      GesturePhase.SCROLL_MOVING,
      GesturePhase.RIM_SCROLLING -> {
        if (!startedScrollThisMove) {
          emitScrollDelta(stepDx, stepDy, moveDtMs, config, events)
        }
      }

      GesturePhase.REPOSITIONING_PAD -> {
        events += EngineEvent.RepositionPadDelta(screenDx, screenDy)
      }

      else -> Unit
    }

    events += currentStateEvent()
    return events
  }

  fun onUp(
    localX: Float,
    localY: Float,
    nowMs: Long,
    config: ZReachConfig,
  ): List<EngineEvent> {
    val events = mutableListOf<EngineEvent>()
    lastInteractionMs = nowMs
    val slopPx = config.tapSlopDp * density
    val totalDist = hypot(localX - downLocalX, localY - downLocalY)

    when (phase) {
      GesturePhase.TRACKING_DRAG_LOCK -> {
        if (totalDist <= slopPx) {
          dragLockActive = false
          events += EngineEvent.EndDrag(cursorX, cursorY)
          events += EngineEvent.HapticPulse(HapticKind.CLICK)
        }
      }

      GesturePhase.ACTIVE_HOLD_DRAG -> {
        events += EngineEvent.EndDrag(cursorX, cursorY)
        events += EngineEvent.HapticPulse(HapticKind.CLICK)
      }

      GesturePhase.REPOSITIONING_PAD -> {
        repositionModeActive = false
        events += EngineEvent.CommitPadPosition
        events += EngineEvent.HapticPulse(HapticKind.CLICK)
      }

      GesturePhase.SECOND_TAP_CANDIDATE -> {
        pendingDoubleTapReleaseMs = 0L
        pendingSingleTapAtMs = 0L
        if (config.doubleTapAction != PadAction.NONE) {
          events += EngineEvent.HapticPulse(HapticKind.DOUBLE_CLICK)
          events += executeEngineAction(config.doubleTapAction)
        }
      }

      GesturePhase.PRESS_CANDIDATE,
      GesturePhase.RIM_SCROLL_PENDING -> {
        if (scrollModeActive && config.tapExitsScrollMode) {
          scrollModeActive = false
          pendingSingleTapAtMs = 0L
          pendingDoubleTapReleaseMs = 0L
          events += EngineEvent.HapticPulse(HapticKind.MODE_TOGGLE)
        } else {
          val hasDoubleBehavior = config.doubleTapAction != PadAction.NONE || config.doubleTapAndHoldDrag
          if (config.singleTapAction == PadAction.NONE) {
            if (hasDoubleBehavior) {
              pendingDoubleTapReleaseMs = nowMs
            }
          } else if (!hasDoubleBehavior) {
            events += EngineEvent.HapticPulse(HapticKind.CLICK)
            events += executeEngineAction(config.singleTapAction)
          } else if (config.instantSingleTap) {
            pendingDoubleTapReleaseMs = nowMs
            events += EngineEvent.HapticPulse(HapticKind.CLICK)
            events += executeEngineAction(config.singleTapAction)
          } else {
            pendingSingleTapAtMs = nowMs
            pendingDoubleTapReleaseMs = nowMs
          }
        }
      }

      GesturePhase.SCROLL_MOVING,
      GesturePhase.RIM_SCROLLING -> {
        if (activeContinuousScroll) {
          activeContinuousScroll = false
          val sinceLastMoveMs = (nowMs - lastMoveSampleMs).coerceAtLeast(0L)
          val (flingDx, flingDy) = computeScrollFling(config, sinceLastMoveMs)
          events += EngineEvent.EndScroll(flingDx = flingDx, flingDy = flingDy)
        }
      }

      GesturePhase.CURSOR_MOVING,
      GesturePhase.LONG_PRESS_FIRED,
      GesturePhase.IDLE -> Unit
    }

    phase = GesturePhase.IDLE
    events += currentStateEvent()
    return events
  }

  fun onCancel(): List<EngineEvent> {
    val events = mutableListOf<EngineEvent>()
    if (phase == GesturePhase.ACTIVE_HOLD_DRAG) {
      events += EngineEvent.EndDrag(cursorX, cursorY)
    }
    if (activeContinuousScroll) {
      activeContinuousScroll = false
      events += EngineEvent.EndScroll()
    }
    phase = GesturePhase.IDLE
    events += currentStateEvent()
    return events
  }

  fun onTick(nowMs: Long, config: ZReachConfig): List<EngineEvent> {
    val events = mutableListOf<EngineEvent>()
    val dtMs = (nowMs - lastTickMs).coerceIn(1L, 64L)
    lastTickMs = nowMs

    // 1. Long-press detection
    if (phase == GesturePhase.PRESS_CANDIDATE || phase == GesturePhase.RIM_SCROLL_PENDING) {
      if ((nowMs - downTimeMs) >= config.longPressDelayMs) {
        pendingDoubleTapReleaseMs = 0L
        pendingSingleTapAtMs = 0L
        when (config.tapAndHoldAction) {
          PadAction.REPOSITION_PAD -> {
            repositionModeActive = true
            phase = GesturePhase.REPOSITIONING_PAD
            events += EngineEvent.HapticPulse(HapticKind.LONG_PRESS)
            events += currentStateEvent()
          }
          PadAction.TOGGLE_DRAG_LOCK -> {
            dragLockActive = true
            scrollModeActive = false
            phase = GesturePhase.TRACKING_DRAG_LOCK
            events += EngineEvent.StartDrag(cursorX, cursorY)
            events += EngineEvent.HapticPulse(HapticKind.DRAG_START)
            events += currentStateEvent()
          }
          else -> {
            phase = GesturePhase.LONG_PRESS_FIRED
            if (config.tapAndHoldAction != PadAction.NONE) {
              events += EngineEvent.HapticPulse(HapticKind.LONG_PRESS)
              events += executeEngineAction(config.tapAndHoldAction)
            }
            events += currentStateEvent()
          }
        }
      }
    }

    // 2. Double-tap-and-hold stationary drag start
    if (phase == GesturePhase.SECOND_TAP_CANDIDATE && config.doubleTapAndHoldDrag) {
      if ((nowMs - downTimeMs) >= 190L) {
        pendingDoubleTapReleaseMs = 0L
        phase = GesturePhase.ACTIVE_HOLD_DRAG
        events += EngineEvent.StartDrag(cursorX, cursorY)
        events += EngineEvent.HapticPulse(HapticKind.DRAG_START)
        events += currentStateEvent()
      }
    }

    // 3. Deferred single-tap timeout
    if (phase == GesturePhase.IDLE && pendingSingleTapAtMs > 0L) {
      if ((nowMs - pendingSingleTapAtMs) >= config.doubleTapWindowMs) {
        pendingSingleTapAtMs = 0L
        pendingDoubleTapReleaseMs = 0L
        if (config.singleTapAction != PadAction.NONE) {
          events += EngineEvent.HapticPulse(HapticKind.CLICK)
          events += executeEngineAction(config.singleTapAction)
        }
      }
    }

    // 4. Edge continuous glide when thumb sits near outer circular rim while moving cursor
    val isCursorGlidePhase = phase == GesturePhase.CURSOR_MOVING ||
      phase == GesturePhase.TRACKING_DRAG_LOCK ||
      phase == GesturePhase.ACTIVE_HOLD_DRAG
    if (config.edgeGlideEnabled && isCursorGlidePhase) {
      val dx = thumbLocalX - padRadiusPx
      val dy = thumbLocalY - padRadiusPx
      val dist = hypot(dx, dy)
      val norm = (dist / padRadiusPx).coerceIn(0f, 1.2f)
      if (norm >= 0.84f && dist > 1f) {
        val factor = ((norm - 0.84f) / 0.16f).coerceIn(0.15f, 1.0f)
        val glideStepPx = (dtMs / 16f) * 5.2f * density * config.edgeGlideSpeed * config.cursorSpeed * factor
        val nx = dx / dist
        val ny = dy / dist
        val nextX = (cursorX + nx * glideStepPx).coerceIn(0f, screenWidthPx)
        val nextY = (cursorY + ny * glideStepPx).coerceIn(0f, screenHeightPx)
        if (nextX != cursorX || nextY != cursorY) {
          cursorX = nextX
          cursorY = nextY
          events += EngineEvent.MoveCursor(cursorX, cursorY)
          if (phase == GesturePhase.TRACKING_DRAG_LOCK || phase == GesturePhase.ACTIVE_HOLD_DRAG) {
            events += EngineEvent.MoveDrag(cursorX, cursorY)
          }
        }
      }
    }

    // 5. Idle auto-fade timer
    if (phase == GesturePhase.IDLE && !isIdle && config.idleTimeoutSeconds > 0 && lastInteractionMs > 0L) {
      val timeoutMs = config.idleTimeoutSeconds * 1000L
      if ((nowMs - lastInteractionMs) >= timeoutMs) {
        isIdle = true
        events += currentStateEvent()
      }
    }

    return events
  }

  private fun executeEngineAction(action: PadAction): List<EngineEvent> {
    return when (action) {
      PadAction.TOGGLE_DRAG_LOCK -> toggleDragLock()
      PadAction.TOGGLE_SCROLL_MODE -> toggleScrollMode()
      PadAction.REPOSITION_PAD -> setRepositionMode(true)
      else -> listOf(EngineEvent.ExecuteAction(action, cursorX, cursorY))
    }
  }

  private fun applyCursorDelta(stepDx: Float, stepDy: Float, config: ZReachConfig) {
    val stepDistPx = hypot(stepDx, stepDy)
    val stepDistDp = stepDistPx / density
    val gain = when (config.accelerationCurve) {
      AccelerationCurve.NONE -> 1.0f
      AccelerationCurve.GENTLE -> (0.78f + 0.045f * stepDistDp).coerceIn(0.78f, 2.25f)
      AccelerationCurve.DYNAMIC -> (0.58f + 0.085f * stepDistDp).coerceIn(0.58f, 3.25f)
    }
    val deltaX = stepDx * config.cursorSpeed * gain
    val deltaY = stepDy * config.cursorSpeed * gain
    cursorX = (cursorX + deltaX).coerceIn(0f, screenWidthPx)
    cursorY = (cursorY + deltaY).coerceIn(0f, screenHeightPx)
  }

  private fun beginContinuousScroll(
    totalDx: Float,
    totalDy: Float,
    moveDtMs: Long,
    config: ZReachConfig,
    events: MutableList<EngineEvent>,
  ) {
    val sign = if (config.naturalScroll) 1f else -1f
    val rawDx = totalDx * config.scrollSpeed * sign
    val rawDy = totalDy * config.scrollSpeed * sign
    val (snappedDx, snappedDy) = snapDominantAxis(rawDx, rawDy)
    val elapsedMs = moveDtMs.coerceAtLeast(8L).toFloat()
    scrollVelXPerMs = snappedDx / elapsedMs
    scrollVelYPerMs = snappedDy / elapsedMs
    activeContinuousScroll = true
    scrollAccumX = 0f
    scrollAccumY = 0f
    events += EngineEvent.StartScroll(cursorX, cursorY, snappedDx, snappedDy)
  }

  private fun emitScrollDelta(
    stepDx: Float,
    stepDy: Float,
    moveDtMs: Long,
    config: ZReachConfig,
    events: MutableList<EngineEvent>,
  ) {
    val sign = if (config.naturalScroll) 1f else -1f
    val scaledDx = stepDx * config.scrollSpeed * sign
    val scaledDy = stepDy * config.scrollSpeed * sign
    val dt = moveDtMs.coerceIn(4L, 90L).toFloat()
    val (velDx, velDy) = snapDominantAxis(scaledDx / dt, scaledDy / dt)
    scrollVelXPerMs = scrollVelXPerMs * 0.45f + velDx * 0.55f
    scrollVelYPerMs = scrollVelYPerMs * 0.45f + velDy * 0.55f

    scrollAccumX += scaledDx
    scrollAccumY += scaledDy
    val threshold = 2.5f * density
    if (hypot(scrollAccumX, scrollAccumY) >= threshold) {
      val (outDx, outDy) = snapDominantAxis(scrollAccumX, scrollAccumY)
      events += EngineEvent.MoveScroll(outDx, outDy)
      scrollAccumX = 0f
      scrollAccumY = 0f
    }
  }

  private fun computeScrollFling(config: ZReachConfig, sinceLastMoveMs: Long): Pair<Float, Float> {
    if (!config.scrollMomentumEnabled || sinceLastMoveMs > 85L) {
      return 0f to 0f
    }
    val speedPxPerMs = hypot(scrollVelXPerMs, scrollVelYPerMs)
    val minFlingPxPerMs = 0.70f * density
    if (speedPxPerMs < minFlingPxPerMs) {
      return 0f to 0f
    }
    val targetStrokePx = (speedPxPerMs * 72f).coerceIn(72f * density, 220f * density)
    val ratio = targetStrokePx / speedPxPerMs
    return snapDominantAxis(scrollVelXPerMs * ratio, scrollVelYPerMs * ratio)
  }

  private fun snapDominantAxis(rawDx: Float, rawDy: Float): Pair<Float, Float> {
    val absX = kotlin.math.abs(rawDx)
    val absY = kotlin.math.abs(rawDy)
    return when {
      absY >= absX * 1.35f -> 0f to rawDy
      absX >= absY * 1.35f -> rawDx to 0f
      else -> rawDx to rawDy
    }
  }

  private fun normalizedDistanceFromCenter(localX: Float, localY: Float): Float {
    val dx = localX - padRadiusPx
    val dy = localY - padRadiusPx
    return (hypot(dx, dy) / padRadiusPx).coerceAtLeast(0f)
  }

  private fun currentStateEvent(): EngineEvent.StateChanged {
    return EngineEvent.StateChanged(
      isIdle = isIdle,
      isTouching = phase != GesturePhase.IDLE,
      dragLockActive = dragLockActive,
      scrollModeActive = scrollModeActive,
      repositionModeActive = repositionModeActive,
      rimScrollActive = phase == GesturePhase.RIM_SCROLLING,
      thumbLocalX = thumbLocalX,
      thumbLocalY = thumbLocalY,
    )
  }
}
