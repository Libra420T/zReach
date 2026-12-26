package com.zreach.app.model

import kotlinx.serialization.Serializable

@Serializable
enum class ActivationMode(val label: String, val description: String) {
  UNFOLDED_ONLY(
    label = "Unfolded Only",
    description = "Auto-enables on the inner unfolded screen and hides when folded",
  ),
  UNFOLDED_FLAT_ONLY(
    label = "Flat Unfolded Only",
    description = "Active only when fully flat; pauses in tabletop/flex mode",
  ),
  ALWAYS_ON(
    label = "Always Active",
    description = "Works on both the unfolded inner display and the cover screen",
  ),
  MANUAL_ONLY(
    label = "Manual Toggle",
    description = "Only active when turned on manually via app or Quick Settings",
  ),
}

@Serializable
enum class PadPositionPreset(
  val label: String,
  val xPct: Float,
  val yPct: Float,
  val edgeSide: EdgeSide,
) {
  BOTTOM_RIGHT("Bottom Right", 0.80f, 0.78f, EdgeSide.RIGHT),
  BOTTOM_LEFT("Bottom Left", 0.20f, 0.78f, EdgeSide.LEFT),
  MID_RIGHT("Mid Right", 0.84f, 0.56f, EdgeSide.RIGHT),
  MID_LEFT("Mid Left", 0.16f, 0.56f, EdgeSide.LEFT),
  TOP_RIGHT("Top Right", 0.80f, 0.28f, EdgeSide.RIGHT),
  TOP_LEFT("Top Left", 0.20f, 0.28f, EdgeSide.LEFT),
  CUSTOM("Custom", 0.80f, 0.78f, EdgeSide.RIGHT),
}

@Serializable
enum class EdgeSide(val label: String) {
  LEFT("Left Edge"),
  RIGHT("Right Edge"),
}

@Serializable
enum class PadVisualStyle(val label: String, val description: String) {
  FROSTED_RING("Frosted Glass", "Translucent glass surface with specular arc & glowing accent rim"),
  SOLID_TONAL("Solid Tonal", "Rich matte surface with bold border"),
  NEON_GLOW("Neon Halo", "Dark glass center with outer luminous aura & vibrant edge"),
  GRADIENT_AURORA("Aurora Gradient", "Smooth dual-tone gradient blend with shimmering rim"),
  ORBITAL_SHEEN("Orbital Chrome", "Metallic bezel sheen with anodized dual-ring finish"),
  MINIMAL_OUTLINE("Minimal Ring", "Ultra-clean translucent outline"),
}

@Serializable
enum class CursorStyle(val label: String) {
  POINTER_ARROW("Pointer Arrow"),
  LUMINOUS_DART("Luminous Dart"),
  PRECISION_RING("Precision Ring"),
  TARGET_RETICLE("Target Reticle"),
  CROSSHAIR("Crosshair"),
  MINIMAL_DOT("Minimal Dot"),
  IMAGE_MEDALLION("Image Badge"),
}

@Serializable
enum class OrbitPillStyle(val label: String, val description: String) {
  MATCH_THEME("Match Theme", "Adapts pill glass, tonal fill, or neon rim to your pad style"),
  FROSTED_CAPSULE("Frosted Pill", "Translucent glass pills with crisp accent rims"),
  NEON_OUTLINE("Neon Rim", "High-contrast dark capsules with glowing accent outlines"),
  SOLID_CHIP("Solid Tonal", "Opaque accent-tinted capsules for maximum legibility"),
}

@Serializable
data class PadCursorTheme(
  val id: String,
  val name: String,
  val subtitle: String,
  val isBuiltIn: Boolean = false,
  val category: String = "Signature",
  val padVisualStyle: PadVisualStyle = PadVisualStyle.FROSTED_RING,
  val padFillColorArgb: Long = 0xFF131D29L,
  val padSecondaryColorArgb: Long = 0xFF1F3859L,
  val padAccentColorArgb: Long = 0xFF56C2FFL,
  val padActiveOpacity: Float = 0.88f,
  val padIdleOpacity: Float = 0.34f,
  val padShowCrosshair: Boolean = true,
  val padShowOrbitButtons: Boolean = true,
  val orbitPillStyle: OrbitPillStyle = OrbitPillStyle.MATCH_THEME,
  val cursorStyle: CursorStyle = CursorStyle.POINTER_ARROW,
  val cursorColorArgb: Long = 0xFF56C2FFL,
  val cursorOutlineColorArgb: Long = 0xFF0A0F14L,
  val cursorGlowEnabled: Boolean = true,
  val cursorOpacity: Float = 0.96f,
  val padImagePath: String? = null,
  val padImageOpacity: Float = 0.84f,
  val padImageTintAlpha: Float = 0.28f,
  val padImageZoom: Float = 1.0f,
  val cursorImagePath: String? = null,
)

