package com.zreach.app.service

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import com.zreach.app.R
import com.zreach.app.data.ThemeBitmapCache
import com.zreach.app.model.EdgeSide
import com.zreach.app.model.OrbitPillStyle
import com.zreach.app.model.PadAction
import com.zreach.app.model.PadVisualStyle
import com.zreach.app.model.ZReachConfig
import com.zreach.app.model.ZReachThemes
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Circular thumb trackpad surface rendered with hardware-accelerated Canvas.
 * Supports frosted/tonal/neon/aurora/chrome/minimal styles, circular custom background images,
 * crosshair grid, rim-scroll zone ring, thumb tracking indicator, and active mode badges.
 */
@SuppressLint("ViewConstructor")
class RoundPadCanvasView(
  context: Context,
  private val onTouchPadEvent: (MotionEvent) -> Boolean,
) : View(context) {
  private var density = context.resources.displayMetrics.density.coerceAtLeast(1f)

  private var config: ZReachConfig = ZReachConfig()
  private var isTouching: Boolean = false
  private var isIdle: Boolean = false
  private var dragLockActive: Boolean = false
  private var scrollModeActive: Boolean = false
  private var repositionModeActive: Boolean = false
  private var rimScrollActive: Boolean = false
  private var thumbLocalX: Float = -1f
  private var thumbLocalY: Float = -1f

  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
    style = Paint.Style.FILL
  }
  private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
  }
  private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
  private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
  private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
  private val rimDashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    pathEffect = DashPathEffect(floatArrayOf(8f * density, 8f * density), 0f)
  }
  private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val badgeRect = RectF()
  private val sheenRect = RectF()
  private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    textSize = 11f * density
    isFakeBoldText = true
  }

  private val shaderMatrix = Matrix()
  private var cachedStyleKey: String? = null
  private var cachedFillShader: Shader? = null
  private var cachedRingShader: Shader? = null
  private var cachedImageKey: String? = null
  private var cachedImageShader: BitmapShader? = null

  private var alphaAnimator: ValueAnimator? = null
  private var liftRippleAnimator: ValueAnimator? = null
  private var liftRippleProgress: Float = 0f
  private var lastLiftX: Float = -1f
  private var lastLiftY: Float = -1f

  fun updateDensity(newDensity: Float) {
    val next = newDensity.coerceAtLeast(1f)
    if (next != density) {
      density = next
      rimDashPaint.pathEffect = DashPathEffect(floatArrayOf(8f * density, 8f * density), 0f)
      badgePaint.textSize = 11f * density
      cachedStyleKey = null
      cachedImageKey = null
    }
  }

  fun applyConfig(newConfig: ZReachConfig) {
    config = newConfig
    cachedStyleKey = null
    updateAlpha(animate = false)
    requestLayout()
    invalidate()
  }

  fun updateVisualState(
    isIdle: Boolean,
    isTouching: Boolean,
    dragLockActive: Boolean,
    scrollModeActive: Boolean,
    repositionModeActive: Boolean,
    rimScrollActive: Boolean,
    thumbLocalX: Float,
    thumbLocalY: Float,
  ) {
    val idleChanged = this.isIdle != isIdle
    val touchChanged = this.isTouching != isTouching
    val changed = idleChanged ||
      touchChanged ||
      this.dragLockActive != dragLockActive ||
      this.scrollModeActive != scrollModeActive ||
      this.repositionModeActive != repositionModeActive ||
      this.rimScrollActive != rimScrollActive ||
      (isTouching && (this.thumbLocalX != thumbLocalX || this.thumbLocalY != thumbLocalY))

    if (touchChanged) {
      if (isTouching) {
        animate().cancel()
        animate()
          .scaleX(0.975f)
          .scaleY(0.975f)
          .setDuration(75L)
          .setInterpolator(DecelerateInterpolator())
          .start()
      } else {
        lastLiftX = if (thumbLocalX >= 0f) thumbLocalX else this.thumbLocalX
        lastLiftY = if (thumbLocalY >= 0f) thumbLocalY else this.thumbLocalY
        triggerLiftRipple()
        animate().cancel()
        animate()
          .scaleX(1f)
          .scaleY(1f)
          .setDuration(180L)
          .setInterpolator(OvershootInterpolator(1.6f))
          .start()
      }
    }

    this.isIdle = isIdle
    this.isTouching = isTouching
    this.dragLockActive = dragLockActive
    this.scrollModeActive = scrollModeActive
    this.repositionModeActive = repositionModeActive
    this.rimScrollActive = rimScrollActive
    this.thumbLocalX = thumbLocalX
    this.thumbLocalY = thumbLocalY
    updateAlpha(animate = idleChanged || touchChanged)
    if (changed) {
      invalidate()
    }
  }

  private fun triggerLiftRipple() {
    if (lastLiftX < 0f || lastLiftY < 0f) return
    liftRippleAnimator?.cancel()
    liftRippleProgress = 0.01f
    liftRippleAnimator = ValueAnimator.ofFloat(0.01f, 1f).apply {
      duration = 230L
      interpolator = DecelerateInterpolator()
      addUpdateListener { anim ->
        liftRippleProgress = anim.animatedValue as Float
        invalidate()
      }
      start()
    }
  }

  fun cancelAnimations() {
    animate().cancel()
    alphaAnimator?.cancel()
    liftRippleAnimator?.cancel()
    liftRippleProgress = 0f
    scaleX = 1f
    scaleY = 1f
    translationX = 0f
    updateAlpha(animate = false)
  }

  private fun updateAlpha(animate: Boolean) {
    val targetAlpha = if (isIdle && !isTouching && !dragLockActive && !repositionModeActive) {
      config.padIdleOpacity
    } else {
      config.padActiveOpacity
    }.coerceIn(0.05f, 1.0f)
    if (!animate) {
      alphaAnimator?.cancel()
      if (alpha != targetAlpha) {
        alpha = targetAlpha
      }
      return
    }
    if (kotlin.math.abs(alpha - targetAlpha) < 0.01f) return
    alphaAnimator?.cancel()
    alphaAnimator = ValueAnimator.ofFloat(alpha, targetAlpha).apply {
      duration = if (isIdle && !isTouching) 260L else 115L
      interpolator = DecelerateInterpolator()
      addUpdateListener { anim ->
        alpha = anim.animatedValue as Float
      }
      start()
    }
  }

  override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
    val desired = (config.padDiameterDp * density).toInt().coerceAtLeast(64)
    setMeasuredDimension(
      resolveSize(desired, widthMeasureSpec),
      resolveSize(desired, heightMeasureSpec),
    )
  }

  @SuppressLint("ClickableViewAccessibility")
  override fun onTouchEvent(event: MotionEvent): Boolean {
    return onTouchPadEvent(event)
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val w = width.toFloat()
    val h = height.toFloat()
    if (w <= 0f || h <= 0f) return

    val cx = w * 0.5f
    val cy = h * 0.5f
    val outerRadius = (minOf(w, h) * 0.5f) - (4f * density)
    if (outerRadius <= 4f) return

    val baseFill = config.padFillColorArgb.toInt()
    val secondaryFill = config.padSecondaryColorArgb.toInt()
    val baseAccent = config.padAccentColorArgb.toInt()
    val activeAccent = when {
      repositionModeActive -> Color.parseColor("#FFC55C")
      dragLockActive -> Color.parseColor("#FF7A8A")
      scrollModeActive || rimScrollActive -> Color.parseColor("#5CE8B2")
      else -> baseAccent
    }
    val customBitmap: Bitmap? = ThemeBitmapCache.getBitmap(config.padImagePath)

    // 1. Pad interior (custom image + tint scrim, OR gradient/chrome/glass style fill)
    if (customBitmap != null) {
      ensureImageShader(customBitmap, cx, cy, outerRadius)
      fillPaint.shader = null
      fillPaint.color = baseFill
      fillPaint.alpha = 215
      canvas.drawCircle(cx, cy, outerRadius, fillPaint)

      imagePaint.shader = cachedImageShader
      imagePaint.alpha = (config.padImageOpacity.coerceIn(0.15f, 1.0f) * 255).toInt()
      canvas.drawCircle(cx, cy, outerRadius, imagePaint)

      val scrimAlpha = (config.padImageTintAlpha.coerceIn(0f, 0.80f) * 255).toInt()
      if (scrimAlpha > 0) {
        scrimPaint.color = baseFill
        scrimPaint.alpha = scrimAlpha
        canvas.drawCircle(cx, cy, outerRadius, scrimPaint)
      }
    } else {
      ensureFillShaders(w, h, cx, cy, outerRadius, baseFill, secondaryFill, activeAccent)
      fillPaint.shader = cachedFillShader
      fillPaint.color = baseFill
      fillPaint.alpha = when (config.padVisualStyle) {
        PadVisualStyle.FROSTED_RING -> if (isTouching) 224 else 196
        PadVisualStyle.SOLID_TONAL -> 244
        PadVisualStyle.NEON_GLOW -> 225
        PadVisualStyle.GRADIENT_AURORA -> if (isTouching) 240 else 222
        PadVisualStyle.ORBITAL_SHEEN -> 238
        PadVisualStyle.MINIMAL_OUTLINE -> if (isTouching) 96 else 44
      }
      canvas.drawCircle(cx, cy, outerRadius, fillPaint)
      fillPaint.shader = null
    }

    // 2. Style-specific specular inner sheen or outer luminous aura
    if (config.padVisualStyle == PadVisualStyle.NEON_GLOW || isTouching) {
      glowPaint.color = activeAccent
      glowPaint.alpha = if (config.padVisualStyle == PadVisualStyle.NEON_GLOW) 78 else 46
      glowPaint.strokeWidth = if (config.padVisualStyle == PadVisualStyle.NEON_GLOW) 8f * density else 5f * density
      canvas.drawCircle(cx, cy, outerRadius - 0.5f * density, glowPaint)
    }

    if (
      config.padVisualStyle == PadVisualStyle.FROSTED_RING ||
      config.padVisualStyle == PadVisualStyle.GRADIENT_AURORA ||
      config.padVisualStyle == PadVisualStyle.ORBITAL_SHEEN
    ) {
      sheenRect.set(
        cx - outerRadius + 3.5f * density,
        cy - outerRadius + 3.5f * density,
        cx + outerRadius - 3.5f * density,
        cy + outerRadius - 3.5f * density,
      )
      sheenPaint.color = Color.WHITE
      sheenPaint.alpha = if (config.padVisualStyle == PadVisualStyle.ORBITAL_SHEEN) 95 else 58
      sheenPaint.strokeWidth = 2.0f * density
      canvas.drawArc(sheenRect, -140f, 82f, false, sheenPaint)
    }

    // 3. Rim scroll dashed guide ring (matches 0.84f engine outer rim threshold)
    if (config.rimScrollEnabled) {
      rimDashPaint.color = activeAccent
      rimDashPaint.alpha = if (rimScrollActive) 215 else 72
      rimDashPaint.strokeWidth = if (rimScrollActive) 2.2f * density else 1.2f * density
      canvas.drawCircle(cx, cy, outerRadius * 0.84f, rimDashPaint)
    }

    // 4. Inner concentric circle & crosshair guides
    if (config.padShowCrosshair) {
      guidePaint.color = activeAccent
      guidePaint.alpha = if (customBitmap != null) 88 else 58
      guidePaint.strokeWidth = 1.15f * density
      canvas.drawCircle(cx, cy, outerRadius * 0.42f, guidePaint)

      val crossLen = outerRadius * 0.24f
      canvas.drawLine(cx - crossLen, cy, cx + crossLen, cy, guidePaint)
      canvas.drawLine(cx, cy - crossLen, cx, cy + crossLen, guidePaint)
    }

    // 5. Crisp circular border (metallic sweep gradient when ORBITAL_SHEEN with default state)
    val inSpecialMode = repositionModeActive || dragLockActive || scrollModeActive
    ringPaint.shader = if (config.padVisualStyle == PadVisualStyle.ORBITAL_SHEEN && !inSpecialMode) {
      ensureFillShaders(w, h, cx, cy, outerRadius, baseFill, secondaryFill, activeAccent)
      cachedRingShader
    } else {
      null
    }
    ringPaint.color = activeAccent
    ringPaint.alpha = when {
      inSpecialMode -> 248
      isTouching -> 240
      config.padVisualStyle == PadVisualStyle.MINIMAL_OUTLINE -> 200
      config.padVisualStyle == PadVisualStyle.ORBITAL_SHEEN -> 230
      else -> 185
    }
    ringPaint.strokeWidth = when (config.padVisualStyle) {
      PadVisualStyle.SOLID_TONAL -> 2.8f * density
      PadVisualStyle.NEON_GLOW -> 2.6f * density
      PadVisualStyle.ORBITAL_SHEEN -> 3.0f * density
      else -> 2.1f * density
    }
    canvas.drawCircle(cx, cy, outerRadius, ringPaint)
    ringPaint.shader = null

    // 6. Live thumb contact dot & release ripple inside pad
    if (isTouching && thumbLocalX >= 0f && thumbLocalY >= 0f) {
      thumbPaint.color = activeAccent
      thumbPaint.alpha = 78
      canvas.drawCircle(thumbLocalX, thumbLocalY, 18f * density, thumbPaint)
      thumbPaint.alpha = 230
      canvas.drawCircle(thumbLocalX, thumbLocalY, 6f * density, thumbPaint)
    } else if (liftRippleProgress > 0f && liftRippleProgress < 1f && lastLiftX >= 0f && lastLiftY >= 0f) {
      glowPaint.color = activeAccent
      glowPaint.alpha = ((1f - liftRippleProgress) * 145).toInt().coerceIn(0, 255)
      glowPaint.strokeWidth = 2.0f * density
      canvas.drawCircle(lastLiftX, lastLiftY, (8f + liftRippleProgress * 24f) * density, glowPaint)
    }

    // 7. Mode pill caption inside top of pad when special mode active
    val modeLabel = when {
      repositionModeActive -> "DRAG PAD"
      dragLockActive -> "DRAG LOCK"
      scrollModeActive -> "SCROLL MODE"
      rimScrollActive -> "RIM SCROLL"
      else -> null
    }
    if (modeLabel != null) {
      val textY = cy - outerRadius * 0.56f
      val halfTextW = (badgePaint.measureText(modeLabel) * 0.5f) + (8f * density)
      badgeRect.set(cx - halfTextW, textY - 11f * density, cx + halfTextW, textY + 4.5f * density)
      badgeBgPaint.color = Color.argb(188, Color.red(baseFill), Color.green(baseFill), Color.blue(baseFill))
      canvas.drawRoundRect(badgeRect, 99f * density, 99f * density, badgeBgPaint)
      badgePaint.color = activeAccent
      canvas.drawText(modeLabel, cx, textY, badgePaint)
    }
  }

  private fun ensureImageShader(bitmap: Bitmap, cx: Float, cy: Float, outerRadius: Float) {
    val pathKey = "${config.padImagePath}|${config.padImageZoom}|$cx|$cy|$outerRadius|${bitmap.width}x${bitmap.height}"
    if (cachedImageKey == pathKey && cachedImageShader != null) return
    val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    val diameter = outerRadius * 2f
    val zoom = config.padImageZoom.coerceIn(1.0f, 2.5f)
    val baseScale = max(diameter / bitmap.width.toFloat(), diameter / bitmap.height.toFloat()) * zoom
    shaderMatrix.reset()
    shaderMatrix.setTranslate(-bitmap.width * 0.5f, -bitmap.height * 0.5f)
    shaderMatrix.postScale(baseScale, baseScale)
    shaderMatrix.postTranslate(cx, cy)
    shader.setLocalMatrix(shaderMatrix)
    cachedImageShader = shader
    cachedImageKey = pathKey
  }

  private fun ensureFillShaders(
    w: Float,
    h: Float,
    cx: Float,
    cy: Float,
    outerRadius: Float,
    fill: Int,
    secondary: Int,
    accent: Int,
  ) {
    val key = "${config.padVisualStyle}|$w|$h|$fill|$secondary|$accent"
    if (cachedStyleKey == key && cachedFillShader != null) return
    cachedStyleKey = key
    cachedFillShader = when (config.padVisualStyle) {
      PadVisualStyle.FROSTED_RING -> LinearGradient(
        cx,
        cy - outerRadius,
        cx,
        cy + outerRadius,
        intArrayOf(blendColors(fill, Color.WHITE, 0.08f), fill, secondary),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP,
      )
      PadVisualStyle.NEON_GLOW -> LinearGradient(
        cx - outerRadius * 0.7f,
        cy - outerRadius * 0.7f,
        cx + outerRadius * 0.7f,
        cy + outerRadius * 0.7f,
        intArrayOf(fill, blendColors(secondary, accent, 0.14f)),
        null,
        Shader.TileMode.CLAMP,
      )
      PadVisualStyle.GRADIENT_AURORA -> LinearGradient(
        cx - outerRadius * 0.8f,
        cy - outerRadius * 0.8f,
        cx + outerRadius * 0.85f,
        cy + outerRadius * 0.85f,
        intArrayOf(fill, secondary, blendColors(secondary, accent, 0.28f)),
        floatArrayOf(0f, 0.58f, 1f),
        Shader.TileMode.CLAMP,
      )
      PadVisualStyle.ORBITAL_SHEEN -> LinearGradient(
        cx,
        cy - outerRadius,
        cx,
        cy + outerRadius,
        intArrayOf(blendColors(secondary, Color.WHITE, 0.14f), fill, secondary),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP,
      )
      PadVisualStyle.SOLID_TONAL,
      PadVisualStyle.MINIMAL_OUTLINE,
      -> null
    }
    cachedRingShader = if (config.padVisualStyle == PadVisualStyle.ORBITAL_SHEEN) {
      SweepGradient(
        cx,
        cy,
        intArrayOf(
          accent,
          blendColors(accent, Color.WHITE, 0.45f),
          blendColors(secondary, accent, 0.45f),
          accent,
          blendColors(accent, Color.WHITE, 0.35f),
          accent,
        ),
        floatArrayOf(0f, 0.16f, 0.38f, 0.62f, 0.82f, 1f),
      )
    } else {
      null
    }
  }

  private fun blendColors(c1: Int, c2: Int, ratio: Float): Int {
    val t = ratio.coerceIn(0f, 1f)
    val inv = 1f - t
    val r = (Color.red(c1) * inv + Color.red(c2) * t).toInt().coerceIn(0, 255)
    val g = (Color.green(c1) * inv + Color.green(c2) * t).toInt().coerceIn(0, 255)
    val b = (Color.blue(c1) * inv + Color.blue(c2) * t).toInt().coerceIn(0, 255)
    return Color.argb(255, r, g, b)
  }
}

