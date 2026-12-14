package com.rysted.choplinterna

import android.content.Context

object Prefs {
    private const val FILE = "chop_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_SENSITIVITY = "sensitivity"
    private const val KEY_SCREEN_OFF = "screen_off"
    private const val KEY_VIBRATE = "vibrate"

    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun isEnabled(c: Context) = sp(c).getBoolean(KEY_ENABLED, false)
    fun setEnabled(c: Context, v: Boolean) = sp(c).edit().putBoolean(KEY_ENABLED, v).apply()

    /** 0 = poco sensible (hay que agitar fuerte), 100 = muy sensible. */
    fun sensitivity(c: Context) = sp(c).getInt(KEY_SENSITIVITY, 50)
    fun setSensitivity(c: Context, v: Int) = sp(c).edit().putInt(KEY_SENSITIVITY, v).apply()

    fun worksScreenOff(c: Context) = sp(c).getBoolean(KEY_SCREEN_OFF, true)
    fun setWorksScreenOff(c: Context, v: Boolean) = sp(c).edit().putBoolean(KEY_SCREEN_OFF, v).apply()

    fun vibrate(c: Context) = sp(c).getBoolean(KEY_VIBRATE, true)
    fun setVibrate(c: Context, v: Boolean) = sp(c).edit().putBoolean(KEY_VIBRATE, v).apply()

    /** Convierte la sensibilidad (0..100) en el umbral de aceleración en m/s². */
    fun thresholdFor(sensitivity: Int): Float {
        // 100 -> 14 m/s² (fácil), 0 -> 34 m/s² (hay que darle con ganas)
        return 34f - (sensitivity.coerceIn(0, 100) / 100f) * 20f
    }
}
