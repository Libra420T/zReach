package com.zreach.app.model

@kotlinx.serialization.Serializable
enum class DeviceFormFactor(
  val label: String,
  val shortLabel: String,
  val description: String,
) {
  AUTO(
    label = "Auto Detect",
    shortLabel = "Auto",
    description = "Uses brand, model, hinge sensor, and display geometry automatically",
  ),
  BOOK_FOLDABLE(
    label = "Book Foldable",
    shortLabel = "Book Fold",
    description = "Inner tablet screen + cover screen (Z Fold, Pixel Fold, OnePlus Open, Mix Fold)",
  ),
  CLAMSHELL_FLIP(
    label = "Flip / Clamshell",
    shortLabel = "Flip",
    description = "Tall inner main screen + compact cover screen (Z Flip, Razr, Mix Flip)",
  ),
  TABLET(
    label = "Tablet / Large Screen",
    shortLabel = "Tablet",
    description = "Single continuous large display with no hinge (Galaxy Tab, Pixel Tablet, OnePlus Pad, Xiaomi Pad)",
  ),
  STANDARD_PHONE(
    label = "Standard Phone",
    shortLabel = "Phone",
    description = "Conventional single-screen smartphone (works best with Always On mode)",
  ),
}

enum class DeviceMatchConfidence(val label: String) {
  VERIFIED_MODEL("Exact Model Match"),
  BRAND_FAMILY("Brand & Hardware Match"),
  GEOMETRY_INFERRED("Sensor / Display Inferred"),
}

data class HardwareSignalInput(
  val manufacturer: String = "",
  val brand: String = "",
  val model: String = "",
  val device: String = "",
  val product: String = "",
  val hardware: String = "",
  val board: String = "",
  val sdkInt: Int = 34,
  val hasHingeSensor: Boolean = false,
  val hasHingeSystemFeature: Boolean = false,
)

data class DeviceIdentity(
  val brandKey: String = "android",
  val brandDisplay: String = "Android",
  val familyDisplay: String = "Foldable / Tablet",
  val modelDisplay: String = "Android Device",
  val modelCode: String = "",
  val deviceCode: String = "",
  val hardware: String = "",
  val board: String = "",
  val sdkInt: Int = 34,
  val hasHingeSensor: Boolean = false,
  val detectedFormFactor: DeviceFormFactor = DeviceFormFactor.BOOK_FOLDABLE,
  val confidence: DeviceMatchConfidence = DeviceMatchConfidence.GEOMETRY_INFERRED,
  val recommendedMinWidthDp: Int = 540,
  val notes: String = "",
) {
  val shortBadge: String
    get() = "$brandDisplay • ${detectedFormFactor.shortLabel}"
}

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
  val hasHingeSensor: Boolean = false,
  val deviceIdentity: DeviceIdentity? = null,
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
  val effectiveFormFactor: DeviceFormFactor = DeviceFormFactor.BOOK_FOLDABLE,
  val deviceIdentity: DeviceIdentity = DeviceIdentity(),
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
