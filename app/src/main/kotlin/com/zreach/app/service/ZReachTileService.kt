package com.zreach.app.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.zreach.app.MainActivity
import com.zreach.app.data.PermissionHealthChecker
import com.zreach.app.data.ServiceCommand
import com.zreach.app.data.ZReachRepository
import com.zreach.app.data.ZReachRuntimeBus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Quick Settings Tile so users can toggle zReach on/off directly from Samsung One UI Quick Settings.
 */
class ZReachTileService : TileService() {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  override fun onStartListening() {
    super.onStartListening()
    refreshTile()
  }

  override fun onClick() {
    super.onClick()
    val a11yEnabled = PermissionHealthChecker.isAccessibilityServiceEnabled(this)
    if (!a11yEnabled) {
      val intent = Intent(this, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val pi = android.app.PendingIntent.getActivity(
          this,
          101,
          intent,
          android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        startActivityAndCollapse(pi)
      } else {
        @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
        startActivityAndCollapse(intent)
      }
      return
    }

    val status = ZReachRuntimeBus.runtimeStatus.value
    if (status.serviceConnected) {
      ZReachRuntimeBus.sendCommand(ServiceCommand.ToggleManualPause)
    } else {
      scope.launch {
        val repo = ZReachRepository(this@ZReachTileService)
        val current = repo.configFlow.first()
        repo.setConfig(current.copy(enabled = !current.enabled))
      }
    }
    refreshTile()
  }

  override fun onDestroy() {
    super.onDestroy()
    scope.cancel()
  }

  private fun refreshTile() {
    val tile = qsTile ?: return
    val a11yEnabled = PermissionHealthChecker.isAccessibilityServiceEnabled(this)
    val runtime = ZReachRuntimeBus.runtimeStatus.value
    val diagnostics = ZReachRuntimeBus.foldDiagnostics.value

    if (!a11yEnabled) {
      tile.state = Tile.STATE_INACTIVE
      tile.label = "zReach"
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        tile.subtitle = "Setup needed"
      }
    } else if (runtime.manualPaused) {
      tile.state = Tile.STATE_INACTIVE
      tile.label = "zReach"
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        tile.subtitle = "Paused"
      }
    } else {
      tile.state = if (runtime.overlayVisible) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
      tile.label = "zReach"
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        tile.subtitle = diagnostics.posture.badgeText
      }
    }
    tile.updateTile()
  }

  companion object {
    fun requestTileRefresh(context: Context) {
      val appCtx = context.applicationContext
      runCatching {
        requestListeningState(appCtx, ComponentName(appCtx, ZReachTileService::class.java))
      }
    }
  }
}
