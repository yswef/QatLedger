package ye.qatledger.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * دعم الزجاج (Blur):
 * - Android 12+ (API 31+): يمكن استخدام ضبابية حقيقية على المحتوى خلف السطح.
 * - Android 8–11 (API 26–30): Blur غير مدعوم بكفاءة → **بديل شبه شفاف**:
 *   نفس لون السطح بألفا أعلى قليلاً + حد أبيض رقيق 1dp يعطي إحساس الزجاج.
 */
object GlassSupport {
    val supportsRealBlur: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    /** ألفا السطح المناسب للجهاز (زجاج حقيقي = شفافية أعلى، بديل = أقل شفافية لضمان القراءة) */
    fun surfaceAlpha(tokens: ThemeTokens, wanted: Float): Float = when {
        !tokens.usesGlass -> 1f
        supportsRealBlur -> wanted
        else -> (wanted + 0.28f).coerceAtMost(0.94f)
    }

    fun borderAlpha(tokens: ThemeTokens, wanted: Float): Float = when {
        !tokens.usesGlass -> 1f
        supportsRealBlur -> wanted
        else -> (wanted + 0.18f).coerceAtMost(1f)
    }
}

/** شكل الحواف حسب الثيم */
fun ThemeTokens.shape(corner: Dp? = null): Shape = RoundedCornerShape(corner ?: radius)

/** ظل مناسب للثيم: لا ظل / ظل ناعم / نيومورفيزم (ظلان متقابلان) */
fun Modifier.themeElevation(tokens: ThemeTokens, corner: Dp? = null, extra: Dp = 0.dp): Modifier {
    val shape = RoundedCornerShape(corner ?: tokens.radius)
    return when (val e = tokens.elevation) {
        is Elevation.None -> this
        is Elevation.Soft -> this.shadow(
            elevation = e.blur + extra,
            shape = shape,
            ambientColor = tokens.primary.copy(alpha = e.alpha),
            spotColor = tokens.primary.copy(alpha = e.alpha)
        )
        is Elevation.Neo -> this
            .shadow(elevation = 8.dp + extra, shape = shape, ambientColor = Color(0xFFA3B1C6), spotColor = Color(0xFFA3B1C6))
            .shadow(elevation = 2.dp, shape = shape, ambientColor = Color.White, spotColor = Color.White)
    }
}

/**
 * سطح زجاجي/نيومورفي/عادي — يُستخدم في كل البطاقات.
 * على الأجهزة ما قبل 12 تُرفع شفافية السطح تلقائياً (البديل شبه الشفاف).
 */
fun Modifier.glassSurface(
    tokens: ThemeTokens,
    corner: Dp? = null,
    surfaceOverride: Color? = null
): Modifier {
    if (tokens.usesNeumorphism) {
        return this
            .themeElevation(tokens, corner)
            .clip(RoundedCornerShape(corner ?: tokens.radius))
            .background(tokens.surface)
    }
    val alpha = if (tokens.usesGlass) GlassSupport.surfaceAlpha(tokens, tokens.surface.alpha) else tokens.surface.alpha
    val base = surfaceOverride ?: tokens.surface
    val fill = base.copy(alpha = alpha)
    var mod = this
        .themeElevation(tokens, corner)
        .clip(RoundedCornerShape(corner ?: tokens.radius))
        .background(fill)
    if (tokens.borderWidth > 0.dp) {
        mod = mod.border(tokens.borderWidth, tokens.border, RoundedCornerShape(corner ?: tokens.radius))
    }
    return mod
}

/** طبقة ضبابية اختيارية للمحتوى خلف السطح (تعمل على 31+ فقط) */
fun Modifier.realBlurIfSupported(tokens: ThemeTokens): Modifier =
    if (tokens.usesGlass && GlassSupport.supportsRealBlur) this.blur(tokens.blurRadius) else this
