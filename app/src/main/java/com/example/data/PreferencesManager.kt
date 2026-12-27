package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AccentTheme
import com.example.ui.theme.ThemeProfile
import com.example.ui.theme.UiMod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.localifyDataStore: DataStore<Preferences> by preferencesDataStore(name = "localify_prefs")

enum class EqPreset(val id: String, val label: String, val bandOffsetsMb: List<Short>) {
    FLAT("flat", "Plano", listOf(0, 0, 0, 0, 0)),
    BASS("bass", "Graves+", listOf(500, 350, 0, -100, 100)),
    VOCAL("vocal", "Pódcast", listOf(-200, 0, 400, 350, -100)),
    POP("pop", "Pop", listOf(-100, 200, 350, 150, -100)),
    ROCK("rock", "Rock", listOf(400, 200, -100, 250, 450)),
    NIGHT("night", "Nocturno", listOf(200, 150, -50, -150, -250));

    companion object {
        fun fromId(id: String?): EqPreset =
            entries.firstOrNull { it.id == id } ?: FLAT
    }
}

enum class RepeatMode {
    OFF, ALL, ONE
}

data class UserPrefs(
    val accentTheme: AccentTheme = AccentTheme.LILAC_GLASS,
    val eqPreset: EqPreset = EqPreset.FLAT,
    val playbackSpeed: Float = 1.0f,
    val lastTrackId: Long = -1L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val crossfadeSeconds: Int = 0,
    val normalizeVolume: Boolean = false,
    val autoSyncOnLaunch: Boolean = true,
    val mixWithOtherApps: Boolean = true,
    val themeProfile: ThemeProfile = ThemeProfile.DEFAULT
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val LAST_TRACK_ID = longPreferencesKey("last_track_id")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val NORMALIZE_VOLUME = booleanPreferencesKey("normalize_volume")
        val AUTO_SYNC_ON_LAUNCH = booleanPreferencesKey("auto_sync_on_launch")
        val MIX_WITH_OTHER_APPS = booleanPreferencesKey("mix_with_other_apps")
        // Personalización Absoluta theme profile
        val UI_MOD = stringPreferencesKey("ui_mod")
        val IS_LIGHT_MODE = booleanPreferencesKey("is_light_mode")
        val ACCENT_COLOR_ARGB = longPreferencesKey("accent_color_argb")
        val CUSTOM_ACCENT_ENABLED = booleanPreferencesKey("custom_accent_enabled")
        val BASE_COLOR_ARGB = longPreferencesKey("base_color_argb")
        val CUSTOM_BASE_ENABLED = booleanPreferencesKey("custom_base_enabled")
        val WALLPAPER_PATH = stringPreferencesKey("wallpaper_path")
        val WALLPAPER_SCRIM_ALPHA = floatPreferencesKey("wallpaper_scrim_alpha")
        val WALLPAPER_BLUR_DP = floatPreferencesKey("wallpaper_blur_dp")
    }

    val prefsFlow: Flow<UserPrefs> = context.localifyDataStore.data.map { prefs ->
        val repeatStr = prefs[Keys.REPEAT_MODE]
        val defaultProfile = ThemeProfile.DEFAULT
        val profile = ThemeProfile(
            uiMod = UiMod.fromId(prefs[Keys.UI_MOD]),
            isLightMode = prefs[Keys.IS_LIGHT_MODE] ?: defaultProfile.isLightMode,
            accentColorArgb = prefs[Keys.ACCENT_COLOR_ARGB] ?: defaultProfile.accentColorArgb,
            customAccentEnabled = prefs[Keys.CUSTOM_ACCENT_ENABLED] ?: defaultProfile.customAccentEnabled,
            baseColorArgb = prefs[Keys.BASE_COLOR_ARGB] ?: defaultProfile.baseColorArgb,
            customBaseEnabled = prefs[Keys.CUSTOM_BASE_ENABLED] ?: defaultProfile.customBaseEnabled,
            wallpaperPath = prefs[Keys.WALLPAPER_PATH]?.takeIf { it.isNotBlank() },
            wallpaperScrimAlpha = (prefs[Keys.WALLPAPER_SCRIM_ALPHA] ?: defaultProfile.wallpaperScrimAlpha)
                .coerceIn(0.15f, 0.92f),
            wallpaperBlurDp = (prefs[Keys.WALLPAPER_BLUR_DP] ?: defaultProfile.wallpaperBlurDp)
                .coerceIn(0f, 24f)
        )
        UserPrefs(
            accentTheme = AccentTheme.fromId(prefs[Keys.ACCENT_THEME]),
            eqPreset = EqPreset.fromId(prefs[Keys.EQ_PRESET]),
            playbackSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.8f, 2.0f),
            lastTrackId = prefs[Keys.LAST_TRACK_ID] ?: -1L,
            shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
            repeatMode = RepeatMode.entries.firstOrNull { it.name == repeatStr } ?: RepeatMode.OFF,
            crossfadeSeconds = (prefs[Keys.CROSSFADE_SECONDS] ?: 0).coerceIn(0, 10),
            normalizeVolume = prefs[Keys.NORMALIZE_VOLUME] ?: false,
            autoSyncOnLaunch = prefs[Keys.AUTO_SYNC_ON_LAUNCH] ?: true,
            mixWithOtherApps = prefs[Keys.MIX_WITH_OTHER_APPS] ?: true,
            themeProfile = profile
        )
    }

    suspend fun setAccentTheme(theme: AccentTheme) {
        context.localifyDataStore.edit { it[Keys.ACCENT_THEME] = theme.id }
    }

    suspend fun setEqPreset(preset: EqPreset) {
        context.localifyDataStore.edit { it[Keys.EQ_PRESET] = preset.id }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.localifyDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.8f, 2.0f) }
    }

    suspend fun setLastTrackId(id: Long) {
        context.localifyDataStore.edit { it[Keys.LAST_TRACK_ID] = id }
    }

    suspend fun setShuffleEnabled(enabled: Boolean) {
        context.localifyDataStore.edit { it[Keys.SHUFFLE_ENABLED] = enabled }
    }

    suspend fun setRepeatMode(mode: RepeatMode) {
        context.localifyDataStore.edit { it[Keys.REPEAT_MODE] = mode.name }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.localifyDataStore.edit { it[Keys.CROSSFADE_SECONDS] = seconds.coerceIn(0, 10) }
    }

    suspend fun setNormalizeVolume(enabled: Boolean) {
        context.localifyDataStore.edit { it[Keys.NORMALIZE_VOLUME] = enabled }
    }

    suspend fun setAutoSyncOnLaunch(enabled: Boolean) {
        context.localifyDataStore.edit { it[Keys.AUTO_SYNC_ON_LAUNCH] = enabled }
    }

    suspend fun setMixWithOtherApps(enabled: Boolean) {
        context.localifyDataStore.edit { it[Keys.MIX_WITH_OTHER_APPS] = enabled }
    }

    suspend fun saveThemeProfile(profile: ThemeProfile) {
        context.localifyDataStore.edit { prefs ->
            prefs[Keys.UI_MOD] = profile.uiMod.id
            prefs[Keys.IS_LIGHT_MODE] = profile.isLightMode
            prefs[Keys.ACCENT_COLOR_ARGB] = profile.accentColorArgb
            prefs[Keys.CUSTOM_ACCENT_ENABLED] = profile.customAccentEnabled
            prefs[Keys.BASE_COLOR_ARGB] = profile.baseColorArgb
            prefs[Keys.CUSTOM_BASE_ENABLED] = profile.customBaseEnabled
            if (profile.wallpaperPath.isNullOrBlank()) {
                prefs.remove(Keys.WALLPAPER_PATH)
            } else {
                prefs[Keys.WALLPAPER_PATH] = profile.wallpaperPath
            }
            prefs[Keys.WALLPAPER_SCRIM_ALPHA] = profile.wallpaperScrimAlpha.coerceIn(0.15f, 0.92f)
            prefs[Keys.WALLPAPER_BLUR_DP] = profile.wallpaperBlurDp.coerceIn(0f, 24f)
        }
    }

    suspend fun resetThemeProfile() {
        saveThemeProfile(ThemeProfile.DEFAULT)
    }
}
