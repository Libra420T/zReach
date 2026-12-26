package com.zreach.app.ui.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdsClick
import androidx.compose.material.icons.rounded.DoubleArrow
import androidx.compose.material.icons.rounded.SwipeVertical
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zreach.app.model.HapticStrength
import com.zreach.app.model.ZReachConfig
import com.zreach.app.ui.components.ActionSelectorPillRow
import com.zreach.app.ui.components.ExpressiveSettingCard
import com.zreach.app.ui.components.PillChoiceGroup
import com.zreach.app.ui.components.PillSwitchRow
import com.zreach.app.ui.components.SliderWithPillBadge
import com.zreach.app.ui.components.StatusPillBadge
import kotlin.math.roundToInt

@Composable
fun GesturesTab(
  config: ZReachConfig,
  onUpdateConfig: ((ZReachConfig) -> ZReachConfig) -> Unit,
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
      GestureCheatSheetBanner(config = config)

      if (isWide) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            SingleClickCard(config, onUpdateConfig)
            DoubleClickCard(config, onUpdateConfig)
          }
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            TapAndHoldCard(config, onUpdateConfig)
            ScrollAndHapticsCard(config, onUpdateConfig)
          }
        }
      } else {
        SingleClickCard(config, onUpdateConfig)
        DoubleClickCard(config, onUpdateConfig)
        TapAndHoldCard(config, onUpdateConfig)
        ScrollAndHapticsCard(config, onUpdateConfig)
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GestureCheatSheetBanner(config: ZReachConfig) {
  ExpressiveSettingCard(
    title = "Active Gesture Map",
    subtitle = "Your current thumb-pad control layout at a glance",
    icon = Icons.Rounded.TouchApp,
  ) {
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      StatusPillBadge(
        text = "Tap: ${config.singleTapAction.shortLabel}",
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      )
      StatusPillBadge(
        text = "2x Tap: ${config.doubleTapAction.shortLabel}",
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      )
      StatusPillBadge(
        text = "Hold: ${config.tapAndHoldAction.shortLabel}",
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
      )
      StatusPillBadge(
        text = if (config.rimScrollEnabled) "Rim: Scroll (${"%.1f".format(config.scrollSpeed)}x)" else "Rim: Off",
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun SingleClickCard(
  config: ZReachConfig,
  onUpdateConfig: ((ZReachConfig) -> ZReachConfig) -> Unit,
) {
  ExpressiveSettingCard(
    title = "Single Tap (Click)",
    subtitle = "Choose what a quick tap on the round thumb pad does",
    icon = Icons.Rounded.AdsClick,
  ) {
    ActionSelectorPillRow(
      title = "Single Tap Action",
      currentAction = config.singleTapAction,
      onActionSelected = { act -> onUpdateConfig { it.copy(singleTapAction = act) } },
    )
    PillSwitchRow(
      title = "Instant Single-Tap Response",
      subtitle = "Fires immediately on lift with zero delay (note: if double-tap is also enabled, the 1st tap will still fire before the 2nd)",
      checked = config.instantSingleTap,
      onCheckedChange = { instant -> onUpdateConfig { it.copy(instantSingleTap = instant) } },
    )
  }
}

@Composable
private fun DoubleClickCard(
  config: ZReachConfig,
  onUpdateConfig: ((ZReachConfig) -> ZReachConfig) -> Unit,
) {
  ExpressiveSettingCard(
    title = "Double Tap (Double Click) & Drag",
    subtitle = "Configure double-tap actions and laptop-style tap-tap-drag",
    icon = Icons.Rounded.DoubleArrow,
  ) {
    ActionSelectorPillRow(
      title = "Double Tap Action",
      currentAction = config.doubleTapAction,
      onActionSelected = { act -> onUpdateConfig { it.copy(doubleTapAction = act) } },
    )
    val winPicks = listOf(170, 230, 320)
    PillChoiceGroup(
      options = winPicks,
      selected = winPicks.firstOrNull { kotlin.math.abs(it - config.doubleTapWindowMs) < 12 } ?: -1,
      labelProvider = { ms ->
        when (ms) {
          170 -> "Fast (170 ms)"
          230 -> "Balanced (230 ms)"
          else -> "Relaxed (320 ms)"
        }
      },
      onSelect = { ms -> onUpdateConfig { it.copy(doubleTapWindowMs = ms) } },
    )
    SliderWithPillBadge(
      title = "Double-Tap Detection Window",
      subtitle = "Maximum gap between two quick taps",
      valueText = "${config.doubleTapWindowMs} ms",
      value = config.doubleTapWindowMs.toFloat(),
      valueRange = 140f..400f,
      stepSize = 10f,
      valueFormatter = { "${it.roundToInt()} ms" },
      onValueChange = { ms -> onUpdateConfig { it.copy(doubleTapWindowMs = ms.roundToInt()) } },
    )
    PillSwitchRow(
      title = "Double-Tap & Hold to Drag",
      subtitle = "Tap twice, hold on the second tap, and slide to drag items, highlight text, or resize split-screen panes",
      checked = config.doubleTapAndHoldDrag,
      onCheckedChange = { drag -> onUpdateConfig { it.copy(doubleTapAndHoldDrag = drag) } },
    )
  }
}

@Composable
private fun TapAndHoldCard(
  config: ZReachConfig,
  onUpdateConfig: ((ZReachConfig) -> ZReachConfig) -> Unit,
) {
  ExpressiveSettingCard(
    title = "Tap & Hold (Long Press)",
    subtitle = "Hold thumb stationary inside the pad to trigger long press, drag lock, radial menu, or pad move",
    icon = Icons.Rounded.TouchApp,
  ) {
    ActionSelectorPillRow(
      title = "Tap & Hold Action",
      currentAction = config.tapAndHoldAction,
      onActionSelected = { act -> onUpdateConfig { it.copy(tapAndHoldAction = act) } },
    )
    val holdPicks = listOf(300, 420, 650)
    PillChoiceGroup(
      options = holdPicks,
      selected = holdPicks.firstOrNull { kotlin.math.abs(it - config.longPressDelayMs) < 18 } ?: -1,
      labelProvider = { ms ->
        when (ms) {
          300 -> "Quick (300 ms)"
          420 -> "Balanced (420 ms)"
          else -> "Patient (650 ms)"
        }
      },
      onSelect = { ms -> onUpdateConfig { it.copy(longPressDelayMs = ms) } },
    )
    SliderWithPillBadge(
      title = "Hold Trigger Delay",
      valueText = "${config.longPressDelayMs} ms",
      value = config.longPressDelayMs.toFloat(),
      valueRange = 220f..900f,
      stepSize = 20f,
      valueFormatter = { "${it.roundToInt()} ms" },
      onValueChange = { ms -> onUpdateConfig { it.copy(longPressDelayMs = ms.roundToInt()) } },
    )
  }
}

@Composable
private fun ScrollAndHapticsCard(
  config: ZReachConfig,
  onUpdateConfig: ((ZReachConfig) -> ZReachConfig) -> Unit,
) {
  ExpressiveSettingCard(
    title = "Rim Scroll & Haptics",
    subtitle = "Scroll pages along the outer circle edge with tactile feedback",
    icon = Icons.Rounded.SwipeVertical,
  ) {
    PillSwitchRow(
      title = "Circular Rim Edge Scroll",
      subtitle = "Slide along the outer dashed rim ring to smoothly scroll at the cursor",
      checked = config.rimScrollEnabled,
      onCheckedChange = { rim -> onUpdateConfig { it.copy(rimScrollEnabled = rim) } },
    )
    SliderWithPillBadge(
      title = "Scroll Speed",
      valueText = "${"%.2f".format(config.scrollSpeed)}x",
      value = config.scrollSpeed,
      valueRange = 0.4f..3.5f,
      stepSize = 0.10f,
      valueFormatter = { "${"%.2f".format(it)}x" },
      onValueChange = { spd -> onUpdateConfig { it.copy(scrollSpeed = spd) } },
    )
    PillSwitchRow(
      title = "Natural Scroll Direction",
      subtitle = "Content follows thumb movement direction (like touchscreens)",
      checked = config.naturalScroll,
      onCheckedChange = { nat -> onUpdateConfig { it.copy(naturalScroll = nat) } },
    )
    PillSwitchRow(
      title = "Scroll Momentum Fling",
      subtitle = "Extend fast flicks smoothly when releasing the pad in Scroll Mode",
      checked = config.scrollMomentumEnabled,
      onCheckedChange = { momentum -> onUpdateConfig { it.copy(scrollMomentumEnabled = momentum) } },
    )
    PillSwitchRow(
      title = "Single Tap Exits Scroll Mode",
      subtitle = "Tap the pad once to switch back to normal cursor steering",
      checked = config.tapExitsScrollMode,
      onCheckedChange = { tapExit -> onUpdateConfig { it.copy(tapExitsScrollMode = tapExit) } },
    )
    PillSwitchRow(
      title = "Tactile Haptic Feedback",
      subtitle = "Vibrate subtly on clicks, double-taps, long presses, and mode toggles",
      checked = config.hapticsEnabled,
      onCheckedChange = { hap -> onUpdateConfig { it.copy(hapticsEnabled = hap) } },
    )
    if (config.hapticsEnabled) {
      Text(
        text = "Haptic Intensity",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
      )
      PillChoiceGroup(
        options = HapticStrength.entries,
        selected = config.hapticStrength,
        labelProvider = { it.label },
        onSelect = { str -> onUpdateConfig { it.copy(hapticStrength = str) } },
      )
    }
  }
}
