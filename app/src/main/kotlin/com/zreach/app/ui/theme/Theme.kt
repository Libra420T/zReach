package com.zreach.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.zreach.app.model.AppThemeMode

private val DarkColorScheme = darkColorScheme(
  primary = mdDarkPrimary,
  onPrimary = mdDarkOnPrimary,
  primaryContainer = mdDarkPrimaryContainer,
  onPrimaryContainer = mdDarkOnPrimaryContainer,
  secondary = mdDarkSecondary,
  onSecondary = mdDarkOnSecondary,
  secondaryContainer = mdDarkSecondaryContainer,
  onSecondaryContainer = mdDarkOnSecondaryContainer,
  tertiary = mdDarkTertiary,
  onTertiary = mdDarkOnTertiary,
  tertiaryContainer = mdDarkTertiaryContainer,
  onTertiaryContainer = mdDarkOnTertiaryContainer,
  background = mdDarkBackground,
  onBackground = mdDarkOnBackground,
  surface = mdDarkSurface,
  onSurface = mdDarkOnSurface,
  surfaceVariant = mdDarkSurfaceVariant,
  onSurfaceVariant = mdDarkOnSurfaceVariant,
  surfaceContainerLow = mdDarkSurfaceContainerLow,
  surfaceContainer = mdDarkSurfaceContainer,
  surfaceContainerHigh = mdDarkSurfaceContainerHigh,
  surfaceContainerHighest = mdDarkSurfaceContainerHighest,
  outline = mdDarkOutline,
  outlineVariant = mdDarkOutlineVariant,
)

private val LightColorScheme = lightColorScheme(
  primary = mdLightPrimary,
  onPrimary = mdLightOnPrimary,
  primaryContainer = mdLightPrimaryContainer,
  onPrimaryContainer = mdLightOnPrimaryContainer,
  secondary = mdLightSecondary,
  onSecondary = mdLightOnSecondary,
  secondaryContainer = mdLightSecondaryContainer,
  onSecondaryContainer = mdLightOnSecondaryContainer,
  tertiary = mdLightTertiary,
  onTertiary = mdLightOnTertiary,
  tertiaryContainer = mdLightTertiaryContainer,
  onTertiaryContainer = mdLightOnTertiaryContainer,
  background = mdLightBackground,
  onBackground = mdLightOnBackground,
  surface = mdLightSurface,
  onSurface = mdLightOnSurface,
  surfaceVariant = mdLightSurfaceVariant,
  onSurfaceVariant = mdLightOnSurfaceVariant,
  surfaceContainerLow = mdLightSurfaceContainerLow,
  surfaceContainer = mdLightSurfaceContainer,
  surfaceContainerHigh = mdLightSurfaceContainerHigh,
  surfaceContainerHighest = mdLightSurfaceContainerHighest,
  outline = mdLightOutline,
  outlineVariant = mdLightOutlineVariant,
)

val ZReachShapes = Shapes(
  extraSmall = RoundedCornerShape(10.dp),
  small = RoundedCornerShape(14.dp),
  medium = RoundedCornerShape(20.dp),
  large = RoundedCornerShape(26.dp),
  extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun ZReachTheme(
  themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  dynamicColor: Boolean = true,
  content: @Composable () -> Unit,
) {
  val darkTheme = when (themeMode) {
    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    AppThemeMode.DARK -> true
    AppThemeMode.LIGHT -> false
  }

  val colorScheme = when {
    dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      val context = LocalContext.current
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    darkTheme -> DarkColorScheme
    else -> LightColorScheme
  }

  MaterialTheme(
    colorScheme = colorScheme,
    shapes = ZReachShapes,
    typography = Typography,
    content = content,
  )
}
