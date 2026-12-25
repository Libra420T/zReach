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
import android.os.Build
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
 * handles IME avoidance, excluded app auto-pause, status notification controls, and gesture dispatch.
 */
@SuppressLint("AccessibilityPolicy")
class ZReachAccessibilityService : AccessibilityService() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private lateinit var repository: ZReachRepository
  private lateinit var foldMonitor: FoldStateMonitor
  private lateinit var gestureDispatcher: GestureDispatcher
  private lateinit var overlayManager: MouseOverlayManager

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
          ServiceCommand.ReattachOverlay -> {
            overlayManager.hide()
            foldMonitor.refresh()
            evaluateAndApplyVisibility()
          }
        }
      }
    }
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event == null) return
    when (event.eventType) {
      AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
        foldMonitor.refresh()
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isNotBlank() && pkg != packageName && pkg != "com.android.systemui") {
          currentPackage = pkg
          ZReachRuntimeBus.updateRuntimeStatus { it.copy(foregroundPackage = pkg) }
          evaluateAndApplyVisibility()
        }
        updateImeHeightFromWindows()
      }

      AccessibilityEvent.TYPE_WINDOWS_CHANGED -> {
        updateImeHeightFromWindows()
      }
    }
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    foldMonitor.refresh()
  }

  override fun onInterrupt() {
    overlayManager.hide()
  }

  override fun onDestroy() {
    super.onDestroy()
    runCatching { unregisterReceiver(actionReceiver) }
    foldMonitor.stop()
    overlayManager.hide()
    clearStatusNotification()
    ZReachRuntimeBus.updateRuntimeStatus {
      it.copy(serviceConnected = false, overlayVisible = false)
    }
    serviceScope.cancel()
  }

  private fun toggleManualPause() {
    manualPaused = !manualPaused
    ZReachRuntimeBus.updateRuntimeStatus { it.copy(manualPaused = manualPaused) }
    evaluateAndApplyVisibility()
  }

  private fun evaluateAndApplyVisibility() {
    val snapshot = foldMonitor.snapshot.value
    val identity = snapshot.deviceIdentity ?: DeviceIdentifier.fromAndroidBuild(this, snapshot)
    val effectiveFormFactor = FoldHeuristic.resolveFormFactor(snapshot, latestConfig.deviceFormFactorOverride)
    val posture = FoldHeuristic.classifyPosture(
      snapshot = snapshot,
      minUnfoldedWidthDp = latestConfig.minUnfoldedWidthDp,
      deviceFormFactorOverride = latestConfig.deviceFormFactorOverride,
    )
    val inExcludedApp = currentPackage.isNotBlank() && currentPackage in latestConfig.excludedPackages
    val (shouldShow, reason) = FoldHeuristic.evaluateVisibility(
      config = latestConfig,
      posture = posture,
      snapshot = snapshot,
      manualPaused = manualPaused,
      inExcludedApp = inExcludedApp,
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

    if (shouldShow) {
      overlayManager.show()
    } else {
      overlayManager.hide()
    }
    updateStatusNotification(posture.label, shouldShow, reason)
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
    const val ACTION_TOGGLE_PAUSE = "com.zreach.app.ACTION_TOGGLE_PAUSE"
    const val ACTION_MOVE_PAD = "com.zreach.app.ACTION_MOVE_PAD"
    const val ACTION_MINIMIZE_PAD = "com.zreach.app.ACTION_MINIMIZE_PAD"
  }
}
