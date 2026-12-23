# Limusic para Wear OS (`:wearApp`)

Port nativo, ligero y optimizado de **Limusic** para relojes Wear OS (Wear OS 3+, `minSdk = 26`, probado pensando en Samsung Galaxy Watch 6 y emuladores Wear OS).

Licenciado bajo **GPL-3.0**, basado en [Limusic](https://github.com/SimoHypers/limusic-android) y [SimpMusic](https://github.com/maxrave-dev/SimpMusic).

## Qué incluye

- **UI nativa AMOLED (`#000000`)** con Wear Compose Material 3 (`1.7.2`) y soporte de corona/bisel giratorio para scroll y volumen.
- **Biblioteca y sincronización:** Descargadas, Me gusta y tus Playlists de YouTube Music.
- **Descargas offline optimizadas:** Media3 `DownloadManager` con `maxParallelDownloads = 1`, **solo Wi-Fi por defecto** y audio compacto (~64 kbps en baja, ~128 kbps en estándar).
- **Reproductor ligero:** 1 solo `ExoPlayer` en `MediaSessionService` (sin FFmpeg, sin video, sin crossfade, sin EQ biquad, sin Cast ni Android Auto).
- **Sin `WebView`:** resolución de audio directa con `YouTube.preferDirectClients = true` (`VISIONOS` → `VISIONOS_1_02`), omitiendo BotGuard/PoToken.
- **Inicio de sesión desde el teléfono:** botón *"Conectar teléfono"* en el reloj abre `WearAuthActivity` en `:androidApp` mediante `RemoteActivityHelper` y recibe la sesión localmente vía **Wearable Data Layer API** (sin servidores de terceros).

## Módulos nuevos

- `:wearProtocol` — contrato JSON y rutas constantes de Wearable Data Layer compartidos por teléfono y reloj.
- `:wearApp` — app Wear OS independiente del código de UI de teléfono (`:composeApp`) y del módulo pesado `:media3`.

## Compilar desde código

Requiere **JDK 21** y Android SDK.

```bash
# Tests unitarios
JAVA_HOME=/usr/lib/jvm/java-21-openjdk ./gradlew :wearProtocol:test :wearApp:testDebugUnitTest :kotlinYtmusicScraper:testAndroidHostTest

# APKs debug (reloj + teléfono con el mismo applicationId y firma)
JAVA_HOME=/usr/lib/jvm/java-21-openjdk ./gradlew :wearApp:assembleDebug :androidApp:assembleDebug

# APK release minificado del reloj
JAVA_HOME=/usr/lib/jvm/java-21-openjdk ./gradlew :wearApp:assembleRelease
```

> **Importante:** Para que Wearable Data Layer API comunique teléfono y reloj, **ambos APKs deben usar el mismo `applicationId` (`com.limusic.android`) y la misma firma**.

## Instalar en Galaxy Watch 6 por Wi-Fi (ADB)

1. En el reloj: **Ajustes → Acerca del reloj → Información de software → pulsa 7 veces en Versión de software**.
2. En **Opciones de desarrollador**: activa **Depuración ADB** y **Depuración inalámbrica**.
3. Empareja y conecta desde tu PC:
   ```bash
   adb pair <IP>:<PUERTO_EMPAREJAMIENTO>
   adb connect <IP>:<PUERTO_CONEXION>
   adb install -r wearApp/build/outputs/apk/debug/wearApp-debug.apk
   ```

## Emulador Wear OS ligero para desarrollo

```bash
sdkmanager "system-images;android-33;android-wear;x86_64"
avdmanager create avd -n LimusicWear -k "system-images;android-33;android-wear;x86_64" -d wearos_large_round
emulator -avd LimusicWear -no-snapshot-load -memory 2048
```
