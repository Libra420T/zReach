package com.zreach.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DevicesFold
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zreach.app.data.ServiceCommand
import com.zreach.app.model.FoldDiagnostics
import com.zreach.app.model.PadPositionPreset
import com.zreach.app.model.PermissionHealth
import com.zreach.app.model.ServiceRuntimeStatus
import com.zreach.app.model.ZReachConfig
import com.zreach.app.model.ZReachPreset
import com.zreach.app.ui.InstalledAppEntry
import com.zreach.app.ui.SettingsTab
import com.zreach.app.ui.components.PermissionOnboardingSheet
import com.zreach.app.ui.components.PillSegmentedTabBar
import com.zreach.app.ui.components.StatusPillBadge
import com.zreach.app.ui.tabs.FoldSystemTab
import com.zreach.app.ui.tabs.GesturesTab
import com.zreach.app.ui.tabs.OverviewTab
import com.zreach.app.ui.tabs.PadStyleTab
import com.zreach.app.ui.theme.StatusGood
import kotlinx.coroutines.launch

@Composable
fun ZReachMainScreen(
  config: ZReachConfig,
  runtimeStatus: ServiceRuntimeStatus,
  foldDiagnostics: FoldDiagnostics,
  permissionHealth: PermissionHealth,
  shouldShowPermissionOnboarding: Boolean,
  installedApps: List<InstalledAppEntry>,
  selectedTab: SettingsTab,
  onSelectTab: (SettingsTab) -> Unit,
  onUpdateConfig: ((ZReachConfig) -> ZReachConfig) -> Unit,
  onApplyPreset: (ZReachPreset) -> Unit,
  onApplyPositionPreset: (PadPositionPreset) -> Unit,
  onServiceCommand: (ServiceCommand) -> Unit,
  onAllowAllPermissions: () -> Unit,
  onDismissPermissionOnboarding: () -> Unit,
  onOpenPermissionOnboarding: () -> Unit,
  onOpenAccessibilitySettings: () -> Unit,
  onOpenAppInfoSettings: () -> Unit,
  onOpenOverlaySettings: () -> Unit,
  onRequestBatteryOptimization: () -> Unit,
  onRequestNotifications: () -> Unit,
  onLoadInstalledApps: () -> Unit,
  onToggleExcludedPackage: (String) -> Unit,
  onExportJson: () -> String,
  onImportJson: (String) -> Result<Unit>,
  onResetDefaults: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val pagerState = rememberPagerState(
    initialPage = selectedTab.ordinal,
    pageCount = { SettingsTab.entries.size },
  )
  val scope = rememberCoroutineScope()

  LaunchedEffect(selectedTab) {
    if (pagerState.currentPage != selectedTab.ordinal) {
      pagerState.animateScrollToPage(selectedTab.ordinal)
    }
  }
  LaunchedEffect(pagerState.currentPage) {
    val pageTab = SettingsTab.entries[pagerState.currentPage]
    if (pageTab != selectedTab) {
      onSelectTab(pageTab)
    }
  }

  val tabIcons = mapOf(
    SettingsTab.OVERVIEW to Icons.Rounded.SpaceDashboard,
    SettingsTab.PAD_STYLE to Icons.Rounded.Mouse,
    SettingsTab.GESTURES to Icons.Rounded.TouchApp,
    SettingsTab.FOLD_SYSTEM to Icons.Rounded.Tune,
  )

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      // Modern Expressive Top Header
      ZReachTopHeader(
        config = config,
        runtimeStatus = runtimeStatus,
        foldDiagnostics = foldDiagnostics,
        onToggleEnabled = { onUpdateConfig { it.copy(enabled = !it.enabled) } },
        onTogglePill = { onServiceCommand(ServiceCommand.ToggleMinimizedPill) },
      )

      // Expressive Pill Segmented Tab Bar
      PillSegmentedTabBar(
        selectedTab = selectedTab,
        onSelectTab = { tab ->
          onSelectTab(tab)
          scope.launch { pagerState.animateScrollToPage(tab.ordinal) }
        },
        icons = tabIcons,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
      )

      // Swipeable Tab Content
      HorizontalPager(
        state = pagerState,
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
      ) { pageIndex ->
        when (SettingsTab.entries[pageIndex]) {
          SettingsTab.OVERVIEW -> OverviewTab(
            config = config,
            runtimeStatus = runtimeStatus,
            foldDiagnostics = foldDiagnostics,
            permissionHealth = permissionHealth,
            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            onOpenPermissionsTab = {
              onSelectTab(SettingsTab.FOLD_SYSTEM)
              scope.launch { pagerState.animateScrollToPage(SettingsTab.FOLD_SYSTEM.ordinal) }
            },
            onSelectActivationMode = { mode -> onUpdateConfig { it.copy(activationMode = mode) } },
            onApplyPreset = onApplyPreset,
            onServiceCommand = onServiceCommand,
          )

          SettingsTab.PAD_STYLE -> PadStyleTab(
            config = config,
            onUpdateConfig = onUpdateConfig,
            onApplyPositionPreset = onApplyPositionPreset,
          )

          SettingsTab.GESTURES -> GesturesTab(
            config = config,
            onUpdateConfig = onUpdateConfig,
          )

          SettingsTab.FOLD_SYSTEM -> FoldSystemTab(
            config = config,
            runtimeStatus = runtimeStatus,
            permissionHealth = permissionHealth,
            installedApps = installedApps,
            onUpdateConfig = onUpdateConfig,
            onServiceCommand = onServiceCommand,
            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            onOpenAppInfoSettings = onOpenAppInfoSettings,
            onOpenOverlaySettings = onOpenOverlaySettings,
            onRequestBatteryOptimization = onRequestBatteryOptimization,
            onRequestNotifications = onRequestNotifications,
            onOpenPermissionOnboarding = onOpenPermissionOnboarding,
            onLoadInstalledApps = onLoadInstalledApps,
            onToggleExcludedPackage = onToggleExcludedPackage,
            onExportJson = onExportJson,
            onImportJson = onImportJson,
            onResetDefaults = onResetDefaults,
          )
        }
      }
    }
  }

  if (shouldShowPermissionOnboarding) {
    PermissionOnboardingSheet(
      permissionHealth = permissionHealth,
      onAllowAll = onAllowAllPermissions,
      onRequestNotifications = onRequestNotifications,
      onRequestBattery = onRequestBatteryOptimization,
      onRequestOverlay = onOpenOverlaySettings,
      onRequestAccessibility = onOpenAccessibilitySettings,
      onOpenAppInfo = onOpenAppInfoSettings,
      onDismiss = onDismissPermissionOnboarding,
    )
  }
}

