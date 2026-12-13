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
 * Plain header (no filled band) to save printer ink. Print colours are fixed (paper is always light), independent of the app theme.
 */
object AmalSheetPdf {
    private const val W = 595 // A4 portrait, PostScript points
    private const val H = 842
    private const val M = 26f

    private const val INK = 0xFF1A2224.toInt()
    private const val MUTED = 0xFF5E6B6C.toInt()
    private const val LINE = 0xFF8E8E8E.toInt()
    private const val HEAD = 0xFFF3F3F3.toInt()
    private const val BRAND = 0xFF0F5257.toInt()
    private const val BRAND_SOFT = 0xFFF3F3F3.toInt()
    private const val FRIDAY = 0xFFF3F3F3.toInt()
    /** Header of a day whose takbir-e-ula was missed: light red fill, red text. */
    private const val TAKBIR_MISSED = 0xFFF8D4D4.toInt()
    private const val TAKBIR_MISSED_INK = 0xFFB3261E.toInt()
    private const val ZEBRA = 0xFFFFFFFF.toInt()
    private const val DONE = INK
    private const val PARTIAL = INK
    private const val MISSED = INK
    private const val EXEMPT = MUTED

    private val WEEKDAYS = mapOf(
        DayOfWeek.SATURDAY to "শনি", DayOfWeek.SUNDAY to "রবি", DayOfWeek.MONDAY to "সোম", DayOfWeek.TUESDAY to "মঙ্গল",
        DayOfWeek.WEDNESDAY to "বুধ", DayOfWeek.THURSDAY to "বৃহঃ", DayOfWeek.FRIDAY to "শুক্র",
    )
    private val MONTHS = listOf("জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন", "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর")

    fun dateLabel(d: LocalDate) = "${bn(d.dayOfMonth)} ${MONTHS[d.monthValue - 1]} ${bn(d.year)}"

