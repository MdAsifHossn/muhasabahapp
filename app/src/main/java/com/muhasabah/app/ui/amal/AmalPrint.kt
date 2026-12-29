package com.muhasabah.app.ui.amal

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.muhasabah.app.data.site.AmalCellState
import com.muhasabah.app.data.site.AmalGrid
import com.muhasabah.app.ui.common.bn
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Printable amal khata: the grid as shown (7 / 30 days, a month …) drawn onto A4 landscape pages —
 * a month fits on one page; longer windows continue on the next pages (31 days each).
 * Paper colours are fixed (print is always light), independent of the app theme.
 */
object AmalPrint {
    private const val W = 842 // A4 landscape, PostScript points
    private const val H = 595
    private const val M = 22f
    private const val DAYS_PER_PAGE = 31

    private const val INK = 0xFF1A2224.toInt()
    private const val MUTED = 0xFF5E6B6C.toInt()
    private const val LINE = 0xFFC9D3D1.toInt()
    private const val HEAD = 0xFFEEF3F1.toInt()
    private const val BRAND = 0xFF0F5257.toInt()
    private const val TAKBIR = 0xFFF6EBCB.toInt()

    private fun fill(state: AmalCellState): Int = when (state) {
        AmalCellState.DONE -> 0xFFDDF3E4.toInt()
        AmalCellState.PARTIAL -> 0xFFFCEFD2.toInt()
        AmalCellState.MISSED -> 0xFFFBE0DE.toInt()
        AmalCellState.EXEMPT -> 0xFFF9E1EE.toInt()
        AmalCellState.NO_ENTRY -> 0xFFF1F3F3.toInt()
        AmalCellState.OFF_DAY -> 0xFFFFFFFF.toInt()
    }

    private fun ink(state: AmalCellState): Int = when (state) {
        AmalCellState.DONE -> 0xFF15803D.toInt()
        AmalCellState.PARTIAL -> 0xFFB45309.toInt()
        AmalCellState.MISSED -> 0xFFC62828.toInt()
        AmalCellState.EXEMPT -> 0xFFBE185D.toInt()
        else -> MUTED
    }

