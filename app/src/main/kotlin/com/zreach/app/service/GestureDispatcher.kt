package com.zreach.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import com.zreach.app.model.PadAction
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Dispatches real OS touch gestures (taps, double taps, long presses, coalesced non-overlapping scrolls,
 * continuous drag-and-drop strokes) and global navigation/system actions via AccessibilityService.
 */
class GestureDispatcher(
  private val service: AccessibilityService,
  private val shouldPassThroughAt: (x: Float, y: Float) -> Boolean,
  private val safeGestureAnchorFor: (x: Float, y: Float) -> Pair<Float, Float>,
  private val isPadActivelyTouching: () -> Boolean,
  private val onTemporaryTouchPassThrough: (Boolean) -> Unit,
) {
  private val mainHandler = Handler(Looper.getMainLooper())
  private val density = service.resources.displayMetrics.density.coerceAtLeast(1f)

  private var screenWidthPx: Float = 1800f
  private var screenHeightPx: Float = 2000f

  private var activeDragStroke: GestureDescription.StrokeDescription? = null
  private var lastDragX: Float = 0f
  private var lastDragY: Float = 0f
  private var dragInFlight: Boolean = false
  private var pendingDragTarget: Pair<Float, Float>? = null
  private var pendingDragEnd: Boolean = false

  // Continuous chained scroll pipeline (prevents swipe-lift-brake ratchet jitter & slider hijacking)
  private var activeScrollStroke: GestureDescription.StrokeDescription? = null
  private var scrollInFlight: Boolean = false
  private var scrollOriginX: Float = 0f
  private var scrollOriginY: Float = 0f
  private var lastScrollX: Float = 0f
  private var lastScrollY: Float = 0f
  private var pendingScrollDeltaX: Float = 0f
  private var pendingScrollDeltaY: Float = 0f
  private var pendingScrollEnd: Boolean = false
  private var pendingEndFlingDx: Float = 0f
  private var pendingEndFlingDy: Float = 0f
  private var pendingReanchorDelta: Pair<Float, Float>? = null
  private var lockedScrollAxis: Int = 0 // 0 = unlocked, 1 = vertical, 2 = horizontal

  fun updateScreenBounds(widthPx: Int, heightPx: Int) {
    screenWidthPx = widthPx.coerceAtLeast(100).toFloat()
    screenHeightPx = heightPx.coerceAtLeast(100).toFloat()
  }

  fun performAction(action: PadAction, cursorX: Float, cursorY: Float, longPressMs: Long) {
    when (action) {
      PadAction.TAP_AT_CURSOR -> dispatchTap(cursorX, cursorY)
      PadAction.DOUBLE_TAP_AT_CURSOR -> dispatchDoubleTap(cursorX, cursorY)
      PadAction.LONG_PRESS_AT_CURSOR -> dispatchLongPress(cursorX, cursorY, longPressMs)
      PadAction.SCROLL_DOWN -> dispatchScroll(cursorX, cursorY, 0f, -220f * density)
      PadAction.SCROLL_UP -> dispatchScroll(cursorX, cursorY, 0f, 220f * density)
      PadAction.NAV_BACK -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
      PadAction.NAV_HOME -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
      PadAction.NAV_RECENTS -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
      PadAction.OPEN_NOTIFICATIONS -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
      PadAction.OPEN_QUICK_SETTINGS -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
      PadAction.TAKE_SCREENSHOT -> {
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
      }
      PadAction.LOCK_SCREEN -> {
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
      }
      else -> Unit
    }
  }

  fun dispatchTap(x: Float, y: Float) {
    val cx = clampX(x)
    val cy = clampY(y)
    val path = Path().apply {
      moveTo(cx, cy)
      lineTo(cx + 0.5f, cy + 0.5f)
    }
    val stroke = GestureDescription.StrokeDescription(path, 0L, 42L)
    dispatchSingleGesture(
      gesture = GestureDescription.Builder().addStroke(stroke).build(),
      passThrough = !isPadActivelyTouching() && shouldPassThroughAt(cx, cy),
    )
  }

  fun dispatchDoubleTap(x: Float, y: Float) {
    val cx = clampX(x)
    val cy = clampY(y)
    val p1 = Path().apply { moveTo(cx, cy) }
    val p2 = Path().apply { moveTo(cx, cy) }
    val s1 = GestureDescription.StrokeDescription(p1, 0L, 38L)
    val s2 = GestureDescription.StrokeDescription(p2, 92L, 38L)
    val gesture = GestureDescription.Builder()
      .addStroke(s1)
      .addStroke(s2)
      .build()
    dispatchSingleGesture(
      gesture = gesture,
      passThrough = !isPadActivelyTouching() && shouldPassThroughAt(cx, cy),
    )
  }

  fun dispatchLongPress(x: Float, y: Float, holdMs: Long = 550L) {
    val cx = clampX(x)
    val cy = clampY(y)
    val path = Path().apply {
      moveTo(cx, cy)
      lineTo(cx + 0.5f, cy + 0.5f)
    }
    val stroke = GestureDescription.StrokeDescription(path, 0L, holdMs.coerceIn(450L, 1200L))
    dispatchSingleGesture(
      gesture = GestureDescription.Builder().addStroke(stroke).build(),
      passThrough = !isPadActivelyTouching() && shouldPassThroughAt(cx, cy),
    )
  }

  fun startScroll(x: Float, y: Float, initialDx: Float, initialDy: Float) {
    if (dragInFlight || activeDragStroke != null) return
    resetScrollState()
    scrollOriginX = x
    scrollOriginY = y

    lockedScrollAxis = when {
      abs(initialDy) >= abs(initialDx) * 1.25f -> 1
      abs(initialDx) >= abs(initialDy) * 1.25f -> 2
      else -> 0
    }
    val (axisDx, axisDy) = applyScrollAxisLock(initialDx, initialDy)

    val (safeX, safeY) = safeGestureAnchorFor(x, y)
    val edgeInset = 48f * density
    var anchorX = safeX.coerceIn(edgeInset, (screenWidthPx - edgeInset).coerceAtLeast(edgeInset + 2f))
    var anchorY = safeY.coerceIn(edgeInset, (screenHeightPx - edgeInset).coerceAtLeast(edgeInset + 2f))

    // Give generous travel room if initial swipe pushes directly against near edge
    if (axisDy < -1f && anchorY < 160f * density) {
      val shifted = (screenHeightPx * 0.55f).coerceAtMost(screenHeightPx - edgeInset)
      if (!shouldPassThroughAt(anchorX, shifted)) anchorY = shifted
    } else if (axisDy > 1f && anchorY > screenHeightPx - 160f * density) {
      val shifted = (screenHeightPx * 0.45f).coerceAtLeast(edgeInset)
      if (!shouldPassThroughAt(anchorX, shifted)) anchorY = shifted
    }

    // Clear Android/Compose touchSlop cleanly on frame 1 along the locked axis
    val mag = hypot(axisDx, axisDy).coerceAtLeast(1f)
    val minInitPx = 30f * density
    val maxInitPx = 120f * density
    val scaledMag = mag.coerceIn(minInitPx, maxInitPx)
    val stepDx = axisDx * (scaledMag / mag)
    val stepDy = axisDy * (scaledMag / mag)

    val nextX = clampX(anchorX + stepDx)
    val nextY = clampY(anchorY + stepDy)
    if (hypot(nextX - anchorX, nextY - anchorY) < 4f) return

    lastScrollX = nextX
    lastScrollY = nextY

    val path = Path().apply {
      moveTo(anchorX, anchorY)
      lineTo(nextX, nextY)
    }
    val stroke = GestureDescription.StrokeDescription(path, 0L, 42L, true)
    activeScrollStroke = stroke
    scrollInFlight = true
    pendingScrollEnd = false
    pendingScrollDeltaX = 0f
    pendingScrollDeltaY = 0f

    val dispatched = service.dispatchGesture(
      GestureDescription.Builder().addStroke(stroke).build(),
      object : AccessibilityService.GestureResultCallback() {
        override fun onCompleted(gestureDescription: GestureDescription?) {
          mainHandler.post {
            scrollInFlight = false
            flushContinuousScroll()
          }
        }

        override fun onCancelled(gestureDescription: GestureDescription?) {
          mainHandler.post {
            resetScrollState()
          }
        }
      },
      null,
    )
    if (!dispatched) {
      resetScrollState()
    }
  }

  fun moveScroll(deltaX: Float, deltaY: Float) {
    if (dragInFlight || activeDragStroke != null) return
    if (activeScrollStroke == null && !scrollInFlight) {
      return
    }
    val (dx, dy) = applyScrollAxisLock(deltaX, deltaY)
    pendingScrollDeltaX += dx
    pendingScrollDeltaY += dy
    if (!scrollInFlight) {
      flushContinuousScroll()
    }
  }

  fun endScroll(flingDx: Float = 0f, flingDy: Float = 0f) {
    if (activeScrollStroke == null && !scrollInFlight) {
      resetScrollState()
      return
    }
    val (lockedFlingX, lockedFlingY) = applyScrollAxisLock(flingDx, flingDy)
    pendingEndFlingDx = lockedFlingX
    pendingEndFlingDy = lockedFlingY
    pendingScrollEnd = true
    pendingReanchorDelta = null
    if (!scrollInFlight) {
      flushContinuousScroll()
    }
  }

  fun cancelActiveScroll() {
    if (activeScrollStroke != null && !scrollInFlight) {
      endScroll()
    } else {
      resetScrollState()
    }
  }

  private fun flushContinuousScroll() {
    val reanchor = pendingReanchorDelta
    if (reanchor != null && activeScrollStroke == null && !scrollInFlight) {
      pendingReanchorDelta = null
      if (pendingScrollEnd) {
        resetScrollState()
        return
      }
      val mergedDx = reanchor.first + pendingScrollDeltaX
      val mergedDy = reanchor.second + pendingScrollDeltaY
      pendingScrollDeltaX = 0f
      pendingScrollDeltaY = 0f
      startScroll(scrollOriginX, scrollOriginY, mergedDx, mergedDy)
      return
    }

    val stroke = activeScrollStroke ?: return
    if (scrollInFlight) return

    val shouldEnd = pendingScrollEnd
    val pdx = pendingScrollDeltaX + if (shouldEnd) pendingEndFlingDx else 0f
    val pdy = pendingScrollDeltaY + if (shouldEnd) pendingEndFlingDy else 0f
    val deltaMag = hypot(pdx, pdy)
    val hasFling = shouldEnd && hypot(pendingEndFlingDx, pendingEndFlingDy) >= 4f * density

    if (!shouldEnd && deltaMag < 1.5f * density) {
      return
    }

    val safeMargin = 52f * density
    val maxStep = if (hasFling) 220f * density else 140f * density
    val cappedScale = if (deltaMag > maxStep) maxStep / deltaMag else 1f
    val stepDx = pdx * cappedScale
    val stepDy = pdy * cappedScale

    val candidateX = lastScrollX + stepDx
    val candidateY = lastScrollY + stepDy
    val outOfTravelRoom = candidateX < safeMargin ||
      candidateX > screenWidthPx - safeMargin ||
      candidateY < safeMargin ||
      candidateY > screenHeightPx - safeMargin ||
      shouldPassThroughAt(candidateX, candidateY)

    if (!shouldEnd && outOfTravelRoom) {
      // Smoothly close current stroke stationary & re-anchor cleanly back near cursor origin
      pendingScrollDeltaX = 0f
      pendingScrollDeltaY = 0f
      pendingReanchorDelta = pdx to pdy

      val settlePath = Path().apply {
        moveTo(lastScrollX, lastScrollY)
        lineTo(clampX(lastScrollX + 0.2f), clampY(lastScrollY))
      }
      val endStroke = stroke.continueStroke(settlePath, 0L, 14L, false)
      activeScrollStroke = null
      scrollInFlight = true
      val dispatched = service.dispatchGesture(
        GestureDescription.Builder().addStroke(endStroke).build(),
        object : AccessibilityService.GestureResultCallback() {
          override fun onCompleted(gestureDescription: GestureDescription?) {
            mainHandler.post {
              scrollInFlight = false
              flushContinuousScroll()
            }
          }

          override fun onCancelled(gestureDescription: GestureDescription?) {
            mainHandler.post { resetScrollState() }
          }
        },
        null,
      )
      if (!dispatched) resetScrollState()
      return
    }

    pendingScrollDeltaX = 0f
    pendingScrollDeltaY = 0f
    pendingEndFlingDx = 0f
    pendingEndFlingDy = 0f

    val nextX = if (shouldEnd && outOfTravelRoom) {
      lastScrollX
    } else {
      clampX(candidateX)
    }
    val nextY = if (shouldEnd && outOfTravelRoom) {
      lastScrollY
    } else {
      clampY(candidateY)
    }
    val path = Path().apply {
      moveTo(lastScrollX, lastScrollY)
      if (hypot(nextX - lastScrollX, nextY - lastScrollY) < 0.5f) {
        lineTo(clampX(lastScrollX + 0.2f), clampY(lastScrollY))
      } else {
        lineTo(nextX, nextY)
      }
    }
    lastScrollX = nextX
    lastScrollY = nextY

    val willContinue = !shouldEnd
    val duration = when {
      willContinue -> 24L
      hasFling && !outOfTravelRoom -> 68L
      else -> 20L
    }
    val nextStroke = stroke.continueStroke(path, 0L, duration, willContinue)
    activeScrollStroke = if (willContinue) nextStroke else null
    scrollInFlight = true
    if (shouldEnd) pendingScrollEnd = false

    val dispatched = service.dispatchGesture(
      GestureDescription.Builder().addStroke(nextStroke).build(),
      object : AccessibilityService.GestureResultCallback() {
        override fun onCompleted(gestureDescription: GestureDescription?) {
          mainHandler.post {
            scrollInFlight = false
            if (willContinue) {
              flushContinuousScroll()
            } else {
              resetScrollState()
            }
          }
        }

        override fun onCancelled(gestureDescription: GestureDescription?) {
          mainHandler.post { resetScrollState() }
        }
      },
      null,
    )
    if (!dispatched) {
      resetScrollState()
    }
  }

  private fun applyScrollAxisLock(dx: Float, dy: Float): Pair<Float, Float> {
    return when (lockedScrollAxis) {
      1 -> 0f to dy
      2 -> dx to 0f
      else -> dx to dy
    }
  }

  private fun resetScrollState() {
    activeScrollStroke = null
    scrollInFlight = false
    pendingScrollDeltaX = 0f
    pendingScrollDeltaY = 0f
    pendingScrollEnd = false
    pendingReanchorDelta = null
    lockedScrollAxis = 0
  }

  /**
   * One-shot scroll helper for discrete orbit/tap SCROLL_UP and SCROLL_DOWN actions.
   */
  fun dispatchScroll(x: Float, y: Float, deltaX: Float, deltaY: Float) {
    if (dragInFlight || activeDragStroke != null || scrollInFlight || activeScrollStroke != null) return
    val (axisDx, axisDy) = if (abs(deltaY) >= abs(deltaX) * 1.25f) 0f to deltaY
    else if (abs(deltaX) >= abs(deltaY) * 1.25f) deltaX to 0f
    else deltaX to deltaY

    val minStrokePx = 48f * density
    val maxStrokePx = 260f * density
    val mag = hypot(axisDx, axisDy).coerceAtLeast(1f)
    val clamped = mag.coerceIn(minStrokePx, maxStrokePx)
    val startX = clampX(x)
    val startY = clampY(y)
    val endX = clampX(startX + axisDx * (clamped / mag))
    val endY = clampY(startY + axisDy * (clamped / mag))
    if (hypot(endX - startX, endY - startY) < 8f) return

    val path = Path().apply {
      moveTo(startX, startY)
      lineTo(endX, endY)
    }
    val stroke = GestureDescription.StrokeDescription(path, 0L, 180L)
    dispatchSingleGesture(
      gesture = GestureDescription.Builder().addStroke(stroke).build(),
      passThrough = !isPadActivelyTouching() && (shouldPassThroughAt(startX, startY) || shouldPassThroughAt(endX, endY)),
    )
  }

  fun startDrag(x: Float, y: Float) {
    cancelActiveScroll()
    cancelActiveDrag()
    val cx = clampX(x)
    val cy = clampY(y)
    lastDragX = cx
    lastDragY = cy
    dragInFlight = true
    pendingDragTarget = null
    pendingDragEnd = false

    val path = Path().apply { moveTo(cx, cy) }
    val stroke = GestureDescription.StrokeDescription(path, 0L, 45L, true)
    activeDragStroke = stroke

    val needsPassThrough = !isPadActivelyTouching() && shouldPassThroughAt(cx, cy)
    if (needsPassThrough) {
      onTemporaryTouchPassThrough(true)
    }
    val dispatched = service.dispatchGesture(
      GestureDescription.Builder().addStroke(stroke).build(),
      object : AccessibilityService.GestureResultCallback() {
        override fun onCompleted(gestureDescription: GestureDescription?) {
          mainHandler.post {
            if (needsPassThrough) onTemporaryTouchPassThrough(false)
            dragInFlight = false
            flushPendingDrag()
          }
        }

        override fun onCancelled(gestureDescription: GestureDescription?) {
          mainHandler.post {
            if (needsPassThrough) onTemporaryTouchPassThrough(false)
            resetDragState()
          }
        }
      },
      null,
    )
    if (!dispatched) {
      if (needsPassThrough) onTemporaryTouchPassThrough(false)
      resetDragState()
    }
  }

  fun moveDrag(x: Float, y: Float) {
    if (activeDragStroke == null) return
    val cx = clampX(x)
    val cy = clampY(y)
    pendingDragTarget = cx to cy
    if (!dragInFlight) {
      flushPendingDrag()
    }
  }

  fun endDrag(x: Float, y: Float) {
    if (activeDragStroke == null) {
      resetDragState()
      return
    }
    pendingDragTarget = clampX(x) to clampY(y)
    pendingDragEnd = true
    if (!dragInFlight) {
      flushPendingDrag()
    }
  }

  fun cancelActiveDrag() {
    if (activeDragStroke != null && !dragInFlight) {
      endDrag(lastDragX, lastDragY)
    } else {
      resetDragState()
    }
  }

  private fun flushPendingDrag() {
    val stroke = activeDragStroke ?: return
    val target = pendingDragTarget
    val shouldEnd = pendingDragEnd

    if (target == null && !shouldEnd) return
    val nextX = target?.first ?: lastDragX
    val nextY = target?.second ?: lastDragY
    pendingDragTarget = null

    val path = Path().apply {
      moveTo(lastDragX, lastDragY)
      if (hypot(nextX - lastDragX, nextY - lastDragY) < 0.5f) {
        lineTo(clampX(lastDragX + 0.5f), clampY(lastDragY + 0.5f))
      } else {
        lineTo(nextX, nextY)
      }
    }
    lastDragX = nextX
    lastDragY = nextY

    val willContinue = !shouldEnd
    val nextStroke = stroke.continueStroke(path, 0L, 28L, willContinue)
    activeDragStroke = if (willContinue) nextStroke else null
    dragInFlight = true
    if (shouldEnd) pendingDragEnd = false

    val dispatched = service.dispatchGesture(
      GestureDescription.Builder().addStroke(nextStroke).build(),
      object : AccessibilityService.GestureResultCallback() {
        override fun onCompleted(gestureDescription: GestureDescription?) {
          mainHandler.post {
            dragInFlight = false
            if (willContinue) {
              flushPendingDrag()
            } else {
              resetDragState()
            }
          }
        }

        override fun onCancelled(gestureDescription: GestureDescription?) {
          mainHandler.post { resetDragState() }
        }
      },
      null,
    )
    if (!dispatched) {
      resetDragState()
    }
  }

  private fun resetDragState() {
    activeDragStroke = null
    dragInFlight = false
    pendingDragTarget = null
    pendingDragEnd = false
  }

  private fun dispatchSingleGesture(gesture: GestureDescription, passThrough: Boolean) {
    if (passThrough) {
      onTemporaryTouchPassThrough(true)
    }
    val dispatched = service.dispatchGesture(
      gesture,
      object : AccessibilityService.GestureResultCallback() {
        override fun onCompleted(gestureDescription: GestureDescription?) {
          if (passThrough) {
            mainHandler.post { onTemporaryTouchPassThrough(false) }
          }
        }

        override fun onCancelled(gestureDescription: GestureDescription?) {
          if (passThrough) {
            mainHandler.post { onTemporaryTouchPassThrough(false) }
          }
        }
      },
      null,
    )
    if (!dispatched && passThrough) {
      onTemporaryTouchPassThrough(false)
    }
  }

  private fun clampX(x: Float): Float = x.coerceIn(1f, (screenWidthPx - 2f).coerceAtLeast(2f))
  private fun clampY(y: Float): Float = y.coerceIn(1f, (screenHeightPx - 2f).coerceAtLeast(2f))
}
