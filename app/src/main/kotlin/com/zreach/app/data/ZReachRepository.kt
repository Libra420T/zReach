package com.zreach.app.data

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zreach.app.model.FoldDiagnostics
import com.zreach.app.model.PermissionHealth
import com.zreach.app.model.ServiceRuntimeStatus
import com.zreach.app.model.ZReachConfig
import com.zreach.app.model.ZReachConfigSerializer
import com.zreach.app.service.ZReachAccessibilityService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.zReachDataStore: DataStore<Preferences> by preferencesDataStore(name = "zreach_settings")

class ZReachRepository(context: Context) {
  private val appContext = context.applicationContext
  private val configKey = stringPreferencesKey("zreach_config_json")
  private val promptedInstallTimeKey = longPreferencesKey("prompted_first_install_time")

  private val currentInstallTime: Long by lazy {
    runCatching {
      val pm = appContext.packageManager
      val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageInfo(appContext.packageName, PackageManager.PackageInfoFlags.of(0))
      } else {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(appContext.packageName, 0)
      }
      info.firstInstallTime.takeIf { it > 0L } ?: 1L
    }.getOrDefault(1L)
  }

  val configFlow: Flow<ZReachConfig> = appContext.zReachDataStore.data
    .catch { error ->
      if (error is IOException) emit(emptyPreferences()) else throw error
    }
    .map { prefs ->
      val raw = prefs[configKey]
      if (raw.isNullOrBlank()) {
        ZReachConfig()
      } else {
        ZReachConfigSerializer.decode(raw).getOrElse { ZReachConfig() }
      }
    }

  val firstLaunchPermissionPromptShownFlow: Flow<Boolean> = appContext.zReachDataStore.data
    .catch { error ->
      if (error is IOException) emit(emptyPreferences()) else throw error
    }
    .map { prefs ->
      (prefs[promptedInstallTimeKey] ?: -1L) == currentInstallTime
    }

  suspend fun markFirstLaunchPermissionPromptShown() {
    appContext.zReachDataStore.edit { prefs ->
      prefs[promptedInstallTimeKey] = currentInstallTime
    }
  }

  suspend fun updateConfig(transform: (ZReachConfig) -> ZReachConfig) {
    appContext.zReachDataStore.edit { prefs ->
      val current = prefs[configKey]
        ?.let { ZReachConfigSerializer.decode(it).getOrNull() }
        ?: ZReachConfig()
      val updated = transform(current).normalized()
      prefs[configKey] = ZReachConfigSerializer.encode(updated)
    }
  }

  suspend fun setConfig(config: ZReachConfig) {
    appContext.zReachDataStore.edit { prefs ->
      prefs[configKey] = ZReachConfigSerializer.encode(config.normalized())
    }
  }

  suspend fun resetToDefaults() {
    setConfig(ZReachConfig())
  }
}

sealed interface ServiceCommand {
  data object ToggleManualPause : ServiceCommand
  data object ToggleMinimizedPill : ServiceCommand
  data object EnterRepositionMode : ServiceCommand
  data object SwapPadSide : ServiceCommand
  data object CenterCursor : ServiceCommand
  data object ReattachOverlay : ServiceCommand
}

/**
 * Shared in-process state bridge between AccessibilityService, Quick Settings TileService, and UI.
 */
object ZReachRuntimeBus {
  private val _runtimeStatus = MutableStateFlow(ServiceRuntimeStatus())
  val runtimeStatus: StateFlow<ServiceRuntimeStatus> = _runtimeStatus.asStateFlow()

  private val _foldDiagnostics = MutableStateFlow(FoldDiagnostics())
  val foldDiagnostics: StateFlow<FoldDiagnostics> = _foldDiagnostics.asStateFlow()

  private val _commands = MutableSharedFlow<ServiceCommand>(extraBufferCapacity = 16)
  val commands: SharedFlow<ServiceCommand> = _commands.asSharedFlow()

  fun updateRuntimeStatus(transform: (ServiceRuntimeStatus) -> ServiceRuntimeStatus) {
    _runtimeStatus.value = transform(_runtimeStatus.value)
  }

  fun updateFoldDiagnostics(diagnostics: FoldDiagnostics) {
    _foldDiagnostics.value = diagnostics
  }

  fun sendCommand(command: ServiceCommand) {
    _commands.tryEmit(command)
  }
}

object PermissionHealthChecker {
  fun check(context: Context): PermissionHealth {
    return PermissionHealth(
      accessibilityEnabled = isAccessibilityServiceEnabled(context),
      overlayGranted = Settings.canDrawOverlays(context),
      notificationsGranted = hasNotificationPermission(context),
      ignoringBatteryOptimizations = isIgnoringBatteryOptimizations(context),
    )
  }

  fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val am = context.getSystemService(AccessibilityManager::class.java)
    val expected = ComponentName(context, ZReachAccessibilityService::class.java)
    val enabledServices = am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
      .orEmpty()
    if (enabledServices.any {
        val si = it.resolveInfo?.serviceInfo
        si != null && si.packageName == expected.packageName && si.name == expected.className
      }
    ) {
      return true
    }
    val settingValue = Settings.Secure.getString(
      context.contentResolver,
      Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false
    return settingValue.split(':').any {
      ComponentName.unflattenFromString(it) == expected
    }
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context,
        android.Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val pm = context.getSystemService(PowerManager::class.java) ?: return false
    return pm.isIgnoringBatteryOptimizations(context.packageName)
  }
}
