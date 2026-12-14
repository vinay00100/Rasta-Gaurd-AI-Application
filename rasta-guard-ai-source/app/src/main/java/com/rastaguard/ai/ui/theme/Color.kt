package com.rastaguard.ai.ui.theme

import androidx.compose.ui.graphics.Color

// Centralized Black & Green Automotive Safety Palette (v2.1.0)
val MainBackground = Color(0xFF080D0A)
val SecondaryBackground = Color(0xFF101914)
val CardSurface = Color(0xFF14221A)
val ElevatedSurface = Color(0xFF1B2B20)

val PrimaryGreen = Color(0xFF22C55E)
val BrightGreenAccent = Color(0xFF4ADE80)
val SecondaryGreen = Color(0xFF16A34A)
val GreenLightTint = Color(0xFF132E1C)

val TextPrimary = Color(0xFFF5F7F5)
val TextSecondary = Color(0xFFA3B3A7)
val BorderGreen = Color(0xFF263B2C)

val DangerRed = Color(0xFFEF4444)
val DangerBgDark = Color(0xFF2B1214)

val WarningYellow = Color(0xFFFACC15)
val WarningBgDark = Color(0xFF2A240D)

val SuccessBgDark = Color(0xFF11291A)

// Backward-compatible semantic aliases used cleanly across components
val SurfaceWhite = CardSurface
val SurfaceDark = CardSurface
val DividerSlate = BorderGreen
val TealPrimary = PrimaryGreen
val TealLight = GreenLightTint
val SuccessGreen = PrimaryGreen
val SuccessBg = SuccessBgDark
val WarningOrange = WarningYellow
val WarningBg = WarningBgDark
val DangerBg = DangerBgDark

// Semantic Detection & Map Marker Tokens
val BoundingBoxYellow = WarningYellow // YOLO bounding boxes & Newly Detected hazard marker
val VehicleBlue = Color(0xFF38BDF8)   // High-contrast Sky Blue GPS/Vehicle marker on dark theme
val ScannerViewportBg = Color(0xFF050806)
