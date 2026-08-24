package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// VoiceKhata Primary Blue Palette
val Primary = Color(0xFF004AC6)
val PrimaryContainer = Color(0xFF2563EB)
val PrimaryFixed = Color(0xFFDBE1FF)
val PrimaryFixedDim = Color(0xFFB4C5FF)
val OnPrimary = Color(0xFFFFFFFF)
val OnPrimaryContainer = Color(0xFFEEEFFF)
val OnPrimaryFixed = Color(0xFF00174B)
val OnPrimaryFixedVariant = Color(0xFF003EA8)

// Secondary Amber / Warm Orange (Pending count / Badges)
val Secondary = Color(0xFF855300)
val SecondaryContainer = Color(0xFFFEA619)
val OnSecondaryContainer = Color(0xFF684000)
val SecondaryFixed = Color(0xFFFFDDB8)
val SecondaryFixedDim = Color(0xFFFFB95F)

// Tertiary Emerald Green (Paid / Settled)
val Tertiary = Color(0xFF006242)
val TertiaryContainer = Color(0xFF007D55)
val OnTertiary = Color(0xFFFFFFFF)
val OnTertiaryContainer = Color(0xFFBDFFDB)
val TertiaryFixed = Color(0xFF6FFBBE)
val TertiaryFixedDim = Color(0xFF4EDEA3)

// Semantic Financial & Alert Colors
val DueRed = Color(0xFFDC2626)
val DueRedContainer = Color(0xFFFFDAD6)
val OnDueRedContainer = Color(0xFF93000A)
val PaidGreen = Color(0xFF006242)
val PaidGreenContainer = Color(0xFFE6F7F0)

// Surfaces & Backgrounds
val BgCanvas = Color(0xFFF8F9FF)
val SurfaceLowest = Color(0xFFFFFFFF)
val SurfaceLow = Color(0xFFEFF4FF)
val SurfaceContainer = Color(0xFFE6EEFF)
val SurfaceContainerHigh = Color(0xFFDEE9FC)
val SurfaceContainerHighest = Color(0xFFD9E3F6)
val SurfaceDim = Color(0xFFD0DBED)
val SurfaceBright = Color(0xFFF8F9FF)

// Text & Borders
val OnSurface = Color(0xFF121C2A)
val OnSurfaceVariant = Color(0xFF434655)
val InverseSurface = Color(0xFF27313F)
val InverseOnSurface = Color(0xFFEAF1FF)
val BorderHeavy = Color(0xFF000000)
val Outline = Color(0xFF737686)
val OutlineVariant = Color(0xFFC3C6D7)

// Mic Highlights & Pulse
val MicActive = Color(0xFF2563EB)
val MicShadowColor = Color(0x4D004AC6)

// Backwards compatibility aliases for existing references
val TealPrimary = Primary
val TealPrimaryLight = PrimaryContainer
val TealPrimaryDark = OnPrimaryFixed
val TealContainer = PrimaryContainer
val OnTealContainer = OnPrimaryContainer

val DueAmber = DueRed
val DueAmberLight = DueRedContainer
val DueAmberDark = OnDueRedContainer

val PaidGreenLight = PaidGreenContainer
val PaidGreenDark = TertiaryContainer

val AlertRed = DueRed
val AlertRedLight = DueRedContainer

val MicPulseActive = MicActive
val MicPulseWave = Color(0x4D2563EB)
