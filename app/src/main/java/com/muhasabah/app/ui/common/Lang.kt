package com.muhasabah.app.ui.common

import android.content.Context
import android.util.LruCache
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import com.muhasabah.app.data.AppJson
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/**
 * The language of the app. The code, the data and the website stay Bangla; English is made only when a text is
 * shown ([t], called by the [Text] and [Icon] below). The dictionary is assets/i18n/en.json: Bangla → English,
 * {} stands for a changing part ("{} টি বই" → "{} books"). Bangla is the default; the choice is kept on the phone.
 */
object Lang {
    private const val PREFS = "app-language"
    var english by mutableStateOf(false)
        private set

    private var app: Context? = null

    fun init(context: Context) {
        app = context.applicationContext
        english = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("lang", "bn") == "en"
        if (english) Thread { runCatching { dict } }.start()
    }

    fun context(): Context = app!!

    fun choose(context: Context, en: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("lang", if (en) "en" else "bn").apply()
        english = en
    }

    /** A dictionary entry with changing parts. [strict]: so little fixed text that the parts must be known too. */
    private class Pattern(val regex: Regex, val english: List<String>, val probe: String, val strict: Boolean, val weight: Int, val bullet: Boolean)

    private class Dict(val exact: Map<String, String>, val patterns: List<Pattern>)

    private val dict: Dict by lazy {
        fun read(name: String) = app!!.assets.open("i18n/$name.json").bufferedReader().use {
            AppJson.decodeFromString(MapSerializer(String.serializer(), String.serializer()), it.readText())
        }
        val all = read("en").mapKeys { oneForm(it.key) }
        val patterns = all.filterKeys { "{}" in it }.map { (bn, en) ->
            val parts = bn.split("{}")
            val letters = parts.sumOf { p -> p.count(::isBanglaLetter) }
            Pattern(
                Regex(parts.joinToString("(.*?)") { Regex.escape(it) }, RegexOption.DOT_MATCHES_ALL),
                en.split("{}"), parts.maxBy { it.length }, letters < 8, letters, " • " in bn,
            )
        }.filter { it.weight > 0 }.sortedByDescending { it.weight }
        Dict(all, patterns)
    }

    /** Names and titles of content (amal, surahs, duas…): Bangla in both languages (tools/export-keep.mjs). */
    private val keep: Set<String> by lazy {
        app!!.assets.open("i18n/keep.json").bufferedReader().use { AppJson.decodeFromString(kotlinx.serialization.builtins.ListSerializer(String.serializer()), it.readText()) }.toHashSet()
    }

    private val cache = LruCache<String, String>(2000)

    private fun isBanglaLetter(c: Char) = c in '\u0980'..'\u09FF' && c !in '০'..'৯'
    private fun hasBangla(s: String) = s.any(::isBanglaLetter)
    /** ড় ঢ় য় can be written as one letter or as two; the dictionary knows them as two. */
    private fun oneForm(s: String) = s.replace("\u09DC", "\u09A1\u09BC").replace("\u09DD", "\u09A2\u09BC").replace("\u09DF", "\u09AF\u09BC")
    private fun digits(s: String) = s.map { c -> if (c in '০'..'৯') '0' + (c - '০') else c }.joinToString("")

    /** [s] as it should be shown in the chosen language. */
    fun t(s: String): String {
        if (!english || s.none { it in '\u0980'..'\u09FF' || it == '।' }) return s
        cache.get(s)?.let { return it }
        return (runCatching { find(oneForm(s), 0) }.getOrNull() ?: s).also { cache.put(s, it) }
    }

    /** Marks a name of content, so that it stays Bangla even when the same word is also a label of the app (the surah meaning "নারী"). Ends at " • ". */
    fun own(s: String): String = if (english) OWN + s else s
    private const val OWN = "\u2060"

    /** The English of [s], or null when the dictionary does not know it (a name, a message somebody wrote…). */
    private fun find(s: String, depth: Int): String? {
        if (!hasBangla(s)) return digits(s)
        if (depth > 6 || s.length > 1200) return null
        val core = s.trim()
        if (core.length != s.length) return find(core, depth)?.let { s.takeWhile(Char::isWhitespace) + it + s.takeLastWhile(Char::isWhitespace) }
        if (s.startsWith(OWN) && " • " !in s) return s.removePrefix(OWN)
        if (s in keep) return s
        dict.exact[s]?.let { return it }
        // "৫ মিনিট", "৩টি বই": a number before a known word.
        Regex("^([+~]?[০-৯0-9][০-৯0-9.,/:%]*)\\s*(.+)$", RegexOption.DOT_MATCHES_ALL).find(s)?.let { m ->
            // "# বার": the word after a number, where it differs (বার alone is a weekday).
            (dict.exact["# " + m.groupValues[2]] ?: dict.exact[m.groupValues[2]])?.let { return (digits(m.groupValues[1]) + " " + it).trimEnd() }
        }
        // "… • …": texts of their own, so split there before trying patterns made for one of them.
        if (" • " in s) {
            fromPatterns(s, depth) { it.bullet }?.let { return it }
            split(s, " • ", depth)?.let { return it }
        }
        fromPatterns(s, depth) { true }?.let { return it }
        // "২৯ ডিসেম্বর ২০২৬", "নামাজ ০/১৮", "৩৬ মিনিট বাকি": a number at an end, known words beside it.
        CLOCK.matchEntire(s)?.let { m ->
            val hour = digits(m.groupValues[2]).toInt()
            val am = when (m.groupValues[1]) { "ভোর", "সকাল" -> true; "রাত" -> hour == 12 || hour < 6; "দুপুর" -> hour in 9..11; else -> false }
            return digits(m.groupValues[2] + m.groupValues[3]) + if (am) " AM" else " PM"
        }
        LEAD.find(s)?.let { m -> find(m.groupValues[2], depth + 1)?.let { return digits(m.groupValues[1]) + " " + it.replaceFirstChar { c -> if (it.length > 1 && it[1].isLowerCase() && !it.startsWithName()) c.lowercaseChar() else c } } }
        TRAIL.find(s)?.let { m -> find(m.groupValues[1], depth + 1)?.let { return it + " " + digits(m.groupValues[2]) } }
        if (s.startsWith("• ") || s.startsWith("· ")) return find(s.drop(2), depth + 1)?.let { s.take(2) + it }
        // Several known texts in one line. A piece nobody knows (a name) stays as it is, if another one is known.
        for (sep in SEPARATORS) {
            split(s, sep, depth)?.let { return it }
        }
        // "(…)", "নাম:" and the like.
        if (s.startsWith("(") && s.endsWith(")")) return find(s.substring(1, s.length - 1), depth + 1)?.let { "($it)" }
        val last = s.last()
        if (last in ":।…!?.,") return find(s.dropLast(1), depth + 1)?.let { it + if (last == '।') '.' else last }
        // "… [২:৬৭]"
        Regex("^(.+?)\\s*(\\[[০-৯:,\\s–-]+])$").find(s)?.let { m -> find(m.groupValues[1], depth + 1)?.let { return it + " " + digits(m.groupValues[2]) } }
        Regex("^(.+?) (\\(.+\\))$").find(s)?.let { m ->
            val a = find(m.groupValues[1], depth + 1)
            val b = find(m.groupValues[2], depth + 1)
            if (a != null && b != null) return "$a $b"
        }
        return null
    }

