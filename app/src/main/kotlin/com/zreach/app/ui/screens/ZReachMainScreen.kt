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
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import com.zreach.app.ui.components.SettingsSearchSheet
import com.zreach.app.ui.components.StatusPillBadge
import com.zreach.app.ui.tabs.FoldSystemTab
import com.zreach.app.ui.tabs.GesturesTab
import com.zreach.app.ui.tabs.OverviewTab
import com.zreach.app.ui.tabs.PadStyleTab
import com.zreach.app.ui.theme.StatusGood
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs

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
  onAutoTuneForDevice: () -> Unit = {},
) {
  val pagerState = rememberPagerState(
    initialPage = selectedTab.ordinal,
    pageCount = { SettingsTab.entries.size },
  )
  val currentSelectedTab by rememberUpdatedState(selectedTab)
  var programmaticTargetPage by remember { mutableStateOf<Int?>(null) }
  var showSearchSheet by remember { mutableStateOf(false) }

  LaunchedEffect(selectedTab) {
    val target = selectedTab.ordinal
    if (pagerState.currentPage != target || pagerState.settledPage != target) {
      programmaticTargetPage = target
      try {
        if (abs(pagerState.currentPage - target) > 1) {
          pagerState.scrollToPage(target)
        } else {
          pagerState.animateScrollToPage(target)
        }
      } finally {
        programmaticTargetPage = null
      }
    }
  }

  LaunchedEffect(pagerState) {
    snapshotFlow { pagerState.settledPage }
      .distinctUntilChanged()
      .collect { settled ->
        if (programmaticTargetPage == null) {
          val settledTab = SettingsTab.entries[settled]
          if (settledTab != currentSelectedTab) {
            onSelectTab(settledTab)
          }
        }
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
        onOpenSearch = { showSearchSheet = true },
      )

      // Expressive Pill Segmented Tab Bar
      PillSegmentedTabBar(
        selectedTab = selectedTab,
        onSelectTab = onSelectTab,
        icons = tabIcons,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
      )

      // Swipeable Tab Content
      HorizontalPager(
        state = pagerState,
        beyondViewportPageCount = SettingsTab.entries.size - 1,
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
            onOpenPermissionsTab = { onSelectTab(SettingsTab.FOLD_SYSTEM) },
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
            foldDiagnostics = foldDiagnostics,
            onUpdateConfig = onUpdateConfig,
            onServiceCommand = onServiceCommand,
            onAutoTuneForDevice = onAutoTuneForDevice,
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

  if (showSearchSheet) {
    SettingsSearchSheet(
      onNavigateToTab = onSelectTab,
      onDismiss = { showSearchSheet = false },
    )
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
  onOpenSearch: () -> Unit,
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
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Mini round thumb-mouse brand badge
    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.primaryContainer,
      modifier = Modifier.size(42.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        val accent = Color(config.padAccentColorArgb)
        Canvas(modifier = Modifier.size(26.dp)) {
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

    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      modifier = Modifier
        .size(38.dp)
        .clip(CircleShape)
        .clickable(onClick = onOpenSearch),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Rounded.Search,
          contentDescription = "Find Option",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(19.dp),
        )
      }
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