/**
 * Wraps the circular pad canvas plus optional compact orbiting pill action buttons around its arc.
 */
@SuppressLint("ViewConstructor")
class ThumbPadContainerView(
  context: Context,
  onTouchPadEvent: (MotionEvent) -> Boolean,
  private val onOrbitAction: (PadAction) -> Unit,
) : FrameLayout(context) {
  private var density = context.resources.displayMetrics.density.coerceAtLeast(1f)
  val padCanvas = RoundPadCanvasView(context, onTouchPadEvent)

  private data class OrbitButtonSlot(
    val button: ImageView,
    val bgDrawable: android.graphics.drawable.GradientDrawable,
    val actionProvider: () -> PadAction,
  )

  private val orbitButtons = mutableListOf<OrbitButtonSlot>()
  private var currentConfig = ZReachConfig()
  private var scrollModeActive = false
  private var dragLockActive = false
  private var repositionModeActive = false

  init {
    clipChildren = false
    clipToPadding = false
    addView(padCanvas)
    repeat(3) { idx ->
      val bg = android.graphics.drawable.GradientDrawable().apply {
        shape = android.graphics.drawable.GradientDrawable.OVAL
      }
      val btn = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        setPadding((6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt())
        elevation = 4 * density
        background = bg
      }
      addView(btn)
      orbitButtons += OrbitButtonSlot(
        button = btn,
        bgDrawable = bg,
        actionProvider = {
          when (idx) {
            0 -> currentConfig.orbitTopAction
            1 -> currentConfig.orbitSideAction
            else -> currentConfig.orbitBottomAction
          }
        },
      )
      btn.setOnClickListener {
        val action = orbitButtons[idx].actionProvider()
        btn.animate().cancel()
        btn.scaleX = 0.80f
        btn.scaleY = 0.80f
        btn.animate()
          .scaleX(1f)
          .scaleY(1f)
          .setDuration(210L)
          .setInterpolator(OvershootInterpolator(2.3f))
          .start()
        onOrbitAction(action)
      }
    }
  }

  fun updateDensity(newDensity: Float) {
    density = newDensity.coerceAtLeast(1f)
    padCanvas.updateDensity(density)
  }

  fun totalWindowSizePx(config: ZReachConfig): Int {
    val padPx = (config.padDiameterDp * density).toInt()
    val extraMargin = if (config.padShowOrbitButtons) (56 * density).toInt() else (12 * density).toInt()
    return (padPx + extraMargin).coerceAtLeast(96)
  }

  fun padDiameterPx(config: ZReachConfig): Int = (config.padDiameterDp * density).toInt().coerceAtLeast(64)

  override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
    val desired = totalWindowSizePx(currentConfig)
    super.onMeasure(
      MeasureSpec.makeMeasureSpec(desired, MeasureSpec.EXACTLY),
      MeasureSpec.makeMeasureSpec(desired, MeasureSpec.EXACTLY),
    )
  }

  fun cancelAnimations() {
    padCanvas.cancelAnimations()
    orbitButtons.forEach { slot ->
      slot.button.animate().cancel()
      slot.button.scaleX = 1f
      slot.button.scaleY = 1f
      slot.button.alpha = 1f
      slot.button.translationX = 0f
    }
  }

  fun playEnterAnimation() {
    cancelAnimations()
    val targetAlpha = currentConfig.padActiveOpacity.coerceIn(0.15f, 1.0f)
    padCanvas.scaleX = 0.72f
    padCanvas.scaleY = 0.72f
    padCanvas.alpha = 0f
    padCanvas.animate()
      .scaleX(1f)
      .scaleY(1f)
      .alpha(targetAlpha)
      .setDuration(220L)
      .setInterpolator(OvershootInterpolator(1.08f))
      .start()

    var visibleIdx = 0
    orbitButtons.forEach { slot ->
      if (slot.button.visibility == View.VISIBLE) {
        slot.button.scaleX = 0.42f
        slot.button.scaleY = 0.42f
        slot.button.alpha = 0f
        slot.button.animate()
          .scaleX(1f)
          .scaleY(1f)
          .alpha(1f)
          .setStartDelay(30L + visibleIdx * 28L)
          .setDuration(200L)
          .setInterpolator(OvershootInterpolator(1.45f))
          .start()
        visibleIdx++
      }
    }
  }

  fun playExitAnimation(slideDirectionX: Float = 0f, onFinished: () -> Unit) {
    padCanvas.animate().cancel()
    padCanvas.animate()
      .scaleX(0.74f)
      .scaleY(0.74f)
      .translationX(slideDirectionX * 18f * density)
      .alpha(0f)
      .setDuration(140L)
      .setInterpolator(AccelerateInterpolator())
      .withEndAction {
        padCanvas.scaleX = 1f
        padCanvas.scaleY = 1f
        padCanvas.translationX = 0f
        onFinished()
      }
      .start()

    orbitButtons.forEach { slot ->
      if (slot.button.visibility == View.VISIBLE) {
        slot.button.animate().cancel()
        slot.button.animate()
          .scaleX(0.55f)
          .scaleY(0.55f)
          .alpha(0f)
          .setDuration(110L)
          .setInterpolator(AccelerateInterpolator())
          .start()
      }
    }
  }

  fun playSideSwapAnimation(movedToRight: Boolean) {
    val startShift = if (movedToRight) -20f * density else 20f * density
    padCanvas.animate().cancel()
    padCanvas.translationX = startShift
    padCanvas.scaleX = 0.90f
    padCanvas.scaleY = 0.90f
    padCanvas.animate()
      .translationX(0f)
      .scaleX(1f)
      .scaleY(1f)
      .setDuration(210L)
      .setInterpolator(OvershootInterpolator(1.1f))
      .start()
  }

  fun applyConfig(config: ZReachConfig, isOnRightHalf: Boolean) {
    currentConfig = config
    padCanvas.applyConfig(config)

    val containerSize = totalWindowSizePx(config)
    val padPx = padDiameterPx(config)
    padCanvas.layoutParams = LayoutParams(padPx, padPx, Gravity.CENTER)

    val btnSize = (30 * density).toInt()
    val orbitRadius = (padPx * 0.5f) + (btnSize * 0.34f)
    val cx = containerSize * 0.5f
    val cy = containerSize * 0.5f

    val anglesDeg = if (isOnRightHalf) {
      listOf(-122.0, 180.0, 122.0)
    } else {
      listOf(-58.0, 0.0, 58.0)
    }

    orbitButtons.forEachIndexed { idx, slot ->
      val action = slot.actionProvider()
      if (!config.padShowOrbitButtons || action == PadAction.NONE) {
        slot.button.visibility = View.GONE
      } else {
        slot.button.visibility = View.VISIBLE
        slot.button.setImageResource(iconResForAction(action))
        val rad = Math.toRadians(anglesDeg[idx])
        val bx = (cx + cos(rad) * orbitRadius - btnSize * 0.5f).toInt()
        val by = (cy + sin(rad) * orbitRadius - btnSize * 0.5f).toInt()
        slot.button.layoutParams = LayoutParams(btnSize, btnSize).apply {
          leftMargin = bx
          topMargin = by
        }
        slot.button.contentDescription = action.label
      }
    }
    refreshOrbitStyles()
    requestLayout()
  }

  fun updateModeStates(dragLock: Boolean, scrollMode: Boolean, repositionMode: Boolean) {
    if (dragLockActive == dragLock && scrollModeActive == scrollMode && repositionModeActive == repositionMode) {
      return
    }
    dragLockActive = dragLock
    scrollModeActive = scrollMode
    repositionModeActive = repositionMode
    refreshOrbitStyles()
  }

  private fun refreshOrbitStyles() {
    val accentColor = currentConfig.padAccentColorArgb.toInt()
    val fillColor = currentConfig.padFillColorArgb.toInt()
    val secondaryColor = currentConfig.padSecondaryColorArgb.toInt()
    val resolvedPillStyle = when (currentConfig.orbitPillStyle) {
      OrbitPillStyle.MATCH_THEME -> when (currentConfig.padVisualStyle) {
        PadVisualStyle.NEON_GLOW -> OrbitPillStyle.NEON_OUTLINE
        PadVisualStyle.SOLID_TONAL -> OrbitPillStyle.SOLID_CHIP
        else -> OrbitPillStyle.FROSTED_CAPSULE
      }
      else -> currentConfig.orbitPillStyle
    }
    val lightAccent = ZReachThemes.isLightColor((accentColor.toLong() and 0x00FFFFFFL) or 0xFF000000L)
    val lightFill = ZReachThemes.isLightColor((fillColor.toLong() and 0x00FFFFFFL) or 0xFF000000L)

    orbitButtons.forEach { slot ->
      val action = slot.actionProvider()
      if (!currentConfig.padShowOrbitButtons || action == PadAction.NONE) return@forEach
      val activeHighlight = when (action) {
        PadAction.TOGGLE_SCROLL_MODE -> if (scrollModeActive) Color.parseColor("#5CE8B2") else null
        PadAction.TOGGLE_DRAG_LOCK -> if (dragLockActive) Color.parseColor("#FF7A8A") else null
        PadAction.REPOSITION_PAD -> if (repositionModeActive) Color.parseColor("#FFC55C") else null
        else -> null
      }
      if (activeHighlight != null) {
        slot.button.setColorFilter(Color.parseColor("#0B1117"))
        slot.bgDrawable.colors = null
        slot.bgDrawable.setColor(activeHighlight)
        slot.bgDrawable.setStroke((2.0f * density).toInt(), Color.WHITE)
      } else {
        when (resolvedPillStyle) {
          OrbitPillStyle.SOLID_CHIP -> {
            slot.button.setColorFilter(if (lightAccent) Color.parseColor("#0B1117") else Color.WHITE)
            slot.bgDrawable.colors = intArrayOf(
              accentColor,
              Color.argb(
                245,
                (Color.red(accentColor) * 0.82f).toInt(),
                (Color.green(accentColor) * 0.82f).toInt(),
                (Color.blue(accentColor) * 0.82f).toInt(),
              ),
            )
            slot.bgDrawable.orientation = android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM
            slot.bgDrawable.setStroke((1.5f * density).toInt(), if (lightAccent) Color.WHITE else Color.argb(140, 255, 255, 255))
          }

          OrbitPillStyle.NEON_OUTLINE -> {
            slot.button.setColorFilter(accentColor)
            slot.bgDrawable.colors = intArrayOf(
              Color.argb(242, Color.red(fillColor), Color.green(fillColor), Color.blue(fillColor)),
              Color.argb(242, Color.red(secondaryColor), Color.green(secondaryColor), Color.blue(secondaryColor)),
            )
            slot.bgDrawable.orientation = android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM
            slot.bgDrawable.setStroke((2.1f * density).toInt(), accentColor)
          }

          OrbitPillStyle.FROSTED_CAPSULE,
          OrbitPillStyle.MATCH_THEME,
          -> {
            slot.button.setColorFilter(if (lightFill) accentColor else accentColor)
            slot.bgDrawable.colors = intArrayOf(
              Color.argb(215, Color.red(fillColor), Color.green(fillColor), Color.blue(fillColor)),
              Color.argb(215, Color.red(secondaryColor), Color.green(secondaryColor), Color.blue(secondaryColor)),
            )
            slot.bgDrawable.orientation = android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM
            slot.bgDrawable.setStroke((1.5f * density).toInt(), accentColor)
          }
        }
      }
    }
  }

  private fun iconResForAction(action: PadAction): Int {
    return when (action) {
      PadAction.MINIMIZE_PAD -> R.drawable.ic_orbit_minimize
      PadAction.NAV_BACK -> R.drawable.ic_orbit_back
      PadAction.NAV_HOME -> R.drawable.ic_orbit_home
      PadAction.TOGGLE_SCROLL_MODE -> R.drawable.ic_orbit_scroll
      PadAction.TOGGLE_DRAG_LOCK -> R.drawable.ic_orbit_drag
      PadAction.REPOSITION_PAD -> R.drawable.ic_orbit_move
      PadAction.SWAP_PAD_SIDE -> R.drawable.ic_orbit_swap
      PadAction.RADIAL_QUICK_MENU -> R.drawable.ic_orbit_menu
      PadAction.TAKE_SCREENSHOT -> R.drawable.ic_orbit_screenshot
      else -> R.drawable.ic_orbit_dot
    }
  }
}

