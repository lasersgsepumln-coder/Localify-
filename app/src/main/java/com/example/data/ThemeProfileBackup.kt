package com.example.data

import com.example.ui.theme.ThemeProfile
import com.example.ui.theme.UiMod
import org.json.JSONObject

/**
 * Lightweight, shareable theme profile serializer/deserializer so users can
 * export/import Localify look-and-feel settings between family devices as JSON.
 */
object ThemeProfileBackup {

    fun toJson(profile: ThemeProfile): String {
        val root = JSONObject().apply {
            put("type", "localify_theme_profile")
            put("schemaVersion", 1)
            put("exportedAt", System.currentTimeMillis())
            put("uiMod", profile.uiMod.id)
            put("isLightMode", profile.isLightMode)
            put("accentColorArgb", profile.accentColorArgb)
            put("customAccentEnabled", profile.customAccentEnabled)
            put("baseColorArgb", profile.baseColorArgb)
            put("customBaseEnabled", profile.customBaseEnabled)
            put("wallpaperScrimAlpha", profile.wallpaperScrimAlpha.toDouble())
            put("wallpaperBlurDp", profile.wallpaperBlurDp.toDouble())
        }
        return root.toString(2)
    }

    fun fromJson(rawJson: String, currentWallpaperPath: String?): ThemeProfile {
        val root = JSONObject(rawJson)
        val uiMod = UiMod.fromId(root.optString("uiMod", UiMod.GLASS.id))
        val isLight = root.optBoolean("isLightMode", false)
        val accentArgb = root.optLong("accentColorArgb", ThemeProfile.DEFAULT.accentColorArgb)
        val customAccent = root.optBoolean("customAccentEnabled", false)
        val baseArgb = root.optLong("baseColorArgb", ThemeProfile.DEFAULT.baseColorArgb)
        val customBase = root.optBoolean("customBaseEnabled", false)
        val scrim = root.optDouble("wallpaperScrimAlpha", ThemeProfile.DEFAULT.wallpaperScrimAlpha.toDouble())
            .toFloat()
            .coerceIn(0.15f, 0.92f)
        val blur = root.optDouble("wallpaperBlurDp", ThemeProfile.DEFAULT.wallpaperBlurDp.toDouble())
            .toFloat()
            .coerceIn(0f, 24f)

        return ThemeProfile(
            uiMod = uiMod,
            isLightMode = isLight,
            accentColorArgb = accentArgb,
            customAccentEnabled = customAccent,
            baseColorArgb = baseArgb,
            customBaseEnabled = customBase,
            // Preserve local device wallpaper file if the shared JSON doesn't contain image bytes
            wallpaperPath = currentWallpaperPath,
            wallpaperScrimAlpha = scrim,
            wallpaperBlurDp = blur
        )
    }
}