@Serializable
enum class AccelerationCurve(val label: String, val description: String) {
  NONE("Linear", "1:1 consistent thumb speed"),
  GENTLE("Gentle", "Smooth precision near slow moves, faster flicks"),
  DYNAMIC("Dynamic", "Fine pixel precision at low speed, rapid full-screen reach"),
}

@Serializable
enum class KeyboardBehavior(val label: String, val description: String) {
  MOVE_ABOVE("Shift Above Keyboard", "Automatically nudge the round pad above the open keyboard"),
  MINIMIZE_TO_PILL("Collapse to Pill", "Temporarily collapse pad into edge pill while typing"),
  STAY("Stay in Place", "Keep thumb pad position unchanged when keyboard opens"),
}

@Serializable
enum class HapticStrength(val label: String, val durationMs: Long, val amplitude: Int) {
  SUBTLE("Subtle", 10L, 65),
  MEDIUM("Balanced", 18L, 130),
  CRISP("Crisp", 26L, 210),
}

@Serializable
enum class AppThemeMode(val label: String) {
  SYSTEM("System"),
  DARK("Dark"),
  LIGHT("Light"),
}

@Serializable
enum class OverlayWindowMode(val label: String, val description: String) {
  AUTO("Auto (Smart)", "Uses Accessibility Layer first and falls back to App Overlay if needed"),
  APP_OVERLAY("App Overlay", "Uses Display Over Other Apps (multi-window & DeX compatibility)"),
  ACCESSIBILITY_OVERLAY("Accessibility Layer", "Renders natively in AccessibilityService overlay layer (recommended)"),
}

enum class ActionCategory(val label: String) {
  CURSOR("Cursor"),
  NAVIGATION("Navigation"),
  PAD("Thumb Pad"),
  SYSTEM("System"),
}

