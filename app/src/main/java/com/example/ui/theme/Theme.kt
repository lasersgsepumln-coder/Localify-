package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class AccentTheme(val id: String, val label: String) {
    CLASSIC_GREEN("green", "Verde neón"),
    LILAC_GLASS("lilac", "Lila glass");

    companion object {
        fun fromId(id: String?): AccentTheme =
            entries.firstOrNull { it.id == id } ?: LILAC_GLASS
    }
}

@Immutable
data class LocalifyExtras(
    val accentTheme: AccentTheme,
    val themeProfile: ThemeProfile,
    val isLightMode: Boolean,
    val baseColor: Color,
    val glassCardColor: Color,
    val glassBorderColor: Color,
    val glassGlowColor: Color,
    val secondaryGlowColor: Color,
    val secondaryAccent: Color,
    val miniPlayerBg: Color,
    val navBarBg: Color,
    val isGlassMode: Boolean,
    val cardCornerDp: Dp,
    val pillCornerDp: Dp
)

val LocalLocalifyExtras = staticCompositionLocalOf {
    LocalifyExtras(
        accentTheme = AccentTheme.LILAC_GLASS,
        themeProfile = ThemeProfile.DEFAULT,
        isLightMode = false,
        baseColor = LilacBackground,
        glassCardColor = Color(0xC2181428),
        glassBorderColor = LilacGlassBorder,
        glassGlowColor = LilacGlassTint,
        secondaryGlowColor = GreenGlassTint,
        secondaryAccent = LilacSecondary,
        miniPlayerBg = Color(0xEE1C1630),
        navBarBg = Color(0xF20A0812),
        isGlassMode = true,
        cardCornerDp = 16.dp,
        pillCornerDp = 14.dp
    )
}

