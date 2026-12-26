package com.zreach.app.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.zreach.app.model.PadAction
import com.zreach.app.model.ZReachConfig
import com.zreach.app.model.ZReachThemes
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

  fun cancelAnimations() {
    animate().cancel()
    alpha = 1f
  }

  fun playDismissAnimation(onFinished: () -> Unit) {
    animate().cancel()
    animate()
      .alpha(0f)
      .setDuration(115L)
      .setInterpolator(AccelerateInterpolator())
      .withEndAction {
        alpha = 1f
        onFinished()
      }
      .start()
  }

  fun showForPadCenter(
    centerX: Float,
    centerY: Float,
    screenWidth: Int,
    screenHeight: Int,
    config: ZReachConfig,
  ) {
    animate().cancel()
    alpha = 0f
    removeAllViews()

    val radiusPx = (118 * density).coerceAtMost(minOf(screenWidth, screenHeight) * 0.34f)
    val safeCx = centerX.coerceIn(radiusPx + 48 * density, screenWidth - radiusPx - 48 * density)
    val safeCy = centerY.coerceIn(radiusPx + 40 * density, screenHeight - radiusPx - 40 * density)

    val fill = config.padFillColorArgb.toInt()
    val secondary = config.padSecondaryColorArgb.toInt()
    val accent = config.padAccentColorArgb.toInt()

    // Center dismiss pill
    val closeChip = createPillChip("Close", Color.parseColor("#FF7A8A"), fill, secondary) {
      onDismiss()
    }
    val closeW = (76 * density).toInt()
    val closeH = (36 * density).toInt()
    closeChip.scaleX = 0.58f
    closeChip.scaleY = 0.58f
    closeChip.alpha = 0f
    addView(
      closeChip,
      LayoutParams(closeW, closeH).apply {
        leftMargin = (safeCx - closeW * 0.5f).toInt()
        topMargin = (safeCy - closeH * 0.5f).toInt()
      },
    )
    closeChip.animate()
      .scaleX(1f)
      .scaleY(1f)
      .alpha(1f)
      .setDuration(190L)
      .setInterpolator(OvershootInterpolator(1.3f))
      .start()

    val chipW = (92 * density).toInt()
    val chipH = (36 * density).toInt()
    val popInwardOffset = 22f * density
    menuActions.forEachIndexed { index, action ->
      val angle = Math.toRadians((index * (360.0 / menuActions.size)) - 90.0)
      val cosA = cos(angle).toFloat()
      val sinA = sin(angle).toFloat()
      val x = safeCx + cosA * radiusPx - chipW * 0.5f
      val y = safeCy + sinA * radiusPx - chipH * 0.5f
      val chip = createPillChip(action.shortLabel, accent, fill, secondary) {
        onSelectAction(action)
      }
      chip.scaleX = 0.60f
      chip.scaleY = 0.60f
      chip.alpha = 0f
      chip.translationX = -cosA * popInwardOffset
      chip.translationY = -sinA * popInwardOffset
      addView(
        chip,
        LayoutParams(chipW, chipH).apply {
          leftMargin = x.toInt().coerceIn(8, (screenWidth - chipW - 8).coerceAtLeast(8))
          topMargin = y.toInt().coerceIn(8, (screenHeight - chipH - 8).coerceAtLeast(8))
        },
      )
      chip.animate()
        .scaleX(1f)
        .scaleY(1f)
        .translationX(0f)
        .translationY(0f)
        .alpha(1f)
        .setStartDelay((index * 16L).coerceAtMost(140L))
        .setDuration(210L)
        .setInterpolator(OvershootInterpolator(1.25f))
        .start()
    }

    animate()
      .alpha(1f)
      .setDuration(160L)
      .start()
  }

  private fun createPillChip(
    label: String,
    accent: Int,
    fill: Int,
    secondary: Int,
    onClick: () -> Unit,
  ): View {
    val lightBg = ZReachThemes.isLightColor((fill.toLong() and 0x00FFFFFFL) or 0xFF000000L)
    return LinearLayout(context).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER
      elevation = 6 * density
      background = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(
          Color.argb(242, Color.red(fill), Color.green(fill), Color.blue(fill)),
          Color.argb(242, Color.red(secondary), Color.green(secondary), Color.blue(secondary)),
        ),
      ).apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = 999f * density
        setStroke((1.6f * density).toInt(), accent)
      }
      val tv = TextView(context).apply {
        text = label
        textSize = 12f
        setTextColor(if (lightBg) Color.parseColor("#0D131A") else Color.WHITE)
        gravity = Gravity.CENTER
        maxLines = 1
      }
      addView(tv)
      setOnClickListener {
        animate()
          .scaleX(0.90f)
          .scaleY(0.90f)
          .setDuration(70L)
          .withEndAction { onClick() }
          .start()
      }
    }
  }
}
