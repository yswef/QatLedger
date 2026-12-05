package ye.qatledger.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

/** أداة صغيرة: '#22d3ee66' أو '#fff' |
 *  '#RRGGBBAA' أو '#AARRGGBB' — HTML يستخدم RRGGBBAA، ولهذا نقرأ بالأسلوب الصحيح. */
private fun hex(value: String): Color {
    val v = value.trim().removePrefix("#")
    return when (v.length) {
        3 -> Color(
            red = (v[0].digit() * 17) / 255f,
            green = (v[1].digit() * 17) / 255f,
            blue = (v[2].digit() * 17) / 255f
        )
        4 -> Color(
            red = (v[0].digit() * 17) / 255f,
            green = (v[1].digit() * 17) / 255f,
            blue = (v[2].digit() * 17) / 255f,
            alpha = (v[3].digit() * 17) / 255f
        )
        6 -> Color(0xFF000000 or v.toLong(16))
        8 -> {
            // HTML: RRGGBBAA → ألفا في النهاية
            val rgb = v.substring(0, 6).toLong(16)
            val a = v.substring(6, 8).toInt(16)
            Color(red = ((rgb shr 16) and 0xFF) / 255f, green = ((rgb shr 8) and 0xFF) / 255f,
                blue = (rgb and 0xFF) / 255f, alpha = a / 255f)
        }
        else -> Color.Magenta
    }
}

private fun Char.digit(): Int = when (this) {
    in '0'..'9' -> this - '0'
    in 'a'..'f' -> this - 'a' + 10
    in 'A'..'F' -> this - 'A' + 10
    else -> 0
}

/**
 * الثيمات الثمانية — مرجعها docs/themes.json (نفس الأسماء، نفس الألوان، نفس الانحناء، نفس نمط التنقل).
 * الثيم الافتراضي: «زجاج محيط فاتح» كما في النموذج المرجعي theme-unified.html.
 */
object ThemePresets {

    // 1) نيون سايبر — تبويبات علوية
    val neonCyber = Preset(
        id = "neon_cyber", name = "نيون سايبر",
        tokens = ThemeTokens(
            id = "neon_cyber", name = "نيون سايبر", navStyle = NavStyle.TOP_TABS, isDark = true,
            backgroundBrush = Brush.linearGradient(listOf(hex("#07071a"), hex("#07071a"))),
            backgroundSample = hex("#07071a"),
            surface = hex("#0e0e2a"), surfaceSolid = hex("#0e0e2a"),
            border = hex("#22d3ee66"), borderWidth = 1.dp,
            primary = hex("#22d3ee"), secondary = hex("#d946ef"),
            gradient = Brush.linearGradient(listOf(hex("#22d3ee"), hex("#d946ef"))),
            onPrimary = hex("#07071a"),
            text = hex("#e8f0ff"), muted = hex("#8a93c4"),
            radius = 12.dp, smallRadius = 8.dp,
            elevation = Elevation.Soft(blur = 14.dp, alpha = 0.20f, dy = 0.dp),
            blurRadius = 0.dp,
            navSurface = hex("#07071a"),
            fontFamily = FontFamily.Monospace,
            usesGlass = false, usesNeumorphism = false
        )
    )

    // 2) زجاج أورورا — شريط تنقل عائم
    val auroraGlass = Preset(
        id = "aurora_glass", name = "زجاج أورورا",
        tokens = ThemeTokens(
            id = "aurora_glass", name = "زجاج أورورا", navStyle = NavStyle.FLOATING_DOCK, isDark = true,
            backgroundBrush = Brush.linearGradient(
                colors = listOf(hex("#312e81"), hex("#7e22ce"), hex("#db2777")),
                start = Offset.Zero, end = Offset(1000f, 1000f)
            ),
            backgroundSample = hex("#7e22ce"),
            surface = Color.White.copy(alpha = 0.13f), surfaceSolid = hex("#3b2d72"),
            border = hex("#ffffff44"), borderWidth = 1.dp,
            primary = hex("#818cf8"), secondary = hex("#f472b6"),
            gradient = Brush.linearGradient(listOf(hex("#818cf8"), hex("#f472b6"))),
            onPrimary = Color.White,
            text = Color.White, muted = hex("#ffffffb8"),
            radius = 22.dp, smallRadius = 14.dp,
            elevation = Elevation.Soft(blur = 30.dp, alpha = 0.22f, dy = 8.dp),
            blurRadius = 18.dp,
            navSurface = Color.White.copy(alpha = 0.16f),
            fontFamily = FontFamily.Default,
            usesGlass = true, usesNeumorphism = false
        )
    )

