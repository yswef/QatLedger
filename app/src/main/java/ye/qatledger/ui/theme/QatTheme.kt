package ye.qatledger.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/**
 * الغلاف الرئيسي: يترجم ThemeTokens إلى Material3 (ألوان + أشكال + خطوط)
 * ويوفّر LocalThemeTokens لكل المكونات. تبديل الثيم = إعادة تركيب فورية.
 */
@Composable
fun QatTheme(
    preset: Preset = ThemePresets.glassLight,
    content: @Composable () -> Unit
) {
    val t = preset.tokens
    val scheme = if (t.isDark) {
        darkColorScheme(
            primary = t.primary,
            onPrimary = t.onPrimary,
            secondary = t.secondary,
            onSecondary = t.onPrimary,
            background = t.backgroundSample,
            onBackground = t.text,
            surface = t.surfaceSolid,
            onSurface = t.text,
            surfaceVariant = t.surface,
            onSurfaceVariant = t.muted,
            outline = t.border,
            error = Color(0xFFE5484D),
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = t.primary,
            onPrimary = t.onPrimary,
            secondary = t.secondary,
            onSecondary = t.onPrimary,
            background = t.backgroundSample,
            onBackground = t.text,
            surface = t.surfaceSolid,
            onSurface = t.text,
            surfaceVariant = t.surface,
            onSurfaceVariant = t.muted,
            outline = t.border,
            error = Color(0xFFD93036),
            onError = Color.White
        )
    }

    val shapes = Shapes(
        extraSmall = RoundedCornerShape((t.radius * 0.35f).coerceAtLeast(2.dp)),
        small = RoundedCornerShape(t.smallRadius),
        medium = RoundedCornerShape(t.radius * 0.75f),
        large = RoundedCornerShape(t.radius),
        extraLarge = RoundedCornerShape(t.radius * 1.4f)
    )

    val typography = Typography(
        displaySmall = TextStyle(fontFamily = t.fontFamily, fontWeight = FontWeight.Bold, fontSize = 30.sp),
        headlineMedium = TextStyle(fontFamily = t.fontFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp),
        headlineSmall = TextStyle(fontFamily = t.fontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp),
        titleLarge = TextStyle(fontFamily = t.fontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp),
        titleMedium = TextStyle(fontFamily = t.fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
        titleSmall = TextStyle(fontFamily = t.fontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp),
        bodyLarge = TextStyle(fontFamily = t.fontFamily, fontSize = 15.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontFamily = t.fontFamily, fontSize = 13.5.sp, lineHeight = 21.sp),
        bodySmall = TextStyle(fontFamily = t.fontFamily, fontSize = 11.5.sp, lineHeight = 17.sp),
        labelLarge = TextStyle(fontFamily = t.fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
        labelMedium = TextStyle(fontFamily = t.fontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp),
        labelSmall = TextStyle(fontFamily = t.fontFamily, fontSize = 10.sp)
    )

    // أشرطة النظام تتلوّن حسب الثيم
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val iconsLight = t.backgroundSample.luminance() > 0.55f
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = iconsLight
                isAppearanceLightNavigationBars = iconsLight
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.navigationBarDividerColor = android.graphics.Color.TRANSPARENT
            }
        }
    }

    CompositionLocalProvider(LocalThemeTokens provides t) {
        MaterialTheme(colorScheme = scheme, shapes = shapes, typography = typography, content = content)
    }
}
