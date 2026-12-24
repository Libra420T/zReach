package com.zreach.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.zreach.app.model.FoldDiagnostics
import com.zreach.app.model.PermissionHealth
import com.zreach.app.model.ServiceRuntimeStatus
import com.zreach.app.model.ZReachConfig
import com.zreach.app.ui.SettingsTab
import com.zreach.app.ui.screens.ZReachMainScreen
import com.zreach.app.ui.theme.ZReachTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ZReachMainScreenTest {
  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun rendersPillTabsAndSwitchesTabs() {
    var selectedTab = SettingsTab.OVERVIEW
    composeTestRule.setContent {
      ZReachTheme(dynamicColor = false) {
        ZReachMainScreen(
          config = ZReachConfig(),
          runtimeStatus = ServiceRuntimeStatus(),
          foldDiagnostics = FoldDiagnostics(),
          permissionHealth = PermissionHealth(),
          installedApps = emptyList(),
          selectedTab = selectedTab,
          onSelectTab = { selectedTab = it },
          onUpdateConfig = {},
          onApplyPreset = {},
          onApplyPositionPreset = {},
          onServiceCommand = {},
          onOpenAccessibilitySettings = {},
          onOpenAppInfoSettings = {},
          onOpenOverlaySettings = {},
          onRequestBatteryOptimization = {},
          onRequestNotifications = {},
          onLoadInstalledApps = {},
          onToggleExcludedPackage = {},
          onExportJson = { "{}" },
          onImportJson = { Result.success(Unit) },
          onResetDefaults = {},
        )
      }
    }

    composeTestRule.onNodeWithText("zReach").assertIsDisplayed()
    composeTestRule.onNodeWithText("Pad & Style").performClick()
    assertEquals(SettingsTab.PAD_STYLE, selectedTab)
  }
}
