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
}
