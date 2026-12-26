package com.zreach.app.model

import kotlinx.serialization.json.Json

data class ZReachPreset(
  val id: String,
  val name: String,
  val subtitle: String,
  val transform: (ZReachConfig) -> ZReachConfig,
)

object ZReachPresets {
  val all: List<ZReachPreset> = listOf(
    ZReachPreset(
      id = "zfold_right",
      name = "Z Fold Right",
      subtitle = "Tuned for right thumb on 8\" inner screen",
    ) { current ->
      current.copy(
        activationMode = ActivationMode.UNFOLDED_ONLY,
        padPositionPreset = PadPositionPreset.BOTTOM_RIGHT,
        padXPct = PadPositionPreset.BOTTOM_RIGHT.xPct,
        padYPct = PadPositionPreset.BOTTOM_RIGHT.yPct,
        collapsedPillSide = EdgeSide.RIGHT,
        padDiameterDp = 164f,
        padActiveOpacity = 0.88f,
        padIdleOpacity = 0.34f,
        padVisualStyle = PadVisualStyle.FROSTED_RING,
        padFillColorArgb = 0xFF131D29L,
        padAccentColorArgb = 0xFF56C2FFL,
        cursorColorArgb = 0xFF56C2FFL,
        cursorStyle = CursorStyle.POINTER_ARROW,
        cursorSpeed = 1.90f,
        singleTapAction = PadAction.TAP_AT_CURSOR,
        doubleTapAction = PadAction.DOUBLE_TAP_AT_CURSOR,
        tapAndHoldAction = PadAction.LONG_PRESS_AT_CURSOR,
      )
    },
    ZReachPreset(
      id = "left_handed",
      name = "Left-Handed",
      subtitle = "Anchored bottom-left with mirrored pill edge",
    ) { current ->
      current.copy(
        padPositionPreset = PadPositionPreset.BOTTOM_LEFT,
        padXPct = PadPositionPreset.BOTTOM_LEFT.xPct,
        padYPct = PadPositionPreset.BOTTOM_LEFT.yPct,
        landscapePadXPct = 0.14f,
        landscapePadYPct = 0.74f,
        collapsedPillSide = EdgeSide.LEFT,
        padDiameterDp = 164f,
      )
    },
    ZReachPreset(
      id = "stealth",
      name = "Stealth Glass",
      subtitle = "Compact, ultra-subtle low opacity & dot cursor",
    ) { current ->
      current.copy(
        padDiameterDp = 136f,
        padActiveOpacity = 0.62f,
        padIdleOpacity = 0.16f,
        padVisualStyle = PadVisualStyle.MINIMAL_OUTLINE,
        padFillColorArgb = 0xFF0E1117L,
        padAccentColorArgb = 0xFF9AD5FFL,
        cursorStyle = CursorStyle.MINIMAL_DOT,
        cursorSizeDp = 22f,
        padShowCrosshair = false,
        padShowOrbitButtons = false,
        idleTimeoutSeconds = 4,
      )
    },
    ZReachPreset(
      id = "high_contrast",
      name = "Neon Precision",
      subtitle = "High-visibility neon halo & crosshair pointer",
    ) { current ->
      current.copy(
        padDiameterDp = 188f,
        padActiveOpacity = 0.94f,
        padIdleOpacity = 0.48f,
        padVisualStyle = PadVisualStyle.NEON_GLOW,
        padFillColorArgb = 0xFF101324L,
        padAccentColorArgb = 0xFF7DF9B8L,
        cursorColorArgb = 0xFF7DF9B8L,
        cursorOutlineColorArgb = 0xFF04070CL,
        cursorStyle = CursorStyle.CROSSHAIR,
        cursorSizeDp = 34f,
        padShowCrosshair = true,
        padShowOrbitButtons = true,
      )
    },
    ZReachPreset(
      id = "flex_media",
      name = "Flex Tabletop",
      subtitle = "Large trackpad for half-open desk browsing",
    ) { current ->
      current.copy(
        activationMode = ActivationMode.UNFOLDED_ONLY,
        padPositionPreset = PadPositionPreset.MID_RIGHT,
        padXPct = 0.78f,
        padYPct = 0.74f,
        padDiameterDp = 204f,
        cursorSpeed = 2.25f,
        rimScrollEnabled = true,
        tapAndHoldAction = PadAction.RADIAL_QUICK_MENU,
      )
    },
  )

