package com.zreach.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import com.zreach.app.ui.ZReachViewModel
import com.zreach.app.ui.ZReachViewModelFactory
import com.zreach.app.ui.screens.ZReachMainScreen
import com.zreach.app.ui.theme.ZReachTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  private val viewModel: ZReachViewModel by viewModels {
    ZReachViewModelFactory(application)
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    // Collect WindowInfoTracker FoldingFeature changes while Activity is started
    lifecycleScopeLaunchFoldTracker()

    setContent {
      val config by viewModel.config.collectAsStateWithLifecycle()
      val runtimeStatus by viewModel.runtimeStatus.collectAsStateWithLifecycle()
      val foldDiagnostics by viewModel.foldDiagnostics.collectAsStateWithLifecycle()
      val permissionHealth by viewModel.permissionHealth.collectAsStateWithLifecycle()
      val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
      val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()

      val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
      ) {
        viewModel.refreshPermissions()
      }

      LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissions()
      }

      LaunchedEffect(Unit) {
        viewModel.refreshPermissions()
      }

      ZReachTheme(
        themeMode = config.themeMode,
        dynamicColor = config.useDynamicColors,
      ) {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          ZReachMainScreen(
            config = config,
            runtimeStatus = runtimeStatus,
            foldDiagnostics = foldDiagnostics,
            permissionHealth = permissionHealth,
            installedApps = installedApps,
            selectedTab = selectedTab,
            onSelectTab = viewModel::selectTab,
            onUpdateConfig = viewModel::updateConfig,
            onApplyPreset = viewModel::applyPreset,
            onApplyPositionPreset = viewModel::applyPositionPreset,
            onServiceCommand = viewModel::sendServiceCommand,
            onOpenAccessibilitySettings = ::openAccessibilitySettings,
            onOpenAppInfoSettings = ::openAppInfoSettings,
            onOpenOverlaySettings = ::openOverlaySettings,
            onRequestBatteryOptimization = ::requestIgnoreBatteryOptimizations,
            onRequestNotifications = {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
              } else {
                openAppInfoSettings()
              }
            },
            onLoadInstalledApps = viewModel::loadInstalledAppsIfNeeded,
            onToggleExcludedPackage = viewModel::toggleExcludedPackage,
            onExportJson = viewModel::exportConfigJson,
            onImportJson = viewModel::importConfigJson,
            onResetDefaults = viewModel::resetToDefaults,
          )
        }
      }
    }
  }

  private fun lifecycleScopeLaunchFoldTracker() {
    val tracker = WindowInfoTracker.getOrCreate(this)
    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) {
        tracker.windowLayoutInfo(this@MainActivity).collect { layoutInfo ->
          val features = layoutInfo.displayFeatures.filterIsInstance<FoldingFeature>()
          viewModel.updateFoldingFeatures(features)
        }
      }
    }
  }

  private fun openAccessibilitySettings() {
    runCatching {
      startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }
  }

  private fun openAppInfoSettings() {
    runCatching {
      startActivity(
        Intent(
          Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
          Uri.fromParts("package", packageName, null),
        ),
      )
    }
  }

  private fun openOverlaySettings() {
    runCatching {
      startActivity(
        Intent(
          Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
          Uri.parse("package:$packageName"),
        ),
      )
    }
  }

  @SuppressLint("BatteryLife")
  private fun requestIgnoreBatteryOptimizations() {
    runCatching {
      startActivity(
        Intent(
          Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
          Uri.parse("package:$packageName"),
        ),
      )
    }.onFailure {
      runCatching {
        startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
      }
    }
  }
}
