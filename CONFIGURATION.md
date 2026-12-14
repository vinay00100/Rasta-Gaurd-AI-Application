# CONFIGURATION.md — Build, Offline Map & App Configuration

## 1. Local Toolchain
- **JDK:** Eclipse Temurin **JDK 17** (`org.gradle.java.home` configured in `gradle.properties`, leaving system JDK 27 untouched).
- **Android SDK:** `%LOCALAPPDATA%\Android\Sdk` (`compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`).

## 2. Offline Map Configuration (Mapsforge + OpenStreetMap)
- RASTA GUARD AI v2.0.0 uses **Mapsforge Android 0.25.0** with an offline `.map` file and **requires no Google Maps API key or internet connection** for map rendering.
- **Bundled Map:** `app/src/main/assets/maps/nh52_corridor.map` (`1,690,686` bytes; coverage `24.50°N–25.30°N`, `75.65°E–76.15°E`).
- **App-Specific Storage:** On startup, `OfflineMapManager` streams the map into `context.filesDir/maps/nh52_corridor.map` without requesting external storage permissions.
- **Replacing the Map Later:** Go to **Settings → Offline Map Information → Replace .map** to pick any valid Mapsforge `.map` file on your device.

## 3. Official PWD Portal URL
- Default URL: `https://pgportal.gov.in/` (CPGRAMS).
- Editable inside **PWD** screen or **Settings → PWD Configuration** and persisted in DataStore.

## 4. Build, Unit Tests & APKs
```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
.\gradlew.bat assembleRelease
```
- **Debug APK (Installable):** `apk\rasta-guard-ai-debug.apk`
- **Release APK (Unsigned):** `apk\rasta-guard-ai-release-unsigned.apk` (sign with your own release keystore before Play Store distribution).
