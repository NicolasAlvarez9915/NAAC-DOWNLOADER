# Naac Downloader

Base inicial de Naac Downloader para Android, Kotlin y Jetpack Compose.

La interfaz principal permite alternar entre las secciones **Descargas** y
**Archivos**. Ambas muestran estados vacíos; la recepción y administración de
archivos, las descargas, el navegador y la persistencia todavía no están
implementados.

## Requisitos

- Android Studio compatible con Android Gradle Plugin 8.13.
- JDK 17.
- Android SDK Platform 36 y Android SDK Build-Tools 36.0.0.
- Android 8.0 (API 26) o superior para ejecutar la aplicación.

El `targetSdk` 36 es provisional para validar la base con el entorno Android 16
instalado; se confirmará cuando se defina la distribución de la aplicación.

## Abrir y compilar

Abre la carpeta `NAAC-DOWNLOADER` en Android Studio y espera a que Gradle
sincronice el proyecto. Desde PowerShell, también puedes ejecutar:

```powershell
.\gradlew.bat tasks
.\gradlew.bat :app:assembleDebug
.\gradlew.bat test
```

La primera ejecución puede descargar Gradle y las dependencias del proyecto.

## Ejecutar

Conecta un dispositivo Android 8.0 o posterior, o inicia un emulador, y ejecuta:

```powershell
.\gradlew.bat :app:installDebug
adb shell am start -n com.naac.downloader/.MainActivity
```

Las pruebas instrumentadas de interfaz Compose se ejecutan en un emulador conectado:

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
```
