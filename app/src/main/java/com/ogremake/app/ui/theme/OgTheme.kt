package com.ogremake.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.ogremake.app.model.AppThemeConfig
import com.ogremake.app.model.ThemeSurfaceMode

@Immutable
data class OgThemePreset(
    val id: String,
    val name: String,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color
)

object OgThemePresets {
    val all = listOf(
        OgThemePreset(
            id = "og_space",
            name = "OG Space Mint",
            primary = Color(0xFF66D6D2),
            secondary = Color(0xFFF26D7A),
            tertiary = Color(0xFF8F70CC)
        ),
        OgThemePreset(
            id = "cyber_teal",
            name = "Cyber Teal",
            primary = Color(0xFF00E5C3),
            secondary = Color(0xFF38BDF8),
            tertiary = Color(0xFFA78BFA)
        ),
        OgThemePreset(
            id = "crimson_neon",
            name = "Crimson Neon",
            primary = Color(0xFFFF476F),
            secondary = Color(0xFFFF8A5B),
            tertiary = Color(0xFFF472B6)
        ),
        OgThemePreset(
            id = "solar_amber",
            name = "Solar Amber",
            primary = Color(0xFFFFB703),
            secondary = Color(0xFFFB8500),
            tertiary = Color(0xFF2EC4B6)
        ),
        OgThemePreset(
            id = "royal_violet",
            name = "Royal Violet",
            primary = Color(0xFFA855F7),
            secondary = Color(0xFF6366F1),
            tertiary = Color(0xFFEC4899)
        )
    )

    fun byId(id: String): OgThemePreset = all.firstOrNull { it.id == id } ?: all.first()
}

@Immutable
data class OgThemeExtras(
    val heartColor: Color = Color(0xFFF26D7A),
    val deepSleepColor: Color = Color(0xFF8161DA),
    val lightSleepColor: Color = Color(0xFFBA97F5),
    val remSleepColor: Color = Color(0xFFE2CDFF),
    val awakeSleepColor: Color = Color(0xFFFCE279),
    val stepsColor: Color = Color(0xFF66D6D2),
    val spo2Color: Color = Color(0xFF82D1A9),
    val bpColor: Color = Color(0xFF6293D9),
    val glassSurfaceTop: Color = Color(0xB818233A),
    val glassSurfaceBottom: Color = Color(0x9E101829),
    val glassBorderStart: Color = Color(0x47FFFFFF),
    val glassBorderEnd: Color = Color(0x14FFFFFF),
    val isLightSurface: Boolean = false,
    val glowIntensity: Float = 0.75f,
    val cardCornerDp: Int = 22,
    val compactMode: Boolean = false
)

val LocalOgThemeExtras = staticCompositionLocalOf { OgThemeExtras() }

@Composable
fun OgRemakeTheme(
    config: AppThemeConfig,
    content: @Composable () -> Unit
) {
    val preset = OgThemePresets.byId(config.presetId)
    val primary = config.customAccentArgb?.let { Color(it.toInt()) } ?: preset.primary
    val isLight = config.surfaceMode == ThemeSurfaceMode.LIGHT
    val alpha = config.glassOpacity.coerceIn(0.35f, 0.96f)

    val colorScheme = when (config.surfaceMode) {
        ThemeSurfaceMode.AMOLED -> darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF041012),
            secondary = preset.secondary,
            onSecondary = Color(0xFF041012),
            tertiary = preset.tertiary,
            background = Color(0xFF020408),
            onBackground = Color(0xFFF3F7FA),
            surface = Color(0xFF0A0F1A),
            onSurface = Color(0xFFF3F7FA),
            surfaceVariant = Color(0xFF131B2A),
            onSurfaceVariant = Color(0xFF9FB0C7),
            outline = Color(0xFF28354C)
        )
        ThemeSurfaceMode.DARK -> darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF061316),
            secondary = preset.secondary,
            onSecondary = Color(0xFF061316),
            tertiary = preset.tertiary,
            background = Color(0xFF0A1122),
            onBackground = Color(0xFFF4F8FC),
            surface = Color(0xFF141E36),
            onSurface = Color(0xFFF4F8FC),
            surfaceVariant = Color(0xFF1E2B48),
            onSurfaceVariant = Color(0xFFA9B7CE),
            outline = Color(0xFF334469)
        )
        ThemeSurfaceMode.LIGHT -> lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            secondary = preset.secondary,
            onSecondary = Color.White,
            tertiary = preset.tertiary,
            background = Color(0xFFEDF3F7),
            onBackground = Color(0xFF1B2432),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF1B2432),
            surfaceVariant = Color(0xFFE3EEF2),
            onSurfaceVariant = Color(0xFF5A677A),
            outline = Color(0xFFD0DCE6)
        )
    }

    val radius = config.cardCornerDp.dp
    val shapes = Shapes(
        small = RoundedCornerShape((config.cardCornerDp / 2).coerceAtLeast(8).dp),
        medium = RoundedCornerShape(radius),
        large = RoundedCornerShape((config.cardCornerDp + 4).dp)
    )

    val extras = when (config.surfaceMode) {
        ThemeSurfaceMode.LIGHT -> OgThemeExtras(
            stepsColor = primary,
            glassSurfaceTop = Color.White.copy(alpha = (alpha + 0.14f).coerceAtMost(0.96f)),
            glassSurfaceBottom = Color(0xFFF7FAFD).copy(alpha = alpha.coerceAtMost(0.92f)),
            glassBorderStart = Color.White.copy(alpha = 0.85f),
            glassBorderEnd = primary.copy(alpha = 0.25f),
            isLightSurface = true,
            glowIntensity = config.glowIntensity,
            cardCornerDp = config.cardCornerDp,
            compactMode = config.compactMode
        )
        ThemeSurfaceMode.AMOLED -> OgThemeExtras(
            stepsColor = primary,
            glassSurfaceTop = Color(0xFF121827).copy(alpha = alpha),
            glassSurfaceBottom = Color(0xFF070A12).copy(alpha = (alpha * 0.82f)),
            glassBorderStart = Color.White.copy(alpha = 0.26f),
            glassBorderEnd = primary.copy(alpha = 0.14f),
            isLightSurface = false,
            glowIntensity = config.glowIntensity,
            cardCornerDp = config.cardCornerDp,
            compactMode = config.compactMode
        )
        ThemeSurfaceMode.DARK -> OgThemeExtras(
            stepsColor = primary,
            glassSurfaceTop = Color(0xFF1B2744).copy(alpha = alpha),
            glassSurfaceBottom = Color(0xFF10182C).copy(alpha = (alpha * 0.84f)),
            glassBorderStart = Color.White.copy(alpha = 0.30f),
            glassBorderEnd = primary.copy(alpha = 0.18f),
            isLightSurface = false,
            glowIntensity = config.glowIntensity,
            cardCornerDp = config.cardCornerDp,
            compactMode = config.compactMode
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = colorScheme.background.toArgb()
                window.navigationBarColor = colorScheme.surface.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = isLight
                controller.isAppearanceLightNavigationBars = isLight
            }
        }
    }

    CompositionLocalProvider(LocalOgThemeExtras provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = shapes,
            content = content
        )
    }
}

