package com.rmx1971.fpgesture.ui

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rmx1971.fpgesture.data.AppOverrideRule
import com.rmx1971.fpgesture.data.DeviceContext
import com.rmx1971.fpgesture.data.FpGestureSettings
import com.rmx1971.fpgesture.data.GestureAction
import com.rmx1971.fpgesture.data.GestureType
import com.rmx1971.fpgesture.data.InputSourceConfig
import com.rmx1971.fpgesture.data.SettingsRepository
import com.rmx1971.fpgesture.data.TimingConfig
import com.rmx1971.fpgesture.service.ServiceRuntimeStatus
import com.rmx1971.fpgesture.service.ServiceStatusBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SettingsRepository(application)

    val settings: StateFlow<FpGestureSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FpGestureSettings(),
    )

    val runtimeStatus: StateFlow<ServiceRuntimeStatus> = ServiceStatusBus.status

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    init {
        loadInstalledApps()
    }

    private fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val pm = getApplication<Application>().packageManager
            val queryIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = pm.queryIntentActivities(queryIntent, PackageManager.ResolveInfoFlags.of(0))
            _installedApps.value = resolved
                .map { info ->
                    InstalledAppInfo(
                        packageName = info.activityInfo.packageName,
                        label = info.loadLabel(pm).toString(),
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        }
    }

    fun setMasterEnabled(enabled: Boolean) = update { it.copy(masterEnabled = enabled) }

    fun setSingleTapEnabled(enabled: Boolean) = update { it.copy(singleTapEnabled = enabled) }

    fun setVibrateOnTrigger(enabled: Boolean) = update { it.copy(vibrateOnTrigger = enabled) }

    fun setPauseDuringBiometric(enabled: Boolean) = update { it.copy(pauseDuringBiometricUi = enabled) }

    fun setKeepAliveNotification(enabled: Boolean) = update { it.copy(keepAliveNotification = enabled) }

    fun updateTiming(transform: (TimingConfig) -> TimingConfig) =
        update { it.copy(timing = transform(it.timing)) }

    fun updateInputSource(transform: (InputSourceConfig) -> InputSourceConfig) =
        update { it.copy(inputSource = transform(it.inputSource)) }

    fun setContextAction(context: DeviceContext, gesture: GestureType, action: GestureAction) {
        update { current ->
            val updatedContextMap = current.contextBindings[context].orEmpty().toMutableMap()
            updatedContextMap[gesture] = action
            val updatedAll = current.contextBindings.toMutableMap()
            updatedAll[context] = updatedContextMap
            current.copy(contextBindings = updatedAll)
        }
    }

    fun addOrUpdateAppOverride(rule: AppOverrideRule) {
        update { current ->
            val list = current.appOverrides.toMutableList()
            val idx = list.indexOfFirst { it.packageName == rule.packageName }
            if (idx >= 0) list[idx] = rule else list.add(rule)
            current.copy(appOverrides = list.sortedBy { it.appLabel.lowercase() })
        }
    }

    fun removeAppOverride(packageName: String) {
        update { current ->
            current.copy(appOverrides = current.appOverrides.filterNot { it.packageName == packageName })
        }
    }

    fun resetDefaults() {
        viewModelScope.launch { repository.resetToDefaults() }
    }

    private fun update(transform: (FpGestureSettings) -> FpGestureSettings) {
        viewModelScope.launch { repository.update(transform) }
    }
}