@Serializable
enum class PadAction(
  val label: String,
  val shortLabel: String,
  val description: String,
  val category: ActionCategory,
) {
  TAP_AT_CURSOR(
    label = "Click at Cursor",
    shortLabel = "Click",
    description = "Inject a single touch tap wherever the cursor points",
    category = ActionCategory.CURSOR,
  ),
  DOUBLE_TAP_AT_CURSOR(
    label = "Double Click at Cursor",
    shortLabel = "2x Click",
    description = "Inject a rapid double tap at the cursor position",
    category = ActionCategory.CURSOR,
  ),
  LONG_PRESS_AT_CURSOR(
    label = "Tap & Hold at Cursor",
    shortLabel = "Long Press",
    description = "Inject a touch-and-hold for context menus or text selection",
    category = ActionCategory.CURSOR,
  ),
  TOGGLE_DRAG_LOCK(
    label = "Toggle Drag Lock",
    shortLabel = "Drag Lock",
    description = "Hold touch down at cursor while moving; tap to drop",
    category = ActionCategory.CURSOR,
  ),
  TOGGLE_SCROLL_MODE(
    label = "Toggle Scroll Mode",
    shortLabel = "Scroll",
    description = "Turn pad movement into smooth 2D page scrolling",
    category = ActionCategory.CURSOR,
  ),
  SCROLL_DOWN(
    label = "Scroll Down",
    shortLabel = "Scroll ↓",
    description = "Trigger a smooth downward scroll at the cursor",
    category = ActionCategory.CURSOR,
  ),
  SCROLL_UP(
    label = "Scroll Up",
    shortLabel = "Scroll ↑",
    description = "Trigger a smooth upward scroll at the cursor",
    category = ActionCategory.CURSOR,
  ),
  REPOSITION_PAD(
    label = "Move Thumb Pad",
    shortLabel = "Move Pad",
    description = "Enter drag-to-reposition mode for the round pad",
    category = ActionCategory.PAD,
  ),
  SWAP_PAD_SIDE(
    label = "Swap Pad Left / Right",
    shortLabel = "Swap Side",
    description = "Mirror the thumb pad between left and right sides for one-handed use",
    category = ActionCategory.PAD,
  ),
  MINIMIZE_PAD(
    label = "Minimize to Edge Pill",
    shortLabel = "Minimize",
    description = "Collapse the thumb pad into an edge handle until tapped",
    category = ActionCategory.PAD,
  ),
  RADIAL_QUICK_MENU(
    label = "Quick Radial Menu",
    shortLabel = "Quick Menu",
    description = "Open the circular shortcut ring around the thumb pad",
    category = ActionCategory.PAD,
  ),
  NAV_BACK(
    label = "Back",
    shortLabel = "Back",
    description = "Perform system Back navigation",
    category = ActionCategory.NAVIGATION,
  ),
  NAV_HOME(
    label = "Home",
    shortLabel = "Home",
    description = "Return to the device home screen",
    category = ActionCategory.NAVIGATION,
  ),
  NAV_RECENTS(
    label = "Recent Apps",
    shortLabel = "Recents",
    description = "Open the multitasking / app switcher view",
    category = ActionCategory.NAVIGATION,
  ),
  OPEN_NOTIFICATIONS(
    label = "Notifications",
    shortLabel = "Notifs",
    description = "Pull down the system notification shade",
    category = ActionCategory.SYSTEM,
  ),
  OPEN_QUICK_SETTINGS(
    label = "Quick Settings",
    shortLabel = "Quick Tile",
    description = "Expand the system Quick Settings panel",
    category = ActionCategory.SYSTEM,
  ),
  TAKE_SCREENSHOT(
    label = "Take Screenshot",
    shortLabel = "Screenshot",
    description = "Capture a full-screen screenshot cleanly with overlay hidden",
    category = ActionCategory.SYSTEM,
  ),
  LOCK_SCREEN(
    label = "Lock Screen",
    shortLabel = "Lock",
    description = "Turn off and lock the screen",
    category = ActionCategory.SYSTEM,
  ),
  NONE(
    label = "Disabled",
    shortLabel = "None",
    description = "Do nothing for this gesture",
    category = ActionCategory.PAD,
  ),
}

