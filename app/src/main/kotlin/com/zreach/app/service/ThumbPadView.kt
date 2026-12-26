package com.zreach.app.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import com.zreach.app.R
import com.zreach.app.model.EdgeSide
import com.zreach.app.model.PadAction
import com.zreach.app.model.PadVisualStyle
import com.zreach.app.model.ZReachConfig
import kotlin.math.cos
import kotlin.math.sin

/**
 * Circular thumb trackpad surface rendered with hardware-accelerated Canvas.
 * Supports frosted/tonal/neon/minimal styles, crosshair grid, rim-scroll zone ring,
 * thumb tracking indicator, and active drag/scroll/reposition ring indicators.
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
  private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
  private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
  private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
  private val rimDashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    pathEffect = DashPathEffect(floatArrayOf(8f * density, 8f * density), 0f)
  }
  private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    textSize = 11f * density
    isFakeBoldText = true
  }

  fun updateDensity(newDensity: Float) {
    val next = newDensity.coerceAtLeast(1f)
    if (next != density) {
      density = next
      rimDashPaint.pathEffect = DashPathEffect(floatArrayOf(8f * density, 8f * density), 0f)
      badgePaint.textSize = 11f * density
    }
  }

  fun applyConfig(newConfig: ZReachConfig) {
    config = newConfig
    updateAlpha()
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
    val changed = this.isIdle != isIdle ||
      this.isTouching != isTouching ||
      this.dragLockActive != dragLockActive ||
      this.scrollModeActive != scrollModeActive ||
      this.repositionModeActive != repositionModeActive ||
      this.rimScrollActive != rimScrollActive ||
      (isTouching && (this.thumbLocalX != thumbLocalX || this.thumbLocalY != thumbLocalY))
    this.isIdle = isIdle
    this.isTouching = isTouching
    this.dragLockActive = dragLockActive
    this.scrollModeActive = scrollModeActive
    this.repositionModeActive = repositionModeActive
    this.rimScrollActive = rimScrollActive
    this.thumbLocalX = thumbLocalX
    this.thumbLocalY = thumbLocalY
    updateAlpha()
    if (changed) {
      invalidate()
    }
  }

  private fun updateAlpha() {
    val targetAlpha = if (isIdle && !isTouching && !dragLockActive && !repositionModeActive) {
      config.padIdleOpacity
    } else {
      config.padActiveOpacity
    }.coerceIn(0.05f, 1.0f)
    if (alpha != targetAlpha) {
      alpha = targetAlpha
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

    val baseFill = config.padFillColorArgb.toInt()
    val baseAccent = config.padAccentColorArgb.toInt()
    val activeAccent = when {
      repositionModeActive -> Color.parseColor("#FFC55C")
      dragLockActive -> Color.parseColor("#FF7A8A")
      scrollModeActive || rimScrollActive -> Color.parseColor("#5CE8B2")
      else -> baseAccent
    }

    // 1. Base circular pad fill
    fillPaint.color = baseFill
    fillPaint.alpha = when (config.padVisualStyle) {
      PadVisualStyle.FROSTED_RING -> if (isTouching) 215 else 185
      PadVisualStyle.SOLID_TONAL -> 242
      PadVisualStyle.NEON_GLOW -> 215
      PadVisualStyle.MINIMAL_OUTLINE -> if (isTouching) 96 else 44
    }
    canvas.drawCircle(cx, cy, outerRadius, fillPaint)

    // 2. Neon halo or subtle inner highlight
    if (config.padVisualStyle == PadVisualStyle.NEON_GLOW || isTouching) {
      glowPaint.color = activeAccent
      glowPaint.alpha = if (config.padVisualStyle == PadVisualStyle.NEON_GLOW) 95 else 55
      glowPaint.strokeWidth = 6f * density
      canvas.drawCircle(cx, cy, outerRadius - 1f * density, glowPaint)
    }

    // 3. Rim scroll dashed guide ring (matches 0.84f engine outer rim threshold)
    if (config.rimScrollEnabled) {
      rimDashPaint.color = activeAccent
      rimDashPaint.alpha = if (rimScrollActive) 210 else 65
      rimDashPaint.strokeWidth = if (rimScrollActive) 2.2f * density else 1.2f * density
      canvas.drawCircle(cx, cy, outerRadius * 0.84f, rimDashPaint)
    }

    // 4. Inner concentric circle & crosshair guides
    if (config.padShowCrosshair) {
      guidePaint.color = activeAccent
      guidePaint.alpha = 52
      guidePaint.strokeWidth = 1.1f * density
      canvas.drawCircle(cx, cy, outerRadius * 0.42f, guidePaint)

      val crossLen = outerRadius * 0.24f
      canvas.drawLine(cx - crossLen, cy, cx + crossLen, cy, guidePaint)
      canvas.drawLine(cx, cy - crossLen, cx, cy + crossLen, guidePaint)
    }

    // 5. Crisp circular border
    ringPaint.color = activeAccent
    ringPaint.alpha = when {
      repositionModeActive || dragLockActive || scrollModeActive -> 245
      isTouching -> 235
      config.padVisualStyle == PadVisualStyle.MINIMAL_OUTLINE -> 195
      else -> 165
    }
    ringPaint.strokeWidth = when (config.padVisualStyle) {
      PadVisualStyle.SOLID_TONAL -> 2.8f * density
      PadVisualStyle.NEON_GLOW -> 2.6f * density
      else -> 2.0f * density
    }
    canvas.drawCircle(cx, cy, outerRadius, ringPaint)

    // 6. Live thumb contact dot inside pad
    if (isTouching && thumbLocalX >= 0f && thumbLocalY >= 0f) {
      thumbPaint.color = activeAccent
      thumbPaint.alpha = 72
      canvas.drawCircle(thumbLocalX, thumbLocalY, 18f * density, thumbPaint)
      thumbPaint.alpha = 225
      canvas.drawCircle(thumbLocalX, thumbLocalY, 6f * density, thumbPaint)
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
      badgePaint.color = activeAccent
      canvas.drawText(modeLabel, cx, cy - outerRadius * 0.56f, badgePaint)
    }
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
        slot.bgDrawable.setColor(activeHighlight)
        slot.bgDrawable.setStroke((2.0f * density).toInt(), Color.WHITE)
      } else {
        slot.button.setColorFilter(accentColor)
        slot.bgDrawable.setColor(Color.argb(225, Color.red(fillColor), Color.green(fillColor), Color.blue(fillColor)))
        slot.bgDrawable.setStroke((1.5f * density).toInt(), accentColor)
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
 * Sleek edge pill handle when the round thumb pad is minimized. Supports 1-tap expand and vertical slide.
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
  private val pillRect = RectF()
  private var downRawY = 0f
  private var lastRawY = 0f
  private var dragging = false

  val pillWidthPx: Int get() = (24 * density).toInt().coerceAtLeast(24)
  val pillHeightPx: Int get() = (74 * density).toInt().coerceAtLeast(74)

  @SuppressLint("ClickableViewAccessibility")
  override fun onTouchEvent(event: MotionEvent): Boolean {
    when (event.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        downRawY = event.rawY
        lastRawY = event.rawY
        dragging = false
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
          onExpand()
        }
        dragging = false
        return true
      }

      MotionEvent.ACTION_CANCEL -> {
        dragging = false
        return true
      }
    }
    return super.onTouchEvent(event)
  }

  fun updateDensity(newDensity: Float) {
    density = newDensity.coerceAtLeast(1f)
  }

  fun applyConfig(newConfig: ZReachConfig) {
    config = newConfig
    val nextAlpha = (config.padActiveOpacity * 0.85f).coerceIn(0.35f, 0.95f)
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
    val pad = 2f * density
    pillRect.set(pad, pad, w - pad, h - pad)

    val fill = config.padFillColorArgb.toInt()
    val accent = config.padAccentColorArgb.toInt()

    paint.color = fill
    paint.alpha = 225
    canvas.drawRoundRect(pillRect, w * 0.5f, w * 0.5f, paint)

    strokePaint.color = accent
    strokePaint.strokeWidth = 2f * density
    canvas.drawRoundRect(pillRect, w * 0.5f, w * 0.5f, strokePaint)

    val barX = if (config.collapsedPillSide == EdgeSide.RIGHT) w * 0.45f else w * 0.55f
    strokePaint.strokeWidth = 3f * density
    strokePaint.strokeCap = Paint.Cap.ROUND
    canvas.drawLine(barX, h * 0.30f, barX, h * 0.70f, strokePaint)
  }
}
