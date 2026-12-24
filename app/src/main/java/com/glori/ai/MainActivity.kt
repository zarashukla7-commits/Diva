package com.glori.ai

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.glori.ai.service.GloriOverlayService

class MainActivity : Activity() {

    private lateinit var statusView: TextView
    private var currentMood = "HAPPY"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("glori_prefs", Context.MODE_PRIVATE)
        currentMood = prefs.getString("glori_mood", "HAPPY") ?: "HAPPY"

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#040711"))
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(48, 64, 48, 64)
        }

        // Header
        val title = TextView(this).apply {
            text = "GLORI AI // COMMAND CENTER"
            textSize = 20f
            setTextColor(Color.parseColor("#00F5FF"))
            gravity = Gravity.CENTER
            letterSpacing = 0.12f
        }

        statusView = TextView(this).apply {
            text = "SYSTEM ONLINE • MOOD: $currentMood"
            textSize = 12f
            setTextColor(Color.parseColor("#90E0EF"))
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 32)
        }

        // Card 1: API Key
        val apiCard = makeCard().apply {
            addView(sectionLabel("GEMINI BRAIN API KEY"))
            val apiInput = EditText(this@MainActivity).apply {
                hint = "Paste Gemini API Key here"
                setHintTextColor(Color.parseColor("#64748B"))
                setTextColor(Color.WHITE)
                setText(prefs.getString("gemini_key", ""))
                setBackgroundColor(Color.parseColor("#0F172A"))
                setPadding(28, 24, 28, 24)
            }
            val saveBtn = makeButton("SAVE API KEY", "#0EA5E9", "#000000") {
                prefs.edit().putString("gemini_key", apiInput.text.toString().trim()).apply()
                Toast.makeText(this@MainActivity, "API Key Saved!", Toast.LENGTH_SHORT).show()
                updateStatus("KEY SAVED • READY")
            }
            addView(apiInput, matchWrap(0, 16, 0, 16))
            addView(saveBtn, matchWrap(0, 0, 0, 0))
        }

        // Card 2: Mood / Emotion Switcher
        val moodCard = makeCard().apply {
            addView(sectionLabel("EMOTION / MOOD MODE"))
            val moodRow = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            val happyBtn = makeMoodButton("😄 Happy", "#22C55E") { setMood("HAPPY", prefs) }
            val angryBtn = makeMoodButton("😡 Angry", "#EF4444") { setMood("ANGRY", prefs) }
            val sadBtn = makeMoodButton("😢 Sad", "#3B82F6") { setMood("SAD", prefs) }

            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(6, 12, 6, 0)
            }
            moodRow.addView(happyBtn, lp)
            moodRow.addView(angryBtn, lp)
            moodRow.addView(sadBtn, lp)
            addView(moodRow)
        }

        // Card 3: Quick Actions (Map / YouTube / WhatsApp)
        val quickCard = makeCard().apply {
            addView(sectionLabel("QUICK LAUNCH"))
            val quickRow = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            val mapBtn = makeMoodButton("🗺 Map", "#06B6D4") { openMaps() }
            val ytBtn = makeMoodButton("▶ YT", "#F43F5E") { openApp("com.google.android.youtube", "YouTube") }
            val waBtn = makeMoodButton("💬 WA", "#10B981") { openApp("com.whatsapp", "WhatsApp") }

            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(6, 12, 6, 0)
            }
            quickRow.addView(mapBtn, lp)
            quickRow.addView(ytBtn, lp)
            quickRow.addView(waBtn, lp)
            addView(quickRow)
        }

        // Main Action Buttons
        val startBtn = makeButton("ACTIVATE VOICE ORB", "#00F5FF", "#040711") {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 101)
                updateStatus("ALLOW MIC PERMISSION & TAP AGAIN")
                return@makeButton
            }
            if (!Settings.canDrawOverlays(this)) {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
                updateStatus("TURN ON 'APPEAR ON TOP' & TAP AGAIN")
                return@makeButton
            }
            val serviceIntent = Intent(this, GloriOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
            updateStatus("ORB ACTIVE • MOOD: $currentMood")
        }

        val stopBtn = makeButton("STOP / SLEEP ORB", "#1E293B", "#FF6B6B") {
            stopService(Intent(this, GloriOverlayService::class.java))
            updateStatus("ORB STOPPED")
        }

        root.addView(title)
        root.addView(statusView)
        root.addView(apiCard, matchWrap(0, 0, 0, 24))
        root.addView(moodCard, matchWrap(0, 0, 0, 24))
        root.addView(quickCard, matchWrap(0, 0, 0, 32))
        root.addView(startBtn, matchWrap(0, 0, 0, 16))
        root.addView(stopBtn, matchWrap(0, 0, 0, 0))

        scroll.addView(root)
        setContentView(scroll)
    }

    private fun setMood(mood: String, prefs: android.content.SharedPreferences) {
        currentMood = mood
        prefs.edit().putString("glori_mood", mood).apply()
        updateStatus("MOOD CHANGED TO $mood")
        Toast.makeText(this, "GLORI is now $mood!", Toast.LENGTH_SHORT).show()
    }

    private fun openMaps() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Google Maps nahi mila", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openApp(pkg: String, name: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } else {
            Toast.makeText(this, "$name nahi mila", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateStatus(msg: String) {
        statusView.text = msg
    }

    private fun sectionLabel(text: String) = TextView(this).apply {
        this.text = text
        textSize = 11f
        setTextColor(Color.parseColor("#38BDF8"))
        letterSpacing = 0.1f
    }

    private fun makeCard() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(32, 28, 32, 28)
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#0B1120"))
            cornerRadius = 28f
            setStroke(2, Color.parseColor("#1E3A5F"))
        }
    }

    private fun makeButton(label: String, bgHex: String, textHex: String, onClick: () -> Unit) =
        Button(this).apply {
            text = label
            setTextColor(Color.parseColor(textHex))
            isAllCaps = false
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = 24f
            }
            setPadding(24, 28, 24, 28)
            setOnClickListener { onClick() }
        }

    private fun makeMoodButton(label: String, borderHex: String, onClick: () -> Unit) =
        Button(this).apply {
            text = label
            textSize = 12f
            setTextColor(Color.WHITE)
            isAllCaps = false
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F172A"))
                cornerRadius = 20f
                setStroke(3, Color.parseColor(borderHex))
            }
            setPadding(8, 20, 8, 20)
            setOnClickListener { onClick() }
        }

    private fun matchWrap(l: Int, t: Int, r: Int, b: Int) =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(l, t, r, b) }
}
