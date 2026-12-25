package com.example.leoncestb

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * Exact colour palette for a Movies & Series Pro interface.
 */
data class VodProPalette(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val selectedSurface: Color,
    val borderHairline: Color,
    val accent: Color,
    val focusRing: Color,
    val progressFill: Color,
    val progressTrack: Color,
    val badgeBg: Color,
    val badgeText: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val onAccentText: Color
)

/**
 * Movies & Series Pro interface selector stored in app preferences.
 *
 * - AURUM: Aurum Cine-Glass Hub (#050507 / #D4AF37) — slim left quick-access rail + Continue Watching + 2026 + Recently Added.
 * - NOCTURNE: Velvet Nocturne Theatre (#0C0710 / #E8998D) — top pill bar + focused Spotlight preview stage + horizontal rails.
 * - OBSIDIAN: Obsidian Split-Drawer (#070B14 / #10B981) — readable 210dp left category drawer + top search/filters + rails & grid.
 */
object VodProStyle {
    const val AURUM = "aurum"
    const val NOCTURNE = "nocturne"
    const val OBSIDIAN = "obsidian"
    private const val PREF_KEY = "vod_pro_style"

    var current by mutableStateOf(AURUM)
        private set

    val aurumPalette = VodProPalette(
        background = Color(0xFF050507),
        surface = Color(0xFF111217),
        surfaceElevated = Color(0xFF181920),
        selectedSurface = Color(0xFF211C12),
        borderHairline = Color(0x38D4AF37),
        accent = Color(0xFFD4AF37),
        focusRing = Color(0xFFF5D061),
        progressFill = Color(0xFFD4AF37),
        progressTrack = Color(0x33F7F4EB),
        badgeBg = Color(0xFFD4AF37),
        badgeText = Color(0xFF050507),
        textPrimary = Color(0xFFF7F4EB),
        textMuted = Color(0xFFA09B8E),
        onAccentText = Color(0xFF050507)
    )

    val nocturnePalette = VodProPalette(
        background = Color(0xFF0C0710),
        surface = Color(0xFF1B1026),
        surfaceElevated = Color(0xFF251635),
        selectedSurface = Color(0xFF2F1D45),
        borderHairline = Color(0x40E8998D),
        accent = Color(0xFFE8998D),
        focusRing = Color(0xFFC4B5FD),
        progressFill = Color(0xFFE8998D),
        progressTrack = Color(0x33FAF5F0),
        badgeBg = Color(0xFFE8998D),
        badgeText = Color(0xFF0C0710),
        textPrimary = Color(0xFFFAF5F0),
        textMuted = Color(0xFFB5A4C7),
        onAccentText = Color(0xFF0C0710)
    )

    val obsidianPalette = VodProPalette(
        background = Color(0xFF070B14),
        surface = Color(0xFF111A2B),
        surfaceElevated = Color(0xFF162238),
        selectedSurface = Color(0xFF192F4A),
        borderHairline = Color(0x3338BDF8),
        accent = Color(0xFF38BDF8),
        focusRing = Color(0xFF10B981),
        progressFill = Color(0xFF10B981),
        progressTrack = Color(0x33F5F8FF),
        badgeBg = Color(0xFF38BDF8),
        badgeText = Color(0xFF070B14),
        textPrimary = Color(0xFFF5F8FF),
        textMuted = Color(0xFF8C9BB2),
        onAccentText = Color(0xFF070B14)
    )

    val allStyles = listOf(AURUM, NOCTURNE, OBSIDIAN)

    fun paletteFor(style: String = current): VodProPalette = when (style) {
        NOCTURNE -> nocturnePalette
        OBSIDIAN -> obsidianPalette
        else -> aurumPalette
    }

    fun load(context: Context) {
        current = context.getSharedPreferences("leonce_settings", Context.MODE_PRIVATE)
            .getString(PREF_KEY, AURUM)
            ?.takeIf { it in allStyles }
            ?: AURUM
    }

    fun set(context: Context, style: String) {
        val clean = if (style in allStyles) style else AURUM
        current = clean
        context.getSharedPreferences("leonce_settings", Context.MODE_PRIVATE)
            .edit()
            .putString(PREF_KEY, clean)
            .apply()
    }

    fun next(style: String = current): String {
        val idx = allStyles.indexOf(style).coerceAtLeast(0)
        return allStyles[(idx + 1) % allStyles.size]
    }

    fun label(style: String): String = when (style) {
        NOCTURNE -> "Velvet Nocturne Theatre"
        OBSIDIAN -> "Obsidian Split-Drawer"
        else -> "Aurum Cine-Glass Hub"
    }

    fun shortLabel(style: String): String = when (style) {
        NOCTURNE -> "Velvet Nocturne"
        OBSIDIAN -> "Obsidian Drawer"
        else -> "Aurum Cine-Glass"
    }

    fun caption(style: String): String = when (style) {
        NOCTURNE -> "Aubergine & Rose-Bronze (#0C0710 / #E8998D). Top pill tabs + live focused Spotlight stage + Continue Watching, 2026 & Recently Added."
        OBSIDIAN -> "Midnight Slate & Emerald (#070B14 / #10B981). Full-label 210dp left category drawer + top search & chips + progress rails."
        else -> "OLED Obsidian & Champagne Gold (#050507 / #D4AF37). Slim quick-access icon rail + Continue Watching, 2026 Releases & Recently Added."
    }
}