  val padFillSwatches: List<Pair<String, Long>> = listOf(
    "Obsidian" to 0xFF131D29L,
    "Charcoal" to 0xFF1B1C20L,
    "Midnight Indigo" to 0xFF1A1733L,
    "Forest Slate" to 0xFF122320L,
    "Plum Dusk" to 0xFF281726L,
    "Crimson Noir" to 0xFF261118L,
    "Titanium" to 0xFF252930L,
    "Warm Mocha" to 0xFF261D14L,
    "Cloud Light" to 0xFFEAF1F8L,
    "Pure Obsidian" to 0xFF0A0D12L,
  )

  val accentSwatches: List<Pair<String, Long>> = listOf(
    "Sky Cyan" to 0xFF56C2FFL,
    "Samsung Blue" to 0xFF78B9FFL,
    "Emerald Green" to 0xFF54C27FL,
    "Mint Pulse" to 0xFF5CE8B2L,
    "Lavender" to 0xFFB89BFFL,
    "Cyber Orchid" to 0xFFEA80FCL,
    "Coral Glow" to 0xFFFF7A8AL,
    "Crimson Flame" to 0xFFFF5263L,
    "Amber Gold" to 0xFFFFC55CL,
    "Cobalt Ink" to 0xFF1967D2L,
    "Pure White" to 0xFFF4F7FAL,
  )
}

