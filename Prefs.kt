package com.edgedock.gamer

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color

object Prefs {
    private const val FILE = "edgedock_prefs"

    const val KEY_ENABLED = "enabled"
    const val KEY_ACCENT = "accent"
    const val KEY_SIDE_RIGHT = "side_right"
    const val KEY_VERTICAL = "vertical_pct"
    const val KEY_ALPHA = "idle_alpha"
    const val KEY_STYLE_PILL = "style_pill"
    const val KEY_ICON_SIZE = "icon_size_dp"
    const val KEY_APPS = "pinned_apps"

    const val ACCENT_CYAN = 0
    const val ACCENT_PURPLE = 1
    const val ACCENT_GREEN = 2

    fun sp(context: Context): SharedPreferences =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean =
        sp(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, value: Boolean) {
        sp(context).edit().putBoolean(KEY_ENABLED, value).apply()
    }

    fun getAccentIndex(context: Context): Int =
        sp(context).getInt(KEY_ACCENT, ACCENT_CYAN)

    fun setAccentIndex(context: Context, index: Int) {
        sp(context).edit().putInt(KEY_ACCENT, index.coerceIn(0, 2)).apply()
    }

    fun getAccentColor(context: Context): Int = when (getAccentIndex(context)) {
        ACCENT_PURPLE -> Color.parseColor("#B026FF")
        ACCENT_GREEN -> Color.parseColor("#00FF88")
        else -> Color.parseColor("#00F0FF")
    }

    fun isSideRight(context: Context): Boolean =
        sp(context).getBoolean(KEY_SIDE_RIGHT, true)

    fun setSideRight(context: Context, right: Boolean) {
        sp(context).edit().putBoolean(KEY_SIDE_RIGHT, right).apply()
    }

    fun getVerticalPercent(context: Context): Int =
        sp(context).getInt(KEY_VERTICAL, 45).coerceIn(15, 85)

    fun setVerticalPercent(context: Context, pct: Int) {
        sp(context).edit().putInt(KEY_VERTICAL, pct.coerceIn(15, 85)).apply()
    }

    fun getIdleAlpha(context: Context): Int =
        sp(context).getInt(KEY_ALPHA, 85).coerceIn(25, 100)

    fun setIdleAlpha(context: Context, alpha: Int) {
        sp(context).edit().putInt(KEY_ALPHA, alpha.coerceIn(25, 100)).apply()
    }

    fun isStylePill(context: Context): Boolean =
        sp(context).getBoolean(KEY_STYLE_PILL, true)

    fun setStylePill(context: Context, pill: Boolean) {
        sp(context).edit().putBoolean(KEY_STYLE_PILL, pill).apply()
    }

    fun getIconSizeDp(context: Context): Int =
        sp(context).getInt(KEY_ICON_SIZE, 62).coerceIn(44, 84)

    fun setIconSizeDp(context: Context, dpSize: Int) {
        sp(context).edit().putInt(KEY_ICON_SIZE, dpSize.coerceIn(44, 84)).apply()
    }

    fun getPinnedApps(context: Context): List<String> {
        val raw = sp(context).getString(KEY_APPS, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split("|").filter { it.isNotBlank() }.distinct()
    }

    fun setPinnedApps(context: Context, packages: List<String>) {
        val clean = packages.filter { it.isNotBlank() }.distinct().joinToString("|")
        sp(context).edit().putString(KEY_APPS, clean).apply()
    }
}
