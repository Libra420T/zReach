package com.zreach.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.LruCache
import com.zreach.app.model.ZReachConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class ExtractedImagePalette(
  val padFillArgb: Long,
  val padSecondaryArgb: Long,
  val accentArgb: Long,
  val cursorOutlineArgb: Long,
)

data class ImportedImageResult(
  val filePath: String,
  val palette: ExtractedImagePalette,
)

object ThemeBitmapCache {
  private val lock = Any()
  private val cache = LruCache<String, Bitmap>(12)

  fun getBitmap(path: String?): Bitmap? {
    if (path.isNullOrBlank()) return null
    val file = File(path)
    if (!file.exists() || !file.isFile) return null
    val key = "${file.absolutePath}#${file.lastModified()}"
    synchronized(lock) {
      cache.get(key)?.takeIf { !it.isRecycled }?.let { return it }
    }
    val decoded = runCatching {
      BitmapFactory.decodeFile(
        file.absolutePath,
        BitmapFactory.Options().apply {
          inPreferredConfig = Bitmap.Config.ARGB_8888
        },
      )
    }.getOrNull() ?: return null
    synchronized(lock) {
      cache.put(key, decoded)
    }
    return decoded
  }
}

object ThemeImageStorage {
  private const val DIR_NAME = "theme_images"
  private const val MAX_DECODED_DIM = 512

