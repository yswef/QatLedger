package ye.qatledger.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.drawscope.DrawScope
import ye.qatledger.ui.theme.LocalThemeTokens

/** ضغطة واحدة من خط الإصبع: نقطة البداية + النقاط التالية */
data class Stroke(val points: List<Offset>)

/**
 * لوحة توقيع بخط اليد: صفحة بيضاء، يوقّع الشريك بإصبعه، ويُحفظ الخط
 * كنِقاط مرمّزة (تُرسم داخل ملف PDF وتظهر في التطبيق لاحقاً).
 */
@Composable
fun SignaturePad(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onStrokeCountChange: (Int) -> Unit = {},
    onEncodedChange: (String) -> Unit = {}
) {
    val t = LocalThemeTokens.current
    var strokes by remember { mutableStateOf<List<Stroke>>(emptyList()) }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }

    LaunchedEffect(strokes.size) {
        onStrokeCountChange(strokes.size)
        onEncodedChange(SignatureCodec.encode(strokes))
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(240.dp)
            .clip(RoundedCornerShape(t.smallRadius))
            .background(Color.White)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = { offset -> current = listOf(offset) },
                    onDrag = { change, _ ->
                        change.consume()
                        current = current + change.position
                    },
                    onDragEnd = {
                        if (current.size > 1) strokes = strokes + Stroke(current)
                        current = emptyList()
                    }
                )
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawSignStrokes(strokes, current, Color(0xFF12263A))
            // خط إرشادي خفيف
            val y = size.height - 26.dp.toPx()
            drawLine(
                Color(0xFFB9C4D0), Offset(24.dp.toPx(), y), Offset(size.width - 24.dp.toPx(), y),
                strokeWidth = 1.dp.toPx()
            )
        }
        if (strokes.isEmpty() && current.isEmpty()) {
            Text(
                "وقّع هنا بإصبعك",
                color = Color(0xFF9AA7B4),
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        Text(
            "✕ مسح",
            color = Color(0xFFB03030),
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0x14FF0000))
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .then(
                    if (enabled) Modifier.pointerInput(Unit) {
                        detectTapGestures(onTap = { strokes = emptyList(); current = emptyList() })
                    } else Modifier
                )
        )
    }
}

private fun DrawScope.drawSignStrokes(
    strokes: List<Stroke>,
    current: List<Offset>,
    color: Color
) {
    fun draw(list: List<Offset>) {
        if (list.size < 2) return
        val path = Path().apply {
            moveTo(list.first().x, list.first().y)
            for (i in 1 until list.size) {
                val p = list[i]
                val prev = list[i - 1]
                val midX = (prev.x + p.x) / 2f
                val midY = (prev.y + p.y) / 2f
                quadraticBezierTo(prev.x, prev.y, midX, midY)
            }
        }
        drawPath(
            path, color,
            style = DrawStroke(
                width = 3.2f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round
            )
        )
    }
    strokes.forEach { draw(it.points) }
    draw(current)
}

/** ترميز خطوط التوقيع إلى نص يُحفظ في القاعدة (يُعاد رسمه في PDF والتطبيق) */
object SignatureCodec {
    // نص عشري واحد بعد الفاصلة يكفي بصرياً (أقل من بكسل) ويقلّل حجم السلسلة
    fun encode(strokes: List<Stroke>): String = strokes.joinToString("|") { stroke ->
        stroke.points.joinToString(";") { "%.1f,%.1f".format(it.x, it.y) }
    }

    fun decode(text: String?): List<Stroke> {
        if (text.isNullOrBlank()) return emptyList()
        return text.split("|").mapNotNull { seg ->
            val pts = seg.split(";").mapNotNull { p ->
                val xy = p.split(",")
                if (xy.size != 2) null
                else Offset(xy[0].toFloatOrNull() ?: return@mapNotNull null, xy[1].toFloatOrNull() ?: return@mapNotNull null)
            }
            if (pts.isEmpty()) null else Stroke(pts)
        }
    }
}
