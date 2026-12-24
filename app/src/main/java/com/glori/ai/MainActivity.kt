package com.glori.ai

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
import com.glori.ai.service.GloriOverlayService

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#040711"))
            setPadding(60, 60, 60, 60)
        }

        val title = TextView(this).apply {
            text = "GLORI 2.5D CORE"
            textSize = 24f
            setTextColor(Color.parseColor("#00F5FF"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 40)
        }

        val status = TextView(this).apply {
            text = "Status: Ready"
            textSize = 14f
            setTextColor(Color.parseColor("#90E0EF"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 60)
        }

        val startBtn = Button(this).apply {
            text = "ACTIVATE FLOATING ORB"
            setBackgroundColor(Color.parseColor("#00B4D8"))
            setTextColor(Color.BLACK)
            setOnClickListener {
                try {
                    if (!Settings.canDrawOverlays(this@MainActivity)) {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                        startActivity(intent)
                        status.text = "Status: Turn ON 'Appear on top' and tap again"
                    } else {
                        val serviceIntent = Intent(this@MainActivity, GloriOverlayService::class.java)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            startForegroundService(serviceIntent)
                        } else {
                            startService(serviceIntent)
                        }
                        status.text = "Status: Orb Activated! Press Home button"
                    }
                } catch (e: Exception) {
                    status.text = "Error: ${e.javaClass.simpleName} - ${e.message}"
                    Toast.makeText(this@MainActivity, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }

        val stopBtn = Button(this).apply {
            text = "STOP ORB"
            setOnClickListener {
                try {
                    stopService(Intent(this@MainActivity, GloriOverlayService::class.java))
                    status.text = "Status: Orb Stopped"
                } catch (e: Exception) {
                    status.text = "Error: ${e.message}"
                }
            }
        }

        layout.addView(title)
        layout.addView(status)
        layout.addView(startBtn)
        layout.addView(stopBtn)
        setContentView(layout)
    }
}
