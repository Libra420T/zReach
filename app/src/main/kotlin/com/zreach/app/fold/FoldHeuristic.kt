package com.zreach.app.fold

import com.zreach.app.model.ActivationMode
import com.zreach.app.model.DisplaySnapshot
import com.zreach.app.model.FoldFeatureKind
import com.zreach.app.model.FoldPosture
import com.zreach.app.model.ZReachConfig

object FoldHeuristic {
  private const val MAX_COVER_ASPECT_RATIO = 1.62f
  private const val MIN_SQUARE_PANEL_SW_DP = 460f
  private const val HINGE_FOLDED_MAX_DEG = 15f
  private const val HINGE_FLAT_MIN_DEG = 162f

  fun classifyPosture(
    snapshot: DisplaySnapshot,
    minUnfoldedWidthDp: Int = 540,
  ): FoldPosture {
    val hinge = snapshot.hingeAngleDegrees

    when (snapshot.foldFeatureKind) {
      FoldFeatureKind.HALF_OPENED_HORIZONTAL -> return FoldPosture.HALF_OPEN_TABLETOP
      FoldFeatureKind.HALF_OPENED_VERTICAL -> return FoldPosture.HALF_OPEN_BOOK
      FoldFeatureKind.FLAT -> return FoldPosture.UNFOLDED_FLAT
      FoldFeatureKind.NONE -> Unit
    }

    if (hinge != null && hinge in 0f..HINGE_FOLDED_MAX_DEG) {
      // Hinge is physically closed; unless geometry clearly indicates an inner tablet display
      if (snapshot.smallestWidthDp < minUnfoldedWidthDp && snapshot.aspectRatio > MAX_COVER_ASPECT_RATIO) {
        return FoldPosture.FOLDED_COVER
      }
    }

    val isWidePanel =
      snapshot.smallestWidthDp >= minUnfoldedWidthDp ||
        (snapshot.aspectRatio < MAX_COVER_ASPECT_RATIO && snapshot.smallestWidthDp >= MIN_SQUARE_PANEL_SW_DP)

    if (!isWidePanel) {
      return FoldPosture.FOLDED_COVER
    }

    if (hinge != null && hinge > HINGE_FOLDED_MAX_DEG && hinge < HINGE_FLAT_MIN_DEG) {
      return if (snapshot.isLandscape) FoldPosture.HALF_OPEN_TABLETOP else FoldPosture.HALF_OPEN_BOOK
    }

    return if (hinge != null || snapshot.aspectRatio < 1.85f) {
      FoldPosture.UNFOLDED_FLAT
    } else {
      FoldPosture.LARGE_DISPLAY_OTHER
    }
  }

  fun evaluateVisibility(
    config: ZReachConfig,
    posture: FoldPosture,
    snapshot: DisplaySnapshot,
    manualPaused: Boolean,
    inExcludedApp: Boolean,
  ): Pair<Boolean, String> {
    if (!config.enabled) {
      return false to "zReach is turned off"
    }
    if (manualPaused) {
      return false to "Paused from quick controls"
    }
    if (inExcludedApp) {
      return false to "Auto-paused in excluded app"
    }
    if (snapshot.isLandscape && !config.allowInLandscape) {
      return false to "Hidden in landscape orientation"
    }

    return when (config.activationMode) {
      ActivationMode.UNFOLDED_ONLY -> {
        if (posture.isUnfolded) {
          true to "Active (${posture.badgeText})"
        } else {
          false to "Hidden on cover display (unfold to activate)"
        }
      }

      ActivationMode.UNFOLDED_FLAT_ONLY -> {
        if (posture == FoldPosture.UNFOLDED_FLAT || posture == FoldPosture.LARGE_DISPLAY_OTHER) {
          true to "Active (Flat Unfolded)"
        } else {
          false to "Waiting for flat unfolded posture"
        }
      }

      ActivationMode.ALWAYS_ON -> true to "Always Active (${posture.badgeText})"
      ActivationMode.MANUAL_ONLY -> true to "Manual Mode Active"
    }
  }
}