    /** Writes the PDF to the cache and returns it. */
    fun build(context: Context, grid: AmalGrid, rangeLabel: String): File {
        val doc = PdfDocument()
        val chunks = grid.columns.indices.chunked(DAYS_PER_PAGE).ifEmpty { listOf(emptyList()) }
        chunks.forEachIndexed { pageNo, cols ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo + 1).create())
            drawPage(page.canvas, grid, cols, rangeLabel, pageNo + 1, chunks.size)
            doc.finishPage(page)
        }
        val dir = File(context.cacheDir, "print").apply { mkdirs() }
        val safe = grid.memberName.ifBlank { "amalnama" }.replace(Regex("[\\\\/:*?\"<>|]"), " ").trim()
        val file = File(dir, "আমলনামা - $safe - $rangeLabel.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    private fun drawPage(c: Canvas, grid: AmalGrid, cols: List<Int>, rangeLabel: String, pageNo: Int, pages: Int) {
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; textSize = 8f }
        val bold = TextPaint(text).apply { typeface = Typeface.DEFAULT_BOLD }
        val line = Paint().apply { color = LINE; style = Paint.Style.STROKE; strokeWidth = 0.5f }
        val box = Paint().apply { style = Paint.Style.FILL }

        // Header
        bold.textSize = 16f; bold.color = BRAND
        c.put("আমলনামা — আমলের খাতা", M, M + 14f, bold)
        bold.textSize = 11f; bold.color = INK
        c.put(grid.memberName, M, M + 32f, bold)
        text.textSize = 8.5f; text.color = MUTED
        val window = cols.takeIf { it.isNotEmpty() }?.let { bn(grid.columns[it.first()].fullLabel) + " – " + bn(grid.columns[it.last()].fullLabel) } ?: ""
        c.put("$rangeLabel  •  $window", M, M + 45f, text)
        val right = "সম্পন্নতা ${grid.totalPercent}" + if (pages > 1) "   •   পৃষ্ঠা ${bn(pageNo)}/${bn(pages)}" else ""
        bold.textSize = 10f; bold.color = BRAND
        c.put(right, W - M - bold.widthOf(right), M + 14f, bold)
        if (grid.topMissed.isNotEmpty()) {
            text.textSize = 8f; text.color = 0xFFC62828.toInt()
            val miss = "সবচেয়ে বেশি মিস: " + grid.topMissed.joinToString("  •  ") { "${it.first} (${it.second})" }
            c.put(TextUtils.ellipsize(miss, text, W - 2 * M - 260f, TextUtils.TruncateAt.END).toString(), W - M - minOf(text.widthOf(miss), W - 2 * M - 260f), M + 32f, text)
        }

        // Table geometry: everything fits the page (row height shrinks for long lists).
        val top = M + 56f
        val legendH = 16f
        val nameW = 170f
        val missW = 30f
        val headH = 26f
        val footH = 16f
        val dayW = if (cols.isEmpty()) 0f else (W - 2 * M - nameW - missW) / cols.size
        val rows = grid.rows
        val rowH = if (rows.isEmpty()) 14f else ((H - M - legendH - top - headH - footH) / rows.size).coerceIn(9f, 22f)
        val fontRow = (rowH * 0.62f).coerceIn(6f, 8.5f)
        val tableW = nameW + dayW * cols.size + missW

        fun cell(x: Float, y: Float, w: Float, h: Float, color: Int) {
            box.color = color; c.drawRect(x, y, x + w, y + h, box); c.drawRect(x, y, x + w, y + h, line)
        }
        fun centered(s: String, x: Float, y: Float, w: Float, h: Float, p: TextPaint) {
            val tw = p.widthOf(s)
            c.put(s, x + (w - tw) / 2, y + h / 2 + p.textSize * 0.36f, p)
        }

        // Head row
        cell(M, top, nameW, headH, HEAD)
        bold.textSize = 8.5f; bold.color = INK
        c.put("আমল", M + 4f, top + headH / 2 + 3f, bold)
        cols.forEachIndexed { i, ci ->
            val col = grid.columns[ci]
            val x = M + nameW + i * dayW
            cell(x, top, dayW, headH, if (col.isFriday) 0xFFE6F0EF.toInt() else HEAD)
            bold.textSize = 7.5f; bold.color = if (col.isFriday) BRAND else INK
            centered(bn(col.dayNumber), x, top, dayW, headH * 0.6f, bold)
            text.textSize = 5.5f; text.color = MUTED
            centered(col.weekday, x, top + headH * 0.45f, dayW, headH * 0.55f, text)
        }
        cell(M + nameW + cols.size * dayW, top, missW, headH, HEAD)
        bold.textSize = 7.5f; bold.color = 0xFFC62828.toInt()
        centered("মিস", M + nameW + cols.size * dayW, top, missW, headH, bold)

        // Amal rows
        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; textSize = fontRow }
        rows.forEachIndexed { r, row ->
            val y = top + headH + r * rowH
            val takbir = "তাকবীর" in row.title || "উলা" in row.title || "আউয়াল" in row.title
            cell(M, y, nameW, rowH, if (takbir) TAKBIR else 0xFFFFFFFF.toInt())
            val layout = StaticLayout.Builder.obtain(row.title, 0, row.title.length, namePaint, (nameW - 8f).toInt())
                .setMaxLines(if (rowH >= 16f) 2 else 1).setEllipsize(TextUtils.TruncateAt.END).setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 0.9f).setIncludePad(false).build()
            c.save(); c.translate(M + 4f, y + (rowH - layout.height) / 2); layout.draw(c); c.restore()
            var missed = 0
            cols.forEachIndexed { i, ci ->
                val st = row.cells.getOrNull(ci)?.state ?: AmalCellState.OFF_DAY
                if (st == AmalCellState.MISSED) missed++
                val x = M + nameW + i * dayW
                cell(x, y, dayW, rowH, fill(st))
                val mark = when (st) {
                    AmalCellState.DONE, AmalCellState.PARTIAL -> row.cells[ci].value.ifBlank { "✓" }
                    AmalCellState.MISSED -> "✗"
                    AmalCellState.EXEMPT -> "—"
                    AmalCellState.NO_ENTRY -> "·"
                    AmalCellState.OFF_DAY -> ""
                }
                bold.textSize = fontRow; bold.color = ink(st)
                centered(TextUtils.ellipsize(mark, bold, dayW - 2f, TextUtils.TruncateAt.END).toString(), x, y, dayW, rowH, bold)
            }
            val mx = M + nameW + cols.size * dayW
            cell(mx, y, missW, rowH, 0xFFFFFFFF.toInt())
            bold.textSize = fontRow; bold.color = if (missed > 0) 0xFFC62828.toInt() else 0xFF15803D.toInt()
            centered(if (missed > 0) bn(missed) else "✓", mx, y, missW, rowH, bold)
        }

        // Day completion row
        val fy = top + headH + rows.size * rowH
        cell(M, fy, nameW, footH, HEAD)
        bold.textSize = 7.5f; bold.color = INK
        c.put("দিনের সম্পন্নতা", M + 4f, fy + footH / 2 + 2.5f, bold)
        cols.forEachIndexed { i, ci ->
            val p = grid.columns[ci].percent
            val x = M + nameW + i * dayW
            cell(x, fy, dayW, footH, HEAD)
            bold.textSize = 6.5f
            bold.color = when { p == null -> MUTED; p >= 80 -> 0xFF15803D.toInt(); p >= 50 -> 0xFFB45309.toInt(); else -> 0xFFC62828.toInt() }
            centered(p?.let { bn(it) + "%" } ?: "·", x, fy, dayW, footH, bold)
        }
        cell(M + nameW + cols.size * dayW, fy, missW, footH, HEAD)

        // Outer frame + legend
        val frame = Paint().apply { color = MUTED; style = Paint.Style.STROKE; strokeWidth = 0.8f }
        c.drawRect(RectF(M, top, M + tableW, fy + footH), frame)
        text.textSize = 7f; text.color = MUTED
        var lx = M
        val ly = H - M - 2f
        listOf(
            AmalCellState.DONE to "✓ / সংখ্যা = সম্পন্ন", AmalCellState.PARTIAL to "আংশিক", AmalCellState.MISSED to "✗ মিস",
            AmalCellState.EXEMPT to "— ওজরের দিন", AmalCellState.NO_ENTRY to "· এন্ট্রি নেই",
        ).forEach { (st, label) ->
            box.color = fill(st); c.drawRect(lx, ly - 7f, lx + 9f, ly + 1f, box); c.drawRect(lx, ly - 7f, lx + 9f, ly + 1f, line)
            c.put(label, lx + 12f, ly, text)
            lx += 12f + text.widthOf(label) + 14f
        }
        box.color = TAKBIR; c.drawRect(lx, ly - 7f, lx + 9f, ly + 1f, box)
        c.put("তাকবীরে উলা / আউয়াল ওয়াক্ত", lx + 12f, ly, text)
        val stamp = "amalnama.vercel.app"
        c.put(stamp, W - M - text.widthOf(stamp), ly, text)
    }

    /** Opens Android's print dialog (a printer, or "Save as PDF"). */
    fun print(context: Context, file: File, jobName: String, landscape: Boolean = true) {
        val pm = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val attrs = PrintAttributes.Builder()
            .setMediaSize(if (landscape) PrintAttributes.MediaSize.ISO_A4.asLandscape() else PrintAttributes.MediaSize.ISO_A4.asPortrait())
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        pm.print(jobName, FileAdapter(file, jobName), attrs)
    }

    /** Sends the PDF to WhatsApp, Drive, email … */
    fun share(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "আমলনামা PDF পাঠান").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Sends the sheet image to WhatsApp, Messenger … */
    fun shareImage(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "আমলনামার ছবি পাঠান").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Copies the image into the gallery (Pictures/আমলনামা). Android 10+ only (no storage permission); false otherwise. */
    fun saveImageToGallery(context: Context, file: File): Boolean {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) return false
        val resolver = context.contentResolver
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, file.name)
            put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, android.os.Environment.DIRECTORY_PICTURES + "/আমলনামা")
            put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        return try {
            resolver.openOutputStream(uri)?.use { out -> FileInputStream(file).use { it.copyTo(out) } } ?: error("no stream")
            values.clear()
            values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            false
        }
    }

    private class FileAdapter(private val file: File, private val name: String) : PrintDocumentAdapter() {
        override fun onLayout(old: PrintAttributes?, new: PrintAttributes, cancel: CancellationSignal, callback: LayoutResultCallback, extras: Bundle?) {
            if (cancel.isCanceled) return callback.onLayoutCancelled()
            callback.onLayoutFinished(PrintDocumentInfo.Builder("$name.pdf").setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(), old != new)
        }

        override fun onWrite(pages: Array<out PageRange>, destination: ParcelFileDescriptor, cancel: CancellationSignal, callback: WriteResultCallback) {
            try {
                FileInputStream(file).use { input -> FileOutputStream(destination.fileDescriptor).use { input.copyTo(it) } }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.message)
            }
        }
    }
}

/** The printed sheet is Bangla in both languages. */
internal fun Canvas.put(s: String, x: Float, y: Float, p: Paint) = drawText(s, x, y, p)
internal fun Paint.widthOf(s: String): Float = measureText(s)