    // 3) زجاج محيط فاتح — شريط سفلي (الافتراضي)
    val glassLight = Preset(
        id = "glass_light", name = "زجاج محيط فاتح",
        tokens = ThemeTokens(
            id = "glass_light", name = "زجاج محيط فاتح", navStyle = NavStyle.BOTTOM_BAR, isDark = false,
            backgroundBrush = Brush.linearGradient(
                colors = listOf(hex("#bae6fd"), hex("#e0e7ff"), hex("#fbcfe8")),
                start = Offset(0f, 0f), end = Offset(600f, 1200f)
            ),
            backgroundSample = hex("#dbe4f7"),
            surface = Color.White.copy(alpha = 0.55f), surfaceSolid = hex("#ffffff"),
            border = Color.White, borderWidth = 1.dp,
            primary = hex("#0284c7"), secondary = hex("#6366f1"),
            gradient = Brush.linearGradient(listOf(hex("#0284c7"), hex("#6366f1"))),
            onPrimary = Color.White,
            text = hex("#0f2a4a"), muted = hex("#4b6584"),
            radius = 20.dp, smallRadius = 13.dp,
            elevation = Elevation.Soft(blur = 24.dp, alpha = 0.12f, dy = 6.dp),
            blurRadius = 14.dp,
            navSurface = Color.White.copy(alpha = 0.80f),
            fontFamily = FontFamily.Default,
            usesGlass = true, usesNeumorphism = false
        )
    )

    // 4) مودرن مينيمال — قائمة جانبية
    val minimal = Preset(
        id = "minimal", name = "مودرن مينيمال",
        tokens = ThemeTokens(
            id = "minimal", name = "مودرن مينيمال", navStyle = NavStyle.SIDE_DRAWER, isDark = false,
            backgroundBrush = Brush.linearGradient(listOf(hex("#fafafa"), hex("#fafafa"))),
            backgroundSample = hex("#fafafa"),
            surface = hex("#ffffff"), surfaceSolid = hex("#ffffff"),
            border = hex("#eaeaea"), borderWidth = 1.dp,
            primary = hex("#111111"), secondary = hex("#444444"),
            gradient = Brush.linearGradient(listOf(hex("#111111"), hex("#444444"))),
            onPrimary = Color.White,
            text = hex("#111111"), muted = hex("#777777"),
            radius = 10.dp, smallRadius = 7.dp,
            elevation = Elevation.None,
            blurRadius = 0.dp,
            navSurface = hex("#ffffff"),
            fontFamily = FontFamily.Default,
            usesGlass = false, usesNeumorphism = false
        )
    )

    // 5) نيومورفيزم — شريط أيقونات
    val neumorphism = Preset(
        id = "neumorphism", name = "نيومورفيزم",
        tokens = ThemeTokens(
            id = "neumorphism", name = "نيومورفيزم", navStyle = NavStyle.ICON_RAIL, isDark = false,
            backgroundBrush = Brush.linearGradient(listOf(hex("#e0e5ec"), hex("#e0e5ec"))),
            backgroundSample = hex("#e0e5ec"),
            surface = hex("#e0e5ec"), surfaceSolid = hex("#e0e5ec"),
            border = Color.Transparent, borderWidth = 0.dp,
            primary = hex("#6366f1"), secondary = hex("#818cf8"),
            gradient = Brush.linearGradient(listOf(hex("#6366f1"), hex("#818cf8"))),
            onPrimary = Color.White,
            text = hex("#44476a"), muted = hex("#8a8fa8"),
            radius = 18.dp, smallRadius = 12.dp,
            elevation = Elevation.Neo(lightAlpha = 0.85f, darkAlpha = 0.55f),
            blurRadius = 0.dp,
            navSurface = hex("#e0e5ec"),
            fontFamily = FontFamily.Default,
            usesGlass = false, usesNeumorphism = true
        )
    )

