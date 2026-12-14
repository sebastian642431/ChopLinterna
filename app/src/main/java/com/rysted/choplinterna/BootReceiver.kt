package com.rysted.choplinterna

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Vuelve a arrancar el servicio cuando se prende el celular (si estaba activado). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Prefs.isEnabled(context)) {
            ChopService.start(context)
        }
    }
}
