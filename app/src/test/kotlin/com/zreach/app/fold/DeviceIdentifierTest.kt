package com.zreach.app.fold

import com.zreach.app.model.DeviceFormFactor
import com.zreach.app.model.DeviceMatchConfidence
import com.zreach.app.model.DisplaySnapshot
import com.zreach.app.model.HardwareSignalInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceIdentifierTest {

  @Test
  fun identify_samsungFold7FlipAndTab_matchesVerifiedModels() {
    val fold7 = DeviceIdentifier.identify(
      HardwareSignalInput(
        manufacturer = "samsung",
        brand = "samsung",
        model = "SM-F966U",
        device = "q7q",
        hardware = "qcom",
        hasHingeSensor = true,
      ),
    )
    assertEquals("samsung", fold7.brandKey)
    assertEquals("Samsung", fold7.brandDisplay)
    assertEquals(DeviceFormFactor.BOOK_FOLDABLE, fold7.detectedFormFactor)
    assertEquals(DeviceMatchConfidence.VERIFIED_MODEL, fold7.confidence)
    assertTrue(fold7.modelDisplay.contains("Z Fold7"))

    val flip6 = DeviceIdentifier.identify(
      HardwareSignalInput(
        manufacturer = "samsung",
        brand = "samsung",
        model = "SM-F741U",
        device = "b6q",
        hasHingeSensor = true,
      ),
    )
    assertEquals(DeviceFormFactor.CLAMSHELL_FLIP, flip6.detectedFormFactor)
    assertTrue(flip6.modelDisplay.contains("Z Flip6"))

    val tabS9 = DeviceIdentifier.identify(
      HardwareSignalInput(
        manufacturer = "samsung",
        brand = "samsung",
        model = "SM-X710",
        device = "gts9wifi",
      ),
    )
    assertEquals(DeviceFormFactor.TABLET, tabS9.detectedFormFactor)
    assertEquals(580, tabS9.recommendedMinWidthDp)
  }

  @Test
  fun identify_googlePixelFold9ProFoldAndTablet_matchesCorrectly() {
    val pixelFold = DeviceIdentifier.identify(
      HardwareSignalInput(
        manufacturer = "Google",
        brand = "google",
        model = "Pixel Fold",
        device = "felix",
        hardware = "felix",
        hasHingeSensor = true,
      ),
    )
    assertEquals("google", pixelFold.brandKey)
    assertEquals("Google", pixelFold.brandDisplay)
    assertEquals(DeviceFormFactor.BOOK_FOLDABLE, pixelFold.detectedFormFactor)

    val pixel9Fold = DeviceIdentifier.identify(
      HardwareSignalInput(
        manufacturer = "Google",
        brand = "google",
        model = "Pixel 9 Pro Fold",
        device = "comet",
        hasHingeSensor = true,
      ),
    )
    assertEquals(DeviceFormFactor.BOOK_FOLDABLE, pixel9Fold.detectedFormFactor)
    assertEquals("Pixel 9 Pro Fold", pixel9Fold.modelDisplay)

    val pixelTablet = DeviceIdentifier.identify(
      HardwareSignalInput(
        manufacturer = "Google",
        brand = "google",
        model = "Pixel Tablet",
        device = "tangorpro",
      ),
    )
    assertEquals(DeviceFormFactor.TABLET, pixelTablet.detectedFormFactor)
  }

  @Test
  fun identify_motorolaRazr_matchesClamshellFlip() {
    val razr = DeviceIdentifier.identify(
      HardwareSignalInput(
        manufacturer = "motorola",
        brand = "motorola",
        model = "motorola razr ultra 2024",
        device = "arcfox",
        hasHingeSensor = true,
      ),
    )
    assertEquals("motorola", razr.brandKey)
    assertEquals("Motorola", razr.brandDisplay)
    assertEquals(DeviceFormFactor.CLAMSHELL_FLIP, razr.detectedFormFactor)
    assertEquals(DeviceMatchConfidence.VERIFIED_MODEL, razr.confidence)
  }

  @Test
  fun identify_onePlusOpenAndPad_matchesBookAndTablet() {
    val open = DeviceIdentifier.identify(
      HardwareSignalInput(
        manufacturer = "OnePlus",
        brand = "OnePlus",
        model = "CPH2551",
        device = "OP5913L1",
        hasHingeSensor = true,
      ),
    )
    assertEquals("oneplus", open.brandKey)
    assertEquals("OnePlus", open.brandDisplay)
    assertEquals(DeviceFormFactor.BOOK_FOLDABLE, open.detectedFormFactor)

    val pad2 = DeviceIdentifier.identify(
      HardwareSignalInput(
        manufacturer = "OnePlus",
        brand = "OnePlus",
        model = "OPD2403",
        device = "OPD2403",
      ),
    )
    assertEquals(DeviceFormFactor.TABLET, pad2.detectedFormFactor)
  }

  @Test
  fun identify_xiaomiMixFoldFlipAndPad_matchesAllThree() {
    val mixFold = DeviceIdentifier.identify(
      HardwareSignalInput(
        manufacturer = "Xiaomi",
        brand = "Xiaomi",
        model = "2308CPXD0C",
        device = "babylon",
        hasHingeSensor = true,
      ),
    )
    assertEquals("xiaomi", mixFold.brandKey)
    assertEquals("Xiaomi", mixFold.brandDisplay)
    assertEquals(DeviceFormFactor.BOOK_FOLDABLE, mixFold.detectedFormFactor)

    val mixFlip = DeviceIdentifier.identify(
      HardwareSignalInput(
        manufacturer = "Xiaomi",
        brand = "Xiaomi",
        model = "2405CPCFBG",
        device = "ruyi",
        hasHingeSensor = true,
      ),
    )
    assertEquals(DeviceFormFactor.CLAMSHELL_FLIP, mixFlip.detectedFormFactor)

    val pad6 = DeviceIdentifier.identify(
      HardwareSignalInput(
        manufacturer = "Xiaomi",
        brand = "Xiaomi",
        model = "23043RP34G",
        device = "pipa",
      ),
    )
    assertEquals(DeviceFormFactor.TABLET, pad6.detectedFormFactor)
  }

  @Test
  fun identify_oppoVivoHonorLenovoAndUnknownGeometry_worksUniversally() {
    val findN2 = DeviceIdentifier.identify(
      HardwareSignalInput(manufacturer = "OPPO", brand = "OPPO", model = "PGT110", hasHingeSensor = true),
    )
    assertEquals(DeviceFormFactor.BOOK_FOLDABLE, findN2.detectedFormFactor)
    assertEquals(490, findN2.recommendedMinWidthDp)

    val findN3Flip = DeviceIdentifier.identify(
      HardwareSignalInput(manufacturer = "OPPO", brand = "OPPO", model = "CPH2519", hasHingeSensor = true),
    )
    assertEquals(DeviceFormFactor.CLAMSHELL_FLIP, findN3Flip.detectedFormFactor)

    val xFold3 = DeviceIdentifier.identify(
      HardwareSignalInput(manufacturer = "vivo", brand = "vivo", model = "V2337A", hasHingeSensor = true),
    )
    assertEquals(DeviceFormFactor.BOOK_FOLDABLE, xFold3.detectedFormFactor)

    val magicV3 = DeviceIdentifier.identify(
      HardwareSignalInput(manufacturer = "HONOR", brand = "HONOR", model = "FCP-N49", hasHingeSensor = true),
    )
    assertEquals(DeviceFormFactor.BOOK_FOLDABLE, magicV3.detectedFormFactor)

    val lenovoTab = DeviceIdentifier.identify(
      HardwareSignalInput(manufacturer = "LENOVO", brand = "Lenovo", model = "TB371FC"),
    )
    assertEquals(DeviceFormFactor.TABLET, lenovoTab.detectedFormFactor)

    // Unknown manufacturer with large screen geometry -> TABLET
    val genericTablet = DeviceIdentifier.identify(
      input = HardwareSignalInput(manufacturer = "CustomOEM", brand = "CustomOEM", model = "Slate Pro"),
      snapshot = DisplaySnapshot(widthPx = 2560, heightPx = 1600, density = 2f, isLandscape = true),
    )
    assertEquals(DeviceFormFactor.TABLET, genericTablet.detectedFormFactor)

    // Unknown manufacturer with hinge sensor & narrow tall flip geometry -> CLAMSHELL_FLIP
    val genericFlip = DeviceIdentifier.identify(
      input = HardwareSignalInput(manufacturer = "CustomOEM", brand = "CustomOEM", model = "Proto-X", hasHingeSensor = true),
      snapshot = DisplaySnapshot(widthPx = 1080, heightPx = 2640, density = 2.625f, isLandscape = false, hingeAngleDegrees = 180f),
    )
    assertEquals(DeviceFormFactor.CLAMSHELL_FLIP, genericFlip.detectedFormFactor)
  }
}