    // 6) غروب دافئ — شريط سفلي
    val warmSunset = Preset(
        id = "warm_sunset", name = "غروب دافئ",
        tokens = ThemeTokens(
            id = "warm_sunset", name = "غروب دافئ", navStyle = NavStyle.BOTTOM_BAR, isDark = false,
            backgroundBrush = Brush.linearGradient(
                colors = listOf(hex("#fff1e6"), hex("#ffd6c0")),
                start = Offset(0f, 0f), end = Offset(0f, 1200f)
            ),
            backgroundSample = hex("#ffe7d6"),
            surface = Color.White.copy(alpha = 0.80f), surfaceSolid = hex("#ffffff"),
            border = Color.White, borderWidth = 1.dp,
            primary = hex("#f97316"), secondary = hex("#db2777"),
            gradient = Brush.linearGradient(listOf(hex("#f97316"), hex("#db2777"))),
            onPrimary = Color.White,
            text = hex("#4a1d12"), muted = hex("#9a5a48"),
            radius = 24.dp, smallRadius = 15.dp,
            elevation = Elevation.Soft(blur = 20.dp, alpha = 0.13f, dy = 6.dp),
            blurRadius = 0.dp,
            navSurface = Color.White,
            fontFamily = FontFamily.Default,
            usesGlass = false, usesNeumorphism = false
        )
    )

    // 7) ذهبي فاخر — تبويبات علوية
    val luxuryGold = Preset(
        id = "luxury_gold", name = "ذهبي فاخر",
        tokens = ThemeTokens(
            id = "luxury_gold", name = "ذهبي فاخر", navStyle = NavStyle.TOP_TABS, isDark = true,
            backgroundBrush = Brush.linearGradient(listOf(hex("#0c0c0c"), hex("#0c0c0c"))),
            backgroundSample = hex("#0c0c0c"),
            surface = hex("#161616"), surfaceSolid = hex("#161616"),
            border = hex("#c9a22755"), borderWidth = 1.dp,
            primary = hex("#c9a227"), secondary = hex("#f5d77a"),
            gradient = Brush.linearGradient(listOf(hex("#c9a227"), hex("#f5d77a"))),
            onPrimary = hex("#0c0c0c"),
            text = hex("#f5e6c4"), muted = hex("#a89870"),
            radius = 4.dp, smallRadius = 3.dp,
            elevation = Elevation.None,
            blurRadius = 0.dp,
            navSurface = hex("#111111"),
            fontFamily = FontFamily.Serif,
            usesGlass = false, usesNeumorphism = false
        )
    )

    // 8) بنفسجي عصري — شريط تنقل عائم
    val modernViolet = Preset(
        id = "modern_violet", name = "بنفسجي عصري",
        tokens = ThemeTokens(
            id = "modern_violet", name = "بنفسجي عصري", navStyle = NavStyle.FLOATING_DOCK, isDark = true,
            backgroundBrush = Brush.linearGradient(
                colors = listOf(hex("#0f0a1f"), hex("#150d2b"), hex("#0f0a1f")),
                start = Offset(0f, 0f), end = Offset(0f, 1600f)
            ),
            backgroundSample = hex("#0f0a1f"),
            surface = hex("#1a1333"), surfaceSolid = hex("#1a1333"),
            border = hex("#2e2457"), borderWidth = 1.dp,
            primary = hex("#8b5cf6"), secondary = hex("#ec4899"),
            gradient = Brush.linearGradient(listOf(hex("#8b5cf6"), hex("#ec4899"))),
            onPrimary = Color.White,
            text = hex("#f3e8ff"), muted = hex("#a78bfa"),
            radius = 20.dp, smallRadius = 13.dp,
            elevation = Elevation.Soft(blur = 30.dp, alpha = 0.22f, dy = 10.dp),
            blurRadius = 12.dp,
            navSurface = hex("#1a1333").copy(alpha = 0.87f),
            fontFamily = FontFamily.Default,
            usesGlass = true, usesNeumorphism = false
        )
    )

    val all: List<Preset> = listOf(
        neonCyber, auroraGlass, glassLight, minimal,
        neumorphism, warmSunset, luxuryGold, modernViolet
    )

    fun byId(id: String?): Preset = all.firstOrNull { it.id == id } ?: glassLight
}

/** ثيم كامل: معرّف فريد + اسم عربي للعرض + كل قيم التصميم */
data class Preset(
    val id: String,
    val name: String,
    val tokens: ThemeTokens
)
