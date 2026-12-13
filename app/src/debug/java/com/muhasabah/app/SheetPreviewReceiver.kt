package com.muhasabah.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.muhasabah.app.data.site.AmalCellState
import com.muhasabah.app.data.site.AmalGrid
import com.muhasabah.app.data.site.AmalGridCell
import com.muhasabah.app.data.site.AmalGridColumn
import com.muhasabah.app.data.site.AmalGridRow
import com.muhasabah.app.ui.amal.AmalSheetPdf
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Debug builds only: draws the A4 amalnama sheet with sample data (Friday → Thursday, two days filled) and saves
 * page 1 as files/probe/sheet.png, to look at the design without a login.
 * `adb shell am broadcast -n com.muhasabah.app/.SheetPreviewReceiver`
 */
class SheetPreviewReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val titles = listOf(
            "তাহাজ্জুদ", "ফজরের সুন্নাত", "ফজরের তাকবীরে উলা", "ফজরের পর আয়াতুল কুরসী ও তিন তাসবিহ", "ইশরাকের নামাজ",
            "যোহরের আগে সুন্নাত", "যোহরের তাকবীরে উলা", "যোহরের পর আয়াতুল কুরসী ও তিন তাসবিহ", "যোহরের পরের সুন্নাত",
            "আসরের তাকবীরে উলা", "আসরের পর আয়াতুল কুরসী ও তিন তাসবিহ", "মাগরিবের তাকবীরে উলা", "মাগরিবের পর আয়াতুল কুরসী ও তিন তাসবিহ",
            "মাগরিবের সুন্নাত", "ইশার তাকবীরে উলা", "ইশার পর আয়াতুল কুরসী ও তিন তাসবিহ", "ইশার সুন্নাত", "বিতরের নামাজ",
            "আধা ঘণ্টা কুরআন তিলাওয়াত", "তরজমা পাঠ (আয়াত)", "দ্বীনি বই পাঠ (পৃষ্ঠা)", "প্রতিদিন ৫০০ বার জিকির",
            "সূরা মুলক তিলাওয়াত", "দরুদ পাঠ", "কারও উপকার করা", "ঘরের কাজে সাহায্য করা", "আত্মীয়ের খোঁজখবর নেওয়া",
            "পরিবারের সাথে উত্তম আচরণ", "গীবত বা অপ্রয়োজনীয় কথা না বলা", "মিথ্যা কথা না বলা", "রাগ প্রকাশ না করা",
            "হারাম জিনিসে দৃষ্টি না দেওয়া", "অতিরিক্ত মোবাইল ব্যবহার না করা", "রাতে ঘুমানোর আগে আমলনামা পূরণ",
        )
        val friday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.FRIDAY))
        val filled = listOf(friday, friday.plusDays(1))
        val columns = filled.map { d ->
            AmalGridColumn(d.toString(), d.dayOfMonth.toString(), "", "", false, false, d.dayOfWeek == DayOfWeek.FRIDAY, 90, null, false)
        }
        val rows = titles.mapIndexed { i, t ->
            val cells = filled.mapIndexed { di, _ ->
                when {
                    i == 0 -> AmalGridCell(AmalCellState.MISSED, "", null)
                    i == 10 && di == 1 -> AmalGridCell(AmalCellState.MISSED, "", null)
                    i == 19 -> AmalGridCell(AmalCellState.DONE, "৫০", null)
                    i == 20 -> AmalGridCell(AmalCellState.DONE, "২", null)
                    else -> AmalGridCell(AmalCellState.DONE, "", null)
                }
            }
            AmalGridRow("r$i", t, "", cells, cells.count { it.state == AmalCellState.MISSED }, true)
        }
        val grid = AmalGrid(
            title = "", eyebrow = "", badges = emptyList(), warning = null, members = emptyList(), selectedMemberId = null,
            memberId = null, memberName = "আসিফ", streak = com.muhasabah.app.data.site.AmalStreak("পাঁচ ওয়াক্তে তাকবীরে উলা", 12, 19, "", emptyList(), 3, 5), windowLabel = "", stats = emptyList(), topMissed = emptyList(),
            columns = columns, rows = rows, totalPercent = "৯০%", truncatedNote = null, comments = emptyList(),
            showComments = false, commentTarget = null, isSelf = true, message = null,
        )
        val pdf = AmalSheetPdf.build(context, grid, friday, 7, "পিতার নাম" to "মনোয়ার")
        ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { renderer ->
                renderer.openPage(0).use { page ->
                    val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    val out = File(context.filesDir, "probe").apply { mkdirs() }
                    File(out, "sheet.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
            }
        }
    }
}
