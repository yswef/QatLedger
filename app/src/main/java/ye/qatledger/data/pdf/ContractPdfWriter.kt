package ye.qatledger.data.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import ye.qatledger.core.money.Money
import ye.qatledger.core.time.DateUtils
import ye.qatledger.ui.components.SignatureCodec
import ye.qatledger.ui.components.Stroke
import java.io.File

/**
 * مُصدِّر العقد إلى PDF مرتّب (RTL عربي) داخل التطبيق — بلا إنترنت وبلا مكتبات خارجية.
 *
 * التنسيق:
 *  • صفحة الغلاف: عنوان، أطراف العقد وأدوارهم، ما قدّمه كل شريك، جدول النسب.
 *  • البنود مرقّمة بفواصل صفحات تلقائية.
 *  • صفحة التوقيعات: لكل شريك اسمه ودوره وتوقيعه المرسوم بخط اليد + التاريخ.
 *  • تذييل ثابت: بصمة العقد SHA-256 + رقم الإصدار + تنبيه المحامي.
 */
object ContractPdfWriter {

    data class PartnerSign(
        val name: String,
        val role: String,
        val drawnSign: String?,
        val signedAt: Long?
    )

    data class ContractData(
        val title: String,
        val versionNo: Int,
        val hash: String,
        val date: Long,
        val city: String,
        val companyName: String,
        val parties: List<Triple<String, String, String>>, // الاسم · النسبة · الأدوار
        val contributions: List<Triple<String, String, String>>, // الشريك · ما قدّمه · القيمة
        val clauses: List<Pair<String, String>>,
        val signatures: List<PartnerSign>,
        val disclaimer: String,
        val locked: Boolean
    )

    private const val PAGE_W = 595   // A4 @ 72dpi
    private const val PAGE_H = 842
    private const val MARGIN = 42f

    fun write(context: Context, data: ContractData, fileName: String = "عقد-الشراكة.pdf"): File {
        val dir = File(context.filesDir, "reports").apply { mkdirs() }
        val out = File(dir, fileName)
        val doc = PdfDocument()

        val body = bodyPaint()
        val bold = bodyPaint(Typeface.create(Typeface.SERIF, Typeface.BOLD))
        val small = bodyPaint().apply { textSize = 8.5f; color = Color.rgb(110, 120, 132) }

        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
        var canvas = page.canvas
        var y = drawCover(canvas, data, bold, body, small)

        // ── البنود ─────────────────────────────────────────────
        data.clauses.forEachIndexed { index, (head, text) ->
            val heading = "المادة ${index + 1} — $head"
            val headingLayout = layout(heading, bold, contentWidth())
            val bodyLayout = layout(text, body, contentWidth())
            val need = headingLayout.height + bodyLayout.height + 26f
            if (y + need > PAGE_H - MARGIN - 40f) {
                drawFooter(canvas, data, small)
                doc.finishPage(page)
                pageNo++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
                canvas = page.canvas
                y = MARGIN
            }
            canvas.save()
            canvas.translate(PAGE_W - MARGIN, y)
            canvas.scale(-1f, 1f)
            headingLayout.draw(canvas)
            canvas.restore()
            y += headingLayout.height + 4f

            canvas.save()
            canvas.translate(PAGE_W - MARGIN, y)
            canvas.scale(-1f, 1f)
            bodyLayout.draw(canvas)
            canvas.restore()
            y += bodyLayout.height + 16f
        }

        // ── صفحة التوقيعات ─────────────────────────────────────
        if (y + 330f > PAGE_H - MARGIN) {
            drawFooter(canvas, data, small)
            doc.finishPage(page)
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
            canvas = page.canvas
            y = MARGIN
        }
        y = drawSignatures(canvas, data, y, bold, body, small)

        drawFooter(canvas, data, small)
        doc.finishPage(page)
        out.outputStream().use { doc.writeTo(it) }
        doc.close()
        return out
    }

