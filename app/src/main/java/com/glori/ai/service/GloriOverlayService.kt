package com.glori.ai.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.*
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import com.glori.ai.MainActivity
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class GloriOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var orbView: GloriOrbView

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()
        setupFloatingOrb()
    }

    private fun setupFloatingOrb() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val orbSize = 420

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
            x = 200
            y = 250
        }

        orbView = GloriOrbView(
            context = this,
            onTap = {
                Toast.makeText(applicationContext, "GLORI Listening...", Toast.LENGTH_SHORT).show()
            },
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
            .setContentText("Holographic core floating over screen")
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
        if (::orbView.isInitialized) windowManager.removeView(orbView)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

class GloriOrbView(
    context: Context,
    val onTap: () -> Unit,
    val onLongPress: () -> Unit
) : View(context) {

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
        val pulse = 0.92f + 0.08f * sin(pulsePhase.toDouble()).toFloat()
        val baseRadius = (minOf(width, height) / 2f) * 0.68f * pulse

        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            cx, cy, minOf(width, height) / 2f,
            intArrayOf(
                Color.argb(140, 0, 245, 255),
                Color.argb(75, 94, 96, 206),
                Color.argb(25, 123, 44, 191),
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
        paint.color = Color.argb(210, 0, 245, 255)
        canvas.drawArc(rect, 0f, 110f, false, paint)
        paint.color = Color.argb(180, 157, 78, 221)
        canvas.drawArc(rect, 160f, 130f, false, paint)
        canvas.restore()

        paint.strokeWidth = 11f
        val rInner = baseRadius * 0.84f
        rect.set(cx - rInner, cy - rInner, cx + rInner, cy + rInner)

        canvas.save()
        canvas.rotate(rotFast, cx, cy)
        paint.color = Color.rgb(56, 189, 248)
        canvas.drawArc(rect, 30f, 210f, false, paint)
        canvas.restore()

        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            cx, cy, baseRadius * 0.65f,
            intArrayOf(
                Color.WHITE,
                Color.rgb(0, 245, 255),
                Color.rgb(59, 130, 246),
                Color.TRANSPARENT
            ),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, baseRadius * 0.65f, paint)
        paint.shader = null

        for (i in 0 until 8) {
            val angle = Math.toRadians((rotFast + i * 45).toDouble())
            val px = cx + cos(angle).toFloat() * baseRadius * 0.98f
            val py = cy + sin(angle).toFloat() * baseRadius * 0.98f
            paint.color = if (i % 2 == 0) Color.rgb(0, 245, 255) else Color.rgb(224, 170, 255)
            canvas.drawCircle(px, py, 7f, paint)
        }

        rotFast = (rotFast + 2.5f) % 360f
        rotSlow = (rotSlow - 1.2f + 360f) % 360f
        pulsePhase += 0.08f
        postInvalidateOnAnimation()
    }
}
