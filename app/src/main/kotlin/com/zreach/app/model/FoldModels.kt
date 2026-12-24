package com.zreach.app.model

enum class FoldPosture(val label: String, val badgeText: String, val isUnfolded: Boolean) {
  FOLDED_COVER(
    label = "Folded • Cover Display",
    badgeText = "Folded",
    isUnfolded = false,
  ),
  UNFOLDED_FLAT(
    label = "Unfolded • Inner Display",
    badgeText = "Unfolded",
    isUnfolded = true,
  ),
  HALF_OPEN_TABLETOP(
    label = "Flex Mode • Tabletop",
    badgeText = "Tabletop",
    isUnfolded = true,
  ),
  HALF_OPEN_BOOK(
    label = "Flex Mode • Book",
    badgeText = "Book Flex",
    isUnfolded = true,
  ),
  LARGE_DISPLAY_OTHER(
    label = "Large Display",
    badgeText = "Large Screen",
    isUnfolded = true,
  ),
}

enum class FoldFeatureKind {
  NONE,
  FLAT,
  HALF_OPENED_HORIZONTAL,
  HALF_OPENED_VERTICAL,
}

data class DisplaySnapshot(
  val widthPx: Int,
  val heightPx: Int,
  val density: Float,
  val isLandscape: Boolean,
  val hingeAngleDegrees: Float? = null,
  val foldFeatureKind: FoldFeatureKind = FoldFeatureKind.NONE,
) {
  val widthDp: Float get() = if (density > 0f) widthPx / density else 0f
  val heightDp: Float get() = if (density > 0f) heightPx / density else 0f
  val smallestWidthDp: Float get() = minOf(widthDp, heightDp)
  val aspectRatio: Float
    get() {
      val minDim = minOf(widthPx, heightPx).coerceAtLeast(1)
      val maxDim = maxOf(widthPx, heightPx).coerceAtLeast(1)
      return maxDim.toFloat() / minDim.toFloat()
    }
}

data class FoldDiagnostics(
  val snapshot: DisplaySnapshot = DisplaySnapshot(widthPx = 1080, heightPx = 2400, density = 3f, isLandscape = false),
  val posture: FoldPosture = FoldPosture.FOLDED_COVER,
  val overlayShouldShow: Boolean = false,
  val reason: String = "Waiting for display detection",
)

data class PermissionHealth(
  val accessibilityEnabled: Boolean = false,
  val overlayGranted: Boolean = false,
  val notificationsGranted: Boolean = true,
  val ignoringBatteryOptimizations: Boolean = false,
) {
  val coreReady: Boolean get() = accessibilityEnabled
  val fullyOptimized: Boolean get() = accessibilityEnabled && overlayGranted && notificationsGranted && ignoringBatteryOptimizations
}

data class ServiceRuntimeStatus(
  val serviceConnected: Boolean = false,
  val overlayVisible: Boolean = false,
  val padAttached: Boolean = false,
  val cursorAttached: Boolean = false,
  val activeOverlayType: String = "None",
  val overlayError: String? = null,
  val minimizedToPill: Boolean = false,
  val manualPaused: Boolean = false,
  val dragLockActive: Boolean = false,
  val scrollModeActive: Boolean = false,
  val repositionModeActive: Boolean = false,
  val keyboardVisible: Boolean = false,
  val foregroundPackage: String = "",
  val cursorX: Float = 0f,
  val cursorY: Float = 0f,
)
