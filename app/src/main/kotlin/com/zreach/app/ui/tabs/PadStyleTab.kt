package com.zreach.app.ui.tabs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zreach.app.data.ThemeImageStorage
import com.zreach.app.model.AccelerationCurve
import com.zreach.app.model.CursorStyle
import com.zreach.app.model.EdgeSide
import com.zreach.app.model.OrbitPillStyle
import com.zreach.app.model.PadCursorTheme
import com.zreach.app.model.PadPositionPreset
import com.zreach.app.model.PadVisualStyle
import com.zreach.app.model.ZReachConfig
import com.zreach.app.model.ZReachPresets
import com.zreach.app.model.ZReachThemes
import com.zreach.app.ui.components.ActionSelectorPillRow
import com.zreach.app.ui.components.ColorSwatchRow
import com.zreach.app.ui.components.CursorThemeCanvasPreview
import com.zreach.app.ui.components.ExpressiveSettingCard
import com.zreach.app.ui.components.PadThemeCanvasPreview
import com.zreach.app.ui.components.PillChoiceGroup
import com.zreach.app.ui.components.PillSwitchRow
import com.zreach.app.ui.components.SliderWithPillBadge
import com.zreach.app.ui.components.StatusPillBadge
import com.zreach.app.ui.components.ThemeStudioBottomSheet
import com.zreach.app.ui.components.asDisplayTheme
import com.zreach.app.ui.components.rememberThemeImagePickerLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID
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
      LiveLookPreviewBanner(config = config)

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
private fun LiveLookPreviewBanner(config: ZReachConfig) {
  val activeTheme = remember(config.activeThemeId, config.customThemes) {
    ZReachThemes.findById(config.activeThemeId, config.customThemes)
  }
  val displayTheme = remember(config) { config.asDisplayTheme() }

  ExpressiveSettingCard(
    title = "Live Look & Feel Preview",
    subtitle = "${activeTheme?.name ?: "Custom Mix"} • ${config.padVisualStyle.label} • ${config.cursorStyle.label}",
    icon = Icons.Rounded.Visibility,
    trailingBadge = {
      StatusPillBadge(
        text = "${config.padDiameterDp.roundToInt()} dp • ${(config.padActiveOpacity * 100).roundToInt()}%",
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      )
    },
  ) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
      ) {
        PadThemeCanvasPreview(
          theme = displayTheme,
          showRimDash = config.rimScrollEnabled,
          orbitTopAction = config.orbitTopAction,
          orbitSideAction = config.orbitSideAction,
          orbitBottomAction = config.orbitBottomAction,
          padRadiusFraction = 0.36f,
          modifier = Modifier.size(88.dp),
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = activeTheme?.name ?: "Custom Mix",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "${config.cursorStyle.label} • ${config.cursorSizeDp.roundToInt()} dp",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = "Speed ${"%.2f".format(config.cursorSpeed)}x (${config.accelerationCurve.label})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        CursorThemeCanvasPreview(
          theme = displayTheme,
          cursorSizeDp = (config.cursorSizeDp * 0.95f).coerceIn(18f, 38f),
          modifier = Modifier.size(64.dp),
        )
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
      stepSize = 0.02f,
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
      stepSize = 0.02f,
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
      stepSize = 2f,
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
    val sizeQuickPicks = listOf(132f, 164f, 204f)
    PillChoiceGroup(
      options = sizeQuickPicks,
      selected = sizeQuickPicks.firstOrNull { kotlin.math.abs(it - config.padDiameterDp) < 2f } ?: -1f,
      labelProvider = { dp ->
        when (dp.roundToInt()) {
          132 -> "Compact (132 dp)"
          164 -> "Balanced (164 dp)"
          else -> "Large (204 dp)"
        }
      },
      onSelect = { d -> onUpdateConfig { it.copy(padDiameterDp = d) } },
    )
    SliderWithPillBadge(
      title = "Thumb Pad Diameter",
      valueText = "${config.padDiameterDp.roundToInt()} dp",
      value = config.padDiameterDp,
      valueRange = 96f..260f,
      stepSize = 4f,
      valueFormatter = { "${it.roundToInt()} dp" },
      onValueChange = { d -> onUpdateConfig { it.copy(padDiameterDp = d) } },
    )
    SliderWithPillBadge(
      title = "Cursor Size",
      valueText = "${config.cursorSizeDp.roundToInt()} dp",
      value = config.cursorSizeDp,
      valueRange = 14f..56f,
      stepSize = 2f,
      valueFormatter = { "${it.roundToInt()} dp" },
      onValueChange = { s -> onUpdateConfig { it.copy(cursorSizeDp = s) } },
    )
    SliderWithPillBadge(
      title = "Cursor Speed / Sensitivity",
      valueText = "${"%.2f".format(config.cursorSpeed)}x",
      value = config.cursorSpeed,
      valueRange = 0.5f..4.5f,
      stepSize = 0.10f,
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
      selectedDescription = config.accelerationCurve.description,
      onSelect = { curve -> onUpdateConfig { it.copy(accelerationCurve = curve) } },
    )
    SliderWithPillBadge(
      title = "Tap Movement Deadzone",
      subtitle = "Ignores tiny thumb wobble during clicks",
      valueText = "${config.tapSlopDp.roundToInt()} dp",
      value = config.tapSlopDp,
      valueRange = 2f..18f,
      stepSize = 1f,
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
        stepSize = 0.10f,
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
      stepSize = 0.05f,
      valueFormatter = { "${(it * 100).roundToInt()}%" },
      onValueChange = { op -> onUpdateConfig { it.copy(padActiveOpacity = op) } },
    )
    SliderWithPillBadge(
      title = "Idle Dimmed Opacity",
      valueText = "${(config.padIdleOpacity * 100).roundToInt()}%",
      value = config.padIdleOpacity,
      valueRange = 0.05f..0.95f,
      stepSize = 0.05f,
      valueFormatter = { "${(it * 100).roundToInt()}%" },
      onValueChange = { op -> onUpdateConfig { it.copy(padIdleOpacity = op) } },
    )
    if (config.padIdleOpacity > config.padActiveOpacity) {
      Text(
        text = "Tip: set Idle Dimmed Opacity lower than Active Pad Opacity so the pad fades gently while resting.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
      )
    }
    SliderWithPillBadge(
      title = "Cursor Opacity",
      valueText = "${(config.cursorOpacity * 100).roundToInt()}%",
      value = config.cursorOpacity,
      valueRange = 0.25f..1.0f,
      stepSize = 0.05f,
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
    PillSwitchRow(
      title = "Hide Pad During Screenshots",
      subtitle = "Briefly hide the thumb pad & cursor while capturing screenshots",
      checked = config.hideOverlayOnScreenshot,
      onCheckedChange = { hide -> onUpdateConfig { it.copy(hideOverlayOnScreenshot = hide) } },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorsAndStyleCard(
  config: ZReachConfig,
  onUpdateConfig: ((ZReachConfig) -> ZReachConfig) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var studioInitialTheme by remember { mutableStateOf<PadCursorTheme?>(null) }
  var editingExistingCustom by remember { mutableStateOf(false) }
  var selectedThemeCategory by remember { mutableStateOf("All") }

  val launchPadImagePicker = rememberThemeImagePickerLauncher("pad") { result ->
    onUpdateConfig { current ->
      current.copy(
        activeThemeId = "custom",
        padImagePath = result.filePath,
        padFillColorArgb = result.palette.padFillArgb,
        padSecondaryColorArgb = result.palette.padSecondaryArgb,
        padAccentColorArgb = result.palette.accentArgb,
        cursorColorArgb = result.palette.accentArgb,
        cursorOutlineColorArgb = result.palette.cursorOutlineArgb,
      )
    }
  }

  val launchCursorImagePicker = rememberThemeImagePickerLauncher("cursor") { result ->
    onUpdateConfig { current ->
      current.copy(
        activeThemeId = "custom",
        cursorImagePath = result.filePath,
        cursorStyle = CursorStyle.IMAGE_MEDALLION,
        cursorColorArgb = result.palette.accentArgb,
        cursorOutlineColorArgb = result.palette.cursorOutlineArgb,
      )
    }
  }

  val activeTheme = remember(config.activeThemeId, config.customThemes) {
    ZReachThemes.findById(config.activeThemeId, config.customThemes)
  }

  val categoryOptions = remember(config.customThemes) {
    buildList {
      add("All")
      if (config.customThemes.isNotEmpty()) add("Custom")
      addAll(listOf("Glass", "Gradient", "Neon", "Metallic", "Light", "Minimal"))
    }
  }

  val displayedThemes = remember(selectedThemeCategory, config.customThemes) {
    val all = config.customThemes + ZReachThemes.builtIn
    when (selectedThemeCategory) {
      "All" -> all
      "Custom" -> config.customThemes
      else -> all.filter { it.category.equals(selectedThemeCategory, ignoreCase = true) }
    }
  }

  ExpressiveSettingCard(
    title = "Colors, Themes & Orbit Pills",
    subtitle = "Explore refined Pad & Cursor themes, build your own, or style with photos",
    icon = Icons.Rounded.ColorLens,
    trailingBadge = {
      StatusPillBadge(
        text = activeTheme?.name ?: "Custom Mix",
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    },
  ) {
    // 1. Pre-Built & Custom Theme Gallery Header
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "Pad & Cursor Themes",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
      )
      FilledTonalButton(
        onClick = {
          editingExistingCustom = false
          studioInitialTheme = config.snapshotAsCustomTheme(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = activeTheme?.name ?: "My Theme",
          )
        },
        shape = CircleShape,
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Make Your Own")
      }
    }

    // Compact Category Pills
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      categoryOptions.forEach { cat ->
        val selected = selectedThemeCategory == cat
        Surface(
          shape = CircleShape,
          color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
          } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
          },
          border = if (selected) BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary) else null,
          modifier = Modifier
            .clip(CircleShape)
            .clickable { selectedThemeCategory = cat },
        ) {
          Text(
            text = cat,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) {
              MaterialTheme.colorScheme.onPrimaryContainer
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }
      }
    }

    // Horizontal Theme Gallery Cards
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      displayedThemes.forEach { theme ->
        ThemeGalleryTile(
          theme = theme,
          selected = config.activeThemeId == theme.id,
          onSelect = {
            onUpdateConfig { current -> current.applyTheme(theme) }
          },
          onEdit = if (!theme.isBuiltIn) {
            {
              editingExistingCustom = true
              studioInitialTheme = theme
            }
          } else {
            null
          },
        )
      }
    }

    // 2. Custom Background & Cursor Photo Studio
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Custom Image Backgrounds & Badge",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "Use your own photo inside the round thumb pad or as a circular cursor badge — colors can auto-match your photo.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilledTonalButton(
            onClick = launchPadImagePicker,
            shape = CircleShape,
          ) {
            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (config.padImagePath != null) "Change Pad Photo" else "Pad Photo")
          }

          if (config.padImagePath != null) {
            FilledTonalButton(
              onClick = {
                val extracted = ThemeImageStorage.extractPaletteFromFile(config.padImagePath)
                if (extracted != null) {
                  onUpdateConfig { current ->
                    current.copy(
                      activeThemeId = "custom",
                      padFillColorArgb = extracted.padFillArgb,
                      padSecondaryColorArgb = extracted.padSecondaryArgb,
                      padAccentColorArgb = extracted.accentArgb,
                      cursorColorArgb = extracted.accentArgb,
                      cursorOutlineColorArgb = extracted.cursorOutlineArgb,
                    )
                  }
                } else {
                  android.widget.Toast.makeText(context, "Image file unavailable", android.widget.Toast.LENGTH_SHORT).show()
                }
              },
              shape = CircleShape,
            ) {
              Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Match Palette")
            }

            OutlinedButton(
              onClick = {
                onUpdateConfig { current ->
                  val updated = current.copy(activeThemeId = "custom", padImagePath = null)
                  scope.launch(Dispatchers.IO) {
                    ThemeImageStorage.cleanupUnreferencedImages(context, updated)
                  }
                  updated
                }
              },
              shape = CircleShape,
            ) {
              Icon(Icons.Rounded.HideImage, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Remove Photo")
            }
          }

          FilledTonalButton(
            onClick = launchCursorImagePicker,
            shape = CircleShape,
          ) {
            Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (config.cursorImagePath != null) "Change Cursor Photo" else "Cursor Photo")
          }

          if (config.cursorImagePath != null) {
            OutlinedButton(
              onClick = {
                onUpdateConfig { current ->
                  val updated = current.copy(
                    activeThemeId = "custom",
                    cursorImagePath = null,
                    cursorStyle = if (current.cursorStyle == CursorStyle.IMAGE_MEDALLION) {
                      CursorStyle.POINTER_ARROW
                    } else {
                      current.cursorStyle
                    },
                  )
                  scope.launch(Dispatchers.IO) {
                    ThemeImageStorage.cleanupUnreferencedImages(context, updated)
                  }
                  updated
                }
              },
              shape = CircleShape,
            ) {
              Text("Clear Cursor Photo")
            }
          }
        }

        if (config.padImagePath != null) {
          SliderWithPillBadge(
            title = "Photo Visibility",
            valueText = "${(config.padImageOpacity * 100).roundToInt()}%",
            value = config.padImageOpacity,
            valueRange = 0.15f..1.0f,
            stepSize = 0.05f,
            onValueChange = { op -> onUpdateConfig { it.copy(activeThemeId = "custom", padImageOpacity = op) } },
          )
          SliderWithPillBadge(
            title = "Glass Tint Overlay",
            valueText = "${(config.padImageTintAlpha * 100).roundToInt()}%",
            value = config.padImageTintAlpha,
            valueRange = 0.0f..0.80f,
            stepSize = 0.05f,
            onValueChange = { tint -> onUpdateConfig { it.copy(activeThemeId = "custom", padImageTintAlpha = tint) } },
          )
          SliderWithPillBadge(
            title = "Photo Crop Zoom",
            valueText = "${"%.2f".format(config.padImageZoom)}x",
            value = config.padImageZoom,
            valueRange = 1.0f..2.5f,
            stepSize = 0.10f,
            onValueChange = { zoom -> onUpdateConfig { it.copy(activeThemeId = "custom", padImageZoom = zoom) } },
          )
        }
      }
    }

    // 3. Pad Finish & Cursor Shape
    Text(
      text = "Thumb Pad Finish",
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
      fontWeight = FontWeight.SemiBold,
    )
    PillChoiceGroup(
      options = PadVisualStyle.entries,
      selected = config.padVisualStyle,
      labelProvider = { it.label },
      selectedDescription = config.padVisualStyle.description,
      onSelect = { style -> onUpdateConfig { it.copy(activeThemeId = "custom", padVisualStyle = style) } },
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
      onSelect = { shape -> onUpdateConfig { it.copy(activeThemeId = "custom", cursorStyle = shape) } },
    )

    PillSwitchRow(
      title = "Cursor Aura Glow",
      subtitle = "Soft glowing backdrop around cursor edges for extra readability",
      checked = config.cursorGlowEnabled,
      onCheckedChange = { glow -> onUpdateConfig { it.copy(activeThemeId = "custom", cursorGlowEnabled = glow) } },
    )

    // 4. Colors & Secondary Gradient Swatches
    ColorSwatchRow(
      title = "Pad Background Fill Color",
      selectedColorArgb = config.padFillColorArgb,
      swatches = ZReachPresets.padFillSwatches,
      onColorSelected = { argb -> onUpdateConfig { it.copy(activeThemeId = "custom", padFillColorArgb = argb) } },
    )
    ColorSwatchRow(
      title = "Gradient / Secondary Tone",
      selectedColorArgb = config.padSecondaryColorArgb,
      swatches = ZReachPresets.padFillSwatches,
      onColorSelected = { argb -> onUpdateConfig { it.copy(activeThemeId = "custom", padSecondaryColorArgb = argb) } },
    )
    ColorSwatchRow(
      title = "Pad Ring & Highlight Accent",
      selectedColorArgb = config.padAccentColorArgb,
      swatches = ZReachPresets.accentSwatches,
      onColorSelected = { argb -> onUpdateConfig { it.copy(activeThemeId = "custom", padAccentColorArgb = argb) } },
    )
    ColorSwatchRow(
      title = "Cursor Fill Color",
      selectedColorArgb = config.cursorColorArgb,
      swatches = ZReachPresets.accentSwatches,
      onColorSelected = { argb -> onUpdateConfig { it.copy(activeThemeId = "custom", cursorColorArgb = argb) } },
    )
    ColorSwatchRow(
      title = "Cursor Contrast Outline",
      selectedColorArgb = config.cursorOutlineColorArgb,
      swatches = ZReachPresets.padFillSwatches,
      onColorSelected = { argb -> onUpdateConfig { it.copy(activeThemeId = "custom", cursorOutlineColorArgb = argb) } },
    )

    PillSwitchRow(
      title = "Center Crosshair Guides",
      subtitle = "Display subtle concentric tracking rings inside the circle",
      checked = config.padShowCrosshair,
      onCheckedChange = { show -> onUpdateConfig { it.copy(activeThemeId = "custom", padShowCrosshair = show) } },
    )

    // 5. Orbit Quick Action Pills Style & Slots
    PillSwitchRow(
      title = "Orbit Quick Action Pills",
      subtitle = "Attach 3 tiny satellite buttons around the pad edge",
      checked = config.padShowOrbitButtons,
      onCheckedChange = { show -> onUpdateConfig { it.copy(activeThemeId = "custom", padShowOrbitButtons = show) } },
    )
    if (config.padShowOrbitButtons) {
      Text(
        text = "Orbit Pill Finish",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
      )
      PillChoiceGroup(
        options = OrbitPillStyle.entries,
        selected = config.orbitPillStyle,
        labelProvider = { it.label },
        selectedDescription = config.orbitPillStyle.description,
        onSelect = { style -> onUpdateConfig { it.copy(activeThemeId = "custom", orbitPillStyle = style) } },
      )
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

    // 6. Save Current Mix Button
    OutlinedButton(
      onClick = {
        editingExistingCustom = false
        studioInitialTheme = config.snapshotAsCustomTheme(
          id = "custom_${UUID.randomUUID().toString().take(8)}",
          name = activeTheme?.let { if (it.isBuiltIn) "${it.name} Mix" else it.name } ?: "My Custom Theme",
        )
      },
      shape = CircleShape,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(8.dp))
      Text("Save Current Look as Custom Theme")
    }
  }

  val draftForSheet = studioInitialTheme
  if (draftForSheet != null) {
    ThemeStudioBottomSheet(
      initialTheme = draftForSheet,
      editingExisting = editingExistingCustom,
      onSaveAndApply = { saved ->
        onUpdateConfig { current ->
          val nextList = if (current.customThemes.any { it.id == saved.id }) {
            current.customThemes.map { if (it.id == saved.id) saved else it }
          } else {
            listOf(saved) + current.customThemes
          }
          current.copy(customThemes = nextList).applyTheme(saved)
        }
        studioInitialTheme = null
      },
      onDeleteTheme = { toDelete ->
        onUpdateConfig { current ->
          val remaining = current.customThemes.filterNot { it.id == toDelete.id }
          val fallback = ZReachThemes.builtIn.first()
          val updated = if (current.activeThemeId == toDelete.id) {
            current.copy(customThemes = remaining).applyTheme(fallback)
          } else {
            current.copy(customThemes = remaining)
          }
          scope.launch(Dispatchers.IO) {
            ThemeImageStorage.cleanupUnreferencedImages(context, updated)
          }
          updated
        }
        studioInitialTheme = null
      },
      onDismiss = { studioInitialTheme = null },
    )
  }
}

@Composable
private fun ThemeGalleryTile(
  theme: PadCursorTheme,
  selected: Boolean,
  onSelect: () -> Unit,
  onEdit: (() -> Unit)? = null,
) {
  Surface(
    shape = RoundedCornerShape(22.dp),
    color = if (selected) {
      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
    } else {
      MaterialTheme.colorScheme.surfaceContainer
    },
    border = if (selected) {
      BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
      BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    },
    modifier = Modifier
      .width(154.dp)
      .clip(RoundedCornerShape(22.dp))
      .clickable(onClick = onSelect),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          PadThemeCanvasPreview(
            theme = theme,
            showRimDash = false,
            padRadiusFraction = 0.36f,
            modifier = Modifier.size(44.dp),
          )
          CursorThemeCanvasPreview(
            theme = theme,
            cursorSizeDp = 19f,
            centeredHotspot = true,
            modifier = Modifier.size(28.dp),
          )
        }
        if (onEdit != null) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier
              .size(26.dp)
              .clip(CircleShape)
              .clickable(onClick = onEdit),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "Edit theme",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
              )
            }
          }
        }
      }
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = theme.name,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = theme.subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
          minLines = 2,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
