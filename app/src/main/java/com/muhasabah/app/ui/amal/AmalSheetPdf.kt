package com.muhasabah.app.ui.amal

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.muhasabah.app.R
import com.muhasabah.app.data.site.AmalCellState
import com.muhasabah.app.data.site.AmalGrid
import com.muhasabah.app.ui.common.bn
import java.io.File
import java.io.FileOutputStream
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * আমলনামার ছক — A4 portrait, like the paper khata: one row per amal, one column per day (7 / 14 / 30 days from a
 * chosen date). Days the member already filled in show their marks; the rest stay empty to fill in by hand.
 * App-branded header only. Print colours are fixed (paper is always light), independent of the app theme.
 */
object AmalSheetPdf {
    private const val W = 595 // A4 portrait, PostScript points
    private const val H = 842
    private const val M = 26f

    private const val INK = 0xFF1A2224.toInt()
    private const val MUTED = 0xFF5E6B6C.toInt()
    private const val LINE = 0xFFB9C6C3.toInt()
    private const val HEAD = 0xFFE7F0EE.toInt()
    private const val BRAND = 0xFF0F5257.toInt()
    private const val BRAND_SOFT = 0xFFD5E8E5.toInt()
    private const val FRIDAY = 0xFFF3ECD9.toInt()
    private const val ZEBRA = 0xFFF8FAF9.toInt()
    private const val DONE = 0xFF15803D.toInt()
    private const val PARTIAL = 0xFFB45309.toInt()
    private const val MISSED = 0xFFC62828.toInt()
    private const val EXEMPT = 0xFFBE185D.toInt()

    private val WEEKDAYS = mapOf(
        DayOfWeek.SATURDAY to "শনি", DayOfWeek.SUNDAY to "রবি", DayOfWeek.MONDAY to "সোম", DayOfWeek.TUESDAY to "মঙ্গল",
        DayOfWeek.WEDNESDAY to "বুধ", DayOfWeek.THURSDAY to "বৃহঃ", DayOfWeek.FRIDAY to "শুক্র",
    )
    private val MONTHS = listOf("জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন", "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর")

    fun dateLabel(d: LocalDate) = "${bn(d.dayOfMonth)} ${MONTHS[d.monthValue - 1]} ${bn(d.year)}"

