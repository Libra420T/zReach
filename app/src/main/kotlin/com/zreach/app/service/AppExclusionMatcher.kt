package com.zreach.app.service

import android.content.Intent
import android.content.pm.PackageManager
import android.provider.MediaStore
import java.util.Locale

enum class TrackedWindowKind {
  APPLICATION,
  SYSTEM,
  INPUT_METHOD,
  ACCESSIBILITY_OVERLAY,
  OTHER,
}

data class TrackedWindowInfo(
  val windowId: Int,
  val kind: TrackedWindowKind,
  val rootPackageName: String? = null,
  val isFocused: Boolean = false,
  val isActive: Boolean = false,
  val left: Int = 0,
  val top: Int = 0,
  val right: Int = 0,
  val bottom: Int = 0,
) {
  val width: Int get() = (right - left).coerceAtLeast(0)
  val height: Int get() = (bottom - top).coerceAtLeast(0)
}

data class ExclusionEvaluation(
  val blocked: Boolean,
  val displayPackage: String,
  val matchedPackage: String? = null,
  val isCameraMatch: Boolean = false,
  val activePackages: Set<String> = emptySet(),
) {
  val reason: String
    get() = if (isCameraMatch) {
      "Auto-paused in Camera app"
    } else {
      "Auto-paused in excluded app"
    }
}

/**
 * Identifies camera apps across all OEMs (Samsung, Google, Motorola, OnePlus, OPPO, Xiaomi,
 * vivo, HONOR, Sony, ASUS, Nothing, third-party cameras) and prevents system bars, notification
 * shades, taskbars, keyboards, or transient overlays from overriding foreground app exclusions.
 */
object AppExclusionMatcher {

  private val KNOWN_CAMERA_PACKAGES_LOWER = setOf(
    // Samsung
    "com.sec.android.app.camera",
    "com.samsung.android.app.camera",
    "com.samsung.android.app.camera.iris",
    "com.samsung.android.app.galaxyraw",
    "com.samsung.android.app.cameralight",
    "com.sec.android.app.camera.cover",
    // Google / AOSP / Pixel / Graphene / Lineage
    "com.google.android.googlecamera",
    "com.google.android.googlecameraeng",
    "com.google.android.googlecameragood",
    "com.google.android.apps.cameralite",
    "com.android.camera",
    "com.android.camera2",
    "com.android.cameraextensions",
    "app.grapheneos.camera",
    "org.lineageos.aperture",
    "org.lineageos.snap",
    // Motorola
    "com.motorola.camera",
    "com.motorola.camera2",
    "com.motorola.camera3",
    "com.motorola.cameraone",
    // OnePlus / OPPO / realme / ColorOS
    "com.oneplus.camera",
    "com.oplus.camera",
    "com.oppo.camera",
    "com.coloros.camera",
    // Xiaomi / Redmi / POCO / vivo / HONOR / Huawei
    "com.xiaomi.camera",
    "com.vivo.camera",
    "com.hihonor.camera",
    "com.huawei.camera",
    // Sony / ASUS / Nothing / HMD / Popular 3rd-party cameras
    "com.sonymobile.android.camera",
    "com.sonyericsson.android.camera",
    "jp.co.sony.mc.cameraliveview",
    "com.asus.camera",
    "com.nothing.camera",
    "com.hmdglobal.app.camera",
    "net.sourceforge.opencamera",
    "com.footej.camera2",
    "com.blackmagicdesign.android.blackmagiccam",
    "com.agc.cam",
  )

  private val CAMERA_PACKAGE_PREFIXES = listOf(
    "com.sec.android.app.camera",
    "com.samsung.android.app.camera",
    "com.google.android.googlecamera",
    "com.motorola.camera",
    "com.oneplus.camera",
    "com.oplus.camera",
    "com.oppo.camera",
    "com.coloros.camera",
    "com.xiaomi.camera",
    "com.vivo.camera",
    "com.hihonor.camera",
    "com.huawei.camera",
  )

  private val CAMERA_PACKAGE_SEGMENTS = setOf(
    "camera",
    "camera2",
    "camera3",
    "googlecamera",
    "opencamera",
    "blackmagiccam",
    "galaxyraw",
  )

