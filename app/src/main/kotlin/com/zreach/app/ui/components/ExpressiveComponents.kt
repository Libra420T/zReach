package com.zreach.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
  val scrollState = rememberScrollState()
  val tabs = SettingsTab.entries

  LaunchedEffect(selectedTab, scrollState.maxValue) {
    if (scrollState.maxValue > 0 && tabs.size > 1) {
      val targetScroll = (scrollState.maxValue * selectedTab.ordinal.toFloat() / (tabs.size - 1)).roundToInt()
      scrollState.animateScrollTo(targetScroll)
    }
  }

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    tonalElevation = 2.dp,
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val useEqualWidth = maxWidth >= 500.dp
      val isCompactCover = maxWidth < 400.dp
      Row(
        modifier = if (useEqualWidth) {
          Modifier
            .fillMaxWidth()
            .padding(4.dp)
        } else {
          Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(4.dp)
        },
        horizontalArrangement = Arrangement.spacedBy(if (isCompactCover) 2.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        tabs.forEach { tab ->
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
            modifier = (if (useEqualWidth) Modifier.weight(1f) else Modifier)
              .clip(CircleShape)
              .clickable { onSelectTab(tab) },
          ) {
            Row(
              modifier = Modifier.padding(
                horizontal = if (isCompactCover) 11.dp else 14.dp,
                vertical = if (isCompactCover) 9.dp else 10.dp,
              ),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(
                if (isCompactCover) 4.dp else 6.dp,
                Alignment.CenterHorizontally,
              ),
            ) {
              icons[tab]?.let { icon ->
                Icon(
                  imageVector = icon,
                  contentDescription = null,
                  tint = contentColor,
                  modifier = Modifier.size(if (isCompactCover) 16.dp else 18.dp),
                )
              }
              Text(
                text = tab.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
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
  stepSize: Float? = null,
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
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (stepSize != null) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surfaceContainerHighest,
              modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable {
                  val stepped = (value - stepSize).coerceIn(valueRange.start, valueRange.endInclusive)
                  draftValue = stepped
                  onValueChange(stepped)
                },
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.Remove,
                  contentDescription = "Decrease $title",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(16.dp),
                )
              }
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
          if (stepSize != null) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surfaceContainerHighest,
              modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable {
                  val stepped = (value + stepSize).coerceIn(valueRange.start, valueRange.endInclusive)
                  draftValue = stepped
                  onValueChange(stepped)
                },
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.Add,
                  contentDescription = "Increase $title",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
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
  selectedDescription: String? = null,
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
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
    if (!selectedDescription.isNullOrBlank()) {
      Text(
        text = selectedDescription,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionPickerBottomSheet(
  title: String,
  selectedAction: PadAction,
  onSelect: (PadAction) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var query by remember { mutableStateOf("") }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = { Text("Search actions (click, scroll, back, screenshot...)") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
          if (query.isNotEmpty()) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable { query = "" },
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
              }
            }
          }
        },
        singleLine = true,
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth(),
      )
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 430.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        ActionCategory.entries.forEach { category ->
          val actions = PadAction.entries.filter { act ->
            act.category == category && (
              query.isBlank() ||
                act.label.contains(query, ignoreCase = true) ||
                act.shortLabel.contains(query, ignoreCase = true) ||
                act.description.contains(query, ignoreCase = true)
              )
          }
          if (actions.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = category.label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
              )
              actions.forEach { action ->
                val selected = action == selectedAction
                Surface(
                  shape = RoundedCornerShape(20.dp),
                  color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                  } else {
                    MaterialTheme.colorScheme.surfaceContainer
                  },
                  border = if (selected) {
                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                  } else {
                    null
                  },
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onSelect(action) },
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = action.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) {
                          MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                          MaterialTheme.colorScheme.onSurface
                        },
                      )
                      Text(
                        text = action.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) {
                          MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        } else {
                          MaterialTheme.colorScheme.onSurfaceVariant
                        },
                      )
                    }
                    if (selected) {
                      Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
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
              "Your foldable & tablet thumb mouse is ready to float cleanly over all apps."
            } else {
              "Enable $missingCount permission${if (missingCount == 1) "" else "s"} so zReach works seamlessly across foldables & tablets."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        StatusPillBadge(
          text = "${4 - missingCount}/4",
          containerColor = if (permissionHealth.fullyOptimized) {
            StatusGood.copy(alpha = 0.18f)
          } else {
            MaterialTheme.colorScheme.secondaryContainer
          },
          contentColor = if (permissionHealth.fullyOptimized) {
            StatusGood
          } else {
            MaterialTheme.colorScheme.onSecondaryContainer
          },
        )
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
        subtitle = "Keeps the thumb mouse responsive without OEM background sleep",
        granted = permissionHealth.ignoringBatteryOptimizations,
        actionText = "Exempt",
        onClick = onRequestBattery,
      )
      PermissionSheetRow(
        icon = Icons.Rounded.Layers,
        title = "Display Over Other Apps",
        subtitle = "Enables fallback App Overlay across split-screen & multi-window",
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
              text = "Installed directly from GitHub? If Android grays out Accessibility, open App Info -> ⋮ menu -> Allow restricted settings.",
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

private data class SettingDirectoryItem(
  val title: String,
  val summary: String,
  val tab: SettingsTab,
  val keywords: String,
)

private val zReachSettingsDirectory = listOf(
  SettingDirectoryItem("Fold Activation Mode", "Unfolded Only, Flat Unfolded, Always Active, or Manual", SettingsTab.OVERVIEW, "fold activation unfolded flat always manual"),
  SettingDirectoryItem("Quick Fold Profiles", "1-tap presets plus Swap Side, Center, and Pill quick actions", SettingsTab.OVERVIEW, "preset profile stealth neon left hand swap side mirror"),
  SettingDirectoryItem("Live Interactive Playground", "Test pointer steering, clicking, and smooth scrolling safely in-app", SettingsTab.OVERVIEW, "sandbox playground test preview"),
  SettingDirectoryItem("Pad Position & Snapping", "Presets, X/Y sliders, edge margin, swap side, lock position, landscape memory", SettingsTab.PAD_STYLE, "position left right top bottom edge margin lock snap landscape swap mirror"),
  SettingDirectoryItem("Collapsible Edge Pill Handle", "Minimize pad into an edge handle & pick Left/Right dock edge", SettingsTab.PAD_STYLE, "pill collapse minimize edge handle"),
  SettingDirectoryItem("Pad Size & Cursor Speed", "Pad diameter, cursor size, speed, acceleration curve, tap deadzone", SettingsTab.PAD_STYLE, "diameter size speed sensitivity acceleration deadzone slop"),
  SettingDirectoryItem("Rim Continuous Glide", "Hold thumb near the outer ring to glide across wide screens", SettingsTab.PAD_STYLE, "rim glide continuous edge"),
  SettingDirectoryItem("Opacity & Idle Auto-Fade", "Active/idle opacity, cursor opacity, timeout, hide cursor or screenshot overlays", SettingsTab.PAD_STYLE, "opacity fade idle transparent dim hide cursor timeout screenshot"),
  SettingDirectoryItem("Colors, Themes, Images & Orbit Pills", "12 built-in themes, custom theme creator, pad/cursor images, gradients, shapes & orbit pills", SettingsTab.PAD_STYLE, "theme preset custom image photo wallpaper gallery gradient chrome aurora neon glow dart reticle medallion orbit pill style color"),
  SettingDirectoryItem("Single Tap (Click)", "Action on tap & instant single-tap response toggle", SettingsTab.GESTURES, "tap click single instant"),
  SettingDirectoryItem("Double Tap & Drag", "Double-click action, detection window ms, double-tap & hold to drag", SettingsTab.GESTURES, "double click tap drag hold window"),
  SettingDirectoryItem("Tap & Hold (Long Press)", "Long press action and hold trigger delay ms", SettingsTab.GESTURES, "long press hold radial menu drag lock delay"),
  SettingDirectoryItem("Scroll Mode, Momentum, Rim Scroll & Haptics", "Outer rim scroll, momentum fling, tap-to-exit scroll, speed, direction, vibration", SettingsTab.GESTURES, "scroll rim momentum fling tap exit speed natural direction haptic vibration"),
  SettingDirectoryItem("Permissions & Restricted Guide", "Accessibility Service, Display Over Other Apps, Battery, Notifications", SettingsTab.FOLD_SYSTEM, "permission accessibility overlay battery notification sideload"),
  SettingDirectoryItem("Detected Hardware & Form Factor", "Brand, hardware & model identifier, form-factor override & 1-tap auto-tune", SettingsTab.FOLD_SYSTEM, "device brand model hardware samsung google pixel motorola razr oneplus xiaomi oppo vivo honor lenovo flip tablet form factor auto tune"),
  SettingDirectoryItem("Overlay Window Engine", "Auto (Smart), Accessibility Layer, App Overlay & live attach status", SettingsTab.FOLD_SYSTEM, "overlay window engine auto smart accessibility layer attach"),
  SettingDirectoryItem("Fold Threshold, Tabletop Dock, Camera & Exclusions", "Min unfolded dp, tabletop lower-half dock, auto-pause camera & apps, keyboard", SettingsTab.FOLD_SYSTEM, "threshold width dp tabletop flex hinge dock keyboard exclude block pause camera apps"),
  SettingDirectoryItem("Theme, JSON Backup, Updates & Reset", "System/Dark/Light theme, Material You, Export/Import JSON, GitHub Releases, Reset", SettingsTab.FOLD_SYSTEM, "theme dark light dynamic colors export import backup reset github releases update version"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSearchSheet(
  onNavigateToTab: (SettingsTab) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var query by remember { mutableStateOf("") }
  val matches = remember(query) {
    if (query.isBlank()) zReachSettingsDirectory
    else zReachSettingsDirectory.filter { item ->
      item.title.contains(query, ignoreCase = true) ||
        item.summary.contains(query, ignoreCase = true) ||
        item.keywords.contains(query, ignoreCase = true) ||
        item.tab.label.contains(query, ignoreCase = true)
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = "Find Any Option",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = { Text("Type opacity, scroll, color, double tap, battery...") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
          if (query.isNotEmpty()) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable { query = "" },
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
              }
            }
          }
        },
        singleLine = true,
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth(),
      )
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 420.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (matches.isEmpty()) {
          Text(
            text = "No matching setting found for \"$query\".",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 12.dp),
          )
        } else {
          matches.forEach { item ->
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = MaterialTheme.colorScheme.surfaceContainer,
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable {
                  onNavigateToTab(item.tab)
                  onDismiss()
                },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Text(
                    text = item.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                StatusPillBadge(
                  text = item.tab.label,
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
          }
        }
      }
    }
  }
}


