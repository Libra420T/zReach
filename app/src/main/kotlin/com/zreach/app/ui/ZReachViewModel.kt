package com.zreach.app.ui

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.window.layout.FoldingFeature
import com.zreach.app.data.PermissionHealthChecker
import com.zreach.app.data.ServiceCommand
import com.zreach.app.data.ZReachRepository
import com.zreach.app.data.ZReachRuntimeBus
import com.zreach.app.fold.DeviceIdentifier
import com.zreach.app.fold.FoldHeuristic
import com.zreach.app.fold.FoldStateMonitor
import com.zreach.app.model.DeviceFormFactor
import com.zreach.app.model.FoldDiagnostics
import com.zreach.app.model.PadPositionPreset
import com.zreach.app.model.PermissionHealth
import com.zreach.app.model.ServiceRuntimeStatus
import com.zreach.app.model.ZReachConfig
import com.zreach.app.model.ZReachConfigSerializer
import com.zreach.app.model.ZReachPreset
import com.zreach.app.service.AppExclusionMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SettingsTab(val label: String) {
  OVERVIEW("Overview"),
  PAD_STYLE("Pad & Style"),
  GESTURES("Gestures"),
  FOLD_SYSTEM("Fold & System"),
}

data class InstalledAppEntry(
  val packageName: String,
  val label: String,
  val isCameraApp: Boolean = false,
)

