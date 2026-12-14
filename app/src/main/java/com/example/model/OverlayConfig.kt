package com.example.model

enum class SensitivityPreset(
  val label: String,
  val radiusDp: Float,
  val pullDistancePx: Float,
  val pullDurationMs: Long,
) {
  LIGHT("Light", 34f, 150f, 150L),
  MEDIUM("Medium", 42f, 260f, 210L),
  STRONG("Strong", 50f, 390f, 270L),
  CUSTOM("Custom", 42f, 260f, 210L),
}

enum class TriggerMode(val title: String) {
  TAP_MARKER("Tap Marker"),
  FLOATING_PILL("Quick Pill"),
}

data class OverlayConfig(
  val circleRadiusDp: Float = SensitivityPreset.MEDIUM.radiusDp,
  val pullDistancePx: Float = SensitivityPreset.MEDIUM.pullDistancePx,
  val pullDurationMs: Long = SensitivityPreset.MEDIUM.pullDurationMs,
  val markerOpacity: Float = 0.78f,
  val preset: SensitivityPreset = SensitivityPreset.MEDIUM,
  val triggerMode: TriggerMode = TriggerMode.TAP_MARKER,
  val isPositionLocked: Boolean = false,
  val markerX: Int = 540,
  val markerY: Int = 1150,
  val pillX: Int = 60,
  val pillY: Int = 260,
) {
  val velocityPxPerSec: Int
    get() = if (pullDurationMs > 0L) ((pullDistancePx / pullDurationMs) * 1000f).toInt() else 0
}

data class SwipeTelemetry(
  val startX: Float,
  val startY: Float,
  val endY: Float,
  val distancePx: Float,
  val durationMs: Long,
  val dispatchedToSystem: Boolean,
  val timestampMs: Long = System.currentTimeMillis(),
) {
  val velocityPxPerSec: Int
    get() = if (durationMs > 0L) ((distancePx / durationMs) * 1000f).toInt() else 0
}
