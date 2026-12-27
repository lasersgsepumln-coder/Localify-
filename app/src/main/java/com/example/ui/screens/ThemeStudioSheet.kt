package com.example.ui.screens

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ui.theme.LocalLocalifyExtras
import com.example.ui.theme.ThemeColorMath
import com.example.ui.theme.ThemeProfile
import com.example.ui.theme.UiMod
import java.io.File
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ThemeStudioSheet(
    profile: ThemeProfile,
    onSelectMod: (UiMod) -> Unit,
    onToggleLightMode: (Boolean) -> Unit,
    onUpdateProfile: (ThemeProfile) -> Unit,
    onPickWallpaper: () -> Unit,
    onClearWallpaper: () -> Unit,
    onExportThemeJson: () -> Unit,
    onImportThemeJson: () -> Unit,
    onResetDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extras = LocalLocalifyExtras.current
    val context = LocalContext.current

    val initialHsv = remember(profile.accentColorArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(profile.accentColorArgb.toInt(), it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0.25f, 1f)) }
    var value by remember { mutableFloatStateOf(initialHsv[2].coerceIn(0.35f, 1f)) }

    LaunchedEffect(profile.accentColorArgb) {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(profile.accentColorArgb.toInt(), hsv)
        hue = hsv[0]
        saturation = hsv[1].coerceIn(0f, 1f)
        value = hsv[2].coerceIn(0.2f, 1f)
    }

    fun commitWheelColor(h: Float, s: Float, v: Float) {
        hue = h
        saturation = s
        value = v
        val argb = AndroidColor.HSVToColor(floatArrayOf(h, s, v)).toLong() and 0xFFFFFFFFL
        onUpdateProfile(
            profile.copy(
                accentColorArgb = argb,
                customAccentEnabled = true
            )
        )
    }

    val wheelPreviewColor = remember(hue, saturation, value) {
        Color(AndroidColor.HSVToColor(floatArrayOf(hue, saturation, value)))
    }
    val basePresets = if (profile.isLightMode) ThemeProfile.BASE_LIGHT_PRESETS else ThemeProfile.BASE_DARK_PRESETS
    val wallpaperFile = remember(profile.wallpaperPath) {
        profile.wallpaperPath?.let { File(it) }?.takeIf { it.exists() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Personalización Absoluta",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Mod ${profile.uiMod.label} · ${if (profile.isLightMode) "Claro" else "Oscuro"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onResetDefault,
                    modifier = Modifier.testTag("theme_reset_default_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Defecto")
                }
            }

            // 1. UI Mods Grid (2x2)
            Text(
                text = "Mods de Interfaz",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val mods = UiMod.entries
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModPresetCard(
                        mod = mods[0],
                        selected = profile.uiMod == mods[0],
                        onClick = { onSelectMod(mods[0]) },
                        modifier = Modifier.weight(1f)
                    )
                    ModPresetCard(
                        mod = mods[1],
                        selected = profile.uiMod == mods[1],
                        onClick = { onSelectMod(mods[1]) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModPresetCard(
                        mod = mods[2],
                        selected = profile.uiMod == mods[2],
                        onClick = { onSelectMod(mods[2]) },
                        modifier = Modifier.weight(1f)
                    )
                    ModPresetCard(
                        mod = mods[3],
                        selected = profile.uiMod == mods[3],
                        onClick = { onSelectMod(mods[3]) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 2. Light / Dark Mode toggle
            Surface(
                shape = RoundedCornerShape(extras.cardCornerDp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, extras.glassBorderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (profile.isLightMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Modo Claro",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (profile.isLightMode) "Base blanca limpia de alto contraste" else "Base oscura activa",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = profile.isLightMode,
                        onCheckedChange = onToggleLightMode,
                        modifier = Modifier.testTag("theme_light_mode_switch")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 3. Interactive HSV Color Wheel + Quick Swatches
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Ruleta de Colores (Acento)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, extras.glassBorderColor)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Text(
                            text = ThemeColorMath.toHexRgb(
                                MaterialTheme.colorScheme.primary.toArgb().toLong() and 0xFFFFFFFFL
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                HsvColorWheel(
                    hue = hue,
                    saturation = saturation,
                    onColorPicked = { h, s -> commitWheelColor(h, s, value) },
                    modifier = Modifier
                        .size(164.dp)
                        .testTag("theme_color_wheel")
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Brillo del acento",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = value,
                        onValueChange = { newV -> commitWheelColor(hue, saturation, newV) },
                        valueRange = 0.35f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = wheelPreviewColor,
                            activeTrackColor = wheelPreviewColor
                        )
                    )
                    Text(
                        text = "Atajos rápidos",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeProfile.ACCENT_QUICK_SWATCHES.forEach { argb ->
                            val swatchColor = Color(argb.toInt())
                            val isSelected = profile.customAccentEnabled &&
                                (profile.accentColorArgb and 0xFFFFFFL) == (argb and 0xFFFFFFL)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.4f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        onUpdateProfile(
                                            profile.copy(
                                                accentColorArgb = argb,
                                                customAccentEnabled = true
                                            )
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = ThemeColorMath.contrastingContentColor(swatchColor),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 4. Base Color selector (replaces default black / tints Mod Glass)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Color Base (Fondo & Glass)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (profile.customBaseEnabled) {
                    TextButton(
                        onClick = { onUpdateProfile(profile.copy(customBaseEnabled = false)) }
                    ) {
                        Text("Auto", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                basePresets.forEach { (label, argb) ->
                    val swatch = Color(argb.toInt())
                    val isSelected = profile.customBaseEnabled &&
                        (profile.baseColorArgb and 0xFFFFFFL) == (argb and 0xFFFFFFL)
                    Surface(
                        onClick = {
                            onUpdateProfile(
                                profile.copy(
                                    baseColorArgb = argb,
                                    customBaseEnabled = true
                                )
                            )
                        },
                        shape = CircleShape,
                        color = swatch,
                        border = BorderStroke(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (isSelected) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = ThemeColorMath.contrastingContentColor(swatch),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = ThemeColorMath.contrastingContentColor(swatch),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    val tintedBase = if (profile.isLightMode) {
                        ThemeColorMath.blend(Color.White, wheelPreviewColor, 0.14f)
                    } else {
                        ThemeColorMath.blend(Color.Black, wheelPreviewColor, 0.18f)
                    }
                    onUpdateProfile(
                        profile.copy(
                            baseColorArgb = tintedBase.toArgb().toLong() and 0xFFFFFFFFL,
                            customBaseEnabled = true
                        )
                    )
                },
                shape = CircleShape,
                border = BorderStroke(1.dp, extras.glassBorderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Teñir color base con la ruleta")
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 5. Global Wallpaper + Scrim / Opacity + Glass Blur
            Text(
                text = "Fondo de Pantalla Global",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = RoundedCornerShape(extras.cardCornerDp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, extras.glassBorderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(extras.baseColor)
                                .border(1.dp, extras.glassBorderColor, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (wallpaperFile != null) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(wallpaperFile)
                                        .size(160)
                                        .allowHardware(false)
                                        .build(),
                                    contentDescription = "Vista previa fondo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    Icons.Default.Image,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = onPickWallpaper,
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("theme_pick_wallpaper_button")
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (wallpaperFile != null) "Cambiar fondo" else "Elegir imagen", maxLines = 1)
                            }
                            if (wallpaperFile != null) {
                                TextButton(
                                    onClick = onClearWallpaper,
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Quitar fondo", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    if (wallpaperFile != null) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Opacidad / Velo protector",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${(profile.wallpaperScrimAlpha * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = profile.wallpaperScrimAlpha,
                                onValueChange = { v ->
                                    onUpdateProfile(profile.copy(wallpaperScrimAlpha = v))
                                },
                                valueRange = 0.15f..0.92f
                            )
                        }

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.BlurOn, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = "Desenfoque Glass",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${profile.wallpaperBlurDp.toInt()} dp",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = profile.wallpaperBlurDp,
                                onValueChange = { v ->
                                    onUpdateProfile(profile.copy(wallpaperBlurDp = v))
                                },
                                valueRange = 0f..24f
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 6. Export / Import shareable Theme JSON
            Text(
                text = "Compartir Perfil de Tema (JSON)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onExportThemeJson,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("theme_export_json_button")
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Exportar", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onImportThemeJson,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, extras.glassBorderColor),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("theme_import_json_button")
                ) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Importar", maxLines = 1)
                }
            }
            OutlinedButton(
                onClick = onResetDefault,
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Restablecer defecto", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun ModPresetCard(
    mod: UiMod,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (bgPreview, accentPreview, borderPreview, corner) = when (mod) {
        UiMod.NEON -> Quad(Color(0xFF000000), Color(0xFFD946EF), Color(0xFF00FF87), 14.dp)
        UiMod.NIGHT -> Quad(Color(0xFF000000), Color(0xFFFF6B00), Color(0xFFFFA94D), 16.dp)
        UiMod.MATERIAL_YOU -> Quad(Color(0xFF1A1B26), Color(0xFFC4B5FD), Color(0xFF6366F1), 24.dp)
        UiMod.GLASS -> Quad(Color(0xFF120E1F), Color(0xFFC084FC), Color(0xFF1ED760), 18.dp)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(corner),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.testTag("theme_mod_${mod.id}")
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(bgPreview)
                            .border(1.dp, borderPreview.copy(alpha = 0.7f), CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(accentPreview)
                    )
                }
                if (selected) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = mod.label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = mod.description,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

@Composable
private fun HsvColorWheel(
    hue: Float,
    saturation: Float,
    onColorPicked: (hue: Float, sat: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    fun handleOffset(offset: Offset, width: Float, height: Float) {
        val cx = width / 2f
        val cy = height / 2f
        val radius = (minOf(width, height) / 2f) - 4f
        if (radius <= 0f) return
        val dx = offset.x - cx
        val dy = offset.y - cy
        val dist = hypot(dx, dy).coerceAtMost(radius)
        val angleRad = atan2(dy.toDouble(), dx.toDouble())
        val angleDeg = ((angleRad * 180.0 / PI) + 360.0) % 360.0
        onColorPicked(angleDeg.toFloat(), (dist / radius).coerceIn(0f, 1f))
    }

    val sweepColors = remember {
        listOf(
            Color.Red,
            Color.Yellow,
            Color.Green,
            Color.Cyan,
            Color.Blue,
            Color.Magenta,
            Color.Red
        )
    }

    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    handleOffset(offset, size.width.toFloat(), size.height.toFloat())
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    handleOffset(change.position, size.width.toFloat(), size.height.toFloat())
                }
            }
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = (minOf(size.width, size.height) / 2f) - 4f
        val center = Offset(cx, cy)

        drawCircle(
            brush = Brush.sweepGradient(colors = sweepColors, center = center),
            radius = radius,
            center = center
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, Color.Transparent),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.25f),
            radius = radius,
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )

        val rad = hue * PI / 180.0
        val knobDist = saturation * radius
        val knobPos = Offset(
            x = cx + (cos(rad) * knobDist).toFloat(),
            y = cy + (sin(rad) * knobDist).toFloat()
        )
        val pickedColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, saturation, 1f)))
        drawCircle(color = Color.Black.copy(alpha = 0.45f), radius = 12.dp.toPx(), center = knobPos)
        drawCircle(color = Color.White, radius = 10.dp.toPx(), center = knobPos)
        drawCircle(color = pickedColor, radius = 7.dp.toPx(), center = knobPos)
    }
}
