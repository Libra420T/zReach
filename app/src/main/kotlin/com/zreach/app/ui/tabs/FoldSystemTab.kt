package com.zreach.app.ui.tabs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AppBlocking
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DevicesFold
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zreach.app.BuildConfig
import com.zreach.app.data.ServiceCommand
import com.zreach.app.model.AppThemeMode
import com.zreach.app.model.DeviceFormFactor
import com.zreach.app.model.FoldDiagnostics
import com.zreach.app.model.KeyboardBehavior
import com.zreach.app.model.OverlayWindowMode
import com.zreach.app.model.PermissionHealth
import com.zreach.app.model.ServiceRuntimeStatus
import com.zreach.app.model.ZReachConfig
import com.zreach.app.ui.InstalledAppEntry
import com.zreach.app.ui.components.ExpressiveSettingCard
import com.zreach.app.ui.components.PillChoiceGroup
import com.zreach.app.ui.components.PillSwitchRow
import com.zreach.app.ui.components.SliderWithPillBadge
import com.zreach.app.ui.components.StatusPillBadge
import com.zreach.app.ui.theme.StatusAlert
import com.zreach.app.ui.theme.StatusGood
import com.zreach.app.ui.theme.StatusWarn

@Composable
fun FoldSystemTab(
  config: ZReachConfig,
  runtimeStatus: ServiceRuntimeStatus,
  permissionHealth: PermissionHealth,
  installedApps: List<InstalledAppEntry>,
  onUpdateConfig: ((ZReachConfig) -> ZReachConfig) -> Unit,
  onServiceCommand: (ServiceCommand) -> Unit,
  onOpenAccessibilitySettings: () -> Unit,
  onOpenAppInfoSettings: () -> Unit,
  onOpenOverlaySettings: () -> Unit,
  onRequestBatteryOptimization: () -> Unit,
  onRequestNotifications: () -> Unit,
  onOpenPermissionOnboarding: () -> Unit,
  onLoadInstalledApps: () -> Unit,
  onToggleExcludedPackage: (String) -> Unit,
  onExportJson: () -> String,
  onImportJson: (String) -> Result<Unit>,
  onResetDefaults: () -> Unit,
  modifier: Modifier = Modifier,
  foldDiagnostics: FoldDiagnostics = FoldDiagnostics(),
  onAutoTuneForDevice: () -> Unit = {},
) {
  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val isWide = maxWidth >= 660.dp
    val bottomClearance = (config.padDiameterDp + 72f).dp.coerceAtLeast(200.dp)
    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomClearance),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      if (isWide) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            PermissionsCard(
              permissionHealth = permissionHealth,
              onOpenAccessibilitySettings = onOpenAccessibilitySettings,
              onOpenAppInfoSettings = onOpenAppInfoSettings,
              onOpenOverlaySettings = onOpenOverlaySettings,
              onRequestBatteryOptimization = onRequestBatteryOptimization,
              onRequestNotifications = onRequestNotifications,
              onOpenPermissionOnboarding = onOpenPermissionOnboarding,
            )
            DeviceIdentityCard(
              config = config,
              foldDiagnostics = foldDiagnostics,
              onUpdateConfig = onUpdateConfig,
              onAutoTuneForDevice = onAutoTuneForDevice,
            )
            OverlayEngineCard(
              config = config,
              runtimeStatus = runtimeStatus,
              foldDiagnostics = foldDiagnostics,
              onUpdateConfig = onUpdateConfig,
              onServiceCommand = onServiceCommand,
            )
          }
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            FoldAndKeyboardCard(
              config = config,
              installedApps = installedApps,
              onUpdateConfig = onUpdateConfig,
              onLoadInstalledApps = onLoadInstalledApps,
              onToggleExcludedPackage = onToggleExcludedPackage,
            )
            ThemeAndBackupCard(
              config = config,
              onUpdateConfig = onUpdateConfig,
              onExportJson = onExportJson,
              onImportJson = onImportJson,
              onResetDefaults = onResetDefaults,
            )
          }
        }
      } else {
        PermissionsCard(
          permissionHealth = permissionHealth,
          onOpenAccessibilitySettings = onOpenAccessibilitySettings,
          onOpenAppInfoSettings = onOpenAppInfoSettings,
          onOpenOverlaySettings = onOpenOverlaySettings,
          onRequestBatteryOptimization = onRequestBatteryOptimization,
          onRequestNotifications = onRequestNotifications,
          onOpenPermissionOnboarding = onOpenPermissionOnboarding,
        )
        DeviceIdentityCard(
          config = config,
          foldDiagnostics = foldDiagnostics,
          onUpdateConfig = onUpdateConfig,
          onAutoTuneForDevice = onAutoTuneForDevice,
        )
        OverlayEngineCard(
          config = config,
          runtimeStatus = runtimeStatus,
          foldDiagnostics = foldDiagnostics,
          onUpdateConfig = onUpdateConfig,
          onServiceCommand = onServiceCommand,
        )
        FoldAndKeyboardCard(
          config = config,
          installedApps = installedApps,
          onUpdateConfig = onUpdateConfig,
          onLoadInstalledApps = onLoadInstalledApps,
          onToggleExcludedPackage = onToggleExcludedPackage,
        )
        ThemeAndBackupCard(
          config = config,
          onUpdateConfig = onUpdateConfig,
          onExportJson = onExportJson,
          onImportJson = onImportJson,
          onResetDefaults = onResetDefaults,
        )
      }
    }
  }
}

