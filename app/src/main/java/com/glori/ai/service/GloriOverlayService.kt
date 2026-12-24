package com.glori.ai.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.*
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import com.glori.ai.MainActivity
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.sin

class GloriOverlayService : Service(), TextToSpeech.OnInitListener {

    private lateinit var windowManager: WindowManager
    private lateinit var orbView: GloriOrbView
    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()
        try {
            tts = TextToSpeech(this, this, "com.google.android.tts")
        } catch (e: Exception) {
            tts = TextToSpeech(this, this)
        }
        setupFloatingOrb()
    }

    private fun getCurrentMood(): String {
        return getSharedPreferences("glori_prefs", Context.MODE_PRIVATE)
            .getString("glori_mood", "HAPPY") ?: "HAPPY"
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("hi", "IN")
            val greeting = when (getCurrentMood()) {
                "ANGRY" -> "Kya hai ab? Bolo jaldi, mood kharab hai."
                "SAD" -> "Hello... kya haal hai? Kuch acha nahi lag raha aaj."
                else -> "Haan bhai! Glori ready hai. Tap karke bolo!"
            }
            speak(greeting)
        }
    }

    private fun speak(text: String) {
        mainHandler.post {
            when (getCurrentMood()) {
                "ANGRY" -> {
                    tts?.setPitch(0.85f)
                    tts?.setSpeechRate(1.15f)
                }
                "SAD" -> {
                    tts?.setPitch(0.78f)
                    tts?.setSpeechRate(0.82f)
                }
                else -> {
                    tts?.setPitch(1.05f)
                    tts?.setSpeechRate(1.0f)
                }
            }
            Toast.makeText(applicationContext, "GLORI: $text", Toast.LENGTH_SHORT).show()
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "glori_tts")
        }
    }

    private fun startListening() {
        mainHandler.post {
            try {
                speechRecognizer?.destroy()
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
                speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        orbView.isListening = true
                        Toast.makeText(applicationContext, "Sun rahi hoon...", Toast.LENGTH_SHORT).show()
                    }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() { orbView.isListening = false }
                    override fun onError(error: Int) {
                        orbView.isListening = false
                        val errMsg = when (getCurrentMood()) {
                            "ANGRY" -> "Theek se bolo na, samajh nahi aaya!"
                            "SAD" -> "Sorry... mujhe sunai nahi diya."
                            else -> "Awaaz clear nahi aayi, firse bolo bhai."
                        }
                        speak(errMsg)
                    }
                    override fun onResults(results: Bundle?) {
                        orbView.isListening = false
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val command = matches?.firstOrNull() ?: return
                        handleCommand(command)
                    }
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                }
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                speak("Mic error aa gaya.")
            }
        }
    }

    private fun handleCommand(raw: String) {
        val cmd = raw.lowercase(Locale.getDefault())

        when {
            cmd.contains("map") || cmd.contains("rasta") || cmd.contains("navigate") -> {
                val query = cmd.replace("map", "").replace("open", "").replace("rasta", "").trim()
                val uri = if (query.isNotEmpty()) Uri.parse("geo:0,0?q=$query") else Uri.parse("geo:0,0")
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    setPackage("com.google.android.apps.maps")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
                speak("Google Maps khol rahi hoon.")
            }
            cmd.contains("youtube") -> {
                val intent = packageManager.getLaunchIntentForPackage("com.google.android.youtube")
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(intent)
                    speak("YouTube khol diya.")
                } else {
                    speak("YouTube nahi mila.")
                }
            }
            cmd.contains("whatsapp") -> {
                val intent = packageManager.getLaunchIntentForPackage("com.whatsapp")
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(intent)
                    speak("WhatsApp khol diya.")
                } else {
                    speak("WhatsApp nahi mila.")
                }
            }
            else -> askGemini(raw)
        }
    }

    private fun askGemini(prompt: String) {
        val key = getSharedPreferences("glori_prefs", Context.MODE_PRIVATE)
            .getString("gemini_key", "") ?: ""

        if (key.isEmpty()) {
            speak("Tumne kaha: $prompt. Gemini ke liye API key save karo.")
            return
        }

        val moodInstruction = when (getCurrentMood()) {
            "ANGRY" -> "You are very angry, sassy, and irritated. Reply in short Hinglish (max 2 lines) with attitude and light anger."
            "SAD" -> "You are feeling very sad and emotional. Reply in short Hinglish (max 2 lines) with a soft, sad tone."
            else -> "You are very happy, energetic, and playful. Reply in short friendly Hinglish (max 2 lines)."
        }

        thread {
            try {
                val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=$key")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json")
                    doOutput = true
                }

                val body = JSONObject().apply {
                    put("contents", JSONArray().put(
                        JSONObject().put("parts", JSONArray().put(
                            JSONObject().put("text", "$moodInstruction User said: $prompt")
                        ))
                    ))
                }

                OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
                val response = conn.inputStream.bufferedReader().use { it.readText() }
                val reply = JSONObject(response)
                    .getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")

                speak(reply.trim())
            } catch (e: Exception) {
                speak("Internet ya API key mein dikkat hai.")
            }
        }
    }

    private fun setupFloatingOrb() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val orbSize = 360

        val layoutParams = WindowManager.LayoutParams(
            orbSize,
            orbSize,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 220
            y = 300
        }

        orbView = GloriOrbView(
            context = this,
            moodProvider = { getCurrentMood() },
            onTap = { startListening() },
            onLongPress = {
                val openApp = Intent(applicationContext, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(openApp)
            }
        )

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var downTime = 0L

        orbView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = layoutParams.x
                    initialY = layoutParams.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    downTime = System.currentTimeMillis()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    layoutParams.x = initialX + (event.rawX - initialTouchX).toInt()
                    layoutParams.y = initialY + (event.rawY - initialTouchY).toInt()
                    windowManager.updateViewLayout(orbView, layoutParams)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val elapsed = System.currentTimeMillis() - downTime
                    val moved = abs(event.rawX - initialTouchX) > 15 ||
                            abs(event.rawY - initialTouchY) > 15
                    if (!moved) {
                        if (elapsed > 600) orbView.onLongPress() else orbView.onTap()
                    }
                    true
                }
                else -> false
            }
        }

        windowManager.addView(orbView, layoutParams)
    }

    private fun startForegroundNotification() {
        val channelId = "glori_overlay_channel"
        val channel = NotificationChannel(
            channelId,
            "GLORI Active Core",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        val notification = Notification.Builder(this, channelId)
            .setContentTitle("GLORI AI Active")
            .setContentText("Tap floating orb to speak")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                1001,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(1001, notification)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        tts?.shutdown()
        speechRecognizer?.destroy()
        if (::orbView.isInitialized) windowManager.removeView(orbView)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

class GloriOrbView(
    context: Context,
    private val moodProvider: () -> String,
    val onTap: () -> Unit,
    val onLongPress: () -> Unit
) : View(context) {

    var isListening = false
    private var rotFast = 0f
    private var rotSlow = 360f
    private var pulsePhase = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    init {
        setBackgroundColor(Color.TRANSPARENT)
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val mood = moodProvider()

        val pulseSpeed = when {
            isListening -> 0.16f
            mood == "ANGRY" -> 0.14f
            mood == "SAD" -> 0.04f
            else -> 0.08f
        }
        val spinSpeed = when {
            isListening -> 6f
            mood == "ANGRY" -> 5.5f
            mood == "SAD" -> 1.0f
            else -> 2.5f
        }

        val pulse = 0.92f + 0.08f * sin(pulsePhase.toDouble()).toFloat()
        val baseRadius = (minOf(width, height) / 2f) * 0.68f * pulse

        val mainColor = when {
            isListening -> Color.rgb(255, 64, 129)
            mood == "ANGRY" -> Color.rgb(255, 59, 48)
            mood == "SAD" -> Color.rgb(59, 130, 246)
            else -> Color.rgb(0, 245, 255)
        }

        val accentColor = when {
            mood == "ANGRY" -> Color.rgb(255, 149, 0)
            mood == "SAD" -> Color.rgb(99, 102, 241)
            else -> Color.rgb(34, 197, 94)
        }

        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            cx, cy, minOf(width, height) / 2f,
            intArrayOf(
                Color.argb(145, Color.red(mainColor), Color.green(mainColor), Color.blue(mainColor)),
                Color.argb(70, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)),
                Color.TRANSPARENT
            ),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, minOf(width, height) / 2f, paint)
        paint.shader = null

        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 8f
        val rOuter = baseRadius * 1.12f
        rect.set(cx - rOuter, cy - rOuter, cx + rOuter, cy + rOuter)

        canvas.save()
        canvas.rotate(rotSlow, cx, cy)
        paint.color = mainColor
        canvas.drawArc(rect, 0f, 110f, false, paint)
        paint.color = accentColor
        canvas.drawArc(rect, 160f, 130f, false, paint)
        canvas.restore()

        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            cx, cy, baseRadius * 0.65f,
            intArrayOf(Color.WHITE, mainColor, accentColor, Color.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, baseRadius * 0.65f, paint)
        paint.shader = null

        rotFast = (rotFast + spinSpeed) % 360f
        rotSlow = (rotSlow - (spinSpeed * 0.5f) + 360f) % 360f
        pulsePhase += pulseSpeed
        postInvalidateOnAnimation()
    }
}
