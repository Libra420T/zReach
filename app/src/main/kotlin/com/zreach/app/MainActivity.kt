package com.zreach.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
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
import com.zreach.app.data.PermissionHealthChecker
import com.zreach.app.ui.ZReachViewModel
import com.zreach.app.ui.ZReachViewModelFactory
import com.zreach.app.ui.screens.ZReachMainScreen
import com.zreach.app.ui.theme.ZReachTheme
import kotlinx.coroutines.launch

private enum class PermissionPromptStep {
  NOTIFICATIONS,
  BATTERY,
  OVERLAY,
  ACCESSIBILITY,
}

class MainActivity : ComponentActivity() {
  private val viewModel: ZReachViewModel by viewModels {
    ZReachViewModelFactory(application)
  }

  private var guidedPermissionFlowActive = false
  private val promptedPermissionSteps = mutableSetOf<PermissionPromptStep>()
  private var lastGuidedDispatchMs = 0L

  private val notificationPermissionLauncher = registerForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) {
    viewModel.refreshPermissions()
    if (guidedPermissionFlowActive) {
      window.decorView.post {
        advanceGuidedPermissions(forceImmediate = true)
      }
    }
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
      val shouldShowPermissionOnboarding by viewModel.shouldShowPermissionOnboarding.collectAsStateWithLifecycle()
      val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
      val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()

      LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissions()
        if (guidedPermissionFlowActive) {
          advanceGuidedPermissions()
        }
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
            shouldShowPermissionOnboarding = shouldShowPermissionOnboarding,
            installedApps = installedApps,
            selectedTab = selectedTab,
            onSelectTab = viewModel::selectTab,
            onUpdateConfig = viewModel::updateConfig,
            onApplyPreset = viewModel::applyPreset,
            onApplyPositionPreset = viewModel::applyPositionPreset,
            onAutoTuneForDevice = viewModel::applyOptimalSettingsForDetectedDevice,
            onServiceCommand = viewModel::sendServiceCommand,
            onAllowAllPermissions = ::startGuidedAllPermissions,
            onDismissPermissionOnboarding = {
              guidedPermissionFlowActive = false
              viewModel.dismissPermissionOnboarding()
            },
            onOpenPermissionOnboarding = {
              viewModel.openPermissionOnboarding()
            },
            onOpenAccessibilitySettings = ::openAccessibilitySettings,
            onOpenAppInfoSettings = ::openAppInfoSettings,
            onOpenOverlaySettings = ::openOverlaySettings,
            onRequestBatteryOptimization = ::requestIgnoreBatteryOptimizations,
            onRequestNotifications = ::requestNotificationPermission,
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

  private fun startGuidedAllPermissions() {
    viewModel.openPermissionOnboarding()
    guidedPermissionFlowActive = true
    promptedPermissionSteps.clear()
    advanceGuidedPermissions(forceImmediate = true)
  }

  private fun advanceGuidedPermissions(forceImmediate: Boolean = false) {
    if (!guidedPermissionFlowActive) return
    val now = SystemClock.elapsedRealtime()
    if (!forceImmediate && (now - lastGuidedDispatchMs) < 350L) return

    val health = PermissionHealthChecker.check(this)
    if (health.fullyOptimized) {
      guidedPermissionFlowActive = false
      viewModel.markPermissionPromptSeen()
      viewModel.refreshPermissions()
      return
    }

    val nextStep = when {
      !health.notificationsGranted &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        PermissionPromptStep.NOTIFICATIONS !in promptedPermissionSteps -> PermissionPromptStep.NOTIFICATIONS

      !health.ignoringBatteryOptimizations &&
        PermissionPromptStep.BATTERY !in promptedPermissionSteps -> PermissionPromptStep.BATTERY

      !health.overlayGranted &&
        PermissionPromptStep.OVERLAY !in promptedPermissionSteps -> PermissionPromptStep.OVERLAY

      !health.accessibilityEnabled &&
        PermissionPromptStep.ACCESSIBILITY !in promptedPermissionSteps -> PermissionPromptStep.ACCESSIBILITY

      else -> null
    }

    if (nextStep == null) {
      guidedPermissionFlowActive = false
      return
    }

    promptedPermissionSteps += nextStep
    lastGuidedDispatchMs = now

    when (nextStep) {
      PermissionPromptStep.NOTIFICATIONS -> requestNotificationPermission()
      PermissionPromptStep.BATTERY -> requestIgnoreBatteryOptimizations()
      PermissionPromptStep.OVERLAY -> openOverlaySettings()
      PermissionPromptStep.ACCESSIBILITY -> openAccessibilitySettings()
    }
  }

  private fun requestNotificationPermission() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else {
      openAppInfoSettings()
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
