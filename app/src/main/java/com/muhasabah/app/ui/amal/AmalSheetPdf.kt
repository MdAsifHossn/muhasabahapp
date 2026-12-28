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
import com.muhasabah.app.data.site.booksOn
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
    private const val TAKBIR_MISSED = 0xFFF3B9B9.toInt()
    private const val TAKBIR_MISSED_INK = 0xFFB3261E.toInt()
    /** A ✗ cell: light red behind the cross. */
    private const val MISSED_BG = 0xFFFBE1E1.toInt()
    /** A missed takbir-e-ula: clearly darker red than other misses, so the ustad sees it at once on paper. */
    private const val TAKBIR_MISSED_BG = 0xFFEE9A9A.toInt()
    /** Diagonal lines on cells of an amal that is not due that day (Friday-only amals on other days). */
    /** Cell of an amal not due that day (Friday-only amals on other days). */
    private const val OFF_DAY_BG = 0xFFE2E2E2.toInt()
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
    fun build(context: Context, grid: AmalGrid, start: LocalDate, days: Int, relation: Pair<String, String> = "পিতার নাম" to "", books: List<String> = emptyList()): File {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, 1).create())
        val logo = runCatching { BitmapFactory.decodeResource(context.resources, R.drawable.app_logo) }.getOrNull()
        draw(page.canvas, grid, start, days, logo, relation, books)
        doc.finishPage(page)
        val dir = File(context.cacheDir, "print").apply { mkdirs() }
        val safe = grid.memberName.ifBlank { "amalnama" }.replace(Regex("[\\\\/:*?\"<>|]"), " ").trim()
        val file = File(dir, "আমলনামা - $safe - ${start} - ${days} দিন.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    /** Same sheet as a PNG (3× the A4 page, ~1785×2526 px) for WhatsApp / gallery. */
    fun buildImage(context: Context, grid: AmalGrid, start: LocalDate, days: Int, relation: Pair<String, String> = "পিতার নাম" to "", books: List<String> = emptyList()): File {
        val scale = 3
        val bmp = android.graphics.Bitmap.createBitmap(W * scale, H * scale, android.graphics.Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(android.graphics.Color.WHITE)
        c.scale(scale.toFloat(), scale.toFloat())
        val logo = runCatching { BitmapFactory.decodeResource(context.resources, R.drawable.app_logo) }.getOrNull()
        draw(c, grid, start, days, logo, relation, books)
        val file = File(File(context.cacheDir, "print").apply { mkdirs() }, fileName(grid, start, days) + ".png")
        FileOutputStream(file).use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        return file
    }

    /**
     * ফাঁকা ছক: seven days from Friday with nothing filled in — name, father's name, dates, amals and books are all
     * written by pen. Nothing personal is printed on it.
     */
    fun buildBlank(context: Context, grid: AmalGrid, relationLabel: String, image: Boolean): File {
        val logo = runCatching { BitmapFactory.decodeResource(context.resources, R.drawable.app_logo) }.getOrNull()
        val friday = LocalDate.now().with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.FRIDAY))
        fun paint(c: Canvas) = draw(c, grid, friday, 7, logo, relationLabel to "", blank = true)
        val file = File(File(context.cacheDir, "print").apply { mkdirs() }, "ফাঁকা আমলনামা - ৭ দিন" + if (image) ".png" else ".pdf")
        if (image) {
            val scale = 3
            val bmp = android.graphics.Bitmap.createBitmap(W * scale, H * scale, android.graphics.Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.drawColor(android.graphics.Color.WHITE)
            c.scale(scale.toFloat(), scale.toFloat())
            paint(c)
            FileOutputStream(file).use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()
        } else {
            val doc = PdfDocument()
            val page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, 1).create())
            paint(page.canvas)
            doc.finishPage(page)
            FileOutputStream(file).use { doc.writeTo(it) }
            doc.close()
        }
        return file
    }

    /** The unit of a counted amal (মিনিট, পৃষ্ঠা, আয়াত, বার), from its cells or its "লক্ষ্য ৩০ মিনিট" note. */
    private fun unitOf(row: com.muhasabah.app.data.site.AmalGridRow): String? =
        row.unit ?: row.cells.firstNotNullOfOrNull { it.unit?.trim()?.takeIf(String::isNotEmpty) }
            ?: Regex("লক্ষ্য\\s*\\S+\\s+(.+)").find(row.note)?.groupValues?.get(1)?.trim()?.takeIf(String::isNotEmpty)

    private fun fileName(grid: AmalGrid, start: LocalDate, days: Int): String {
        val safe = grid.memberName.ifBlank { "amalnama" }.replace(Regex("[\\\\/:*?\"<>|]"), " ").trim()
        return "আমলনামা - $safe - $start - $days দিন"
    }

    /** "৭০০" / "700" → 700. */
    private fun number(s: String): Int? =
        s.trim().map { ch -> if (ch in '০'..'৯') '0' + (ch - '০') else ch }.joinToString("").toIntOrNull()

    /** Zikr counted against a target ("লক্ষ্য ৭০০ বার"): reaching it prints a ✓ instead of the number. */
    private const val ZIKR_TARGET = 700

    private fun zikrTarget(row: com.muhasabah.app.data.site.AmalGridRow): Int? =
        if ("যিকির" !in row.title && "জিকির" !in row.title) null
        // The khata no longer shows "লক্ষ্য …"; then the catalog's target (৭০০ বার) is used.
        else Regex("লক্ষ্য\\s*([০-৯0-9]+)").find(row.note)?.groupValues?.get(1)?.let(::number) ?: ZIKR_TARGET

    /** দ্বীনি বই পাঠ comes right after the Quran rows (তিলাওয়াত, তরজমা পাঠ). */
    private fun ordered(rows: List<com.muhasabah.app.data.site.AmalGridRow>): List<com.muhasabah.app.data.site.AmalGridRow> {
        val books = rows.filter { "বই" in it.title }
        if (books.isEmpty()) return rows
        val rest = rows - books.toSet()
        val lastQuran = rest.indexOfLast { "কুরআন" in it.title }
        if (lastQuran < 0) return rows
        return rest.take(lastQuran + 1) + books + rest.drop(lastQuran + 1)
    }

    /** [books]: names of the books read in these days, listed beside the ustad's box (only as many as fit). */
    private fun draw(c: Canvas, grid: AmalGrid, start: LocalDate, days: Int, logo: android.graphics.Bitmap?, relation: Pair<String, String>, givenBooks: List<String> = emptyList(), blank: Boolean = false) {
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; textSize = 9f }
        val bold = TextPaint(text).apply { typeface = Typeface.DEFAULT_BOLD }
        val line = Paint().apply { color = LINE; style = Paint.Style.STROKE; strokeWidth = 0.6f }
        val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val end = start.plusDays(days - 1L)
        val dates = (0 until days).map { start.plusDays(it.toLong()) }
        // Books read on these days (from the khata) unless the caller gave a list.
        val books = if (blank) emptyList() else givenBooks.ifEmpty {
            val index = grid.columns.withIndex().associate { (i, col) -> col.key to i }
            grid.booksOn(dates.mapNotNull { index[it.toString()] })
        }

        // ── Header, compact: logo + name of the app on the left; dates and the takbir streak on the right ──
        var tx = M
        if (logo != null) {
            val s = 26f
            val r = RectF(M, M, M + s, M + s)
            c.save()
            c.clipPath(android.graphics.Path().apply { addRoundRect(r, 6f, 6f, android.graphics.Path.Direction.CW) })
            c.drawBitmap(logo, null, r, Paint(Paint.FILTER_BITMAP_FLAG))
            c.restore()
            tx = r.right + 8f
        }
        bold.color = BRAND; bold.textSize = 15f
        c.drawText("আমলনামা", tx, M + 13f, bold)
        text.color = MUTED; text.textSize = 8f
        val tagline = "প্রতিদিনের আমলের হিসাব"
        c.drawText(tagline, tx, M + 24f, text)
        /** A label and the line to write on after it. */
        fun penLine(label: String, x: Float, y: Float, until: Float) {
            bold.color = INK; bold.textSize = 10f
            c.drawText(label, x, y, bold)
            c.drawLine(x + bold.measureText(label) + 5f, y + 2f, until, y + 2f, line)
        }
        if (blank) {
            val mid = W - M - 128f
            penLine("তারিখ:", mid - 156f, M + 18f, mid - 6f)
            penLine("থেকে", mid, M + 18f, W - M)
            penLine("নাম:", M, M + 50f, W / 2f - 8f)
            penLine(relation.first + ":", W / 2f + 4f, M + 50f, W - M)
        }
        val leftEnd = maxOf(tx + bold.measureText("আমলনামা"), tx + text.measureText(tagline))
        val period = "${dateLabel(start)} — ${dateLabel(end)}"
        bold.color = INK; bold.textSize = 10f
        var rightStart = W - M - bold.measureText(period)
        if (!blank) c.drawText(period, rightStart, M + 12f, bold)
        // The real streak today (not only these printed days): no frame, just the count.
        if (!blank) grid.streak?.let { st ->
            val name = com.muhasabah.app.ui.common.shortStreakName(st.label.ifBlank { "তাকবীরে উলা" })
            val s = "$name: টানা ${bn(st.current)} দিন  •  সর্বোচ্চ ${bn(st.best)} দিন"
            bold.textSize = 9f
            val sx = W - M - bold.measureText(s)
            c.drawText(s, sx, M + 24f, bold)
            rightStart = minOf(rightStart, sx)
        }

        // Middle of the header: name and father's / husband's name, two lines, nothing under them.
        val midX = leftEnd + 16f
        val midEnd = rightStart - 12f
        fun field(label: String, value: String, y: Float) {
            bold.color = INK; bold.textSize = 9.5f
            c.drawText(label, midX, y, bold)
            val vx = midX + bold.measureText(label) + 5f
            if (value.isNotBlank()) {
                text.color = INK; text.textSize = 10f
                c.drawText(TextUtils.ellipsize(value, text, midEnd - vx, TextUtils.TruncateAt.END).toString(), vx, y, text)
            }
        }
        if (!blank) {
            field("নাম:", grid.memberName, M + 12f)
            field(relation.first + ":", relation.second, M + 24f)
        }

        // ── Table: ক্র. | আমল | one narrow column per day (no total column, no day-total row) ──
        val top = M + if (blank) 62f else 34f
        val noteH = if (blank) 62f else 36f
        val serialW = 22f
        val headH = 28f
        val rows = ordered(grid.rows)
        val bottomLimit = H - M - noteH - 8f
        val rowH = if (rows.isEmpty()) 20f else ((bottomLimit - top - headH) / rows.size).coerceIn(11f, 26f)
        val fontRow = (rowH * 0.6f).coerceIn(7f, 12.5f)
        // Counted amals show their unit: "কুরআন তিলাওয়াত (মিনিট)", "দ্বীনি বই পাঠ (পৃষ্ঠা)".
        val labels = rows.map { row -> unitOf(row)?.takeIf { blank || zikrTarget(row) == null }?.let { "${row.title} ($it)" } ?: row.title }
        val dayW = if (days <= 7) 30f else if (days <= 14) 21f else 12.5f
        val nameW = W - 2 * M - serialW - dayW * days
        val tableW = serialW + nameW + dayW * days
        val x0 = M

        fun cell(x: Float, y: Float, w: Float, h: Float, color: Int) {
            box.color = color; c.drawRect(x, y, x + w, y + h, box); c.drawRect(x, y, x + w, y + h, line)
        }
        fun centered(s: String, x: Float, y: Float, w: Float, h: Float, p: TextPaint) {
            // Too wide for a narrow day box (30-day sheet, "১২০", "৭০০"): shrink the text to fit instead of dropping it.
            val size = p.textSize
            val need = p.measureText(s)
            if (need > w - 2f) p.textSize = (size * (w - 2f) / need).coerceAtLeast(4f)
            val fit = TextUtils.ellipsize(s, p, w - 1f, TextUtils.TruncateAt.END).toString()
            c.drawText(fit, x + (w - p.measureText(fit)) / 2, y + h / 2 + p.textSize * 0.36f, p)
            p.textSize = size
        }

        // Head row
        cell(x0, top, serialW, headH, BRAND_SOFT)
        bold.color = INK; bold.textSize = 8.5f
        centered("ক্র.", x0, top, serialW, headH, bold)
        cell(x0 + serialW, top, nameW, headH, BRAND_SOFT)
        bold.textSize = 10.5f
        c.drawText("আমল", x0 + serialW + 6f, top + headH / 2 + 3.5f, bold)
        val colIndex = grid.columns.withIndex().associate { (i, col) -> col.key to i }
        dates.forEachIndexed { i, d ->
            val x = x0 + serialW + nameW + i * dayW
            val friday = d.dayOfWeek == DayOfWeek.FRIDAY
            val missed = !blank && colIndex[d.toString()]?.let { grid.takbirMissed(it) } == true
            cell(x, top, dayW, headH, if (missed) TAKBIR_MISSED else if (friday) FRIDAY else BRAND_SOFT)
            bold.color = if (missed) TAKBIR_MISSED_INK else INK
            bold.textSize = if (days > 14) 6.5f else if (days > 7) 8f else 9f
            centered(WEEKDAYS[d.dayOfWeek].orEmpty(), x, top + 2f, dayW, headH * 0.5f, bold)
            text.color = if (missed) TAKBIR_MISSED_INK else MUTED; text.textSize = if (days > 14) 5.2f else if (days > 7) 6.5f else 7f
            // Just the date: the month is already in the header.
            if (!blank) centered(bn(d.dayOfMonth), x, top + headH * 0.48f, dayW, headH * 0.5f, text)
        }

        // Amal rows. ✓ bold and large; ✗ cells get a light red background.
        val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; style = Paint.Style.STROKE; strokeWidth = 1.5f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        val tick = Paint(pen).apply { strokeWidth = if (days > 14) 1.5f else 1.8f }
        val thin = Paint(pen).apply { strokeWidth = 0.9f; color = MUTED }
        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; textSize = fontRow }
        fun drawTick(cx: Float, cy: Float, m: Float) {
            val p = android.graphics.Path().apply {
                moveTo(cx - m, cy + m * 0.02f)
                lineTo(cx - m * 0.3f, cy + m * 0.72f)
                lineTo(cx + m * 1.0f, cy - m * 0.78f)
            }
            c.drawPath(p, tick)
        }
        rows.forEachIndexed { r, row ->
            val y = top + headH + r * rowH
            val bg = 0xFFFFFFFF.toInt()
            cell(x0, y, serialW, rowH, bg)
            text.color = MUTED; text.textSize = (fontRow - 1f).coerceAtLeast(6.5f)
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
            val target = zikrTarget(row)
            val fridayOnly = grid.fridayOnly(row)
            dates.forEachIndexed { i, d ->
                val x = x0 + serialW + nameW + i * dayW
                val cellData = if (blank) null else colIndex[d.toString()]?.let { row.cells.getOrNull(it) }
                // A day with no column in the khata (still to come): white, to fill in by pen.
                if (cellData == null) {
                    cell(x, y, dayW, rowH, if (fridayOnly && d.dayOfWeek != DayOfWeek.FRIDAY) OFF_DAY_BG else bg)
                    return@forEachIndexed
                }
                val missedBg = if (row.isTakbir()) TAKBIR_MISSED_BG else MISSED_BG
                cell(x, y, dayW, rowH, if (cellData.state == AmalCellState.MISSED) missedBg else bg)
                // Not due this day (Friday-only amals): a plain gray box.
                if (cellData.state == AmalCellState.OFF_DAY) {
                    cell(x, y, dayW, rowH, OFF_DAY_BG)
                    return@forEachIndexed
                }
                val cx = x + dayW / 2
                val cy = y + rowH / 2
                // Every ✓ the same size: a little smaller than the first bold version.
                val m = minOf(rowH, dayW) * 0.29f
                // Only real numbers are printed; a "✓" value is drawn as the bold tick below.
                val counted = number(cellData.value) != null && (cellData.state == AmalCellState.DONE || cellData.state == AmalCellState.PARTIAL)
                when {
                    // Zikr at (or above) its target: ✓. Below it: the number.
                    counted && target != null && (number(cellData.value) ?: 0) >= target -> drawTick(cx, cy, m)
                    // Counted amals (pages, ayat, minutes) print their number.
                    counted -> {
                        bold.color = INK; bold.textSize = fontRow
                        centered(cellData.value, x, y, dayW, rowH, bold)
                    }
                    cellData.state == AmalCellState.DONE -> drawTick(cx, cy, m)
                    cellData.state == AmalCellState.MISSED -> {
                        val k = m * 0.72f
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
        }
        val fy = top + headH + rows.size * rowH
        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; style = Paint.Style.STROKE; strokeWidth = 1.1f }
        c.drawRect(RectF(x0, top, x0 + tableW, fy), frame)

        // ── Bottom: ustad's comment + signature on one side, the books read on the other (one page only) ──
        val ny = fy + 8f
        // No frames around them: one title on the left, the books on the right.
        val split = M + (W - 2 * M) * 0.5f
        bold.color = INK; bold.textSize = 10f
        c.drawText("উস্তাদজির মন্তব্য ও স্বাক্ষর:", M, ny + 13f, bold)
        if (books.isEmpty()) {
            // Nothing to list: lines to write the names on.
            penLine("দ্বীনি বই:", split + 8f, ny + 13f, W - M)
            var ly = ny + 33f
            while (ly <= ny + noteH) { c.drawLine(split + 8f, ly, W - M, ly, line); ly += 20f }
        }
        if (books.isNotEmpty()) {
            val all = books.distinct()
            val bx = split + 8f
            c.drawText("দ্বীনি বই:", bx, ny + 13f, bold)
            // As many names as fit in the box (two lines); the rest are left out so it stays on one page.
            text.color = INK; text.textSize = 8.5f
            val firstX = bx + bold.measureText("দ্বীনি বই:") + 5f
            val rooms = listOf(W - M - firstX, W - M - bx)
            val lines = mutableListOf("")
            var shown = 0
            for (b in all) {
                val cur = lines.last()
                val piece = if (cur.isEmpty()) b else "$cur, $b"
                if (text.measureText(piece) <= rooms[lines.size - 1]) { lines[lines.size - 1] = piece; shown++ }
                else if (lines.size < 2 && text.measureText(b) <= rooms[1]) { lines.add(b); shown++ }
                else break
            }
            if (shown == 0) { lines[0] = TextUtils.ellipsize(all[0], text, rooms[0], TextUtils.TruncateAt.END).toString(); shown = 1 }
            lines.forEachIndexed { i, l -> c.drawText(l, if (i == 0) firstX else bx, ny + 13f + 12f * i, text) }
            if (shown < all.size) { text.color = MUTED; c.drawText("আরও " + bn(all.size - shown) + "টি", W - M - 40f, ny + noteH - 5f, text) }
        }
    }
}
