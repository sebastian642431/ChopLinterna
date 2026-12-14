package com.rysted.choplinterna

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.util.Log

/**
 * Maneja la linterna. Escucha el estado real del flash, así que si la
 * prendiste desde los ajustes rápidos, el gesto la apaga bien.
 * No necesita permiso de CAMERA: setTorchMode no lo pide.
 */
class Torch(context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val cameraId: String? = findFlashCamera()
    var isOn = false
        private set

    private val callback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(id: String, enabled: Boolean) {
            if (id == cameraId) isOn = enabled
        }
    }

    init {
        cameraManager.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
    }

    val isAvailable get() = cameraId != null

    private fun findFlashCamera(): String? = try {
        val ids = cameraManager.cameraIdList
        ids.firstOrNull { id ->
            val c = cameraManager.getCameraCharacteristics(id)
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        } ?: ids.firstOrNull { id ->
            cameraManager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    } catch (e: Exception) {
        Log.e("Torch", "No se pudo buscar el flash", e)
        null
    }

    /** Devuelve el nuevo estado (true = prendida). */
    fun toggle(): Boolean {
        val id = cameraId ?: return false
        return try {
            val target = !isOn
            cameraManager.setTorchMode(id, target)
            isOn = target
            target
        } catch (e: Exception) {
            // Pasa si otra app está usando la cámara
            Log.e("Torch", "No se pudo cambiar la linterna", e)
            isOn
        }
    }

    fun release() {
        cameraManager.unregisterTorchCallback(callback)
    }
}
