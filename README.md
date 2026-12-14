<<<<<<< HEAD
# RASTA GUARD AI – Suraksha Kavach (v2.0.0)

Offline-first Android road-safety application built with **Kotlin, Jetpack Compose, CameraX, LiteRT (YOLO11n), Room SQLite, Fused Location Provider, and Mapsforge Offline OpenStreetMap Vector Maps** covering the **NH52 corridor (Ramganj Mandi → Morak → Dara → Ravtha → Kota)**.

## Key Features
1. **Home Dashboard**
   - Live road monitoring status bar, GPS lock indicator, prominent **Start AI Scan** and **Open Smart Map** actions.
   - Unified Hazard Telemetry (`Total Detected`, `Pending`, `Repaired`), Nearby Hazard Status, Citizen Safety Points (`1 pt` per saved report), and clickable Recent Reports list.
2. **AI Scanner (Live CameraX + Gallery / Samples)**
   - Camera viewport prioritized on screen with yellow (`#FACC15`) bounding boxes, hazard type (`Pothole` / `Sewage-Manhole`), confidence score, inference latency (`ms`), conditional flashlight toggle, and pause/resume controls.
   - Gallery photo picker and 4 bundled road samples (`assets/sample_images/`).
   - GPS-tagged offline report saving to Room SQLite.
3. **Offline Smart Map (OpenStreetMap + Mapsforge 0.25.0)**
   - Renders genuine OpenStreetMap roads, towns, railways, waterways, and landmarks completely offline (`nh52_corridor.map`, `1.69 MB`, bounding box `24.50°N–25.30°N`, `75.65°E–76.15°E`, covering Ramganj Mandi, Morak, Dara, Ravtha Road, and Kota).
   - Zero Google Maps API key or billing required.
   - Color-coded Room DB hazard pins (**Red**: Pending, **Green**: Repaired, **Yellow**: Newly Detected) + live GPS blue dot + `50m` alert radius circle + zoom/pan/recenter controls + interactive marker detail bottom sheet + `© OpenStreetMap contributors` ODbL attribution.
   - Isolated **NH52 Demo Mode** (toggleable) displaying the deterministic Ramganj Mandi → Kota corridor, simulated vehicle marker, simulated hazards, and `75m Jump` pre-alert trigger without mixing simulated points into real DB reports.
4. **Reports Manager**
   - Live search bar (road name, hazard type, severity, status, GPS), status filters (`All`, `Pending`, `Repaired`), clean divided list rows with thumbnails, and full detail bottom sheet with status toggle, proof sharing, PWD shortcut, and deletion.
5. **PWD Portal Launcher**
   - Opens a user-configurable official government portal URL (`https://pgportal.gov.in/` default) in Chrome Custom Tabs / external browser with copyable/shareable GPS evidence and step-by-step complaint instructions.
6. **Settings**
   - Organized sections: AI Detection Sensitivity, Camera Low-Light Gain, Hazard Alerts (radius, TTS, haptic vibration, demo speed), Map Settings, Offline Map Info (coverage, bounds, size, verification & custom `.map` replacement), PWD Configuration, Appearance, and About Application.

## Offline NH52 Map Specification
- **Asset & App Storage Path**: Bundled in `app/src/main/assets/maps/nh52_corridor.map`, copied via stream to internal app-specific storage `filesDir/maps/nh52_corridor.map` on first launch (versioned; never loaded wholesale into RAM).
- **Source Data**: Geofabrik India Northern Zone OpenStreetMap extract (`50.7 MB` OSM XML extract with `32,355` ways), compiled with `Osmosis 0.49.2` + `mapsforge-map-writer 0.25.0`.
- **Coverage**: `24.50°N – 25.30°N`, `75.65°E – 76.15°E` (Ramganj Mandi, Morak, Dara, Ravtha Road, Kota & surrounding road network).
- **Compiled `.map` File Size**: `1,690,686` bytes (~`1.61 MiB` / `1.69 MB`).
- **Attribution**: `© OpenStreetMap contributors` (ODbL).

## Install & Verification
1. Install debug APK (`apk/rasta-guard-ai-debug.apk`):
   ```powershell
   adb install -r apk\rasta-guard-ai-debug.apk
   ```
2. Grant **Camera** and **Location** permissions.
3. Verify offline rendering: enable Airplane Mode / disable Wi-Fi and mobile data, restart the app, open **Map**, verify NH52 corridor roads render cleanly, test zoom/pan/recenter, toggle **NH52 Demo**, tap pins, and save a sample detection from **Scanner → Gallery / Samples**.
=======
# Rasta-Gaurd-AI-Application
>>>>>>> c6fd363b8be9f48cb6912a313a9eaaeceaf0a023
