package com.zreach.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppExclusionMatcherTest {

  private val selfPkg = "com.zreach.app"
  private val screenW = 1968
  private val screenH = 2184

  @Test
  fun isCameraPackage_detectsMajorOemAndThirdPartyCamerasWithoutFalsePositives() {
    val cameras = listOf(
      "com.sec.android.app.camera",
      "com.samsung.android.app.galaxyraw",
      "com.google.android.GoogleCamera",
      "com.motorola.camera3",
      "com.oneplus.camera",
      "com.oplus.camera",
      "com.xiaomi.camera",
      "com.vivo.camera",
      "com.hihonor.camera",
      "net.sourceforge.opencamera",
      "com.blackmagicdesign.android.blackmagiccam",
      "com.android.camera2",
    )
    cameras.forEach { pkg ->
      assertTrue("Expected camera detection for $pkg", AppExclusionMatcher.isCameraPackage(pkg))
    }

    val nonCameras = listOf(
      "android",
      "com.android.systemui",
      "com.android.chrome",
      "com.sec.android.gallery3d",
      "com.google.android.apps.photos",
      "com.zreach.app",
      "com.sec.android.app.launcher",
    )
    nonCameras.forEach { pkg ->
      assertFalse("Did not expect camera detection for $pkg", AppExclusionMatcher.isCameraPackage(pkg))
    }

    // Dynamic PM discovery handles custom OEM camera packages
    assertTrue(
      AppExclusionMatcher.isCameraPackage(
        packageName = "com.vendor.customproshot",
        discoveredCameraPackages = setOf("com.vendor.customproshot"),
      ),
    )
  }

  @Test
  fun windowPackageTracker_keepsExcludedAppBlockedAcrossNotificationShadeTaskbarTouchAndIme() {
    val tracker = WindowPackageTracker()
    val excluded = setOf("com.example.game")
    val isBlocked: (String) -> Boolean = { it in excluded || AppExclusionMatcher.isCameraPackage(it) }

    val gameWindow = TrackedWindowInfo(
      windowId = 10,
      kind = TrackedWindowKind.APPLICATION,
      rootPackageName = "com.example.game",
      isFocused = true,
      isActive = true,
      left = 0,
      top = 0,
      right = screenW,
      bottom = screenH,
    )

    // 1. User enters excluded game
    tracker.onWindowStateChanged(
      packageName = "com.example.game",
      className = "com.example.game.MainActivity",
      windowId = 10,
      isFullScreen = true,
      visibleWindows = listOf(gameWindow),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      selfPackage = selfPkg,
      isPackageBlocked = isBlocked,
    )
    assertTrue(tracker.evaluateActiveExclusion(excluded, autoPauseCameraApps = true, emptySet()).blocked)

    // 2. User pulls down SystemUI notification shade (TYPE_SYSTEM) -> stays blocked
    tracker.onWindowStateChanged(
      packageName = "com.android.systemui",
      className = "com.android.systemui.shade.NotificationShadeWindowView",
      windowId = 90,
      isFullScreen = false,
      visibleWindows = listOf(
        gameWindow,
        TrackedWindowInfo(windowId = 90, kind = TrackedWindowKind.SYSTEM, left = 0, top = 0, right = screenW, bottom = screenH),
      ),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      selfPackage = selfPkg,
      isPackageBlocked = isBlocked,
    )
    assertTrue(tracker.evaluateActiveExclusion(excluded, autoPauseCameraApps = true, emptySet()).blocked)

    // 3. Even if Notification Shade temporarily covers all APPLICATION windows -> stays blocked
    tracker.onWindowsChanged(
      visibleWindows = listOf(
        TrackedWindowInfo(windowId = 90, kind = TrackedWindowKind.SYSTEM, left = 0, top = 0, right = screenW, bottom = screenH),
      ),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      selfPackage = selfPkg,
      isPackageBlocked = isBlocked,
    )
    assertTrue(tracker.evaluateActiveExclusion(excluded, autoPauseCameraApps = true, emptySet()).blocked)

    // 4. User swipes bottom Taskbar (Launcher dock strip, non-fullscreen small height) -> stays blocked
    val taskbarWindow = TrackedWindowInfo(
      windowId = 91,
      kind = TrackedWindowKind.APPLICATION,
      rootPackageName = "com.sec.android.app.launcher",
      left = 0,
      top = screenH - 180,
      right = screenW,
      bottom = screenH,
    )
    tracker.onWindowStateChanged(
      packageName = "com.sec.android.app.launcher",
      className = "com.android.launcher3.taskbar.TaskbarActivityContext",
      windowId = 91,
      isFullScreen = false,
      visibleWindows = listOf(gameWindow, taskbarWindow),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      selfPackage = selfPkg,
      isPackageBlocked = isBlocked,
    )
    assertTrue(tracker.evaluateActiveExclusion(excluded, autoPauseCameraApps = true, emptySet()).blocked)

    // 5. Screen touch triggers Game Booster, Edge Panel, Keyboard, or Toast -> stays blocked
    tracker.onWindowStateChanged(
      packageName = "com.samsung.android.game.gametools",
      className = "FloatingBar",
      windowId = 92,
      isFullScreen = false,
      visibleWindows = listOf(gameWindow),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      selfPackage = selfPkg,
      isPackageBlocked = isBlocked,
    )
    tracker.onWindowStateChanged(
      packageName = "com.samsung.android.honeyboard",
      className = "InputMethod",
      windowId = 93,
      isFullScreen = false,
      visibleWindows = listOf(
        gameWindow,
        TrackedWindowInfo(windowId = 93, kind = TrackedWindowKind.INPUT_METHOD, left = 0, top = 1200, right = screenW, bottom = screenH),
      ),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      selfPackage = selfPkg,
      isPackageBlocked = isBlocked,
    )
    assertTrue(tracker.evaluateActiveExclusion(excluded, autoPauseCameraApps = true, emptySet()).blocked)

    // 6. User actually leaves game and opens Chrome fullscreen -> unblocks cleanly
    val chromeWindow = TrackedWindowInfo(
      windowId = 15,
      kind = TrackedWindowKind.APPLICATION,
      rootPackageName = "com.android.chrome",
      isFocused = true,
      isActive = true,
      left = 0,
      top = 0,
      right = screenW,
      bottom = screenH,
    )
    tracker.onWindowStateChanged(
      packageName = "com.android.chrome",
      className = "org.chromium.chrome.browser.ChromeTabbedActivity",
      windowId = 15,
      isFullScreen = true,
      visibleWindows = listOf(chromeWindow),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      selfPackage = selfPkg,
      isPackageBlocked = isBlocked,
    )
    val afterSwitch = tracker.evaluateActiveExclusion(excluded, autoPauseCameraApps = true, emptySet())
    assertFalse(afterSwitch.blocked)
    assertEquals("com.android.chrome", afterSwitch.displayPackage)
  }

  @Test
  fun windowPackageTracker_blocksCameraAndSplitScreenUntilCameraWindowCloses() {
    val tracker = WindowPackageTracker()
    val isBlocked: (String) -> Boolean = { AppExclusionMatcher.isCameraPackage(it) }

    val chromeSplit = TrackedWindowInfo(
      windowId = 20,
      kind = TrackedWindowKind.APPLICATION,
      rootPackageName = "com.android.chrome",
      left = 0,
      top = 0,
      right = screenW / 2,
      bottom = screenH,
    )
    val cameraSplit = TrackedWindowInfo(
      windowId = 21,
      kind = TrackedWindowKind.APPLICATION,
      rootPackageName = "com.sec.android.app.camera",
      isFocused = true,
      left = screenW / 2,
      top = 0,
      right = screenW,
      bottom = screenH,
    )

    // Even if user taps Chrome side in split screen while Camera is also visible, Camera keeps overlay paused
    tracker.onWindowStateChanged(
      packageName = "com.android.chrome",
      className = "ChromeTabbedActivity",
      windowId = 20,
      isFullScreen = false,
      visibleWindows = listOf(chromeSplit, cameraSplit),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      selfPackage = selfPkg,
      isPackageBlocked = isBlocked,
    )
    val splitEval = tracker.evaluateActiveExclusion(emptySet(), autoPauseCameraApps = true, emptySet())
    assertTrue(splitEval.blocked)
    assertTrue(splitEval.isCameraMatch)
    assertEquals("Auto-paused in Camera app", splitEval.reason)

    // When Camera half closes leaving only Chrome, zReach immediately unblocks
    tracker.onWindowsChanged(
      visibleWindows = listOf(chromeSplit),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      selfPackage = selfPkg,
      isPackageBlocked = isBlocked,
    )
    val afterClose = tracker.evaluateActiveExclusion(emptySet(), autoPauseCameraApps = true, emptySet())
    assertFalse(afterClose.blocked)
  }
}