@Composable
fun OgAmbientBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val extras = LocalOgThemeExtras.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val baseBg = MaterialTheme.colorScheme.background
    val glow = extras.glowIntensity

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val orbAlpha = (if (extras.isLightSurface) 0.24f else 0.28f) * glow

            if (glow > 0.02f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = orbAlpha), Color.Transparent),
                        center = Offset(w * 0.15f, h * 0.12f),
                        radius = w * 0.78f
                    ),
                    center = Offset(w * 0.15f, h * 0.12f),
                    radius = w * 0.78f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondary.copy(alpha = orbAlpha * 0.85f), Color.Transparent),
                        center = Offset(w * 0.88f, h * 0.34f),
                        radius = w * 0.72f
                    ),
                    center = Offset(w * 0.88f, h * 0.34f),
                    radius = w * 0.72f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tertiary.copy(alpha = orbAlpha * 0.9f), Color.Transparent),
                        center = Offset(w * 0.28f, h * 0.78f),
                        radius = w * 0.82f
                    ),
                    center = Offset(w * 0.28f, h * 0.78f),
                    radius = w * 0.82f
                )
            }
        }
        content()
    }
}

@Composable
fun OgGlassCard(
    modifier: Modifier = Modifier,
    accentTint: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val extras = LocalOgThemeExtras.current
    val shape = RoundedCornerShape(extras.cardCornerDp.dp)
    val topColor = if (accentTint != null) {
        accentTint.copy(alpha = if (extras.isLightSurface) 0.14f else 0.18f)
    } else {
        extras.glassSurfaceTop
    }
    val cardBrush = Brush.verticalGradient(
        colors = listOf(
            blendOverlay(extras.glassSurfaceTop, topColor),
            extras.glassSurfaceBottom
        )
    )
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            extras.glassBorderStart,
            accentTint?.copy(alpha = 0.38f) ?: extras.glassBorderEnd,
            extras.glassBorderEnd.copy(alpha = 0.10f)
        )
    )

    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(clickMod),
        color = Color.Transparent,
        shape = shape
    ) {
        Column(content = content)
    }
}

@Composable
fun OgGlassPill(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val extras = LocalOgThemeExtras.current
    val shape = RoundedCornerShape(50)
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Surface(
        modifier = modifier
            .clip(shape)
            .then(clickMod),
        color = tint.copy(alpha = if (extras.isLightSurface) 0.16f else 0.18f),
        shape = shape,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.38f))
    ) {
        Box(content = content)
    }
}

private fun blendOverlay(base: Color, tint: Color): Color {
    val a = tint.alpha * 0.45f
    return Color(
        red = base.red * (1f - a) + tint.red * a,
        green = base.green * (1f - a) + tint.green * a,
        blue = base.blue * (1f - a) + tint.blue * a,
        alpha = base.alpha
    )
}