    /** Writes the PDF to the cache and returns it. [grid] supplies the amal list and the days already filled in. */
    /** [relation]: ("পিতার নাম" or "স্বামীর নাম", the typed name — blank leaves a writing line). */
    fun build(context: Context, grid: AmalGrid, start: LocalDate, days: Int, relation: Pair<String, String> = "পিতার নাম" to ""): File {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, 1).create())
        val logo = runCatching { BitmapFactory.decodeResource(context.resources, R.drawable.app_logo) }.getOrNull()
        draw(page.canvas, grid, start, days, logo, relation)
        doc.finishPage(page)
        val dir = File(context.cacheDir, "print").apply { mkdirs() }
        val safe = grid.memberName.ifBlank { "amalnama" }.replace(Regex("[\\\\/:*?\"<>|]"), " ").trim()
        val file = File(dir, "আমলনামা - $safe - ${start} - ${days} দিন.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    /** Same sheet as a PNG (3× the A4 page, ~1785×2526 px) for WhatsApp / gallery. */
    fun buildImage(context: Context, grid: AmalGrid, start: LocalDate, days: Int, relation: Pair<String, String> = "পিতার নাম" to ""): File {
        val scale = 3
        val bmp = android.graphics.Bitmap.createBitmap(W * scale, H * scale, android.graphics.Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(android.graphics.Color.WHITE)
        c.scale(scale.toFloat(), scale.toFloat())
        val logo = runCatching { BitmapFactory.decodeResource(context.resources, R.drawable.app_logo) }.getOrNull()
        draw(c, grid, start, days, logo, relation)
        val file = File(File(context.cacheDir, "print").apply { mkdirs() }, fileName(grid, start, days) + ".png")
        FileOutputStream(file).use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        return file
    }

    /** The unit of a counted amal (মিনিট, পৃষ্ঠা, আয়াত, বার), from its cells or its "লক্ষ্য ৩০ মিনিট" note. */
    private fun unitOf(row: com.muhasabah.app.data.site.AmalGridRow): String? =
        row.cells.firstNotNullOfOrNull { it.unit?.trim()?.takeIf(String::isNotEmpty) }
            ?: Regex("লক্ষ্য\\s*\\S+\\s+(.+)").find(row.note)?.groupValues?.get(1)?.trim()?.takeIf(String::isNotEmpty)

    private fun fileName(grid: AmalGrid, start: LocalDate, days: Int): String {
        val safe = grid.memberName.ifBlank { "amalnama" }.replace(Regex("[\\\\/:*?\"<>|]"), " ").trim()
        return "আমলনামা - $safe - $start - $days দিন"
    }

    private fun draw(c: Canvas, grid: AmalGrid, start: LocalDate, days: Int, logo: android.graphics.Bitmap?, relation: Pair<String, String>) {
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; textSize = 9f }
        val bold = TextPaint(text).apply { typeface = Typeface.DEFAULT_BOLD }
        val line = Paint().apply { color = LINE; style = Paint.Style.STROKE; strokeWidth = 0.6f }
        val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val end = start.plusDays(days - 1L)
        val dates = (0 until days).map { start.plusDays(it.toLong()) }

        // ── Header: plain (no filled band — saves printer ink): small logo, name, period, one thin rule ──
        val bandH = 46f
        var tx = M
        if (logo != null) {
            val s = 30f
            val r = RectF(M, M + 4f, M + s, M + 4f + s)
            c.save()
            c.clipPath(android.graphics.Path().apply { addRoundRect(r, 7f, 7f, android.graphics.Path.Direction.CW) })
            c.drawBitmap(logo, null, r, Paint(Paint.FILTER_BITMAP_FLAG))
            c.restore()
            tx = r.right + 10f
        }
        bold.color = BRAND; bold.textSize = 17f
        c.drawText("আমলনামা", tx, M + 20f, bold)
        text.color = MUTED; text.textSize = 9f
        c.drawText("প্রতিদিনের আমলের হিসাব", tx, M + 33f, text)
        val period = "${dateLabel(start)} — ${dateLabel(end)}"
        bold.color = INK; bold.textSize = 10.5f
        c.drawText(period, W - M - bold.measureText(period), M + 20f, bold)
        text.textSize = 9f
        val span = "${bn(days)} দিন"
        c.drawText(span, W - M - text.measureText(span), M + 33f, text)
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND; style = Paint.Style.STROKE; strokeWidth = 0.8f }
        c.drawLine(M, M + bandH - 4f, W - M, M + bandH - 4f, rule)

        // Name and father's / husband's name (a writing line when blank).
        val nameY = M + bandH + 20f
        fun field(label: String, value: String, from: Float, to: Float) {
            bold.color = INK; bold.textSize = 10.5f
            c.drawText(label, from, nameY, bold)
            val vx = from + bold.measureText(label) + 6f
            if (value.isNotBlank()) {
                text.color = INK; text.textSize = 11f
                c.drawText(TextUtils.ellipsize(value, text, to - vx - 4f, TextUtils.TruncateAt.END).toString(), vx, nameY - 1f, text)
            }
            c.drawLine(vx, nameY + 3f, to, nameY + 3f, line)
        }
        field("নাম:", grid.memberName, M, W / 2f - 14f)
        field(relation.first + ":", relation.second, W / 2f + 6f, W - M)

        // The real streak today (not only these printed days), outlined — no fill.
        var headBottom = nameY + 4f
        grid.streak?.let { st ->
            val boxTop = nameY + 12f
            val r = RectF(M, boxTop, W - M, boxTop + 20f)
            val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; style = Paint.Style.STROKE; strokeWidth = 0.8f }
            c.drawRoundRect(r, 5f, 5f, frame)
            val name = com.muhasabah.app.ui.common.shortStreakName(st.label.ifBlank { "তাকবীরে উলা" })
            bold.color = INK; bold.textSize = 10f
            val left = "$name: টানা ${bn(st.current)} দিন চলছে"
            c.drawText(left, M + 8f, boxTop + 13.5f, bold)
            text.color = INK; text.textSize = 9f
            val right = listOfNotNull(
                "সর্বোচ্চ ${bn(st.best)} দিন",
                if (st.todayDone != null && st.todayTotal != null) "আজ ${bn(st.todayDone)}/${bn(st.todayTotal)} ওয়াক্ত" else null,
            ).joinToString("  •  ")
            c.drawText(right, W - M - 8f - text.measureText(right), boxTop + 13.5f, text)
            headBottom = r.bottom
        }

        // ── Table ──
        val top = headBottom + 10f
        val footH = 20f
        val noteH = 76f
        val legendH = 0f
        val serialW = 18f
        val comment = false // the ustad's comment is one box under the table
        val totalW = if (comment) 86f else 30f
        val headH = 30f
        val rows = grid.rows
        val bottomLimit = H - M - legendH - noteH - 8f
        val rowH = if (rows.isEmpty()) 20f else ((bottomLimit - top - headH - footH) / rows.size).coerceIn(11f, 21f)
        val fontRow = (rowH * 0.5f).coerceIn(6.5f, 10f)
        // Counted amals show their unit: "কুরআন তিলাওয়াত (মিনিট)", "দ্বীনি বই পাঠ (পৃষ্ঠা)".
        val labels = rows.map { row -> unitOf(row)?.let { "${row.title} ($it)" } ?: row.title }
        // The amal column is as wide as the longest name on one line; day columns keep a minimum width.
        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; textSize = fontRow }
        val free = W - 2 * M - serialW - totalW
        val minDay = if (days <= 7) 34f else if (days <= 14) 22f else 12.5f
        val baseName = if (days <= 7) 150f else if (days <= 14) 150f else 128f
        val widest = (labels.maxOfOrNull { namePaint.measureText(it) } ?: 0f) + 12f
        val nameW = widest.coerceIn(baseName, free - minDay * days)
        val dayW = (free - nameW) / days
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
        bold.color = INK; bold.textSize = 8f
        centered("ক্র.", x0, top, serialW, headH, bold)
        cell(x0 + serialW, top, nameW, headH, BRAND_SOFT)
        bold.textSize = 10f
        c.drawText("আমল", x0 + serialW + 6f, top + headH / 2 + 3.5f, bold)
        val colIndex = grid.columns.withIndex().associate { (i, col) -> col.key to i }
        dates.forEachIndexed { i, d ->
            val x = x0 + serialW + nameW + i * dayW
            val friday = d.dayOfWeek == DayOfWeek.FRIDAY
            val missed = colIndex[d.toString()]?.let { grid.takbirMissed(it) } == true
            cell(x, top, dayW, headH, if (missed) TAKBIR_MISSED else if (friday) FRIDAY else BRAND_SOFT)
            bold.color = if (missed) TAKBIR_MISSED_INK else INK
            bold.textSize = if (days > 14) 6.5f else 10f
            centered(WEEKDAYS[d.dayOfWeek].orEmpty(), x, top + 2f, dayW, headH * 0.5f, bold)
            text.color = if (missed) TAKBIR_MISSED_INK else MUTED; text.textSize = if (days > 14) 5.2f else 7f
            centered(bn(d.dayOfMonth) + if (days <= 7) " " + MONTHS[d.monthValue - 1].take(3) else "", x, top + headH * 0.48f, dayW, headH * 0.5f, text)
        }
        cell(x0 + serialW + nameW + days * dayW, top, totalW, headH, BRAND_SOFT)
        bold.color = INK; bold.textSize = 8.5f
        centered(if (comment) "উস্তাদজির মন্তব্য" else "মোট", x0 + serialW + nameW + days * dayW, top, totalW, headH, bold)

        // Amal rows
        val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; style = Paint.Style.STROKE; strokeWidth = 1.4f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        val thin = Paint(pen).apply { strokeWidth = 0.9f; color = MUTED }
        rows.forEachIndexed { r, row ->
            val y = top + headH + r * rowH
            val bg = if (r % 2 == 1) ZEBRA else 0xFFFFFFFF.toInt()
            cell(x0, y, serialW, rowH, bg)
            text.color = MUTED; text.textSize = (fontRow - 1f).coerceAtLeast(6f)
            centered(bn(r + 1), x0, y, serialW, rowH, text)
            cell(x0 + serialW, y, nameW, rowH, bg)
            val label = labels[r]
            // Shrink a little (to 85 %) to stay on one line before wrapping.
            namePaint.textSize = fontRow
            val room = nameW - 10f
            val need = namePaint.measureText(label)
            if (need > room) namePaint.textSize = (fontRow * room / need).coerceAtLeast(fontRow * 0.85f)
            val layout = StaticLayout.Builder.obtain(label, 0, label.length, namePaint, room.toInt())
                .setMaxLines(if (rowH >= 20f) 2 else 1).setEllipsize(TextUtils.TruncateAt.END).setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 0.92f).setIncludePad(false).build()
            c.save(); c.translate(x0 + serialW + 5f, y + (rowH - layout.height) / 2); layout.draw(c); c.restore()
            var done = 0
            dates.forEachIndexed { i, d ->
                val x = x0 + serialW + nameW + i * dayW
                cell(x, y, dayW, rowH, bg)
                val cellData = colIndex[d.toString()]?.let { row.cells.getOrNull(it) } ?: return@forEachIndexed
                if (cellData.state == AmalCellState.DONE) done++
                val cx = x + dayW / 2
                val cy = y + rowH / 2
                val m = minOf(rowH, dayW) * 0.30f
                when {
                    // Counted amals (pages, ayat) print their number.
                    cellData.value.isNotBlank() && (cellData.state == AmalCellState.DONE || cellData.state == AmalCellState.PARTIAL) -> {
                        bold.color = INK; bold.textSize = fontRow
                        centered(cellData.value, x, y, dayW, rowH, bold)
                    }
                    cellData.state == AmalCellState.DONE -> {
                        val p = android.graphics.Path().apply {
                            moveTo(cx - m, cy + m * 0.05f)
                            lineTo(cx - m * 0.3f, cy + m * 0.75f)
                            lineTo(cx + m * 1.05f, cy - m * 0.8f)
                        }
                        c.drawPath(p, pen)
                    }
                    cellData.state == AmalCellState.MISSED -> {
                        val k = m * 0.75f
                        c.drawLine(cx - k, cy - k, cx + k, cy + k, pen)
                        c.drawLine(cx - k, cy + k, cx + k, cy - k, pen)
                    }
                    cellData.state == AmalCellState.PARTIAL -> {
                        bold.color = INK; bold.textSize = fontRow
                        centered("½", x, y, dayW, rowH, bold)
                    }
                    cellData.state == AmalCellState.EXEMPT -> c.drawLine(cx - m * 0.7f, cy, cx + m * 0.7f, cy, thin)
                    else -> Unit
                }
            }
            val tx2 = x0 + serialW + nameW + days * dayW
            if (!comment) cell(tx2, y, totalW, rowH, bg)
            if (!comment && done > 0) {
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
        // The comment column is one tall empty box (amal rows + day-total row).
        if (comment) c.drawRect(x0 + serialW + nameW + days * dayW, top + headH, x0 + tableW, fy + footH, line)
        else cell(x0 + serialW + nameW + days * dayW, fy, totalW, footH, HEAD)
        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; style = Paint.Style.STROKE; strokeWidth = 1.1f }
        c.drawRect(RectF(x0, top, x0 + tableW, fy + footH), frame)

        // ── উস্তাদজির মন্তব্য ও স্বাক্ষর ──
        val ny = fy + footH + 10f
        val noteBox = RectF(M, ny, W - M, ny + noteH)
        c.drawRoundRect(noteBox, 6f, 6f, line)
        bold.color = INK; bold.textSize = 9.5f
        c.drawText("উস্তাদজির মন্তব্য", M + 8f, ny + 14f, bold)
        for (k in 1..2) c.drawLine(M + 8f, ny + 14f + k * 18f, W - M - 8f, ny + 14f + k * 18f, line)
        val sig = "স্বাক্ষর:"
        val sy = ny + noteH - 8f
        bold.textSize = 9f
        val sx = W - M - 180f
        c.drawText(sig, sx, sy, bold)
        c.drawLine(sx + bold.measureText(sig) + 6f, sy + 2f, W - M - 8f, sy + 2f, line)
    }
}
