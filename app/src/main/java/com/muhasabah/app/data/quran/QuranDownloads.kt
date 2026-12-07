package com.muhasabah.app.data.quran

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
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Live progress of a running download job (in this process). */
data class QuranDownloadProgress(
    val doneSurahs: Int = 0,
    val totalSurahs: Int = 0,
    val surah: Int = 0,
    val itemDone: Int = 0,
    val itemTotal: Int = 0,
) {
    val fraction: Float get() =
        if (totalSurahs <= 0) 0f
        else ((doneSurahs + if (itemTotal > 0) itemDone.toFloat() / itemTotal else 0f) / totalSurahs).coerceIn(0f, 1f)
}

/** WorkManager state of a job: nothing queued, waiting (e.g. for internet), running, paused, failed. */
enum class QuranJobState { Idle, Waiting, Running, Paused, Failed }

/**
 * Explicit offline downloads of recitation (per reciter) and tafsir (per book), per surah or the
 * whole Quran. The surahs still to fetch are a persistent queue (SharedPreferences), worked off by
 * [QuranDownloadWorker] through WorkManager — so a job survives the app closing, waits for internet,
 * resumes after pause, and skips everything already on the phone.
 */
object QuranDownloads {
    const val AUDIO = "audio"
    const val TAFSIR = "tafsir"

    fun key(kind: String, res: String) = "$kind:$res"
    private fun workName(key: String) = "quran-dl-$key"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("quran_downloads", Context.MODE_PRIVATE)

    private val _progress = MutableStateFlow<Map<String, QuranDownloadProgress>>(emptyMap())
    val progress: StateFlow<Map<String, QuranDownloadProgress>> = _progress.asStateFlow()

    /** Bumped whenever files are added or removed, so screens recompute what is on the phone. */
    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes.asStateFlow()

    fun notifyChanged() = _changes.update { it + 1 }

    @Synchronized
    fun queue(context: Context, key: String): Set<Int> =
        prefs(context).getString(key, null)?.split(',')?.mapNotNull { it.toIntOrNull() }?.toSet().orEmpty()

    @Synchronized
    private fun setQueue(context: Context, key: String, surahs: Set<Int>) {
        prefs(context).edit().apply { if (surahs.isEmpty()) remove(key) else putString(key, surahs.sorted().joinToString(",")) }.apply()
    }

    @Synchronized
    internal fun markDone(context: Context, key: String, surah: Int) = setQueue(context, key, queue(context, key) - surah)

    /** Adds [surahs] to the job's queue and (re)starts it. */
    fun start(context: Context, kind: String, res: String, surahs: Iterable<Int>, wifiOnly: Boolean = false) {
        val key = key(kind, res)
        synchronized(this) { setQueue(context, key, queue(context, key) + surahs.filter { it in 1..114 }) }
        resume(context, kind, res, wifiOnly)
    }

