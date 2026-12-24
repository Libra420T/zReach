package com.zreach.app.ui.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zreach.app.model.AccelerationCurve
import com.zreach.app.model.CursorStyle
import com.zreach.app.model.EdgeSide
import com.zreach.app.model.PadPositionPreset
import com.zreach.app.model.PadVisualStyle
import com.zreach.app.model.ZReachConfig
import com.zreach.app.model.ZReachPresets
import com.zreach.app.ui.components.ActionSelectorPillRow
import com.zreach.app.ui.components.ColorSwatchRow
import com.zreach.app.ui.components.ExpressiveSettingCard
import com.zreach.app.ui.components.PillChoiceGroup
import com.zreach.app.ui.components.PillSwitchRow
import com.zreach.app.ui.components.SliderWithPillBadge
import kotlin.math.roundToInt

@Composable
fun PadStyleTab(
  config: ZReachConfig,
  onUpdateConfig: ((ZReachConfig) -> ZReachConfig) -> Unit,
  onApplyPositionPreset: (PadPositionPreset) -> Unit,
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
      if (isWide) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            PositionCard(config, onUpdateConfig, onApplyPositionPreset)
            SizeSensitivityCard(config, onUpdateConfig)
          }
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            OpacityFadeCard(config, onUpdateConfig)
            ColorsAndStyleCard(config, onUpdateConfig)
          }
        }
      } else {
        PositionCard(config, onUpdateConfig, onApplyPositionPreset)
        SizeSensitivityCard(config, onUpdateConfig)
        OpacityFadeCard(config, onUpdateConfig)
        ColorsAndStyleCard(config, onUpdateConfig)
      }
    }
  }
}

@Composable
private fun PositionCard(
  config: ZReachConfig,
  onUpdateConfig: ((ZReachConfig) -> ZReachConfig) -> Unit,
  onApplyPositionPreset: (PadPositionPreset) -> Unit,
) {
  ExpressiveSettingCard(
    title = "Thumb Pad Position",
    subtitle = "Anchor to a reachable thumb zone or drag freely on screen",
    icon = Icons.Rounded.OpenWith,
  ) {
    PillChoiceGroup(
      options = PadPositionPreset.entries.filter { it != PadPositionPreset.CUSTOM },
      selected = config.padPositionPreset,
      labelProvider = { it.label },
      onSelect = onApplyPositionPreset,
    )
    SliderWithPillBadge(
      title = "Horizontal Position (X)",
      valueText = "${(config.padXPct * 100).roundToInt()}%",
      value = config.padXPct,
      valueRange = 0.08f..0.92f,
      valueFormatter = { "${(it * 100).roundToInt()}%" },
      onValueChange = { x ->
        onUpdateConfig { it.copy(padXPct = x, padPositionPreset = PadPositionPreset.CUSTOM) }
      },
    )
    SliderWithPillBadge(
      title = "Vertical Position (Y)",
      valueText = "${(config.padYPct * 100).roundToInt()}%",
      value = config.padYPct,
      valueRange = 0.12f..0.90f,
      valueFormatter = { "${(it * 100).roundToInt()}%" },
      onValueChange = { y ->
        onUpdateConfig { it.copy(padYPct = y, padPositionPreset = PadPositionPreset.CUSTOM) }
      },
    )
    SliderWithPillBadge(
      title = "Screen Edge Margin",
      valueText = "${config.padEdgeMarginDp.roundToInt()} dp",
      value = config.padEdgeMarginDp,
      valueRange = 0f..40f,
      valueFormatter = { "${it.roundToInt()} dp" },
      onValueChange = { margin -> onUpdateConfig { it.copy(padEdgeMarginDp = margin) } },
    )
    PillSwitchRow(
      title = "Lock Pad Position",
      subtitle = "Prevent accidental pad movement while dragging",
      checked = config.lockPadPosition,
      onCheckedChange = { locked -> onUpdateConfig { it.copy(lockPadPosition = locked) } },
    )
    PillSwitchRow(
      title = "Snap to Screen Edges",
      subtitle = "Magnetically align pad cleanly along left or right edge",
      checked = config.snapPadToEdges,
      onCheckedChange = { snap -> onUpdateConfig { it.copy(snapPadToEdges = snap) } },
    )
    PillSwitchRow(
      title = "Separate Landscape Position",
      subtitle = "Remember distinct thumb coordinates in landscape rotation",
      checked = config.separateLandscapePosition,
      onCheckedChange = { sep -> onUpdateConfig { it.copy(separateLandscapePosition = sep) } },
    )
    PillSwitchRow(
      title = "Collapsible Edge Pill Handle",
      subtitle = "Allow minimizing the round pad into an unobtrusive side pill",
      checked = config.collapsedPillEnabled,
      onCheckedChange = { en -> onUpdateConfig { it.copy(collapsedPillEnabled = en) } },
    )
    if (config.collapsedPillEnabled) {
      Text(
        text = "Collapsed Pill Dock Side",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
      )
      PillChoiceGroup(
        options = EdgeSide.entries,
        selected = config.collapsedPillSide,
        labelProvider = { it.label },
        onSelect = { side -> onUpdateConfig { it.copy(collapsedPillSide = side) } },
      )
    }
  }
}

