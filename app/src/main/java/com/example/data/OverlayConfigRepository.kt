package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.OverlayConfig
import com.example.model.SensitivityPreset
import com.example.model.SwipeTelemetry
import com.example.model.TriggerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val Context.overlayDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "dragpulse_overlay_prefs"
)

class OverlayConfigRepository private constructor(private val context: Context) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private object Keys {
    val RADIUS_DP = floatPreferencesKey("circle_radius_dp")
    val PULL_DISTANCE_PX = floatPreferencesKey("pull_distance_px")
    val PULL_DURATION_MS = longPreferencesKey("pull_duration_ms")
    val OPACITY = floatPreferencesKey("marker_opacity")
    val PRESET = stringPreferencesKey("sensitivity_preset")
    val TRIGGER_MODE = stringPreferencesKey("trigger_mode")
    val LOCKED = booleanPreferencesKey("is_position_locked")
    val MARKER_X = intPreferencesKey("marker_x")
    val MARKER_Y = intPreferencesKey("marker_y")
    val PILL_X = intPreferencesKey("pill_x")
    val PILL_Y = intPreferencesKey("pill_y")
  }

  val configFlow: Flow<OverlayConfig> = context.overlayDataStore.data.map { prefs ->
    val presetName = prefs[Keys.PRESET] ?: SensitivityPreset.MEDIUM.name
    val preset = SensitivityPreset.entries.firstOrNull { it.name == presetName } ?: SensitivityPreset.MEDIUM
    val modeName = prefs[Keys.TRIGGER_MODE] ?: TriggerMode.TAP_MARKER.name
    val mode = TriggerMode.entries.firstOrNull { it.name == modeName } ?: TriggerMode.TAP_MARKER

    OverlayConfig(
      circleRadiusDp = prefs[Keys.RADIUS_DP] ?: preset.radiusDp,
      pullDistancePx = prefs[Keys.PULL_DISTANCE_PX] ?: preset.pullDistancePx,
      pullDurationMs = prefs[Keys.PULL_DURATION_MS] ?: preset.pullDurationMs,
      markerOpacity = prefs[Keys.OPACITY] ?: 0.78f,
      preset = preset,
      triggerMode = mode,
      isPositionLocked = prefs[Keys.LOCKED] ?: false,
      markerX = prefs[Keys.MARKER_X] ?: 540,
      markerY = prefs[Keys.MARKER_Y] ?: 1150,
      pillX = prefs[Keys.PILL_X] ?: 48,
      pillY = prefs[Keys.PILL_Y] ?: 260,
    )
  }

  private val _isOverlayRunning = MutableStateFlow(false)
  val isOverlayRunning: StateFlow<Boolean> = _isOverlayRunning.asStateFlow()

  private val _isAccessibilityConnected = MutableStateFlow(false)
  val isAccessibilityConnected: StateFlow<Boolean> = _isAccessibilityConnected.asStateFlow()

  private val _lastTelemetry = MutableStateFlow<SwipeTelemetry?>(null)
  val lastTelemetry: StateFlow<SwipeTelemetry?> = _lastTelemetry.asStateFlow()

  private val _pulseTriggerEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
  val pulseTriggerEvents: SharedFlow<Unit> = _pulseTriggerEvents.asSharedFlow()

  fun setOverlayRunning(running: Boolean) { _isOverlayRunning.value = running }
  fun setAccessibilityConnected(connected: Boolean) { _isAccessibilityConnected.value = connected }
  fun recordTelemetry(telemetry: SwipeTelemetry) { _lastTelemetry.value = telemetry }
  fun emitManualPulseTrigger() { _pulseTriggerEvents.tryEmit(Unit) }

  fun applyPreset(preset: SensitivityPreset) {
    scope.launch {
      context.overlayDataStore.edit { prefs ->
        prefs[Keys.PRESET] = preset.name
        if (preset != SensitivityPreset.CUSTOM) {
          prefs[Keys.RADIUS_DP] = preset.radiusDp
          prefs[Keys.PULL_DISTANCE_PX] = preset.pullDistancePx
          prefs[Keys.PULL_DURATION_MS] = preset.pullDurationMs
        }
      }
    }
  }

  fun updateRadius(radiusDp: Float) {
    scope.launch {
      context.overlayDataStore.edit { prefs ->
        prefs[Keys.RADIUS_DP] = radiusDp.coerceIn(24f, 76f)
        prefs[Keys.PRESET] = SensitivityPreset.CUSTOM.name
      }
    }
  }

  fun updatePullDistance(distancePx: Float) {
    scope.launch {
      context.overlayDataStore.edit { prefs ->
        prefs[Keys.PULL_DISTANCE_PX] = distancePx.coerceIn(60f, 520f)
        prefs[Keys.PRESET] = SensitivityPreset.CUSTOM.name
      }
    }
  }

  fun updatePullDuration(durationMs: Long) {
    scope.launch {
      context.overlayDataStore.edit { prefs ->
        prefs[Keys.PULL_DURATION_MS] = durationMs.coerceIn(80L, 550L)
        prefs[Keys.PRESET] = SensitivityPreset.CUSTOM.name
      }
    }
  }

  fun updateOpacity(opacity: Float) {
    scope.launch {
      context.overlayDataStore.edit { prefs ->
        prefs[Keys.OPACITY] = opacity.coerceIn(0.25f, 0.98f)
      }
    }
  }

  fun updateTriggerMode(mode: TriggerMode) {
    scope.launch {
      context.overlayDataStore.edit { prefs -> prefs[Keys.TRIGGER_MODE] = mode.name }
    }
  }

  fun updatePositionLocked(locked: Boolean) {
    scope.launch {
      context.overlayDataStore.edit { prefs -> prefs[Keys.LOCKED] = locked }
    }
  }

  fun updateMarkerPosition(x: Int, y: Int) {
    scope.launch {
      context.overlayDataStore.edit { prefs ->
        prefs[Keys.MARKER_X] = x
        prefs[Keys.MARKER_Y] = y
      }
    }
  }

  fun updatePillPosition(x: Int, y: Int) {
    scope.launch {
      context.overlayDataStore.edit { prefs ->
        prefs[Keys.PILL_X] = x
        prefs[Keys.PILL_Y] = y
      }
    }
  }

  companion object {
    @Volatile
    private var INSTANCE: OverlayConfigRepository? = null
    fun getInstance(context: Context): OverlayConfigRepository {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: OverlayConfigRepository(context.applicationContext).also { INSTANCE = it }
      }
    }
  }
}
