package com.aminsambung.privacydisplay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.sqrt

class PrivacyOverlayService : Service(), SensorEventListener {

    companion object {
        @Volatile var instance: PrivacyOverlayService? = null
        @Volatile var currentPkg: String? = null
        @Volatile var sensitive: Boolean = false
        @Volatile var active: Boolean = false
        private const val CH = "pd_service"

        fun start(c: Context) {
            try {
                ContextCompat.startForegroundService(c, Intent(c, PrivacyOverlayService::class.java))
            } catch (_: Exception) {
            }
        }

        fun stop(c: Context) {
            c.stopService(Intent(c, PrivacyOverlayService::class.java))
        }

        fun refresh() {
            instance?.evaluate()
        }
    }

    private lateinit var prefs: Prefs
    private val main = Handler(Looper.getMainLooper())
    private var view: PrivacyView? = null
    private var wm: WindowManager? = null
    private var attachedType = -1
    private var sensors: SensorManager? = null
    private var sensorOn = false
    private var tiltFactor = 0f
    private var baseAlpha = 0.6f
    private var boost = 0f

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> evaluate() }
    private val tick = object : Runnable {
        override fun run() {
            evaluate()
            main.postDelayed(this, 20_000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = Prefs(this)
        sensors = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH, "Layanan Privacy Display", NotificationManager.IMPORTANCE_LOW)
        )
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n: Notification = NotificationCompat.Builder(this, CH)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("Privacy Display aktif")
            .setContentText("Ketuk untuk membuka pengaturan")
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            ServiceCompat.startForeground(this, 1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
        prefs.sp.registerOnSharedPreferenceChangeListener(prefListener)
        main.post(tick)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        evaluate()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        main.removeCallbacks(tick)
        prefs.sp.unregisterOnSharedPreferenceChangeListener(prefListener)
        stopSensor()
        detach()
        active = false
        instance = null
        super.onDestroy()
    }

    fun evaluate() {
        main.post { doEvaluate() }
    }

    private fun doEvaluate() {
        val p = prefs
        val pkg = currentPkg
        val auto = pkg != null && p.autoApps.contains(pkg)
        val sched = p.schedule && inSchedule(p)
        val sens = p.sensitive && sensitive
        val explicit = p.manualOn || auto || sched
        val show = p.protection && (explicit || sens)
        active = show
        if (!show) {
            detach()
            stopSensor()
            return
        }
        if (!ensureAttached()) {
            active = false
            return
        }
        val v = view ?: return
        var mode = p.mode
        var base = p.intensity / 100f
        if (sens && !explicit) {
            mode = 1
            base = max(base, 0.7f)
        }
        v.mode = mode
        v.gap = p.patternGap
        v.spotY = p.spotY / 100f
        v.spotH = p.spotH / 100f
        baseAlpha = base
        boost = if (p.tilt) p.tiltBoost / 100f else 0f
        if (p.tilt) startSensor() else {
            stopSensor()
            tiltFactor = 0f
        }
        applyAlpha()
    }

    private fun applyAlpha() {
        val v = view ?: return
        v.dimAlpha = (baseAlpha + boost * tiltFactor).coerceIn(0f, 1f)
        v.invalidate()
    }

    private fun ensureAttached(): Boolean {
        val a11y = PrivacyAccessibilityService.instance
        val type = if (a11y != null) 2 else 1
        if (attachedType == 2 && a11y == null) {
            // jendela sudah dilepas sistem bersama layanan aksesibilitas
            view = null
            attachedType = -1
        }
        if (attachedType != type) detach()
        if (view != null) return true
        if (type == 1 && !Settings.canDrawOverlays(this)) return false
        val ctx: Context = a11y ?: this
        val w = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val v = PrivacyView(ctx)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (type == 2) WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            else WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        // Android 12+: overlay aplikasi biasa harus alpha <= 0.8 agar sentuhan tembus
        lp.alpha = if (type == 1) 0.8f else 1f
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        return try {
            w.addView(v, lp)
            view = v
            wm = w
            attachedType = type
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun detach() {
        try {
            view?.let { wm?.removeView(it) }
        } catch (_: Exception) {
        }
        view = null
        attachedType = -1
    }

    private fun startSensor() {
        if (sensorOn) return
        val s = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        sensors?.registerListener(this, s, SensorManager.SENSOR_DELAY_UI)
        sensorOn = true
    }

    private fun stopSensor() {
        if (!sensorOn) return
        sensors?.unregisterListener(this)
        sensorOn = false
    }

    override fun onSensorChanged(e: SensorEvent) {
        val x = e.values[0]
        val y = e.values[1]
        val z = e.values[2]
        val roll = Math.toDegrees(atan2(x.toDouble(), sqrt((y * y + z * z).toDouble()))).toFloat()
        val target = (abs(roll) / 40f).coerceIn(0f, 1f)
        tiltFactor += (target - tiltFactor) * 0.2f
        applyAlpha()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
