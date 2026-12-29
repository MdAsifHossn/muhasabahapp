package com.muhasabah.app.ui.quran

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.Surah
import com.muhasabah.app.data.quran.QuranAudioCache
import com.muhasabah.app.data.quran.QuranBundle
import com.muhasabah.app.data.quran.QuranDownloadProgress
import com.muhasabah.app.data.quran.QuranDownloads
import com.muhasabah.app.data.quran.QuranJobState
import com.muhasabah.app.data.quran.QuranTafsirStore
import com.muhasabah.app.data.quran.ReciterAudioStats
import com.muhasabah.app.data.site.QURAN_TOTAL_AYAHS
import com.muhasabah.app.data.site.QuranReciters
import com.muhasabah.app.data.site.QuranTafsirOptions
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ── What is on the phone ─────────────────────────────────────────────────

private class OfflineStats(
    val audio: Map<String, ReciterAudioStats>,
    val tafsirSurahs: Map<Int, Set<Int>>,
    val tafsirBytes: Map<Int, Long>,
    val fontBytes: Long,
    val free: Long,
) {
    val totalBytes: Long get() = audio.values.sumOf { it.bytes } + tafsirBytes.values.sum() + fontBytes
}

private fun computeStats(context: Context): OfflineStats = OfflineStats(
    audio = QuranAudioCache.stats(context),
    tafsirSurahs = QuranTafsirOptions.associate { it.id to QuranTafsirStore.completeSurahs(context, it.id) },
    tafsirBytes = QuranTafsirOptions.associate { it.id to QuranTafsirStore.bytes(context, it.id) },
    fontBytes = QuranFonts.indopakFile(context).takeIf { it.exists() }?.length() ?: 0L,
    free = context.filesDir.usableSpace,
)

/** Recomputed whenever downloads add/remove files (throttled while a job runs). */
@Composable
private fun rememberOfflineStats(): OfflineStats? {
    val context = LocalContext.current
    val changes by QuranDownloads.changes.collectAsState()
    var stats by remember { mutableStateOf<OfflineStats?>(null) }
    LaunchedEffect(changes) {
        if (stats != null) delay(400)
        stats = withContext(Dispatchers.IO) { computeStats(context) }
    }
    return stats
}

@Composable
private fun jobState(kind: String, res: String): QuranJobState {
    val context = LocalContext.current
    val flow = remember(kind, res) { QuranDownloads.state(context, kind, res) }
    return flow.collectAsState(QuranJobState.Idle).value
}

internal fun sizeLabel(bytes: Long): String = when {
    bytes >= 1L shl 30 -> bn(String.format(Locale.ROOT, "%.1f", bytes / (1L shl 30).toDouble())) + " GB"
    bytes >= 1L shl 20 -> bn(String.format(Locale.ROOT, "%.1f", bytes / (1L shl 20).toDouble())) + " MB"
    bytes > 0 -> bn(((bytes + 1023) / 1024).toString()) + " KB"
    else -> bn(0) + " MB"
}

private fun completeAudioSurahs(context: Context, stats: ReciterAudioStats?): Set<Int> {
    if (stats == null || stats.ayahs.isEmpty()) return emptySet()
    val meta = QuranBundle.meta(context)
    return (1..114).filter { s -> meta.range(s).all { it in stats.ayahs } }.toSet()
}

// ── Downloads home ───────────────────────────────────────────────────────

/**
 * ডাউনলোড ও অফলাইন — one place for everything the Quran keeps on the phone: the bundled text,
 * the IndoPak font, recitation per reciter and tafsir per book (also the website's /dashboard/offline).
 */