@Composable
private fun ZReachTopHeader(
  config: ZReachConfig,
  runtimeStatus: ServiceRuntimeStatus,
  foldDiagnostics: FoldDiagnostics,
  onToggleEnabled: () -> Unit,
  onTogglePill: () -> Unit,
) {
  val powerBg by animateColorAsState(
    targetValue = if (config.enabled) {
      MaterialTheme.colorScheme.primary
    } else {
      MaterialTheme.colorScheme.surfaceContainerHigh
    },
    label = "powerBg",
  )
  val powerFg by animateColorAsState(
    targetValue = if (config.enabled) {
      MaterialTheme.colorScheme.onPrimary
    } else {
      MaterialTheme.colorScheme.onSurfaceVariant
    },
    label = "powerFg",
  )

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 18.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // Mini round thumb-mouse brand badge
    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.primaryContainer,
      modifier = Modifier.size(44.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        val accent = Color(config.padAccentColorArgb)
        Canvas(modifier = Modifier.size(28.dp)) {
          val r = size.minDimension * 0.44f
          drawCircle(
            color = accent,
            radius = r,
            style = Stroke(width = 2.4.dp.toPx()),
          )
          val cx = size.width * 0.42f
          val cy = size.height * 0.34f
          val p = Path().apply {
            moveTo(cx, cy)
            lineTo(cx, cy + 10.dp.toPx())
            lineTo(cx + 3.2.dp.toPx(), cy + 7.5.dp.toPx())
            lineTo(cx + 6.4.dp.toPx(), cy + 7.2.dp.toPx())
            close()
          }
          drawPath(p, color = accent)
        }
      }
    }

    Column(modifier = Modifier.weight(1f)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "zReach",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.ExtraBold,
          color = MaterialTheme.colorScheme.onBackground,
        )
        StatusPillBadge(
          text = foldDiagnostics.posture.badgeText,
          containerColor = if (foldDiagnostics.posture.isUnfolded) {
            StatusGood.copy(alpha = 0.18f)
          } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
          },
          contentColor = if (foldDiagnostics.posture.isUnfolded) {
            StatusGood
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
          icon = Icons.Rounded.DevicesFold,
        )
      }
      Text(
        text = when {
          !runtimeStatus.serviceConnected -> "Enable Accessibility to launch overlay"
          runtimeStatus.overlayVisible -> "Active • ${runtimeStatus.activeOverlayType}"
          foldDiagnostics.overlayShouldShow && !runtimeStatus.overlayError.isNullOrBlank() -> "Overlay error — check Fold & System"
          foldDiagnostics.overlayShouldShow -> "Attaching overlay..."
          else -> "Service ready • Standby"
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    if (runtimeStatus.serviceConnected && config.collapsedPillEnabled && foldDiagnostics.overlayShouldShow) {
      Surface(
        shape = CircleShape,
        color = if (runtimeStatus.minimizedToPill) {
          MaterialTheme.colorScheme.secondaryContainer
        } else {
          MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = Modifier
          .clip(CircleShape)
          .clickable(onClick = onTogglePill),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = if (runtimeStatus.minimizedToPill) Icons.Rounded.OpenInFull else Icons.Rounded.VerticalAlignBottom,
            contentDescription = if (runtimeStatus.minimizedToPill) "Expand Pad" else "Pill Mode",
            tint = if (runtimeStatus.minimizedToPill) {
              MaterialTheme.colorScheme.onSecondaryContainer
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = if (runtimeStatus.minimizedToPill) "Expand" else "Pill",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (runtimeStatus.minimizedToPill) {
              MaterialTheme.colorScheme.onSecondaryContainer
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
          )
        }
      }
    }

    // Master On/Off Expressive Pill Button
    Surface(
      shape = CircleShape,
      color = powerBg,
      modifier = Modifier
        .clip(CircleShape)
        .clickable(onClick = onToggleEnabled),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.PowerSettingsNew,
          contentDescription = null,
          tint = powerFg,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = if (config.enabled) "ON" else "OFF",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = powerFg,
        )
      }
    }
  }
}
