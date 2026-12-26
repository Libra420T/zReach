package com.zreach.app.service

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.zreach.app.model.CursorStyle
import com.zreach.app.model.ZReachConfig

/**
 * Hardware-accelerated floating pointer view with ripple click pulse, drag-lock halo,
 * and 4 selectable cursor geometries.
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

  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
  }
  private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeJoin = Paint.Join.ROUND
    strokeCap = Paint.Cap.ROUND
  }
  private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
  }
  private val arrowPath = Path()

  val hotspotOffsetPx: Float
    get() = windowCanvasSizePx * 0.5f

  val windowCanvasSizePx: Int
    get() = ((config.cursorSizeDp * 2.4f) * density).toInt().coerceAtLeast(96)

  fun updateDensity(newDensity: Float) {
    density = newDensity.coerceAtLeast(1f)
  }

  fun setDelegateAlphaToWindow(delegate: Boolean) {
    if (delegateAlphaToWindow != delegate) {
      delegateAlphaToWindow = delegate
      updateAlpha()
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
    updateAlpha()
    requestLayout()
    invalidate()
    postInvalidateOnAnimation()
  }

  fun setModes(dragLock: Boolean, scrollMode: Boolean, isIdle: Boolean) {
    val changed = dragLockActive != dragLock || scrollModeActive != scrollMode || idleDimmed != isIdle
    dragLockActive = dragLock
    scrollModeActive = scrollMode
    idleDimmed = isIdle
    updateAlpha()
    if (changed) {
      invalidate()
    }
  }

  private fun updateAlpha() {
    val targetAlpha = if (delegateAlphaToWindow) 1f else desiredOpacityAlpha()
    if (alpha != targetAlpha) {
      alpha = targetAlpha
    }
  }

  fun triggerPulse() {
    rippleAnimator?.cancel()
    rippleProgress = 0.01f
    rippleAnimator = ValueAnimator.ofFloat(0.01f, 1f).apply {
      duration = 280L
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

    // Click ripple pulse
    if (rippleProgress > 0f && rippleProgress < 1f) {
      val radius = sizePx * (0.35f + rippleProgress * 0.85f)
      haloPaint.color = accent
      haloPaint.alpha = ((1f - rippleProgress) * 210).toInt().coerceIn(0, 255)
      haloPaint.strokeWidth = 2.4f * density
      canvas.drawCircle(cx, cy, radius, haloPaint)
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

        canvas.drawPath(arrowPath, fillPaint)
        canvas.drawPath(arrowPath, outlinePaint)
      }

      CursorStyle.PRECISION_RING -> {
        val r = sizePx * 0.40f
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

      CursorStyle.CROSSHAIR -> {
        val r = sizePx * 0.44f
        val gap = sizePx * 0.14f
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
        canvas.drawCircle(cx, cy, r, fillPaint)
        canvas.drawCircle(cx, cy, r, outlinePaint)
      }
    }
  }
}
