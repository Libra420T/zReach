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
    "Cloud Light" to 0xFFEAF1F8L,
  )

  val accentSwatches: List<Pair<String, Long>> = listOf(
    "Sky Cyan" to 0xFF56C2FFL,
    "Emerald Green" to 0xFF54C27FL,
    "Mint Pulse" to 0xFF5CE8B2L,
    "Lavender" to 0xFFB89BFFL,
    "Coral Glow" to 0xFFFF7A8AL,
    "Amber Gold" to 0xFFFFC55CL,
    "Pure White" to 0xFFF4F7FAL,
  )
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