@Composable
fun LocalifyTheme(
    accentTheme: AccentTheme = AccentTheme.LILAC_GLASS,
    themeProfile: ThemeProfile = ThemeProfile.DEFAULT,
    content: @Composable () -> Unit
) {
    val isLight = themeProfile.isLightMode
    val mod = themeProfile.uiMod
    val primary = themeProfile.resolvedAccentColor(accentTheme)
    val base = themeProfile.resolvedBaseColor()
    val secondary = ThemeColorMath.complementaryAccent(primary, mod, isLight)
    val onPrimary = ThemeColorMath.contrastingContentColor(primary)
    val onSecondary = ThemeColorMath.contrastingContentColor(secondary)

    val surfaceLowest = base
    val surfaceLow = if (isLight) {
        ThemeColorMath.blend(base, Color(0xFF1A1C26), 0.03f)
    } else {
        ThemeColorMath.blend(base, Color.White, 0.04f)
    }
    val surface = if (isLight) {
        ThemeColorMath.blend(base, Color(0xFF1A1C26), 0.05f)
    } else {
        ThemeColorMath.blend(base, Color.White, 0.07f)
    }
    val surfaceHigh = if (isLight) {
        ThemeColorMath.blend(base, Color(0xFF1A1C26), 0.09f)
    } else {
        ThemeColorMath.blend(base, Color.White, 0.11f)
    }
    val surfaceHighest = if (isLight) {
        ThemeColorMath.blend(base, Color(0xFF1A1C26), 0.14f)
    } else {
        ThemeColorMath.blend(base, Color.White, 0.16f)
    }

    val onBg = if (isLight) Color(0xFF12131A) else Color(0xFFF6F6FA)
    val onSurfaceVar = if (isLight) Color(0xFF535768) else Color(0xFFB7BACB)
    val primaryContainer = if (isLight) {
        ThemeColorMath.blend(base, primary, 0.18f)
    } else {
        ThemeColorMath.blend(base, primary, 0.24f)
    }
    val onPrimaryContainer = if (isLight) {
        ThemeColorMath.blend(primary, Color.Black, 0.45f)
    } else {
        ThemeColorMath.blend(primary, Color.White, 0.72f)
    }
    val secondaryContainer = surfaceHigh
    val outline = when {
        mod == UiMod.NEON -> primary.copy(alpha = 0.65f)
        mod == UiMod.NIGHT -> primary.copy(alpha = 0.48f)
        isLight -> Color(0x2612131A)
        else -> primary.copy(alpha = 0.28f)
    }
    val outlineVariant = if (isLight) Color(0x1812131A) else Color(0x22FFFFFF)

    val colorScheme = if (isLight) {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onBg,
            tertiary = secondary,
            background = base,
            onBackground = onBg,
            surface = surface,
            onSurface = onBg,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = onSurfaceVar,
            surfaceContainerLowest = surfaceLowest,
            surfaceContainerLow = surfaceLow,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceHighest,
            outline = outline,
            outlineVariant = outlineVariant,
            error = Color(0xFFD92D20),
            errorContainer = Color(0xFFFEE4E2),
            onError = Color.White,
            onErrorContainer = Color(0xFF7A271A)
        )
    } else {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onBg,
            tertiary = secondary,
            background = base,
            onBackground = onBg,
            surface = surface,
            onSurface = onBg,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = onSurfaceVar,
            surfaceContainerLowest = surfaceLowest,
            surfaceContainerLow = surfaceLow,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceHighest,
            outline = outline,
            outlineVariant = outlineVariant,
            error = ErrorCoral,
            errorContainer = ErrorContainerDark,
            onError = Color(0xFF2B080A),
            onErrorContainer = Color(0xFFFFDAD6)
        )
    }

    val glassCardColor = when (mod) {
        UiMod.GLASS -> if (isLight) {
            ThemeColorMath.blend(base, Color.White, 0.35f).copy(alpha = 0.72f)
        } else {
            ThemeColorMath.blend(base, primary, 0.08f).copy(alpha = 0.68f)
        }
        UiMod.NEON -> surface.copy(alpha = if (themeProfile.wallpaperPath != null) 0.86f else 0.96f)
        UiMod.NIGHT -> surface.copy(alpha = if (themeProfile.wallpaperPath != null) 0.86f else 0.96f)
        UiMod.MATERIAL_YOU -> surfaceHigh.copy(alpha = if (themeProfile.wallpaperPath != null) 0.88f else 0.98f)
    }

    val glassBorderColor = when (mod) {
        UiMod.NEON -> primary.copy(alpha = 0.58f)
        UiMod.NIGHT -> primary.copy(alpha = 0.34f)
        UiMod.GLASS -> if (isLight) Color(0x3812131A) else primary.copy(alpha = 0.32f)
        UiMod.MATERIAL_YOU -> Color.Transparent
    }

    val miniPlayerBg = when (mod) {
        UiMod.GLASS -> ThemeColorMath.blend(base, primary, 0.14f).copy(alpha = if (isLight) 0.90f else 0.88f)
        UiMod.MATERIAL_YOU -> primaryContainer.copy(alpha = 0.96f)
        UiMod.NEON -> ThemeColorMath.blend(base, primary, 0.10f).copy(alpha = 0.95f)
        UiMod.NIGHT -> ThemeColorMath.blend(base, primary, 0.09f).copy(alpha = 0.96f)
    }

    val navBarBg = when (mod) {
        UiMod.GLASS -> base.copy(alpha = if (isLight) 0.88f else 0.84f)
        UiMod.MATERIAL_YOU -> surface.copy(alpha = 0.96f)
        else -> base.copy(alpha = 0.96f)
    }

    val cardCorner = when (mod) {
        UiMod.MATERIAL_YOU -> 26.dp
        UiMod.GLASS -> 18.dp
        UiMod.NEON -> 14.dp
        UiMod.NIGHT -> 16.dp
    }
    val pillCorner = when (mod) {
        UiMod.MATERIAL_YOU -> 28.dp
        UiMod.GLASS -> 16.dp
        else -> 12.dp
    }

    val shapes = Shapes(
        extraSmall = RoundedCornerShape(if (mod == UiMod.MATERIAL_YOU) 10.dp else 6.dp),
        small = RoundedCornerShape(if (mod == UiMod.MATERIAL_YOU) 16.dp else 10.dp),
        medium = RoundedCornerShape(pillCorner),
        large = RoundedCornerShape(cardCorner),
        extraLarge = RoundedCornerShape(if (mod == UiMod.MATERIAL_YOU) 32.dp else 24.dp)
    )

    val extras = LocalifyExtras(
        accentTheme = accentTheme,
        themeProfile = themeProfile,
        isLightMode = isLight,
        baseColor = base,
        glassCardColor = glassCardColor,
        glassBorderColor = glassBorderColor,
        glassGlowColor = primary.copy(alpha = if (mod == UiMod.NEON) 0.24f else 0.18f),
        secondaryGlowColor = secondary.copy(alpha = if (isLight) 0.12f else 0.16f),
        secondaryAccent = secondary,
        miniPlayerBg = miniPlayerBg,
        navBarBg = navBarBg,
        isGlassMode = mod == UiMod.GLASS,
        cardCornerDp = cardCorner,
        pillCornerDp = pillCorner
    )

    CompositionLocalProvider(LocalLocalifyExtras provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LocalifyTypography,
            shapes = shapes,
            content = content
        )
    }
}
