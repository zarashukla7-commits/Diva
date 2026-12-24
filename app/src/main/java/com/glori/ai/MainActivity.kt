package com.glori.ai

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.glori.ai.service.GloriOverlayService

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("glori_prefs", Context.MODE_PRIVATE)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#040711"))
            setPadding(60, 60, 60, 60)
        }

        val title = TextView(this).apply {
            text = "GLORI AI CORE"
            textSize = 24f
            setTextColor(Color.parseColor("#00F5FF"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 20)
        }

        val status = TextView(this).apply {
            text = "Tap orb to talk (Maps, Apps, Gemini)"
            textSize = 13f
            setTextColor(Color.parseColor("#90E0EF"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 30)
        }

        val apiKeyInput = EditText(this).apply {
            hint = "Paste Gemini API Key (optional for maps/apps)"
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            setText(prefs.getString("gemini_key", ""))
            setPadding(20, 20, 20, 20)
        }

        val saveKeyBtn = Button(this).apply {
            text = "SAVE API KEY"
            setOnClickListener {
                prefs.edit().putString("gemini_key", apiKeyInput.text.toString().trim()).apply()
                Toast.makeText(this@MainActivity, "Key Saved!", Toast.LENGTH_SHORT).show()
            }
        }

        val startBtn = Button(this).apply {
            text = "ACTIVATE VOICE ORB"
            setBackgroundColor(Color.parseColor("#00B4D8"))
            setTextColor(Color.BLACK)
            setOnClickListener {
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 101)
                    status.text = "Allow Mic permission and tap again"
                    return@setOnClickListener
                }
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                    status.text = "Turn ON 'Appear on top' and tap again"
                    return@setOnClickListener
                }
                val serviceIntent = Intent(this@MainActivity, GloriOverlayService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent)
                } else {
                    startService(serviceIntent)
                }
                status.text = "Orb Active! Tap the orb & speak"
            }
        }

        val stopBtn = Button(this).apply {
            text = "STOP ORB"
            setOnClickListener {
                stopService(Intent(this@MainActivity, GloriOverlayService::class.java))
                status.text = "Orb Stopped"
            }
        }

        layout.addView(title)
        layout.addView(status)
        layout.addView(apiKeyInput)
        layout.addView(saveKeyBtn)
        layout.addView(startBtn)
        layout.addView(stopBtn)
        setContentView(layout)
    }
}
