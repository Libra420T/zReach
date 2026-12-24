package com.zreach.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zreach.app.model.ActionCategory
import com.zreach.app.model.PadAction
import com.zreach.app.model.PermissionHealth
import com.zreach.app.ui.SettingsTab
import com.zreach.app.ui.theme.StatusGood
import kotlin.math.roundToInt

@Composable
fun PillSegmentedTabBar(
  selectedTab: SettingsTab,
  onSelectTab: (SettingsTab) -> Unit,
  icons: Map<SettingsTab, ImageVector>,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    tonalElevation = 2.dp,
  ) {
    Row(
      modifier = Modifier
        .horizontalScroll(rememberScrollState())
        .padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      SettingsTab.entries.forEach { tab ->
        val selected = tab == selectedTab
        val containerColor by animateColorAsState(
          targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
          } else {
            Color.Transparent
          },
          label = "tabContainer",
        )
        val contentColor by animateColorAsState(
          targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
          label = "tabContent",
        )

        Surface(
          shape = CircleShape,
          color = containerColor,
          modifier = Modifier
            .clip(CircleShape)
            .clickable { onSelectTab(tab) },
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            icons[tab]?.let { icon ->
              Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
              )
            }
            Text(
              text = tab.label,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
              color = contentColor,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
fun ExpressiveSettingCard(
  title: String,
  subtitle: String? = null,
  icon: ImageVector? = null,
  trailingBadge: (@Composable () -> Unit)? = null,
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(28.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    tonalElevation = 1.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (icon != null) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(40.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (!subtitle.isNullOrBlank()) {
            Text(
              text = subtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        trailingBadge?.invoke()
      }
      content()
    }
  }
}

@Composable
fun StatusPillBadge(
  text: String,
  containerColor: Color,
  contentColor: Color,
  icon: ImageVector? = null,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = CircleShape,
    color = containerColor,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = contentColor,
          modifier = Modifier.size(14.dp),
        )
      }
      Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = contentColor,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun PillSwitchRow(
  title: String,
  subtitle: String? = null,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(22.dp))
      .clickable { onCheckedChange(!checked) },
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.bodyLarge,
          fontWeight = FontWeight.Medium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (!subtitle.isNullOrBlank()) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
      )
    }
  }
}