    private fun fromPatterns(s: String, depth: Int, use: (Pattern) -> Boolean): String? {
        for (p in dict.patterns) {
            if (!use(p) || p.probe !in s) continue
            val m = p.regex.matchEntire(s) ?: continue
            val parts = m.groupValues.drop(1).map { g -> find(g, depth + 1) ?: if (p.strict) null else digits(g) }
            if (parts.any { it == null }) continue
            return buildString { p.english.forEachIndexed { i, e -> append(e); parts.getOrNull(i)?.let(::append) } }
        }
        return null
    }

    /** A piece nobody knows (a name) stays as it is, if another one is known. */
    private fun split(s: String, sep: String, depth: Int): String? {
        if (sep !in s) return null
        val pieces = s.split(sep)
        val done = pieces.map { find(it, depth + 1) }
        if (done.indices.none { done[it] != null && hasBangla(pieces[it]) }) return null
        return done.indices.joinToString(sep) { done[it] ?: pieces[it] }
    }

    private val CLOCK = Regex("(ভোর|সকাল|দুপুর|বিকাল|বিকেল|সন্ধ্যা|রাত) ([০-৯]{1,2})(:[০-৯]{2})")
    private val LEAD = Regex("^([০-৯][০-৯.,/:%]*) (.+)$")
    private val TRAIL = Regex("^(.+?) ([০-৯][০-৯.,/:%]*|\\([০-৯][০-৯.,/:%]*\\))$")
    private val NAMES = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December", "Jan", "Feb", "Mar", "Apr", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec", "Muharram", "Safar", "Rabi", "Jumada", "Rajab", "Sha", "Ramadan", "Shawwal", "Dhu", "Zil", "Hijri", "Fri", "Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Takbir", "Quran", "Surah")
    private fun String.startsWithName() = NAMES.any { startsWith(it) }
    private val SEPARATORS = listOf("\n", " • ", " · ", " — ", " | ", " – ", ", ")
}

/** Text of the app: shown in the chosen language. For words people wrote themselves use [OwnText]. */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    autoSize: androidx.compose.foundation.text.TextAutoSize? = null,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    val en = Lang.english
    OwnText(
        remember(text, en) { Lang.t(text) }, modifier, color, fontSize, fontStyle, fontWeight, fontFamily, letterSpacing, textDecoration, textAlign,
        lineHeight, overflow, softWrap, maxLines, minLines, autoSize, onTextLayout, style,
    )
}

/** Exactly [text], in either language: messages, notices, reviews, names, Quran and hadith text. */
@Composable
fun OwnText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    autoSize: androidx.compose.foundation.text.TextAutoSize? = null,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) = androidx.compose.material3.Text(
    text = text, modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle, fontWeight = fontWeight, fontFamily = fontFamily,
    letterSpacing = letterSpacing, textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight, overflow = overflow,
    softWrap = softWrap, maxLines = maxLines, minLines = minLines, autoSize = autoSize, onTextLayout = onTextLayout, style = style,
)

@Composable
fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
) = androidx.compose.material3.Text(
    text = text, modifier = modifier, color = color, fontSize = fontSize, fontWeight = fontWeight, fontFamily = fontFamily, textAlign = textAlign,
    lineHeight = lineHeight, overflow = overflow, softWrap = softWrap, maxLines = maxLines, onTextLayout = onTextLayout, style = style,
)

@Composable
fun Icon(imageVector: ImageVector, contentDescription: String?, modifier: Modifier = Modifier, tint: Color = androidx.compose.material3.LocalContentColor.current) =
    androidx.compose.material3.Icon(imageVector, contentDescription?.let(Lang::t), modifier, tint)

@Composable
fun Icon(painter: Painter, contentDescription: String?, modifier: Modifier = Modifier, tint: Color = androidx.compose.material3.LocalContentColor.current) =
    androidx.compose.material3.Icon(painter, contentDescription?.let(Lang::t), modifier, tint)