  suspend fun importImageFromUri(
    context: Context,
    uri: Uri,
    rolePrefix: String,
  ): Result<ImportedImageResult> = withContext(Dispatchers.IO) {
    runCatching {
      val appCtx = context.applicationContext
      val source = ImageDecoder.createSource(appCtx.contentResolver, uri)
      val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val w = info.size.width.coerceAtLeast(1)
        val h = info.size.height.coerceAtLeast(1)
        val minSide = min(w, h).coerceAtLeast(1)
        val scale = if (minSide > MAX_DECODED_DIM) MAX_DECODED_DIM.toFloat() / minSide.toFloat() else 1f
        val targetW = (w * scale).roundToInt().coerceAtLeast(1)
        val targetH = (h * scale).roundToInt().coerceAtLeast(1)
        decoder.setTargetSize(targetW, targetH)
      }

      val square = centerCropSquare(decoded, MAX_DECODED_DIM)
      if (square !== decoded) {
        decoded.recycle()
      }

      val dir = File(appCtx.filesDir, DIR_NAME).apply { mkdirs() }
      val destFile = File(dir, "${rolePrefix}_${UUID.randomUUID()}.png")
      FileOutputStream(destFile).use { out ->
        square.compress(Bitmap.CompressFormat.PNG, 95, out)
      }

      val palette = extractPaletteFromBitmap(square)
      square.recycle()
      ImportedImageResult(
        filePath = destFile.absolutePath,
        palette = palette,
      )
    }
  }

  fun extractPaletteFromFile(path: String?): ExtractedImagePalette? {
    val bmp = ThemeBitmapCache.getBitmap(path) ?: return null
    return extractPaletteFromBitmap(bmp)
  }

  fun extractPaletteFromBitmap(bitmap: Bitmap): ExtractedImagePalette {
    val sample = Bitmap.createScaledBitmap(bitmap, 48, 48, true)
    val pixels = IntArray(48 * 48)
    sample.getPixels(pixels, 0, 48, 0, 0, 48, 48)
    if (sample !== bitmap) {
      sample.recycle()
    }
    return extractPaletteFromPixels(pixels)
  }

  fun extractPaletteFromPixels(pixels: IntArray): ExtractedImagePalette {
    var sumR = 0L
    var sumG = 0L
    var sumB = 0L
    var count = 0

    var bestAccentColor = 0xFF56C2FF.toInt()
    var bestScore = -1f
    val hsv = FloatArray(3)

    for (argb in pixels) {
      val a = (argb ushr 24) and 0xFF
      if (a < 120) continue
      val r = (argb ushr 16) and 0xFF
      val g = (argb ushr 8) and 0xFF
      val b = argb and 0xFF
      sumR += r
      sumG += g
      sumB += b
      count++

      rgbToHsv(r, g, b, hsv)
      val sat = hsv[1]
      val valLum = hsv[2]
      val vibranceScore = sat * 1.4f + (1f - abs(valLum - 0.72f)) * 0.55f
      if (valLum > 0.22f && vibranceScore > bestScore) {
        bestScore = vibranceScore
        bestAccentColor = argb
      }
    }

    if (count == 0) {
      return ExtractedImagePalette(
        padFillArgb = 0xFF131D29L,
        padSecondaryArgb = 0xFF1F3859L,
        accentArgb = 0xFF56C2FFL,
        cursorOutlineArgb = 0xFF0A0F14L,
      )
    }

    val avgR = (sumR / count).toInt()
    val avgG = (sumG / count).toInt()
    val avgB = (sumB / count).toInt()

    // Base fill: moody rich tone derived from photo average hue
    val fillHsv = FloatArray(3)
    rgbToHsv(avgR, avgG, avgB, fillHsv)
    fillHsv[1] = (fillHsv[1] * 0.85f).coerceIn(0.14f, 0.72f)
    fillHsv[2] = fillHsv[2].coerceIn(0.12f, 0.28f)
    val baseFillInt = hsvToArgb(fillHsv)

    // Secondary gradient stop: slightly shifted luminosity & warmth for depth
    val secHsv = floatArrayOf(
      (fillHsv[0] + 18f) % 360f,
      (fillHsv[1] * 0.95f).coerceIn(0.18f, 0.78f),
      (fillHsv[2] + 0.16f).coerceIn(0.24f, 0.46f),
    )
    val secondaryInt = hsvToArgb(secHsv)

    // Accent: boost vividness & lightness so ring + cursor always read crisply over the image
    val accHsv = FloatArray(3)
    rgbToHsv(
      (bestAccentColor ushr 16) and 0xFF,
      (bestAccentColor ushr 8) and 0xFF,
      bestAccentColor and 0xFF,
      accHsv,
    )
    if (bestScore < 0.35f) {
      accHsv[0] = (fillHsv[0] + 165f) % 360f
    }
    accHsv[1] = accHsv[1].coerceIn(0.45f, 0.92f)
    accHsv[2] = accHsv[2].coerceIn(0.76f, 0.98f)
    val accentInt = hsvToArgb(accHsv)

    return ExtractedImagePalette(
      padFillArgb = (baseFillInt.toLong() and 0x00FFFFFFL) or 0xFF000000L,
      padSecondaryArgb = (secondaryInt.toLong() and 0x00FFFFFFL) or 0xFF000000L,
      accentArgb = (accentInt.toLong() and 0x00FFFFFFL) or 0xFF000000L,
      cursorOutlineArgb = 0xFF0A0F14L,
    )
  }

  fun cleanupUnreferencedImages(context: Context, config: ZReachConfig) {
    val dir = File(context.applicationContext.filesDir, DIR_NAME)
    if (!dir.exists() || !dir.isDirectory) return
    val referenced = buildSet {
      config.padImagePath?.let(::add)
      config.cursorImagePath?.let(::add)
      config.customThemes.forEach { theme ->
        theme.padImagePath?.let(::add)
        theme.cursorImagePath?.let(::add)
      }
    }
    dir.listFiles()?.forEach { file ->
      if (file.isFile && file.absolutePath !in referenced) {
        runCatching { file.delete() }
      }
    }
  }

  private fun centerCropSquare(src: Bitmap, maxSide: Int): Bitmap {
    val w = src.width.coerceAtLeast(1)
    val h = src.height.coerceAtLeast(1)
    val side = min(w, h)
    val left = ((w - side) / 2).coerceAtLeast(0)
    val top = ((h - side) / 2).coerceAtLeast(0)
    val cropped = if (w != h) Bitmap.createBitmap(src, left, top, side, side) else src
    return if (cropped.width > maxSide) {
      Bitmap.createScaledBitmap(cropped, maxSide, maxSide, true).also {
        if (cropped !== src) cropped.recycle()
      }
    } else {
      cropped
    }
  }

  private fun rgbToHsv(rInt: Int, gInt: Int, bInt: Int, out: FloatArray) {
    val r = rInt / 255f
    val g = gInt / 255f
    val b = bInt / 255f
    val cMax = max(r, max(g, b))
    val cMin = min(r, min(g, b))
    val delta = cMax - cMin

    val h = when {
      delta < 1e-5f -> 0f
      cMax == r -> 60f * (((g - b) / delta) % 6f)
      cMax == g -> 60f * (((b - r) / delta) + 2f)
      else -> 60f * (((r - g) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }

    val s = if (cMax <= 1e-5f) 0f else delta / cMax
    out[0] = h
    out[1] = s
    out[2] = cMax
  }

  private fun hsvToArgb(hsv: FloatArray): Int {
    val h = ((hsv[0] % 360f) + 360f) % 360f
    val s = hsv[1].coerceIn(0f, 1f)
    val v = hsv[2].coerceIn(0f, 1f)
    val c = v * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = v - c
    val (rf, gf, bf) = when {
      h < 60f -> Triple(c, x, 0f)
      h < 120f -> Triple(x, c, 0f)
      h < 180f -> Triple(0f, c, x)
      h < 240f -> Triple(0f, x, c)
      h < 300f -> Triple(x, 0f, c)
      else -> Triple(c, 0f, x)
    }
    val r = ((rf + m) * 255f).roundToInt().coerceIn(0, 255)
    val g = ((gf + m) * 255f).roundToInt().coerceIn(0, 255)
    val b = ((bf + m) * 255f).roundToInt().coerceIn(0, 255)
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
  }
}
