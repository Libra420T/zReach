package com.zreach.app.service

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import androidx.core.app.NotificationCompat
import com.zreach.app.MainActivity
import com.zreach.app.R
import com.zreach.app.data.ServiceCommand
import com.zreach.app.data.ZReachRepository
import com.zreach.app.data.ZReachRuntimeBus
import com.zreach.app.fold.DeviceIdentifier
import com.zreach.app.fold.FoldHeuristic
import com.zreach.app.fold.FoldStateMonitor
import com.zreach.app.model.FoldDiagnostics
import com.zreach.app.model.PadPositionPreset
import com.zreach.app.model.ZReachConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Core AccessibilityService for zReach.
 * Tracks fold state in real time across the OS, hosts the floating round thumb pad & cursor,
 * handles IME avoidance, excluded & camera app auto-pause, status notification controls, and gesture dispatch.
 */
@SuppressLint("AccessibilityPolicy")
class ZReachAccessibilityService : AccessibilityService() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private lateinit var repository: ZReachRepository
  private lateinit var foldMonitor: FoldStateMonitor
  private lateinit var gestureDispatcher: GestureDispatcher
  private lateinit var overlayManager: MouseOverlayManager

  private val windowPackageTracker = WindowPackageTracker()
  private var discoveredCameraPackages: Set<String> = emptySet()
  private var lastCameraDiscoveryMs: Long = 0L

  private var latestConfig = ZReachConfig()
  private var manualPaused = false
  private var currentPackage = ""

  private val actionReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
      when (intent?.action) {
        ACTION_TOGGLE_PAUSE -> toggleManualPause()
        ACTION_MOVE_PAD -> overlayManager.enterRepositionMode()
        ACTION_MINIMIZE_PAD -> overlayManager.toggleMinimized()
      }
    }
  }

  override fun onServiceConnected() {
    super.onServiceConnected()
    repository = ZReachRepository(this)
    foldMonitor = FoldStateMonitor(this)
    gestureDispatcher = GestureDispatcher(
      service = this,
      shouldPassThroughAt = { x, y -> overlayManager.isPointOverActivePad(x, y) },
      safeGestureAnchorFor = { x, y -> overlayManager.safeGestureAnchorFor(x, y) },
      isPadActivelyTouching = { overlayManager.isPadActivelyTouching() },
      onTemporaryTouchPassThrough = { passThrough ->
        overlayManager.setTemporaryTouchPassThrough(passThrough)
      },
    )
    overlayManager = MouseOverlayManager(
      service = this,
      gestureDispatcher = gestureDispatcher,
      onPersistPosition = { xPct, yPct, landscape, pillSide ->
        serviceScope.launch {
          repository.updateConfig { cfg ->
            if (landscape && cfg.separateLandscapePosition) {
              cfg.copy(
                padPositionPreset = PadPositionPreset.CUSTOM,
                landscapePadXPct = xPct,
                landscapePadYPct = yPct,
                collapsedPillSide = pillSide,
              )
            } else {
              cfg.copy(
                padPositionPreset = PadPositionPreset.CUSTOM,
                padXPct = xPct,
                padYPct = yPct,
                collapsedPillSide = pillSide,
              )
            }
          }
        }
      },
      onOpenAppSettings = {
        startActivity(
          Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
          },
        )
      },
    )

    foldMonitor.start()
    refreshDiscoveredCameraPackages(force = true)
    registerActionReceiver()
    ensureNotificationChannel()

    ZReachRuntimeBus.updateRuntimeStatus {
      it.copy(serviceConnected = true, manualPaused = manualPaused)
    }

    serviceScope.launch {
      combine(repository.configFlow, foldMonitor.snapshot) { config, snapshot ->
        config to snapshot
      }.collectLatest { (config, snapshot) ->
        latestConfig = config
        overlayManager.updateScreenGeometry(
          widthPx = snapshot.widthPx,
          heightPx = snapshot.heightPx,
          landscape = snapshot.isLandscape,
          displayDensity = snapshot.density,
        )
        overlayManager.applyConfig(config)
        evaluateAndApplyVisibility()
      }
    }

    serviceScope.launch {
      ZReachRuntimeBus.commands.collectLatest { command ->
        when (command) {
          ServiceCommand.ToggleManualPause -> toggleManualPause()
          ServiceCommand.ToggleMinimizedPill -> overlayManager.toggleMinimized()
          ServiceCommand.EnterRepositionMode -> overlayManager.enterRepositionMode()
          ServiceCommand.CenterCursor -> overlayManager.centerCursor()
          ServiceCommand.SwapPadSide -> overlayManager.swapPadSide()
          ServiceCommand.ReattachOverlay -> {
            overlayManager.hide()
            foldMonitor.refresh()
            refreshDiscoveredCameraPackages(force = true)
            evaluateAndApplyVisibility()
          }
        }
      }
    }
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event == null || !::foldMonitor.isInitialized || !::overlayManager.isInitialized) return
    when (event.eventType) {
      AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
        foldMonitor.refresh()
        refreshDiscoveredCameraPackages(force = false)
        val snap = foldMonitor.snapshot.value
        windowPackageTracker.onWindowStateChanged(
          packageName = event.packageName?.toString().orEmpty(),
          className = event.className?.toString(),
          windowId = event.windowId,
          isFullScreen = event.isFullScreen,
          visibleWindows = readTrackedWindows(),
          screenWidthPx = snap.widthPx,
          screenHeightPx = snap.heightPx,
          selfPackage = packageName,
          isPackageBlocked = ::isPackageBlocked,
        )
        updateImeHeightFromWindows()
        evaluateAndApplyVisibility()
      }

      AccessibilityEvent.TYPE_WINDOWS_CHANGED -> {
        val snap = foldMonitor.snapshot.value
        windowPackageTracker.onWindowsChanged(
          visibleWindows = readTrackedWindows(),
          screenWidthPx = snap.widthPx,
          screenHeightPx = snap.heightPx,
          selfPackage = packageName,
          isPackageBlocked = ::isPackageBlocked,
        )
        updateImeHeightFromWindows()
        evaluateAndApplyVisibility()
      }
    }
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    foldMonitor.refresh()
  }

  override fun onInterrupt() {
    windowPackageTracker.reset()
    overlayManager.hide()
  }

  override fun onDestroy() {
    super.onDestroy()
    runCatching { unregisterReceiver(actionReceiver) }
    windowPackageTracker.reset()
    foldMonitor.stop()
    overlayManager.hide()
    clearStatusNotification()
    ZReachRuntimeBus.updateRuntimeStatus {
      it.copy(serviceConnected = false, overlayVisible = false)
    }
    serviceScope.cancel()
  }

  private fun refreshDiscoveredCameraPackages(force: Boolean) {
    val now = SystemClock.elapsedRealtime()
    if (!force && now - lastCameraDiscoveryMs < CAMERA_DISCOVERY_REFRESH_MS && discoveredCameraPackages.isNotEmpty()) {
      return
    }
    lastCameraDiscoveryMs = now
    discoveredCameraPackages = AppExclusionMatcher.discoverInstalledCameraPackages(packageManager, packageName)
  }

  private fun isPackageBlocked(pkg: String): Boolean {
    if (pkg.isBlank()) return false
    if (latestConfig.excludedPackages.any { it.equals(pkg, ignoreCase = true) }) {
      return true
    }
    return latestConfig.autoPauseCameraApps &&
      AppExclusionMatcher.isCameraPackage(pkg, discoveredCameraPackages)
  }

  private fun readTrackedWindows(): List<TrackedWindowInfo> {
    val liveWindows = runCatching { windows }.getOrNull().orEmpty()
    if (liveWindows.isEmpty()) return emptyList()
    val rect = Rect()
    return liveWindows.mapNotNull { win ->
      runCatching {
        val kind = when (win.type) {
          AccessibilityWindowInfo.TYPE_APPLICATION -> TrackedWindowKind.APPLICATION
          AccessibilityWindowInfo.TYPE_SYSTEM -> TrackedWindowKind.SYSTEM
          AccessibilityWindowInfo.TYPE_INPUT_METHOD -> TrackedWindowKind.INPUT_METHOD
          AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY -> TrackedWindowKind.ACCESSIBILITY_OVERLAY
          else -> TrackedWindowKind.OTHER
        }
        win.getBoundsInScreen(rect)
        val rootPkg = if (kind == TrackedWindowKind.APPLICATION) {
          runCatching {
            val root = win.root
            val pkg = root?.packageName?.toString()
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
              @Suppress("DEPRECATION")
              root?.recycle()
            }
            pkg
          }.getOrNull()
        } else {
          null
        }
        TrackedWindowInfo(
          windowId = win.id,
          kind = kind,
          rootPackageName = rootPkg,
          isFocused = win.isFocused,
          isActive = win.isActive,
          left = rect.left,
          top = rect.top,
          right = rect.right,
          bottom = rect.bottom,
        )
      }.getOrNull()
    }
  }

  private var lastTileVisible: Boolean? = null
  private var lastTilePaused: Boolean? = null
  private var lastTilePostureLabel: String? = null

  private fun toggleManualPause() {
    manualPaused = !manualPaused
    ZReachRuntimeBus.updateRuntimeStatus { it.copy(manualPaused = manualPaused) }
    evaluateAndApplyVisibility()
  }

  private fun evaluateAndApplyVisibility() {
    val snapshot = foldMonitor.snapshot.value
    windowPackageTracker.syncFromVisibleWindows(
      visibleWindows = readTrackedWindows(),
      screenWidthPx = snapshot.widthPx,
      screenHeightPx = snapshot.heightPx,
      selfPackage = packageName,
      isPackageBlocked = ::isPackageBlocked,
    )
    val exclusion = windowPackageTracker.evaluateActiveExclusion(
      excludedPackages = latestConfig.excludedPackages,
      autoPauseCameraApps = latestConfig.autoPauseCameraApps,
      discoveredCameraPackages = discoveredCameraPackages,
    )
    currentPackage = exclusion.displayPackage
    ZReachRuntimeBus.updateRuntimeStatus { status ->
      if (status.foregroundPackage == exclusion.displayPackage) {
        status
      } else {
        status.copy(foregroundPackage = exclusion.displayPackage)
      }
    }

    val identity = snapshot.deviceIdentity ?: DeviceIdentifier.fromAndroidBuild(this, snapshot)
    val effectiveFormFactor = FoldHeuristic.resolveFormFactor(snapshot, latestConfig.deviceFormFactorOverride)
    val posture = FoldHeuristic.classifyPosture(
      snapshot = snapshot,
      minUnfoldedWidthDp = latestConfig.minUnfoldedWidthDp,
      deviceFormFactorOverride = latestConfig.deviceFormFactorOverride,
    )
    val (shouldShow, reason) = FoldHeuristic.evaluateVisibility(
      config = latestConfig,
      posture = posture,
      snapshot = snapshot,
      manualPaused = manualPaused,
      inExcludedApp = exclusion.blocked,
      excludedReason = exclusion.reason,
    )

    ZReachRuntimeBus.updateFoldDiagnostics(
      FoldDiagnostics(
        snapshot = snapshot,
        posture = posture,
        overlayShouldShow = shouldShow,
        reason = reason,
        effectiveFormFactor = effectiveFormFactor,
        deviceIdentity = identity,
      ),
    )

    overlayManager.updateFoldPosture(posture)
    if (shouldShow) {
      overlayManager.show()
    } else {
      overlayManager.hide()
    }
    updateStatusNotification(posture.label, shouldShow, reason)
    if (
      lastTileVisible != shouldShow ||
      lastTilePaused != manualPaused ||
      lastTilePostureLabel != posture.label
    ) {
      lastTileVisible = shouldShow
      lastTilePaused = manualPaused
      lastTilePostureLabel = posture.label
      ZReachTileService.requestTileRefresh(this)
    }
  }

  private fun updateImeHeightFromWindows() {
    if (!::overlayManager.isInitialized) return
    val imeWindow = windows?.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
    if (imeWindow != null) {
      val rect = android.graphics.Rect()
      imeWindow.getBoundsInScreen(rect)
      overlayManager.updateKeyboardHeight(rect.height())
    } else {
      overlayManager.updateKeyboardHeight(0)
    }
  }

  private fun ensureNotificationChannel() {
    val nm = getSystemService(NotificationManager::class.java) ?: return
    val channel = NotificationChannel(
      CHANNEL_ID,
      getString(R.string.notification_channel_name),
      NotificationManager.IMPORTANCE_LOW,
    ).apply {
      description = getString(R.string.notification_channel_desc)
      setShowBadge(false)
    }
    nm.createNotificationChannel(channel)
  }

  private fun updateStatusNotification(postureLabel: String, overlayActive: Boolean, reason: String) {
    val nm = getSystemService(NotificationManager::class.java) ?: return
    if (!latestConfig.showStatusNotification || !latestConfig.enabled) {
      nm.cancel(NOTIFICATION_ID)
      return
    }

    val openIntent = PendingIntent.getActivity(
      this,
      0,
      Intent(this, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val pauseIntent = PendingIntent.getBroadcast(
      this,
      1,
      Intent(ACTION_TOGGLE_PAUSE).setPackage(packageName),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val moveIntent = PendingIntent.getBroadcast(
      this,
      2,
      Intent(ACTION_MOVE_PAD).setPackage(packageName),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val title = if (overlayActive) {
      "zReach Active • $postureLabel"
    } else {
      "zReach Standby • $postureLabel"
    }

    val builder = NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_qs_tile)
      .setContentTitle(title)
      .setContentText(reason)
      .setContentIntent(openIntent)
      .setOngoing(true)
      .setSilent(true)
      .addAction(
        0,
        if (manualPaused) "Resume" else "Pause",
        pauseIntent,
      )
      .addAction(
        0,
        "Move Pad",
        moveIntent,
      )

    runCatching { nm.notify(NOTIFICATION_ID, builder.build()) }
  }

  private fun clearStatusNotification() {
    getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
  }

  private fun registerActionReceiver() {
    val filter = IntentFilter().apply {
      addAction(ACTION_TOGGLE_PAUSE)
      addAction(ACTION_MOVE_PAD)
      addAction(ACTION_MINIMIZE_PAD)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      registerReceiver(actionReceiver, filter, RECEIVER_NOT_EXPORTED)
    } else {
      @Suppress("UnspecifiedRegisterReceiverFlag")
      registerReceiver(actionReceiver, filter)
    }
  }

  companion object {
    private const val CHANNEL_ID = "zreach_status"
    private const val NOTIFICATION_ID = 4207
    private const val CAMERA_DISCOVERY_REFRESH_MS = 60_000L
    const val ACTION_TOGGLE_PAUSE = "com.zreach.app.ACTION_TOGGLE_PAUSE"
    const val ACTION_MOVE_PAD = "com.zreach.app.ACTION_MOVE_PAD"
    const val ACTION_MINIMIZE_PAD = "com.zreach.app.ACTION_MINIMIZE_PAD"
  }
}
