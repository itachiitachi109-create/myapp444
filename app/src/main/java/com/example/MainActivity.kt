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
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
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
    private var xInput: EditText? = null
    private var yInput: EditText? = null
    private lateinit var coordsLabel: TextView
    private lateinit var statusText: TextView

    private val minCircleDp = 48
    private val maxCircleDp = 120
    private val minDurationMs = 40L
    private val maxDurationMs = 300L
    private val stepDurationMs = 10L
    private val minLiftPercent = 15
    private val maxLiftPercent = 45

    private var circleSizeDp = 72
    private var liftDurationMs = 95L
    private var liftDistancePercent = 32
    private var overlayX = 140
    private var overlayY = 320
    private var isOverlayLocked = false

    private val mainHandler = Handler(Looper.getMainLooper())
    private var isHoldingLift = false
    private var isDispatchInFlight = false
    private var holdTouchX = 0f
    private var holdTouchY = 0f

    private val continuousLiftRunnable = object : Runnable {
        override fun run() {
            if (!isHoldingLift) {
                mainHandler.removeCallbacks(this)
                return
            }
            if (!isDispatchInFlight) {
                triggerAimLift(holdTouchX, holdTouchY)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(40, 32, 40, 32)
            setBackgroundColor(Color.parseColor("#0A0B10"))
        }

        val title = TextView(this).apply {
            text = "DragPulse"
            textSize = 24f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        statusText = TextView(this).apply {
            text = "حالة التراكب: متوقف"
            textSize = 14f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 6)
        }

        coordsLabel = TextView(this).apply {
            text = "إحداثيات الدائرة الحالية: X=${overlayX} | Y=${overlayY}"
            textSize = 13f
            setTextColor(Color.CYAN)
            gravity = Gravity.CENTER
            setPadding(0, 2, 0, 8)
        }

        val coordsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 2, 0, 8)
        }

        val editX = EditText(this).apply {
            hint = "X"
            setText(overlayX.toString())
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_SIGNED
            width = dpToPx(85)
        }

        val editY = EditText(this).apply {
            hint = "Y"
            setText(overlayY.toString())
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_SIGNED
            width = dpToPx(85)
        }

        val applyCoordsBtn = Button(this).apply {
            text = "تطبيق X/Y"
            setOnClickListener {
                val parsedX = editX.text.toString().trim().toIntOrNull()
                val parsedY = editY.text.toString().trim().toIntOrNull()
                if (parsedX == null || parsedY == null) {
                    Toast.makeText(this@MainActivity, "أدخل أرقاماً صحيحة لـ X و Y", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                applyOverlayCoordinates(parsedX, parsedY)
                Toast.makeText(this@MainActivity, "تم نقل الدائرة إلى X=$overlayX, Y=$overlayY", Toast.LENGTH_SHORT).show()
            }
        }

        xInput = editX
        yInput = editY
        coordsRow.addView(editX)
        coordsRow.addView(editY)
        coordsRow.addView(applyCoordsBtn)

        val sizeLabel = TextView(this).apply {
            text = "حجم الدائرة: ${circleSizeDp}dp"
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(0, 4, 0, 2)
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

        val distanceLabel = TextView(this).apply {
            text = "مسافة الرفع: ${liftDistancePercent}%"
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(0, 6, 0, 2)
        }

        val distanceSeekBar = SeekBar(this).apply {
            max = maxLiftPercent - minLiftPercent
            progress = (liftDistancePercent - minLiftPercent).coerceIn(0, max)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    liftDistancePercent = minLiftPercent + progress
                    distanceLabel.text = "مسافة الرفع: ${liftDistancePercent}%"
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
            setPadding(0, 6, 0, 2)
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
            setPadding(0, 2, 0, 8)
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
                stopContinuousLift("تم التوقف")
                isOverlayLocked = !isOverlayLocked
                updateLockUi()
                val msg = if (isOverlayLocked) {
                    "تم قفل الدائرة في إحداثياتها (X=$overlayX, Y=$overlayY)"
                } else {
                    "تم فتح الدائرة؛ يمكنك سحبها أو تغيير إحداثياتها"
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
        layout.addView(coordsLabel)
        layout.addView(coordsRow)
        layout.addView(sizeLabel)
        layout.addView(sizeSeekBar)
        layout.addView(distanceLabel)
        layout.addView(distanceSeekBar)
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

    private fun refreshCoordinatesUi(updateInputs: Boolean = true) {
        coordsLabel.text = "إحداثيات الدائرة الحالية: X=${overlayX} | Y=${overlayY}"
        if (updateInputs) {
            xInput?.setText(overlayX.toString())
            yInput?.setText(overlayY.toString())
        }
    }

    private fun applyOverlayCoordinates(newX: Int, newY: Int, updateInputs: Boolean = true) {
        val metrics = resources.displayMetrics
        val btnPx = dpToPx(circleSizeDp)
        val maxX = (metrics.widthPixels - btnPx).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - btnPx).coerceAtLeast(0)
        overlayX = newX.coerceIn(0, maxX)
        overlayY = newY.coerceIn(0, maxY)
        refreshCoordinatesUi(updateInputs)

        val btn = overlayView ?: return
        val wm = windowManager ?: return
        val params = overlayParams ?: return
        params.x = overlayX
        params.y = overlayY
        try {
            wm.updateViewLayout(btn, params)
        } catch (_: Exception) {
        }
    }

    private fun startContinuousLift(x: Float, y: Float) {
        holdTouchX = x
        holdTouchY = y
        isHoldingLift = true
        mainHandler.removeCallbacks(continuousLiftRunnable)
        mainHandler.post(continuousLiftRunnable)
    }

    private fun stopContinuousLift(reasonText: String = "تم التوقف بعد نزع الإصبع") {
        isHoldingLift = false
        isDispatchInFlight = false
        mainHandler.removeCallbacks(continuousLiftRunnable)
        mainHandler.removeCallbacksAndMessages(null)
        if (overlayView != null) {
            statusText.text = "حالة التراكب: $reasonText"
        }
    }

    private fun updateLockUi() {
        lockButton?.text = if (isOverlayLocked) "فتح مكان الزر" else "قفل مكان الزر"
        if (overlayView != null) {
            val stateText = if (isOverlayLocked) "مقفل" else "مفتوح"
            statusText.text = "حالة التراكب: نشط ($stateText | X=$overlayX, Y=$overlayY)"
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
        applyOverlayCoordinates(overlayX, overlayY, updateInputs = false)
        try {
            wm.updateViewLayout(btn, params)
        } catch (_: Exception) {
        }
    }

    private fun scheduleNextIfHolding() {
        mainHandler.removeCallbacks(continuousLiftRunnable)
        if (!isHoldingLift) return
        val stepDelay = liftDurationMs.coerceAtLeast(30L)
        mainHandler.postDelayed(continuousLiftRunnable, stepDelay)
    }

    private fun triggerAimLift(centerX: Float, centerY: Float) {
        if (!isHoldingLift) return

        if (!GestureDispatchService.isEnabledInSettings(this)) {
            stopContinuousLift("فعّل DragPulse في إمكانية الوصول")
            return
        }
        if (!GestureDispatchService.isConnected()) {
            stopContinuousLift("أعد تفعيل الخدمة في Accessibility")
            return
        }

        val metrics = resources.displayMetrics
        val startX = centerX.coerceIn(50f, metrics.widthPixels - 50f)
        val startY = centerY.coerceIn(220f, metrics.heightPixels - 80f)
        val distancePx = metrics.heightPixels * (liftDistancePercent / 100f)

        isDispatchInFlight = true
        scheduleNextIfHolding()

        val sent = GestureDispatchService.dispatchUpwardSwipe(
            startX = startX,
            startY = startY,
            distancePx = distancePx,
            durationMs = liftDurationMs
        ) { success ->
            runOnUiThread {
                isDispatchInFlight = false
                if (!isHoldingLift) {
                    mainHandler.removeCallbacks(continuousLiftRunnable)
                    statusText.text = "حالة التراكب: متوقف (تم نزع الإصبع)"
                } else {
                    statusText.text = if (success) {
                        "حالة السحب: رفع متواصل (${liftDistancePercent}% | ${liftDurationMs}ms)"
                    } else {
                        "حالة السحب: فشل تنفيذ الإيماءة"
                    }
                    scheduleNextIfHolding()
                }
            }
        }

        if (!sent) {
            stopContinuousLift("تعذر إرسال السحب")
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
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH

        val params = WindowManager.LayoutParams(
            pxSize,
            pxSize,
            type,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = overlayX
            y = overlayY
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
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        isDragging = false
                        startContinuousLift(event.rawX, event.rawY)
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - initialTouchX
                        val dy = event.rawY - initialTouchY
                        if (!isOverlayLocked && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                            isDragging = true
                            stopContinuousLift("جاري تحريك الزر")
                            applyOverlayCoordinates(initialX + dx.toInt(), initialY + dy.toInt(), updateInputs = true)
                        } else {
                            holdTouchX = event.rawX
                            holdTouchY = event.rawY
                        }
                        true
                    }
                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_CANCEL,
                    MotionEvent.ACTION_OUTSIDE -> {
                        stopContinuousLift("تم نزع الإصبع")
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
        refreshCoordinatesUi(updateInputs = true)
        updateLockUi()
    }

    private fun hideFloatingOverlay() {
        stopContinuousLift("متوقف")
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
