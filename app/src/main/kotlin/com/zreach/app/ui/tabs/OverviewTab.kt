package com.zreach.app.ui.tabs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.DevicesFold
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zreach.app.data.ServiceCommand
import com.zreach.app.model.ActivationMode
import com.zreach.app.model.FoldDiagnostics
import com.zreach.app.model.FoldPosture
import com.zreach.app.model.PermissionHealth
import com.zreach.app.model.ServiceRuntimeStatus
import com.zreach.app.model.ZReachConfig
import com.zreach.app.model.ZReachPreset
import com.zreach.app.model.ZReachPresets
import com.zreach.app.ui.components.ExpressiveSettingCard
import com.zreach.app.ui.components.InteractivePadSandboxCard
import com.zreach.app.ui.components.PillChoiceGroup
import com.zreach.app.ui.components.StatusPillBadge
import com.zreach.app.ui.theme.StatusAlert
import com.zreach.app.ui.theme.StatusGood
import com.zreach.app.ui.theme.StatusWarn
import kotlin.math.roundToInt

@Composable
fun OverviewTab(
  config: ZReachConfig,
  runtimeStatus: ServiceRuntimeStatus,
  foldDiagnostics: FoldDiagnostics,
  permissionHealth: PermissionHealth,
  onOpenAccessibilitySettings: () -> Unit,
  onOpenPermissionsTab: () -> Unit,
  onSelectActivationMode: (ActivationMode) -> Unit,
  onApplyPreset: (ZReachPreset) -> Unit,
  onServiceCommand: (ServiceCommand) -> Unit,
  modifier: Modifier = Modifier,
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
      // Setup prompt banner when Accessibility Service isn't enabled yet
      AnimatedVisibility(visible = !permissionHealth.accessibilityEnabled) {
        Surface(
          shape = RoundedCornerShape(28.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Accessibility Service Required",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                  text = "zReach uses Android Accessibility to render the floating thumb pad over all apps and inject clicks, drags, and scrolls.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = onOpenAccessibilitySettings,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.error,
                  contentColor = MaterialTheme.colorScheme.onError,
                ),
              ) {
                Icon(
                  imageVector = Icons.Rounded.AccessibilityNew,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Enable zReach",
                  fontWeight = FontWeight.SemiBold,
                )
              }
              FilledTonalButton(
                onClick = onOpenPermissionsTab,
                shape = CircleShape,
              ) {
                Text("Permission Guide")
              }
            }
          }
        }
      }

      // Overlay Error Alert if window attachment failed
      AnimatedVisibility(visible = runtimeStatus.serviceConnected && foldDiagnostics.overlayShouldShow && (!runtimeStatus.overlayVisible || runtimeStatus.overlayError != null)) {
        Surface(
          shape = RoundedCornerShape(24.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.WarningAmber,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Overlay Not Attached",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
              Text(
                text = runtimeStatus.overlayError ?: "Try switching Overlay Window Mode in Fold & System or tapping Re-attach.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
            FilledTonalButton(
              onClick = { onServiceCommand(ServiceCommand.ReattachOverlay) },
              shape = CircleShape,
            ) {
              Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Retry")
            }
          }
        }
      }

      if (isWide) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(16.dp),
          verticalAlignment = Alignment.Top,
        ) {
          FoldTelemetryCard(
            config = config,
            runtimeStatus = runtimeStatus,
            foldDiagnostics = foldDiagnostics,
            onSelectActivationMode = onSelectActivationMode,
            onServiceCommand = onServiceCommand,
            modifier = Modifier.weight(1f),
          )
          InteractivePadSandboxCard(
            config = config,
            modifier = Modifier.weight(1f),
          )
        }
        PresetsCard(onApplyPreset = onApplyPreset)
      } else {
        FoldTelemetryCard(
          config = config,
          runtimeStatus = runtimeStatus,
          foldDiagnostics = foldDiagnostics,
          onSelectActivationMode = onSelectActivationMode,
          onServiceCommand = onServiceCommand,
        )
        InteractivePadSandboxCard(config = config)
        PresetsCard(onApplyPreset = onApplyPreset)
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoldTelemetryCard(
  config: ZReachConfig,
  runtimeStatus: ServiceRuntimeStatus,
  foldDiagnostics: FoldDiagnostics,
  onSelectActivationMode: (ActivationMode) -> Unit,
  onServiceCommand: (ServiceCommand) -> Unit,
  modifier: Modifier = Modifier,
) {
  val snap = foldDiagnostics.snapshot
  val posture = foldDiagnostics.posture

  ExpressiveSettingCard(
    title = "Fold Posture & Trigger Rule",
    subtitle = foldDiagnostics.reason,
    icon = Icons.Rounded.DevicesFold,
    modifier = modifier,
    trailingBadge = {
      val (bg, fg, label) = when {
        !runtimeStatus.serviceConnected -> Triple(StatusWarn.copy(alpha = 0.2f), StatusWarn, posture.badgeText)
        runtimeStatus.overlayVisible -> Triple(StatusGood.copy(alpha = 0.2f), StatusGood, "Pad Live")
        foldDiagnostics.overlayShouldShow -> Triple(StatusAlert.copy(alpha = 0.2f), StatusAlert, "Detached")
        else -> Triple(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant, posture.badgeText)
      }
      StatusPillBadge(
        text = label,
        containerColor = bg,
        contentColor = fg,
      )
    },
  ) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        FoldDiagramGraphic(
          posture = posture,
          accent = Color(config.padAccentColorArgb),
          modifier = Modifier.size(width = 76.dp, height = 58.dp),
        )
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = posture.label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "${snap.widthDp.roundToInt()} × ${snap.heightDp.roundToInt()} dp  •  Ratio ${"%.2f".format(snap.aspectRatio)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          val overlayInfo = if (runtimeStatus.overlayVisible) {
            runtimeStatus.activeOverlayType
          } else {
            "Threshold ≥ ${config.minUnfoldedWidthDp} dp"
          }
          val hingeText = snap.hingeAngleDegrees?.let { "Hinge ${it.roundToInt()}°" }
            ?: if (snap.hasHingeSensor) "Hinge sensor ready" else "Geometry detect"
          Text(
            text = "$hingeText • $overlayInfo",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    val identity = foldDiagnostics.deviceIdentity
    val hwText = listOfNotNull(
      identity.deviceCode.takeIf { it.isNotBlank() }?.let { "codename: $it" },
      identity.hardware.ifBlank { identity.board }.takeIf { it.isNotBlank() }?.let { "hw: $it" },
      "API ${identity.sdkInt}",
    ).joinToString(" • ")
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${identity.brandDisplay} • ${identity.modelDisplay}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "${foldDiagnostics.effectiveFormFactor.label} • $hwText",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        StatusPillBadge(
          text = foldDiagnostics.effectiveFormFactor.shortLabel,
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
      }
    }

    Text(
      text = "Activation Mode",
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
      fontWeight = FontWeight.SemiBold,
    )
    PillChoiceGroup(
      options = ActivationMode.entries,
      selected = config.activationMode,
      labelProvider = { it.label },
      selectedDescription = config.activationMode.description,
      onSelect = onSelectActivationMode,
    )

    if (runtimeStatus.serviceConnected) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilledTonalButton(
          onClick = { onServiceCommand(ServiceCommand.ToggleManualPause) },
          shape = CircleShape,
        ) {
          Icon(
            imageVector = if (runtimeStatus.manualPaused) Icons.Rounded.PlayCircle else Icons.Rounded.PauseCircle,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (runtimeStatus.manualPaused) "Resume" else "Pause")
        }
        FilledTonalButton(
          onClick = { onServiceCommand(ServiceCommand.EnterRepositionMode) },
          shape = CircleShape,
        ) {
          Icon(Icons.Rounded.OpenWith, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Move Pad")
        }
        FilledTonalButton(
          onClick = { onServiceCommand(ServiceCommand.ToggleMinimizedPill) },
          shape = CircleShape,
        ) {
          Icon(Icons.Rounded.VerticalAlignBottom, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (runtimeStatus.minimizedToPill) "Expand" else "Pill Mode")
        }
        FilledTonalButton(
          onClick = { onServiceCommand(ServiceCommand.CenterCursor) },
          shape = CircleShape,
        ) {
          Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Center")
        }
        FilledTonalButton(
          onClick = { onServiceCommand(ServiceCommand.SwapPadSide) },
          shape = CircleShape,
        ) {
          Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Swap Side")
        }
      }
    }
  }
}

