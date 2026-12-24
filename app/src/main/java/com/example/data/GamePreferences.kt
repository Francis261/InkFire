package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.game.AimMode
import com.example.ui.theme.ArenaThemeMode

class GamePreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("inkfire_prefs", Context.MODE_PRIVATE)

    var bestScore: Int
        get() = prefs.getInt(KEY_BEST_SCORE, 0)
        set(value) = prefs.edit().putInt(KEY_BEST_SCORE, value).apply()

    var bestWave: Int
        get() = prefs.getInt(KEY_BEST_WAVE, 1)
        set(value) = prefs.edit().putInt(KEY_BEST_WAVE, value).apply()

    var soundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_SOUND_ENABLED, value).apply()

    var hapticsEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, value).apply()

    var themeMode: ArenaThemeMode
        get() {
            val raw = prefs.getString(KEY_THEME_MODE, ArenaThemeMode.NOIR.name)
            return ArenaThemeMode.entries.firstOrNull { it.name == raw } ?: ArenaThemeMode.NOIR
        }
        set(value) = prefs.edit().putString(KEY_THEME_MODE, value.name).apply()

    var aimMode: AimMode
        get() {
            val raw = prefs.getString(KEY_AIM_MODE, AimMode.SMART.name)
            return AimMode.entries.firstOrNull { it.name == raw } ?: AimMode.SMART
        }
        set(value) = prefs.edit().putString(KEY_AIM_MODE, value.name).apply()

    private companion object {
        const val KEY_BEST_SCORE = "best_score"
        const val KEY_BEST_WAVE = "best_wave"
        const val KEY_SOUND_ENABLED = "sound_enabled"
        const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_AIM_MODE = "aim_mode"
    }
}
