package com.muhasabah.app.ui.quran

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import com.muhasabah.app.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Tajweed rules, in the order of tools/export-tajweed.mjs RULES (the index stored in the Quran text files).
 * Colours follow the common colour-coded mushaf convention (as quran.com / alquran.cloud), with lighter tones on
 * dark pages.
 */
enum class TajweedRule(val label: String, val hint: String, val light: Long, val dark: Long) {
    HamWasl("হামযাতুল ওয়াসল", "মিলিয়ে পড়লে উচ্চারিত হয় না", 0xFF9E9E9E, 0xFF8A8F94),
    LaamShamsiyah("লাম শামসিয়্যাহ", "লাম পড়া হয় না, পরের অক্ষরে তাশদীদ", 0xFF9E9E9E, 0xFF8A8F94),
    Silent("নীরব অক্ষর", "লেখা থাকে, উচ্চারিত হয় না", 0xFF9E9E9E, 0xFF8A8F94),
    MaddNormal("মাদ্দে তাবয়ী", "স্বাভাবিক মাদ্দ — ২ হরকত", 0xFF537FFF, 0xFF8FB0FF),
    MaddPermissible("মাদ্দে জায়েয / আরিদ", "২, ৪ বা ৬ হরকত", 0xFF4050FF, 0xFF8C96FF),
    MaddNecessary("মাদ্দে লাযিম", "অবশ্যই ৬ হরকত", 0xFF000EBC, 0xFF6E78FF),
    MaddObligatory("মাদ্দে ওয়াজিব মুত্তাসিল", "৪ বা ৫ হরকত", 0xFF2144C1, 0xFF7C95F0),
    Qalqalah("কলকলা", "সাকিন ق ط ب ج د — প্রতিধ্বনির মতো", 0xFFDD0008, 0xFFFF6B6E),
    Ghunnah("গুন্নাহ", "নূন ও মীমে তাশদীদ — নাকে ২ হরকত", 0xFFFF7E1E, 0xFFFFA35C),
    Ikhfa("ইখফা", "নূন সাকিন/তানবীন লুকিয়ে, গুন্নাহসহ", 0xFF9400A8, 0xFFD76BEA),
    IkhfaShafawi("ইখফায়ে শাফাওয়ী", "মীম সাকিনের পরে ب", 0xFFD500B7, 0xFFFF6BE6),
    Iqlab("ইকলাব", "নূন সাকিন/তানবীন ب-এর আগে م হয়ে যায়", 0xFF26BFFD, 0xFF6BD4FF),
    IdghamGhunnah("ইদগাম (গুন্নাহসহ)", "ي ن م و — মিলিয়ে, নাকে", 0xFF169777, 0xFF43C9A6),
    IdghamNoGhunnah("ইদগাম (গুন্নাহ ছাড়া)", "ل ر — মিলিয়ে, গুন্নাহ ছাড়া", 0xFF169200, 0xFF5BCB45),
    IdghamShafawi("ইদগামে শাফাওয়ী", "মীম সাকিনের পরে م", 0xFF58B800, 0xFF8EDC45),
    IdghamMutajanisayn("ইদগামে মুতাজানিসাইন", "একই মাখরাজের অক্ষর মিলে যায়", 0xFFA1A1A1, 0xFF9AA0A6),
    IdghamMutaqaribayn("ইদগামে মুতাকারিবাইন", "কাছাকাছি মাখরাজের অক্ষর মিলে যায়", 0xFFA1A1A1, 0xFF9AA0A6);

    fun color(dark: Boolean) = Color(if (dark) this.dark else light)
}

private val RULES = TajweedRule.entries

/** Appends [arabic] with its tajweed rules coloured ([spans] = start, end, rule triples). */
internal fun AnnotatedString.Builder.appendTajweed(arabic: String, spans: List<Int>, dark: Boolean) {
    val base = length
    append(quranWaqfSpacing(arabic))
    var i = 0
    while (i + 2 < spans.size) {
        val start = spans[i]
        val end = spans[i + 1]
        val rule = RULES.getOrNull(spans[i + 2])
        if (rule != null && start in 0 until end && end <= arabic.length) {
            // A colour change inside one letter (letter in one colour, its shadda / fatha / kasra in another) makes
            // Android draw the marks on their own, without the font placing them: they slide onto each other or
            // onto the letter. So each span is widened to whole letters (base letter + all its marks).
            var s = start
            while (s > 0 && isMark(arabic[s])) s--
            var e = end
            while (e < arabic.length && isMark(arabic[e])) e++
            addStyle(SpanStyle(color = rule.color(dark)), base + s, base + e)
        }
        i += 3
    }
}

/** Harakat, shadda, sukun, small high letters, dagger alif: drawn on the letter before them. */
private fun isMark(c: Char): Boolean = when (Character.getType(c).toByte()) {
    Character.NON_SPACING_MARK, Character.ENCLOSING_MARK, Character.COMBINING_SPACING_MARK -> true
    else -> false
}

// Pause (waqf) signs written as their own "word": ۖ ۗ ۘ ۙ ۚ ۛ ۜ, small high ط ج etc. (IndoPak ؕ), with the small marks
// some carry (ۢ ۬ ۭ ۪ ۫). Not ۩ (sajdah, a full symbol) or the small waw/yeh letters.
private val WAQF = Regex(" ([\u0610-\u061A\u06D6-\u06DC\u06DF-\u06E4\u06EA-\u06ED]+) ")

/**
 * The text has "word ۚ word": the sign sits on the space before it and the font hangs it towards the next word.
 * With normal spaces the sign touches the next word; with an em space after it, it clears the next word but the
 * gap on the other side (the normal space it sits on) looked too wide. So: the space the sign sits on becomes a
 * hair space, the space after it an em space — the sign stays clear of the next word and the gaps are even.
 * One character for one, so tajweed spans still line up.
 */
internal fun quranWaqfSpacing(arabic: String): String =
    if (arabic.indexOf(' ') < 0) arabic else WAQF.replace(arabic) { "\u200A" + it.groupValues[1] + "\u2003" }

/** True when the reader page is dark (tajweed colours then use lighter tones). */
@Composable
internal fun readerIsDark() = MaterialTheme.colorScheme.background.luminance() < 0.4f

/** Colour key: one row per colour (rules that share a colour share a row). */
@Composable
internal fun TajweedLegend(modifier: Modifier = Modifier) {
    val dark = readerIsDark()
    val groups = listOf(
        listOf(TajweedRule.Qalqalah),
        listOf(TajweedRule.Ghunnah),
        listOf(TajweedRule.Ikhfa),
        listOf(TajweedRule.IkhfaShafawi),
        listOf(TajweedRule.Iqlab),
        listOf(TajweedRule.IdghamGhunnah),
        listOf(TajweedRule.IdghamNoGhunnah),
        listOf(TajweedRule.IdghamShafawi),
        listOf(TajweedRule.MaddNormal),
        listOf(TajweedRule.MaddPermissible),
        listOf(TajweedRule.MaddObligatory),
        listOf(TajweedRule.MaddNecessary),
        listOf(TajweedRule.HamWasl, TajweedRule.LaamShamsiyah, TajweedRule.Silent, TajweedRule.IdghamMutajanisayn, TajweedRule.IdghamMutaqaribayn),
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        groups.forEach { g ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(14.dp).background(g[0].color(dark), CircleShape))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        if (g.size == 1) g[0].label else "ধূসর: না পড়া অক্ষর / একই বা কাছাকাছি মাখরাজের ইদগাম",
                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = g[0].color(dark),
                    )
                    if (g.size == 1) Text(g[0].hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