@Composable
private fun FoldDiagramGraphic(
  posture: FoldPosture,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  val frameColor = MaterialTheme.colorScheme.onSurfaceVariant
  val fillColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    when (posture) {
      FoldPosture.FOLDED_COVER -> {
        val cw = w * 0.42f
        val left = (w - cw) * 0.5f
        drawRoundRect(
          color = fillColor,
          topLeft = Offset(left, 4f),
          size = Size(cw, h - 8f),
          cornerRadius = CornerRadius(12f, 12f),
        )
        drawRoundRect(
          color = frameColor,
          topLeft = Offset(left, 4f),
          size = Size(cw, h - 8f),
          cornerRadius = CornerRadius(12f, 12f),
          style = Stroke(width = 3f),
        )
      }

      FoldPosture.HALF_OPEN_TABLETOP -> {
        drawRoundRect(
          color = fillColor,
          topLeft = Offset(8f, 4f),
          size = Size(w - 16f, h - 8f),
          cornerRadius = CornerRadius(14f, 14f),
        )
        drawRoundRect(
          color = frameColor,
          topLeft = Offset(8f, 4f),
          size = Size(w - 16f, h - 8f),
          cornerRadius = CornerRadius(14f, 14f),
          style = Stroke(width = 3f),
        )
        drawLine(accent, Offset(8f, h * 0.5f), Offset(w - 8f, h * 0.5f), strokeWidth = 3.5f)
        drawCircle(accent, radius = 8f, center = Offset(w * 0.72f, h * 0.74f))
      }

      else -> {
        drawRoundRect(
          color = fillColor,
          topLeft = Offset(4f, 4f),
          size = Size(w - 8f, h - 8f),
          cornerRadius = CornerRadius(14f, 14f),
        )
        drawRoundRect(
          color = frameColor,
          topLeft = Offset(4f, 4f),
          size = Size(w - 8f, h - 8f),
          cornerRadius = CornerRadius(14f, 14f),
          style = Stroke(width = 3f),
        )
        drawLine(
          color = frameColor.copy(alpha = 0.45f),
          start = Offset(w * 0.5f, 6f),
          end = Offset(w * 0.5f, h - 6f),
          strokeWidth = 2f,
        )
        drawCircle(accent, radius = 9f, center = Offset(w * 0.75f, h * 0.68f))
      }
    }
  }
}

