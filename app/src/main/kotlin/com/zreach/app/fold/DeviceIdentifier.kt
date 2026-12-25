package com.zreach.app.fold

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import com.zreach.app.model.DeviceFormFactor
import com.zreach.app.model.DeviceIdentity
import com.zreach.app.model.DeviceMatchConfidence
import com.zreach.app.model.DisplaySnapshot
import com.zreach.app.model.FoldFeatureKind
import com.zreach.app.model.HardwareSignalInput
import java.util.Locale

/**
 * Pure-Kotlin universal brand, hardware, and model identifier for foldables, flips, tablets,
 * and large-screen Android devices across Samsung, Google, Motorola, OnePlus, Xiaomi, OPPO,
 * Vivo, Honor, Lenovo, and generic hardware.
 */
object DeviceIdentifier {

  fun fromAndroidBuild(
    context: Context,
    snapshot: DisplaySnapshot? = null,
  ): DeviceIdentity {
    val sensorManager = context.getSystemService(SensorManager::class.java)
    val hasHingeSensor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      sensorManager?.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE) != null
    } else {
      false
    }
    val hasHingeFeature = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      context.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE)
    } else {
      false
    }

    return identify(
      input = HardwareSignalInput(
        manufacturer = Build.MANUFACTURER.orEmpty(),
        brand = Build.BRAND.orEmpty(),
        model = Build.MODEL.orEmpty(),
        device = Build.DEVICE.orEmpty(),
        product = Build.PRODUCT.orEmpty(),
        hardware = Build.HARDWARE.orEmpty(),
        board = Build.BOARD.orEmpty(),
        sdkInt = Build.VERSION.SDK_INT,
        hasHingeSensor = hasHingeSensor,
        hasHingeSystemFeature = hasHingeFeature,
      ),
      snapshot = snapshot,
    )
  }

  fun identify(
    input: HardwareSignalInput,
    snapshot: DisplaySnapshot? = null,
  ): DeviceIdentity {
    val mfg = input.manufacturer.trim()
    val brandRaw = input.brand.trim()
    val modelRaw = input.model.trim()
    val deviceRaw = input.device.trim()
    val productRaw = input.product.trim()
    val hardwareRaw = input.hardware.trim()
    val boardRaw = input.board.trim()

    val combined = listOf(mfg, brandRaw, modelRaw, deviceRaw, productRaw)
      .filter { it.isNotBlank() }
      .joinToString(" ")
      .lowercase(Locale.US)
    val modelLower = modelRaw.lowercase(Locale.US)
    val deviceLower = deviceRaw.lowercase(Locale.US)
    val brandLower = (brandRaw.ifBlank { mfg }).lowercase(Locale.US)
    val mfgLower = mfg.lowercase(Locale.US)
    val hingePresent = input.hasHingeSensor || input.hasHingeSystemFeature ||
      snapshot?.foldFeatureKind?.let { it != FoldFeatureKind.NONE } == true

    val brandKey = detectBrandKey(mfgLower, brandLower, modelLower, combined)
    val brandDisplay = formatBrandDisplay(brandKey, mfg.ifBlank { brandRaw })

    val matched = when (brandKey) {
      "samsung" -> matchSamsung(modelRaw, modelLower, deviceLower, combined, hingePresent)
      "google" -> matchGoogle(modelRaw, modelLower, deviceLower, combined, hingePresent)
      "motorola" -> matchMotorola(modelRaw, modelLower, deviceLower, combined, hingePresent)
      "oneplus" -> matchOnePlus(modelRaw, modelLower, deviceLower, combined, hingePresent)
      "xiaomi", "redmi", "poco" -> matchXiaomi(brandDisplay, modelRaw, modelLower, deviceLower, combined, hingePresent)
      "oppo" -> matchOppo(modelRaw, modelLower, deviceLower, combined, hingePresent)
      "vivo" -> matchVivo(modelRaw, modelLower, deviceLower, combined, hingePresent)
      "honor" -> matchHonor(modelRaw, modelLower, deviceLower, combined, hingePresent)
      "lenovo" -> matchLenovo(modelRaw, modelLower, deviceLower, combined, hingePresent)
      else -> null
    }

    if (matched != null) {
      return DeviceIdentity(
        brandKey = brandKey,
        brandDisplay = brandDisplay,
        familyDisplay = matched.familyDisplay,
        modelDisplay = matched.modelDisplay,
        modelCode = modelRaw,
        deviceCode = deviceRaw,
        hardware = hardwareRaw,
        board = boardRaw,
        sdkInt = input.sdkInt,
        hasHingeSensor = hingePresent,
        detectedFormFactor = matched.formFactor,
        confidence = matched.confidence,
        recommendedMinWidthDp = matched.recommendedMinWidthDp,
        notes = matched.notes,
      )
    }

    val inferred = inferFromSignals(
      brandDisplay = brandDisplay,
      modelRaw = modelRaw,
      combined = combined,
      hingePresent = hingePresent,
      snapshot = snapshot,
    )

    return DeviceIdentity(
      brandKey = brandKey,
      brandDisplay = brandDisplay,
      familyDisplay = inferred.familyDisplay,
      modelDisplay = inferred.modelDisplay,
      modelCode = modelRaw,
      deviceCode = deviceRaw,
      hardware = hardwareRaw,
      board = boardRaw,
      sdkInt = input.sdkInt,
      hasHingeSensor = hingePresent,
      detectedFormFactor = inferred.formFactor,
      confidence = inferred.confidence,
      recommendedMinWidthDp = inferred.recommendedMinWidthDp,
      notes = inferred.notes,
    )
  }

  private data class MatchResult(
    val familyDisplay: String,
    val modelDisplay: String,
    val formFactor: DeviceFormFactor,
    val confidence: DeviceMatchConfidence,
    val recommendedMinWidthDp: Int,
    val notes: String,
  )

  private fun detectBrandKey(
    mfgLower: String,
    brandLower: String,
    modelLower: String,
    combined: String,
  ): String = when {
    "samsung" in mfgLower || "samsung" in brandLower || modelLower.startsWith("sm-") -> "samsung"
    "google" in mfgLower || "google" in brandLower || "pixel" in modelLower -> "google"
    "motorola" in mfgLower || "motorola" in brandLower || "razr" in combined -> "motorola"
    "oneplus" in mfgLower || "oneplus" in brandLower || "oneplus" in combined -> "oneplus"
    "redmi" in brandLower -> "redmi"
    "poco" in brandLower -> "poco"
    "xiaomi" in mfgLower || "xiaomi" in brandLower || "mix fold" in combined || "mix flip" in combined -> "xiaomi"
    "oppo" in mfgLower || "oppo" in brandLower || "find n" in combined -> "oppo"
    "vivo" in mfgLower || "vivo" in brandLower || "x fold" in combined || "x flip" in combined -> "vivo"
    "honor" in mfgLower || "honor" in brandLower || "magic v" in combined -> "honor"
    "lenovo" in mfgLower || "lenovo" in brandLower -> "lenovo"
    brandLower.isNotBlank() -> brandLower
    mfgLower.isNotBlank() -> mfgLower
    else -> "android"
  }

  private fun formatBrandDisplay(brandKey: String, raw: String): String = when (brandKey) {
    "samsung" -> "Samsung"
    "google" -> "Google"
    "motorola" -> "Motorola"
    "oneplus" -> "OnePlus"
    "xiaomi" -> "Xiaomi"
    "redmi" -> "Redmi"
    "poco" -> "POCO"
    "oppo" -> "OPPO"
    "vivo" -> "vivo"
    "honor" -> "HONOR"
    "lenovo" -> "Lenovo"
    "asus" -> "ASUS"
    "sony" -> "Sony"
    "huawei" -> "HUAWEI"
    "nothing" -> "Nothing"
    "android" -> "Android"
    else -> raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
  }

  private fun matchSamsung(
    modelRaw: String,
    modelLower: String,
    deviceLower: String,
    combined: String,
    hingePresent: Boolean,
  ): MatchResult? {
    // Galaxy Z Fold / TriFold families (SM-F9xx + q*q / b* codenames)
    if (
      Regex("^sm-f9\\d{2}").containsMatchIn(modelLower) ||
      "z fold" in combined ||
      "galaxy fold" in combined ||
      "tri-fold" in combined ||
      "trifold" in combined ||
      Regex("^q[2-9]q?$").containsMatchIn(deviceLower) ||
      deviceLower == "f2q"
    ) {
      val seriesName = when {
        modelLower.startsWith("sm-f968") || "trifold" in combined -> "Galaxy Z TriFold"
        modelLower.startsWith("sm-f966") || "fold7" in combined || "fold 7" in combined || deviceLower.startsWith("q7") -> "Galaxy Z Fold7"
        modelLower.startsWith("sm-f958") -> "Galaxy Z Fold SE"
        modelLower.startsWith("sm-f956") || "fold6" in combined || "fold 6" in combined || deviceLower.startsWith("q6") -> "Galaxy Z Fold6"
        modelLower.startsWith("sm-f946") || "fold5" in combined || "fold 5" in combined || deviceLower.startsWith("q5") -> "Galaxy Z Fold5"
        modelLower.startsWith("sm-f936") || "fold4" in combined || "fold 4" in combined || deviceLower.startsWith("q4") -> "Galaxy Z Fold4"
        modelLower.startsWith("sm-f926") || "fold3" in combined || "fold 3" in combined || deviceLower.startsWith("q2") -> "Galaxy Z Fold3"
        modelLower.startsWith("sm-f916") -> "Galaxy Z Fold2"
        modelLower.startsWith("sm-f90") -> "Galaxy Fold"
        else -> "Galaxy Z Fold"
      }
      return MatchResult(
        familyDisplay = "Galaxy Z Fold",
        modelDisplay = formatModelWithCode(seriesName, modelRaw),
        formFactor = DeviceFormFactor.BOOK_FOLDABLE,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 540,
        notes = "Dual-screen book foldable; Unfolded Only shows cursor on inner display.",
      )
    }

    // Galaxy Z Flip families (SM-F7xx + b*q codenames)
    if (
      Regex("^sm-f7\\d{2}").containsMatchIn(modelLower) ||
      "z flip" in combined ||
      Regex("^b[2-9]q?$").containsMatchIn(deviceLower) ||
      deviceLower.startsWith("bloom")
    ) {
      val seriesName = when {
        modelLower.startsWith("sm-f766") || deviceLower.startsWith("b7") -> "Galaxy Z Flip7"
        modelLower.startsWith("sm-f761") -> "Galaxy Z Flip7 FE"
        modelLower.startsWith("sm-f741") || deviceLower.startsWith("b6") -> "Galaxy Z Flip6"
        modelLower.startsWith("sm-f731") || deviceLower.startsWith("b5") -> "Galaxy Z Flip5"
        modelLower.startsWith("sm-f721") || deviceLower.startsWith("b4") -> "Galaxy Z Flip4"
        modelLower.startsWith("sm-f711") || deviceLower.startsWith("b2") -> "Galaxy Z Flip3"
        modelLower.startsWith("sm-f70") -> "Galaxy Z Flip"
        else -> "Galaxy Z Flip"
      }
      return MatchResult(
        familyDisplay = "Galaxy Z Flip",
        modelDisplay = formatModelWithCode(seriesName, modelRaw),
        formFactor = DeviceFormFactor.CLAMSHELL_FLIP,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 460,
        notes = "Clamshell flip foldable; detects open ~21:9 screen via hinge & aspect ratio.",
      )
    }

    // Galaxy Tab families (SM-X / SM-T / SM-P)
    if (
      Regex("^sm-[xtp]\\d{3}").containsMatchIn(modelLower) ||
      "galaxy tab" in combined ||
      deviceLower.startsWith("gts") ||
      deviceLower.startsWith("gta")
    ) {
      return MatchResult(
        familyDisplay = "Galaxy Tab",
        modelDisplay = formatModelWithCode("Galaxy Tab", modelRaw),
        formFactor = DeviceFormFactor.TABLET,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 580,
        notes = "Large tablet display; pad activates automatically with Unfolded / Tablet rules.",
      )
    }

    if (hingePresent) {
      return MatchResult(
        familyDisplay = "Samsung Foldable",
        modelDisplay = modelRaw.ifBlank { "Samsung Foldable" },
        formFactor = DeviceFormFactor.BOOK_FOLDABLE,
        confidence = DeviceMatchConfidence.BRAND_FAMILY,
        recommendedMinWidthDp = 540,
        notes = "Hinge sensor detected on Samsung device.",
      )
    }
    return null
  }

  private fun matchGoogle(
    modelRaw: String,
    modelLower: String,
    deviceLower: String,
    combined: String,
    hingePresent: Boolean,
  ): MatchResult? {
    if (
      deviceLower in setOf("felix", "comet", "rango") ||
      ("pixel" in combined && "fold" in combined)
    ) {
      val seriesName = when {
        deviceLower == "rango" || "10 pro fold" in modelLower -> "Pixel 10 Pro Fold"
        deviceLower == "comet" || "9 pro fold" in modelLower -> "Pixel 9 Pro Fold"
        deviceLower == "felix" || modelLower == "pixel fold" -> "Pixel Fold"
        else -> modelRaw.ifBlank { "Pixel Fold" }
      }
      return MatchResult(
        familyDisplay = "Pixel Fold",
        modelDisplay = seriesName,
        formFactor = DeviceFormFactor.BOOK_FOLDABLE,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 540,
        notes = "Wide-cover Google book foldable; supports hinge angle and inner screen rules.",
      )
    }

    if (
      deviceLower.startsWith("tangor") ||
      ("pixel" in combined && "tablet" in combined)
    ) {
      return MatchResult(
        familyDisplay = "Pixel Tablet",
        modelDisplay = modelRaw.ifBlank { "Pixel Tablet" },
        formFactor = DeviceFormFactor.TABLET,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 580,
        notes = "Google Pixel Tablet; large screen enables thumb pad out of the box.",
      )
    }

    if (hingePresent) {
      return MatchResult(
        familyDisplay = "Google Foldable",
        modelDisplay = modelRaw.ifBlank { "Pixel Foldable" },
        formFactor = DeviceFormFactor.BOOK_FOLDABLE,
        confidence = DeviceMatchConfidence.BRAND_FAMILY,
        recommendedMinWidthDp = 540,
        notes = "Hinge sensor detected on Pixel hardware.",
      )
    }
    return null
  }

  private fun matchMotorola(
    modelRaw: String,
    modelLower: String,
    deviceLower: String,
    combined: String,
    hingePresent: Boolean,
  ): MatchResult? {
    val razrDevices = setOf("juno", "zeekr", "arcfox", "glory", "air", "orion", "maven", "smith", "odyssey")
    val razrModels = listOf("xt2251", "xt2321", "xt2323", "xt2451", "xt2453", "xt2551")
    if (
      "razr" in combined ||
      deviceLower in razrDevices ||
      razrModels.any { it in modelLower }
    ) {
      return MatchResult(
        familyDisplay = "Motorola Razr",
        modelDisplay = formatModelWithCode("Motorola Razr", modelRaw),
        formFactor = DeviceFormFactor.CLAMSHELL_FLIP,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 460,
        notes = "Clamshell Razr foldable; differentiates external cover display from tall inner screen.",
      )
    }

    if ("moto tab" in combined || "tab g" in combined || "tablet" in combined) {
      return MatchResult(
        familyDisplay = "Moto Tab",
        modelDisplay = modelRaw.ifBlank { "Moto Tab" },
        formFactor = DeviceFormFactor.TABLET,
        confidence = DeviceMatchConfidence.BRAND_FAMILY,
        recommendedMinWidthDp = 580,
        notes = "Motorola tablet display.",
      )
    }

    if (hingePresent) {
      return MatchResult(
        familyDisplay = "Motorola Foldable",
        modelDisplay = modelRaw.ifBlank { "Motorola Foldable" },
        formFactor = DeviceFormFactor.CLAMSHELL_FLIP,
        confidence = DeviceMatchConfidence.BRAND_FAMILY,
        recommendedMinWidthDp = 460,
        notes = "Hinge sensor detected on Motorola device.",
      )
    }
    return null
  }

  private fun matchOnePlus(
    modelRaw: String,
    modelLower: String,
    deviceLower: String,
    combined: String,
    hingePresent: Boolean,
  ): MatchResult? {
    if (
      "oneplus open" in combined ||
      "cph2551" in modelLower ||
      "op5913" in deviceLower ||
      "op594" in deviceLower
    ) {
      return MatchResult(
        familyDisplay = "OnePlus Open",
        modelDisplay = formatModelWithCode("OnePlus Open", modelRaw),
        formFactor = DeviceFormFactor.BOOK_FOLDABLE,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 540,
        notes = "OnePlus Open book foldable; supports hinge angle and FlexForm posture.",
      )
    }

    if (
      "oneplus pad" in combined ||
      modelLower.startsWith("opd") ||
      "pad go" in combined
    ) {
      return MatchResult(
        familyDisplay = "OnePlus Pad",
        modelDisplay = formatModelWithCode("OnePlus Pad", modelRaw),
        formFactor = DeviceFormFactor.TABLET,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 580,
        notes = "OnePlus tablet display; thumb cursor enabled across full canvas.",
      )
    }

    if (hingePresent) {
      return MatchResult(
        familyDisplay = "OnePlus Foldable",
        modelDisplay = modelRaw.ifBlank { "OnePlus Foldable" },
        formFactor = DeviceFormFactor.BOOK_FOLDABLE,
        confidence = DeviceMatchConfidence.BRAND_FAMILY,
        recommendedMinWidthDp = 540,
        notes = "Hinge sensor detected on OnePlus hardware.",
      )
    }
    return null
  }

  private fun matchXiaomi(
    brandDisplay: String,
    modelRaw: String,
    modelLower: String,
    deviceLower: String,
    combined: String,
    hingePresent: Boolean,
  ): MatchResult? {
    val mixFlipDevices = setOf("ruyi")
    if (
      "mix flip" in combined ||
      "2405cpcfb" in modelLower ||
      deviceLower in mixFlipDevices
    ) {
      return MatchResult(
        familyDisplay = "Xiaomi Mix Flip",
        modelDisplay = formatModelWithCode("Xiaomi Mix Flip", modelRaw),
        formFactor = DeviceFormFactor.CLAMSHELL_FLIP,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 460,
        notes = "Xiaomi clamshell flip; tracks unfolded 21:9 screen + hinge sensor.",
      )
    }

    val mixFoldDevices = setOf("cetus", "zizhan", "babylon", "gugu")
    val mixFoldModels = listOf("2106118c", "22061218c", "2308cpxd0", "24072px77")
    if (
      "mix fold" in combined ||
      deviceLower in mixFoldDevices ||
      mixFoldModels.any { it in modelLower }
    ) {
      return MatchResult(
        familyDisplay = "Xiaomi Mix Fold",
        modelDisplay = formatModelWithCode("Xiaomi Mix Fold", modelRaw),
        formFactor = DeviceFormFactor.BOOK_FOLDABLE,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 540,
        notes = "Xiaomi Mix Fold series book foldable.",
      )
    }

    val xiaomiPadDevices = setOf(
      "nabu", "elish", "enuma", "dagu", "pipa", "liuqin", "yudi",
      "sheng", "yunluo", "xun", "mucha", "dizi", "ruan", "miro",
    )
    val xiaomiPadModels = listOf("21051182", "23043rp34", "23046rp50", "24018rpac", "2405crpfd")
    if (
      "pad" in combined ||
      deviceLower in xiaomiPadDevices ||
      xiaomiPadModels.any { it in modelLower }
    ) {
      return MatchResult(
        familyDisplay = "$brandDisplay Pad",
        modelDisplay = formatModelWithCode("$brandDisplay Pad", modelRaw),
        formFactor = DeviceFormFactor.TABLET,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 580,
        notes = "Xiaomi/Redmi/POCO tablet detected; large-screen mode active.",
      )
    }

    if (hingePresent) {
      return MatchResult(
        familyDisplay = "$brandDisplay Foldable",
        modelDisplay = modelRaw.ifBlank { "$brandDisplay Foldable" },
        formFactor = DeviceFormFactor.BOOK_FOLDABLE,
        confidence = DeviceMatchConfidence.BRAND_FAMILY,
        recommendedMinWidthDp = 540,
        notes = "Hinge sensor detected on $brandDisplay device.",
      )
    }
    return null
  }

  private fun matchOppo(
    modelRaw: String,
    modelLower: String,
    deviceLower: String,
    combined: String,
    hingePresent: Boolean,
  ): MatchResult? {
    if (
      ("find n" in combined && "flip" in combined) ||
      "pht110" in modelLower ||
      "cph2437" in modelLower ||
      "cph2519" in modelLower
    ) {
      return MatchResult(
        familyDisplay = "OPPO Find N Flip",
        modelDisplay = formatModelWithCode("OPPO Find N Flip", modelRaw),
        formFactor = DeviceFormFactor.CLAMSHELL_FLIP,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 460,
        notes = "OPPO Find N Flip clamshell foldable.",
      )
    }

    if (
      "find n" in combined ||
      "peum00" in modelLower ||
      "pgt110" in modelLower ||
      "cph2499" in modelLower ||
      "cph2671" in modelLower ||
      "pkq110" in modelLower
    ) {
      val narrowerFirstGen = "peum00" in modelLower || "pgt110" in modelLower ||
        ("find n2" in combined) || modelLower == "find n"
      return MatchResult(
        familyDisplay = "OPPO Find N",
        modelDisplay = formatModelWithCode("OPPO Find N", modelRaw),
        formFactor = DeviceFormFactor.BOOK_FOLDABLE,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = if (narrowerFirstGen) 490 else 540,
        notes = "OPPO Find N book foldable; supports compact & wide inner displays.",
      )
    }

    if ("pad" in combined || modelLower.startsWith("opd")) {
      return MatchResult(
        familyDisplay = "OPPO Pad",
        modelDisplay = formatModelWithCode("OPPO Pad", modelRaw),
        formFactor = DeviceFormFactor.TABLET,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 580,
        notes = "OPPO Pad tablet detected.",
      )
    }

    if (hingePresent || deviceLower.startsWith("op")) {
      if (hingePresent) {
        return MatchResult(
          familyDisplay = "OPPO Foldable",
          modelDisplay = modelRaw.ifBlank { "OPPO Foldable" },
          formFactor = DeviceFormFactor.BOOK_FOLDABLE,
          confidence = DeviceMatchConfidence.BRAND_FAMILY,
          recommendedMinWidthDp = 520,
          notes = "Hinge sensor detected on OPPO hardware.",
        )
      }
    }
    return null
  }

  private fun matchVivo(
    modelRaw: String,
    modelLower: String,
    deviceLower: String,
    combined: String,
    hingePresent: Boolean,
  ): MatchResult? {
    if ("x flip" in combined || "v2256" in modelLower) {
      return MatchResult(
        familyDisplay = "vivo X Flip",
        modelDisplay = formatModelWithCode("vivo X Flip", modelRaw),
        formFactor = DeviceFormFactor.CLAMSHELL_FLIP,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 460,
        notes = "vivo clamshell flip foldable.",
      )
    }

    if (
      "x fold" in combined ||
      listOf("v2178", "v2266", "v2303", "v2337").any { it in modelLower || it in deviceLower }
    ) {
      return MatchResult(
        familyDisplay = "vivo X Fold",
        modelDisplay = formatModelWithCode("vivo X Fold", modelRaw),
        formFactor = DeviceFormFactor.BOOK_FOLDABLE,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 540,
        notes = "vivo X Fold book foldable.",
      )
    }

    if ("pad" in combined || listOf("pa2173", "pa2373", "pa2473").any { it in modelLower }) {
      return MatchResult(
        familyDisplay = "vivo Pad",
        modelDisplay = formatModelWithCode("vivo Pad", modelRaw),
        formFactor = DeviceFormFactor.TABLET,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 580,
        notes = "vivo Pad tablet detected.",
      )
    }

    if (hingePresent) {
      return MatchResult(
        familyDisplay = "vivo Foldable",
        modelDisplay = modelRaw.ifBlank { "vivo Foldable" },
        formFactor = DeviceFormFactor.BOOK_FOLDABLE,
        confidence = DeviceMatchConfidence.BRAND_FAMILY,
        recommendedMinWidthDp = 540,
        notes = "Hinge sensor detected on vivo hardware.",
      )
    }
    return null
  }

  private fun matchHonor(
    modelRaw: String,
    modelLower: String,
    deviceLower: String,
    combined: String,
    hingePresent: Boolean,
  ): MatchResult? {
    if ("flip" in combined || "fcp-an" in modelLower) {
      return MatchResult(
        familyDisplay = "HONOR Magic Flip",
        modelDisplay = formatModelWithCode("HONOR Magic Flip", modelRaw),
        formFactor = DeviceFormFactor.CLAMSHELL_FLIP,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 460,
        notes = "HONOR clamshell flip foldable.",
      )
    }

    if (
      "magic v" in combined ||
      listOf("mgi-an", "fri-an", "ver-n49", "ver-an", "fcp-n49", "bvq-").any { it in modelLower || it in deviceLower }
    ) {
      return MatchResult(
        familyDisplay = "HONOR Magic V",
        modelDisplay = formatModelWithCode("HONOR Magic V", modelRaw),
        formFactor = DeviceFormFactor.BOOK_FOLDABLE,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 540,
        notes = "HONOR Magic V slim book foldable.",
      )
    }

    if ("pad" in combined) {
      return MatchResult(
        familyDisplay = "HONOR Pad",
        modelDisplay = formatModelWithCode("HONOR Pad", modelRaw),
        formFactor = DeviceFormFactor.TABLET,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 580,
        notes = "HONOR tablet display.",
      )
    }

    if (hingePresent) {
      return MatchResult(
        familyDisplay = "HONOR Foldable",
        modelDisplay = modelRaw.ifBlank { "HONOR Foldable" },
        formFactor = DeviceFormFactor.BOOK_FOLDABLE,
        confidence = DeviceMatchConfidence.BRAND_FAMILY,
        recommendedMinWidthDp = 540,
        notes = "Hinge sensor detected on HONOR hardware.",
      )
    }
    return null
  }

  private fun matchLenovo(
    modelRaw: String,
    modelLower: String,
    deviceLower: String,
    combined: String,
    hingePresent: Boolean,
  ): MatchResult? {
    if (
      "tab" in combined ||
      "legion" in combined ||
      modelLower.startsWith("tb-") ||
      modelLower.startsWith("tb3") ||
      "y700" in deviceLower
    ) {
      return MatchResult(
        familyDisplay = "Lenovo Tab",
        modelDisplay = formatModelWithCode("Lenovo Tab", modelRaw),
        formFactor = DeviceFormFactor.TABLET,
        confidence = DeviceMatchConfidence.VERIFIED_MODEL,
        recommendedMinWidthDp = 580,
        notes = "Lenovo tablet display.",
      )
    }
    if (hingePresent) {
      return MatchResult(
        familyDisplay = "Lenovo Foldable",
        modelDisplay = modelRaw.ifBlank { "Lenovo Foldable" },
        formFactor = DeviceFormFactor.BOOK_FOLDABLE,
        confidence = DeviceMatchConfidence.BRAND_FAMILY,
        recommendedMinWidthDp = 540,
        notes = "Hinge sensor detected on Lenovo hardware.",
      )
    }
    return null
  }

  private fun inferFromSignals(
    brandDisplay: String,
    modelRaw: String,
    combined: String,
    hingePresent: Boolean,
    snapshot: DisplaySnapshot?,
  ): MatchResult {
    val cleanModel = modelRaw.ifBlank { "$brandDisplay Device" }
    val sw = snapshot?.smallestWidthDp ?: 0f
    val ar = snapshot?.aspectRatio ?: 0f

    return when {
      "flip" in combined || (hingePresent && sw in 300f..465f && ar >= 1.90f) -> MatchResult(
        familyDisplay = "$brandDisplay Flip",
        modelDisplay = cleanModel,
        formFactor = DeviceFormFactor.CLAMSHELL_FLIP,
        confidence = if ("flip" in combined) DeviceMatchConfidence.BRAND_FAMILY else DeviceMatchConfidence.GEOMETRY_INFERRED,
        recommendedMinWidthDp = 460,
        notes = "Detected clamshell flip geometry / hinge signal.",
      )

      hingePresent || "fold" in combined -> MatchResult(
        familyDisplay = "$brandDisplay Foldable",
        modelDisplay = cleanModel,
        formFactor = DeviceFormFactor.BOOK_FOLDABLE,
        confidence = if ("fold" in combined) DeviceMatchConfidence.BRAND_FAMILY else DeviceMatchConfidence.GEOMETRY_INFERRED,
        recommendedMinWidthDp = 540,
        notes = "Detected hinge sensor or foldable signature on $brandDisplay hardware.",
      )

      "tablet" in combined || "pad" in combined || sw >= 580f -> MatchResult(
        familyDisplay = "$brandDisplay Tablet",
        modelDisplay = cleanModel,
        formFactor = DeviceFormFactor.TABLET,
        confidence = if ("tablet" in combined || "pad" in combined) {
          DeviceMatchConfidence.BRAND_FAMILY
        } else {
          DeviceMatchConfidence.GEOMETRY_INFERRED
        },
        recommendedMinWidthDp = 580,
        notes = "Detected large-screen tablet display without hinge.",
      )

      sw >= 480f -> MatchResult(
        familyDisplay = "$brandDisplay Large Display",
        modelDisplay = cleanModel,
        formFactor = DeviceFormFactor.BOOK_FOLDABLE,
        confidence = DeviceMatchConfidence.GEOMETRY_INFERRED,
        recommendedMinWidthDp = 500,
        notes = "Wide display geometry (${sw.toInt()} dp) without registered hinge signature.",
      )

      else -> MatchResult(
        familyDisplay = "$brandDisplay Smartphone",
        modelDisplay = cleanModel,
        formFactor = DeviceFormFactor.STANDARD_PHONE,
        confidence = DeviceMatchConfidence.GEOMETRY_INFERRED,
        recommendedMinWidthDp = 540,
        notes = "Standard phone screen detected; switch Activation to Always On or override form factor if foldable.",
      )
    }
  }

  private fun formatModelWithCode(friendlyName: String, modelRaw: String): String {
    if (modelRaw.isBlank()) return friendlyName
    return if (friendlyName.lowercase(Locale.US) in modelRaw.lowercase(Locale.US)) {
      modelRaw
    } else {
      "$friendlyName ($modelRaw)"
    }
  }
}