@Composable
private fun SizeSensitivityCard(
  config: ZReachConfig,
  onUpdateConfig: ((ZReachConfig) -> ZReachConfig) -> Unit,
) {
  ExpressiveSettingCard(
    title = "Size, Cursor & Tracking",
    subtitle = "Tune pad diameter and pointer reach across the 8\" display",
    icon = Icons.Rounded.AspectRatio,
  ) {
    SliderWithPillBadge(
      title = "Thumb Pad Diameter",
      valueText = "${config.padDiameterDp.roundToInt()} dp",
      value = config.padDiameterDp,
      valueRange = 96f..260f,
      valueFormatter = { "${it.roundToInt()} dp" },
      onValueChange = { d -> onUpdateConfig { it.copy(padDiameterDp = d) } },
    )
    SliderWithPillBadge(
      title = "Cursor Size",
      valueText = "${config.cursorSizeDp.roundToInt()} dp",
      value = config.cursorSizeDp,
      valueRange = 14f..56f,
      valueFormatter = { "${it.roundToInt()} dp" },
      onValueChange = { s -> onUpdateConfig { it.copy(cursorSizeDp = s) } },
    )
    SliderWithPillBadge(
      title = "Cursor Speed / Sensitivity",
      valueText = "${"%.2f".format(config.cursorSpeed)}x",
      value = config.cursorSpeed,
      valueRange = 0.5f..4.5f,
      valueFormatter = { "${"%.2f".format(it)}x" },
      onValueChange = { speed -> onUpdateConfig { it.copy(cursorSpeed = speed) } },
    )
    Text(
      text = "Pointer Acceleration Curve",
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
      fontWeight = FontWeight.SemiBold,
    )
    PillChoiceGroup(
      options = AccelerationCurve.entries,
      selected = config.accelerationCurve,
      labelProvider = { it.label },
      onSelect = { curve -> onUpdateConfig { it.copy(accelerationCurve = curve) } },
    )
    SliderWithPillBadge(
      title = "Tap Movement Deadzone",
      subtitle = "Ignores tiny thumb wobble during clicks",
      valueText = "${config.tapSlopDp.roundToInt()} dp",
      value = config.tapSlopDp,
      valueRange = 2f..18f,
      valueFormatter = { "${it.roundToInt()} dp" },
      onValueChange = { slop -> onUpdateConfig { it.copy(tapSlopDp = slop) } },
    )
    PillSwitchRow(
      title = "Rim Continuous Glide",
      subtitle = "Hold thumb near the outer ring to keep gliding across wide screens",
      checked = config.edgeGlideEnabled,
      onCheckedChange = { glide -> onUpdateConfig { it.copy(edgeGlideEnabled = glide) } },
    )
    if (config.edgeGlideEnabled) {
      SliderWithPillBadge(
        title = "Edge Glide Speed",
        valueText = "${"%.2f".format(config.edgeGlideSpeed)}x",
        value = config.edgeGlideSpeed,
        valueRange = 0.4f..2.6f,
        valueFormatter = { "${"%.2f".format(it)}x" },
        onValueChange = { spd -> onUpdateConfig { it.copy(edgeGlideSpeed = spd) } },
      )
    }
  }
}

@Composable
private fun OpacityFadeCard(
  config: ZReachConfig,
  onUpdateConfig: ((ZReachConfig) -> ZReachConfig) -> Unit,
) {
  ExpressiveSettingCard(
    title = "Opacity & Idle Auto-Fade",
    subtitle = "Blend seamlessly over content and protect your AMOLED display",
    icon = Icons.Rounded.BlurOn,
  ) {
    SliderWithPillBadge(
      title = "Active Pad Opacity",
      valueText = "${(config.padActiveOpacity * 100).roundToInt()}%",
      value = config.padActiveOpacity,
      valueRange = 0.15f..1.0f,
      valueFormatter = { "${(it * 100).roundToInt()}%" },
      onValueChange = { op -> onUpdateConfig { it.copy(padActiveOpacity = op) } },
    )
    SliderWithPillBadge(
      title = "Idle Dimmed Opacity",
      valueText = "${(config.padIdleOpacity * 100).roundToInt()}%",
      value = config.padIdleOpacity,
      valueRange = 0.05f..0.95f,
      valueFormatter = { "${(it * 100).roundToInt()}%" },
      onValueChange = { op -> onUpdateConfig { it.copy(padIdleOpacity = op) } },
    )
    SliderWithPillBadge(
      title = "Cursor Opacity",
      valueText = "${(config.cursorOpacity * 100).roundToInt()}%",
      value = config.cursorOpacity,
      valueRange = 0.25f..1.0f,
      valueFormatter = { "${(it * 100).roundToInt()}%" },
      onValueChange = { op -> onUpdateConfig { it.copy(cursorOpacity = op) } },
    )
    Text(
      text = "Idle Fade Timeout",
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
      fontWeight = FontWeight.SemiBold,
    )
    val timeoutChoices = listOf(0, 3, 6, 10, 20)
    PillChoiceGroup(
      options = timeoutChoices,
      selected = timeoutChoices.minByOrNull { kotlin.math.abs(it - config.idleTimeoutSeconds) } ?: 6,
      labelProvider = { sec -> if (sec == 0) "Never" else "${sec}s" },
      onSelect = { sec -> onUpdateConfig { it.copy(idleTimeoutSeconds = sec) } },
    )
    PillSwitchRow(
      title = "Hide Cursor When Idle",
      subtitle = "Fade pointer out completely after idle timeout",
      checked = config.hideCursorWhenIdle,
      onCheckedChange = { hide -> onUpdateConfig { it.copy(hideCursorWhenIdle = hide) } },
    )
  }
}