@Composable
private fun PresetsCard(onApplyPreset: (ZReachPreset) -> Unit) {
  ExpressiveSettingCard(
    title = "Quick Fold Profiles",
    subtitle = "One-tap starter layouts tuned for different hands and postures",
    icon = Icons.Rounded.AutoAwesome,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      ZReachPresets.all.forEach { preset ->
        val sample = preset.transform(ZReachConfig())
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
          modifier = Modifier
            .width(196.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable { onApplyPreset(preset) },
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = preset.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
              )
              Canvas(modifier = Modifier.size(width = 26.dp, height = 14.dp)) {
                drawCircle(
                  color = Color(sample.padFillColorArgb),
                  radius = 6.dp.toPx(),
                  center = Offset(7.dp.toPx(), size.height * 0.5f),
                )
                drawCircle(
                  color = Color(sample.padAccentColorArgb),
                  radius = 6.dp.toPx(),
                  center = Offset(7.dp.toPx(), size.height * 0.5f),
                  style = Stroke(width = 1.5.dp.toPx()),
                )
                drawCircle(
                  color = Color(sample.cursorColorArgb),
                  radius = 5.5.dp.toPx(),
                  center = Offset(19.dp.toPx(), size.height * 0.5f),
                )
              }
            }
            Text(
              text = preset.subtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              minLines = 2,
              maxLines = 2,
            )
          }
        }
      }
    }
  }
}