@Composable
private fun DeviceIdentityCard(
  config: ZReachConfig,
  foldDiagnostics: FoldDiagnostics,
  onUpdateConfig: ((ZReachConfig) -> ZReachConfig) -> Unit,
  onAutoTuneForDevice: () -> Unit,
) {
  val identity = foldDiagnostics.deviceIdentity
  val effectiveFormFactor = foldDiagnostics.effectiveFormFactor
  var tunedBanner by remember { mutableStateOf<String?>(null) }

  ExpressiveSettingCard(
    title = "Detected Hardware & Form Factor",
    subtitle = identity.notes.ifBlank {
      "Universal brand, hardware & model recognition for foldables & tablets"
    },
    icon = Icons.Rounded.DevicesFold,
    trailingBadge = {
      StatusPillBadge(
        text = identity.confidence.label,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      )
    },
  ) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = "${identity.brandDisplay} • ${identity.modelDisplay}",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        val codes = listOfNotNull(
          identity.modelCode.takeIf { it.isNotBlank() }?.let { "Model: $it" },
          identity.deviceCode.takeIf { it.isNotBlank() }?.let { "Device: $it" },
          identity.hardware.ifBlank { identity.board }.takeIf { it.isNotBlank() }?.let { "HW: $it" },
        ).joinToString(" • ")
        if (codes.isNotBlank()) {
          Text(
            text = codes,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        val sensorText = if (identity.hasHingeSensor) "Hinge sensor detected" else "Single-panel / geometry sensor"
        Text(
          text = "Active Type: ${effectiveFormFactor.label} • $sensorText • Android SDK ${identity.sdkInt}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }

    Text(
      text = "Form Factor Override",
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
      fontWeight = FontWeight.SemiBold,
    )
    PillChoiceGroup(
      options = DeviceFormFactor.entries,
      selected = config.deviceFormFactorOverride,
      labelProvider = { it.shortLabel },
      selectedDescription = config.deviceFormFactorOverride.description,
      onSelect = { mode ->
        tunedBanner = null
        onUpdateConfig { it.copy(deviceFormFactorOverride = mode) }
      },
    )

    FilledTonalButton(
      onClick = {
        onAutoTuneForDevice()
        tunedBanner = "Calibrated pad size, cursor speed & threshold for ${identity.brandDisplay} ${effectiveFormFactor.shortLabel}"
      },
      shape = CircleShape,
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "Auto-Tune: ${identity.brandDisplay} ${effectiveFormFactor.shortLabel}",
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        fontWeight = FontWeight.SemiBold,
      )
    }

    if (!tunedBanner.isNullOrBlank()) {
      StatusPillBadge(
        text = tunedBanner!!,
        containerColor = StatusGood.copy(alpha = 0.18f),
        contentColor = StatusGood,
      )
    }
  }
}

@Composable
private fun OverlayEngineCard(
  config: ZReachConfig,
  runtimeStatus: ServiceRuntimeStatus,
  foldDiagnostics: FoldDiagnostics,
  onUpdateConfig: ((ZReachConfig) -> ZReachConfig) -> Unit,
  onServiceCommand: (ServiceCommand) -> Unit,
) {
  val inStandby = runtimeStatus.serviceConnected &&
    !runtimeStatus.overlayVisible &&
    !foldDiagnostics.overlayShouldShow

  ExpressiveSettingCard(
    title = "Overlay Window Engine",
    subtitle = "Select how the floating thumb pad renders across Android devices & split screens",
    icon = Icons.Rounded.Layers,
    trailingBadge = {
      val (bg, fg, label) = when {
        !runtimeStatus.serviceConnected -> Triple(StatusWarn.copy(alpha = 0.2f), StatusWarn, "Service Off")
        runtimeStatus.overlayVisible -> Triple(StatusGood.copy(alpha = 0.2f), StatusGood, runtimeStatus.activeOverlayType)
        inStandby -> Triple(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, "Standby")
        else -> Triple(StatusAlert.copy(alpha = 0.2f), StatusAlert, "Not Attached")
      }
      StatusPillBadge(text = label, containerColor = bg, contentColor = fg)
    },
  ) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = when {
            !runtimeStatus.serviceConnected ->
              "Accessibility Service disabled • Enable zReach above to attach overlay"
            runtimeStatus.overlayVisible ->
              "Pad Window: ${if (runtimeStatus.padAttached) "Attached ✓" else "Not attached"}  •  Cursor: ${if (runtimeStatus.cursorAttached) "Attached ✓" else "Not attached"}"
            inStandby ->
              "Standby (${foldDiagnostics.reason}) • Selected: ${config.overlayWindowMode.label}"
            else ->
              "Pad Window: ${if (runtimeStatus.padAttached) "Attached ✓" else "Not attached"}  •  Cursor: ${if (runtimeStatus.cursorAttached) "Attached ✓" else "Not attached"}"
          },
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.Medium,
        )
        if (!runtimeStatus.overlayError.isNullOrBlank() && !inStandby) {
          Text(
            text = "Last error: ${runtimeStatus.overlayError}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    }

    PillChoiceGroup(
      options = OverlayWindowMode.entries,
      selected = config.overlayWindowMode,
      labelProvider = { it.label },
      onSelect = { mode -> onUpdateConfig { it.copy(overlayWindowMode = mode) } },
    )
    Text(
      text = config.overlayWindowMode.description,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    if (runtimeStatus.serviceConnected) {
      FilledTonalButton(
        onClick = { onServiceCommand(ServiceCommand.ReattachOverlay) },
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(if (inStandby) "Refresh Overlay State" else "Re-attach Floating Overlay")
      }
    }
  }
}

@Composable
private fun PermissionsCard(
  permissionHealth: PermissionHealth,
  onOpenAccessibilitySettings: () -> Unit,
  onOpenAppInfoSettings: () -> Unit,
  onOpenOverlaySettings: () -> Unit,
  onRequestBatteryOptimization: () -> Unit,
  onRequestNotifications: () -> Unit,
  onOpenPermissionOnboarding: () -> Unit,
) {
  var showRestrictedGuide by remember { mutableStateOf(!permissionHealth.accessibilityEnabled) }

  ExpressiveSettingCard(
    title = "Permissions & Device Setup",
    subtitle = "Required permissions for foldables, flips & tablets",
    icon = Icons.Rounded.Security,
    trailingBadge = {
      StatusPillBadge(
        text = if (permissionHealth.fullyOptimized) "All Ready" else if (permissionHealth.coreReady) "Core Ready" else "Setup Needed",
        containerColor = if (permissionHealth.coreReady) StatusGood.copy(alpha = 0.2f) else StatusWarn.copy(alpha = 0.2f),
        contentColor = if (permissionHealth.coreReady) StatusGood else StatusWarn,
      )
    },
  ) {
    if (!permissionHealth.fullyOptimized) {
      Button(
        onClick = onOpenPermissionOnboarding,
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Allow All Missing Permissions", fontWeight = FontWeight.SemiBold)
      }
    }

    PermissionItemRow(
      icon = Icons.Rounded.AccessibilityNew,
      title = "Accessibility Service",
      subtitle = "Required to show the overlay and dispatch cursor clicks, drags & scrolls",
      granted = permissionHealth.accessibilityEnabled,
      actionLabel = if (permissionHealth.accessibilityEnabled) "Manage" else "Enable",
      onClick = onOpenAccessibilitySettings,
    )

    // Helpful Android 13–17 Restricted Settings walkthrough for sideloaded APKs
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .clickable { showRestrictedGuide = !showRestrictedGuide },
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Android 13–17 Sideloaded APK Tip",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
          )
          Icon(
            imageVector = if (showRestrictedGuide) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
          )
        }
        AnimatedVisibility(visible = showRestrictedGuide) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "If Android grays out Accessibility because you installed the APK directly from GitHub:\n" +
                "1. Tap 'Open App Info' below\n" +
                "2. Tap the ⋮ menu in the top-right corner\n" +
                "3. Select 'Allow restricted settings'\n" +
                "4. Return and enable zReach Thumb Mouse.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            OutlinedButton(
              onClick = onOpenAppInfoSettings,
              shape = CircleShape,
            ) {
              Text("Open App Info")
            }
          }
        }
      }
    }

    PermissionItemRow(
      icon = Icons.Rounded.Layers,
      title = "Display Over Other Apps",
      subtitle = "Recommended for consistent overlay layering across split-screen & desktop windows",
      granted = permissionHealth.overlayGranted,
      actionLabel = if (permissionHealth.overlayGranted) "Granted" else "Allow",
      onClick = onOpenOverlaySettings,
    )

    PermissionItemRow(
      icon = Icons.Rounded.BatteryChargingFull,
      title = "Unrestricted Battery",
      subtitle = "Prevents OEM battery savers (One UI, Pixel, ColorOS, HyperOS) from sleeping zReach",
      granted = permissionHealth.ignoringBatteryOptimizations,
      actionLabel = if (permissionHealth.ignoringBatteryOptimizations) "Unrestricted" else "Exempt",
      onClick = onRequestBatteryOptimization,
    )

    PermissionItemRow(
      icon = Icons.Rounded.NotificationsActive,
      title = "Status Notification",
      subtitle = "Shows Pause & Move Pad quick controls in your notification shade",
      granted = permissionHealth.notificationsGranted,
      actionLabel = if (permissionHealth.notificationsGranted) "Allowed" else "Allow",
      onClick = onRequestNotifications,
    )

    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = "Tip: Pull down your Galaxy Quick Settings shade, tap Edit (✎), and add the \"zReach Mouse\" tile for 1-tap toggling anytime.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(14.dp),
      )
    }
  }
}

