package com.muhasabah.app.data

import kotlinx.serialization.Serializable

// ── Quran ────────────────────────────────────────────────────────────────
@Serializable
data class Surah(
    val number: Int,
    val name: String,
    val englishName: String,
    val banglaName: String,
    val englishMeaning: String = "",
    val banglaMeaning: String = "",
    val numberOfAyahs: Int,
    val revelationType: String = "",
)

@Serializable
data class Ayah(
    val number: Int,
    val numberInSurah: Int,
    val page: Int = 1,
    val surahNumber: Int,
    val surahName: String = "",
    val arabic: String,
    val bangla: String = "",
    val audio: String = "",
    /** Tajweed colouring of [arabic] (Uthmani or Indo-Pak): [start, end, rule] triples. */
    val tajweed: List<Int> = emptyList(),
    /** Whose translation [bangla] is (shown under it). */
    val translator: String = "",
)

@Serializable
data class QuranResponse(val reciter: String = "", val script: String = "", val ayahs: List<Ayah>)

// ── Hadith ───────────────────────────────────────────────────────────────
@Serializable
data class HadithGroup(val id: String, val title: String, val note: String? = null)

@Serializable
data class HadithBook(
    val id: String,
    val nameBn: String,
    val nameAr: String,
    val nameEn: String,
    val compilerBn: String,
    val description: String,
    val group: String,
    val language: String,
    val allSahih: Boolean = false,
)

@Serializable
data class HadithBooksFile(val groups: List<HadithGroup>, val books: List<HadithBook>)

@Serializable
data class HadithSection(
    val number: Int,
    val nameBn: String? = null,
    val nameEn: String = "",
    val nameAr: String? = null,
    // Some books number sub-hadiths like 3604.1, so these are not always whole numbers.
    val first: Double,
    val last: Double,
) {
    val title: String get() = nameBn ?: nameEn
}

/** 3604.0 → "3604", 3604.1 → "3604.1". */
fun hadithNumberText(n: Double): String = if (n % 1.0 == 0.0) n.toLong().toString() else n.toString()

@Serializable
data class HadithGrade(val name: String = "", val grade: String = "")

@Serializable
data class HadithEntry(
    /** Not always whole: sub-hadiths like 4931.2. */
    val number: Double,
    val reference: String? = null,
    val text: String = "",
    val arabic: String = "",
    val narrator: String? = null,
    val grades: List<HadithGrade> = emptyList(),
)

@Serializable
data class HadithPayload(val book: String, val section: Int, val language: String = "bn", val hadiths: List<HadithEntry>)

// ── Dua ──────────────────────────────────────────────────────────────────
@Serializable
data class DuaBook(val id: Int, val title: String, val chapterCount: Int = 0, val duaCount: Int = 0)

@Serializable
data class DuaCategory(val id: Int, val title: String)

@Serializable
data class DuaSegment(
    val introduction: String = "",
    val arabic: String = "",
    val pronunciation: String = "",
    val meaning: String = "",
    val note: String = "",
    val reference: String = "",
)

@Serializable
data class Dua(
    val id: Int,
    val title: String = "",
    val tags: String = "",
    val categoryIds: List<Int> = emptyList(),
    val segments: List<DuaSegment> = emptyList(),
)

@Serializable
data class DuaChapter(val id: String, val bookId: Int, val number: Int = 0, val title: String, val duas: List<Dua> = emptyList())

@Serializable
data class DuaCatalog(val books: List<DuaBook>, val categories: List<DuaCategory> = emptyList(), val chapters: List<DuaChapter>)

// ── Names of Allah ───────────────────────────────────────────────────────
@Serializable
data class NameEvidence(val label: String = "", val kind: String = "")

@Serializable
data class AllahName(
    val id: Int,
    val arabic: String,
    val bangla: String,
    val meaning: String,
    val explanation: String = "",
    val category: String = "",
    val transliteration: String = "",
    val reflection: String = "",
    val evidence: NameEvidence? = null,
)

// ── Prayer times ─────────────────────────────────────────────────────────
@Serializable
data class PrayerMinutes(
    val fajr: Int,
    val sunrise: Int,
    val ishraq: Int,
    val dhuhr: Int,
    val asr: Int,
    val maghrib: Int,
    val isha: Int,
    val sahariEnd: Int,
    val iftar: Int,
)

@Serializable
data class PrayerTiming(
    val district: String = "",
    val source: String = "live",
    val minutes: PrayerMinutes,
)

// ── Auth (better-auth) ───────────────────────────────────────────────────
@Serializable
data class SessionUser(
    val id: String,
    val name: String = "",
    val email: String = "",
    val role: String = "MEMBER",
    val isActive: Boolean = true,
)

@Serializable
data class SessionResponse(val user: SessionUser? = null)