@Serializable
data class ZReachConfig(
  // Master & Fold Rules
  val enabled: Boolean = true,
  val activationMode: ActivationMode = ActivationMode.UNFOLDED_ONLY,
  val minUnfoldedWidthDp: Int = 540,
  val allowInLandscape: Boolean = true,
  val overlayWindowMode: OverlayWindowMode = OverlayWindowMode.AUTO,
  val deviceFormFactorOverride: DeviceFormFactor = DeviceFormFactor.AUTO,
  val flexAutoDockLowerHalf: Boolean = true,

  // Position & Layout
  val padPositionPreset: PadPositionPreset = PadPositionPreset.BOTTOM_RIGHT,
  val padXPct: Float = 0.80f,
  val padYPct: Float = 0.78f,
  val landscapePadXPct: Float = 0.86f,
  val landscapePadYPct: Float = 0.74f,
  val separateLandscapePosition: Boolean = true,
  val lockPadPosition: Boolean = false,
  val snapPadToEdges: Boolean = true,
  val padEdgeMarginDp: Float = 16f,
  val keyboardBehavior: KeyboardBehavior = KeyboardBehavior.MOVE_ABOVE,
  val collapsedPillEnabled: Boolean = true,
  val collapsedPillSide: EdgeSide = EdgeSide.RIGHT,

  // Pad Size, Opacity & Style
  val activeThemeId: String = "arctic_glass",
  val padDiameterDp: Float = 164f,
  val padActiveOpacity: Float = 0.88f,
  val padIdleOpacity: Float = 0.34f,
  val padVisualStyle: PadVisualStyle = PadVisualStyle.FROSTED_RING,
  val padFillColorArgb: Long = 0xFF131D29L,
  val padSecondaryColorArgb: Long = 0xFF1F3859L,
  val padAccentColorArgb: Long = 0xFF56C2FFL,
  val padShowCrosshair: Boolean = true,
  val padShowOrbitButtons: Boolean = true,
  val orbitPillStyle: OrbitPillStyle = OrbitPillStyle.MATCH_THEME,
  val orbitTopAction: PadAction = PadAction.MINIMIZE_PAD,
  val orbitSideAction: PadAction = PadAction.NAV_BACK,
  val orbitBottomAction: PadAction = PadAction.TOGGLE_SCROLL_MODE,
  val padImagePath: String? = null,
  val padImageOpacity: Float = 0.84f,
  val padImageTintAlpha: Float = 0.28f,
  val padImageZoom: Float = 1.0f,

  // Cursor Size, Speed, Style & Color
  val cursorStyle: CursorStyle = CursorStyle.POINTER_ARROW,
  val cursorSizeDp: Float = 28f,
  val cursorOpacity: Float = 0.96f,
  val cursorColorArgb: Long = 0xFF56C2FFL,
  val cursorOutlineColorArgb: Long = 0xFF0A0F14L,
  val cursorGlowEnabled: Boolean = true,
  val cursorImagePath: String? = null,
  val cursorSpeed: Float = 1.90f,
  val accelerationCurve: AccelerationCurve = AccelerationCurve.DYNAMIC,
  val tapSlopDp: Float = 6f,
  val edgeGlideEnabled: Boolean = true,
  val edgeGlideSpeed: Float = 1.25f,

  // Click, Double Click, Tap & Hold & Scroll
  val singleTapAction: PadAction = PadAction.TAP_AT_CURSOR,
  val doubleTapAction: PadAction = PadAction.DOUBLE_TAP_AT_CURSOR,
  val tapAndHoldAction: PadAction = PadAction.LONG_PRESS_AT_CURSOR,
  val doubleTapAndHoldDrag: Boolean = true,
  val instantSingleTap: Boolean = false,
  val doubleTapWindowMs: Int = 230,
  val longPressDelayMs: Int = 420,
  val rimScrollEnabled: Boolean = true,
  val scrollSpeed: Float = 1.45f,
  val naturalScroll: Boolean = true,
  val scrollMomentumEnabled: Boolean = true,
  val tapExitsScrollMode: Boolean = false,

  // Feedback, Idle, App Rules & Theme
  val idleTimeoutSeconds: Int = 6,
  val hideCursorWhenIdle: Boolean = true,
  val hideOverlayOnScreenshot: Boolean = true,
  val hapticsEnabled: Boolean = true,
  val hapticStrength: HapticStrength = HapticStrength.MEDIUM,
  val showStatusNotification: Boolean = true,
  val autoPauseCameraApps: Boolean = true,
  val excludedPackages: Set<String> = emptySet(),
  val customThemes: List<PadCursorTheme> = emptyList(),
  val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  val useDynamicColors: Boolean = true,
) {
  fun normalized(): ZReachConfig = copy(
    minUnfoldedWidthDp = minUnfoldedWidthDp.coerceIn(460, 720),
    padXPct = padXPct.coerceIn(0.05f, 0.95f),
    padYPct = padYPct.coerceIn(0.08f, 0.92f),
    landscapePadXPct = landscapePadXPct.coerceIn(0.05f, 0.95f),
    landscapePadYPct = landscapePadYPct.coerceIn(0.08f, 0.92f),
    padEdgeMarginDp = padEdgeMarginDp.coerceIn(0f, 48f),
    padDiameterDp = padDiameterDp.coerceIn(96f, 260f),
    padActiveOpacity = padActiveOpacity.coerceIn(0.15f, 1.0f),
    padIdleOpacity = padIdleOpacity.coerceIn(0.05f, 0.95f),
    padImageOpacity = padImageOpacity.coerceIn(0.15f, 1.0f),
    padImageTintAlpha = padImageTintAlpha.coerceIn(0.0f, 0.80f),
    padImageZoom = padImageZoom.coerceIn(1.0f, 2.5f),
    cursorSizeDp = cursorSizeDp.coerceIn(14f, 56f),
    cursorOpacity = cursorOpacity.coerceIn(0.20f, 1.0f),
    cursorSpeed = cursorSpeed.coerceIn(0.5f, 4.5f),
    tapSlopDp = tapSlopDp.coerceIn(2f, 20f),
    edgeGlideSpeed = edgeGlideSpeed.coerceIn(0.3f, 3.0f),
    doubleTapWindowMs = doubleTapWindowMs.coerceIn(140, 420),
    longPressDelayMs = longPressDelayMs.coerceIn(220, 950),
    scrollSpeed = scrollSpeed.coerceIn(0.4f, 3.5f),
    idleTimeoutSeconds = idleTimeoutSeconds.coerceIn(0, 30),
  )

  fun applyTheme(theme: PadCursorTheme): ZReachConfig = copy(
    activeThemeId = theme.id,
    padVisualStyle = theme.padVisualStyle,
    padFillColorArgb = theme.padFillColorArgb,
    padSecondaryColorArgb = theme.padSecondaryColorArgb,
    padAccentColorArgb = theme.padAccentColorArgb,
    padActiveOpacity = theme.padActiveOpacity,
    padIdleOpacity = theme.padIdleOpacity,
    padShowCrosshair = theme.padShowCrosshair,
    padShowOrbitButtons = theme.padShowOrbitButtons,
    orbitPillStyle = theme.orbitPillStyle,
    cursorStyle = theme.cursorStyle,
    cursorColorArgb = theme.cursorColorArgb,
    cursorOutlineColorArgb = theme.cursorOutlineColorArgb,
    cursorGlowEnabled = theme.cursorGlowEnabled,
    cursorOpacity = theme.cursorOpacity,
    padImagePath = theme.padImagePath,
    padImageOpacity = theme.padImageOpacity,
    padImageTintAlpha = theme.padImageTintAlpha,
    padImageZoom = theme.padImageZoom,
    cursorImagePath = theme.cursorImagePath,
  ).normalized()

  fun snapshotAsCustomTheme(
    id: String,
    name: String,
    subtitle: String = "Custom Pad & Cursor theme",
  ): PadCursorTheme = PadCursorTheme(
    id = id,
    name = name.trim().ifBlank { "Custom Theme" },
    subtitle = subtitle.trim().ifBlank { "${padVisualStyle.label} • ${cursorStyle.label}" },
    isBuiltIn = false,
    category = "Custom",
    padVisualStyle = padVisualStyle,
    padFillColorArgb = padFillColorArgb,
    padSecondaryColorArgb = padSecondaryColorArgb,
    padAccentColorArgb = padAccentColorArgb,
    padActiveOpacity = padActiveOpacity,
    padIdleOpacity = padIdleOpacity,
    padShowCrosshair = padShowCrosshair,
    padShowOrbitButtons = padShowOrbitButtons,
    orbitPillStyle = orbitPillStyle,
    cursorStyle = cursorStyle,
    cursorColorArgb = cursorColorArgb,
    cursorOutlineColorArgb = cursorOutlineColorArgb,
    cursorGlowEnabled = cursorGlowEnabled,
    cursorOpacity = cursorOpacity,
    padImagePath = padImagePath,
    padImageOpacity = padImageOpacity,
    padImageTintAlpha = padImageTintAlpha,
    padImageZoom = padImageZoom,
    cursorImagePath = cursorImagePath,
  )

  fun effectivePadXPct(isLandscape: Boolean): Float =
    if (isLandscape && separateLandscapePosition) landscapePadXPct else padXPct

  fun effectivePadYPct(isLandscape: Boolean): Float =
    if (isLandscape && separateLandscapePosition) landscapePadYPct else padYPct

  fun tunedForDevice(
    identity: DeviceIdentity,
    effectiveFormFactor: DeviceFormFactor,
  ): ZReachConfig = when (effectiveFormFactor) {
    DeviceFormFactor.BOOK_FOLDABLE,
    DeviceFormFactor.AUTO,
    -> copy(
      activationMode = ActivationMode.UNFOLDED_ONLY,
      minUnfoldedWidthDp = identity.recommendedMinWidthDp.coerceIn(460, 720),
      padDiameterDp = 160f,
      cursorSpeed = 2.4f,
    ).normalized()

    DeviceFormFactor.CLAMSHELL_FLIP -> copy(
      activationMode = ActivationMode.UNFOLDED_ONLY,
      minUnfoldedWidthDp = 460,
      padDiameterDp = 136f,
      padXPct = 0.80f,
      padYPct = 0.88f,
      cursorSpeed = 2.15f,
    ).normalized()

    DeviceFormFactor.TABLET -> copy(
      activationMode = ActivationMode.UNFOLDED_ONLY,
      minUnfoldedWidthDp = 580,
      padDiameterDp = 176f,
      cursorSpeed = 3.1f,
    ).normalized()

    DeviceFormFactor.STANDARD_PHONE -> copy(
      activationMode = ActivationMode.ALWAYS_ON,
      padDiameterDp = 136f,
      cursorSpeed = 2.0f,
    ).normalized()
  }
}