@Composable
private fun PermissionItemRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  granted: Boolean,
  actionLabel: String,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
        contentDescription = null,
        tint = if (granted) StatusGood else MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(24.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.bodyLarge,
          fontWeight = FontWeight.Medium,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (granted) {
        FilledTonalButton(onClick = onClick, shape = CircleShape) {
          Text(actionLabel)
        }
      } else {
        Button(onClick = onClick, shape = CircleShape) {
          Text(actionLabel)
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoldAndKeyboardCard(
  config: ZReachConfig,
  installedApps: List<InstalledAppEntry>,
  onUpdateConfig: ((ZReachConfig) -> ZReachConfig) -> Unit,
  onLoadInstalledApps: () -> Unit,
  onToggleExcludedPackage: (String) -> Unit,
) {
  var showExcludedSheet by remember { mutableStateOf(false) }

  ExpressiveSettingCard(
    title = "Foldable Tuning & Smart Behavior",
    subtitle = "Adjust fold detection threshold, keyboard handling, and app exclusions",
    icon = Icons.Rounded.DevicesFold,
  ) {
    val widthPresets = listOf(480, 540, 600)
    PillChoiceGroup(
      options = widthPresets,
      selected = widthPresets.firstOrNull { kotlin.math.abs(it - config.minUnfoldedWidthDp) < 8 } ?: -1,
      labelProvider = { dp ->
        when (dp) {
          480 -> "Compact (480 dp)"
          540 -> "Foldable (540 dp)"
          else -> "Tablet (600 dp)"
        }
      },
      onSelect = { dp -> onUpdateConfig { it.copy(minUnfoldedWidthDp = dp) } },
    )
    SliderWithPillBadge(
      title = "Unfolded Inner Width Threshold",
      subtitle = "Display smallest-width dp considered unfolded (Book foldables default: 540 dp)",
      valueText = "${config.minUnfoldedWidthDp} dp",
      value = config.minUnfoldedWidthDp.toFloat(),
      valueRange = 460f..700f,
      stepSize = 10f,
      valueFormatter = { "${it.toInt()} dp" },
      onValueChange = { dp -> onUpdateConfig { it.copy(minUnfoldedWidthDp = dp.toInt()) } },
    )
    PillSwitchRow(
      title = "Enable in Landscape Rotation",
      subtitle = "Keep round thumb pad visible when rotating your foldable or tablet",
      checked = config.allowInLandscape,
      onCheckedChange = { allow -> onUpdateConfig { it.copy(allowInLandscape = allow) } },
    )
    PillSwitchRow(
      title = "Dock Below Hinge in Tabletop Mode",
      subtitle = "Keep thumb pad in the lower screen half when folded halfway",
      checked = config.flexAutoDockLowerHalf,
      onCheckedChange = { dock -> onUpdateConfig { it.copy(flexAutoDockLowerHalf = dock) } },
    )

    Text(
      text = "When Keyboard Opens",
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
      fontWeight = FontWeight.SemiBold,
    )
    PillChoiceGroup(
      options = KeyboardBehavior.entries,
      selected = config.keyboardBehavior,
      labelProvider = { it.label },
      selectedDescription = config.keyboardBehavior.description,
      onSelect = { kb -> onUpdateConfig { it.copy(keyboardBehavior = kb) } },
    )

    PillSwitchRow(
      title = "Persistent Control Notification",
      subtitle = "Show status, Pause, and Move Pad quick actions in notification shade",
      checked = config.showStatusNotification,
      onCheckedChange = { show -> onUpdateConfig { it.copy(showStatusNotification = show) } },
    )

    PillSwitchRow(
      title = "Auto-Pause in Any Camera App",
      subtitle = "Automatically block & hide the thumb pad whenever any OEM or 3rd-party camera app is active",
      checked = config.autoPauseCameraApps,
      onCheckedChange = { blockCameras -> onUpdateConfig { it.copy(autoPauseCameraApps = blockCameras) } },
    )

    Surface(
      shape = RoundedCornerShape(22.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .clickable {
          onLoadInstalledApps()
          showExcludedSheet = true
        },
    ) {
      Row(
        modifier = Modifier.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.AppBlocking,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Auto-Pause in Excluded Apps",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
          )
          Text(
            text = if (config.autoPauseCameraApps) {
              "Stays hidden even across notifications, taskbar & split-screen; cameras auto-blocked"
            } else {
              "Pause zReach automatically while selected apps are open"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        StatusPillBadge(
          text = if (config.autoPauseCameraApps) {
            "${config.excludedPackages.size} + Cam"
          } else {
            "${config.excludedPackages.size} apps"
          },
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }
    }
  }

  if (showExcludedSheet) {
    var query by remember { mutableStateOf("") }
    ModalBottomSheet(
      onDismissRequest = { showExcludedSheet = false },
      shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "Excluded Apps (${config.excludedPackages.size})",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
          )
          if (config.excludedPackages.isNotEmpty()) {
            TextButton(onClick = { onUpdateConfig { it.copy(excludedPackages = emptySet()) } }) {
              Text("Clear All")
            }
          }
        }
        if (config.autoPauseCameraApps) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "Camera protection is ON — all stock and third-party camera apps are automatically paused without needing selection.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
          }
        }
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          label = { Text("Filter apps") },
          shape = CircleShape,
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        val filtered = remember(installedApps, query) {
          if (query.isBlank()) installedApps
          else installedApps.filter {
            it.label.contains(query, ignoreCase = true) ||
              it.packageName.contains(query, ignoreCase = true)
          }
        }
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 380.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          items(filtered, key = { it.packageName }) { app ->
            val checked = app.packageName in config.excludedPackages
            val autoCamera = app.isCameraApp && config.autoPauseCameraApps
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surfaceContainer,
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .clickable(enabled = !autoCamera || checked) {
                  onToggleExcludedPackage(app.packageName)
                },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Checkbox(
                  checked = checked || autoCamera,
                  enabled = !autoCamera || checked,
                  onCheckedChange = { onToggleExcludedPackage(app.packageName) },
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(app.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                  Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (autoCamera) {
                  StatusPillBadge(
                    text = "Camera",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ThemeAndBackupCard(
  config: ZReachConfig,
  onUpdateConfig: ((ZReachConfig) -> ZReachConfig) -> Unit,
  onExportJson: () -> String,
  onImportJson: (String) -> Result<Unit>,
  onResetDefaults: () -> Unit,
) {
  var showExportDialog by remember { mutableStateOf(false) }
  var showImportDialog by remember { mutableStateOf(false) }
  var showResetConfirm by remember { mutableStateOf(false) }
  var importText by remember { mutableStateOf("") }
  var importError by remember { mutableStateOf<String?>(null) }
  var backupStatusNote by remember { mutableStateOf<String?>(null) }

  ExpressiveSettingCard(
    title = "Appearance, Backup & Reset",
    subtitle = "Material 3 theme, dynamic wallpaper colors, and JSON profile backup",
    icon = Icons.Rounded.Palette,
  ) {
    Text(
      text = "App Theme",
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
      fontWeight = FontWeight.SemiBold,
    )
    PillChoiceGroup(
      options = AppThemeMode.entries,
      selected = config.themeMode,
      labelProvider = { it.label },
      onSelect = { mode -> onUpdateConfig { it.copy(themeMode = mode) } },
    )
    PillSwitchRow(
      title = "Material You Dynamic Colors",
      subtitle = "Adapt app accents from your device wallpaper palette",
      checked = config.useDynamicColors,
      onCheckedChange = { dyn -> onUpdateConfig { it.copy(useDynamicColors = dyn) } },
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FilledTonalButton(
        onClick = {
          backupStatusNote = null
          showExportDialog = true
        },
        shape = CircleShape,
        modifier = Modifier.weight(1f),
      ) {
        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Export")
      }
      FilledTonalButton(
        onClick = {
          backupStatusNote = null
          importText = ""
          importError = null
          showImportDialog = true
        },
        shape = CircleShape,
        modifier = Modifier.weight(1f),
      ) {
        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Import")
      }
    }

    OutlinedButton(
      onClick = { showResetConfirm = true },
      shape = CircleShape,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Icon(
        Icons.Rounded.RestartAlt,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.error,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "Reset All Settings to Defaults",
        color = MaterialTheme.colorScheme.error,
      )
    }

    if (!backupStatusNote.isNullOrBlank()) {
      StatusPillBadge(
        text = backupStatusNote!!,
        containerColor = StatusGood.copy(alpha = 0.18f),
        contentColor = StatusGood,
      )
    }

    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    FilledTonalButton(
      onClick = {
        runCatching {
          uriHandler.openUri("https://github.com/Libra420T/zReach/releases")
        }
      },
      shape = CircleShape,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text("Check GitHub Releases (v${BuildConfig.VERSION_NAME})")
    }

    Text(
      text = "zReach v${BuildConfig.VERSION_NAME} • Built for Galaxy Z Fold, Foldables & Tablets",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }

  if (showExportDialog) {
    val exported = remember(config) { onExportJson() }
    val context = androidx.compose.ui.platform.LocalContext.current
    AlertDialog(
      onDismissRequest = { showExportDialog = false },
      title = { Text("Export zReach JSON") },
      text = {
        OutlinedTextField(
          value = exported,
          onValueChange = {},
          readOnly = true,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 260.dp),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            context.getSystemService(android.content.ClipboardManager::class.java)
              ?.setPrimaryClip(android.content.ClipData.newPlainText("zReach Config", exported))
            backupStatusNote = "Configuration JSON copied to clipboard ✓"
            showExportDialog = false
          },
          shape = CircleShape,
        ) {
          Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
          Text("  Copy JSON")
        }
      },
      dismissButton = {
        TextButton(onClick = { showExportDialog = false }) { Text("Close") }
      },
    )
  }

  if (showImportDialog) {
    AlertDialog(
      onDismissRequest = { showImportDialog = false },
      title = { Text("Import zReach JSON") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = importText,
            onValueChange = {
              importText = it
              importError = null
            },
            label = { Text("Paste exported JSON") },
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 140.dp, max = 260.dp),
          )
          if (importError != null) {
            Text(
              text = importError!!,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val res = onImportJson(importText)
            if (res.isSuccess) {
              backupStatusNote = "Imported JSON settings ✓"
              showImportDialog = false
            } else {
              importError = "Invalid zReach JSON configuration."
            }
          },
          shape = CircleShape,
        ) {
          Text("Import")
        }
      },
      dismissButton = {
        TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
      },
    )
  }

  if (showResetConfirm) {
    AlertDialog(
      onDismissRequest = { showResetConfirm = false },
      title = { Text("Reset zReach settings?") },
      text = { Text("This restores default thumb pad size, position, colors, gestures, and foldable rules.") },
      confirmButton = {
        Button(
          onClick = {
            onResetDefaults()
            backupStatusNote = "Default settings restored ✓"
            showResetConfirm = false
          },
          shape = CircleShape,
        ) {
          Text("Reset")
        }
      },
      dismissButton = {
        TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
      },
    )
  }
}