  private val NON_CAMERA_SYSTEM_PACKAGES = setOf(
    "android",
    "com.android.systemui",
    "com.android.intentresolver",
    "com.google.android.intentresolver",
    "com.android.gallery3d",
    "com.sec.android.gallery3d",
    "com.google.android.apps.photos",
    "com.google.android.apps.photosgo",
    "com.miui.gallery",
    "com.oneplus.gallery",
    "com.coloros.gallery3d",
  )

  private val TRANSIENT_OVERLAY_PACKAGES = setOf(
    "android",
    "com.android.systemui",
    "com.android.intentresolver",
    "com.google.android.intentresolver",
    "com.android.permissioncontroller",
    "com.google.android.permissioncontroller",
    "com.samsung.android.app.cocktailbarservice",
    "com.samsung.android.app.galaxyfinder",
    "com.samsung.android.game.gametools",
    "com.samsung.android.game.gos",
    "com.samsung.android.honeyboard",
    "com.google.android.inputmethod.latin",
    "com.touchtype.swiftkey",
    "com.samsung.android.app.aodservice",
    "com.samsung.android.app.smartcapture",
    "com.samsung.android.biometrics.app.setting",
    "com.samsung.android.mdx.quickboard",
    "com.samsung.systemui.notistar",
    "com.samsung.android.app.routines",
  )

  private val LAUNCHER_PACKAGES = setOf(
    "com.sec.android.app.launcher",
    "com.google.android.apps.nexuslauncher",
    "com.android.launcher",
    "com.android.launcher2",
    "com.android.launcher3",
    "com.miui.home",
    "com.mi.android.globallauncher",
    "com.oppo.launcher",
    "com.oneplus.launcher",
    "net.oneplus.launcher",
    "com.motorola.launcher3",
    "com.hihonor.android.launcher",
    "com.huawei.android.launcher",
    "com.teslacoilsw.launcher",
    "bitpit.launcher",
  )

  private val CAMERA_INTENT_ACTIONS = listOf(
    MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA,
    MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE,
    MediaStore.INTENT_ACTION_VIDEO_CAMERA,
    MediaStore.ACTION_IMAGE_CAPTURE,
    MediaStore.ACTION_IMAGE_CAPTURE_SECURE,
    MediaStore.ACTION_VIDEO_CAPTURE,
  )

  fun discoverInstalledCameraPackages(
    packageManager: PackageManager,
    selfPackage: String,
  ): Set<String> {
    val discovered = mutableSetOf<String>()
    CAMERA_INTENT_ACTIONS.forEach { action ->
      runCatching {
        val intent = Intent(action)
        packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL).forEach { resolveInfo ->
          val pkg = resolveInfo.activityInfo?.packageName?.trim().orEmpty()
          if (pkg.isNotBlank() && pkg != selfPackage && pkg.lowercase(Locale.US) !in NON_CAMERA_SYSTEM_PACKAGES) {
            discovered += pkg
          }
        }
      }
    }
    return discovered
  }

  fun isCameraPackage(
    packageName: String,
    discoveredCameraPackages: Set<String> = emptySet(),
  ): Boolean {
    val trimmed = packageName.trim()
    if (trimmed.isBlank()) return false
    val lower = trimmed.lowercase(Locale.US)
    if (lower in NON_CAMERA_SYSTEM_PACKAGES || lower in TRANSIENT_OVERLAY_PACKAGES) {
      return false
    }
    if (discoveredCameraPackages.any { it.equals(trimmed, ignoreCase = true) }) {
      return true
    }
    if (lower in KNOWN_CAMERA_PACKAGES_LOWER) {
      return true
    }
    if (CAMERA_PACKAGE_PREFIXES.any { lower == it || lower.startsWith("$it.") }) {
      return true
    }
    val segments = lower.split('.')
    if (segments.any { it in CAMERA_PACKAGE_SEGMENTS }) {
      val nonCameraHints = listOf("gallery", "photos", "photopicker", "scanner", "webcam")
      if (nonCameraHints.none { it in lower }) {
        return true
      }
    }
    return false
  }

  fun isTransientOverlayPackage(packageName: String): Boolean =
    packageName.trim().lowercase(Locale.US) in TRANSIENT_OVERLAY_PACKAGES

  fun isLauncherPackage(packageName: String): Boolean =
    packageName.trim().lowercase(Locale.US) in LAUNCHER_PACKAGES

  fun looksTransientClassName(className: String?): Boolean {
    if (className.isNullOrBlank()) return false
    val lower = className.lowercase(Locale.US)
    return "toast" in lower ||
      "popup" in lower ||
      "tooltip" in lower ||
      "snackbar" in lower ||
      "dialog" in lower ||
      "inputmethod" in lower ||
      "taskbar" in lower ||
      "edgepanel" in lower ||
      "recents" in lower
  }
}

