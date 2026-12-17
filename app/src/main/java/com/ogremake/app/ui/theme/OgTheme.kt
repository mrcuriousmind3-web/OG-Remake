package com.ogremake.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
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
        ),
        OgThemePreset(
            id = "mono_oled",
            name = "Monochrome",
            primary = Color(0xFFE2E8F0),
            secondary = Color(0xFF94A3B8),
            tertiary = Color(0xFF38BDF8)
        )
    )

    fun byId(id: String): OgThemePreset = all.firstOrNull { it.id == id } ?: all.first()
}

@Immutable
data class OgThemeExtras(
    val heartColor: Color = Color(0xFFFF5A76),
    val deepSleepColor: Color = Color(0xFF7C4DFF),
    val lightSleepColor: Color = Color(0xFF38BDF8),
    val remSleepColor: Color = Color(0xFF00E5C3),
    val awakeSleepColor: Color = Color(0xFFFFB74D),
    val stepsColor: Color = Color(0xFF00E5C3),
    val spo2Color: Color = Color(0xFF34D399),
    val bpColor: Color = Color(0xFF60A5FA),
    val cardCornerDp: Int = 20,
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

    val colorScheme = when (config.surfaceMode) {
        ThemeSurfaceMode.AMOLED -> darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF050810),
            secondary = preset.secondary,
            onSecondary = Color(0xFF050810),
            tertiary = preset.tertiary,
            background = Color(0xFF000000),
            onBackground = Color(0xFFF1F5F9),
            surface = Color(0xFF0A0D14),
            onSurface = Color(0xFFF1F5F9),
            surfaceVariant = Color(0xFF121722),
            onSurfaceVariant = Color(0xFF94A3B8),
            outline = Color(0xFF232B3B)
        )
        ThemeSurfaceMode.DARK -> darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF061018),
            secondary = preset.secondary,
            onSecondary = Color(0xFF061018),
            tertiary = preset.tertiary,
            background = Color(0xFF0B1020),
            onBackground = Color(0xFFF1F5F9),
            surface = Color(0xFF131B2E),
            onSurface = Color(0xFFF1F5F9),
            surfaceVariant = Color(0xFF1B253D),
            onSurfaceVariant = Color(0xFFA0AEC0),
            outline = Color(0xFF2E3B59)
        )
        ThemeSurfaceMode.LIGHT -> lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            secondary = preset.secondary,
            onSecondary = Color.White,
            tertiary = preset.tertiary,
            background = Color(0xFFF4F7FB),
            onBackground = Color(0xFF0F172A),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFE9EFF8),
            onSurfaceVariant = Color(0xFF475569),
            outline = Color(0xFFCBD5E1)
        )
    }

    val radius = config.cardCornerDp.dp
    val shapes = Shapes(
        small = RoundedCornerShape((config.cardCornerDp / 2).coerceAtLeast(6).dp),
        medium = RoundedCornerShape(radius),
        large = RoundedCornerShape((config.cardCornerDp + 4).dp)
    )

    val extras = OgThemeExtras(
        stepsColor = primary,
        cardCornerDp = config.cardCornerDp,
        compactMode = config.compactMode
    )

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
