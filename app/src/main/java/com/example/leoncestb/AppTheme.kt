package com.example.leoncestb

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** The app's colour themes. Every screen reads its colours from here, so a change recolours the app. */
object AppTheme {

    const val DEFAULT = "default"
    const val OBSIDIAN = "obsidian"
    const val EXECUTIVE = "executive"
    const val VIOLET = "violet"
    const val AURUM = "aurum"
    const val NOCTURNE = "nocturne"

    private var current by mutableStateOf(DEFAULT)

    private class Palette(val background: Color, val panel: Color, val accent: Color, val focus: Color)

    private fun palette(name: String): Palette = when (name) {
        OBSIDIAN -> Palette(Color(0xFF050507), Color(0xFF111114), Color(0xFFD4AF37), Color(0xFF10B981))
        EXECUTIVE -> Palette(Color(0xFF03140D), Color(0xFF0A2418), Color(0xFF34D399), Color(0xFF10B981))
        VIOLET -> Palette(Color(0xFF0E0718), Color(0xFF1E1030), Color(0xFFC4B5FD), Color(0xFFA78BFA))
        AURUM -> Palette(Color(0xFF050507), Color(0xFF111217), Color(0xFFD4AF37), Color(0xFFF5D061))
        NOCTURNE -> Palette(Color(0xFF0C0710), Color(0xFF1B1026), Color(0xFFE8998D), Color(0xFFC4B5FD))
        else -> Palette(Color(0xFF080D18), Color(0xFF111A2B), Color(0xFF38BDF8), Color(0xFF10B981))
    }

    val name: String get() = current
    val background: Color get() = palette(current).background
    val panel: Color get() = palette(current).panel
    val accent: Color get() = palette(current).accent
    val focus: Color get() = palette(current).focus

    fun load(context: Context) {
        current = context.getSharedPreferences("leonce_settings", Context.MODE_PRIVATE)
            .getString("app_theme", DEFAULT) ?: DEFAULT
    }

    fun set(context: Context, name: String) {
        current = name
        context.getSharedPreferences("leonce_settings", Context.MODE_PRIVATE).edit().putString("app_theme", name).apply()
    }

    fun next(name: String): String = when (name) {
        DEFAULT -> AURUM
        AURUM -> NOCTURNE
        NOCTURNE -> OBSIDIAN
        OBSIDIAN -> EXECUTIVE
        EXECUTIVE -> VIOLET
        else -> DEFAULT
    }

    fun label(name: String): String = when (name) {
        AURUM -> "Aurum Cine-Glass"
        NOCTURNE -> "Velvet Nocturne"
        OBSIDIAN -> "Obsidian Luxe"
        EXECUTIVE -> "Emerald Executive"
        VIOLET -> "Royal Violet"
        else -> "Default"
    }

    fun caption(name: String): String = when (name) {
        AURUM -> "OLED Obsidian with Champagne Gold accents and Gold focus rings."
        NOCTURNE -> "Velvet Aubergine & Plum Glass with Rose-Bronze and Soft Lavender highlights."
        OBSIDIAN -> "Glossy near-black with warm gold accents, for dark rooms and OLED screens."
        EXECUTIVE -> "Deep green-black with emerald highlights, a refined and professional look."
        VIOLET -> "Deep violet-black with lavender accents and violet focus rings."
        else -> "The original navy theme with sky-blue accents."
    }
}