/**
 * Tracks active visible `TYPE_APPLICATION` windows across notifications, taskbars,
 * screen touches, keyboards, and split-screen transitions so excluded apps never leak through.
 */
class WindowPackageTracker {
  private val windowPackages = LinkedHashMap<Int, String>()
  private var lastPrimaryPackage: String = ""

  fun reset() {
    windowPackages.clear()
    lastPrimaryPackage = ""
  }

  fun syncFromVisibleWindows(
    visibleWindows: List<TrackedWindowInfo>,
    screenWidthPx: Int,
    screenHeightPx: Int,
    selfPackage: String,
    isPackageBlocked: (String) -> Boolean,
  ) {
    val substantialAppIds = mutableSetOf<Int>()

    for (win in visibleWindows) {
      if (win.kind != TrackedWindowKind.APPLICATION) continue
      val rootPkg = win.rootPackageName?.trim().orEmpty()
      val blockedRoot = rootPkg.isNotBlank() && isPackageBlocked(rootPkg)
      val smallDock = isSmallUtilityOrDockWindow(win, screenWidthPx, screenHeightPx)

      if (!smallDock || blockedRoot) {
        substantialAppIds += win.windowId
      }

      if (
        rootPkg.isNotBlank() &&
        rootPkg != selfPackage &&
        !AppExclusionMatcher.isTransientOverlayPackage(rootPkg)
      ) {
        val launcherDock = AppExclusionMatcher.isLauncherPackage(rootPkg) && smallDock
        if (!launcherDock && (!smallDock || blockedRoot)) {
          windowPackages[win.windowId] = rootPkg
          if (!smallDock || blockedRoot) {
            lastPrimaryPackage = rootPkg
          }
        }
      }
    }

    if (substantialAppIds.isNotEmpty()) {
      val hasKnownLiveWindow = substantialAppIds.any { it in windowPackages }
      if (hasKnownLiveWindow) {
        windowPackages.keys.retainAll(substantialAppIds)
      }
    }
  }

  fun onWindowStateChanged(
    packageName: String,
    className: String?,
    windowId: Int,
    isFullScreen: Boolean,
    visibleWindows: List<TrackedWindowInfo>,
    screenWidthPx: Int,
    screenHeightPx: Int,
    selfPackage: String,
    isPackageBlocked: (String) -> Boolean,
  ) {
    syncFromVisibleWindows(
      visibleWindows = visibleWindows,
      screenWidthPx = screenWidthPx,
      screenHeightPx = screenHeightPx,
      selfPackage = selfPackage,
      isPackageBlocked = isPackageBlocked,
    )

    val pkg = packageName.trim()
    if (pkg.isBlank() || pkg == selfPackage) return
    if (AppExclusionMatcher.isTransientOverlayPackage(pkg)) return

    val targetBlocked = isPackageBlocked(pkg)
    val matchingWindow = if (windowId >= 0) {
      visibleWindows.firstOrNull { it.windowId == windowId }
    } else {
      null
    }

    if (matchingWindow != null && matchingWindow.kind != TrackedWindowKind.APPLICATION) {
      return
    }

    val isSmallUtility = matchingWindow != null &&
      isSmallUtilityOrDockWindow(matchingWindow, screenWidthPx, screenHeightPx)

    if (!targetBlocked) {
      if (AppExclusionMatcher.isLauncherPackage(pkg)) {
        val substantialLauncher = isFullScreen && (matchingWindow == null || !isSmallUtility)
        if (!substantialLauncher) return
      }

      if (isSmallUtility) return

      if (!isFullScreen && windowPackages.isNotEmpty()) {
        if (matchingWindow == null && AppExclusionMatcher.looksTransientClassName(className)) {
          return
        }
        if (matchingWindow == null && !isFullScreen && lastPrimaryPackage.isNotBlank() && isPackageBlocked(lastPrimaryPackage)) {
          // Non-fullscreen event without an active window record while an excluded app is open: ignore transient leaks.
          return
        }
      }
    }

    if (windowId >= 0) {
      windowPackages[windowId] = pkg
      if (visibleWindows.isEmpty() && isFullScreen) {
        windowPackages.keys.retainAll(setOf(windowId))
      }
    } else if (visibleWindows.isEmpty() && isFullScreen) {
      windowPackages.clear()
    }

    lastPrimaryPackage = pkg
  }