@Composable
fun QuranDownloadsScreen() {
    val navigator = nav()
    val application = app()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stats = rememberOfflineStats()
    val progress by QuranDownloads.progress.collectAsState()
    var confirmAll by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { QuranDownloads.removeLegacyText(context) }
    }

    Scaffold(topBar = { AppTopBar("ডাউনলোড ও অফলাইন", "নেট ছাড়া কুরআন, তিলাওয়াত ও তাফসীর", onBack = { navigator.back() }) }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Heading("কুরআনের লেখা") }
            item {
                SectionCard {
                    Column {
                        StatusLine(Icons.Rounded.CheckCircle, "সংযুক্ত (অফলাইনে আছে)", highlight = true)
                        Text(
                            "১১৪ সূরা, ${bn(QURAN_TOTAL_AYAHS)} আয়াত — আরবি (ইন্দো-পাক ও উসমানী) ও বাংলা অনুবাদ অ্যাপের সাথেই আছে। পড়তে ইন্টারনেট লাগে না।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("ইন্দো-পাক (নাস্তালিক) ফন্ট", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    when {
                                        QuranFonts.indopak != null -> "ফোনে আছে" + (stats?.fontBytes?.takeIf { it > 0 }?.let { " • ${sizeLabel(it)}" } ?: "")
                                        QuranFonts.downloading -> "নামানো হচ্ছে…"
                                        else -> "একবার নামাতে হয় (প্রায় ৩৩০ KB)। ততক্ষণ নাসখ ফন্টে দেখাবে।"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            when {
                                QuranFonts.indopak != null -> Icon(Icons.Rounded.CheckCircle, contentDescription = "ফোনে আছে", tint = MaterialTheme.colorScheme.primary)
                                QuranFonts.downloading -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                                else -> OutlinedButton(onClick = {
                                    scope.launch {
                                        QuranFonts.ensure(application, application.http)
                                        QuranDownloads.notifyChanged()
                                    }
                                }) { Text("নামান") }
                            }
                        }
                    }
                }
            }

            item { Heading("তিলাওয়াত (অডিও)", "একবার শোনা আয়াত ফোনে থেকে যায়। পুরো সূরা বা পুরো কুরআন নামিয়ে রাখলে নেট ছাড়াই শুনতে পারবেন।") }
            items(QuranReciters, key = { it.id }) { reciter ->
                val audio = stats?.audio?.get(reciter.id)
                val complete = remember(audio) { completeAudioSurahs(context, audio) }
                JobCard(
                    kind = QuranDownloads.AUDIO,
                    res = reciter.id,
                    title = reciter.name,
                    summary = if (stats == null) "হিসাব হচ্ছে…" else "${bn(complete.size)}/১১৪ সূরা সম্পূর্ণ • ${bn(audio?.ayahs?.size ?: 0)} আয়াত • ${sizeLabel(audio?.bytes ?: 0)}",
                    bundled = false,
                    allDone = complete.size == 114,
                    hasFiles = (audio?.bytes ?: 0) > 0,
                    progress = progress[QuranDownloads.key(QuranDownloads.AUDIO, reciter.id)],
                    allLabel = "পুরো কুরআন",
                    onAll = { confirmAll = reciter.id },
                    onSurahs = { navigator.open(QuranRoutes.downloadSurahs(QuranDownloads.AUDIO, reciter.id)) },
                    onDelete = { confirmDelete = QuranDownloads.AUDIO to reciter.id },
                )
            }

            item { Heading("তাফসীর", "যে আয়াতের তাফসীর একবার দেখেছেন তা ফোনে থেকে যায়। পুরো তাফসীর গ্রন্থ নামিয়ে রাখলে সব আয়াতের তাফসীর নেট ছাড়াই পড়া যাবে।") }
            items(QuranTafsirOptions, key = { it.id }) { option ->
                val bundled = QuranTafsirStore.isBundled(option.id)
                val surahs = stats?.tafsirSurahs?.get(option.id).orEmpty()
                val bytes = stats?.tafsirBytes?.get(option.id) ?: 0L
                JobCard(
                    kind = QuranDownloads.TAFSIR,
                    res = option.id.toString(),
                    title = option.fullName,
                    summary = when {
                        bundled -> "সংযুক্ত (অফলাইনে আছে) — অ্যাপের সাথেই আছে"
                        stats == null -> "হিসাব হচ্ছে…"
                        else -> "${bn(surahs.size)}/১১৪ সূরা • ${sizeLabel(bytes)}"
                    },
                    bundled = bundled,
                    allDone = surahs.size == 114,
                    hasFiles = bytes > 0,
                    progress = progress[QuranDownloads.key(QuranDownloads.TAFSIR, option.id.toString())],
                    allLabel = "পুরো তাফসীর",
                    onAll = { QuranDownloads.start(context, QuranDownloads.TAFSIR, option.id.toString(), 1..114) },
                    onSurahs = { navigator.open(QuranRoutes.downloadSurahs(QuranDownloads.TAFSIR, option.id.toString())) },
                    onDelete = { confirmDelete = QuranDownloads.TAFSIR to option.id.toString() },
                )
            }

            item { Heading("অনুবাদ ও হাদীস", "Wi-Fi পেলে অ্যাপ নিজেই সব বাংলা অনুবাদ ও কুতুবে সিত্তাহ (প্রথমে বুখারী, তারপর মুসলিম…) নামিয়ে রাখে।") }
            item { OfflineExtrasCard() }

            item {
                Text(
                    if (stats == null) "" else "মোট ব্যবহার: ${sizeLabel(stats.totalBytes)} • ফোনে খালি: ${sizeLabel(stats.free)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp, bottom = 16.dp),
                )
            }
        }
    }

    confirmAll?.let { reciter ->
        val name = QuranReciters.firstOrNull { it.id == reciter }?.name.orEmpty()
        AlertDialog(
            onDismissRequest = { confirmAll = null },
            title = { Text("পুরো কুরআনের তিলাওয়াত") },
            text = {
                Text(
                    "$name — ${bn(QURAN_TOTAL_AYAHS)} আয়াতের অডিও নামানো হবে। ক্বারীভেদে প্রায় ৫০০ MB থেকে ১ GB-এর বেশি ডেটা ও জায়গা লাগতে পারে, তাই Wi-Fi ব্যবহার করা ভালো।" +
                        (stats?.let { "\n\nফোনে খালি আছে: ${sizeLabel(it.free)}" } ?: "") +
                        "\n\nযেকোনো সময় থামিয়ে পরে আবার চালু করতে পারবেন; যা নামানো হয়েছে তা থেকে যাবে।",
                )
            },
            confirmButton = {
                Button(onClick = {
                    QuranDownloads.start(context, QuranDownloads.AUDIO, reciter, 1..114)
                    confirmAll = null
                }) { Text("শুরু করুন") }
            },
            dismissButton = { TextButton(onClick = { confirmAll = null }) { Text("বাতিল") } },
        )
    }

    confirmDelete?.let { (kind, res) ->
        val name = if (kind == QuranDownloads.AUDIO) QuranReciters.firstOrNull { it.id == res }?.name.orEmpty() else QuranTafsirStore.name(res.toInt())
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("মুছে ফেলবেন?") },
            text = { Text("$name — ফোনে রাখা সব ${if (kind == QuranDownloads.AUDIO) "তিলাওয়াত" else "তাফসীর"} মুছে যাবে। পরে আবার নামাতে পারবেন।") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = null
                    QuranDownloads.cancel(context, kind, res)
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            if (kind == QuranDownloads.AUDIO) QuranAudioCache.delete(context, res) else QuranTafsirStore.delete(context, res.toInt())
                        }
                        QuranDownloads.notifyChanged()
                    }
                }) { Text("মুছুন", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("বাতিল") } },
        )
    }
}

