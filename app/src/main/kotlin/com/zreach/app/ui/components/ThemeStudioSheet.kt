package com.zreach.app.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Button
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zreach.app.data.ImportedImageResult
import com.zreach.app.data.ThemeImageStorage
import com.zreach.app.model.CursorStyle
import com.zreach.app.model.OrbitPillStyle
import com.zreach.app.model.PadCursorTheme
import com.zreach.app.model.PadVisualStyle
import com.zreach.app.model.ZReachPresets
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Registers Android Photo Picker with fallback to document content picker so users can pick
 * local pad backgrounds or cursor badges with zero storage runtime permissions.
 */
@Composable
fun rememberThemeImagePickerLauncher(
  rolePrefix: String,
  onImported: (ImportedImageResult) -> Unit,
): () -> Unit {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  val handlePickedUri: (Uri?) -> Unit = { uri ->
    if (uri != null) {
      scope.launch {
        ThemeImageStorage.importImageFromUri(context, uri, rolePrefix)
          .onSuccess { result -> onImported(result) }
          .onFailure {
            Toast.makeText(context, "Could not load selected image", Toast.LENGTH_SHORT).show()
          }
      }
    }
  }

  val fallbackGetContentLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.GetContent(),
    onResult = handlePickedUri,
  )

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
    onResult = handlePickedUri,
  )

  return {
    runCatching {
      photoPickerLauncher.launch(
        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
      )
    }.onFailure {
      runCatching {
        fallbackGetContentLauncher.launch("image/*")
      }.onFailure {
        Toast.makeText(context, "No image picker available on this device", Toast.LENGTH_SHORT).show()
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ThemeStudioBottomSheet(
  initialTheme: PadCursorTheme,
  editingExisting: Boolean,
  onSaveAndApply: (PadCursorTheme) -> Unit,
  onDeleteTheme: ((PadCursorTheme) -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val context = LocalContext.current
  var draft by remember(initialTheme.id) { mutableStateOf(initialTheme) }
  var nameText by remember(initialTheme.id) {
    mutableStateOf(
      if (editingExisting) initialTheme.name else "${initialTheme.name} Custom",
    )
  }
  var subtitleText by remember(initialTheme.id) {
    mutableStateOf(
      if (editingExisting) initialTheme.subtitle else "Custom Pad & Cursor theme",
    )
  }

  val launchPadPicker = rememberThemeImagePickerLauncher("pad") { result ->
    draft = draft.copy(
      padImagePath = result.filePath,
      padFillColorArgb = result.palette.padFillArgb,
      padSecondaryColorArgb = result.palette.padSecondaryArgb,
      padAccentColorArgb = result.palette.accentArgb,
      cursorColorArgb = result.palette.accentArgb,
      cursorOutlineColorArgb = result.palette.cursorOutlineArgb,
    )
  }

  val launchCursorPicker = rememberThemeImagePickerLauncher("cursor") { result ->
    draft = draft.copy(
      cursorImagePath = result.filePath,
      cursorStyle = CursorStyle.IMAGE_MEDALLION,
      cursorColorArgb = result.palette.accentArgb,
      cursorOutlineColorArgb = result.palette.cursorOutlineArgb,
    )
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
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (editingExisting) "Edit Custom Theme" else "Custom Theme Studio",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "Craft your own pad finish, colors, cursor, and custom artwork",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (editingExisting && onDeleteTheme != null) {
          TextButton(onClick = { onDeleteTheme(initialTheme) }) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = "Delete theme",
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Delete", color = MaterialTheme.colorScheme.error)
          }
        }
      }

      // Live dual pad + cursor stage
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          PadThemeCanvasPreview(
            theme = draft,
            modifier = Modifier.size(86.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
              text = nameText.ifBlank { "Custom Theme" },
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "${draft.padVisualStyle.label} • ${draft.cursorStyle.label}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (draft.padImagePath != null || draft.cursorImagePath != null) {
              StatusPillBadge(
                text = if (draft.padImagePath != null && draft.cursorImagePath != null) {
                  "Pad + Cursor Photos"
                } else if (draft.padImagePath != null) {
                  "Custom Pad Photo"
                } else {
                  "Custom Cursor Photo"
                },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
          CursorThemeCanvasPreview(
            theme = draft,
            cursorSizeDp = 30f,
            modifier = Modifier.size(62.dp),
          )
        }
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 410.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedTextField(
          value = nameText,
          onValueChange = { nameText = it },
          label = { Text("Theme Name") },
          singleLine = true,
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = subtitleText,
          onValueChange = { subtitleText = it },
          label = { Text("Subtitle / Note (Optional)") },
          singleLine = true,
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        )

        // Custom Images Section
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "Custom Photos & Artwork",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.SemiBold,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FilledTonalButton(
                onClick = launchPadPicker,
                shape = CircleShape,
              ) {
                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (draft.padImagePath != null) "Change Pad Image" else "Use Pad Image")
              }
              if (draft.padImagePath != null) {
                FilledTonalButton(
                  onClick = {
                    val extracted = ThemeImageStorage.extractPaletteFromFile(draft.padImagePath)
                    if (extracted != null) {
                      draft = draft.copy(
                        padFillColorArgb = extracted.padFillArgb,
                        padSecondaryColorArgb = extracted.padSecondaryArgb,
                        padAccentColorArgb = extracted.accentArgb,
                        cursorColorArgb = extracted.accentArgb,
                        cursorOutlineColorArgb = extracted.cursorOutlineArgb,
                      )
                    } else {
                      Toast.makeText(context, "Image unavailable", Toast.LENGTH_SHORT).show()
                    }
                  },
                  shape = CircleShape,
                ) {
                  Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Match Palette")
                }
                OutlinedButton(
                  onClick = { draft = draft.copy(padImagePath = null) },
                  shape = CircleShape,
                ) {
                  Icon(Icons.Rounded.HideImage, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Clear Pad Photo")
                }
              }
              FilledTonalButton(
                onClick = launchCursorPicker,
                shape = CircleShape,
              ) {
                Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (draft.cursorImagePath != null) "Change Cursor Photo" else "Cursor Image Badge")
              }
              if (draft.cursorImagePath != null) {
                OutlinedButton(
                  onClick = {
                    draft = draft.copy(
                      cursorImagePath = null,
                      cursorStyle = if (draft.cursorStyle == CursorStyle.IMAGE_MEDALLION) {
                        CursorStyle.POINTER_ARROW
                      } else {
                        draft.cursorStyle
                      },
                    )
                  },
                  shape = CircleShape,
                ) {
                  Text("Clear Cursor Photo")
                }
              }
            }

            if (draft.padImagePath != null) {
              SliderWithPillBadge(
                title = "Image Visibility",
                valueText = "${(draft.padImageOpacity * 100).roundToInt()}%",
                value = draft.padImageOpacity,
                valueRange = 0.15f..1.0f,
                stepSize = 0.05f,
                onValueChange = { draft = draft.copy(padImageOpacity = it) },
              )
              SliderWithPillBadge(
                title = "Glass Tint Overlay",
                valueText = "${(draft.padImageTintAlpha * 100).roundToInt()}%",
                value = draft.padImageTintAlpha,
                valueRange = 0.0f..0.80f,
                stepSize = 0.05f,
                onValueChange = { draft = draft.copy(padImageTintAlpha = it) },
              )
              SliderWithPillBadge(
                title = "Image Crop Zoom",
                valueText = "${"%.2f".format(draft.padImageZoom)}x",
                value = draft.padImageZoom,
                valueRange = 1.0f..2.5f,
                stepSize = 0.10f,
                onValueChange = { draft = draft.copy(padImageZoom = it) },
              )
            }
          }
        }

        Text(
          text = "Thumb Pad Finish",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
        PillChoiceGroup(
          options = PadVisualStyle.entries,
          selected = draft.padVisualStyle,
          labelProvider = { it.label },
          selectedDescription = draft.padVisualStyle.description,
          onSelect = { draft = draft.copy(padVisualStyle = it) },
        )

        Text(
          text = "Orbit Pill Finish",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
        PillChoiceGroup(
          options = OrbitPillStyle.entries,
          selected = draft.orbitPillStyle,
          labelProvider = { it.label },
          selectedDescription = draft.orbitPillStyle.description,
          onSelect = { draft = draft.copy(orbitPillStyle = it) },
        )

        Text(
          text = "Cursor Shape",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
        PillChoiceGroup(
          options = CursorStyle.entries,
          selected = draft.cursorStyle,
          labelProvider = { it.label },
          onSelect = { draft = draft.copy(cursorStyle = it) },
        )

        PillSwitchRow(
          title = "Cursor Aura Glow",
          subtitle = "Add a soft highlight halo around pointer edges",
          checked = draft.cursorGlowEnabled,
          onCheckedChange = { draft = draft.copy(cursorGlowEnabled = it) },
        )
        PillSwitchRow(
          title = "Center Crosshair Guides",
          subtitle = "Show subtle inner tracking reticle",
          checked = draft.padShowCrosshair,
          onCheckedChange = { draft = draft.copy(padShowCrosshair = it) },
        )

        ColorSwatchRow(
          title = "Pad Base Fill Color",
          selectedColorArgb = draft.padFillColorArgb,
          swatches = ZReachPresets.padFillSwatches,
          onColorSelected = { draft = draft.copy(padFillColorArgb = it) },
        )
        ColorSwatchRow(
          title = "Gradient / Secondary Tone",
          selectedColorArgb = draft.padSecondaryColorArgb,
          swatches = ZReachPresets.padFillSwatches,
          onColorSelected = { draft = draft.copy(padSecondaryColorArgb = it) },
        )
        ColorSwatchRow(
          title = "Pad Ring & Orbit Accent",
          selectedColorArgb = draft.padAccentColorArgb,
          swatches = ZReachPresets.accentSwatches,
          onColorSelected = { draft = draft.copy(padAccentColorArgb = it) },
        )
        ColorSwatchRow(
          title = "Cursor Fill Color",
          selectedColorArgb = draft.cursorColorArgb,
          swatches = ZReachPresets.accentSwatches,
          onColorSelected = { draft = draft.copy(cursorColorArgb = it) },
        )
        ColorSwatchRow(
          title = "Cursor Contrast Outline",
          selectedColorArgb = draft.cursorOutlineColorArgb,
          swatches = ZReachPresets.padFillSwatches,
          onColorSelected = { draft = draft.copy(cursorOutlineColorArgb = it) },
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onDismiss,
          shape = CircleShape,
          modifier = Modifier.weight(1f),
        ) {
          Text("Cancel")
        }
        Button(
          onClick = {
            val saved = draft.copy(
              name = nameText.trim().ifBlank { "Custom Theme" },
              subtitle = subtitleText.trim().ifBlank {
                "${draft.padVisualStyle.label} • ${draft.cursorStyle.label}"
              },
              isBuiltIn = false,
              category = "Custom",
            )
            onSaveAndApply(saved)
          },
          shape = CircleShape,
          modifier = Modifier.weight(1.4f),
        ) {
          Text(if (editingExisting) "Update & Apply" else "Save & Apply Theme")
        }
      }
      Spacer(modifier = Modifier.height(2.dp))
    }
  }
}
