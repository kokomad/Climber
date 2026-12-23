package com.khader.climber

import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.hardware.*
import android.os.*
import android.view.*
import android.widget.ImageView
import kotlin.math.sin

class ClimbService : Service(), SensorEventListener {
    private val handler = Handler(Looper.getMainLooper())
    private var view: ImageView? = null
    private lateinit var lp: WindowManager.LayoutParams
    private val wm by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private val sensors by lazy { getSystemService(SENSOR_SERVICE) as SensorManager }
    private var tilt = 0f
    private var right = false
    private var y = 200f
    private var dir = 1
    private var t = 0f

    private val tick = object : Runnable {
        override fun run() {
            view?.let { v ->
                if ((getSystemService(POWER_SERVICE) as PowerManager).isInteractive) {
                    if (tilt > 3f) right = false
                    if (tilt < -3f) right = true
                    val max = resources.displayMetrics.heightPixels - lp.height - 100
                    t += 0.25f
                    // يتحرك على دفعات كأنه بيتسلق
                    y += dir * maxOf(0f, sin(t)) * 6f
                    if (y > max) { y = max.toFloat(); dir = -1 }
                    if (y < 60f) { y = 60f; dir = 1 }
                    lp.gravity = Gravity.TOP or (if (right) Gravity.RIGHT else Gravity.LEFT)
                    lp.y = y.toInt()
                    v.scaleX = if (right) -1f else 1f
                    v.scaleY = if (dir < 0) -1f else 1f // الرأس باتجاه الحركة
                    wm.updateViewLayout(v, lp)
                }
                handler.postDelayed(this, 33)
            }
        }
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("c", "المتسلق", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, Notification.Builder(this, "c")
            .setSmallIcon(R.drawable.hero).setContentTitle("المتسلق شغال").build())
        remove()
        val d = resources.displayMetrics.density
        val w = ((i?.getIntExtra("size", 90) ?: 90) * d).toInt()
        val img = ImageView(this).apply { setImageResource(R.drawable.hero) }
        val h = w * img.drawable.intrinsicHeight / img.drawable.intrinsicWidth
        // شفافية 0.8 حتى تمر اللمسات للتطبيقات تحته
        lp = WindowManager.LayoutParams(w, h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT).apply { alpha = 0.8f; gravity = Gravity.TOP or Gravity.LEFT }
        wm.addView(img, lp)
        view = img
        sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        handler.post(tick)
        return START_NOT_STICKY
    }

    override fun onSensorChanged(e: SensorEvent) { tilt = e.values[0] }
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}

    private fun remove() {
        handler.removeCallbacks(tick)
        sensors.unregisterListener(this)
        view?.let { wm.removeView(it) }
        view = null
    }

    override fun onDestroy() { remove(); super.onDestroy() }
}
