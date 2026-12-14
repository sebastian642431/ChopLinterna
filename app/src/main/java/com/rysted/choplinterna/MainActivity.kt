package com.rysted.choplinterna

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Button
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var swEnabled: Switch
    private lateinit var swScreenOff: Switch
    private lateinit var swVibrate: Switch
    private lateinit var seekSensitivity: SeekBar
    private lateinit var txtSensitivity: TextView
    private lateinit var txtStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        swEnabled = findViewById(R.id.swEnabled)
        swScreenOff = findViewById(R.id.swScreenOff)
        swVibrate = findViewById(R.id.swVibrate)
        seekSensitivity = findViewById(R.id.seekSensitivity)
        txtSensitivity = findViewById(R.id.txtSensitivity)
        txtStatus = findViewById(R.id.txtStatus)

        if (!Torch(this).also { it.release() }.isAvailable) {
            Toast.makeText(this, "Este celular no tiene flash", Toast.LENGTH_LONG).show()
        }

        swEnabled.isChecked = Prefs.isEnabled(this)
        swScreenOff.isChecked = Prefs.worksScreenOff(this)
        swVibrate.isChecked = Prefs.vibrate(this)
        seekSensitivity.progress = Prefs.sensitivity(this)
        updateSensitivityLabel(seekSensitivity.progress)

        swEnabled.setOnCheckedChangeListener { _, checked ->
            Prefs.setEnabled(this, checked)
            if (checked) {
                askNotificationPermission()
                ChopService.start(this)
            } else {
                ChopService.stop(this)
            }
            updateStatus()
        }

        swScreenOff.setOnCheckedChangeListener { _, checked ->
            Prefs.setWorksScreenOff(this, checked)
            restartServiceIfRunning()
        }

        swVibrate.setOnCheckedChangeListener { _, checked -> Prefs.setVibrate(this, checked) }

        seekSensitivity.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar, value: Int, fromUser: Boolean) {
                updateSensitivityLabel(value)
                if (fromUser) Prefs.setSensitivity(this@MainActivity, value)
            }
            override fun onStartTrackingTouch(sb: SeekBar) = Unit
            override fun onStopTrackingTouch(sb: SeekBar) = Unit
        })

        findViewById<Button>(R.id.btnBattery).setOnClickListener { askIgnoreBatteryOptimizations() }

        // Si estaba activado pero el sistema mató el servicio, lo levantamos
        if (Prefs.isEnabled(this) && !ChopService.isRunning) ChopService.start(this)
    }

    override fun onResume() {
        super.onResume()
        swEnabled.isChecked = Prefs.isEnabled(this)
        updateStatus()
    }

    private fun updateSensitivityLabel(value: Int) {
        val label = when {
            value < 30 -> "Baja (hay que agitar fuerte)"
            value < 70 -> "Media"
            else -> "Alta (con un movimiento suave alcanza)"
        }
        txtSensitivity.text = "Sensibilidad: $label"
    }

    private fun updateStatus() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        val batteryOk = pm.isIgnoringBatteryOptimizations(packageName)
        txtStatus.text = buildString {
            append(if (Prefs.isEnabled(this@MainActivity)) "✅ Activo: hacé dos hachazos con el celular" else "⏸️ Desactivado")
            if (!batteryOk) append("\n\n⚠️ La optimización de batería puede cortar el servicio. Tocá el botón de abajo.")
        }
    }

    private fun restartServiceIfRunning() {
        if (Prefs.isEnabled(this)) {
            ChopService.stop(this)
            ChopService.start(this)
        }
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 10)
        }
    }

    @Suppress("BatteryLife")
    private fun askIgnoreBatteryOptimizations() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (pm.isIgnoringBatteryOptimizations(packageName)) {
            Toast.makeText(this, "Ya está sin restricciones de batería 👍", Toast.LENGTH_SHORT).show()
            return
        }
        startActivity(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                .setData(Uri.parse("package:$packageName"))
        )
    }
}
