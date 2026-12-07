package com.muhasabah.app.data.quran

import android.content.Context
import android.util.LruCache
import com.muhasabah.app.data.AppJson
import com.muhasabah.app.data.Ayah
import com.muhasabah.app.data.QuranResponse
import com.muhasabah.app.data.site.QuranJuzStarts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** One ayah of the bundled text (assets/quran/text/NNN.json, written by tools/export-quran.mjs). */
class BundledAyah(
    val number: Int,
    val numberInSurah: Int,
    val page: Int,
    val juz: Int,
    val uthmani: String,
    val indopak: String,
    val bangla: String,
    /** Tajweed colouring of [uthmani]: [start, end, rule] triples (tools/export-tajweed.mjs). */
    val tajweed: List<Int> = emptyList(),
    /** The same rules on [indopak]. */
    val tajweedIndoPak: List<Int> = emptyList(),
)

class BundledSurah(val number: Int, val englishName: String, val ayahs: List<BundledAyah>)

/**
 * The whole Quran shipped inside the APK: Uthmani + Indo-Pak (nastaleeq) Arabic, Bangla
 * translation, page and juz of every ayah — the same text and cleaning as the website's
 * /api/quran route, so the reader never needs the network for text.
 */
object QuranBundle {
    private val surahs = LruCache<Int, BundledSurah>(12)

    @Volatile
    private var meta: Meta? = null

    class Meta(val version: String, val counts: List<Int>, val audio: Map<String, String>) {
        /** Global number of each surah's first ayah (index 0 = surah 1). */
        val firstAyah: IntArray = IntArray(114).also { arr ->
            var n = 1
            for (i in 0 until 114) {
                arr[i] = n
                n += counts.getOrElse(i) { 0 }
            }
        }

        fun ayahCount(surah: Int) = counts.getOrElse(surah - 1) { 0 }

        /** Global ayah numbers of a surah. */
        fun range(surah: Int): IntRange = firstAyah[surah - 1] until firstAyah[surah - 1] + ayahCount(surah)

        /** Surah of a global ayah number. */
        fun surahOf(number: Int): Int {
            var lo = 0
            var hi = 113
            while (lo < hi) {
                val mid = (lo + hi + 1) / 2
                if (firstAyah[mid] <= number) lo = mid else hi = mid - 1
            }
            return lo + 1
        }
    }

    fun meta(context: Context): Meta = meta ?: synchronized(this) {
        meta ?: run {
            val text = context.assets.open("quran/meta.json").bufferedReader().use { it.readText() }
            val obj = AppJson.parseToJsonElement(text).jsonObject
            Meta(
                version = obj["version"]?.jsonPrimitive?.content.orEmpty(),
                counts = obj["counts"]?.jsonArray?.map { it.jsonPrimitive.int }.orEmpty(),
                audio = (obj["audio"] as? JsonObject)?.mapValues { it.value.jsonPrimitive.content }.orEmpty(),
            ).also { meta = it }
        }
    }

    /** Per-ayah MP3 of [reciter] (alquran.cloud CDN), e.g. .../128/ar.alafasy/262.mp3. */
    fun audioUrl(context: Context, reciter: String, number: Int): String {
        val template = meta(context).audio[reciter] ?: "https://cdn.islamic.network/quran/audio/128/$reciter/{n}.mp3"
        return template.replace("{n}", number.toString())
    }

    suspend fun surah(context: Context, n: Int): BundledSurah = withContext(Dispatchers.IO) {
        require(n in 1..114) { "surah $n" }
        surahs.get(n) ?: read(context, n).also { surahs.put(n, it) }
    }

    private fun read(context: Context, n: Int): BundledSurah {
        val text = context.assets.open("quran/text/%03d.json".format(n)).bufferedReader().use { it.readText() }
        val obj = AppJson.parseToJsonElement(text).jsonObject
        val rows = obj["a"]!!.jsonArray.map { element ->
            val row = element as JsonArray
            BundledAyah(
                number = row[0].jsonPrimitive.int,
                numberInSurah = row[1].jsonPrimitive.int,
                page = row[2].jsonPrimitive.int,
                juz = row[3].jsonPrimitive.int,
                uthmani = row[4].jsonPrimitive.content,
                indopak = row[5].jsonPrimitive.content,
                bangla = row[6].jsonPrimitive.content,
                tajweed = (row.getOrNull(7) as? JsonArray)?.map { it.jsonPrimitive.int }.orEmpty(),
                tajweedIndoPak = (row.getOrNull(8) as? JsonArray)?.map { it.jsonPrimitive.int }.orEmpty(),
            )
        }
        return BundledSurah(n, obj["e"]?.jsonPrimitive?.content.orEmpty(), rows)
    }

    /**
     * A surah or juz ([mode] "surah"/"juz") in the same shape as the site's /api/quran reply.
     * Indo-Pak falls back to Uthmani for any ayah without Indo-Pak text (as the site does).
     */
    suspend fun load(context: Context, mode: String, id: Int, reciter: String, script: String, translation: List<String>? = null): QuranResponse {
        val parts: List<Pair<BundledSurah, List<BundledAyah>>> = if (mode == "juz") {
            require(id in 1..30) { "juz $id" }
            val first = QuranJuzStarts[id - 1].first
            val last = if (id == 30) 114 else QuranJuzStarts[id].first
            (first..last).map { surah(context, it) }.map { it to it.ayahs.filter { a -> a.juz == id } }.filter { it.second.isNotEmpty() }
        } else {
            val s = surah(context, id)
            listOf(s to s.ayahs)
        }
        val wantIndoPak = script != "uthmani"
        var allIndoPak = wantIndoPak
        val ayahs = parts.flatMap { (s, list) ->
            list.map { a ->
                val indoPak = wantIndoPak && a.indopak.isNotBlank()
                val arabic = if (indoPak) a.indopak else a.uthmani.also { if (wantIndoPak) allIndoPak = false }
                Ayah(
                    number = a.number,
                    numberInSurah = a.numberInSurah,
                    page = a.page,
                    surahNumber = s.number,
                    surahName = s.englishName,
                    arabic = arabic,
                    bangla = translation?.getOrNull(a.number - 1)?.takeIf { it.isNotBlank() } ?: a.bangla,
                    tajweed = if (indoPak) a.tajweedIndoPak else a.tajweed,
                    audio = audioUrl(context, reciter, a.number),
                )
            }
        }
        return QuranResponse(reciter = reciter, script = if (allIndoPak) "indopak" else "uthmani", ayahs = ayahs)
    }
}
