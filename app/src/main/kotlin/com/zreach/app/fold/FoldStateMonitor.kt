package com.zreach.app.fold

import android.content.Context
import android.content.res.Configuration
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.WindowManager
import androidx.window.layout.FoldingFeature
import com.zreach.app.model.DisplaySnapshot
import com.zreach.app.model.FoldFeatureKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks real-time screen geometry, foldable hinge angle (when exposed by hardware),
 * and WindowLayoutInfo FoldingFeature updates across background services and UI.
 */
class FoldStateMonitor(context: Context) {
  private val appContext = context.applicationContext
  private val displayManager = appContext.getSystemService(DisplayManager::class.java)
  private val windowManager = appContext.getSystemService(WindowManager::class.java)
  private val sensorManager = appContext.getSystemService(SensorManager::class.java)
  private val mainHandler = Handler(Looper.getMainLooper())

  private var latestHingeAngle: Float? = null
  private var latestFoldFeatureKind: FoldFeatureKind = FoldFeatureKind.NONE
  private var started = false

  private val _snapshot = MutableStateFlow(captureDisplaySnapshot())
  val snapshot: StateFlow<DisplaySnapshot> = _snapshot.asStateFlow()

  private val displayListener = object : DisplayManager.DisplayListener {
    override fun onDisplayAdded(displayId: Int) = refresh()
    override fun onDisplayRemoved(displayId: Int) = refresh()
    override fun onDisplayChanged(displayId: Int) {
      if (displayId == Display.DEFAULT_DISPLAY) {
        refresh()
      }
    }
  }

  private val hingeListener = object : SensorEventListener {
    override fun onSensorChanged(event: SensorEvent) {
      val angle = event.values.firstOrNull() ?: return
      if (!angle.isNaN()) {
        latestHingeAngle = angle.coerceIn(0f, 180f)
        refresh()
      }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
  }

  fun start() {
    if (started) return
    started = true
    displayManager?.registerDisplayListener(displayListener, mainHandler)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      runCatching {
        val hingeSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE)
        if (hingeSensor != null) {
          sensorManager.registerListener(hingeListener, hingeSensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
      }
    }
    refresh()
  }

  fun stop() {
    if (!started) return
    started = false
    displayManager?.unregisterDisplayListener(displayListener)
    runCatching { sensorManager?.unregisterListener(hingeListener) }
  }

  fun updateFoldingFeatures(features: List<FoldingFeature>) {
    val feature = features.firstOrNull()
    latestFoldFeatureKind = when {
      feature == null -> FoldFeatureKind.NONE
      feature.state == FoldingFeature.State.HALF_OPENED &&
        feature.orientation == FoldingFeature.Orientation.HORIZONTAL -> FoldFeatureKind.HALF_OPENED_HORIZONTAL
      feature.state == FoldingFeature.State.HALF_OPENED &&
        feature.orientation == FoldingFeature.Orientation.VERTICAL -> FoldFeatureKind.HALF_OPENED_VERTICAL
      feature.state == FoldingFeature.State.FLAT -> FoldFeatureKind.FLAT
      else -> FoldFeatureKind.NONE
    }
    refresh()
  }

  fun refresh() {
    _snapshot.value = captureDisplaySnapshot()
  }

  private fun captureDisplaySnapshot(): DisplaySnapshot {
    val defaultDisplay = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
    val displayCtx = if (defaultDisplay != null) {
      runCatching { appContext.createDisplayContext(defaultDisplay) }.getOrNull() ?: appContext
    } else {
      appContext
    }
    val dm = displayCtx.resources.displayMetrics
    val density = dm.density.takeIf { it > 0f } ?: 3f
    val activeWm = displayCtx.getSystemService(WindowManager::class.java) ?: windowManager
    var widthPx: Int
    var heightPx: Int

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && activeWm != null) {
      val bounds = activeWm.maximumWindowMetrics.bounds
      widthPx = bounds.width()
      heightPx = bounds.height()
    } else {
      widthPx = dm.widthPixels
      heightPx = dm.heightPixels
    }

    if (widthPx <= 0 || heightPx <= 0) {
      widthPx = dm.widthPixels.coerceAtLeast(1)
      heightPx = dm.heightPixels.coerceAtLeast(1)
    }

    val isLandscape = widthPx > heightPx ||
      displayCtx.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val rawSnapshot = DisplaySnapshot(
      widthPx = widthPx,
      heightPx = heightPx,
      density = density,
      isLandscape = isLandscape,
      hingeAngleDegrees = latestHingeAngle,
      foldFeatureKind = latestFoldFeatureKind,
    )
    val identity = DeviceIdentifier.fromAndroidBuild(appContext, rawSnapshot)
    return rawSnapshot.copy(
      hasHingeSensor = identity.hasHingeSensor,
      deviceIdentity = identity,
    )
  }
}
