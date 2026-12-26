package com.zreach.app.model

import com.zreach.app.data.ThemeImageStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZReachConfigTest {

  @Test
  fun serializerRoundTrip_preservesAndNormalizesFields() {
    val rawConfig = ZReachConfig(
      enabled = true,
      padDiameterDp = 192f,
      padActiveOpacity = 0.77f,
      padFillColorArgb = 0xFF1A1733L,
      cursorStyle = CursorStyle.CROSSHAIR,
      singleTapAction = PadAction.TAP_AT_CURSOR,
      doubleTapAction = PadAction.NAV_BACK,
      tapAndHoldAction = PadAction.RADIAL_QUICK_MENU,
      excludedPackages = setOf("com.example.game"),
    )

    val json = ZReachConfigSerializer.encode(rawConfig)
    val decoded = ZReachConfigSerializer.decode(json)

    assertTrue(decoded.isSuccess)
    assertEquals(rawConfig.normalized(), decoded.getOrThrow())
  }

  @Test
  fun normalize_clampsOutOfBoundsValuesSafely() {
    val extreme = ZReachConfig(
      padDiameterDp = 999f,
      padActiveOpacity = 2.0f,
      cursorSpeed = 0.01f,
      minUnfoldedWidthDp = 100,
    ).normalized()

    assertEquals(260f, extreme.padDiameterDp)
    assertEquals(1.0f, extreme.padActiveOpacity)
    assertEquals(0.5f, extreme.cursorSpeed)
    assertEquals(460, extreme.minUnfoldedWidthDp)
  }

  @Test
  fun presets_applyWithoutInvalidatingBounds() {
    val base = ZReachConfig()
    ZReachPresets.all.forEach { preset ->
      val applied = preset.transform(base).normalized()
      assertTrue(applied.padDiameterDp in 96f..260f)
      assertTrue(applied.padActiveOpacity in 0.15f..1.0f)
    }
  }

  @Test
  fun decodeLegacyV100Json_appliesNewV108DefaultsCleanly() {
    val legacyJson = """
      {
        "enabled": true,
        "padDiameterDp": 164.0,
        "padActiveOpacity": 0.73,
        "singleTapAction": "TAP_AT_CURSOR"
      }
    """.trimIndent()

    val decoded = ZReachConfigSerializer.decode(legacyJson)
    assertTrue(decoded.isSuccess)
    val cfg = decoded.getOrThrow()
    assertEquals(164f, cfg.padDiameterDp, 0.01f)
    assertEquals(true, cfg.flexAutoDockLowerHalf)
    assertEquals(true, cfg.scrollMomentumEnabled)
    assertEquals(false, cfg.tapExitsScrollMode)
    assertEquals(true, cfg.hideOverlayOnScreenshot)
  }

  @Test
  fun swapPadSideAction_roundTripsThroughSerializer() {
    val config = ZReachConfig(
      singleTapAction = PadAction.TAP_AT_CURSOR,
      doubleTapAction = PadAction.SWAP_PAD_SIDE,
      tapAndHoldAction = PadAction.SWAP_PAD_SIDE,
      flexAutoDockLowerHalf = false,
      scrollMomentumEnabled = false,
      tapExitsScrollMode = true,
      hideOverlayOnScreenshot = false,
    )

    val json = ZReachConfigSerializer.encode(config)
    val decoded = ZReachConfigSerializer.decode(json)

    assertTrue(decoded.isSuccess)
    assertEquals(config.normalized(), decoded.getOrThrow())
  }

  @Test
  fun builtInThemes_haveUniqueIdsAndApplyCleanly() {
    val ids = ZReachThemes.builtIn.map { it.id }
    assertEquals(ids.size, ids.toSet().size)
    assertTrue(ZReachThemes.builtIn.size >= 12)

    val base = ZReachConfig(padDiameterDp = 172f)
    ZReachThemes.builtIn.forEach { theme ->
      val applied = base.applyTheme(theme)
      assertEquals(theme.id, applied.activeThemeId)
      assertEquals(172f, applied.padDiameterDp, 0.01f)
      assertEquals(theme.padVisualStyle, applied.padVisualStyle)
      assertEquals(theme.cursorStyle, applied.cursorStyle)
    }
  }

  @Test
  fun customThemeSnapshot_roundTripsWithImagesAndGradientThroughJson() {
    val customTheme = ZReachConfig(
      padVisualStyle = PadVisualStyle.GRADIENT_AURORA,
      padFillColorArgb = 0xFF182233L,
      padSecondaryColorArgb = 0xFF2B4C7EL,
      padAccentColorArgb = 0xFFFF7A8AL,
      orbitPillStyle = OrbitPillStyle.NEON_OUTLINE,
      cursorStyle = CursorStyle.IMAGE_MEDALLION,
      cursorGlowEnabled = true,
      padImagePath = "/data/user/0/com.zreach.app/files/theme_images/pad_sample.png",
      padImageOpacity = 0.78f,
      padImageTintAlpha = 0.25f,
      padImageZoom = 1.45f,
      cursorImagePath = "/data/user/0/com.zreach.app/files/theme_images/cursor_sample.png",
    ).snapshotAsCustomTheme(id = "user_sunset", name = "My Sunset")

    val config = ZReachConfig(customThemes = listOf(customTheme)).applyTheme(customTheme)
    val decoded = ZReachConfigSerializer.decode(ZReachConfigSerializer.encode(config)).getOrThrow()

    assertEquals(1, decoded.customThemes.size)
    assertEquals("user_sunset", decoded.activeThemeId)
    assertEquals(customTheme, decoded.customThemes.first())
    assertEquals(1.45f, decoded.padImageZoom, 0.001f)
    assertEquals(CursorStyle.IMAGE_MEDALLION, decoded.cursorStyle)
  }

  @Test
  fun normalize_clampsImageZoomTintAndOpacityBounds() {
    val clamped = ZReachConfig(
      padImageOpacity = 2.5f,
      padImageTintAlpha = -0.5f,
      padImageZoom = 9.0f,
    ).normalized()

    assertEquals(1.0f, clamped.padImageOpacity, 0.001f)
    assertEquals(0.0f, clamped.padImageTintAlpha, 0.001f)
    assertEquals(2.5f, clamped.padImageZoom, 0.001f)
  }

  @Test
  fun isLightColor_distinguishesLightPearlFromDarkObsidian() {
    assertFalse(ZReachThemes.isLightColor(0xFF131D29L))
    assertTrue(ZReachThemes.isLightColor(0xFFEAF1F8L))
    assertTrue(ZReachThemes.isLightColor(0xFFF4F7FAL))
  }

  @Test
  fun extractPaletteFromPixels_producesMoodyFillAndVividAccent() {
    // Rich emerald-teal image sample pixels
    val pixels = IntArray(64) { idx ->
      if (idx % 4 == 0) 0xFF28E095.toInt() else 0xFF16523E.toInt()
    }
    val palette = ThemeImageStorage.extractPaletteFromPixels(pixels)

    assertFalse(ZReachThemes.isLightColor(palette.padFillArgb))
    assertTrue((palette.accentArgb and 0xFF000000L) == 0xFF000000L)
    assertTrue(palette.padFillArgb != palette.accentArgb)

    val emptyPalette = ThemeImageStorage.extractPaletteFromPixels(IntArray(16) { 0x00000000 })
    assertEquals(0xFF131D29L, emptyPalette.padFillArgb)
  }
}
