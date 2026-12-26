package com.zreach.app.service

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.zreach.app.data.ThemeBitmapCache
import com.zreach.app.model.CursorStyle
import com.zreach.app.model.ZReachConfig
import kotlin.math.max

/**
 * Hardware-accelerated floating pointer view with ripple click pulse, optional glow aura,
 * drag-lock/scroll mode cues, 7 cursor geometries, and custom circular image medallion support.
 */
class CursorView(context: Context) : View(context) {
  private var density = context.resources.displayMetrics.density.coerceAtLeast(1f)

  private var config: ZReachConfig = ZReachConfig()
  private var dragLockActive: Boolean = false
  private var scrollModeActive: Boolean = false
  private var idleDimmed: Boolean = false
  private var delegateAlphaToWindow: Boolean = false

  private var rippleProgress: Float = 0f
  private var rippleAnimator: ValueAnimator? = null
  private var alphaAnimator: ValueAnimator? = null
  private var targetAlphaValue: Float = 0.96f

  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
  }
  private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeJoin = Paint.Join.ROUND
    strokeCap = Paint.Cap.ROUND
  }
  private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeJoin = Paint.Join.ROUND
    strokeCap = Paint.Cap.ROUND
  }
  private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
  }
  private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
    style = Paint.Style.FILL
  }
  private val arrowPath = Path()
  private val shaderMatrix = Matrix()
  private var cachedImageKey: String? = null
  private var cachedImageShader: BitmapShader? = null

  val hotspotOffsetPx: Float
    get() = windowCanvasSizePx * 0.5f

  val windowCanvasSizePx: Int
    get() = ((config.cursorSizeDp * 2.5f) * density).toInt().coerceAtLeast(96)

  fun updateDensity(newDensity: Float) {
    density = newDensity.coerceAtLeast(1f)
    cachedImageKey = null
  }

  fun setDelegateAlphaToWindow(delegate: Boolean) {
    if (delegateAlphaToWindow != delegate) {
      delegateAlphaToWindow = delegate
      updateAlpha(animate = false)
    }
  }

  fun desiredOpacityAlpha(): Float {
    return when {
      idleDimmed && config.hideCursorWhenIdle -> 0f
      idleDimmed -> (config.cursorOpacity * 0.35f).coerceIn(0.08f, 1f)
      else -> config.cursorOpacity.coerceIn(0.20f, 1f)
    }
  }

  fun applyConfig(newConfig: ZReachConfig) {
    config = newConfig
    fillPaint.color = newConfig.cursorColorArgb.toInt()
    outlinePaint.color = newConfig.cursorOutlineColorArgb.toInt()
    cachedImageKey = null
    updateAlpha(animate = false)
    requestLayout()
    invalidate()
    postInvalidateOnAnimation()
  }

  fun setModes(dragLock: Boolean, scrollMode: Boolean, isIdle: Boolean) {
    val idleChanged = idleDimmed != isIdle
    val changed = dragLockActive != dragLock || scrollModeActive != scrollMode || idleChanged
    dragLockActive = dragLock
    scrollModeActive = scrollMode
    idleDimmed = isIdle
    updateAlpha(animate = idleChanged)
    if (changed) {
      invalidate()
    }
  }

  fun cancelAnimations() {
    animate().cancel()
    alphaAnimator?.cancel()
    scaleX = 1f
    scaleY = 1f
    updateAlpha(animate = false)
  }

  fun playEnterAnimation() {
    animate().cancel()
    alphaAnimator?.cancel()
    scaleX = 0.65f
    scaleY = 0.65f
    if (!delegateAlphaToWindow) {
      alpha = 0f
    }
    val destAlpha = if (delegateAlphaToWindow) 1f else desiredOpacityAlpha()
    targetAlphaValue = destAlpha
    animate()
      .scaleX(1f)
      .scaleY(1f)
      .alpha(destAlpha)
      .setDuration(200L)
      .setInterpolator(android.view.animation.OvershootInterpolator(1.1f))
      .start()
  }

  fun playExitAnimation(onFinished: () -> Unit) {
    animate().cancel()
    alphaAnimator?.cancel()
    animate()
      .scaleX(0.68f)
      .scaleY(0.68f)
      .alpha(0f)
      .setDuration(125L)
      .setInterpolator(android.view.animation.AccelerateInterpolator())
      .withEndAction {
        scaleX = 1f
        scaleY = 1f
        onFinished()
      }
      .start()
  }

  private fun updateAlpha(animate: Boolean) {
    val targetAlpha = if (delegateAlphaToWindow) 1f else desiredOpacityAlpha()
    targetAlphaValue = targetAlpha
    if (!animate || delegateAlphaToWindow) {
      alphaAnimator?.cancel()
      if (alpha != targetAlpha) {
        alpha = targetAlpha
      }
      return
    }
    if (kotlin.math.abs(alpha - targetAlpha) < 0.01f) return
    alphaAnimator?.cancel()
    alphaAnimator = ValueAnimator.ofFloat(alpha, targetAlpha).apply {
      duration = if (idleDimmed) 240L else 120L
      interpolator = DecelerateInterpolator()
      addUpdateListener { anim ->
        alpha = anim.animatedValue as Float
      }
      start()
    }
  }

  fun triggerPulse() {
    rippleAnimator?.cancel()
    rippleProgress = 0.01f
    rippleAnimator = ValueAnimator.ofFloat(0.01f, 1f).apply {
      duration = 320L
      interpolator = DecelerateInterpolator()
      addUpdateListener { anim ->
        rippleProgress = anim.animatedValue as Float
        invalidate()
      }
      start()
    }
  }

  override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
    val size = windowCanvasSizePx
    setMeasuredDimension(
      resolveSize(size, widthMeasureSpec),
      resolveSize(size, heightMeasureSpec),
    )
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val cx = width * 0.5f
    val cy = height * 0.5f
    val sizePx = config.cursorSizeDp * density

    val accent = config.cursorColorArgb.toInt()
    val outline = config.cursorOutlineColorArgb.toInt()

    // Click ripple pulse + subtle secondary echo ring
    if (rippleProgress > 0f && rippleProgress < 1f) {
      val radius = sizePx * (0.35f + rippleProgress * 0.90f)
      haloPaint.color = accent
      haloPaint.alpha = ((1f - rippleProgress) * 215).toInt().coerceIn(0, 255)
      haloPaint.strokeWidth = 2.4f * density
      canvas.drawCircle(cx, cy, radius, haloPaint)

      if (rippleProgress > 0.18f) {
        val echoP = ((rippleProgress - 0.18f) / 0.82f).coerceIn(0f, 1f)
        val echoR = sizePx * (0.28f + echoP * 0.62f)
        haloPaint.alpha = ((1f - echoP) * 125).toInt().coerceIn(0, 255)
        haloPaint.strokeWidth = 1.5f * density
        canvas.drawCircle(cx, cy, echoR, haloPaint)
      }
    }

    // Drag-lock or Scroll active indicator halo + directional/lock glyph cues
    if (dragLockActive || scrollModeActive) {
      val modeColor = if (dragLockActive) Color.parseColor("#FF7A8A") else Color.parseColor("#5CE8B2")
      haloPaint.color = modeColor
      haloPaint.alpha = 220
      haloPaint.strokeWidth = 2.4f * density
      val haloRadius = sizePx * 0.56f
      canvas.drawCircle(cx, cy, haloRadius, haloPaint)

      if (scrollModeActive) {
        val chevronW = 4.2f * density
        val chevronH = 3.2f * density
        val topTipY = cy - haloRadius - 5.5f * density
        val botTipY = cy + haloRadius + 5.5f * density
        haloPaint.strokeWidth = 2.1f * density
        // Top up-chevron
        canvas.drawLine(cx - chevronW, topTipY + chevronH, cx, topTipY, haloPaint)
        canvas.drawLine(cx, topTipY, cx + chevronW, topTipY + chevronH, haloPaint)
        // Bottom down-chevron
        canvas.drawLine(cx - chevronW, botTipY - chevronH, cx, botTipY, haloPaint)
        canvas.drawLine(cx, botTipY, cx + chevronW, botTipY - chevronH, haloPaint)
      } else if (dragLockActive) {
        // Coral drag-anchor indicator badge at top-right of halo
        val badgeX = cx + haloRadius * 0.72f
        val badgeY = cy - haloRadius * 0.72f
        fillPaint.color = modeColor
        canvas.drawCircle(badgeX, badgeY, 3.6f * density, fillPaint)
      }
    }

    fillPaint.color = accent
    outlinePaint.color = outline
    outlinePaint.strokeWidth = (sizePx * 0.085f).coerceIn(1.8f * density, 3.5f * density)
    glowPaint.color = accent

    when (config.cursorStyle) {
      CursorStyle.POINTER_ARROW -> {
        val h = sizePx * 0.92f
        val w = sizePx * 0.66f
        arrowPath.reset()
        arrowPath.moveTo(cx, cy)
        arrowPath.lineTo(cx, cy + h)
        arrowPath.lineTo(cx + w * 0.36f, cy + h * 0.74f)
        arrowPath.lineTo(cx + w * 0.62f, cy + h * 1.06f)
        arrowPath.lineTo(cx + w * 0.80f, cy + h * 0.96f)
        arrowPath.lineTo(cx + w * 0.54f, cy + h * 0.65f)
        arrowPath.lineTo(cx + w, cy + h * 0.62f)
        arrowPath.close()

        if (config.cursorGlowEnabled) {
          glowPaint.alpha = 72
          glowPaint.strokeWidth = outlinePaint.strokeWidth + 4.5f * density
          canvas.drawPath(arrowPath, glowPaint)
        }
        canvas.drawPath(arrowPath, fillPaint)
        canvas.drawPath(arrowPath, outlinePaint)
      }

      CursorStyle.LUMINOUS_DART -> {
        val h = sizePx * 0.94f
        val w = sizePx * 0.72f
        arrowPath.reset()
        arrowPath.moveTo(cx, cy)
        arrowPath.lineTo(cx + w * 0.22f, cy + h)
        arrowPath.lineTo(cx + w * 0.44f, cy + h * 0.66f)
        arrowPath.lineTo(cx + w, cy + h * 0.50f)
        arrowPath.close()

        if (config.cursorGlowEnabled) {
          glowPaint.alpha = 88
          glowPaint.strokeWidth = outlinePaint.strokeWidth + 5.2f * density
          canvas.drawPath(arrowPath, glowPaint)
        }
        canvas.drawPath(arrowPath, fillPaint)
        canvas.drawPath(arrowPath, outlinePaint)

        // Subtle inner facet ridge line for refined specular separation
        haloPaint.color = Color.WHITE
        haloPaint.alpha = 155
        haloPaint.strokeWidth = 1.25f * density
        canvas.drawLine(cx + 1.5f * density, cy + 2f * density, cx + w * 0.42f, cy + h * 0.60f, haloPaint)
      }

      CursorStyle.PRECISION_RING -> {
        val r = sizePx * 0.40f
        if (config.cursorGlowEnabled) {
          glowPaint.alpha = 82
          glowPaint.strokeWidth = 6.2f * density
          canvas.drawCircle(cx, cy, r, glowPaint)
        }
        haloPaint.color = outline
        haloPaint.alpha = 230
        haloPaint.strokeWidth = outlinePaint.strokeWidth + 2f * density
        canvas.drawCircle(cx, cy, r, haloPaint)

        haloPaint.color = accent
        haloPaint.alpha = 255
        haloPaint.strokeWidth = 2.4f * density
        canvas.drawCircle(cx, cy, r, haloPaint)

        canvas.drawCircle(cx, cy, sizePx * 0.12f, fillPaint)
      }

      CursorStyle.TARGET_RETICLE -> {
        val outerR = sizePx * 0.44f
        val innerR = sizePx * 0.21f
        val tickOuter = sizePx * 0.55f
        val tickInner = sizePx * 0.34f
        if (config.cursorGlowEnabled) {
          glowPaint.alpha = 74
          glowPaint.strokeWidth = 5.4f * density
          canvas.drawCircle(cx, cy, outerR, glowPaint)
        }
        outlinePaint.strokeWidth = 3.0f * density
        canvas.drawCircle(cx, cy, outerR, outlinePaint)
        canvas.drawLine(cx - tickOuter, cy, cx - tickInner, cy, outlinePaint)
        canvas.drawLine(cx + tickInner, cy, cx + tickOuter, cy, outlinePaint)
        canvas.drawLine(cx, cy - tickOuter, cx, cy - tickInner, outlinePaint)
        canvas.drawLine(cx, cy + tickInner, cx, cy + tickOuter, outlinePaint)

        haloPaint.color = accent
        haloPaint.alpha = 255
        haloPaint.strokeWidth = 1.9f * density
        canvas.drawCircle(cx, cy, outerR, haloPaint)
        canvas.drawCircle(cx, cy, innerR, haloPaint)
        canvas.drawLine(cx - tickOuter, cy, cx - tickInner, cy, haloPaint)
        canvas.drawLine(cx + tickInner, cy, cx + tickOuter, cy, haloPaint)
        canvas.drawLine(cx, cy - tickOuter, cx, cy - tickInner, haloPaint)
        canvas.drawLine(cx, cy + tickInner, cx, cy + tickOuter, haloPaint)
        canvas.drawCircle(cx, cy, sizePx * 0.08f, fillPaint)
      }

      CursorStyle.CROSSHAIR -> {
        val r = sizePx * 0.44f
        val gap = sizePx * 0.14f
        if (config.cursorGlowEnabled) {
          glowPaint.alpha = 76
          glowPaint.strokeWidth = 5.6f * density
          canvas.drawLine(cx - r, cy, cx - gap, cy, glowPaint)
          canvas.drawLine(cx + gap, cy, cx + r, cy, glowPaint)
          canvas.drawLine(cx, cy - r, cx, cy - gap, glowPaint)
          canvas.drawLine(cx, cy + gap, cx, cy + r, glowPaint)
        }
        outlinePaint.strokeWidth = 3.6f * density
        canvas.drawLine(cx - r, cy, cx - gap, cy, outlinePaint)
        canvas.drawLine(cx + gap, cy, cx + r, cy, outlinePaint)
        canvas.drawLine(cx, cy - r, cx, cy - gap, outlinePaint)
        canvas.drawLine(cx, cy + gap, cx, cy + r, outlinePaint)

        haloPaint.color = accent
        haloPaint.alpha = 255
        haloPaint.strokeWidth = 2.0f * density
        canvas.drawLine(cx - r, cy, cx - gap, cy, haloPaint)
        canvas.drawLine(cx + gap, cy, cx + r, cy, haloPaint)
        canvas.drawLine(cx, cy - r, cx, cy - gap, haloPaint)
        canvas.drawLine(cx, cy + gap, cx, cy + r, haloPaint)
        canvas.drawCircle(cx, cy, 2.2f * density, fillPaint)
      }

      CursorStyle.MINIMAL_DOT -> {
        val r = sizePx * 0.25f
        if (config.cursorGlowEnabled) {
          glowPaint.alpha = 88
          glowPaint.strokeWidth = 5.4f * density
          canvas.drawCircle(cx, cy, r, glowPaint)
        }
        canvas.drawCircle(cx, cy, r, fillPaint)
        canvas.drawCircle(cx, cy, r, outlinePaint)
      }

      CursorStyle.IMAGE_MEDALLION -> {
        val r = sizePx * 0.43f
        if (config.cursorGlowEnabled) {
          glowPaint.alpha = 90
          glowPaint.strokeWidth = 6f * density
          canvas.drawCircle(cx, cy, r, glowPaint)
        }
        val bmp: Bitmap? = ThemeBitmapCache.getBitmap(config.cursorImagePath)
        if (bmp != null) {
          ensureImageShader(bmp, cx, cy, r)
          imagePaint.shader = cachedImageShader
          imagePaint.alpha = 255
          canvas.drawCircle(cx, cy, r, imagePaint)
        } else {
          canvas.drawCircle(cx, cy, r, fillPaint)
          haloPaint.color = Color.WHITE
          haloPaint.alpha = 140
          haloPaint.strokeWidth = 1.6f * density
          canvas.drawCircle(cx, cy, r * 0.52f, haloPaint)
        }
        haloPaint.color = outline
        haloPaint.alpha = 235
        haloPaint.strokeWidth = outlinePaint.strokeWidth + 1.8f * density
        canvas.drawCircle(cx, cy, r, haloPaint)

        haloPaint.color = accent
        haloPaint.alpha = 255
        haloPaint.strokeWidth = 2.0f * density
        canvas.drawCircle(cx, cy, r, haloPaint)

        // Pinpoint center hotspot dot so aiming over small UI elements stays crisp
        fillPaint.color = Color.WHITE
        canvas.drawCircle(cx, cy, 2.3f * density, fillPaint)
      }
    }
  }

  private fun ensureImageShader(bitmap: Bitmap, cx: Float, cy: Float, radius: Float) {
    val key = "${config.cursorImagePath}|$cx|$cy|$radius|${bitmap.width}x${bitmap.height}"
    if (cachedImageKey == key && cachedImageShader != null) return
    val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    val diameter = radius * 2f
    val scale = max(diameter / bitmap.width.toFloat(), diameter / bitmap.height.toFloat())
    shaderMatrix.reset()
    shaderMatrix.setTranslate(-bitmap.width * 0.5f, -bitmap.height * 0.5f)
    shaderMatrix.postScale(scale, scale)
    shaderMatrix.postTranslate(cx, cy)
    shader.setLocalMatrix(shaderMatrix)
    cachedImageShader = shader
    cachedImageKey = key
  }
}