object ZReachThemes {
  val builtIn: List<PadCursorTheme> = listOf(
    PadCursorTheme(
      id = "arctic_glass",
      name = "Arctic Glass",
      subtitle = "Frosted sapphire glass with pointer arrow",
      isBuiltIn = true,
      category = "Glass",
      padVisualStyle = PadVisualStyle.FROSTED_RING,
      padFillColorArgb = 0xFF131D29L,
      padSecondaryColorArgb = 0xFF1F3859L,
      padAccentColorArgb = 0xFF56C2FFL,
      padActiveOpacity = 0.88f,
      padIdleOpacity = 0.34f,
      orbitPillStyle = OrbitPillStyle.MATCH_THEME,
      cursorStyle = CursorStyle.POINTER_ARROW,
      cursorColorArgb = 0xFF56C2FFL,
      cursorOutlineColorArgb = 0xFF0A0F14L,
      cursorGlowEnabled = true,
    ),
    PadCursorTheme(
      id = "one_ui_cobalt",
      name = "One Cobalt",
      subtitle = "Dual-tone Fold blue gradient & luminous dart",
      isBuiltIn = true,
      category = "Gradient",
      padVisualStyle = PadVisualStyle.GRADIENT_AURORA,
      padFillColorArgb = 0xFF0F1D36L,
      padSecondaryColorArgb = 0xFF284F96L,
      padAccentColorArgb = 0xFF78B9FFL,
      padActiveOpacity = 0.90f,
      padIdleOpacity = 0.38f,
      orbitPillStyle = OrbitPillStyle.FROSTED_CAPSULE,
      cursorStyle = CursorStyle.LUMINOUS_DART,
      cursorColorArgb = 0xFF8EC8FFL,
      cursorOutlineColorArgb = 0xFF091224L,
      cursorGlowEnabled = true,
    ),
    PadCursorTheme(
      id = "obsidian_neon",
      name = "Obsidian Neon",
      subtitle = "Cyber glow halo & high-precision crosshair",
      isBuiltIn = true,
      category = "Neon",
      padVisualStyle = PadVisualStyle.NEON_GLOW,
      padFillColorArgb = 0xFF0D1021L,
      padSecondaryColorArgb = 0xFF182A3EL,
      padAccentColorArgb = 0xFF7DF9B8L,
      padActiveOpacity = 0.94f,
      padIdleOpacity = 0.44f,
      orbitPillStyle = OrbitPillStyle.NEON_OUTLINE,
      cursorStyle = CursorStyle.CROSSHAIR,
      cursorColorArgb = 0xFF7DF9B8L,
      cursorOutlineColorArgb = 0xFF04070CL,
      cursorGlowEnabled = true,
    ),
    PadCursorTheme(
      id = "titanium_chrome",
      name = "Fold Titanium",
      subtitle = "Brushed metallic sheen & sculpted dart",
      isBuiltIn = true,
      category = "Metallic",
      padVisualStyle = PadVisualStyle.ORBITAL_SHEEN,
      padFillColorArgb = 0xFF20242BL,
      padSecondaryColorArgb = 0xFF424954L,
      padAccentColorArgb = 0xFFE6EEF8L,
      padActiveOpacity = 0.90f,
      padIdleOpacity = 0.36f,
      orbitPillStyle = OrbitPillStyle.MATCH_THEME,
      cursorStyle = CursorStyle.LUMINOUS_DART,
      cursorColorArgb = 0xFFF4F7FAL,
      cursorOutlineColorArgb = 0xFF13161BL,
      cursorGlowEnabled = false,
    ),
    PadCursorTheme(
      id = "cyber_orchid",
      name = "Cyber Orchid",
      subtitle = "Violet neon aura & precision ring cursor",
      isBuiltIn = true,
      category = "Neon",
      padVisualStyle = PadVisualStyle.NEON_GLOW,
      padFillColorArgb = 0xFF1A1029L,
      padSecondaryColorArgb = 0xFF3E1961L,
      padAccentColorArgb = 0xFFEA80FCL,
      padActiveOpacity = 0.92f,
      padIdleOpacity = 0.40f,
      orbitPillStyle = OrbitPillStyle.NEON_OUTLINE,
      cursorStyle = CursorStyle.PRECISION_RING,
      cursorColorArgb = 0xFFEA80FCL,
      cursorOutlineColorArgb = 0xFF0D0714L,
      cursorGlowEnabled = true,
    ),
    PadCursorTheme(
      id = "emerald_aurora",
      name = "Emerald Aurora",
      subtitle = "Deep forest jade gradient & crisp green arrow",
      isBuiltIn = true,
      category = "Gradient",
      padVisualStyle = PadVisualStyle.GRADIENT_AURORA,
      padFillColorArgb = 0xFF0D201AL,
      padSecondaryColorArgb = 0xFF194B38L,
      padAccentColorArgb = 0xFF54C27FL,
      padActiveOpacity = 0.88f,
      padIdleOpacity = 0.34f,
      orbitPillStyle = OrbitPillStyle.MATCH_THEME,
      cursorStyle = CursorStyle.POINTER_ARROW,
      cursorColorArgb = 0xFF5CE8B2L,
      cursorOutlineColorArgb = 0xFF06120EL,
      cursorGlowEnabled = true,
    ),
    PadCursorTheme(
      id = "sunset_coral",
      name = "Sunset Coral",
      subtitle = "Warm dusk plum blend & coral luminous dart",
      isBuiltIn = true,
      category = "Gradient",
      padVisualStyle = PadVisualStyle.GRADIENT_AURORA,
      padFillColorArgb = 0xFF281520L,
      padSecondaryColorArgb = 0xFF5C2332L,
      padAccentColorArgb = 0xFFFF7A8AL,
      padActiveOpacity = 0.90f,
      padIdleOpacity = 0.36f,
      orbitPillStyle = OrbitPillStyle.FROSTED_CAPSULE,
      cursorStyle = CursorStyle.LUMINOUS_DART,
      cursorColorArgb = 0xFFFF8F9CL,
      cursorOutlineColorArgb = 0xFF180910L,
      cursorGlowEnabled = true,
    ),
    PadCursorTheme(
      id = "solar_amber",
      name = "Solar Amber",
      subtitle = "Burnished bronze bezel & gold target reticle",
      isBuiltIn = true,
      category = "Metallic",
      padVisualStyle = PadVisualStyle.ORBITAL_SHEEN,
      padFillColorArgb = 0xFF241B0FL,
      padSecondaryColorArgb = 0xFF4D3718L,
      padAccentColorArgb = 0xFFFFC55CL,
      padActiveOpacity = 0.90f,
      padIdleOpacity = 0.36f,
      orbitPillStyle = OrbitPillStyle.MATCH_THEME,
      cursorStyle = CursorStyle.TARGET_RETICLE,
      cursorColorArgb = 0xFFFFC55CL,
      cursorOutlineColorArgb = 0xFF140D05L,
      cursorGlowEnabled = true,
    ),
    PadCursorTheme(
      id = "crimson_stealth",
      name = "Crimson Ops",
      subtitle = "Carbon tactical glass & red target reticle",
      isBuiltIn = true,
      category = "Neon",
      padVisualStyle = PadVisualStyle.NEON_GLOW,
      padFillColorArgb = 0xFF140D10L,
      padSecondaryColorArgb = 0xFF36121BL,
      padAccentColorArgb = 0xFFFF5263L,
      padActiveOpacity = 0.92f,
      padIdleOpacity = 0.38f,
      orbitPillStyle = OrbitPillStyle.NEON_OUTLINE,
      cursorStyle = CursorStyle.TARGET_RETICLE,
      cursorColorArgb = 0xFFFF5263L,
      cursorOutlineColorArgb = 0xFF0A0507L,
      cursorGlowEnabled = true,
    ),
    PadCursorTheme(
      id = "matcha_matte",
      name = "Matcha Tonal",
      subtitle = "Soft matte sage surface & mint precision ring",
      isBuiltIn = true,
      category = "Tonal",
      padVisualStyle = PadVisualStyle.SOLID_TONAL,
      padFillColorArgb = 0xFF1B2820L,
      padSecondaryColorArgb = 0xFF2C4234L,
      padAccentColorArgb = 0xFFAEE8C3L,
      padActiveOpacity = 0.92f,
      padIdleOpacity = 0.40f,
      orbitPillStyle = OrbitPillStyle.SOLID_CHIP,
      cursorStyle = CursorStyle.PRECISION_RING,
      cursorColorArgb = 0xFFAEE8C3L,
      cursorOutlineColorArgb = 0xFF0E1711L,
      cursorGlowEnabled = false,
    ),
    PadCursorTheme(
      id = "frosted_pearl",
      name = "Frosted Pearl",
      subtitle = "Bright daylight glass with crisp cobalt pointer",
      isBuiltIn = true,
      category = "Light",
      padVisualStyle = PadVisualStyle.FROSTED_RING,
      padFillColorArgb = 0xFFEAF1F8L,
      padSecondaryColorArgb = 0xFFCBDDF0L,
      padAccentColorArgb = 0xFF1967D2L,
      padActiveOpacity = 0.92f,
      padIdleOpacity = 0.42f,
      orbitPillStyle = OrbitPillStyle.FROSTED_CAPSULE,
      cursorStyle = CursorStyle.POINTER_ARROW,
      cursorColorArgb = 0xFF1967D2L,
      cursorOutlineColorArgb = 0xFFFFFFFFL,
      cursorGlowEnabled = true,
    ),
    PadCursorTheme(
      id = "ghost_minimal",
      name = "Ghost Minimal",
      subtitle = "Featherweight clear outline & subtle dot cursor",
      isBuiltIn = true,
      category = "Minimal",
      padVisualStyle = PadVisualStyle.MINIMAL_OUTLINE,
      padFillColorArgb = 0xFF0E1117L,
      padSecondaryColorArgb = 0xFF171E29L,
      padAccentColorArgb = 0xFF9AD5FFL,
      padActiveOpacity = 0.66f,
      padIdleOpacity = 0.18f,
      padShowCrosshair = false,
      padShowOrbitButtons = false,
      orbitPillStyle = OrbitPillStyle.FROSTED_CAPSULE,
      cursorStyle = CursorStyle.MINIMAL_DOT,
      cursorColorArgb = 0xFF9AD5FFL,
      cursorOutlineColorArgb = 0xFF090B0FL,
      cursorGlowEnabled = false,
    ),
  )

  fun findById(id: String, customThemes: List<PadCursorTheme>): PadCursorTheme? =
    customThemes.firstOrNull { it.id == id } ?: builtIn.firstOrNull { it.id == id }

  fun isLightColor(argb: Long): Boolean {
    val r = ((argb shr 16) and 0xFFL) / 255f
    val g = ((argb shr 8) and 0xFFL) / 255f
    val b = (argb and 0xFFL) / 255f
    return (0.299f * r + 0.587f * g + 0.114f * b) > 0.60f
  }
}

object ZReachConfigSerializer {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = true
  }

  fun encode(config: ZReachConfig): String = json.encodeToString(config.normalized())

  fun decode(raw: String): Result<ZReachConfig> = runCatching {
    json.decodeFromString<ZReachConfig>(raw).normalized()
  }
}