    // ── الغلاف ────────────────────────────────────────────────
    private fun drawCover(
        canvas: Canvas,
        data: ContractData,
        bold: TextPaint,
        body: TextPaint,
        small: TextPaint
    ): Float {
        var y = MARGIN

        // شريط علوي
        val bar = Paint().apply { color = Color.rgb(14, 116, 144) }
        canvas.drawRect(RectF(0f, 0f, PAGE_W.toFloat(), 64f), bar)

        rtlRight(canvas, PAGE_W - MARGIN, y + 34f) {
            val title = TextPaint(bold).apply { textSize = 22f; color = Color.WHITE }
            canvas.drawText("عقد شراكة", 0f, 0f, rightAligned(title))
        }
        rtlRight(canvas, PAGE_W - MARGIN, y + 52f) {
            val sub = TextPaint(small).apply { color = Color.argb(225, 255, 255, 255) }
            canvas.drawText(data.companyName, 0f, 0f, rightAligned(sub))
        }
        y = 96f

        val meta = "المدينة: ${data.city}   ·   التاريخ: ${DateUtils.arabicFull(data.date)}   ·   " +
            "النسخة: ${data.versionNo}   ·   ${if (data.locked) "موقّع ومقفل" else "مسوّدة"}"
        y = drawParagraph(canvas, meta, small, y, center = true)

        y += 10f
        y = section(canvas, "أطراف العقد", bold, y)

        // جدول الأطراف
        data.parties.forEach { (name, percent, roles) ->
            y = kv(canvas, name, "$percent  ·  $roles", body, bold, y)
            if (y > PAGE_H - 260f) return@forEach
        }

        if (data.contributions.isNotEmpty()) {
            y += 8f
            y = section(canvas, "ما قدّمه كل شريك للشركة", bold, y)
            data.contributions.forEach { (who, what, value) ->
                y = kv(canvas, what, "$who  ·  $value", body, small, y)
            }
        }

        y += 10f
        y = section(canvas, "البنود الملزمة", bold, y)
        return y
    }

