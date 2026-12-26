package com.zreach.app.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.zreach.app.model.PadAction
import com.zreach.app.model.ZReachConfig
import kotlin.math.cos
import kotlin.math.sin

/**
 * Floating circular Material-styled quick action pill ring shown when the user triggers
 * RADIAL_QUICK_MENU from tap-and-hold or an orbit shortcut.
 */
@SuppressLint("ViewConstructor")
class RadialMenuView(
  context: Context,
  private val onSelectAction: (PadAction) -> Unit,
  private val onDismiss: () -> Unit,
) : FrameLayout(context) {
  private val density = context.resources.displayMetrics.density.coerceAtLeast(1f)

  private val menuActions = listOf(
    PadAction.NAV_BACK,
    PadAction.NAV_HOME,
    PadAction.NAV_RECENTS,
    PadAction.TOGGLE_DRAG_LOCK,
    PadAction.TOGGLE_SCROLL_MODE,
    PadAction.SWAP_PAD_SIDE,
    PadAction.REPOSITION_PAD,
    PadAction.TAKE_SCREENSHOT,
    PadAction.MINIMIZE_PAD,
  )

  init {
    setBackgroundColor(Color.argb(120, 8, 12, 18))
    setOnClickListener { onDismiss() }
  }

  fun showForPadCenter(
    centerX: Float,
    centerY: Float,
    screenWidth: Int,
    screenHeight: Int,
    config: ZReachConfig,
  ) {
    removeAllViews()

    val radiusPx = (118 * density).coerceAtMost(minOf(screenWidth, screenHeight) * 0.34f)
    val safeCx = centerX.coerceIn(radiusPx + 48 * density, screenWidth - radiusPx - 48 * density)
    val safeCy = centerY.coerceIn(radiusPx + 40 * density, screenHeight - radiusPx - 40 * density)

    val fill = config.padFillColorArgb.toInt()
    val accent = config.padAccentColorArgb.toInt()

    // Center dismiss pill
    val closeChip = createPillChip("Close", Color.parseColor("#FF7A8A"), fill) {
      onDismiss()
    }
    val closeW = (76 * density).toInt()
    val closeH = (36 * density).toInt()
    addView(
      closeChip,
      LayoutParams(closeW, closeH).apply {
        leftMargin = (safeCx - closeW * 0.5f).toInt()
        topMargin = (safeCy - closeH * 0.5f).toInt()
      },
    )

    val chipW = (92 * density).toInt()
    val chipH = (36 * density).toInt()
    menuActions.forEachIndexed { index, action ->
      val angle = Math.toRadians((index * (360.0 / menuActions.size)) - 90.0)
      val x = safeCx + cos(angle) * radiusPx - chipW * 0.5f
      val y = safeCy + sin(angle) * radiusPx - chipH * 0.5f
      val chip = createPillChip(action.shortLabel, accent, fill) {
        onSelectAction(action)
      }
      addView(
        chip,
        LayoutParams(chipW, chipH).apply {
          leftMargin = x.toInt().coerceIn(8, (screenWidth - chipW - 8).coerceAtLeast(8))
          topMargin = y.toInt().coerceIn(8, (screenHeight - chipH - 8).coerceAtLeast(8))
        },
      )
    }
  }

  private fun createPillChip(
    label: String,
    accent: Int,
    fill: Int,
    onClick: () -> Unit,
  ): View {
    return LinearLayout(context).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER
      elevation = 6 * density
      background = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = 999f * density
        setColor(Color.argb(242, Color.red(fill), Color.green(fill), Color.blue(fill)))
        setStroke((1.6f * density).toInt(), accent)
      }
      val tv = TextView(context).apply {
        text = label
        textSize = 12f
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        maxLines = 1
      }
      addView(tv)
      setOnClickListener { onClick() }
    }
  }
}