/**
 * Sleek edge pill handle when the round thumb pad is minimized.
 * Supports animated edge reveal/dismiss, spring press feedback, tap-flash expand, and vertical slide.
 */
@SuppressLint("ViewConstructor")
class CollapsedEdgePillView(
  context: Context,
  private val onExpand: () -> Unit,
  private val onVerticalDragDelta: (dyPx: Float) -> Unit = {},
) : View(context) {
  private var density = context.resources.displayMetrics.density.coerceAtLeast(1f)
  private var config = ZReachConfig()
  private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
  private val flashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
  private val pillRect = RectF()
  private var downRawY = 0f
  private var lastRawY = 0f
  private var dragging = false

  private var revealProgress: Float = 1f
  private var pressScale: Float = 1f
  private var tapFlashAlpha: Float = 0f
  private var revealAnimator: ValueAnimator? = null
  private var pressAnimator: ValueAnimator? = null
  private var flashAnimator: ValueAnimator? = null
  private var cachedGradientKey: String? = null
  private var cachedGradient: LinearGradient? = null

  val pillWidthPx: Int get() = (24 * density).toInt().coerceAtLeast(24)
  val pillHeightPx: Int get() = (74 * density).toInt().coerceAtLeast(74)

  fun cancelAnimations() {
    revealAnimator?.cancel()
    pressAnimator?.cancel()
    flashAnimator?.cancel()
    revealProgress = 1f
    pressScale = 1f
    tapFlashAlpha = 0f
    invalidate()
  }

  fun playEnterAnimation() {
    revealAnimator?.cancel()
    pressAnimator?.cancel()
    revealProgress = 0.05f
    pressScale = 0.92f
    revealAnimator = ValueAnimator.ofFloat(0.05f, 1f).apply {
      duration = 220L
      interpolator = OvershootInterpolator(1.2f)
      addUpdateListener { anim ->
        revealProgress = anim.animatedValue as Float
        pressScale = 0.92f + 0.08f * revealProgress.coerceIn(0f, 1f)
        invalidate()
      }
      start()
    }
  }

  fun playExitAnimation(onFinished: () -> Unit) {
    revealAnimator?.cancel()
    var canceled = false
    var finishedDispatched = false
    revealAnimator = ValueAnimator.ofFloat(revealProgress, 0f).apply {
      duration = 120L
      interpolator = AccelerateInterpolator()
      addUpdateListener { anim ->
        revealProgress = anim.animatedValue as Float
        invalidate()
      }
      addListener(
        object : AnimatorListenerAdapter() {
          override fun onAnimationCancel(animation: Animator) {
            canceled = true
          }

          override fun onAnimationEnd(animation: Animator) {
            if (!canceled && !finishedDispatched) {
              finishedDispatched = true
              onFinished()
            }
          }
        },
      )
      start()
    }
  }

  private fun animatePressTo(target: Float, durationMs: Long, overshoot: Boolean = false) {
    pressAnimator?.cancel()
    pressAnimator = ValueAnimator.ofFloat(pressScale, target).apply {
      duration = durationMs
      interpolator = if (overshoot) OvershootInterpolator(2.2f) else DecelerateInterpolator()
      addUpdateListener { anim ->
        pressScale = anim.animatedValue as Float
        invalidate()
      }
      start()
    }
  }

  private fun triggerTapFlash(thenExpand: Boolean) {
    flashAnimator?.cancel()
    tapFlashAlpha = 1f
    var expandedDispatched = false
    var canceled = false
    flashAnimator = ValueAnimator.ofFloat(1f, 0f).apply {
      duration = 140L
      interpolator = DecelerateInterpolator()
      addUpdateListener { anim ->
        tapFlashAlpha = anim.animatedValue as Float
        invalidate()
        if (thenExpand && !canceled && !expandedDispatched && anim.animatedFraction >= 0.35f) {
          expandedDispatched = true
          onExpand()
        }
      }
      addListener(
        object : AnimatorListenerAdapter() {
          override fun onAnimationCancel(animation: Animator) {
            canceled = true
          }

          override fun onAnimationEnd(animation: Animator) {
            if (thenExpand && !canceled && !expandedDispatched) {
              expandedDispatched = true
              onExpand()
            }
          }
        },
      )
      start()
    }
  }

  @SuppressLint("ClickableViewAccessibility")
  override fun onTouchEvent(event: MotionEvent): Boolean {
    when (event.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        downRawY = event.rawY
        lastRawY = event.rawY
        dragging = false
        animatePressTo(0.86f, 75L)
        return true
      }

      MotionEvent.ACTION_MOVE -> {
        val totalDy = kotlin.math.abs(event.rawY - downRawY)
        val stepDy = event.rawY - lastRawY
        lastRawY = event.rawY
        if (!dragging && totalDy > 10f * density) {
          dragging = true
        }
        if (dragging) {
          onVerticalDragDelta(stepDy)
        }
        return true
      }

      MotionEvent.ACTION_UP -> {
        if (!dragging) {
          animatePressTo(1.06f, 110L, overshoot = true)
          triggerTapFlash(thenExpand = true)
        } else {
          animatePressTo(1f, 120L, overshoot = true)
        }
        dragging = false
        return true
      }

      MotionEvent.ACTION_CANCEL -> {
        animatePressTo(1f, 100L)
        dragging = false
        return true
      }
    }
    return super.onTouchEvent(event)
  }

  fun updateDensity(newDensity: Float) {
    density = newDensity.coerceAtLeast(1f)
    cachedGradientKey = null
  }

  fun applyConfig(newConfig: ZReachConfig) {
    config = newConfig
    cachedGradientKey = null
    val nextAlpha = (config.padActiveOpacity * 0.88f).coerceIn(0.35f, 0.96f)
    if (alpha != nextAlpha) alpha = nextAlpha
    requestLayout()
    invalidate()
  }

  override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
    setMeasuredDimension(
      resolveSize(pillWidthPx, widthMeasureSpec),
      resolveSize(pillHeightPx, heightMeasureSpec),
    )
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val w = width.toFloat()
    val h = height.toFloat()
    if (w <= 0f || h <= 0f) return

    val fill = config.padFillColorArgb.toInt()
    val secondary = config.padSecondaryColorArgb.toInt()
    val accent = config.padAccentColorArgb.toInt()

    val gKey = "$w|$h|$fill|$secondary"
    if (cachedGradientKey != gKey || cachedGradient == null) {
      cachedGradientKey = gKey
      cachedGradient = LinearGradient(
        0f,
        0f,
        0f,
        h,
        intArrayOf(fill, secondary),
        null,
        Shader.TileMode.CLAMP,
      )
    }

    val slideShift = (1f - revealProgress) * (if (config.collapsedPillSide == EdgeSide.RIGHT) w else -w)
    canvas.save()
    canvas.translate(slideShift, 0f)
    canvas.scale(pressScale, pressScale, w * 0.5f, h * 0.5f)

    val pad = 2f * density
    pillRect.set(pad, pad, w - pad, h - pad)

    paint.shader = cachedGradient
    paint.alpha = 232
    canvas.drawRoundRect(pillRect, w * 0.5f, w * 0.5f, paint)
    paint.shader = null

    if (tapFlashAlpha > 0.02f) {
      flashPaint.color = Color.WHITE
      flashPaint.alpha = (tapFlashAlpha * 165).toInt().coerceIn(0, 255)
      flashPaint.strokeWidth = 3.2f * density
      canvas.drawRoundRect(pillRect, w * 0.5f, w * 0.5f, flashPaint)
    }

    strokePaint.color = accent
    strokePaint.alpha = 230
    strokePaint.strokeWidth = 2f * density
    canvas.drawRoundRect(pillRect, w * 0.5f, w * 0.5f, strokePaint)

    val barX = if (config.collapsedPillSide == EdgeSide.RIGHT) w * 0.45f else w * 0.55f
    strokePaint.strokeWidth = 3f * density
    strokePaint.strokeCap = Paint.Cap.ROUND
    canvas.drawLine(barX, h * 0.30f, barX, h * 0.70f, strokePaint)
    canvas.restore()
  }
}
