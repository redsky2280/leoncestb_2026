package com.example.leoncestb

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * Exact colour palette for a Live TV Pro interface.
 */
data class LiveTvPalette(
    val background: Color,
    val glass: Color,
    val frostedGlass: Color,
    val selectedSurface: Color,
    val borderHairline: Color,
    val accent: Color,
    val focusRing: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val liveBadge: Color,
    val trackBg: Color,
    val replayBg: Color,
    val replayText: Color,
    val onAccentText: Color
)

/**
 * Live TV Pro interface selector stored in app preferences.
 *
 * - AURUM: Aurum Cine-Glass Cinema Split-Stage browser (#050507 / #D4AF37) + Velvet Nocturne's 0ms instant fullscreen OSD drawer.
 * - NOCTURNE: Velvet Nocturne Full-Bleed Ambient Overlay (#0C0710 / #E8998D) with frosted left dual-drawer + sleek bottom Now/Next OSD bar.
 */
object LiveTvProStyle {
    const val AURUM = "aurum"
    const val NOCTURNE = "nocturne"
    private const val PREF_KEY = "live_tv_pro_style"

    var current by mutableStateOf(AURUM)
        private set

    val aurumPalette = LiveTvPalette(
        background = Color(0xFF050507),       // OLED Obsidian
        glass = Color(0xFF111217),            // Smoked Glass
        frostedGlass = Color(0xE0111217),     // Frosted Smoked Glass (OSD)
        selectedSurface = Color(0xFF1D1A12),  // Warm Obsidian-Gold tint
        borderHairline = Color(0x33D4AF37),   // Subtle Champagne Gold hairline
        accent = Color(0xFFD4AF37),           // Champagne Gold
        focusRing = Color(0xFFF5D061),        // Gold Focus Ring
        textPrimary = Color(0xFFF7F4EB),      // Soft Ivory
        textMuted = Color(0xFFA09B8E),        // Warm Stone Ivory
        liveBadge = Color(0xFFE11D48),
        trackBg = Color(0x28F7F4EB),
        replayBg = Color(0x24D4AF37),
        replayText = Color(0xFFF5D061),
        onAccentText = Color(0xFF050507)
    )

    val nocturnePalette = LiveTvPalette(
        background = Color(0xFF0C0710),       // Velvet Aubergine
        glass = Color(0xFF1B1026),            // Plum Glass
        frostedGlass = Color(0xDE1B1026),     // Frosted Plum Glass (OSD)
        selectedSurface = Color(0xFF2B1A3D),  // Deep Plum selection
        borderHairline = Color(0x38E8998D),   // Subtle Rose-Bronze hairline
        accent = Color(0xFFE8998D),           // Rose-Bronze
        focusRing = Color(0xFFC4B5FD),        // Soft Lavender Focus Ring
        textPrimary = Color(0xFFFAF5F0),      // Warm Ivory
        textMuted = Color(0xFFB5A4C7),        // Soft Lilac-Muted
        liveBadge = Color(0xFFE85D75),
        trackBg = Color(0x28FAF5F0),
        replayBg = Color(0x26E8998D),
        replayText = Color(0xFFE8998D),
        onAccentText = Color(0xFF0C0710)
    )

    fun paletteFor(style: String = current): LiveTvPalette =
        if (style == NOCTURNE) nocturnePalette else aurumPalette

    fun load(context: Context) {
        current = context.getSharedPreferences("leonce_settings", Context.MODE_PRIVATE)
            .getString(PREF_KEY, AURUM)
            ?.takeIf { it == AURUM || it == NOCTURNE }
            ?: AURUM
    }

    fun set(context: Context, style: String) {
        val clean = if (style == NOCTURNE) NOCTURNE else AURUM
        current = clean
        context.getSharedPreferences("leonce_settings", Context.MODE_PRIVATE)
            .edit()
            .putString(PREF_KEY, clean)
            .apply()
    }

    fun label(style: String): String = when (style) {
        NOCTURNE -> "Velvet Nocturne"
        else -> "Aurum Cine-Glass"
    }

    fun shortCaption(style: String): String = when (style) {
        NOCTURNE -> "Full-Bleed Ambient Overlay · Aubergine & Rose-Bronze"
        else -> "Cinema Split-Stage + Instant OSD · Obsidian & Gold"
    }

    fun caption(style: String): String = when (style) {
        NOCTURNE -> "Deep Aubergine (#0C0710) & Rose-Bronze (#E8998D). Tuned channel plays 100% full-bleed behind a frosted left dual-drawer and bottom Now/Next OSD bar with 0ms fullscreen."
        else -> "OLED Obsidian (#050507) & Champagne Gold (#D4AF37). Cinema Split-Stage browser with top filter pills, 210dp groups, inline EPG progress, and instant 0ms OSD drawer in fullscreen."
    }
}
