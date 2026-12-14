package com.rysted.choplinterna

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Servicio en primer plano: escucha el acelerómetro aunque la app esté cerrada.
 * Android obliga a mostrar una notificación fija mientras corre.
 */
class ChopService : Service() {

    private lateinit var sensorManager: SensorManager
    private lateinit var torch: Torch
    private lateinit var detector: ChopDetector
    private var wakeLock: PowerManager.WakeLock? = null

    companion object {
        private const val CHANNEL_ID = "chop_service"
        private const val NOTIF_ID = 1
        const val ACTION_TOGGLE = "com.rysted.choplinterna.TOGGLE"
        const val ACTION_STOP = "com.rysted.choplinterna.STOP"

        @Volatile var isRunning = false
            private set

        fun start(context: Context) {
            context.startForegroundService(Intent(context, ChopService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ChopService::class.java))
        }
    }

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        torch = Torch(this)
        detector = ChopDetector(
            thresholdProvider = { Prefs.thresholdFor(Prefs.sensitivity(this)) },
            onChop = { onChopDetected() }
        )
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> { torch.toggle(); refreshNotification(); return START_STICKY }
            ACTION_STOP -> {
                Prefs.setEnabled(this, false)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, buildNotification())
        }

        if (!isRunning) {
            registerSensor()
            updateWakeLock()
            isRunning = true
        }
        return START_STICKY
    }

    private fun registerSensor() {
        // Preferimos aceleración lineal (ya viene sin gravedad)
        val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        sensor?.let {
            sensorManager.registerListener(detector, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    /**
     * Con la pantalla apagada el CPU se duerme y el sensor deja de mandar datos.
     * Un wake lock parcial lo mantiene despierto (gasta algo más de batería).
     */
    private fun updateWakeLock() {
        if (Prefs.worksScreenOff(this)) {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ChopLinterna::sensor").apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }
        } else {
            wakeLock?.let { if (it.isHeld) it.release() }
            wakeLock = null
        }
    }

    private fun onChopDetected() {
        torch.toggle()
        if (Prefs.vibrate(this)) vibrate()
        refreshNotification()
    }

    private fun vibrate() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        vibrator.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW
        ).apply { setShowBadge(false) }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val toggle = PendingIntent.getService(
            this, 1, Intent(this, ChopService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 2, Intent(this, ChopService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val text = if (torch.isOn) "Linterna prendida" else "Agitá dos veces para prender la linterna"

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_flash)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setContentIntent(openApp)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, if (torch.isOn) "Apagar" else "Prender", toggle).build())
            .addAction(Notification.Action.Builder(null, "Desactivar", stop).build())
            .build()
    }

    private fun refreshNotification() {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification())
    }

    override fun onDestroy() {
        sensorManager.unregisterListener(detector)
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        torch.release()
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
