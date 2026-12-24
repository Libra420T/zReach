package com.zreach.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import com.zreach.app.data.ZReachRuntimeBus
import com.zreach.app.engine.EngineEvent
import com.zreach.app.engine.HapticKind
import com.zreach.app.engine.TouchpadGestureEngine
import com.zreach.app.model.EdgeSide
import com.zreach.app.model.KeyboardBehavior
import com.zreach.app.model.OverlayWindowMode
import com.zreach.app.model.PadAction
import com.zreach.app.model.ZReachConfig
import kotlin.math.hypot

/**
 * Coordinates the floating CursorView, circular ThumbPadContainerView, CollapsedEdgePillView,
 * and RadialMenuView over WindowManager using display-bound WindowContext + smart fallback
 * between TYPE_APPLICATION_OVERLAY and TYPE_ACCESSIBILITY_OVERLAY.
 */
class MouseOverlayManager(
  private val service: AccessibilityService,
  private val gestureDispatcher: GestureDispatcher,
  private val onPersistPosition: (xPct: Float, yPct: Float, isLandscape: Boolean, pillSide: EdgeSide) -> Unit,
  private val onOpenAppSettings: () -> Unit,
) {
  private val displayManager = service.getSystemService(DisplayManager::class.java)
  private var activeWindowManager: WindowManager? = service.getSystemService(WindowManager::class.java)
  private var activeWindowType: Int = resolvePreferredWindowType(ZReachConfig())
  private var density: Float = service.resources.displayMetrics.density.coerceAtLeast(1f)

  private val handler = Handler(Looper.getMainLooper())
  private val engine = TouchpadGestureEngine()

  private var config = ZReachConfig()
  private var screenWidthPx = 1800
  private var screenHeightPx = 2000
  private var isLandscape = false
  private var keyboardHeightPx = 0

  private var visible = false
  private var minimized = false
  private var keyboardAutoMinimized = false
  private var isTouching = false
  private var radialMenuVisible = false
  private var lastOverlayError: String? = null

  private var padCenterX = 0f
  private var padCenterY = 0f

  private val cursorView = CursorView(service)
  private val padContainer: ThumbPadContainerView = ThumbPadContainerView(
    context = service,
    onTouchPadEvent = ::onPadTouchEvent,
    onOrbitAction = ::onOrbitButtonClicked,
  )
  private val collapsedPillView: CollapsedEdgePillView = CollapsedEdgePillView(service) {
    setMinimized(false)
  }
  private val radialMenuView: RadialMenuView = RadialMenuView(
    context = service,
    onSelectAction = { action ->
      dismissRadialMenu()
      executeOverlayAction(action, engine.cursorX, engine.cursorY)
    },
    onDismiss = { dismissRadialMenu() },
  )

  private val cursorParams = createBaseOverlayParams(touchable = false, windowType = activeWindowType)
  private val padParams = createBaseOverlayParams(touchable = true, windowType = activeWindowType)
  private val pillParams = createBaseOverlayParams(touchable = true, windowType = activeWindowType)
  private val radialParams = createBaseOverlayParams(touchable = true, windowType = activeWindowType).apply {
    width = WindowManager.LayoutParams.MATCH_PARENT
    height = WindowManager.LayoutParams.MATCH_PARENT
  }

  private val vibrator: Vibrator? by lazy {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      service.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
      @Suppress("DEPRECATION")
      service.getSystemService(Vibrator::class.java)
    }
  }

  private val activeTickRunnable = object : Runnable {
    override fun run() {
      if (!visible || minimized) return
      val now = SystemClock.uptimeMillis()
      handleEngineEvents(engine.onTick(now, config))
      if (isTouching) {
        handler.postDelayed(this, 16L)
      }
    }
  }

  private val pendingTapCheckRunnable = Runnable {
    if (!visible || minimized) return@Runnable
    handleEngineEvents(engine.onTick(SystemClock.uptimeMillis(), config))
  }

  private val idleTimeoutRunnable = Runnable {
    if (!visible || minimized) return@Runnable
    handleEngineEvents(engine.onTick(SystemClock.uptimeMillis(), config))
  }

  fun updateScreenGeometry(widthPx: Int, heightPx: Int, landscape: Boolean, displayDensity: Float) {
    val nextDensity = displayDensity.coerceAtLeast(1f)
    val changed = widthPx != screenWidthPx ||
      heightPx != screenHeightPx ||
      landscape != isLandscape ||
      nextDensity != density
    screenWidthPx = widthPx.coerceAtLeast(200)
    screenHeightPx = heightPx.coerceAtLeast(200)
    isLandscape = landscape
    density = nextDensity

    cursorView.updateDensity(density)
    padContainer.updateDensity(density)
    collapsedPillView.updateDensity(density)

    gestureDispatcher.updateScreenBounds(screenWidthPx, screenHeightPx)
    engine.updateDimensions(
      screenWidthPx = screenWidthPx.toFloat(),
      screenHeightPx = screenHeightPx.toFloat(),
      density = density,
      padDiameterDp = config.padDiameterDp,
    )
    if (changed && visible) {
      layoutOverlays()
    }
  }

  fun isPointOverActivePad(x: Float, y: Float): Boolean {
    if (!visible) return false
    if (minimized && collapsedPillView.isAttachedToWindow) {
      val left = pillParams.x.toFloat()
      val top = pillParams.y.toFloat()
      return x in left..(left + pillParams.width) && y in top..(top + pillParams.height)
    }
    if (!padContainer.isAttachedToWindow) return false
    val halfWin = padContainer.totalWindowSizePx(config) * 0.5f
    val padSlop = 12f * density
    return x in (padCenterX - halfWin - padSlop)..(padCenterX + halfWin + padSlop) &&
      y in (padCenterY - halfWin - padSlop)..(padCenterY + halfWin + padSlop)
  }

  fun updateKeyboardHeight(imeHeightPx: Int) {
    val normalized = imeHeightPx.coerceAtLeast(0)
    if (normalized == keyboardHeightPx) return
    keyboardHeightPx = normalized
    ZReachRuntimeBus.updateRuntimeStatus { it.copy(keyboardVisible = normalized > 0) }

    if (!visible) return
    if (config.keyboardBehavior == KeyboardBehavior.MINIMIZE_TO_PILL) {
      if (normalized > 0 && !minimized) {
        keyboardAutoMinimized = true
        setMinimized(true)
      } else if (normalized == 0 && keyboardAutoMinimized) {
        keyboardAutoMinimized = false
        setMinimized(false)
      }
    } else if (config.keyboardBehavior == KeyboardBehavior.MOVE_ABOVE) {
      layoutOverlays()
    }
  }

  fun applyConfig(newConfig: ZReachConfig) {
    val windowModeChanged = newConfig.overlayWindowMode != config.overlayWindowMode
    config = newConfig
    engine.updateDimensions(
      screenWidthPx = screenWidthPx.toFloat(),
      screenHeightPx = screenHeightPx.toFloat(),
      density = density,
      padDiameterDp = config.padDiameterDp,
    )
    cursorView.applyConfig(config)
    cursorView.setModes(
      dragLock = engine.dragLockActive,
      scrollMode = engine.scrollModeActive,
      isIdle = engine.isIdle,
    )
    collapsedPillView.applyConfig(config)

    if (visible && windowModeChanged) {
      reattach()
    } else if (visible) {
      layoutOverlays()
    }
  }

  fun show() {
    if (visible) {
      // Ensure views are truly attached; if detached externally, re-attach
      val padAttached = padContainer.isAttachedToWindow || collapsedPillView.isAttachedToWindow
      if (cursorView.isAttachedToWindow && padAttached) return
      visible = false
    }

    visible = true
    minimized = false
    keyboardAutoMinimized = false
    lastOverlayError = null
    handleEngineEvents(engine.clearActiveModes())

    val desiredType = resolvePreferredWindowType(config)
    refreshWindowManagerForType(desiredType)
    applyWindowTypeToParams(desiredType)

    // Measure & compute valid coordinates/dimensions BEFORE addView
    layoutOverlays()
    cursorView.applyConfig(config)
    cursorView.setModes(dragLock = false, scrollMode = false, isIdle = false)
    padContainer.padCanvas.updateVisualState(
      isIdle = false,
      isTouching = false,
      dragLockActive = false,
      scrollModeActive = false,
      repositionModeActive = false,
      rimScrollActive = false,
      thumbLocalX = -1f,
      thumbLocalY = -1f,
    )

    attachWithFallback(desiredType)
    scheduleIdleTimer()
    publishAttachmentStatus()
  }

  fun hide() {
    if (!visible && !cursorView.isAttachedToWindow && !padContainer.isAttachedToWindow && !collapsedPillView.isAttachedToWindow) {
      return
    }
    visible = false
    isTouching = false
    handler.removeCallbacksAndMessages(null)
    gestureDispatcher.cancelActiveDrag()
    handleEngineEvents(engine.clearActiveModes())
    dismissRadialMenu()
    detachViewSafe(cursorView)
    detachViewSafe(padContainer)
    detachViewSafe(collapsedPillView)
    ZReachRuntimeBus.updateRuntimeStatus {
      it.copy(
        overlayVisible = false,
        padAttached = false,
        cursorAttached = false,
        activeOverlayType = "None",
        dragLockActive = false,
        scrollModeActive = false,
        repositionModeActive = false,
      )
    }
  }

  fun reattach() {
    val wasVisible = visible
    hide()
    if (wasVisible) {
      show()
    }
  }

  fun setMinimized(collapse: Boolean) {
    if (collapse && !config.collapsedPillEnabled) return
    if (minimized == collapse) return
    minimized = collapse
    if (!collapse) keyboardAutoMinimized = false
    if (visible) {
      dismissRadialMenu()
      layoutOverlays()
      attachPadOrPill()
      if (!minimized) scheduleIdleTimer()
      publishAttachmentStatus()
    } else {
      ZReachRuntimeBus.updateRuntimeStatus { it.copy(minimizedToPill = minimized) }
    }
  }

  fun toggleMinimized() {
    setMinimized(!minimized)
  }

  fun enterRepositionMode() {
    if (!visible) return
    if (minimized) setMinimized(false)
    handleEngineEvents(engine.setRepositionMode(true))
  }

  fun centerCursor() {
    handleEngineEvents(engine.setCursorPosition(screenWidthPx * 0.5f, screenHeightPx * 0.44f))
  }

  fun setTemporaryTouchPassThrough(passThrough: Boolean) {
    if (!visible || minimized || !padContainer.isAttachedToWindow) return
    val currentFlag = padParams.flags
    val nextFlag = if (passThrough) {
      currentFlag or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
    } else {
      currentFlag and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
    }
    if (currentFlag != nextFlag) {
      padParams.flags = nextFlag
      runCatching { activeWindowManager?.updateViewLayout(padContainer, padParams) }
    }
  }

  private fun attachWithFallback(initialType: Int) {
    val cursorOk = attachCursorView()
    val padOk = attachPadOrPill()
    if ((!cursorOk || !padOk) && config.overlayWindowMode == OverlayWindowMode.AUTO) {
      val fallbackType = if (initialType == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY) {
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
      } else if (Settings.canDrawOverlays(service)) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      } else {
        null
      }

      if (fallbackType != null && fallbackType != initialType) {
        detachViewSafe(cursorView)
        detachViewSafe(padContainer)
        detachViewSafe(collapsedPillView)
        lastOverlayError = null
        refreshWindowManagerForType(fallbackType)
        applyWindowTypeToParams(fallbackType)
        layoutOverlays()
        attachCursorView()
        attachPadOrPill()
      }
    }
  }

  private fun resolvePreferredWindowType(cfg: ZReachConfig): Int {
    val canDraw = Settings.canDrawOverlays(service)
    return when (cfg.overlayWindowMode) {
      OverlayWindowMode.APP_OVERLAY -> {
        if (canDraw) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
      }

      OverlayWindowMode.ACCESSIBILITY_OVERLAY -> {
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
      }

      OverlayWindowMode.AUTO -> {
        if (canDraw) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
      }
    }
  }

  private fun refreshWindowManagerForType(windowType: Int) {
    activeWindowType = windowType
    val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
    val wm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && display != null) {
      runCatching {
        val winCtx = service.createWindowContext(display, windowType, null)
        winCtx.getSystemService(WindowManager::class.java)
      }.getOrNull()
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && display != null) {
      runCatching {
        service.createDisplayContext(display).getSystemService(WindowManager::class.java)
      }.getOrNull()
    } else {
      null
    }
    activeWindowManager = wm ?: service.getSystemService(WindowManager::class.java)
  }

  private fun applyWindowTypeToParams(windowType: Int) {
    cursorParams.type = windowType
    padParams.type = windowType
    pillParams.type = windowType
    radialParams.type = windowType
  }

  private fun publishAttachmentStatus() {
    val cursorAttached = cursorView.isAttachedToWindow
    val padAttached = padContainer.isAttachedToWindow || collapsedPillView.isAttachedToWindow
    val typeLabel = when {
      !cursorAttached && !padAttached -> "None"
      activeWindowType == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY -> "App Overlay"
      else -> "Accessibility Overlay"
    }
    ZReachRuntimeBus.updateRuntimeStatus {
      it.copy(
        overlayVisible = cursorAttached && padAttached,
        padAttached = padAttached,
        cursorAttached = cursorAttached,
        activeOverlayType = typeLabel,
        overlayError = lastOverlayError,
        minimizedToPill = minimized,
        cursorX = engine.cursorX,
        cursorY = engine.cursorY,
      )
    }
  }

  private fun onOrbitButtonClicked(action: PadAction) {
    triggerHaptic(HapticKind.CLICK)
    scheduleIdleTimer()
    executeOverlayAction(action, engine.cursorX, engine.cursorY)
  }

  private fun onPadTouchEvent(event: MotionEvent): Boolean {
    val now = SystemClock.uptimeMillis()
    val localX = event.x
    val localY = event.y

    when (event.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        val r = padContainer.padDiameterPx(config) * 0.5f
        if (hypot(localX - r, localY - r) > r + (4f * density)) {
          return false
        }
        isTouching = true
        handler.removeCallbacks(idleTimeoutRunnable)
        handler.removeCallbacks(pendingTapCheckRunnable)
        handleEngineEvents(engine.onDown(localX, localY, event.rawX, event.rawY, now, config))
        handler.removeCallbacks(activeTickRunnable)
        handler.postDelayed(activeTickRunnable, 16L)
        return true
      }

      MotionEvent.ACTION_MOVE -> {
        handleEngineEvents(engine.onMove(localX, localY, event.rawX, event.rawY, now, config))
        return true
      }

      MotionEvent.ACTION_UP -> {
        isTouching = false
        handler.removeCallbacks(activeTickRunnable)
        handleEngineEvents(engine.onUp(localX, localY, now, config))
        if (!config.instantSingleTap && (config.doubleTapAction != PadAction.NONE || config.doubleTapAndHoldDrag)) {
          handler.removeCallbacks(pendingTapCheckRunnable)
          handler.postDelayed(pendingTapCheckRunnable, (config.doubleTapWindowMs + 16).toLong())
        }
        scheduleIdleTimer()
        return true
      }

      MotionEvent.ACTION_CANCEL -> {
        isTouching = false
        handler.removeCallbacks(activeTickRunnable)
        handleEngineEvents(engine.onCancel())
        scheduleIdleTimer()
        return true
      }
    }
    return false
  }

  private fun handleEngineEvents(events: List<EngineEvent>) {
    for (event in events) {
      when (event) {
        is EngineEvent.MoveCursor -> {
          updateCursorWindowPosition(event.x, event.y)
          ZReachRuntimeBus.updateRuntimeStatus { it.copy(cursorX = event.x, cursorY = event.y) }
        }

        is EngineEvent.ExecuteAction -> {
          executeOverlayAction(event.action, event.cursorX, event.cursorY)
        }

        is EngineEvent.StartDrag -> {
          cursorView.triggerPulse()
          gestureDispatcher.startDrag(event.x, event.y)
        }

        is EngineEvent.MoveDrag -> {
          gestureDispatcher.moveDrag(event.x, event.y)
        }

        is EngineEvent.EndDrag -> {
          cursorView.triggerPulse()
          gestureDispatcher.endDrag(event.x, event.y)
        }

        is EngineEvent.DispatchScroll -> {
          gestureDispatcher.dispatchScroll(event.x, event.y, event.dx, event.dy)
        }

        is EngineEvent.RepositionPadDelta -> {
          if (!config.lockPadPosition) {
            movePadByDelta(event.screenDx, event.screenDy)
          }
        }

        EngineEvent.CommitPadPosition -> {
          commitPadPosition()
        }

        is EngineEvent.HapticPulse -> {
          triggerHaptic(event.kind)
        }

        is EngineEvent.StateChanged -> {
          padContainer.padCanvas.updateVisualState(
            isIdle = event.isIdle,
            isTouching = event.isTouching,
            dragLockActive = event.dragLockActive,
            scrollModeActive = event.scrollModeActive,
            repositionModeActive = event.repositionModeActive,
            rimScrollActive = event.rimScrollActive,
            thumbLocalX = event.thumbLocalX,
            thumbLocalY = event.thumbLocalY,
          )
          cursorView.setModes(
            dragLock = event.dragLockActive,
            scrollMode = event.scrollModeActive,
            isIdle = event.isIdle,
          )
          ZReachRuntimeBus.updateRuntimeStatus {
            it.copy(
              dragLockActive = event.dragLockActive,
              scrollModeActive = event.scrollModeActive,
              repositionModeActive = event.repositionModeActive,
            )
          }
        }
      }
    }
  }

  private fun executeOverlayAction(action: PadAction, cursorX: Float, cursorY: Float) {
    when (action) {
      PadAction.MINIMIZE_PAD -> setMinimized(true)
      PadAction.RADIAL_QUICK_MENU -> showRadialMenu()
      PadAction.TOGGLE_DRAG_LOCK -> handleEngineEvents(engine.toggleDragLock())
      PadAction.TOGGLE_SCROLL_MODE -> handleEngineEvents(engine.toggleScrollMode())
      PadAction.REPOSITION_PAD -> handleEngineEvents(engine.setRepositionMode(true))
      PadAction.TAP_AT_CURSOR,
      PadAction.DOUBLE_TAP_AT_CURSOR,
      PadAction.LONG_PRESS_AT_CURSOR -> {
        cursorView.triggerPulse()
        gestureDispatcher.performAction(action, cursorX, cursorY, config.longPressDelayMs.toLong())
      }
      PadAction.NONE -> Unit
      else -> {
        gestureDispatcher.performAction(action, cursorX, cursorY, config.longPressDelayMs.toLong())
      }
    }
  }

  private fun showRadialMenu() {
    if (radialMenuVisible || !visible) return
    radialMenuVisible = true
    radialMenuView.showForPadCenter(
      centerX = padCenterX,
      centerY = padCenterY,
      screenWidth = screenWidthPx,
      screenHeight = screenHeightPx,
      config = config,
    )
    attachViewSafe(radialMenuView, radialParams)
  }

  private fun dismissRadialMenu() {
    if (!radialMenuVisible) return
    radialMenuVisible = false
    detachViewSafe(radialMenuView)
  }

  private fun computeSafePadBounds(): Array<Float> {
    val halfExtent = padContainer.totalWindowSizePx(config) * 0.5f
    val margin = config.padEdgeMarginDp * density
    var insetTop = 0f
    var insetBottom = 0f
    var insetLeft = 0f
    var insetRight = 0f

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val insets = activeWindowManager?.maximumWindowMetrics?.windowInsets
        ?.getInsetsIgnoringVisibility(
          android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout(),
        )
      if (insets != null) {
        insetTop = insets.top.toFloat()
        insetBottom = insets.bottom.toFloat()
        insetLeft = insets.left.toFloat()
        insetRight = insets.right.toFloat()
      }
    }

    val minCx = halfExtent + margin + insetLeft
    val maxCx = (screenWidthPx - halfExtent - margin - insetRight).coerceAtLeast(minCx)
    val minCy = halfExtent + margin + insetTop
    var maxCy = (screenHeightPx - halfExtent - margin - insetBottom).coerceAtLeast(minCy)

    if (keyboardHeightPx > 0 && config.keyboardBehavior == KeyboardBehavior.MOVE_ABOVE) {
      val aboveImeMax = (screenHeightPx - keyboardHeightPx - halfExtent - 12f * density).coerceAtLeast(minCy)
      maxCy = minOf(maxCy, aboveImeMax)
    }
    return arrayOf(minCx, maxCx, minCy, maxCy)
  }

  private fun movePadByDelta(dx: Float, dy: Float) {
    val bounds = computeSafePadBounds()
    padCenterX = (padCenterX + dx).coerceIn(bounds[0], bounds[1])
    padCenterY = (padCenterY + dy).coerceIn(bounds[2], bounds[3])
    updatePadWindowCoords()
  }

  private fun commitPadPosition() {
    val bounds = computeSafePadBounds()
    val minCenterX = bounds[0]
    val maxCenterX = bounds[1]
    val snappedX = if (config.snapPadToEdges) {
      val leftDist = padCenterX - minCenterX
      val rightDist = maxCenterX - padCenterX
      if (leftDist < rightDist && leftDist < 56f * density) minCenterX
      else if (rightDist <= leftDist && rightDist < 56f * density) maxCenterX
      else padCenterX
    } else {
      padCenterX
    }
    padCenterX = snappedX
    padCenterY = padCenterY.coerceIn(bounds[2], bounds[3])
    val xPct = (padCenterX / screenWidthPx.toFloat()).coerceIn(0.08f, 0.92f)
    val yPct = (padCenterY / screenHeightPx.toFloat()).coerceIn(0.10f, 0.90f)
    val side = if (xPct >= 0.5f) EdgeSide.RIGHT else EdgeSide.LEFT
    updatePadWindowCoords()
    onPersistPosition(xPct, yPct, isLandscape, side)
  }

  private fun layoutOverlays() {
    val padWinSize = padContainer.totalWindowSizePx(config)
    val bounds = computeSafePadBounds()

    val targetXPct = config.effectivePadXPct(isLandscape)
    val targetYPct = config.effectivePadYPct(isLandscape)

    padCenterX = (screenWidthPx * targetXPct).coerceIn(bounds[0], bounds[1])
    padCenterY = (screenHeightPx * targetYPct).coerceIn(bounds[2], bounds[3])

    padContainer.applyConfig(config, isOnRightHalf = padCenterX >= screenWidthPx * 0.5f)
    padParams.width = padWinSize
    padParams.height = padWinSize
    updatePadWindowCoords()

    val cursorWinSize = cursorView.windowCanvasSizePx
    cursorParams.width = cursorWinSize
    cursorParams.height = cursorWinSize
    updateCursorWindowPosition(engine.cursorX, engine.cursorY)

    pillParams.width = collapsedPillView.pillWidthPx
    pillParams.height = collapsedPillView.pillHeightPx
    pillParams.x = if (config.collapsedPillSide == EdgeSide.RIGHT) {
      (screenWidthPx - collapsedPillView.pillWidthPx - (2 * density).toInt()).coerceAtLeast(0)
    } else {
      (2 * density).toInt()
    }
    pillParams.y = (padCenterY - collapsedPillView.pillHeightPx * 0.5f)
      .toInt()
      .coerceIn((40 * density).toInt(), (screenHeightPx - collapsedPillView.pillHeightPx - 40).coerceAtLeast(40))
    if (collapsedPillView.isAttachedToWindow) {
      runCatching { activeWindowManager?.updateViewLayout(collapsedPillView, pillParams) }
    }
  }

  private fun updatePadWindowCoords() {
    val halfWin = padParams.width * 0.5f
    padParams.x = (padCenterX - halfWin).toInt()
    padParams.y = (padCenterY - halfWin).toInt()
    if (padContainer.isAttachedToWindow) {
      runCatching { activeWindowManager?.updateViewLayout(padContainer, padParams) }
    }
  }

  private fun updateCursorWindowPosition(cx: Float, cy: Float) {
    val hotspot = cursorView.hotspotOffsetPx
    cursorParams.x = (cx - hotspot).toInt()
    cursorParams.y = (cy - hotspot).toInt()
    if (cursorView.isAttachedToWindow) {
      runCatching { activeWindowManager?.updateViewLayout(cursorView, cursorParams) }
    }
  }

  private fun scheduleIdleTimer() {
    handler.removeCallbacks(idleTimeoutRunnable)
    if (config.idleTimeoutSeconds > 0 && visible && !minimized) {
      handler.postDelayed(idleTimeoutRunnable, config.idleTimeoutSeconds * 1000L + 40L)
    }
  }

  private fun triggerHaptic(kind: HapticKind) {
    if (!config.hapticsEnabled) return
    val vib = vibrator ?: return
    val baseDuration = config.hapticStrength.durationMs
    val duration = when (kind) {
      HapticKind.CLICK -> baseDuration
      HapticKind.DOUBLE_CLICK -> (baseDuration * 0.85f).toLong().coerceAtLeast(8L)
      HapticKind.LONG_PRESS, HapticKind.DRAG_START -> (baseDuration * 1.45f).toLong()
      HapticKind.MODE_TOGGLE -> (baseDuration * 1.15f).toLong()
    }
    val amp = config.hapticStrength.amplitude.coerceIn(1, 255)
    runCatching {
      vib.vibrate(VibrationEffect.createOneShot(duration, amp))
    }
  }

  private fun attachCursorView(): Boolean = attachViewSafe(cursorView, cursorParams)

  private fun attachPadOrPill(): Boolean {
    return if (minimized && config.collapsedPillEnabled) {
      detachViewSafe(padContainer)
      attachViewSafe(collapsedPillView, pillParams)
    } else {
      detachViewSafe(collapsedPillView)
      attachViewSafe(padContainer, padParams)
    }
  }

  private fun attachViewSafe(view: View, params: WindowManager.LayoutParams): Boolean {
    val wm = activeWindowManager ?: run {
      lastOverlayError = "WindowManager unavailable"
      return false
    }
    return try {
      if (!view.isAttachedToWindow) {
        wm.addView(view, params)
      } else {
        wm.updateViewLayout(view, params)
      }
      true
    } catch (t: Throwable) {
      lastOverlayError = "${t::class.simpleName}: ${t.message}"
      false
    }
  }

  private fun detachViewSafe(view: View) {
    if (view.isAttachedToWindow) {
      runCatching { activeWindowManager?.removeViewImmediate(view) }
    }
  }

  private fun createBaseOverlayParams(touchable: Boolean, windowType: Int): WindowManager.LayoutParams {
    var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
      WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
      WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
      WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
    if (!touchable) {
      flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
    }
    return WindowManager.LayoutParams(
      WindowManager.LayoutParams.WRAP_CONTENT,
      WindowManager.LayoutParams.WRAP_CONTENT,
      windowType,
      flags,
      PixelFormat.TRANSLUCENT,
    ).apply {
      gravity = Gravity.TOP or Gravity.START
      layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }
  }
}