    /** Writes the PDF to the cache and returns it. [grid] supplies the amal list and the days already filled in. */
    fun build(context: Context, grid: AmalGrid, start: LocalDate, days: Int): File {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, 1).create())
        val logo = runCatching { BitmapFactory.decodeResource(context.resources, R.drawable.app_logo) }.getOrNull()
        draw(page.canvas, grid, start, days, logo)
        doc.finishPage(page)
        val dir = File(context.cacheDir, "print").apply { mkdirs() }
        val safe = grid.memberName.ifBlank { "amalnama" }.replace(Regex("[\\\\/:*?\"<>|]"), " ").trim()
        val file = File(dir, "আমলনামা - $safe - ${start} - ${days} দিন.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    private fun draw(c: Canvas, grid: AmalGrid, start: LocalDate, days: Int, logo: android.graphics.Bitmap?) {
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; textSize = 9f }
        val bold = TextPaint(text).apply { typeface = Typeface.DEFAULT_BOLD }
        val line = Paint().apply { color = LINE; style = Paint.Style.STROKE; strokeWidth = 0.6f }
        val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val end = start.plusDays(days - 1L)
        val dates = (0 until days).map { start.plusDays(it.toLong()) }

        // ── Header band: logo, app name, member and period ──
        val bandH = 62f
        box.color = BRAND
        c.drawRoundRect(RectF(M, M, W - M, M + bandH), 12f, 12f, box)
        box.color = 0x22FFFFFF
        c.drawCircle(W - M - 40f, M + 8f, 46f, box)
        c.drawCircle(W - M - 110f, M + bandH, 26f, box)
        var tx = M + 14f
        if (logo != null) {
            val s = 42f
            val r = RectF(M + 12f, M + (bandH - s) / 2, M + 12f + s, M + (bandH + s) / 2)
            c.save()
            c.clipPath(android.graphics.Path().apply { addRoundRect(r, 10f, 10f, android.graphics.Path.Direction.CW) })
            c.drawBitmap(logo, null, r, Paint(Paint.FILTER_BITMAP_FLAG))
            c.restore()
            tx = r.right + 12f
        }
        bold.color = 0xFFFFFFFF.toInt(); bold.textSize = 19f
        c.drawText("আমলনামা", tx, M + 28f, bold)
        text.color = 0xDDFFFFFF.toInt(); text.textSize = 9.5f
        c.drawText("প্রতিদিনের আমলের হিসাব", tx, M + 45f, text)
        val period = "${dateLabel(start)} — ${dateLabel(end)}"
        bold.textSize = 10.5f
        c.drawText(period, W - M - 14f - bold.measureText(period), M + 28f, bold)
        text.textSize = 9f
        val span = "${bn(days)} দিন"
        c.drawText(span, W - M - 14f - text.measureText(span), M + 45f, text)

        // Name line (filled from the account; a writing line when blank).
        val nameY = M + bandH + 22f
        bold.color = INK; bold.textSize = 10.5f
        c.drawText("নাম:", M, nameY, bold)
        val nx = M + bold.measureText("নাম:") + 6f
        if (grid.memberName.isNotBlank()) {
            text.color = INK; text.textSize = 11f
            c.drawText(grid.memberName, nx, nameY, text)
        }
        c.drawLine(nx, nameY + 3f, W / 2f + 40f, nameY + 3f, line)
        bold.textSize = 10.5f
        val sigLabel = "উস্তাদজির স্বাক্ষর:"
        val sx = W / 2f + 60f
        c.drawText(sigLabel, sx, nameY, bold)
        c.drawLine(sx + bold.measureText(sigLabel) + 6f, nameY + 3f, W - M, nameY + 3f, line)

        // ── Table ──
        val top = nameY + 14f
        val footH = 20f
        val noteH = 62f
        val legendH = 14f
        val serialW = 18f
        val totalW = 30f
        val nameW = if (days <= 7) 170f else if (days <= 14) 150f else 128f
        val dayW = (W - 2 * M - serialW - nameW - totalW) / days
        val headH = 30f
        val rows = grid.rows
        val bottomLimit = H - M - legendH - noteH - 8f
        val rowH = if (rows.isEmpty()) 20f else ((bottomLimit - top - headH - footH) / rows.size).coerceIn(12f, 30f)
        val fontRow = (rowH * 0.5f).coerceIn(6.5f, 10f)
        val tableW = serialW + nameW + dayW * days + totalW
        val x0 = M

        fun cell(x: Float, y: Float, w: Float, h: Float, color: Int) {
            box.color = color; c.drawRect(x, y, x + w, y + h, box); c.drawRect(x, y, x + w, y + h, line)
        }
        fun centered(s: String, x: Float, y: Float, w: Float, h: Float, p: TextPaint) {
            val fit = TextUtils.ellipsize(s, p, w - 2f, TextUtils.TruncateAt.END).toString()
            c.drawText(fit, x + (w - p.measureText(fit)) / 2, y + h / 2 + p.textSize * 0.36f, p)
        }

        // Head row
        cell(x0, top, serialW, headH, BRAND_SOFT)
        bold.color = BRAND; bold.textSize = 8f
        centered("ক্র.", x0, top, serialW, headH, bold)
        cell(x0 + serialW, top, nameW, headH, BRAND_SOFT)
        bold.textSize = 10f
        c.drawText("আমল", x0 + serialW + 6f, top + headH / 2 + 3.5f, bold)
        val colIndex = grid.columns.withIndex().associate { (i, col) -> col.key to i }
        dates.forEachIndexed { i, d ->
            val x = x0 + serialW + nameW + i * dayW
            val friday = d.dayOfWeek == DayOfWeek.FRIDAY
            cell(x, top, dayW, headH, if (friday) FRIDAY else BRAND_SOFT)
            bold.color = if (friday) 0xFF8A5A00.toInt() else BRAND
            bold.textSize = if (days > 14) 7.5f else 9.5f
            centered(bn(d.dayOfMonth), x, top + 2f, dayW, headH * 0.5f, bold)
            text.color = MUTED; text.textSize = if (days > 14) 5.2f else 7f
            centered(WEEKDAYS[d.dayOfWeek].orEmpty(), x, top + headH * 0.48f, dayW, headH * 0.5f, text)
        }
        cell(x0 + serialW + nameW + days * dayW, top, totalW, headH, BRAND_SOFT)
        bold.color = BRAND; bold.textSize = 8f
        centered("মোট", x0 + serialW + nameW + days * dayW, top, totalW, headH, bold)

        // Amal rows
        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; textSize = fontRow }
        rows.forEachIndexed { r, row ->
            val y = top + headH + r * rowH
            val bg = if (r % 2 == 1) ZEBRA else 0xFFFFFFFF.toInt()
            cell(x0, y, serialW, rowH, bg)
            text.color = MUTED; text.textSize = (fontRow - 1f).coerceAtLeast(6f)
            centered(bn(r + 1), x0, y, serialW, rowH, text)
            cell(x0 + serialW, y, nameW, rowH, bg)
            val layout = StaticLayout.Builder.obtain(row.title, 0, row.title.length, namePaint, (nameW - 10f).toInt())
                .setMaxLines(if (rowH >= 20f) 2 else 1).setEllipsize(TextUtils.TruncateAt.END).setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 0.92f).setIncludePad(false).build()
            c.save(); c.translate(x0 + serialW + 5f, y + (rowH - layout.height) / 2); layout.draw(c); c.restore()
            var done = 0
            dates.forEachIndexed { i, d ->
                val x = x0 + serialW + nameW + i * dayW
                cell(x, y, dayW, rowH, if (d.dayOfWeek == DayOfWeek.FRIDAY) 0xFFFCF8EE.toInt() else bg)
                val cellData = colIndex[d.toString()]?.let { row.cells.getOrNull(it) } ?: return@forEachIndexed
                val (mark, color) = when (cellData.state) {
                    AmalCellState.DONE -> (cellData.value.ifBlank { "✓" }) to DONE
                    AmalCellState.PARTIAL -> (cellData.value.ifBlank { "½" }) to PARTIAL
                    AmalCellState.MISSED -> "✗" to MISSED
                    AmalCellState.EXEMPT -> "—" to EXEMPT
                    else -> "" to MUTED
                }
                if (cellData.state == AmalCellState.DONE) done++
                if (mark.isNotEmpty()) {
                    bold.color = color; bold.textSize = fontRow
                    centered(mark, x, y, dayW, rowH, bold)
                }
            }
            val tx2 = x0 + serialW + nameW + days * dayW
            cell(tx2, y, totalW, rowH, bg)
            if (done > 0) {
                bold.color = DONE; bold.textSize = fontRow
                centered(bn(done), tx2, y, totalW, rowH, bold)
            }
        }

        // Day total row
        val fy = top + headH + rows.size * rowH
        cell(x0, fy, serialW + nameW, footH, HEAD)
        bold.color = INK; bold.textSize = 8.5f
        c.drawText("দিনের সম্পন্নতা", x0 + 6f, fy + footH / 2 + 3f, bold)
        dates.forEachIndexed { i, d ->
            val x = x0 + serialW + nameW + i * dayW
            cell(x, fy, dayW, footH, HEAD)
            val p = colIndex[d.toString()]?.let { grid.columns[it].percent } ?: return@forEachIndexed
            bold.textSize = if (days > 14) 5.5f else 7.5f
            bold.color = when { p >= 80 -> DONE; p >= 50 -> PARTIAL; else -> MISSED }
            centered(bn(p) + "%", x, fy, dayW, footH, bold)
        }
        cell(x0 + serialW + nameW + days * dayW, fy, totalW, footH, HEAD)
        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND; style = Paint.Style.STROKE; strokeWidth = 1.1f }
        c.drawRect(RectF(x0, top, x0 + tableW, fy + footH), frame)

        // ── Notes box ──
        val ny = fy + footH + 10f
        val noteBox = RectF(M, ny, W - M, ny + noteH)
        box.color = 0xFFFFFFFF.toInt()
        c.drawRoundRect(noteBox, 8f, 8f, line)
        bold.color = BRAND; bold.textSize = 9f
        c.drawText("মন্তব্য / নিজের মুহাসাবা", M + 8f, ny + 14f, bold)
        for (k in 1..2) c.drawLine(M + 8f, ny + 14f + k * 18f, W - M - 8f, ny + 14f + k * 18f, line)

        // ── Legend + footer ──
        text.textSize = 7.5f; text.color = MUTED
        val ly = H - M
        var lx = M
        listOf("✓ বা সংখ্যা = আদায়" to DONE, "½ = আংশিক" to PARTIAL, "✗ = ছুটে গেছে" to MISSED, "— = ওজর" to EXEMPT).forEach { (label, color) ->
            text.color = color
            c.drawText(label, lx, ly, text)
            lx += text.measureText(label) + 14f
        }
        text.color = MUTED
        val stamp = "আমলনামা অ্যাপ • amalnama.vercel.app"
        c.drawText(stamp, W - M - text.measureText(stamp), ly, text)
    }
}