    // ── صفحة التوقيعات ────────────────────────────────────────
    private fun drawSignatures(
        canvas: Canvas,
        data: ContractData,
        startY: Float,
        bold: TextPaint,
        body: TextPaint,
        small: TextPaint
    ): Float {
        var y = startY
        y = section(canvas, "التوقيعات", bold, y)
        y = drawParagraph(
            canvas,
            "وقّع كل طرف بخط يده داخل التطبيق بعد قراءة البنود. التوقيع يُربط ببصمة العقد الرقمية أدناه.",
            small, y
        ) + 10f

        val boxW = (contentWidth() - 16f) / 2f
        val boxH = 118f
        var col = 0
        var rowY = y
        data.signatures.forEach { sig ->
            val x0 = if (col == 0) PAGE_W - MARGIN - boxW else PAGE_W - MARGIN - boxW * 2 - 16f
            // إطار
            val frame = Paint().apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f
                color = Color.rgb(200, 208, 216)
            }
            val rect = RectF(x0, rowY, x0 + boxW, rowY + boxH)
            canvas.drawRoundRect(rect, 8f, 8f, frame)

            // اسم + دور
            canvas.save()
            canvas.translate(x0 + boxW - 10f, rowY + 16f)
            canvas.scale(-1f, 1f)
            val namePaint = TextPaint(bold).apply { textSize = 11f; color = Color.rgb(20, 30, 40) }
            namePaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(sig.name, 0f, 0f, namePaint)
            canvas.restore()

            canvas.save()
            canvas.translate(x0 + boxW - 10f, rowY + 30f)
            canvas.scale(-1f, 1f)
            val rolePaint = TextPaint(small).apply { textSize = 8.5f }
            rolePaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(sig.role, 0f, 0f, rolePaint)
            canvas.restore()

            // التوقيع المرسوم
            val strokes: List<Stroke> = SignatureCodec.decode(sig.drawnSign)
            if (strokes.isNotEmpty()) {
                drawStrokes(canvas, strokes, RectF(x0 + 12f, rowY + 40f, x0 + boxW - 12f, rowY + boxH - 24f))
            } else {
                canvas.save()
                canvas.translate(x0 + boxW - 10f, rowY + boxH / 2 + 8f)
                canvas.scale(-1f, 1f)
                val none = TextPaint(small).apply { textSize = 9f; color = Color.rgb(170, 80, 80) }
                none.textAlign = Paint.Align.RIGHT
                canvas.drawText("لم يوقّع بعد", 0f, 0f, none)
                canvas.restore()
            }

            // تاريخ التوقيع
            sig.signedAt?.let { at ->
                val d = java.time.Instant.ofEpochMilli(at)
                    .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                canvas.save()
                canvas.translate(x0 + boxW - 10f, rowY + boxH - 8f)
                canvas.scale(-1f, 1f)
                val datePaint = TextPaint(small).apply { textSize = 8f }
                datePaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("وُقّع: ${DateUtils.full(d.toEpochDay())}", 0f, 0f, datePaint)
                canvas.restore()
            }

            if (col == 1) { rowY += boxH + 12f; col = 0 } else col = 1
        }
        if (col == 1) rowY += boxH
        return rowY + 18f
    }

    /** يرسم مسار خط الإصبع داخل مستطيل مع تكبير/تصغير ليتناسب */
    private fun drawStrokes(canvas: Canvas, strokes: List<Stroke>, box: RectF) {
        val pts = strokes.flatMap { it.points }
        if (pts.isEmpty()) return
        val minX = pts.minOf { it.x }
        val maxX = pts.maxOf { it.x }
        val minY = pts.minOf { it.y }
        val maxY = pts.maxOf { it.y }
        val w = (maxX - minX).coerceAtLeast(1f)
        val h = (maxY - minY).coerceAtLeast(1f)
        val scale = minOf(box.width() / w, box.height() / h)
        val paint = Paint().apply {
            color = Color.rgb(16, 32, 52)
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            isAntiAlias = true
        }
        strokes.forEach { stroke ->
            if (stroke.points.size < 2) return@forEach
            val path = Path()
            stroke.points.forEachIndexed { i, p ->
                val x = box.left + (p.x - minX) * scale
                val y = box.top + (p.y - minY) * scale
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            canvas.drawPath(path, paint)
        }
    }

    // ── أدوات ─────────────────────────────────────────────────
    private fun drawFooter(canvas: Canvas, data: ContractData, small: TextPaint) {
        val line = Paint().apply { color = Color.rgb(220, 226, 232); strokeWidth = 0.8f }
        canvas.drawLine(MARGIN, PAGE_H - 34f, PAGE_W - MARGIN, PAGE_H - 34f, line)
        rtlRight(canvas, PAGE_W - MARGIN, PAGE_H - 24f) {
            val p = TextPaint(small).apply { textSize = 7.5f }
            canvas.drawText(
                "بصمة العقد SHA-256: ${data.hash.take(28).uppercase()}    ·    ${data.disclaimer}",
                0f, 0f, rightAligned(p)
            )
        }
    }

    private fun section(canvas: Canvas, title: String, bold: TextPaint, y: Float): Float {
        val p = TextPaint(bold).apply {
            textSize = 13f
            color = Color.rgb(14, 116, 144)
        }
        rtlRight(canvas, PAGE_W - MARGIN, y + 12f) { canvas.drawText(title, 0f, 0f, rightAligned(p)) }
        val line = Paint().apply { color = Color.rgb(14, 116, 144); strokeWidth = 1.2f }
        canvas.drawLine(MARGIN, y + 18f, PAGE_W - MARGIN, y + 18f, line)
        return y + 32f
    }

    private fun kv(canvas: Canvas, left: String, right: String, body: TextPaint, sub: TextPaint, y: Float): Float {
        rtlRight(canvas, PAGE_W - MARGIN, y + 11f) {
            canvas.drawText(left, 0f, 0f, rightAligned(body))
        }
        canvas.save()
        canvas.translate(MARGIN, y + 11f)
        val p = TextPaint(sub).apply { textSize = 9.5f; color = Color.rgb(90, 100, 112) }
        canvas.drawText(right, 0f, 0f, p)
        canvas.restore()
        return y + 18f
    }

    private fun drawParagraph(canvas: Canvas, text: String, paint: TextPaint, y: Float, center: Boolean = false): Float {
        val l = layout(text, paint, contentWidth(), center)
        canvas.save()
        // لا نعكس المحور هنا: النص العربي يُشكَّل صحيحاً، والمحاذاة تضبط الجهة
        canvas.translate(MARGIN, y)
        l.draw(canvas)
        canvas.restore()
        return y + l.height
    }

    private fun layout(
        text: String,
        paint: TextPaint,
        width: Float,
        center: Boolean = false
    ): StaticLayout {
        val safe = text.ifBlank { " " }
        val rtlPaint = rightAligned(paint)
        return StaticLayout.Builder.obtain(safe, 0, safe.length, rtlPaint, width.toInt())
            .setAlignment(if (center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_OPPOSITE)
            .setLineSpacing(3f, 1f)
            .setIncludePad(false)
            .build()
    }

    /**
     * نص عربي بمحاذاة يمين: نعكس المحور أفقياً ثم نرسم بمحاذاة RIGHT،
     * ثم نُعيد المحور — فيظهر الكلام من اليمين للشمال كما في العربية.
     */
    private inline fun rtlRight(canvas: Canvas, x: Float, y: Float, block: () -> Unit) {
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(-1f, 1f)
        block()
        canvas.restore()
    }

    private fun rightAligned(paint: TextPaint): TextPaint = TextPaint(paint).apply { textAlign = Paint.Align.RIGHT }

    private fun contentWidth(): Float = PAGE_W - MARGIN * 2

    private fun bodyPaint(tf: Typeface = Typeface.SERIF): TextPaint = TextPaint().apply {
        typeface = tf
        textSize = 10.5f
        color = Color.rgb(30, 40, 50)
        isAntiAlias = true
    }
}
