# Chop Linterna

App de Android que prende y apaga la linterna con el gesto "chop chop" de Motorola: dos movimientos bruscos con el celular en menos de 0,8 s.

## Cómo compilarla

1. Abrí la carpeta `ChopLinterna` en Android Studio (File → Open).
2. Esperá a que sincronice Gradle (la primera vez baja AGP 8.7 y Gradle 8.9).
   - Si te pide generar el wrapper, aceptá. Desde la terminal también podés correr `gradle wrapper`.
3. Conectá el celular con la depuración USB activada y dale a ▶ Run.
   - Para sacar un APK: Build → Build App Bundle(s) / APK(s) → Build APK(s).

## Uso

- Activá el switch "Activar gesto". Va a aparecer una notificación fija: Android la exige para que el servicio siga corriendo en segundo plano.
- Tocá "Quitar restricción de batería" para que el sistema no corte el servicio. En Xiaomi o Samsung puede que también tengas que habilitar el "inicio automático" o sacarla de "apps en suspensión".
- Ajustá la sensibilidad hasta que no se active sola cuando caminás.

## Archivos

| Archivo | Qué hace |
|---|---|
| `ChopDetector.kt` | Algoritmo del gesto: picos de aceleración lineal, 2 picos entre 120 y 800 ms, con 1,5 s de pausa después |
| `ChopService.kt` | Servicio en primer plano: sensor, wake lock, notificación con botones |
| `Torch.kt` | Linterna vía `CameraManager.setTorchMode` (no necesita permiso de cámara) |
| `MainActivity.kt` | Pantalla de configuración |
| `BootReceiver.kt` | Vuelve a arrancar el servicio al reiniciar el celular |

## Notas

- La opción de pantalla apagada mantiene el CPU despierto con un wake lock parcial. Eso consume algo de batería. Motorola lo hace con un sensor de bajo consumo, al que las apps comunes no tienen acceso.
- minSdk 26 (Android 8), targetSdk 35. No usa ninguna dependencia externa.
