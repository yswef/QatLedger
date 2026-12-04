package ye.qatledger.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * خلفية التطبيق: تدرّج الثيم + هالات لونية ناعمة (أورورا) للثيمات الزجاجية.
 * تُرسم مرة واحدة خلف كل الشاشات، وتبديل الثيم يغيّرها فوراً.
 */
@Composable
fun AppBackground(content: @Composable () -> Unit) {
    val t = LocalThemeTokens.current
    Box(Modifier.fillMaxSize().background(t.backgroundBrush)) {
        if (t.usesGlass) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(t.primary.copy(alpha = 0.35f), Color.Transparent),
                        center = Offset(w * 0.15f, h * 0.12f), radius = w * 0.8f
                    ),
                    radius = w * 0.8f,
                    center = Offset(w * 0.15f, h * 0.12f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(t.secondary.copy(alpha = 0.30f), Color.Transparent),
                        center = Offset(w * 0.9f, h * 0.78f), radius = w * 0.7f
                    ),
                    radius = w * 0.7f,
                    center = Offset(w * 0.9f, h * 0.78f)
                )
            }
        }
        content()
    }
}
