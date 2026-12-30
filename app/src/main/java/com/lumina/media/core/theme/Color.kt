package com.lumina.media.core.theme

import androidx.compose.ui.graphics.Color

// Pure Black & White OLED Monochrome — Leica / Nothing / Swiss minimalism
val ObsidianBg = Color(0xFF000000)
val ObsidianSurface = Color(0xFF0B0B0B)
val ObsidianSurfaceElevated = Color(0xFF141414)
val ObsidianSurfaceHigh = Color(0xFF1E1E1E)
val ObsidianOutline = Color(0x22FFFFFF)
val ObsidianOutlineStrong = Color(0x45FFFFFF)

// Inverted crisp White & Black Light Mode
val CloudBg = Color(0xFFFFFFFF)
val CloudSurface = Color(0xFFF6F6F6)
val CloudSurfaceElevated = Color(0xFFECECEC)
val CloudSurfaceHigh = Color(0xFFE0E0E0)
val CloudOutline = Color(0x1E000000)

// Strict monochrome semantic aliases (preserves high-contrast legibility everywhere)
val MonoWhite = Color(0xFFFFFFFF)
val MonoSilver = Color(0xFFD4D4D4)
val MonoGray = Color(0xFF9E9E9E)
val MonoMuted = Color(0xFF6B6B6B)
val MonoCharcoal = Color(0xFF262626)
val MonoBlack = Color(0xFF000000)

// Kept aliases mapped strictly to pure monochrome shades so every screen stays cohesive B&W
val IndigoPrimary = MonoWhite
val IndigoDeep = MonoBlack
val CyanAccent = MonoWhite
val EmeraldAccent = MonoSilver
val AmberAccent = MonoGray
val RoseAccent = MonoSilver
val PurpleAccent = MonoSilver

// Typography ink
val InkLight = Color(0xFFFFFFFF)
val InkLightMuted = Color(0xFFA3A3A3)
val InkLightSubtle = Color(0xFF6E6E6E)
val InkDark = Color(0xFF000000)
val InkDarkMuted = Color(0xFF525252)
