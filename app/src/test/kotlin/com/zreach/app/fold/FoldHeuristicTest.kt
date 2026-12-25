package com.zreach.app.fold

import com.zreach.app.model.ActivationMode
import com.zreach.app.model.DeviceFormFactor
import com.zreach.app.model.DisplaySnapshot
import com.zreach.app.model.FoldFeatureKind
import com.zreach.app.model.FoldPosture
import com.zreach.app.model.HardwareSignalInput
import com.zreach.app.model.ZReachConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldHeuristicTest {

  @Test
  fun galaxyZFoldCoverDisplay_classifiedAsFoldedCover() {
    // Typical Galaxy Z Fold cover display: narrow tall screen (~390dp x ~890dp)
    val cover = DisplaySnapshot(
      widthPx = 1080,
      heightPx = 2520,
      density = 2.75f,
      isLandscape = false,
      hingeAngleDegrees = 0f,
    )
    assertEquals(FoldPosture.FOLDED_COVER, FoldHeuristic.classifyPosture(cover))
  }

  @Test
  fun galaxyZFoldInnerUnfoldedDisplay_classifiedAsUnfoldedFlat() {
    // Typical Galaxy Z Fold inner display: ~734dp x 826dp (2184x1968 or 2156x1968)
    val inner = DisplaySnapshot(
      widthPx = 1968,
      heightPx = 2184,
      density = 2.625f,
      isLandscape = false,
      hingeAngleDegrees = 179f,
    )
    val posture = FoldHeuristic.classifyPosture(inner)
    assertEquals(FoldPosture.UNFOLDED_FLAT, posture)
    assertTrue(posture.isUnfolded)
  }

  @Test
  fun foldingFeatureHalfOpenedHorizontal_classifiedAsTabletop() {
    val tabletop = DisplaySnapshot(
      widthPx = 2184,
      heightPx = 1968,
      density = 2.625f,
      isLandscape = true,
      foldFeatureKind = FoldFeatureKind.HALF_OPENED_HORIZONTAL,
    )
    val posture = FoldHeuristic.classifyPosture(tabletop)
    assertEquals(FoldPosture.HALF_OPEN_TABLETOP, posture)
    assertTrue(posture.isUnfolded)
  }

  @Test
  fun foldingFeatureHalfOpenedVertical_classifiedAsBook() {
    val book = DisplaySnapshot(
      widthPx = 1968,
      heightPx = 2184,
      density = 2.625f,
      isLandscape = false,
      foldFeatureKind = FoldFeatureKind.HALF_OPENED_VERTICAL,
    )
    assertEquals(FoldPosture.HALF_OPEN_BOOK, FoldHeuristic.classifyPosture(book))
  }

  @Test
  fun visibility_unfoldedOnlyMode_hidesOnCoverAndShowsWhenUnfolded() {
    val config = ZReachConfig(enabled = true, activationMode = ActivationMode.UNFOLDED_ONLY)
    val cover = DisplaySnapshot(1080, 2520, 2.75f, false, hingeAngleDegrees = 0f)
    val inner = DisplaySnapshot(1968, 2184, 2.625f, false, hingeAngleDegrees = 180f)

    val (showCover, _) = FoldHeuristic.evaluateVisibility(
      config = config,
      posture = FoldHeuristic.classifyPosture(cover),
      snapshot = cover,
      manualPaused = false,
      inExcludedApp = false,
    )
    val (showInner, _) = FoldHeuristic.evaluateVisibility(
      config = config,
      posture = FoldHeuristic.classifyPosture(inner),
      snapshot = inner,
      manualPaused = false,
      inExcludedApp = false,
    )

    assertFalse(showCover)
    assertTrue(showInner)
  }

  @Test
  fun visibility_flatOnlyMode_pausesInTabletopFlex() {
    val config = ZReachConfig(enabled = true, activationMode = ActivationMode.UNFOLDED_FLAT_ONLY)
    val flex = DisplaySnapshot(
      widthPx = 2184,
      heightPx = 1968,
      density = 2.625f,
      isLandscape = true,
      foldFeatureKind = FoldFeatureKind.HALF_OPENED_HORIZONTAL,
    )
    val (showFlex, _) = FoldHeuristic.evaluateVisibility(
      config = config,
      posture = FoldHeuristic.classifyPosture(flex),
      snapshot = flex,
      manualPaused = false,
      inExcludedApp = false,
    )
    assertFalse(showFlex)
  }

  @Test
  fun visibility_excludedAppOrManualPause_alwaysHides() {
    val config = ZReachConfig(enabled = true, activationMode = ActivationMode.ALWAYS_ON)
    val inner = DisplaySnapshot(1968, 2184, 2.625f, false)

    val (showPaused, _) = FoldHeuristic.evaluateVisibility(
      config = config,
      posture = FoldPosture.UNFOLDED_FLAT,
      snapshot = inner,
      manualPaused = true,
      inExcludedApp = false,
    )
    val (showExcluded, _) = FoldHeuristic.evaluateVisibility(
      config = config,
      posture = FoldPosture.UNFOLDED_FLAT,
      snapshot = inner,
      manualPaused = false,
      inExcludedApp = true,
    )

    assertFalse(showPaused)
    assertFalse(showExcluded)
  }

  @Test
  fun classifyPosture_clamshellFlip_differentiatesCoverFlexAndUnfoldedMain() {
    val razrId = DeviceIdentifier.identify(
      HardwareSignalInput(manufacturer = "motorola", brand = "motorola", model = "motorola razr ultra 2024", device = "arcfox", hasHingeSensor = true),
    )
    // Open tall ~22:9 inner screen (1080x2640 @ 2.625 = 411 x 1005 dp) even without hinge reading
    val openFlip = DisplaySnapshot(
      widthPx = 1080,
      heightPx = 2640,
      density = 2.625f,
      isLandscape = false,
      hingeAngleDegrees = 180f,
      deviceIdentity = razrId,
    )
    assertEquals(FoldPosture.UNFOLDED_FLAT, FoldHeuristic.classifyPosture(openFlip))

    // Closed compact external cover screen (1272x1080 @ 2.625 = 484x411 dp, aspect ~1.18, hinge 5 deg)
    val closedCover = DisplaySnapshot(
      widthPx = 1272,
      heightPx = 1080,
      density = 2.625f,
      isLandscape = true,
      hingeAngleDegrees = 5f,
      deviceIdentity = razrId,
    )
    assertEquals(FoldPosture.FOLDED_COVER, FoldHeuristic.classifyPosture(closedCover))

    // Flex / Tabletop posture (~105 deg)
    val flexFlip = openFlip.copy(isLandscape = true, hingeAngleDegrees = 105f)
    assertEquals(FoldPosture.HALF_OPEN_TABLETOP, FoldHeuristic.classifyPosture(flexFlip))
  }

  @Test
  fun classifyPosture_tabletsAcrossBrands_returnLargeDisplayAndStayActive() {
    val xiaomiPadId = DeviceIdentifier.identify(
      HardwareSignalInput(manufacturer = "Xiaomi", brand = "Xiaomi", model = "23043RP34G", device = "pipa"),
    )
    // 16:10 widescreen tablet (2880x1800 @ 2.0 = 1440 x 900 dp)
    val tabletSnap = DisplaySnapshot(
      widthPx = 2880,
      heightPx = 1800,
      density = 2.0f,
      isLandscape = true,
      deviceIdentity = xiaomiPadId,
    )
    val posture = FoldHeuristic.classifyPosture(tabletSnap)
    assertEquals(FoldPosture.LARGE_DISPLAY_OTHER, posture)

    val (show, _) = FoldHeuristic.evaluateVisibility(
      config = ZReachConfig(enabled = true, activationMode = ActivationMode.UNFOLDED_ONLY),
      posture = posture,
      snapshot = tabletSnap,
      manualPaused = false,
      inExcludedApp = false,
    )
    assertTrue(show)
  }

  @Test
  fun classifyPosture_pixelFoldAndOnePlusOpen_detectUnfoldedInnerScreen() {
    val pixelFoldId = DeviceIdentifier.identify(
      HardwareSignalInput(manufacturer = "Google", brand = "google", model = "Pixel Fold", device = "felix", hasHingeSensor = true),
    )
    val pixelInner = DisplaySnapshot(
      widthPx = 2208,
      heightPx = 1840,
      density = 2.625f,
      isLandscape = true,
      hingeAngleDegrees = 179f,
      deviceIdentity = pixelFoldId,
    )
    assertEquals(FoldPosture.UNFOLDED_FLAT, FoldHeuristic.classifyPosture(pixelInner))

    val openId = DeviceIdentifier.identify(
      HardwareSignalInput(manufacturer = "OnePlus", brand = "OnePlus", model = "CPH2551", device = "OP5913L1", hasHingeSensor = true),
    )
    val openInner = DisplaySnapshot(
      widthPx = 2268,
      heightPx = 2440,
      density = 2.625f,
      isLandscape = false,
      hingeAngleDegrees = 180f,
      deviceIdentity = openId,
    )
    assertEquals(FoldPosture.UNFOLDED_FLAT, FoldHeuristic.classifyPosture(openInner))
  }

  @Test
  fun classifyPosture_manualOverride_overridesAutoDetection() {
    val standardSnap = DisplaySnapshot(widthPx = 1080, heightPx = 2400, density = 2.625f, isLandscape = false)
    val overriddenFlip = FoldHeuristic.classifyPosture(
      snapshot = standardSnap,
      deviceFormFactorOverride = DeviceFormFactor.CLAMSHELL_FLIP,
    )
    assertEquals(FoldPosture.UNFOLDED_FLAT, overriddenFlip)

    val overriddenPhone = FoldHeuristic.classifyPosture(
      snapshot = standardSnap,
      deviceFormFactorOverride = DeviceFormFactor.STANDARD_PHONE,
    )
    assertEquals(FoldPosture.FOLDED_COVER, overriddenPhone)
  }
}
