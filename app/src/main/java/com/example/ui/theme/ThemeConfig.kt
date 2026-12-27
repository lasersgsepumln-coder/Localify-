package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb

/**
 * Selectable UI mods for Localify's "Personalización Absoluta" engine.
 */
enum class UiMod(val id: String, val label: String, val description: String) {
    NEON("neon", "Neón", "Negro puro y brillos neón intensos"),
    NIGHT("night", "Noche", "Negro puro con naranja vibrante"),
    MATERIAL_YOU("material_you", "Material You", "Píldoras suaves, radios amplios, Android puro"),
    GLASS("glass", "Glass", "Liquid glass translúcido con tu color base");

    companion object {
        fun fromId(id: String?): UiMod =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GLASS
    }
}

/**
 * Complete user customization profile persisted locally in DataStore and
 * exportable/importable as JSON.
 */
data class ThemeProfile(
    val uiMod: UiMod = UiMod.GLASS,
    val isLightMode: Boolean = false,
    val accentColorArgb: Long = 0xFFC084FCL,
    val customAccentEnabled: Boolean = false,
    val baseColorArgb: Long = 0xFF08070EL,
    val customBaseEnabled: Boolean = false,
    val wallpaperPath: String? = null,
    val wallpaperScrimAlpha: Float = 0.65f,
    val wallpaperBlurDp: Float = 12f
) {
    companion object {
        val DEFAULT = ThemeProfile()

        val BASE_DARK_PRESETS = listOf(
            "Negro puro" to 0xFF000000L,
            "Obsidiana" to 0xFF08070EL,
            "Azul noche" to 0xFF07111FL,
            "Morado" to 0xFF140A24L,
            "Verde bosque" to 0xFF071710L,
            "Vino" to 0xFF1B0912L
        )

        val BASE_LIGHT_PRESETS = listOf(
            "Blanco puro" to 0xFFFFFFFFL,
            "Nube" to 0xFFF4F6FAL,
            "Marfil" to 0xFFF8F4ECL,
            "Lavanda" to 0xFFF3EFFAL,
            "Menta" to 0xFFEEF7F2L,
            "Durazno" to 0xFFFDF2ECL
        )

        val ACCENT_QUICK_SWATCHES = listOf(
            0xFFC084FCL, // Lila neón
            0xFF1ED760L, // Verde Spotify
            0xFFFF6B00L, // Naranja puro (Noche)
            0xFF00E5FFL, // Cian neón
            0xFFFF2E93L, // Magenta neón
            0xFFFFD600L, // Amarillo eléctrico
            0xFF6366F1L, // Índigo Material
            0xFFFF4D4DL  // Coral brillante
        )
    }

    fun resolvedAccentColor(legacyAccent: AccentTheme): Color {
        if (customAccentEnabled) {
            return Color(accentColorArgb.toInt()).copy(alpha = 1f)
        }
        return when (uiMod) {
            UiMod.NEON -> if (legacyAccent == AccentTheme.CLASSIC_GREEN) Color(0xFF00FF87) else Color(0xFFD946EF)
            UiMod.NIGHT -> Color(0xFFFF6B00)
            UiMod.MATERIAL_YOU -> if (isLightMode) Color(0xFF5B4BDB) else Color(0xFFC4B5FD)
            UiMod.GLASS -> if (legacyAccent == AccentTheme.CLASSIC_GREEN) GreenPrimary else LilacPrimary
        }
    }

    fun resolvedBaseColor(): Color {
        if (customBaseEnabled) {
            val raw = Color(baseColorArgb.toInt()).copy(alpha = 1f)
            // Keep light mode light and dark mode dark if user only toggled mode without repicking
            return if (isLightMode && raw.luminance() < 0.35f) {
                Color(0xFFF6F7FB)
            } else if (!isLightMode && raw.luminance() > 0.65f) {
                Color(0xFF08070E)
            } else {
                raw
            }
        }
        if (isLightMode) {
            return when (uiMod) {
                UiMod.MATERIAL_YOU -> Color(0xFFF4F6FB)
                else -> Color(0xFFFFFFFF)
            }
        }
        return when (uiMod) {
            UiMod.NEON, UiMod.NIGHT -> Color(0xFF000000)
            UiMod.MATERIAL_YOU -> Color(0xFF0F1016)
            UiMod.GLASS -> Color(0xFF08070E)
        }
    }
}

object ThemeColorMath {
    fun shiftColor(base: Color, towardWhite: Float): Color {
        val factor = towardWhite.coerceIn(-1f, 1f)
        return if (factor >= 0f) {
            Color(
                red = base.red + (1f - base.red) * factor,
                green = base.green + (1f - base.green) * factor,
                blue = base.blue + (1f - base.blue) * factor,
                alpha = 1f
            )
        } else {
            val k = 1f + factor
            Color(
                red = base.red * k,
                green = base.green * k,
                blue = base.blue * k,
                alpha = 1f
            )
        }
    }

    fun blend(a: Color, b: Color, ratioB: Float): Color {
        val t = ratioB.coerceIn(0f, 1f)
        val inv = 1f - t
        return Color(
            red = a.red * inv + b.red * t,
            green = a.green * inv + b.green * t,
            blue = a.blue * inv + b.blue * t,
            alpha = 1f
        )
    }

    fun contrastingContentColor(bg: Color): Color {
        return if (bg.luminance() > 0.45f) Color(0xFF101218) else Color(0xFFFAF9FD)
    }

    fun complementaryAccent(accent: Color, uiMod: UiMod, isLight: Boolean): Color {
        if (uiMod == UiMod.NIGHT) {
            return if (isLight) Color(0xFFEA580C) else Color(0xFFFFA94D)
        }
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(accent.toArgb(), hsv)
        hsv[0] = (hsv[0] + 135f) % 360f
        hsv[1] = if (uiMod == UiMod.NEON) 0.95f else hsv[1].coerceIn(0.45f, 0.85f)
        hsv[2] = if (isLight) hsv[2].coerceIn(0.42f, 0.72f) else hsv[2].coerceIn(0.80f, 1.0f)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    fun toHexRgb(argb: Long): String {
        return "#%06X".format(argb.toInt() and 0xFFFFFF)
    }
}