@Composable
private fun ColorsAndStyleCard(
  config: ZReachConfig,
  onUpdateConfig: ((ZReachConfig) -> ZReachConfig) -> Unit,
) {
  ExpressiveSettingCard(
    title = "Colors, Shapes & Orbit Pills",
    subtitle = "Customize round pad theme, pointer shape, and quick action pills",
    icon = Icons.Rounded.ColorLens,
  ) {
    Text(
      text = "Thumb Pad Style",
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
      fontWeight = FontWeight.SemiBold,
    )
    PillChoiceGroup(
      options = PadVisualStyle.entries,
      selected = config.padVisualStyle,
      labelProvider = { it.label },
      onSelect = { style -> onUpdateConfig { it.copy(padVisualStyle = style) } },
    )

    Text(
      text = "Cursor Shape",
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
      fontWeight = FontWeight.SemiBold,
    )
    PillChoiceGroup(
      options = CursorStyle.entries,
      selected = config.cursorStyle,
      labelProvider = { it.label },
      onSelect = { shape -> onUpdateConfig { it.copy(cursorStyle = shape) } },
    )

    ColorSwatchRow(
      title = "Pad Background Fill Color",
      selectedColorArgb = config.padFillColorArgb,
      swatches = ZReachPresets.padFillSwatches,
      onColorSelected = { argb -> onUpdateConfig { it.copy(padFillColorArgb = argb) } },
    )
    ColorSwatchRow(
      title = "Pad Ring & Highlight Accent",
      selectedColorArgb = config.padAccentColorArgb,
      swatches = ZReachPresets.accentSwatches,
      onColorSelected = { argb -> onUpdateConfig { it.copy(padAccentColorArgb = argb) } },
    )
    ColorSwatchRow(
      title = "Cursor Fill Color",
      selectedColorArgb = config.cursorColorArgb,
      swatches = ZReachPresets.accentSwatches,
      onColorSelected = { argb -> onUpdateConfig { it.copy(cursorColorArgb = argb) } },
    )
    ColorSwatchRow(
      title = "Cursor Contrast Outline",
      selectedColorArgb = config.cursorOutlineColorArgb,
      swatches = ZReachPresets.padFillSwatches,
      onColorSelected = { argb -> onUpdateConfig { it.copy(cursorOutlineColorArgb = argb) } },
    )

    PillSwitchRow(
      title = "Center Crosshair Guides",
      subtitle = "Display subtle concentric tracking rings inside the circle",
      checked = config.padShowCrosshair,
      onCheckedChange = { show -> onUpdateConfig { it.copy(padShowCrosshair = show) } },
    )

    PillSwitchRow(
      title = "Orbit Quick Action Pills",
      subtitle = "Attach 3 tiny satellite buttons around the pad edge",
      checked = config.padShowOrbitButtons,
      onCheckedChange = { show -> onUpdateConfig { it.copy(padShowOrbitButtons = show) } },
    )
    if (config.padShowOrbitButtons) {
      ActionSelectorPillRow(
        title = "Top Orbit Pill",
        currentAction = config.orbitTopAction,
        onActionSelected = { act -> onUpdateConfig { it.copy(orbitTopAction = act) } },
      )
      ActionSelectorPillRow(
        title = "Side Orbit Pill",
        currentAction = config.orbitSideAction,
        onActionSelected = { act -> onUpdateConfig { it.copy(orbitSideAction = act) } },
      )
      ActionSelectorPillRow(
        title = "Bottom Orbit Pill",
        currentAction = config.orbitBottomAction,
        onActionSelected = { act -> onUpdateConfig { it.copy(orbitBottomAction = act) } },
      )
    }
  }
}
