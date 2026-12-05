package ye.qatledger.ui.components

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** الترميز/الترميز العكسي لخط الإصبع — يُدرج داخل PDF وفي السحوبات */
class SignatureCodecTest {

    @Test
    fun `round trip keeps strokes and points`() {
        val strokes = listOf(
            Stroke(listOf(Offset(10f, 20f), Offset(11.5f, 22.25f))),
            Stroke(listOf(Offset(30f, 40f), Offset(0.5f, 0.5f)))
        )
        val decoded = SignatureCodec.decode(SignatureCodec.encode(strokes))
        assertEquals(strokes.size, decoded.size)
        assertEquals(strokes[0].points.size, decoded[0].points.size)
        assertEquals(strokes[0].points[1].x, decoded[0].points[1].x, 0.01f)
        assertEquals(strokes[1].points[1].y, decoded[1].points[1].y, 0.01f)
    }

    @Test
    fun `empty signature decodes to empty`() {
        assertTrue(SignatureCodec.decode("").isEmpty())
        assertTrue(SignatureCodec.decode(SignatureCodec.encode(emptyList())).isEmpty())
    }

    @Test
    fun `broken payload never throws`() {
        assertTrue(SignatureCodec.decode("!!!not-a-signature!!!").isEmpty())
    }
}
