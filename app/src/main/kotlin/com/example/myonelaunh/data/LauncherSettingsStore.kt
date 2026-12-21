package com.example.myonelaunh.data

import android.content.Context
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import org.json.JSONObject

data class LauncherSettings(
    val themeMode: String = "DARK",
    val accentIndex: Int = 0,
    val wallpaperUri: String? = null,
    val wallpaperDim: Float = 0.35f
) {
    val isLight: Boolean get() = themeMode == "LIGHT"
}

val MetroAccentColors: List<Color> = listOf(
    Color(0xFF1BA1E2), // Cyan
    Color(0xFF0078D7), // Blue
    Color(0xFF60A917), // Green
    Color(0xFFD80073), // Magenta
    Color(0xFFFA6800), // Orange
    Color(0xFF6A00FF), // Purple
    Color(0xFFE51400), // Red
    Color(0xFF008272)  // Teal
)

object LauncherSettingsStore {

    private const val PREFS = "launcher_settings"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_ACCENT = "accent_idx"
    private const val KEY_WALLPAPER = "wallpaper_uri"
    private const val KEY_DIM = "wallpaper_dim"

    private const val PREFS_TILES = "launcher_tiles"
    private const val KEY_TILES = "tiles_json"
    private const val PREFS_QUICK = "launcher_quick_access"
    private const val KEY_FAVORITES = "favorites_json"
    private const val KEY_DOCK = "dock_json"
    private const val KEY_DOCK_INIT = "dock_initialized"

    fun load(context: Context): LauncherSettings {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return LauncherSettings(
            themeMode = p.getString(KEY_THEME, "DARK") ?: "DARK",
            accentIndex = p.getInt(KEY_ACCENT, 0).coerceIn(0, MetroAccentColors.size - 1),
            wallpaperUri = p.getString(KEY_WALLPAPER, null),
            wallpaperDim = p.getFloat(KEY_DIM, 0.35f).coerceIn(0f, 0.75f)
        )
    }

    fun save(context: Context, s: LauncherSettings) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME, s.themeMode)
            .putInt(KEY_ACCENT, s.accentIndex)
            .putString(KEY_WALLPAPER, s.wallpaperUri)
            .putFloat(KEY_DIM, s.wallpaperDim)
            .apply()
    }

    fun resetLayout(context: Context) {
        context.getSharedPreferences(PREFS_TILES, Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences(PREFS_QUICK, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun exportBackupJson(context: Context): String {
        val root = JSONObject()
        root.put("version", 1)

        val settingsPrefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val settingsObj = JSONObject()
        settingsObj.put(KEY_THEME, settingsPrefs.getString(KEY_THEME, "DARK"))
        settingsObj.put(KEY_ACCENT, settingsPrefs.getInt(KEY_ACCENT, 0))
        settingsObj.put(KEY_WALLPAPER, settingsPrefs.getString(KEY_WALLPAPER, null) ?: JSONObject.NULL)
        settingsObj.put(KEY_DIM, settingsPrefs.getFloat(KEY_DIM, 0.35f).toDouble())
        root.put("settings", settingsObj)

        val tilesPrefs = context.getSharedPreferences(PREFS_TILES, Context.MODE_PRIVATE)
        root.put("tiles_json", tilesPrefs.getString(KEY_TILES, "") ?: "")

        val quickPrefs = context.getSharedPreferences(PREFS_QUICK, Context.MODE_PRIVATE)
        root.put("favorites_json", quickPrefs.getString(KEY_FAVORITES, "") ?: "")
        root.put("dock_json", quickPrefs.getString(KEY_DOCK, "") ?: "")
        root.put("dock_initialized", quickPrefs.getBoolean(KEY_DOCK_INIT, false))

        return root.toString(2)
    }

    fun importBackupJson(context: Context, jsonText: String): Boolean {
        return runCatching {
            val root = JSONObject(jsonText)
            val settingsObj = root.optJSONObject("settings")
            if (settingsObj != null) {
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_THEME, settingsObj.optString(KEY_THEME, "DARK"))
                    .putInt(KEY_ACCENT, settingsObj.optInt(KEY_ACCENT, 0))
                    .putString(
                        KEY_WALLPAPER,
                        if (settingsObj.isNull(KEY_WALLPAPER)) null
                        else settingsObj.optString(KEY_WALLPAPER, null)
                    )
                    .putFloat(KEY_DIM, settingsObj.optDouble(KEY_DIM, 0.35).toFloat())
                    .apply()
            }
            if (root.has("tiles_json")) {
                context.getSharedPreferences(PREFS_TILES, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_TILES, root.optString("tiles_json", ""))
                    .apply()
            }
            val quickEdit = context.getSharedPreferences(PREFS_QUICK, Context.MODE_PRIVATE).edit()
            if (root.has("favorites_json")) {
                quickEdit.putString(KEY_FAVORITES, root.optString("favorites_json", ""))
            }
            if (root.has("dock_json")) {
                quickEdit.putString(KEY_DOCK, root.optString("dock_json", ""))
            }
            if (root.has("dock_initialized")) {
                quickEdit.putBoolean(KEY_DOCK_INIT, root.optBoolean("dock_initialized", false))
            }
            quickEdit.apply()
            true
        }.getOrDefault(false)
    }
}