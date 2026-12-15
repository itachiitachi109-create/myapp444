package com.example

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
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

        val status = TextView(this).apply {
            text = "إدارة الصلاحيات وخدمة التراكب"
            textSize = 15f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 28)
        }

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
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "فعّل العرض فوق التطبيقات الأخرى أولاً", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                try {
                    val serviceClass = Class.forName("com.example.service.GestureDispatchService")
                    val intent = Intent(this@MainActivity, serviceClass).apply {
                        action = "ACTION_SHOW_OVERLAY"
                    }
                    startService(intent)
                    status.text = "حالة التراكب: تم إرسال أمر التشغيل"
                } catch (e: Exception) {
                    status.text = "تعذر تشغيل الخدمة: ${e.localizedMessage}"
                }
            }
        }

        val stopOverlayBtn = Button(this).apply {
            text = "إيقاف خدمة التراكب"
            setOnClickListener {
                try {
                    val serviceClass = Class.forName("com.example.service.GestureDispatchService")
                    val intent = Intent(this@MainActivity, serviceClass).apply {
                        action = "ACTION_HIDE_OVERLAY"
                    }
                    startService(intent)
                    status.text = "حالة التراكب: تم إرسال أمر الإيقاف"
                } catch (e: Exception) {
                    status.text = "تعذر إيقاف الخدمة: ${e.localizedMessage}"
                }
            }
        }

        layout.addView(title)
        layout.addView(status)
        layout.addView(overlayPermBtn)
        layout.addView(accessibilityBtn)
        layout.addView(startOverlayBtn)
        layout.addView(stopOverlayBtn)
        setContentView(layout)
    }
}
