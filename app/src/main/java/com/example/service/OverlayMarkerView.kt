package com.example.service

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.example.model.OverlayConfig
import com.example.model.TriggerMode
import kotlin.math.hypot
import kotlin.math.roundToInt

@SuppressLint("ViewConstructor")
class OverlayMarkerView(
  context: Context,
  private val onDragDelta: (dx: Int, dy: Int) -> Unit,
  private val onDragFinished: () -> Unit,
  private val onMarkerTapped: () -> Unit,
) : View(context) {

  private val density = resources.displayMetrics.density
  private var config = OverlayConfig()
  private var swipeProgress = 0f
  private var isSwiping = false
  private var swipeAnimator: ValueAnimator? = null
  private var initialTouchX = 0f
  private var initialTouchY = 0f
  private var lastTouchX = 0f
  private var lastTouchY = 0f
  private var movedDuringTouch = false
  private val trailHeadroomPx = (240f * density).roundToInt()

  private val outerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val outerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.6f * density }
  private val innerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * density }
  private val crosshairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f * density; strokeCap = Paint.Cap.ROUND }
  private val centerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val previewLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = 1.8f * density
    pathEffect = DashPathEffect(floatArrayOf(6f * density, 5f * density), 0f)
  }
  private val activeTrailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4.5f * density; strokeCap = Paint.Cap.ROUND }
  private val pulseOrbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val shockwavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f * density }
  private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f * density; textAlign = Paint.Align.CENTER; isFakeBoldText = true }

  val radiusPx: Float get() = config.circleRadiusDp * density
  val desiredWidthPx: Int get() = maxOf((radiusPx * 2f + 44f * density).roundToInt(), (132f * density).roundToInt())
  val desiredHeightPx: Int get() = (radiusPx * 2f + 32f * density).roundToInt() + trailHeadroomPx
  val anchorCenterX: Float get() = desiredWidthPx / 2f
  val anchorCenterY: Float get() = desiredHeightPx - radiusPx - 16f * density

  fun updateConfig(newConfig: OverlayConfig) {
    config = newConfig
    requestLayout()
    invalidate()
  }

  fun playSwipeAnimation(durationMs: Long) {
    swipeAnimator?.cancel()
    isSwiping = true
    swipeProgress = 0f
    swipeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
      duration = durationMs.coerceIn(90L, 600L)
      interpolator = DecelerateInterpolator(1.4f)
      addUpdateListener { anim ->
        swipeProgress = anim.animatedValue as Float
        invalidate()
      }
      addListener(object : android.animation.AnimatorListenerAdapter() {
        override fun onAnimationEnd(animation: android.animation.Animator) {
          isSwiping = false
          swipeProgress = 0f
          invalidate()
        }
      })
      start()
    }
  }

  override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
    setMeasuredDimension(desiredWidthPx, desiredHeightPx)
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val cx = anchorCenterX
    val cy = anchorCenterY
    val r = radiusPx
    val alphaByte = (config.markerOpacity * 255).roundToInt().coerceIn(55, 250)
    val crimson = Color.rgb(255, 42, 75)
    val cyan = Color.rgb(0, 229, 255)
    val amber = Color.rgb(255, 176, 32)
    val accentColor = if (config.isPositionLocked) amber else crimson

    val visualPullDist = (config.pullDistancePx * 0.55f).coerceIn(36f * density, trailHeadroomPx - 14f * density)
    val previewTopY = (cy - visualPullDist).coerceAtLeast(16f * density)

    previewLinePaint.color = Color.argb((alphaByte * 0.72f).roundToInt(), 0, 229, 255)
    canvas.drawLine(cx, cy - r * 0.35f, cx, previewTopY, previewLinePaint)

    val arrowSize = 6f * density
    val arrowPath = Path().apply {
      moveTo(cx, previewTopY - 3f * density)
      lineTo(cx - arrowSize, previewTopY + arrowSize)
      moveTo(cx, previewTopY - 3f * density)
      lineTo(cx + arrowSize, previewTopY + arrowSize)
    }
    outerRingPaint.color = Color.argb((alphaByte * 0.85f).roundToInt(), 0, 229, 255)
    outerRingPaint.strokeWidth = 1.6f * density
    canvas.drawPath(arrowPath, outerRingPaint)

    labelPaint.color = Color.argb((alphaByte * 0.9f).roundToInt(), 0, 229, 255)
            canvas.drawText("${config.pullDistancePx.roundToInt()}px", cx, previewTopY - 12f * density, labelPaint)
    }
}
