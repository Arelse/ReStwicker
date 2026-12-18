package com.example.stickers

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color

enum class ThemeMode { LIGHT, DARK, GREY, SYSTEM }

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

/** Black-glass UI on a dark gradient. */
val DARK_PALETTE = Palette(
    gradient = intArrayOf(Color.parseColor("#0A0F1A"), Color.parseColor("#120B1F"), Color.parseColor("#06161B")),
    text = Color.WHITE,
    subtext = Color.argb(170, 255, 255, 255),
    glassFill = Color.argb(130, 0, 0, 0),
    glassStroke = Color.argb(45, 255, 255, 255),
    circle = Color.argb(35, 255, 255, 255),
    accent = Color.parseColor("#9D8BFF")
)

/** Grey-black theme: grey gradient with black-glass UI. */
val GREY_PALETTE = Palette(
    gradient = intArrayOf(Color.parseColor("#3A3A3F"), Color.parseColor("#2A2A2E"), Color.parseColor("#4A4A50")),
    text = Color.WHITE,
    subtext = Color.argb(170, 255, 255, 255),
    glassFill = Color.argb(120, 0, 0, 0),
    glassStroke = Color.argb(45, 255, 255, 255),
    circle = Color.argb(40, 255, 255, 255),
    accent = Color.parseColor("#E6E6EE")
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

private fun systemDark(c: Context) =
    (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

fun palette(c: Context): Palette = when (Prefs.mode(c)) {
    ThemeMode.LIGHT -> LIGHT_PALETTE
    ThemeMode.DARK -> DARK_PALETTE
    ThemeMode.GREY -> GREY_PALETTE
    ThemeMode.SYSTEM -> if (systemDark(c)) DARK_PALETTE else LIGHT_PALETTE
}
