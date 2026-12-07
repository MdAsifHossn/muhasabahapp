package com.muhasabah.app.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.muhasabah.app.MuhasabahApplication
import com.muhasabah.app.data.quran.QuranDownloads
import com.muhasabah.app.data.quran.QuranTranslations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Hadith kitabs kept on the phone (filesDir/hadith/<book>/<section>.json.gz — the site's /api/hadith reply as is).
 * Filled by [OfflineContent] in the background, and by every kitab the user opens online.
 */
object HadithOffline {
    @Volatile
    private var root: File? = null

    fun init(context: Context) {
        root = File(context.applicationContext.filesDir, "hadith")
    }

    private fun file(book: String, section: Int) = root?.let { File(it, "$book/$section.json.gz") }

    fun has(book: String, section: Int) = file(book, section)?.isFile == true

    fun read(book: String, section: Int): String? = file(book, section)?.takeIf { it.isFile }?.let { f ->
        runCatching { GZIPInputStream(f.inputStream()).bufferedReader().use { it.readText() } }.getOrNull()
    }

    fun write(book: String, section: Int, json: String) {
        val f = file(book, section) ?: return
        runCatching {
            f.parentFile?.mkdirs()
            val tmp = File(f.path + ".tmp")
            GZIPOutputStream(tmp.outputStream()).bufferedWriter().use { it.write(json) }
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        }
    }

    /** Number of saved kitabs of [book]. */
    fun count(book: String) = root?.let { File(it, book).list()?.count { n -> n.endsWith(".json.gz") } } ?: 0

    fun bytes(): Long = root?.walkTopDown()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
}

/**
 * After install, once on Wi-Fi, fetches what the app should have offline beyond the bundled Quran:
 * every Bangla translation, the Kutub al-Sittah (Bukhari first, then Muslim, then the other four) and the other
 * two Bangla tafsirs (through the Quran download queue). Each finished piece is kept; an interrupted run carries on
 * where it stopped the next time.
 */
object OfflineContent {
    /** Order matters: if space or time runs out, Bukhari is there first, then Muslim. */
    val HADITH_BOOKS = listOf("bukhari", "muslim", "abudawud", "tirmidhi", "nasai", "ibnmajah")
    private const val WORK = "offline-content"
    private const val VERSION = 1

    fun startOnce(context: Context) {
        val prefs = context.getSharedPreferences("offline_content", Context.MODE_PRIVATE)
        if (prefs.getInt("queued", 0) >= VERSION) return
        prefs.edit().putInt("queued", VERSION).apply()
        start(context)
        // The other Bangla tafsirs (Ibn Kathir, Ahsanul Bayan) — tafsir 166 is in the APK.
        for (id in listOf(165, 164)) {
            QuranDownloads.start(context, QuranDownloads.TAFSIR, id.toString(), 1..114, wifiOnly = true)
        }
    }

    /** (Re)starts the background download; already saved pieces are skipped. */
    fun start(context: Context, wifiOnly: Boolean = true, replace: Boolean = false) {
        val request = OneTimeWorkRequestBuilder<OfflineContentWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK, if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request)
    }

    /** "label|done|total" while running, null otherwise. */
    fun progress(context: Context): Flow<Triple<String, Int, Int>?> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(WORK).map { infos ->
            val running = infos.firstOrNull { it.state == WorkInfo.State.RUNNING } ?: return@map null
            val d = running.progress
            Triple(d.getString("label") ?: "", d.getInt("done", 0), d.getInt("total", 0))
        }

    fun isWaiting(context: Context): Flow<Boolean> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(WORK).map { infos -> infos.any { it.state == WorkInfo.State.ENQUEUED } }
}

class OfflineContentWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val app = applicationContext as MuhasabahApplication
        var failures = 0

        // 1. Translations (small).
        val translations = QuranTranslations.all.filter { it.url != null && !QuranTranslations.isOnPhone(app, it.id) }
        translations.forEachIndexed { i, t ->
            if (isStopped) return@withContext Result.retry()
            setProgress(workDataOf("label" to "অনুবাদ: ${t.name}", "done" to i, "total" to translations.size))
            if (runCatching { QuranTranslations.download(app, app.http, t.id) }.isFailure) failures++
        }

        // 2. Hadith, book by book.
        for (book in OfflineContent.HADITH_BOOKS) {
            val sections = runCatching { app.catalog.hadithSections(book) }.getOrDefault(emptyList()).map { it.number }
            val name = runCatching { app.catalog.hadithBooks().books.firstOrNull { it.id == book }?.nameBn }.getOrNull() ?: book
            sections.forEachIndexed { i, n ->
                if (isStopped) return@withContext Result.retry()
                if (HadithOffline.has(book, n)) return@forEachIndexed
                setProgress(workDataOf("label" to name, "done" to i, "total" to sections.size))
                val ok = runCatching {
                    val body = app.http.newCall(Request.Builder().url("$SITE/api/hadith/$book/$n").build()).execute().use { r ->
                        check(r.isSuccessful) { "HTTP ${r.code}" }
                        r.body.string()
                    }
                    AppJson.decodeFromString(HadithPayload.serializer(), body) // only keep what parses
                    HadithOffline.write(book, n, body)
                }.isSuccess
                if (!ok) failures++
            }
        }
        if (failures > 0 && runAttemptCount < 5) Result.retry() else Result.success()
    }
}
