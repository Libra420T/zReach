package com.zreach.app.fold

import com.zreach.app.model.ActivationMode
import com.zreach.app.model.DisplaySnapshot
import com.zreach.app.model.FoldFeatureKind
import com.zreach.app.model.FoldPosture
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
}