/** Translations + Kutub al-Sittah kept on the phone by OfflineContent. */
@Composable
private fun OfflineExtrasCard() {
    val application = app()
    val context = androidx.compose.ui.platform.LocalContext.current
    val running by remember { com.muhasabah.app.data.OfflineContent.progress(context) }.collectAsState(null)
    val waiting by remember { com.muhasabah.app.data.OfflineContent.isWaiting(context) }.collectAsState(false)
    val rows by androidx.compose.runtime.produceState(emptyList<Triple<String, Int, Int>>(), running) {
        value = withContext(Dispatchers.IO) {
            val books = runCatching { application.catalog.hadithBooks().books }.getOrDefault(emptyList())
            val tr = com.muhasabah.app.data.quran.QuranTranslations.all
            listOf(Triple("বাংলা অনুবাদ", tr.count { com.muhasabah.app.data.quran.QuranTranslations.isOnPhone(context, it.id) }, tr.size)) +
                com.muhasabah.app.data.OfflineContent.HADITH_BOOKS.map { id ->
                    Triple(
                        books.firstOrNull { it.id == id }?.nameBn ?: id,
                        com.muhasabah.app.data.HadithOffline.count(id),
                        runCatching { application.catalog.hadithSections(id).size }.getOrDefault(0),
                    )
                }
        }
    }
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { (name, done, total) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    if (total > 0 && done >= total) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "ফোনে আছে", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    } else {
                        Text("${bn(done)}/${bn(total)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            when {
                running != null -> {
                    val (label, done, total) = running!!
                    Text("নামানো হচ্ছে: $label (${bn(done)}/${bn(total)})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    androidx.compose.material3.LinearProgressIndicator(progress = { if (total > 0) done.toFloat() / total else 0f }, modifier = Modifier.fillMaxWidth())
                }
                waiting -> Text("Wi-Fi পেলে নামানো শুরু হবে।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { com.muhasabah.app.data.OfflineContent.start(context, wifiOnly = true, replace = true) }) { Text("Wi-Fi-তে নামান") }
                TextButton(onClick = { com.muhasabah.app.data.OfflineContent.start(context, wifiOnly = false, replace = true) }) { Text("মোবাইল ডেটাতেও") }
            }
        }
    }
}

@Composable
private fun Heading(title: String, note: String? = null) {
    Column(Modifier.padding(top = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun StatusLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, highlight: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
    }
}

/** Progress line of a running job. */
@Composable
private fun JobProgress(state: QuranJobState, progress: QuranDownloadProgress?, kind: String) {
    Column(Modifier.padding(top = 10.dp)) {
        if (state == QuranJobState.Running && progress != null && progress.totalSurahs > 0) {
            LinearProgressIndicator(progress = { progress.fraction }, modifier = Modifier.fillMaxWidth())
            val detail = if (kind == QuranDownloads.AUDIO && progress.itemTotal > 0) " (${bn(progress.itemDone)}/${bn(progress.itemTotal)} আয়াত)" else ""
            Text(
                "সূরা ${bn(progress.surah)} নামানো হচ্ছে$detail • ${bn(progress.doneSurahs)}/${bn(progress.totalSurahs)} সূরা",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(
                if (state == QuranJobState.Waiting) "ইন্টারনেট সংযোগের অপেক্ষায়…" else "শুরু হচ্ছে…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun JobCard(
    kind: String,
    res: String,
    title: String,
    summary: String,
    bundled: Boolean,
    allDone: Boolean,
    hasFiles: Boolean,
    progress: QuranDownloadProgress?,
    allLabel: String,
    onAll: () -> Unit,
    onSurahs: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val state = jobState(kind, res)
    val changes by QuranDownloads.changes.collectAsState()
    val queued = remember(state, changes) { QuranDownloads.queue(context, QuranDownloads.key(kind, res)).size }
    SectionCard(onClick = if (bundled) null else onSurahs) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (bundled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (bundled) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = "অফলাইনে আছে", tint = MaterialTheme.colorScheme.primary)
                } else {
                    if (hasFiles) IconButton(onClick = onDelete) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "মুছুন", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "সূরা অনুযায়ী", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (bundled) return@Column
            when (state) {
                QuranJobState.Running, QuranJobState.Waiting -> {
                    JobProgress(state, progress, kind)
                    OutlinedButton(onClick = { QuranDownloads.pause(context, kind, res) }, modifier = Modifier.padding(top = 8.dp)) {
                        Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("থামান")
                    }
                }
                QuranJobState.Paused, QuranJobState.Failed -> {
                    Text(
                        if (state == QuranJobState.Failed) "কিছু ফাইল নামানো যায়নি — বাকি ${bn(queued)} সূরা" else "থেমে আছে — বাকি ${bn(queued)} সূরা",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state == QuranJobState.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { QuranDownloads.resume(context, kind, res) }) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("চালিয়ে যান")
                        }
                        TextButton(onClick = { QuranDownloads.cancel(context, kind, res) }) { Text("বাতিল") }
                    }
                }
                QuranJobState.Idle -> if (!allDone) {
                    OutlinedButton(onClick = onAll, modifier = Modifier.padding(top = 8.dp)) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(allLabel)
                    }
                }
            }
        }
    }
}

// ── Per surah ────────────────────────────────────────────────────────────

/** One reciter's recitation ([kind] audio) or one tafsir book ([kind] tafsir), surah by surah. */
@Composable
fun QuranDownloadSurahsScreen(kind: String, res: String) {
    val navigator = nav()
    val application = app()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val surahs = rememberLoader(Unit) { application.catalog.surahs() }.value.orEmpty()
    val stats = rememberOfflineStats()
    val progress by QuranDownloads.progress.collectAsState()
    val changes by QuranDownloads.changes.collectAsState()
    val state = jobState(kind, res)
    val key = QuranDownloads.key(kind, res)
    val queue = remember(state, changes) { QuranDownloads.queue(context, key) }
    val running = progress[key]
    val audio = kind == QuranDownloads.AUDIO
    val title = if (audio) QuranReciters.firstOrNull { it.id == res }?.name ?: res else QuranTafsirStore.name(res.toIntOrNull() ?: 0)
    val meta = remember { QuranBundle.meta(context) }
    val reciterStats = stats?.audio?.get(res)
    val tafsirDone = stats?.tafsirSurahs?.get(res.toIntOrNull() ?: 0).orEmpty()
    val viewedTafsir = remember(changes) { if (audio) emptySet() else viewedTafsirSurahs(context, res.toIntOrNull() ?: 0) }

    fun delete(surah: Int) {
        QuranDownloads.dequeue(context, kind, res, surah)
        scope.launch {
            withContext(Dispatchers.IO) {
                if (audio) QuranAudioCache.delete(context, res, meta.range(surah)) else QuranTafsirStore.delete(context, res.toInt(), surah)
            }
            QuranDownloads.notifyChanged()
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(title, if (audio) "তিলাওয়াত • সূরা অনুযায়ী" else "তাফসীর • সূরা অনুযায়ী", onBack = { navigator.back() }) {
                if (state == QuranJobState.Running || state == QuranJobState.Waiting) {
                    IconButton(onClick = { QuranDownloads.pause(context, kind, res) }) { Icon(Icons.Rounded.Pause, contentDescription = "থামান") }
                } else if (queue.isNotEmpty()) {
                    IconButton(onClick = { QuranDownloads.resume(context, kind, res) }) { Icon(Icons.Rounded.PlayArrow, contentDescription = "চালিয়ে যান") }
                }
            }
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (state == QuranJobState.Running || state == QuranJobState.Waiting) {
                item { Column(Modifier.padding(horizontal = 16.dp)) { JobProgress(state, running, kind) } }
            }
            items(114, key = { it }) { i ->
                val n = i + 1
                val surah: Surah? = surahs.getOrNull(i)
                val total = meta.ayahCount(n)
                val have = if (audio) reciterStats?.ayahs?.let { set -> meta.range(n).count { it in set } } ?: 0 else if (n in tafsirDone) total else 0
                val complete = have >= total && total > 0
                val partialTafsir = !audio && !complete && n in viewedTafsir
                val current = running?.surah == n && state == QuranJobState.Running
                val status = when {
                    current && audio && running.itemTotal > 0 -> "নামানো হচ্ছে… ${bn(running.itemDone)}/${bn(running.itemTotal)}"
                    current -> "নামানো হচ্ছে…"
                    complete -> "ফোনে আছে"
                    n in queue -> "সারিতে আছে"
                    audio && have > 0 -> "${bn(have)}/${bn(total)} আয়াত ফোনে আছে"
                    partialTafsir -> "কিছু আয়াত দেখা হয়েছে (ফোনে আছে)"
                    else -> "${bn(total)} আয়াত"
                }
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    NumberBadge(n)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(surah?.shortBangla() ?: "সূরা ${bn(n)}", style = MaterialTheme.typography.titleSmall)
                        Text(status, style = MaterialTheme.typography.bodySmall, color = if (complete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    when {
                        current -> CircularProgressIndicator(Modifier.padding(12.dp).size(22.dp), strokeWidth = 2.dp)
                        n in queue -> Icon(Icons.Rounded.HourglassTop, contentDescription = "সারিতে আছে", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(12.dp))
                        !complete -> IconButton(onClick = { QuranDownloads.start(context, kind, res, listOf(n)) }) { Icon(Icons.Rounded.Download, contentDescription = "নামান") }
                        else -> Icon(Icons.Rounded.CheckCircle, contentDescription = "ফোনে আছে", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(12.dp))
                    }
                    if (!current && (have > 0 || partialTafsir)) {
                        IconButton(onClick = { delete(n) }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "মুছুন", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
}

private fun viewedTafsirSurahs(context: Context, id: Int): Set<Int> =
    QuranTafsirStore.dir(context, id).listFiles()?.mapNotNull { f -> if (f.name.endsWith(".v.json")) f.name.removeSuffix(".v.json").toIntOrNull() else null }?.toSet().orEmpty()
