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
import com.zreach.app.model.FoldPosture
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
  private var currentPosture: FoldPosture = FoldPosture.UNFOLDED_FLAT

  private var visible = false
  private var minimized = false
  private var keyboardAutoMinimized = false
  private var hiddenForScreenshot = false
  private var isTouching = false
  private var radialMenuVisible = false
  private var lastOverlayError: String? = null
  private var overlayGeneration = 0L

  private var padCenterX = 0f
  private var padCenterY = 0f

  // Tracks exact WindowManager ownership & async addView state so View.isAttachedToWindow timing never triggers duplicate addView()
  private val viewWindowManagers = mutableMapOf<View, WindowManager>()
  private val pendingAttachViews = mutableSetOf<View>()

  private val cursorView = CursorView(service)
  private val padContainer: ThumbPadContainerView = ThumbPadContainerView(
    context = service,
    onTouchPadEvent = ::onPadTouchEvent,
    onOrbitAction = ::onOrbitButtonClicked,
  )
  private val collapsedPillView: CollapsedEdgePillView = CollapsedEdgePillView(
    context = service,
    onExpand = { setMinimized(false) },
    onVerticalDragDelta = ::slideCollapsedPillVertically,
  )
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

  private val attachListener = object : View.OnAttachStateChangeListener {
    override fun onViewAttachedToWindow(v: View) {
      pendingAttachViews.remove(v)
      val activePadView = if (minimized && config.collapsedPillEnabled) collapsedPillView else padContainer
      if (isViewPresent(cursorView) && isViewPresent(activePadView)) {
        lastOverlayError = null
      }
      if (visible) {
        publishAttachmentStatus()
      }
    }

    override fun onViewDetachedFromWindow(v: View) {
      pendingAttachViews.remove(v)
      viewWindowManagers.remove(v)
      if (visible) {
        publishAttachmentStatus()
      }
    }
  }

  init {
    listOf(cursorView, padContainer, collapsedPillView, radialMenuView).forEach { view ->
      view.addOnAttachStateChangeListener(attachListener)
    }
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

  private val screenshotRestoreRunnable = Runnable {
    hiddenForScreenshot = false
    cursorView.visibility = View.VISIBLE
    padContainer.visibility = View.VISIBLE
    collapsedPillView.visibility = View.VISIBLE
    if (visible) {
      if (minimized && config.collapsedPillEnabled) {
        collapsedPillView.playEnterAnimation()
      } else {
        padContainer.playEnterAnimation()
      }
      cursorView.playEnterAnimation()
    }
  }

  private fun isViewPresent(view: View): Boolean {
    return view in pendingAttachViews || view.isAttachedToWindow || view.parent != null
  }

  private fun isViewAttachedToCurrentWm(view: View): Boolean {
    return isViewPresent(view) && viewWindowManagers[view] === activeWindowManager
  }

  fun isPadActivelyTouching(): Boolean = isTouching

  fun safeGestureAnchorFor(x: Float, y: Float): Pair<Float, Float> {
    if (!isPointOverActivePad(x, y)) return x to y
    val halfWin = if (minimized && collapsedPillView.isAttachedToWindow) {
      pillParams.width * 0.5f
    } else {
      padContainer.totalWindowSizePx(config) * 0.5f
    }
    val clearance = halfWin + (20f * density)
    val edgePad = 32f * density
    val shiftLeftX = padCenterX - clearance
    if (shiftLeftX >= edgePad) {
      return shiftLeftX to y
    }
    val shiftRightX = padCenterX + clearance
    if (shiftRightX <= screenWidthPx - edgePad) {
      return shiftRightX to y
    }
    val shiftAboveY = padCenterY - clearance
    if (shiftAboveY >= edgePad) {
      return x to shiftAboveY
    }
    return x to (padCenterY + clearance).coerceAtMost(screenHeightPx - edgePad)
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
    if (minimized && isViewPresent(collapsedPillView)) {
      val left = pillParams.x.toFloat()
      val top = pillParams.y.toFloat()
      return x in left..(left + pillParams.width) && y in top..(top + pillParams.height)
    }
    if (!isViewPresent(padContainer)) return false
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

  fun updateFoldPosture(posture: FoldPosture) {
    if (currentPosture == posture) return
    currentPosture = posture
    if (visible) {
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
    syncCursorAlphaLayoutParam()
    padContainer.updateModeStates(
      dragLock = engine.dragLockActive,
      scrollMode = engine.scrollModeActive,
      repositionMode = engine.repositionModeActive,
    )
    collapsedPillView.applyConfig(config)

    if (visible && windowModeChanged) {
      reattach()
    } else if (visible) {
      layoutOverlays()
    }
  }

  fun show() {
    val desiredType = resolvePreferredWindowType(config)
    val activePadView = if (minimized && config.collapsedPillEnabled) collapsedPillView else padContainer
    if (
      visible &&
      lastOverlayError == null &&
      activeWindowType == desiredType &&
      isViewAttachedToCurrentWm(cursorView) &&
      isViewAttachedToCurrentWm(activePadView)
    ) {
      layoutOverlays()
      publishAttachmentStatus()
      return
    }

    // Cancel pending hide animations and ensure clean WindowManager state before re-attaching
    overlayGeneration++
    cancelAllViewAnimations()
    detachAllOverlays()
    gestureDispatcher.cancelActiveScroll()
    gestureDispatcher.cancelActiveDrag()

    visible = true
    minimized = false
    keyboardAutoMinimized = false
    hiddenForScreenshot = false
    lastOverlayError = null
    handler.removeCallbacks(screenshotRestoreRunnable)
    cursorView.visibility = View.VISIBLE
    padContainer.visibility = View.VISIBLE
    collapsedPillView.visibility = View.VISIBLE
    handleEngineEvents(engine.clearActiveModes())

    refreshWindowManagerForType(desiredType)
    applyWindowTypeToParams(desiredType)

    // Measure & compute valid coordinates/dimensions BEFORE addView
    layoutOverlays()
    cursorView.applyConfig(config)
    cursorView.setModes(dragLock = false, scrollMode = false, isIdle = false)
    syncCursorAlphaLayoutParam()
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
    padContainer.updateModeStates(dragLock = false, scrollMode = false, repositionMode = false)

    attachWithFallback(desiredType)
    padContainer.playEnterAnimation()
    cursorView.playEnterAnimation()
    scheduleIdleTimer()
    publishAttachmentStatus()
  }

  fun hide(immediate: Boolean = false) {
    val hasAnyView = visible ||
      isViewPresent(cursorView) ||
      isViewPresent(padContainer) ||
      isViewPresent(collapsedPillView) ||
      isViewPresent(radialMenuView)
    if (!hasAnyView) return

    val gen = ++overlayGeneration
    val wasHiddenForScreenshot = hiddenForScreenshot
    visible = false
    isTouching = false
    hiddenForScreenshot = false
    handler.removeCallbacksAndMessages(null)
    gestureDispatcher.cancelActiveScroll()
    gestureDispatcher.cancelActiveDrag()
    handleEngineEvents(engine.clearActiveModes())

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

    if (immediate || wasHiddenForScreenshot) {
      dismissRadialMenu(immediate = true)
      cancelAllViewAnimations()
      cursorView.visibility = View.VISIBLE
      padContainer.visibility = View.VISIBLE
      collapsedPillView.visibility = View.VISIBLE
      detachAllOverlays()
      return
    }

    dismissRadialMenu(immediate = false)
    val slideDir = if (config.collapsedPillSide == EdgeSide.RIGHT) 1f else -1f
    val padTarget = if (minimized && isViewPresent(collapsedPillView)) collapsedPillView else padContainer
    var remaining = 0
    fun onExitFinished() {
      remaining--
      if (remaining <= 0 && overlayGeneration == gen && !visible) {
        cursorView.visibility = View.VISIBLE
        padContainer.visibility = View.VISIBLE
        collapsedPillView.visibility = View.VISIBLE
        cancelAllViewAnimations()
        detachAllOverlays()
      }
    }
    if (isViewPresent(cursorView)) {
      remaining++
      cursorView.playExitAnimation { onExitFinished() }
    }
    if (isViewPresent(padTarget)) {
      remaining++
      if (padTarget === collapsedPillView) {
        collapsedPillView.playExitAnimation { onExitFinished() }
      } else {
        padContainer.playExitAnimation(slideDirectionX = slideDir) { onExitFinished() }
      }
    }
    if (remaining == 0) {
      detachAllOverlays()
    }
  }

  fun reattach() {
    val wasVisible = visible
    hide(immediate = true)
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
      val gen = ++overlayGeneration
      dismissRadialMenu()
      if (collapse) {
        val slideDir = if (config.collapsedPillSide == EdgeSide.RIGHT) 1f else -1f
        val applyCollapse = {
          if (overlayGeneration == gen && visible && minimized) {
            layoutOverlays()
            attachPadOrPill()
            collapsedPillView.playEnterAnimation()
            publishAttachmentStatus()
          }
        }
        if (isViewPresent(padContainer) && !hiddenForScreenshot) {
          padContainer.playExitAnimation(slideDirectionX = slideDir) { applyCollapse() }
        } else {
          applyCollapse()
        }
      } else {
        val applyExpand = {
          if (overlayGeneration == gen && visible && !minimized) {
            layoutOverlays()
            attachPadOrPill()
            padContainer.playEnterAnimation()
            scheduleIdleTimer()
            publishAttachmentStatus()
          }
        }
        if (isViewPresent(collapsedPillView) && !hiddenForScreenshot) {
          collapsedPillView.playExitAnimation { applyExpand() }
        } else {
          applyExpand()
        }
      }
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

  fun swapPadSide() {
    val currentXPct = config.effectivePadXPct(isLandscape)
    val currentYPct = config.effectivePadYPct(isLandscape)
    val flippedXPct = if (currentXPct in 0.46f..0.54f) {
      if (config.collapsedPillSide == EdgeSide.RIGHT) 0.16f else 0.84f
    } else {
      (1f - currentXPct).coerceIn(0.08f, 0.92f)
    }
    val newSide = if (flippedXPct >= 0.5f) EdgeSide.RIGHT else EdgeSide.LEFT
    config = if (isLandscape) {
      config.copy(
        landscapePadXPct = flippedXPct,
        landscapePadYPct = currentYPct,
        collapsedPillSide = newSide,
      )
    } else {
      config.copy(
        padXPct = flippedXPct,
        padYPct = currentYPct,
        collapsedPillSide = newSide,
      )
    }
    onPersistPosition(flippedXPct, currentYPct, isLandscape, newSide)
    if (visible) {
      layoutOverlays()
      if (!hiddenForScreenshot) {
        if (minimized && config.collapsedPillEnabled) {
          collapsedPillView.playEnterAnimation()
        } else {
          padContainer.playSideSwapAnimation(movedToRight = newSide == EdgeSide.RIGHT)
        }
      }
    }
  }

  private fun cancelAllViewAnimations() {
    padContainer.cancelAnimations()
    collapsedPillView.cancelAnimations()
    cursorView.cancelAnimations()
    radialMenuView.cancelAnimations()
  }

  fun setTemporaryTouchPassThrough(passThrough: Boolean) {
    if (!visible || minimized || !isViewPresent(padContainer)) return
    val currentFlag = padParams.flags
    val nextFlag = if (passThrough) {
      currentFlag or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
    } else {
      currentFlag and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
    }
    if (currentFlag != nextFlag) {
      padParams.flags = nextFlag
      updateViewLayoutSafe(padContainer, padParams)
    }
  }

  private fun attachWithFallback(initialType: Int) {
    val cursorOk = attachCursorView()
    val padOk = attachPadOrPill()
    if ((!cursorOk || !padOk) && config.overlayWindowMode == OverlayWindowMode.AUTO) {
      val fallbackType = if (initialType == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY) {
        if (Settings.canDrawOverlays(service)) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else null
      } else {
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
      }

      if (fallbackType != null && fallbackType != initialType) {
        detachAllOverlays()
        lastOverlayError = null
        refreshWindowManagerForType(fallbackType)
        applyWindowTypeToParams(fallbackType)
        syncCursorAlphaLayoutParam()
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
        // Accessibility Layer first (matches UI description, avoids Android untrusted-touch caps & works cleanly on One UI),
        // with automatic fallback to TYPE_APPLICATION_OVERLAY in attachWithFallback() if needed.
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
      }
    }
  }

  private fun refreshWindowManagerForType(windowType: Int) {
    activeWindowType = windowType
    val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
    val wm = if (windowType == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY) {
      // AccessibilityService's native WindowManager carries the service window token directly
      service.getSystemService(WindowManager::class.java)
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && display != null) {
      runCatching {
        val winCtx = service.applicationContext.createWindowContext(display, windowType, null)
        winCtx.getSystemService(WindowManager::class.java)
      }.getOrNull()
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && display != null) {
      runCatching {
        service.applicationContext.createDisplayContext(display).getSystemService(WindowManager::class.java)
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

  private fun syncCursorAlphaLayoutParam() {
    val isAppOverlay = activeWindowType == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    cursorView.setDelegateAlphaToWindow(isAppOverlay)
    // Android 12+ InputDispatcher blocks cross-app touches beneath FLAG_NOT_TOUCHABLE
    // TYPE_APPLICATION_OVERLAY windows whose LayoutParams.alpha exceeds 0.80f.
    val desiredWindowAlpha = if (isAppOverlay) {
      cursorView.desiredOpacityAlpha().coerceAtMost(0.78f)
    } else {
      1f
    }
    if (cursorParams.alpha != desiredWindowAlpha) {
      cursorParams.alpha = desiredWindowAlpha
      if (isViewAttachedToCurrentWm(cursorView)) {
        updateViewLayoutSafe(cursorView, cursorParams)
      }
    }
  }

  private fun publishAttachmentStatus() {
    val cursorAttached = isViewPresent(cursorView)
    val padAttached = isViewPresent(padContainer) || isViewPresent(collapsedPillView)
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
        if (hypot(localX - r, localY - r) > r + (8f * density)) {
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
        val historyCount = event.historySize
        if (historyCount > 0) {
          val rawOffsetX = event.rawX - localX
          val rawOffsetY = event.rawY - localY
          val allEvents = mutableListOf<EngineEvent>()
          for (h in 0 until historyCount) {
            val hx = event.getHistoricalX(h)
            val hy = event.getHistoricalY(h)
            allEvents += engine.onMove(
              localX = hx,
              localY = hy,
              rawScreenX = hx + rawOffsetX,
              rawScreenY = hy + rawOffsetY,
              nowMs = event.getHistoricalEventTime(h),
              config = config,
            )
          }
          allEvents += engine.onMove(localX, localY, event.rawX, event.rawY, now, config)
          handleEngineEvents(allEvents, coalesceCursor = true)
        } else {
          handleEngineEvents(engine.onMove(localX, localY, event.rawX, event.rawY, now, config))
        }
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

  private fun handleEngineEvents(events: List<EngineEvent>, coalesceCursor: Boolean = false) {
    var pendingMoveCursor: EngineEvent.MoveCursor? = null
    for (event in events) {
      when (event) {
        is EngineEvent.MoveCursor -> {
          if (coalesceCursor) {
            pendingMoveCursor = event
          } else {
            updateCursorWindowPosition(event.x, event.y)
          }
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

        is EngineEvent.StartScroll -> {
          gestureDispatcher.startScroll(event.x, event.y, event.initialDx, event.initialDy)
        }

        is EngineEvent.MoveScroll -> {
          gestureDispatcher.moveScroll(event.dx, event.dy)
        }

        is EngineEvent.EndScroll -> {
          gestureDispatcher.endScroll(event.flingDx, event.flingDy)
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
          padContainer.updateModeStates(
            dragLock = event.dragLockActive,
            scrollMode = event.scrollModeActive,
            repositionMode = event.repositionModeActive,
          )
          cursorView.setModes(
            dragLock = event.dragLockActive,
            scrollMode = event.scrollModeActive,
            isIdle = event.isIdle,
          )
          syncCursorAlphaLayoutParam()
          ZReachRuntimeBus.updateRuntimeStatus { status ->
            if (
              status.dragLockActive == event.dragLockActive &&
              status.scrollModeActive == event.scrollModeActive &&
              status.repositionModeActive == event.repositionModeActive
            ) {
              status
            } else {
              status.copy(
                dragLockActive = event.dragLockActive,
                scrollModeActive = event.scrollModeActive,
                repositionModeActive = event.repositionModeActive,
              )
            }
          }
        }
      }
    }
    if (pendingMoveCursor != null) {
      updateCursorWindowPosition(pendingMoveCursor.x, pendingMoveCursor.y)
    }
  }

  private fun executeOverlayAction(action: PadAction, cursorX: Float, cursorY: Float) {
    when (action) {
      PadAction.MINIMIZE_PAD -> setMinimized(true)
      PadAction.SWAP_PAD_SIDE -> swapPadSide()
      PadAction.RADIAL_QUICK_MENU -> showRadialMenu()
      PadAction.TOGGLE_DRAG_LOCK -> handleEngineEvents(engine.toggleDragLock())
      PadAction.TOGGLE_SCROLL_MODE -> handleEngineEvents(engine.toggleScrollMode())
      PadAction.REPOSITION_PAD -> handleEngineEvents(engine.setRepositionMode(true))
      PadAction.TAKE_SCREENSHOT -> {
        if (config.hideOverlayOnScreenshot) {
          performScreenshotWithOverlayHidden()
        } else {
          gestureDispatcher.performAction(action, cursorX, cursorY, config.longPressDelayMs.toLong())
        }
      }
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

  private fun performScreenshotWithOverlayHidden() {
    dismissRadialMenu()
    handler.removeCallbacks(screenshotRestoreRunnable)
    hiddenForScreenshot = true
    cursorView.visibility = View.INVISIBLE
    padContainer.visibility = View.INVISIBLE
    collapsedPillView.visibility = View.INVISIBLE
    handler.postDelayed(
      {
        if (visible) {
          gestureDispatcher.performAction(
            PadAction.TAKE_SCREENSHOT,
            engine.cursorX,
            engine.cursorY,
            config.longPressDelayMs.toLong(),
          )
        }
        handler.postDelayed(screenshotRestoreRunnable, 650L)
      },
      110L,
    )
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

  private fun dismissRadialMenu(immediate: Boolean = false) {
    if (!radialMenuVisible) return
    radialMenuVisible = false
    if (immediate) {
      radialMenuView.cancelAnimations()
      detachViewSafe(radialMenuView)
    } else {
      radialMenuView.playDismissAnimation {
        if (!radialMenuVisible) {
          detachViewSafe(radialMenuView)
        }
      }
    }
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
    var minCy = halfExtent + margin + insetTop
    var maxCy = (screenHeightPx - halfExtent - margin - insetBottom).coerceAtLeast(minCy)

    val dockForFlex = config.flexAutoDockLowerHalf &&
      currentPosture == FoldPosture.HALF_OPEN_TABLETOP &&
      (keyboardHeightPx == 0 || config.keyboardBehavior != KeyboardBehavior.MOVE_ABOVE)
    if (dockForFlex) {
      val hingeSafeMinCy = (screenHeightPx * 0.5f + halfExtent + margin).coerceAtMost(maxCy)
      minCy = maxOf(minCy, hingeSafeMinCy)
    }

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

  private fun slideCollapsedPillVertically(dyPx: Float) {
    if (!visible || !minimized || !isViewPresent(collapsedPillView)) return
    val minY = (40 * density).toInt()
    val maxY = (screenHeightPx - collapsedPillView.pillHeightPx - (40 * density).toInt()).coerceAtLeast(minY)
    val nextY = (pillParams.y + dyPx.toInt()).coerceIn(minY, maxY)
    if (nextY != pillParams.y) {
      pillParams.y = nextY
      updateViewLayoutSafe(collapsedPillView, pillParams)
    }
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
    val padSizeChanged = padParams.width != padWinSize || padParams.height != padWinSize
    padParams.width = padWinSize
    padParams.height = padWinSize
    updatePadWindowCoords(forceLayout = padSizeChanged)

    val cursorWinSize = cursorView.windowCanvasSizePx
    val cursorSizeChanged = cursorParams.width != cursorWinSize || cursorParams.height != cursorWinSize
    cursorParams.width = cursorWinSize
    cursorParams.height = cursorWinSize
    updateCursorWindowPosition(engine.cursorX, engine.cursorY, forceLayout = cursorSizeChanged)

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
    if (isViewAttachedToCurrentWm(collapsedPillView)) {
      updateViewLayoutSafe(collapsedPillView, pillParams)
    }
  }

  private fun updatePadWindowCoords(forceLayout: Boolean = false) {
    val halfWin = padParams.width * 0.5f
    val nextX = (padCenterX - halfWin).toInt()
    val nextY = (padCenterY - halfWin).toInt()
    if (!forceLayout && padParams.x == nextX && padParams.y == nextY) return
    padParams.x = nextX
    padParams.y = nextY
    if (isViewAttachedToCurrentWm(padContainer)) {
      updateViewLayoutSafe(padContainer, padParams)
    }
  }

  private fun updateCursorWindowPosition(cx: Float, cy: Float, forceLayout: Boolean = false) {
    val hotspot = cursorView.hotspotOffsetPx
    val nextX = (cx - hotspot).toInt()
    val nextY = (cy - hotspot).toInt()
    if (!forceLayout && cursorParams.x == nextX && cursorParams.y == nextY) return
    cursorParams.x = nextX
    cursorParams.y = nextY
    if (isViewAttachedToCurrentWm(cursorView)) {
      updateViewLayoutSafe(cursorView, cursorParams)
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
    val existingWm = viewWindowManagers[view]
    if (isViewPresent(view)) {
      if (existingWm != null && existingWm !== wm) {
        detachViewSafe(view)
      } else {
        viewWindowManagers[view] = wm
        if (view.parent != null) {
          updateViewLayoutSafe(view, params, wm)
        }
        return true
      }
    }
    return try {
      pendingAttachViews += view
      viewWindowManagers[view] = wm
      wm.addView(view, params)
      true
    } catch (t: Throwable) {
      pendingAttachViews.remove(view)
      if (view.parent == null && !view.isAttachedToWindow) {
        viewWindowManagers.remove(view)
      }
      lastOverlayError = "${t::class.simpleName}: ${t.message}"
      false
    }
  }

  private fun updateViewLayoutSafe(
    view: View,
    params: WindowManager.LayoutParams,
    wmOverride: WindowManager? = null,
  ) {
    val wm = wmOverride ?: viewWindowManagers[view] ?: activeWindowManager ?: return
    if (view.parent == null && !view.isAttachedToWindow) return
    runCatching { wm.updateViewLayout(view, params) }
  }

  private fun detachViewSafe(view: View) {
    pendingAttachViews.remove(view)
    val wm = viewWindowManagers.remove(view) ?: activeWindowManager
    if (view.isAttachedToWindow || view.parent != null) {
      runCatching { wm?.removeViewImmediate(view) }
        .onFailure {
          runCatching { wm?.removeView(view) }
        }
    }
  }

  private fun detachAllOverlays() {
    detachViewSafe(cursorView)
    detachViewSafe(padContainer)
    detachViewSafe(collapsedPillView)
    detachViewSafe(radialMenuView)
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