  fun onWindowsChanged(
    visibleWindows: List<TrackedWindowInfo>,
    screenWidthPx: Int,
    screenHeightPx: Int,
    selfPackage: String,
    isPackageBlocked: (String) -> Boolean,
  ) {
    syncFromVisibleWindows(
      visibleWindows = visibleWindows,
      screenWidthPx = screenWidthPx,
      screenHeightPx = screenHeightPx,
      selfPackage = selfPackage,
      isPackageBlocked = isPackageBlocked,
    )
    val latestKnown = windowPackages.values.lastOrNull()
    if (!latestKnown.isNullOrBlank()) {
      lastPrimaryPackage = latestKnown
    }
  }

  fun evaluateActiveExclusion(
    excludedPackages: Set<String>,
    autoPauseCameraApps: Boolean,
    discoveredCameraPackages: Set<String>,
  ): ExclusionEvaluation {
    val active = if (windowPackages.isNotEmpty()) {
      windowPackages.values.toSet()
    } else if (lastPrimaryPackage.isNotBlank()) {
      setOf(lastPrimaryPackage)
    } else {
      emptySet()
    }

    val manualHit = active.firstOrNull { pkg ->
      excludedPackages.any { it.equals(pkg, ignoreCase = true) }
    }
    if (manualHit != null) {
      val cameraAlso = AppExclusionMatcher.isCameraPackage(manualHit, discoveredCameraPackages)
      return ExclusionEvaluation(
        blocked = true,
        displayPackage = manualHit,
        matchedPackage = manualHit,
        isCameraMatch = cameraAlso,
        activePackages = active,
      )
    }

    if (autoPauseCameraApps) {
      val cameraHit = active.firstOrNull { pkg ->
        AppExclusionMatcher.isCameraPackage(pkg, discoveredCameraPackages)
      }
      if (cameraHit != null) {
        return ExclusionEvaluation(
          blocked = true,
          displayPackage = cameraHit,
          matchedPackage = cameraHit,
          isCameraMatch = true,
          activePackages = active,
        )
      }
    }

    val primary = lastPrimaryPackage.takeIf { it in active } ?: active.lastOrNull().orEmpty()
    return ExclusionEvaluation(
      blocked = false,
      displayPackage = primary,
      matchedPackage = null,
      isCameraMatch = false,
      activePackages = active,
    )
  }

  private fun isSmallUtilityOrDockWindow(
    win: TrackedWindowInfo,
    screenWidthPx: Int,
    screenHeightPx: Int,
  ): Boolean {
    if (win.width <= 0 || win.height <= 0 || screenWidthPx <= 0 || screenHeightPx <= 0) {
      return false
    }
    val heightRatio = win.height.toFloat() / screenHeightPx.toFloat()
    val widthRatio = win.width.toFloat() / screenWidthPx.toFloat()
    val areaRatio = heightRatio * widthRatio
    // Bottom taskbar / navigation strip / edge handle / small floating toolbar
    return heightRatio < 0.24f || widthRatio < 0.24f || areaRatio < 0.22f
  }
}
