package com.example.stickers

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color

enum class ThemeMode { LIGHT, DARK, SYSTEM }

data class Palette(
    val gradient: IntArray,
    val text: Int,
    val subtext: Int,
    val glassFill: Int,
    val glassStroke: Int,
    val circle: Int,
    val accent: Int
)

val LIGHT_PALETTE = Palette(
    gradient = intArrayOf(Color.parseColor("#FFE3F1"), Color.parseColor("#DCEBFF"), Color.parseColor("#E4FFF3")),
    text = Color.parseColor("#1C1B2E"),
    subtext = Color.parseColor("#6B6880"),
    glassFill = Color.argb(120, 255, 255, 255),
    glassStroke = Color.argb(180, 255, 255, 255),
    circle = Color.argb(70, 255, 255, 255),
    accent = Color.parseColor("#7A5CFF")
)

val DARK_PALETTE = Palette(
    gradient = intArrayOf(Color.parseColor("#0E1A2E"), Color.parseColor("#1C1036"), Color.parseColor("#082A33")),
    text = Color.WHITE,
    subtext = Color.argb(180, 255, 255, 255),
    glassFill = Color.argb(40, 255, 255, 255),
    glassStroke = Color.argb(60, 255, 255, 255),
    circle = Color.argb(35, 255, 255, 255),
    accent = Color.parseColor("#9D8BFF")
)

object Prefs {
    private const val FILE = "restwicker"
    private fun prefs(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun isOnboarded(c: Context) = prefs(c).getBoolean("onboarded", false)
    fun setOnboarded(c: Context) = prefs(c).edit().putBoolean("onboarded", true).apply()
    fun mode(c: Context): ThemeMode =
        ThemeMode.valueOf(prefs(c).getString("theme", ThemeMode.SYSTEM.name)!!)
    fun setMode(c: Context, m: ThemeMode) = prefs(c).edit().putString("theme", m.name).apply()
}

fun isDark(c: Context): Boolean = when (Prefs.mode(c)) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    ThemeMode.SYSTEM ->
        (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
}

fun palette(c: Context): Palette = if (isDark(c)) DARK_PALETTE else LIGHT_PALETTE