class ZReachViewModel(
  application: Application,
  private val repository: ZReachRepository = ZReachRepository(application),
) : AndroidViewModel(application) {

  private val foldMonitor = FoldStateMonitor(application)

  val config: StateFlow<ZReachConfig> = repository.configFlow.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = ZReachConfig(),
  )

  val runtimeStatus: StateFlow<ServiceRuntimeStatus> = ZReachRuntimeBus.runtimeStatus

  private val _permissionHealth = MutableStateFlow(PermissionHealthChecker.check(application))
  val permissionHealth: StateFlow<PermissionHealth> = _permissionHealth.asStateFlow()

  private val _installedApps = MutableStateFlow<List<InstalledAppEntry>>(emptyList())
  val installedApps: StateFlow<List<InstalledAppEntry>> = _installedApps.asStateFlow()

  private val _selectedTab = MutableStateFlow(SettingsTab.OVERVIEW)
  val selectedTab: StateFlow<SettingsTab> = _selectedTab.asStateFlow()

  private val firstLaunchPromptShown: StateFlow<Boolean?> = repository.firstLaunchPermissionPromptShownFlow.stateIn(
    scope = viewModelScope,
    started = SharingStarted.Eagerly,
    initialValue = null,
  )

  private val _forceShowPermissionPrompt = MutableStateFlow(false)

  val shouldShowPermissionOnboarding: StateFlow<Boolean> = combine(
    firstLaunchPromptShown,
    permissionHealth,
    _forceShowPermissionPrompt,
  ) { shown, health, forced ->
    when {
      forced -> true
      shown == false && !health.fullyOptimized -> true
      else -> false
    }
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = false,
  )

  val foldDiagnostics: StateFlow<FoldDiagnostics> = combine(
    config,
    foldMonitor.snapshot,
    runtimeStatus,
    ZReachRuntimeBus.foldDiagnostics,
  ) { cfg, localSnap, runtime, serviceDiag ->
    if (runtime.serviceConnected) {
      serviceDiag
    } else {
      val identity = localSnap.deviceIdentity ?: DeviceIdentifier.fromAndroidBuild(getApplication(), localSnap)
      val effectiveFormFactor = FoldHeuristic.resolveFormFactor(localSnap, cfg.deviceFormFactorOverride)
      val posture = FoldHeuristic.classifyPosture(
        snapshot = localSnap,
        minUnfoldedWidthDp = cfg.minUnfoldedWidthDp,
        deviceFormFactorOverride = cfg.deviceFormFactorOverride,
      )
      val (shouldShow, reason) = FoldHeuristic.evaluateVisibility(
        config = cfg,
        posture = posture,
        snapshot = localSnap,
        manualPaused = runtime.manualPaused,
        inExcludedApp = false,
      )
      FoldDiagnostics(
        snapshot = localSnap,
        posture = posture,
        overlayShouldShow = shouldShow,
        reason = reason,
        effectiveFormFactor = effectiveFormFactor,
        deviceIdentity = identity,
      )
    }
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = FoldDiagnostics(),
  )

  init {
    foldMonitor.start()
  }

  override fun onCleared() {
    super.onCleared()
    foldMonitor.stop()
  }

  fun selectTab(tab: SettingsTab) {
    _selectedTab.value = tab
  }

  fun refreshPermissions() {
    _permissionHealth.value = PermissionHealthChecker.check(getApplication())
    foldMonitor.refresh()
  }

  fun openPermissionOnboarding() {
    _forceShowPermissionPrompt.value = true
  }

  fun markPermissionPromptSeen() {
    viewModelScope.launch {
      repository.markFirstLaunchPermissionPromptShown()
    }
  }

  fun dismissPermissionOnboarding() {
    _forceShowPermissionPrompt.value = false
    viewModelScope.launch {
      repository.markFirstLaunchPermissionPromptShown()
    }
  }

  fun applyOptimalSettingsForDetectedDevice() {
    val diag = foldDiagnostics.value
    val tuned = config.value.tunedForDevice(diag.deviceIdentity, diag.effectiveFormFactor)
    updateConfig { tuned }
  }

  fun updateFoldingFeatures(features: List<FoldingFeature>) {
    foldMonitor.updateFoldingFeatures(features)
  }

  fun updateConfig(transform: (ZReachConfig) -> ZReachConfig) {
    viewModelScope.launch {
      repository.updateConfig(transform)
    }
  }

  fun applyPreset(preset: ZReachPreset) {
    updateConfig(preset.transform)
  }

  fun applyPositionPreset(preset: PadPositionPreset) {
    updateConfig { current ->
      if (preset == PadPositionPreset.CUSTOM) {
        current.copy(padPositionPreset = preset)
      } else {
        current.copy(
          padPositionPreset = preset,
          padXPct = preset.xPct,
          padYPct = preset.yPct,
          landscapePadXPct = preset.xPct,
          landscapePadYPct = preset.yPct,
          collapsedPillSide = preset.edgeSide,
        )
      }
    }
  }

  fun toggleExcludedPackage(packageName: String) {
    updateConfig { current ->
      val next = current.excludedPackages.toMutableSet()
      if (!next.add(packageName)) {
        next.remove(packageName)
      }
      current.copy(excludedPackages = next)
    }
  }

  fun loadInstalledAppsIfNeeded() {
    if (_installedApps.value.isNotEmpty()) return
    viewModelScope.launch {
      val apps = withContext(Dispatchers.IO) {
        val pm = getApplication<Application>().packageManager
        val selfPkg = getApplication<Application>().packageName
        val cameraPkgs = AppExclusionMatcher.discoverInstalledCameraPackages(pm, selfPkg)
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
          .mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == selfPkg) return@mapNotNull null
            val label = info.loadLabel(pm).toString().takeIf { it.isNotBlank() } ?: pkg
            InstalledAppEntry(
              packageName = pkg,
              label = label,
              isCameraApp = AppExclusionMatcher.isCameraPackage(pkg, cameraPkgs),
            )
          }
          .distinctBy { it.packageName }
          .sortedBy { it.label.lowercase() }
      }
      _installedApps.value = apps
    }
  }

  fun exportConfigJson(): String = ZReachConfigSerializer.encode(config.value)

  fun importConfigJson(raw: String): Result<Unit> {
    val parsed = ZReachConfigSerializer.decode(raw)
    parsed.onSuccess { cfg ->
      viewModelScope.launch { repository.setConfig(cfg) }
    }
    return parsed.map { }
  }

  fun resetToDefaults() {
    viewModelScope.launch {
      repository.resetToDefaults()
    }
  }

  fun sendServiceCommand(command: ServiceCommand) {
    ZReachRuntimeBus.sendCommand(command)
  }
}

class ZReachViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
  @Suppress("UNCHECKED_CAST")
  override fun <T : ViewModel> create(modelClass: Class<T>): T {
    if (modelClass.isAssignableFrom(ZReachViewModel::class.java)) {
      return ZReachViewModel(application) as T
    }
    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
  }
}