    /** Starts working off the queue again (after pause / failure). [wifiOnly] waits for an unmetered network. */
    fun resume(context: Context, kind: String, res: String, wifiOnly: Boolean = false) {
        val key = key(kind, res)
        if (queue(context, key).isEmpty()) return
        val request = OneTimeWorkRequestBuilder<QuranDownloadWorker>()
            .setInputData(workDataOf("key" to key))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED).build())
            .addTag("quran-download")
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(workName(key), ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    /** The default recitation (Mishary Rashid Alafasy) for the whole Quran is downloaded once after install, on Wi-Fi only. */
    const val DEFAULT_RECITER = "ar.alafasy"

    fun startDefaultAudioOnce(context: Context) {
        val p = prefs(context)
        if (p.getBoolean("defaultAudioQueued", false)) return
        p.edit().putBoolean("defaultAudioQueued", true).apply()
        val key = key(AUDIO, DEFAULT_RECITER)
        synchronized(this) { setQueue(context, key, queue(context, key) + (1..114)) }
        resume(context, AUDIO, DEFAULT_RECITER, wifiOnly = true)
    }

    /** Stops the job; the remaining queue is kept (resume continues where it stopped). */
    fun pause(context: Context, kind: String, res: String) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(key(kind, res)))
        _progress.update { it - key(kind, res) }
    }

    /** Stops the job and forgets its queue. */
    fun cancel(context: Context, kind: String, res: String) {
        setQueue(context, key(kind, res), emptySet())
        pause(context, kind, res)
    }

    /** Removes one surah from the queue (when deleting it). */
    fun dequeue(context: Context, kind: String, res: String, surah: Int) = markDone(context, key(kind, res), surah)

    fun state(context: Context, kind: String, res: String): Flow<QuranJobState> {
        val key = key(kind, res)
        return WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(workName(key)).map { infos ->
            val queued = queue(context, key).isNotEmpty()
            when {
                infos.any { it.state == WorkInfo.State.RUNNING } -> QuranJobState.Running
                infos.any { !it.state.isFinished } -> QuranJobState.Waiting
                !queued -> QuranJobState.Idle
                infos.any { it.state == WorkInfo.State.FAILED } -> QuranJobState.Failed
                else -> QuranJobState.Paused
            }
        }
    }

    internal fun report(key: String, value: QuranDownloadProgress?) =
        _progress.update { if (value == null) it - key else it + (key to value) }

    /** Files of the old "নেট ছাড়া কুরআন" page (filesDir/quran/{n}.json) — text is bundled now. */
    fun removeLegacyText(context: Context) {
        val dir = File(context.applicationContext.filesDir, "quran")
        dir.listFiles()?.filter { Regex("\\d+\\.json").matches(it.name) }?.forEach { it.delete() }
        if (dir.isDirectory && dir.list().isNullOrEmpty()) dir.delete()
    }
}

/** Works off one download queue (input "key" = "audio:<reciter>" or "tafsir:<id>"). */
class QuranDownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val key = inputData.getString("key") ?: return@withContext Result.failure()
        val kind = key.substringBefore(':')
        val res = key.substringAfter(':')
        val app = applicationContext as MuhasabahApplication
        val failed = mutableSetOf<Int>()
        var done = 0
        try {
            while (isActive && !isStopped) {
                val pending = QuranDownloads.queue(app, key) - failed
                val surah = pending.minOrNull() ?: break
                val total = done + pending.size + failed.size
                QuranDownloads.report(key, QuranDownloadProgress(done, total, surah))
                val ok = when (kind) {
                    QuranDownloads.AUDIO -> downloadAudio(app, key, res, surah, done, total)
                    QuranDownloads.TAFSIR -> runCatching { QuranTafsirStore.downloadSurah(app, app.http, res.toInt(), surah) }.isSuccess
                    else -> false
                }
                if (isStopped) break
                if (ok) {
                    QuranDownloads.markDone(app, key, surah)
                    done++
                } else {
                    failed += surah
                }
                QuranDownloads.notifyChanged()
            }
        } finally {
            QuranDownloads.report(key, null)
            QuranDownloads.notifyChanged()
        }
        when {
            failed.isEmpty() -> Result.success()
            runAttemptCount < 4 -> Result.retry()
            else -> Result.failure()
        }
    }

    /** All ayahs of a surah, 4 at a time; true when every one is on the phone. */
    private suspend fun downloadAudio(context: Context, key: String, reciter: String, surah: Int, done: Int, total: Int): Boolean {
        val meta = QuranBundle.meta(context)
        val numbers = meta.range(surah).toList()
        val gate = Semaphore(4)
        var finished = 0
        val results = coroutineScope {
            numbers.map { n ->
                async(Dispatchers.IO) {
                    gate.withPermit {
                        if (isStopped) return@withPermit false
                        val ok = runCatching { QuranAudioCache.download(context, QuranBundle.audioUrl(context, reciter, n)) }.isSuccess
                        synchronized(this@QuranDownloadWorker) { finished++ }
                        QuranDownloads.report(key, QuranDownloadProgress(done, total, surah, finished, numbers.size))
                        ok
                    }
                }
            }.awaitAll()
        }
        return results.all { it }
    }
}
