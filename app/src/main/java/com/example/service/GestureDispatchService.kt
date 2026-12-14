package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Path
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import com.example.data.OverlayConfigRepository
import java.lang.ref.WeakReference

class GestureDispatchService : AccessibilityService() {

  override fun onServiceConnected() {
    super.onServiceConnected()
    activeInstance = WeakReference(this)
    OverlayConfigRepository.getInstance(this).setAccessibilityConnected(true)
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
  override fun onInterrupt() {}

  override fun onUnbind(intent: android.content.Intent?): Boolean {
    activeInstance = null
    OverlayConfigRepository.getInstance(this).setAccessibilityConnected(false)
    return super.onUnbind(intent)
  }

  override fun onDestroy() {
    activeInstance = null
    OverlayConfigRepository.getInstance(this).setAccessibilityConnected(false)
    super.onDestroy()
  }

  private fun performUpwardSwipe(
    startX: Float,
    startY: Float,
    distancePx: Float,
    durationMs: Long,
    onResult: (Boolean) -> Unit,
  ) {
    val safeStartX = startX.coerceAtLeast(8f)
    val safeStartY = startY.coerceAtLeast(32f)
    val endY = (safeStartY - distancePx).coerceAtLeast(16f)
    val midY = safeStartY - ((safeStartY - endY) * 0.55f)

    val swipePath = Path().apply {
      moveTo(safeStartX, safeStartY)
      quadTo(safeStartX + 4f, midY, safeStartX, endY)
    }

    val clampedDuration = durationMs.coerceIn(50L, 1000L)
    val stroke = GestureDescription.StrokeDescription(swipePath, 0L, clampedDuration)
    val gesture = GestureDescription.Builder().addStroke(stroke).build()

    val dispatched = dispatchGesture(
      gesture,
      object : GestureResultCallback() {
        override fun onCompleted(gestureDescription: GestureDescription?) { onResult(true) }
        override fun onCancelled(gestureDescription: GestureDescription?) { onResult(false) }
      },
      null,
    )
    if (!dispatched) onResult(false)
  }

  companion object {
    @Volatile
    private var activeInstance: WeakReference<GestureDispatchService>? = null

    fun isConnected(): Boolean = activeInstance?.get() != null

    fun isEnabledInSettings(context: Context): Boolean {
      if (isConnected()) return true
      val expectedComponent = ComponentName(context, GestureDispatchService::class.java)
      val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
      ) ?: return false
      val splitter = TextUtils.SimpleStringSplitter(':')
      splitter.setString(enabledServices)
      while (splitter.hasNext()) {
        if (ComponentName.unflattenFromString(splitter.next()) == expectedComponent) return true
      }
      return false
    }

    fun dispatchUpwardSwipe(
      startX: Float,
      startY: Float,
      distancePx: Float,
      durationMs: Long,
      onResult: (Boolean) -> Unit,
    ): Boolean {
      val service = activeInstance?.get() ?: return false
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
      service.performUpwardSwipe(startX, startY, distancePx, durationMs, onResult)
      return true
    }
  }
}