@Composable
fun SliderWithPillBadge(
  title: String,
  valueText: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
  subtitle: String? = null,
  steps: Int = 0,
  valueFormatter: ((Float) -> String)? = null,
  modifier: Modifier = Modifier,
) {
  var isDragging by remember { mutableStateOf(false) }
  var draftValue by remember(value) { mutableFloatStateOf(value) }
  val activeValue = if (isDragging) draftValue else value
  val badgeLabel = valueFormatter?.invoke(activeValue) ?: valueText

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(20.dp)),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
          Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (!subtitle.isNullOrBlank()) {
            Text(
              text = subtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
          Text(
            text = badgeLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
          )
        }
      }
      Slider(
        value = activeValue.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = { next ->
          isDragging = true
          draftValue = next
          onValueChange(next)
        },
        onValueChangeFinished = {
          val finalVal = draftValue
          isDragging = false
          onValueChange(finalVal)
        },
        valueRange = valueRange,
        steps = steps,
        colors = SliderDefaults.colors(
          thumbColor = MaterialTheme.colorScheme.primary,
          activeTrackColor = MaterialTheme.colorScheme.primary,
          inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        ),
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> PillChoiceGroup(
  options: List<T>,
  selected: T,
  labelProvider: (T) -> String,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
) {
  FlowRow(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    options.forEach { option ->
      val isSelected = option == selected
      val bg by animateColorAsState(
        targetValue = if (isSelected) {
          MaterialTheme.colorScheme.primaryContainer
        } else {
          MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "pillBg",
      )
      val fg by animateColorAsState(
        targetValue = if (isSelected) {
          MaterialTheme.colorScheme.onPrimaryContainer
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "pillFg",
      )
      Surface(
        shape = CircleShape,
        color = bg,
        border = if (isSelected) {
          BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
          BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        },
        modifier = Modifier
          .clip(CircleShape)
          .clickable { onSelect(option) },
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (isSelected) {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = null,
              tint = fg,
              modifier = Modifier.size(15.dp),
            )
          }
          Text(
            text = labelProvider(option),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
fun ActionSelectorPillRow(
  title: String,
  subtitle: String? = null,
  currentAction: PadAction,
  onActionSelected: (PadAction) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showSheet by remember { mutableStateOf(false) }

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(22.dp))
      .clickable { showSheet = true },
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.bodyLarge,
          fontWeight = FontWeight.Medium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = subtitle ?: currentAction.description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = currentAction.shortLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
          Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }

  if (showSheet) {
    ActionPickerBottomSheet(
      title = title,
      selectedAction = currentAction,
      onSelect = {
        onActionSelected(it)
        showSheet = false
      },
      onDismiss = { showSheet = false },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ActionPickerBottomSheet(
  title: String,
  selectedAction: PadAction,
  onSelect: (PadAction) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
      ActionCategory.entries.forEach { category ->
        val actions = PadAction.entries.filter { it.category == category }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = category.label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            actions.forEach { action ->
              val selected = action == selectedAction
              Surface(
                shape = CircleShape,
                color = if (selected) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.surfaceContainerHigh
                },
                border = if (selected) null else BorderStroke(
                  1.dp,
                  MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                ),
                modifier = Modifier
                  .clip(CircleShape)
                  .clickable { onSelect(action) },
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  if (selected) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onPrimary,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                  Text(
                    text = action.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) {
                      MaterialTheme.colorScheme.onPrimary
                    } else {
                      MaterialTheme.colorScheme.onSurface
                    },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorSwatchRow(
  title: String,
  selectedColorArgb: Long,
  swatches: List<Pair<String, Long>>,
  onColorSelected: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showCustomPicker by remember { mutableStateOf(false) }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
      )
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
      ) {
        Text(
          text = "#%06X".format(selectedColorArgb and 0xFFFFFFL),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
      }
    }
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      swatches.forEach { (name, argb) ->
        val selected = (argb and 0xFFFFFFL) == (selectedColorArgb and 0xFFFFFFL)
        Box(
          modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color(argb))
            .border(
              width = if (selected) 3.dp else 1.dp,
              color = if (selected) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
              },
              shape = CircleShape,
            )
            .clickable { onColorSelected(argb) },
          contentAlignment = Alignment.Center,
        ) {
          if (selected) {
            val luminance = (0.299f * Color(argb).red + 0.587f * Color(argb).green + 0.114f * Color(argb).blue)
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = name,
              tint = if (luminance > 0.6f) Color.Black else Color.White,
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
          .height(36.dp)
          .clip(CircleShape)
          .clickable { showCustomPicker = true },
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Palette,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "Custom",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
          )
        }
      }
    }
  }

  if (showCustomPicker) {
    CustomColorPickerSheet(
      title = title,
      initialArgb = selectedColorArgb,
      onApply = {
        onColorSelected(it)
        showCustomPicker = false
      },
      onDismiss = { showCustomPicker = false },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomColorPickerSheet(
  title: String,
  initialArgb: Long,
  onApply: (Long) -> Unit,
  onDismiss: () -> Unit,
) {
  val initialHsv = remember(initialArgb) {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(initialArgb.toInt(), hsv)
    hsv
  }
  var hue by remember(initialArgb) { mutableFloatStateOf(initialHsv[0]) }
  var sat by remember(initialArgb) { mutableFloatStateOf(initialHsv[1]) }
  var value by remember(initialArgb) { mutableFloatStateOf(initialHsv[2]) }

  val currentColor = Color.hsv(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f))
  val currentArgb = (currentColor.toArgb().toLong() and 0x00FFFFFFL) or 0xFF000000L

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Box(
          modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(currentColor)
            .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "#%06X".format(currentArgb and 0xFFFFFFL),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier
            .clip(CircleShape)
            .clickable { onApply(currentArgb) },
        ) {
          Text(
            text = "Apply",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
          )
        }
      }

      // Hue bar indicator
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(10.dp)
          .clip(CircleShape)
          .background(
            Brush.horizontalGradient(
              listOf(
                Color.Red,
                Color.Yellow,
                Color.Green,
                Color.Cyan,
                Color.Blue,
                Color.Magenta,
                Color.Red,
              ),
            ),
          ),
      )
      SliderWithPillBadge(
        title = "Hue",
        valueText = "${hue.roundToInt()}°",
        value = hue,
        valueRange = 0f..360f,
        onValueChange = { hue = it },
      )
      SliderWithPillBadge(
        title = "Saturation",
        valueText = "${(sat * 100).roundToInt()}%",
        value = sat,
        valueRange = 0f..1f,
        onValueChange = { sat = it },
      )
      SliderWithPillBadge(
        title = "Brightness",
        valueText = "${(value * 100).roundToInt()}%",
        value = value,
        valueRange = 0.08f..1f,
        onValueChange = { value = it },
      )
      Spacer(modifier = Modifier.height(4.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionOnboardingSheet(
  permissionHealth: PermissionHealth,
  onAllowAll: () -> Unit,
  onRequestNotifications: () -> Unit,
  onRequestBattery: () -> Unit,
  onRequestOverlay: () -> Unit,
  onRequestAccessibility: () -> Unit,
  onOpenAppInfo: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val missingCount = listOf(
    permissionHealth.notificationsGranted,
    permissionHealth.ignoringBatteryOptimizations,
    permissionHealth.overlayGranted,
    permissionHealth.accessibilityEnabled,
  ).count { !it }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 22.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = if (permissionHealth.fullyOptimized) {
            StatusGood.copy(alpha = 0.18f)
          } else {
            MaterialTheme.colorScheme.primaryContainer
          },
          modifier = Modifier.size(46.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (permissionHealth.fullyOptimized) Icons.Rounded.CheckCircle else Icons.Rounded.Security,
              contentDescription = null,
              tint = if (permissionHealth.fullyOptimized) StatusGood else MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (permissionHealth.fullyOptimized) "All Permissions Ready" else "Allow zReach Permissions",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = if (permissionHealth.fullyOptimized) {
              "Your Galaxy Z Fold thumb mouse is ready to float cleanly over all apps."
            } else {
              "Enable $missingCount permission${if (missingCount == 1) "" else "s"} so zReach works seamlessly when unfolded."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      PermissionSheetRow(
        icon = Icons.Rounded.NotificationsActive,
        title = "Status Notifications",
        subtitle = "Quick pause/move shade controls & active posture status",
        granted = permissionHealth.notificationsGranted,
        actionText = "Allow",
        onClick = onRequestNotifications,
      )
      PermissionSheetRow(
        icon = Icons.Rounded.BatteryChargingFull,
        title = "Unrestricted Battery",
        subtitle = "Keeps the thumb mouse responsive without Samsung sleep",
        granted = permissionHealth.ignoringBatteryOptimizations,
        actionText = "Exempt",
        onClick = onRequestBattery,
      )
      PermissionSheetRow(
        icon = Icons.Rounded.Layers,
        title = "Display Over Other Apps",
        subtitle = "Enables fallback App Overlay across One UI Multi-Window",
        granted = permissionHealth.overlayGranted,
        actionText = "Allow",
        onClick = onRequestOverlay,
      )
      PermissionSheetRow(
        icon = Icons.Rounded.AccessibilityNew,
        title = "Accessibility Service",
        subtitle = "Required for floating cursor, thumb pad, clicks & scroll gestures",
        granted = permissionHealth.accessibilityEnabled,
        actionText = "Enable",
        onClick = onRequestAccessibility,
      )

      if (!permissionHealth.accessibilityEnabled) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "Installed directly from GitHub? If Samsung grays out Accessibility, open App Info -> ⋮ menu -> Allow restricted settings.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            OutlinedButton(
              onClick = onOpenAppInfo,
              shape = CircleShape,
            ) {
              Text("Open App Info")
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(4.dp))

      if (permissionHealth.fullyOptimized) {
        Button(
          onClick = onDismiss,
          shape = CircleShape,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Start Using zReach",
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(vertical = 4.dp),
          )
        }
      } else {
        Button(
          onClick = onAllowAll,
          shape = CircleShape,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Allow All Permissions ($missingCount remaining)",
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(vertical = 4.dp),
          )
        }
        TextButton(
          onClick = onDismiss,
          shape = CircleShape,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Skip for Now")
        }
      }
    }
  }
}

@Composable
private fun PermissionSheetRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  granted: Boolean,
  actionText: String,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
        contentDescription = null,
        tint = if (granted) StatusGood else MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(22.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (granted) {
        StatusPillBadge(
          text = "Granted",
          containerColor = StatusGood.copy(alpha = 0.18f),
          contentColor = StatusGood,
        )
      } else {
        FilledTonalButton(
          onClick = onClick,
          shape = CircleShape,
        ) {
          Text(actionText)
        }
      }
    }
  }
}

