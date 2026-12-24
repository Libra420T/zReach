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

  // Coalesced scroll pipeline: prevents overlapping dispatchGesture() calls from cancelling each other
  private var scrollInFlight: Boolean = false
  private var pendingScrollX: Float = 0f
  private var pendingScrollY: Float = 0f
  private var pendingScrollDx: Float = 0f
  private var pendingScrollDy: Float = 0f

  fun updateScreenBounds(widthPx: Int, heightPx: Int) {
    screenWidthPx = widthPx.coerceAtLeast(100).toFloat()
    screenHeightPx = heightPx.coerceAtLeast(100).toFloat()
  }

  fun performAction(action: PadAction, cursorX: Float, cursorY: Float, longPressMs: Long) {
    when (action) {
      PadAction.TAP_AT_CURSOR -> dispatchTap(cursorX, cursorY)
      PadAction.DOUBLE_TAP_AT_CURSOR -> dispatchDoubleTap(cursorX, cursorY)
      PadAction.LONG_PRESS_AT_CURSOR -> dispatchLongPress(cursorX, cursorY, longPressMs)
      PadAction.SCROLL_DOWN -> dispatchScroll(cursorX, cursorY, 0f, -180f * density)
      PadAction.SCROLL_UP -> dispatchScroll(cursorX, cursorY, 0f, 180f * density)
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
    val stroke = GestureDescription.StrokeDescription(path, 0L, 45L)
    dispatchSingleGesture(
      gesture = GestureDescription.Builder().addStroke(stroke).build(),
      passThrough = shouldPassThroughAt(cx, cy),
    )
  }

  fun dispatchDoubleTap(x: Float, y: Float) {
    val cx = clampX(x)
    val cy = clampY(y)
    val p1 = Path().apply { moveTo(cx, cy) }
    val p2 = Path().apply { moveTo(cx, cy) }
    val s1 = GestureDescription.StrokeDescription(p1, 0L, 40L)
    val s2 = GestureDescription.StrokeDescription(p2, 95L, 40L)
    val gesture = GestureDescription.Builder()
      .addStroke(s1)
      .addStroke(s2)
      .build()
    dispatchSingleGesture(
      gesture = gesture,
      passThrough = shouldPassThroughAt(cx, cy),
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
      passThrough = shouldPassThroughAt(cx, cy),
    )
  }

  fun dispatchScroll(x: Float, y: Float, deltaX: Float, deltaY: Float) {
    if (dragInFlight || activeDragStroke != null) return
    pendingScrollX = x
    pendingScrollY = y
    pendingScrollDx += deltaX
    pendingScrollDy += deltaY
    if (!scrollInFlight) {
      flushPendingScroll()
    }
  }

  private fun flushPendingScroll() {
    if (scrollInFlight) return
    val rawDx = pendingScrollDx
    val rawDy = pendingScrollDy
    val dist = hypot(rawDx, rawDy)
    if (dist < 4f) {
      pendingScrollDx = 0f
      pendingScrollDy = 0f
      return
    }
    pendingScrollDx = 0f
    pendingScrollDy = 0f

    // Lock to dominant axis for crisp vertical/horizontal scrolling even over sliders or pagers
    val axisDx: Float
    val axisDy: Float
    if (abs(rawDy) >= abs(rawDx) * 1.25f) {
      axisDx = 0f
      axisDy = rawDy
    } else if (abs(rawDx) >= abs(rawDy) * 1.25f) {
      axisDx = rawDx
      axisDy = 0f
    } else {
      axisDx = rawDx
      axisDy = rawDy
    }

    // Ensure minimum swipe length easily clears Android/Compose touchSlop (~24px)
    val minStrokePx = 44f * density
    val maxStrokePx = 220f * density
    val axisMag = hypot(axisDx, axisDy).coerceAtLeast(1f)
    val clampedMag = axisMag.coerceIn(minStrokePx, maxStrokePx)
    val scale = clampedMag / axisMag
    val effDx = axisDx * scale
    val effDy = axisDy * scale

    val startX = clampX(pendingScrollX)
    val startY = clampY(pendingScrollY)
    val endX = clampX(startX + effDx)
    val endY = clampY(startY + effDy)
    if (hypot(endX - startX, endY - startY) < 8f) return

    val path = Path().apply {
      moveTo(startX, startY)
      lineTo(endX, endY)
    }
    val duration = (hypot(endX - startX, endY - startY) / density * 0.65f).toLong().coerceIn(85L, 175L)
    val stroke = GestureDescription.StrokeDescription(path, 0L, duration)

    // Only make the pad touch-transparent if the scroll stroke touches the pad's own area
    val needsPassThrough = shouldPassThroughAt(startX, startY) || shouldPassThroughAt(endX, endY)
    if (needsPassThrough) {
      onTemporaryTouchPassThrough(true)
    }
    scrollInFlight = true

    val dispatched = service.dispatchGesture(
      GestureDescription.Builder().addStroke(stroke).build(),
      object : AccessibilityService.GestureResultCallback() {
        override fun onCompleted(gestureDescription: GestureDescription?) {
          mainHandler.post {
            if (needsPassThrough) onTemporaryTouchPassThrough(false)
            scrollInFlight = false
            flushPendingScroll()
          }
        }

        override fun onCancelled(gestureDescription: GestureDescription?) {
          mainHandler.post {
            if (needsPassThrough) onTemporaryTouchPassThrough(false)
            scrollInFlight = false
            pendingScrollDx = 0f
            pendingScrollDy = 0f
          }
        }
      },
      null,
    )
    if (!dispatched) {
      if (needsPassThrough) onTemporaryTouchPassThrough(false)
      scrollInFlight = false
    }
  }

  fun startDrag(x: Float, y: Float) {
    cancelActiveDrag()
    pendingScrollDx = 0f
    pendingScrollDy = 0f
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

    val needsPassThrough = shouldPassThroughAt(cx, cy)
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
