package com.zreach.app.model

import org.junit.Assert.assertEquals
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
}
