package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.example.service.GestureDispatchService
import kotlin.math.abs

class MainActivity : Activity() {

    private var windowManager: WindowManager? = null
    private var overlayView: Button? = null
    private var overlayParams: WindowManager.LayoutParams? = null
    private var lockButton: Button? = null
    private lateinit var statusText: TextView

    private val minCircleDp = 48
    private val maxCircleDp = 120
    private val minDurationMs = 40L
    private val maxDurationMs = 300L
    private val stepDurationMs = 10L

    private val liftDistanceRatio = 0.25f
    private var circleSizeDp = 72
    private var liftDurationMs = 95L
    private var isOverlayLocked = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            setBackgroundColor(Color.parseColor("#0A0B10"))
        }

        val title = TextView(this).apply {
            text = "DragPulse"
            textSize = 26f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        statusText = TextView(this).apply {
            text = "حالة التراكب: متوقف"
            textSize = 15f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 18)
        }

        val sizeLabel = TextView(this).apply {
            text = "حجم الدائرة: ${circleSizeDp}dp"
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(0, 6, 0, 4)
        }

        val sizeSeekBar = SeekBar(this).apply {
            max = maxCircleDp - minCircleDp
            progress = (circleSizeDp - minCircleDp).coerceIn(0, max)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    circleSizeDp = minCircleDp + progress
                    sizeLabel.text = "حجم الدائرة: ${circleSizeDp}dp"
                    updateOverlayButtonSize()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }

        val speedLabel = TextView(this).apply {
            text = "سرعة رفع الإيم: ${liftDurationMs}ms"
            textSize = 14f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 4)
        }

        lateinit var speedSeekBar: SeekBar

        fun syncSpeedUi() {
            liftDurationMs = liftDurationMs.coerceIn(minDurationMs, maxDurationMs)
            speedSeekBar.progress = (liftDurationMs - minDurationMs).toInt()
            speedLabel.text = "سرعة رفع الإيم: ${liftDurationMs}ms"
        }

        speedSeekBar = SeekBar(this).apply {
            max = (maxDurationMs - minDurationMs).toInt()
            progress = (liftDurationMs - minDurationMs).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    liftDurationMs = minDurationMs + progress
                    speedLabel.text = "سرعة رفع الإيم: ${liftDurationMs}ms"
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }

        val speedStepRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 10)
        }

        val decreaseBtn = Button(this).apply {
            text = "- تنزيل (${stepDurationMs}ms)"
            setOnClickListener {
                liftDurationMs -= stepDurationMs
                syncSpeedUi()
            }
        }

        val increaseBtn = Button(this).apply {
            text = "+ رفع (${stepDurationMs}ms)"
            setOnClickListener {
                liftDurationMs += stepDurationMs
                syncSpeedUi()
            }
        }

        speedStepRow.addView(decreaseBtn)
        speedStepRow.addView(increaseBtn)

        val lockBtn = Button(this).apply {
            text = "قفل مكان الزر"
            setOnClickListener {
                isOverlayLocked = !isOverlayLocked
                updateLockUi()
                val msg = if (isOverlayLocked) {
                    "تم قفل مكان الزر"
                } else {
                    "تم فتح مكان الزر للسحب"
                }
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
            }
        }
        lockButton = lockBtn

        val overlayPermBtn = Button(this).apply {
            text = "العرض فوق التطبيقات الأخرى"
            setOnClickListener {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }

        val accessibilityBtn = Button(this).apply {
            text = "إمكانية الوصول (Accessibility)"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val startOverlayBtn = Button(this).apply {
            text = "تشغيل خدمة التراكب"
            setOnClickListener {
                showFloatingOverlay()
            }
        }

        val stopOverlayBtn = Button(this).apply {
            text = "إيقاف خدمة التراكب"
            setOnClickListener {
                hideFloatingOverlay()
            }
        }

        layout.addView(title)
        layout.addView(statusText)
        layout.addView(sizeLabel)
        layout.addView(sizeSeekBar)
        layout.addView(speedLabel)
        layout.addView(speedSeekBar)
        layout.addView(speedStepRow)
        layout.addView(lockBtn)
        layout.addView(overlayPermBtn)
        layout.addView(accessibilityBtn)
        layout.addView(startOverlayBtn)
        layout.addView(stopOverlayBtn)
        setContentView(layout)
        updateLockUi()
    }

    private fun updateLockUi() {
        lockButton?.text = if (isOverlayLocked) "فتح مكان الزر" else "قفل مكان الزر"
        if (overlayView != null) {
            val stateText = if (isOverlayLocked) "مقفل" else "مفتوح"
            statusText.text = "حالة التراكب: نشط ($stateText | ${circleSizeDp}dp | ${liftDurationMs}ms)"
        }
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }

    private fun updateOverlayButtonSize() {
        val btn = overlayView ?: return
        val wm = windowManager ?: return
        val params = overlayParams ?: return
        val px = dpToPx(circleSizeDp)
        params.width = px
        params.height = px
        try {
            wm.updateViewLayout(btn, params)
        } catch (_: Exception) {
        }
    }

    private fun triggerAimLift(centerX: Float, centerY: Float) {
        if (!GestureDispatchService.isEnabledInSettings(this)) {
            Toast.makeText(this, "فعّل DragPulse في إمكانية الوصول أولاً", Toast.LENGTH_SHORT).show()
            return
        }
        if (!GestureDispatchService.isConnected()) {
            Toast.makeText(this, "الخدمة غير متصلة بعد، أعد تفعيلها في Accessibility", Toast.LENGTH_SHORT).show()
            return
        }

        val metrics = resources.displayMetrics
        val startX = centerX.coerceIn(50f, metrics.widthPixels - 50f)
        val startY = centerY.coerceIn(150f, metrics.heightPixels - 100f)
        val distancePx = metrics.heightPixels * liftDistanceRatio

        val sent = GestureDispatchService.dispatchUpwardSwipe(
            startX = startX,
            startY = startY,
            distancePx = distancePx,
            durationMs = liftDurationMs
        ) { success ->
            runOnUiThread {
                statusText.text = if (success) {
                    "حالة السحب: تم تنفيذ الرفع (${liftDurationMs}ms)"
                } else {
                    "حالة السحب: فشل تنفيذ الإيماءة"
                }
            }
        }

        if (!sent) {
            Toast.makeText(this, "تعذر إرسال السحب (تحقق من إصدار Android أو الخدمة)", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showFloatingOverlay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "فعّل العرض فوق التطبيقات الأخرى أولاً", Toast.LENGTH_SHORT).show()
            return
        }

        if (overlayView != null) {
            statusText.text = "حالة التراكب: يعمل بالفعل"
            return
        }

        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val pxSize = dpToPx(circleSizeDp)
        val params = WindowManager.LayoutParams(
            pxSize,
            pxSize,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 140
            y = 320
        }

        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop

        val btn = Button(this).apply {
            text = "AIM ↑"
            textSize = 12f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 0)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E53935"))
            }

            var initialX = 0
            var initialY = 0
            var initialTouchX = 0f
            var initialTouchY = 0f
            var isDragging = false

            setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        isDragging = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - initialTouchX
                        val dy = event.rawY - initialTouchY
                        if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                            if (!isOverlayLocked) {
                                isDragging = true
                                params.x = initialX + dx.toInt()
                                params.y = initialY + dy.toInt()
                                wm.updateViewLayout(v, params)
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!isDragging) {
                            triggerAimLift(event.rawX, event.rawY)
                        }
                        true
                    }
                    else -> false
                }
            }
        }

        wm.addView(btn, params)
        windowManager = wm
        overlayView = btn
        overlayParams = params
        updateLockUi()
    }

    private fun hideFloatingOverlay() {
        val view: View? = overlayView
        val wm = windowManager
        if (view != null && wm != null) {
            try {
                wm.removeView(view)
            } catch (_: Exception) {
            }
        }
        overlayView = null
        overlayParams = null
        statusText.text = "حالة التراكب: متوقف"
    }

    override fun onDestroy() {
        hideFloatingOverlay()
        super.onDestroy()
    }
}
