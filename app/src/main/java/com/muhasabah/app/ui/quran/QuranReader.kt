package com.muhasabah.app.ui.quran

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import com.muhasabah.app.ui.common.OwnText
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.muhasabah.app.data.ApiException
import com.muhasabah.app.data.Ayah
import com.muhasabah.app.data.QuranResponse
import com.muhasabah.app.data.Surah
import com.muhasabah.app.data.quran.QuranBundle
import kotlin.coroutines.cancellation.CancellationException
import com.muhasabah.app.data.site.QURAN_TOTAL_AYAHS
import com.muhasabah.app.data.site.QuranReadPrefs
import com.muhasabah.app.data.site.QuranReciters
import com.muhasabah.app.data.site.QuranStore
import com.muhasabah.app.data.site.quranArabicDigits
import com.muhasabah.app.data.site.quranHasBismillahHeader
import com.muhasabah.app.data.site.quranStripBismillah
import com.muhasabah.app.ui.common.ErrorView
import com.muhasabah.app.ui.common.Load
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.common.rememberToast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.android.awaitFrame

private const val BISMILLAH_INDOPAK = "بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحِیْمِ"
private const val BISMILLAH_UTHMANI = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ"
private const val SAVE_DEBOUNCE_MS = 1600L

/** Progress uploads outlive the screen (a save on leaving must still go out). */
private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** Surah reader (route "surah/{n}"). [onOpen] is kept for AppRoot; next/previous switch in place. */
@Composable
fun SurahReaderScreen(number: Int, onBack: () -> Unit, onOpen: (Int) -> Unit, initialAyah: Int = 0) {
    QuranReaderScreen(mode = "surah", id = number, initialSurah = number, initialAyah = initialAyah, onBack = onBack)
}

/**
 * The website's /quran?surah=N&ayah=A and /quran?juz=N&s=S&ayah=A reader: surah or para, four
 * view modes, themes, recitation, tafsir, bookmarks, jump-to-ayah and synced reading progress.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranReaderScreen(mode: String, id: Int, initialSurah: Int = 0, initialAyah: Int = 0, onBack: () -> Unit) {
    val application = app()
    val context = LocalContext.current
    val store = quranStore()
    val prefs = store.prefs
    val toast = rememberToast()
    val navigator = nav()
    val scope = rememberCoroutineScope()
    EnsureQuranFonts()

    val maxId = if (mode == "juz") 30 else 114
    var currentId by rememberSaveable { mutableIntStateOf(id.coerceIn(1, maxId)) }
    // Ayah to bring on screen once the text is laid out (surah to ayah).
    // Jump on open: to an ayah > 1, or (in a para) to the start of a surah other than the para's first.
    var anchor by remember {
        mutableStateOf(
            when {
                initialAyah > 1 -> (if (initialSurah > 0) initialSurah else if (mode == "surah") id else 0) to initialAyah
                mode == "juz" && initialSurah > 0 -> initialSurah to 1
                else -> null
            },
        )
    }

    val surahs = rememberLoader(Unit) { application.catalog.surahs() }.value.orEmpty()
    val reciter = prefs.validReciter
    val loader = rememberLoader(listOf(mode, currentId, reciter, prefs.script, prefs.translation)) {
        loadQuran(context, application, mode, currentId, reciter, prefs.script, prefs.translation)
    }

    val player = rememberAyahPlayer()
    player.onError = { toast("অডিও চালানো যায়নি — ইন্টারনেট সংযোগ দেখুন, অথবা ডাউনলোড পাতা থেকে তিলাওয়াত নামিয়ে রাখুন।") }
    LaunchedEffect(prefs.speed) { player.setSpeed(prefs.speed) }
    LaunchedEffect(prefs.repeat) { player.setRepeat(prefs.repeat) }

    val data = loader.value
    val ayahs = data?.ayahs.orEmpty()
    val servedScript = if (data?.script == "indopak") "indopak" else "uthmani"
    LaunchedEffect(ayahs) { if (ayahs.isNotEmpty()) player.setAyahs(ayahs) }

    val controller = remember(ayahs, prefs.view) { ReaderController(ayahs, prefs.view) }
    val listState = controller.listState

    // ── Reading position, read coverage, debounced sync ──
    val pending = remember { mutableSetOf<Int>() }
    val seen = remember(currentId) { mutableSetOf<Int>() }
    var top by remember(currentId) { mutableStateOf<Ayah?>(null) }
    var saveJob by remember { mutableStateOf<Job?>(null) }

    fun flush() {
        val t = top ?: return
        store.saveLastRead(mode, currentId, t.surahNumber, t.numberInSurah)
        if (store.loggedIn == false) return
        val sent = pending.toList()
        val juz = if (mode == "juz") currentId else null
        syncScope.launch {
            if (store.postProgress(application.http, mode, juz, t.surahNumber, t.numberInSurah, t.number, sent)) {
                synchronized(pending) { pending.removeAll(sent.toSet()) }
            }
        }
    }
    val flushNow by rememberUpdatedState(::flush)

    fun markSeen(ayah: Ayah) {
        if (ayah.number in 1..QURAN_TOTAL_AYAHS && seen.add(ayah.number)) synchronized(pending) { pending.add(ayah.number) }
    }

    LaunchedEffect(controller) {
        if (ayahs.isEmpty()) return@LaunchedEffect
        anchor?.let { (s, a) ->
            val index = ayahs.indexOfFirst { (s == 0 || it.surahNumber == s) && it.numberInSurah == a }
            if (index >= 0) controller.scrollTo(index, animate = false)
        }
        anchor = null
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }.collect {
            controller.visibleAyahs().forEach { i -> ayahs.getOrNull(i)?.let(::markSeen) }
            val t = controller.topAyahIndex()?.let { ayahs.getOrNull(it) }
            if (t != null && t.number != top?.number) {
                top = t
                saveJob?.cancel()
                saveJob = scope.launch {
                    delay(SAVE_DEBOUNCE_MS)
                    flush()
                }
            }
        }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) flushNow() }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            flushNow()
        }
    }

    // Keep the ayah being recited on screen.
    LaunchedEffect(player.playingIndex, controller) {
        val index = player.playingIndex
        if (index >= 0) {
            ayahs.getOrNull(index)?.let(::markSeen)
            controller.follow(index)
        }
    }

    // ── Sheets ──
    var settingsOpen by remember { mutableStateOf(false) }
    var jumpOpen by remember { mutableStateOf(false) }
    var actionIndex by remember { mutableStateOf<Int?>(null) }
    var tafsirIndex by remember { mutableStateOf<Int?>(null) }

    fun switchTo(newId: Int) {
        flush()
        saveJob?.cancel()
        player.stop()
        anchor = null
        currentId = newId
    }

    fun playAll() {
        when {
            player.isPlaying -> player.pause()
            player.playingIndex >= 0 -> player.resume()
            ayahs.isNotEmpty() -> player.playAt(controller.topAyahIndex() ?: 0)
        }
    }

    fun toggleBookmark(ayah: Ayah) {
        val added = store.toggleBookmark(ayah.surahNumber, ayah.numberInSurah)
        toast(if (added) "বুকমার্ক করা হয়েছে" else "বুকমার্ক সরানো হয়েছে")
    }

    val groups = remember(ayahs) {
        ayahs.groupBy { it.surahNumber }.map { (s, list) -> JumpGroup(s, list.first().numberInSurah, list.last().numberInSurah) }
    }
    val surahMeta = if (mode == "surah") surahs.getOrNull(currentId - 1) else null
    val title = surahMeta?.shortBangla() ?: if (mode == "surah") "সূরা ${bn(currentId)}" else "পারা ${bn(currentId)}"
    val subtitle = when {
        surahMeta != null -> "${com.muhasabah.app.ui.common.Lang.own(surahMeta.banglaMeaning)} • ${bn(surahMeta.numberOfAyahs)} আয়াত"
        groups.isNotEmpty() -> listOf(groups.first(), groups.last()).map { surahs.getOrNull(it.surah - 1)?.shortBangla() ?: bn(it.surah) }.distinct().joinToString(" – ")
        else -> "লোড হচ্ছে…"
    }

    ReaderThemed(prefs.theme) {
        val background = readerBackground(prefs.theme)
        Box(Modifier.fillMaxSize().background(background)) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    Column {
                        TopAppBar(
                            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "সূরার তালিকা") } },
                            title = {
                                Column(Modifier.clip(MaterialTheme.shapes.small).clickable(enabled = ayahs.isNotEmpty()) { jumpOpen = true }.padding(vertical = 2.dp)) {
                                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            },
                            actions = {
                                FilledIconButton(onClick = { playAll() }, enabled = ayahs.isNotEmpty()) {
                                    if (player.isPlaying && player.buffering) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    else Icon(if (player.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = if (player.isPlaying) "তিলাওয়াত থামান" else "তিলাওয়াত শুনুন")
                                }
                                IconButton(onClick = { jumpOpen = true }, enabled = ayahs.isNotEmpty()) { Icon(Icons.Rounded.Tag, contentDescription = "আয়াতে যান") }
                                IconButton(onClick = { settingsOpen = true }) { Icon(Icons.Rounded.Tune, contentDescription = "পড়ার সেটিংস") }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.94f)),
                        )
                        val progress by remember(controller) { derivedStateOf { controller.scrollFraction() } }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(2.dp),
                            trackColor = Color.Transparent,
                            drawStopIndicator = {},
                            gapSize = 0.dp,
                        )
                    }
                },
                bottomBar = {
                    AnimatedVisibility(player.playingIndex >= 0, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
                        val playing = ayahs.getOrNull(player.playingIndex)
                        if (playing != null) MiniPlayer(playing, surahs, player, prefs, onChange = { p -> store.updatePrefs { p } })
                    }
                },
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                    when (val s = loader.state) {
                        is Load.Loading -> ReaderSkeleton()
                        is Load.Failed -> ErrorView(
                            if (s.offline) s.message else "আয়াত লোড করা যায়নি। ইন্টারনেট সংযোগ দেখে আবার চেষ্টা করুন। সেভ করা সূরা অফলাইনেও পড়া যায়।",
                            s.offline,
                            loader.retry,
                        )
                        is Load.Ready -> ReaderList(
                            controller = controller,
                            surahs = surahs,
                            prefs = prefs,
                            script = servedScript,
                            store = store,
                            player = player,
                            mode = mode,
                            id = currentId,
                            maxId = maxId,
                            onSwitch = ::switchTo,
                            onAction = { actionIndex = it },
                            onTafsir = { tafsirIndex = it },
                            onBookmark = { toggleBookmark(ayahs[it]) },
                        )
                    }
                }
            }
        }

        // Settings changes that re-lay the text keep the reader at the same ayah.
        if (settingsOpen) {
            QuranSettingsSheet(prefs, onChange = { next ->
                if (next.view != prefs.view || next.script != prefs.script || next.validReciter != prefs.validReciter || next.translation != prefs.translation) {
                    controller.topAyahIndex()?.let { ayahs.getOrNull(it) }?.let { anchor = it.surahNumber to it.numberInSurah }
                }
                store.updatePrefs { next }
            }, onDismiss = { settingsOpen = false })
        }
        if (jumpOpen) {
            JumpSheet(groups, surahs, onGo = { s, a ->
                jumpOpen = false
                val index = ayahs.indexOfFirst { it.surahNumber == s && it.numberInSurah == a }
                if (index >= 0) scope.launch { controller.scrollTo(index, animate = false) }
            }, onPickOther = {
                jumpOpen = false
                navigator.tab("quran")
            }, onDismiss = { jumpOpen = false })
        }
        actionIndex?.let { i ->
            val ayah = ayahs.getOrNull(i)
            if (ayah != null) {
                AyahActionsSheet(
                    ayah = ayah,
                    surahs = surahs,
                    prefs = prefs.copy(script = servedScript),
                    playing = player.playingIndex == i && player.isPlaying,
                    bookmarked = store.isBookmarked(ayah.surahNumber, ayah.numberInSurah),
                    onTafsir = { actionIndex = null; tafsirIndex = i },
                    onPlay = { actionIndex = null; player.toggle(i) },
                    onBookmark = { toggleBookmark(ayah) },
                    onMarkHere = {
                        actionIndex = null
                        top = ayah
                        markSeen(ayah)
                        flush()
                        toast("${citation(ayah, surahs)} — এখানে থামা হিসেবে সংরক্ষিত")
                    },
                    onDismiss = { actionIndex = null },
                )
            }
        }
        tafsirIndex?.let { i ->
            TafsirSheet(ayahs, i, surahs, prefs.copy(script = servedScript), onDismiss = { tafsirIndex = null })
        }
    }
}

/**
 * Text comes from the Quran bundled in the APK (works offline, any reciter/script); the site API is
 * only a fallback should the bundle ever fail to load.
 */
private suspend fun loadQuran(context: android.content.Context, application: com.muhasabah.app.MuhasabahApplication, mode: String, id: Int, reciter: String, script: String, translation: String): QuranResponse {
    val api = application.api
    var translator = com.muhasabah.app.data.quran.QuranTranslations.credit(com.muhasabah.app.data.quran.QuranTranslations.DEFAULT)
    val response = try {
        // The chosen Bangla translation (downloaded once if needed; the bundled one otherwise).
        val texts = com.muhasabah.app.data.quran.QuranTranslations.texts(context, application.http, translation)
        // The name must be of the text really shown: the bundled one is used when the chosen one is not on the phone.
        if (texts != null) translator = com.muhasabah.app.data.quran.QuranTranslations.credit(translation)
        QuranBundle.load(context, mode, id, reciter, script, texts)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        android.util.Log.e("Muhasabah", "bundled Quran failed", e)
        api.quran(mode, id, reciter, script)
    }
    if (response.ayahs.isEmpty()) throw ApiException("আয়াত পাওয়া যায়নি")
    return response.copy(ayahs = response.ayahs.map {
        val arabic = quranStripBismillah(it.arabic, it.surahNumber, it.numberInSurah)
        // Tajweed ranges index the text as bundled: drop them if the text had to change.
        if (arabic == it.arabic) it.copy(translator = translator) else it.copy(arabic = arabic, tajweed = emptyList(), translator = translator)
    })
}

// ── List model ───────────────────────────────────────────────────────────

private sealed interface ReaderRow {
    data class Header(val surah: Int, val continuedFrom: Int?) : ReaderRow
    data class Card(val index: Int) : ReaderRow
    /** Mushaf: ayahs [from]..[to] (inclusive) of one surah on one mushaf page. */
    data class Chunk(val from: Int, val to: Int, val page: Int) : ReaderRow
    data object Footer : ReaderRow
}

private class ReaderController(val ayahs: List<Ayah>, val view: String) {
    val listState = LazyListState()
    val rows: List<ReaderRow>
    val rowOf = IntArray(ayahs.size)
    /** Laid-out mushaf chunks and the start offset of each of their ayahs (by row). */
    val layouts = HashMap<Int, TextLayoutResult>()
    val starts = HashMap<Int, IntArray>()
    var chunkPadPx = 0

    init {
        val out = ArrayList<ReaderRow>()
        var i = 0
        while (i < ayahs.size) {
            val surah = ayahs[i].surahNumber
            out += ReaderRow.Header(surah, ayahs[i].numberInSurah.takeIf { it > 1 })
            if (view == "mushaf") {
                while (i < ayahs.size && ayahs[i].surahNumber == surah) {
                    val page = ayahs[i].page
                    val from = i
                    while (i + 1 < ayahs.size && ayahs[i + 1].surahNumber == surah && ayahs[i + 1].page == page) i++
                    out += ReaderRow.Chunk(from, i, page)
                    for (k in from..i) rowOf[k] = out.lastIndex
                    i++
                }
            } else {
                while (i < ayahs.size && ayahs[i].surahNumber == surah) {
                    out += ReaderRow.Card(i)
                    rowOf[i] = out.lastIndex
                    i++
                }
            }
        }
        out += ReaderRow.Footer
        rows = out
    }

    private fun ayahAtChunkOffset(row: Int, chunk: ReaderRow.Chunk, y: Int): Int {
        val layout = layouts[row] ?: return chunk.from
        val st = starts[row] ?: return chunk.from
        val line = layout.getLineForVerticalPosition((y - chunkPadPx).coerceAtLeast(0).toFloat())
        val offset = layout.getLineStart(line)
        var found = 0
        for (k in st.indices) if (st[k] <= offset) found = k
        return chunk.from + found
    }

    fun topAyahIndex(): Int? {
        for (item in listState.layoutInfo.visibleItemsInfo) {
            if (item.offset + item.size <= 12) continue
            when (val row = rows.getOrNull(item.index)) {
                is ReaderRow.Card -> return row.index
                is ReaderRow.Chunk -> return ayahAtChunkOffset(item.index, row, (-item.offset).coerceAtLeast(0))
                else -> Unit
            }
        }
        return null
    }

    fun visibleAyahs(): List<Int> = listState.layoutInfo.visibleItemsInfo.flatMap { item ->
        when (val row = rows.getOrNull(item.index)) {
            is ReaderRow.Card -> listOf(row.index)
            is ReaderRow.Chunk -> (row.from..row.to).toList()
            else -> emptyList()
        }
    }

    fun isFullyVisible(index: Int): Boolean {
        val row = rowOf.getOrNull(index) ?: return true
        if (rows.getOrNull(row) is ReaderRow.Chunk) return false
        val info = listState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == row } ?: return false
        return item.offset >= info.viewportStartOffset && item.offset + item.size <= info.viewportEndOffset
    }

    fun scrollFraction(): Float {
        val info = listState.layoutInfo
        val total = info.totalItemsCount
        if (total <= 1) return 0f
        val first = info.visibleItemsInfo.firstOrNull() ?: return 0f
        val within = if (first.size > 0) (-first.offset).toFloat() / first.size else 0f
        val lastVisible = info.visibleItemsInfo.last()
        if (lastVisible.index == total - 1 && lastVisible.offset + lastVisible.size <= info.viewportEndOffset) return 1f
        return ((first.index + within) / (total - 1)).coerceIn(0f, 1f)
    }

    /**
     * Audio moved on to ayah [index]: keep it in view with ONE gentle scroll, and only when needed. (It used to
     * scroll the ayah to the very top and then back down a third of the screen, which looked like a jump, and in
     * the mushaf view it did that for every ayah.)
     */
    suspend fun follow(index: Int) {
        val row = rowOf.getOrNull(index) ?: return
        fun place(): Pair<Int, Int>? {
            val info = listState.layoutInfo
            val item = info.visibleItemsInfo.firstOrNull { it.index == row } ?: return null
            val r = rows[row]
            if (r is ReaderRow.Chunk) {
                val layout = layouts[row] ?: return null
                val st = starts[row] ?: return null
                val line = layout.getLineForOffset(st[index - r.from])
                val top = item.offset + chunkPadPx + layout.getLineTop(line).toInt()
                return top to (layout.getLineBottom(line) - layout.getLineTop(line)).toInt()
            }
            return item.offset to item.size
        }
        var at = place()
        if (at == null) {
            // Far away (the reader scrolled elsewhere): go there directly, then settle smoothly below.
            listState.scrollToItem(row)
            awaitFrame()
            at = place() ?: return
        }
        val info = listState.layoutInfo
        val top = info.viewportStartOffset
        val bottom = info.viewportEndOffset
        val height = bottom - top
        val (y, size) = at
        val margin = height / 12
        // Already comfortably on screen (start visible, and the ayah fits or has the upper part of the screen): stay.
        val fits = size <= height - 2 * margin
        if (y >= top + margin / 2 && (if (fits) y + size <= bottom - margin else y <= top + height / 3)) return
        val target = top + if (fits && size < height / 2) height / 6 else margin
        listState.animateScrollBy((y - target).toFloat(), androidx.compose.animation.core.tween(550, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }

    suspend fun scrollTo(index: Int, animate: Boolean, center: Boolean = false) {
        val row = rowOf.getOrNull(index) ?: return
        val r = rows[row]
        val margin = if (center) -(listState.layoutInfo.viewportSize.height / 3) else 0
        if (r is ReaderRow.Chunk) {
            if (layouts[row] == null) {
                listState.scrollToItem(row)
                awaitFrame()
            }
            val layout = layouts[row]
            val st = starts[row]
            val y = if (layout != null && st != null) layout.getLineTop(layout.getLineForOffset(st[index - r.from])).toInt() + chunkPadPx else 0
            if (animate) {
                listState.animateScrollToItem(row, y)
                if (margin != 0) listState.animateScrollBy(margin.toFloat())
            } else {
                listState.scrollToItem(row, (y + margin).coerceAtLeast(0))
            }
        } else if (animate) {
            listState.animateScrollToItem(row)
            if (margin != 0) listState.animateScrollBy(margin.toFloat())
        } else {
            listState.scrollToItem(row)
        }
    }
}

// ── Reader list ──────────────────────────────────────────────────────────

@Composable
private fun ReaderList(
    controller: ReaderController,
    surahs: List<Surah>,
    prefs: QuranReadPrefs,
    script: String,
    store: QuranStore,
    player: AyahPlayer,
    mode: String,
    id: Int,
    maxId: Int,
    onSwitch: (Int) -> Unit,
    onAction: (Int) -> Unit,
    onTafsir: (Int) -> Unit,
    onBookmark: (Int) -> Unit,
) {
    val ayahs = controller.ayahs
    val arabicStyle = quranTextStyle(script, prefs.arabicPx)
    val gold = readerGold(prefs.theme)
    val tajweedOn = prefs.tajweed
    val dark = readerIsDark()
    val bookmarkKeys = store.bookmarks.mapTo(HashSet()) { it.surah to it.ayah }
    val tafsirBook = if (prefs.inlineTafsir) tafsirBook() else null
    val density = LocalDensity.current
    controller.chunkPadPx = with(density) { 6.dp.roundToPx() }

    LazyColumn(
        state = controller.listState,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(controller.rows, key = { i, row -> rowKey(row, i) }, contentType = { _, row -> row::class }) { rowIndex, row ->
            when (row) {
                is ReaderRow.Header -> surahs.getOrNull(row.surah - 1)?.let { SurahHeaderCard(it, row.continuedFrom, script) }
                is ReaderRow.Card -> {
                    val ayah = ayahs[row.index]
                    val active = player.playingIndex == row.index
                    if (prefs.view == "bangla") {
                        BanglaRow(ayah, active, prefs.banglaPx, tafsir = { tafsirBook?.let { InlineTafsir(ayahs, row.index, it, prefs.banglaPx) { onTafsir(row.index) } } }) { onAction(row.index) }
                    } else {
                        AyahCard(
                            ayah = ayah,
                            active = active,
                            playing = active && player.isPlaying,
                            showTranslation = prefs.view == "both",
                            arabicStyle = arabicStyle,
                            banglaPx = prefs.banglaPx,
                            bookmarked = (ayah.surahNumber to ayah.numberInSurah) in bookmarkKeys,
                            gold = gold,
                            tajweed = tajweedOn,
                            dark = dark,
                            onPlay = { player.toggle(row.index) },
                            onBookmark = { onBookmark(row.index) },
                            onTafsir = { onTafsir(row.index) },
                            onMore = { onAction(row.index) },
                            tafsir = tafsirBook?.let { book -> { InlineTafsir(ayahs, row.index, book, prefs.banglaPx) { onTafsir(row.index) } } },
                        )
                    }
                }
                is ReaderRow.Chunk -> MushafChunk(controller, rowIndex, row, arabicStyle, gold, tajweedOn, dark, player.playingIndex, onAction)
                ReaderRow.Footer -> PrevNext(mode, id, maxId, surahs, onSwitch)
            }
        }
    }
}

private fun rowKey(row: ReaderRow, i: Int): Any = when (row) {
    is ReaderRow.Header -> "h${row.surah}"
    is ReaderRow.Card -> "a${row.index}"
    is ReaderRow.Chunk -> "c${row.from}"
    ReaderRow.Footer -> "footer$i"
}

/** Decorative opening of a surah: Arabic + Bangla name, facts and ONE bismillah. */
@Composable
private fun SurahHeaderCard(surah: Surah, continuedFrom: Int?, script: String) {
    val showBismillah = continuedFrom == null && quranHasBismillahHeader(surah.number)
    Column(
        Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(14.dp)).background(HeroBrush).padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            HeroPill("সূরা ${bn(surah.number)}")
            HeroPill("${if (surah.revelationType == "Meccan") "মাক্কী" else "মাদানী"} • ${bn(surah.numberOfAyahs)} আয়াত")
        }
        Text(
            surah.name,
            style = quranTextStyle("uthmani", 34).copy(textAlign = TextAlign.Center, lineHeight = 60.sp),
            color = HeroInk,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(surah.shortBangla(), style = MaterialTheme.typography.titleLarge, color = HeroInk)
        Text("${com.muhasabah.app.ui.common.Lang.own(surah.banglaMeaning)} • ${surah.englishName}", style = MaterialTheme.typography.bodySmall, color = HeroMuted)
        if (continuedFrom != null) {
            Text("আয়াত ${bn(continuedFrom)} থেকে চলমান", style = MaterialTheme.typography.labelMedium, color = HeroGold, modifier = Modifier.padding(top = 8.dp))
        }
        if (showBismillah) {
            Row(Modifier.padding(top = 12.dp).width(220.dp), verticalAlignment = Alignment.CenterVertically) {
                HorizontalDivider(Modifier.weight(1f), color = HeroGold.copy(alpha = 0.5f))
                Text("  ✦  ", color = HeroGold.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
                HorizontalDivider(Modifier.weight(1f), color = HeroGold.copy(alpha = 0.5f))
            }
            Text(
                if (script == "indopak") BISMILLAH_INDOPAK else BISMILLAH_UTHMANI,
                style = quranTextStyle(script, 26).copy(textAlign = TextAlign.Center),
                color = HeroInk,
            )
        }
    }
}

@Composable
internal fun HeroPill(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = HeroMuted,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.10f)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/**
 * The end-of-ayah rosette. A waqf / ruku sign on the last word has no width of its own and hangs over whatever follows,
 * so it gets extra (non-breaking) room, otherwise it is drawn on top of the rosette.
 */
private fun ayahEnd(arabic: String, number: Int): String {
    val hanging = arabic.trimEnd().lastOrNull()?.let { it in '\u06D6'..'\u06ED' || it in '\u0610'..'\u061A' } == true
    return (if (hanging) "\u00A0\u00A0\u00A0\u00A0" else "\u00A0") + "\u06DD" + quranArabicDigits(number)
}

/** Arabic text + the traditional end-of-ayah rosette. */
private fun ayahWithEnd(arabic: String, number: Int, gold: Color, tajweed: List<Int>, dark: Boolean): AnnotatedString = buildAnnotatedString {
    appendTajweed(arabic, tajweed, dark)
    withStyle(SpanStyle(fontFamily = ayahEndFamily(), color = gold)) { append(ayahEnd(arabic, number)) }
}

@Composable
private fun AyahCard(
    ayah: Ayah,
    active: Boolean,
    playing: Boolean,
    showTranslation: Boolean,
    arabicStyle: TextStyle,
    banglaPx: Int,
    bookmarked: Boolean,
    gold: Color,
    tajweed: Boolean,
    dark: Boolean,
    onPlay: () -> Unit,
    onBookmark: () -> Unit,
    onTafsir: () -> Unit,
    onMore: () -> Unit,
    tafsir: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onMore,
        shape = RoundedCornerShape(12.dp),
        color = scheme.surface,
        border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) scheme.primary else scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${bn(ayah.surahNumber)}:${bn(ayah.numberInSurah)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = scheme.primary,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(scheme.primaryContainer).padding(horizontal = 10.dp, vertical = 4.dp),
                )
                Spacer(Modifier.weight(1f))
                // With the tafsir already under the ayah the button is not needed.
                if (tafsir == null) Surface(onClick = onTafsir, shape = RoundedCornerShape(10.dp), color = scheme.surfaceContainerHigh, border = BorderStroke(1.dp, scheme.outlineVariant)) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(15.dp), tint = scheme.onSurfaceVariant)
                        Spacer(Modifier.width(5.dp))
                        Text("তাফসীর", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                    }
                }
                IconButton(
                    onClick = onPlay,
                    colors = if (playing) IconButtonDefaults.filledIconButtonColors() else IconButtonDefaults.iconButtonColors(contentColor = scheme.onSurfaceVariant),
                ) { Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = if (playing) "বিরতি" else "এই আয়াত শুনুন") }
                IconButton(onClick = onBookmark) {
                    Icon(if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, contentDescription = if (bookmarked) "বুকমার্ক সরান" else "বুকমার্ক করুন", tint = if (bookmarked) gold else scheme.onSurfaceVariant)
                }
                IconButton(onClick = onMore) { Icon(Icons.Rounded.MoreHoriz, contentDescription = "আরও অপশন", tint = scheme.onSurfaceVariant) }
            }
            Column(Modifier.padding(end = 8.dp)) {
                val text = remember(ayah.arabic, ayah.numberInSurah, gold, tajweed, dark) {
                    ayahWithEnd(ayah.arabic, ayah.numberInSurah, gold, if (tajweed) ayah.tajweed else emptyList(), dark)
                }
                androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Text(text, style = arabicStyle, color = scheme.onSurface, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                }
                if (showTranslation && ayah.bangla.isNotBlank()) {
                    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = scheme.outlineVariant)
                    OwnText(ayah.bangla, fontSize = banglaPx.sp, lineHeight = (banglaPx * 1.85f).sp, color = scheme.onSurface.copy(alpha = 0.92f))
                    TranslatorLine(ayah)
                }
                tafsir?.invoke()
            }
        }
    }
}

@Composable
private fun BanglaRow(ayah: Ayah, active: Boolean, banglaPx: Int, tafsir: @Composable () -> Unit = {}, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (active) scheme.primaryContainer else scheme.surface,
        border = BorderStroke(1.dp, if (active) scheme.primary else scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(14.dp)) {
            Box(Modifier.size(28.dp).background(scheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Text(bn(ayah.numberInSurah), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = scheme.primary)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                OwnText(ayah.bangla, fontSize = banglaPx.sp, lineHeight = (banglaPx * 1.85f).sp, color = scheme.onSurface)
                TranslatorLine(ayah)
                tafsir()
            }
        }
    }
}

/** Continuous Arabic, one mushaf page per block; tap an ayah for its actions. */
@Composable
private fun MushafChunk(controller: ReaderController, rowIndex: Int, chunk: ReaderRow.Chunk, style: TextStyle, gold: Color, tajweed: Boolean, dark: Boolean, playingIndex: Int, onAction: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val highlight = scheme.primaryContainer
    val activeHere = if (playingIndex in chunk.from..chunk.to) playingIndex else -1
    val text = remember(chunk, controller, gold, highlight, activeHere, tajweed, dark) {
        val st = IntArray(chunk.to - chunk.from + 1)
        val s = buildAnnotatedString {
            for (i in chunk.from..chunk.to) {
                val a = controller.ayahs[i]
                val start = length
                st[i - chunk.from] = start
                appendTajweed(a.arabic, if (tajweed) a.tajweed else emptyList(), dark)
                withStyle(SpanStyle(fontFamily = ayahEndFamily(), color = gold)) { append(ayahEnd(a.arabic, a.numberInSurah)) }
                if (i == activeHere) addStyle(SpanStyle(background = highlight), start, length)
                append(" ")
            }
        }
        controller.starts[rowIndex] = st
        s
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Column(Modifier.fillMaxWidth()) {
        androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Text(
                text,
                style = style,
                color = scheme.onBackground,
                onTextLayout = {
                    layout = it
                    controller.layouts[rowIndex] = it
                },
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp, horizontal = 4.dp).pointerInput(chunk) {
                    detectTapGestures { pos ->
                        val l = layout ?: return@detectTapGestures
                        val offset = l.getOffsetForPosition(pos)
                        val st = controller.starts[rowIndex] ?: return@detectTapGestures
                        var found = 0
                        for (k in st.indices) if (st[k] <= offset) found = k
                        onAction(chunk.from + found)
                    }
                },
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(Modifier.weight(1f), color = scheme.outlineVariant)
            Text("  পৃষ্ঠা ${bn(chunk.page)}  ", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            HorizontalDivider(Modifier.weight(1f), color = scheme.outlineVariant)
        }
    }
}

@Composable
private fun PrevNext(mode: String, id: Int, maxId: Int, surahs: List<Surah>, onSwitch: (Int) -> Unit) {
    val unit = if (mode == "surah") "সূরা" else "পারা"
    fun label(n: Int) = if (mode == "surah") surahs.getOrNull(n - 1)?.shortBangla() ?: bn(n) else "পারা ${bn(n)}"
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (id > 1) {
            NavCard("আগের $unit", label(id - 1), true, Modifier.weight(1f)) { onSwitch(id - 1) }
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (id < maxId) {
            NavCard("পরের $unit", label(id + 1), false, Modifier.weight(1f)) { onSwitch(id + 1) }
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun NavCard(caption: String, label: String, previous: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (previous) Arrangement.Start else Arrangement.End) {
            if (previous) Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f, fill = false), horizontalAlignment = if (previous) Alignment.Start else Alignment.End) {
                Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (!previous) Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun MiniPlayer(ayah: Ayah, surahs: List<Surah>, player: AyahPlayer, prefs: QuranReadPrefs, onChange: (QuranReadPrefs) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
        shape = RoundedCornerShape(12.dp),
        color = scheme.surfaceContainerHigh,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(citation(ayah, surahs), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    (QuranReciters.firstOrNull { it.id == prefs.validReciter }?.name ?: "") + " • " + speedLabel(prefs.speed),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable {
                        val speeds = QuranReadPrefs.SPEEDS
                        onChange(prefs.copy(speed = speeds[(speeds.indexOf(prefs.speed) + 1).mod(speeds.size)]))
                    },
                )
            }
            IconButton(onClick = { player.previous() }, enabled = player.playingIndex > 0) { Icon(Icons.Rounded.SkipPrevious, contentDescription = "আগের আয়াত") }
            FilledIconButton(onClick = { if (player.isPlaying) player.pause() else player.resume() }, modifier = Modifier.size(46.dp)) {
                if (player.isPlaying && player.buffering) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = scheme.onPrimary)
                else Icon(if (player.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = if (player.isPlaying) "বিরতি" else "চালু")
            }
            IconButton(onClick = { player.next() }) { Icon(Icons.Rounded.SkipNext, contentDescription = "পরের আয়াত") }
            IconButton(onClick = {
                val repeats = QuranReadPrefs.REPEATS
                onChange(prefs.copy(repeat = repeats[(repeats.indexOf(prefs.repeat) + 1).mod(repeats.size)]))
            }) {
                BadgedBox(badge = { if (prefs.repeat > 1) Badge { Text(bn(prefs.repeat)) } }) {
                    Icon(Icons.Rounded.Repeat, contentDescription = "প্রতি আয়াত ${bn(prefs.repeat)} বার — বদলাতে চাপুন", tint = if (prefs.repeat > 1) scheme.primary else scheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = { player.stop() }) { Icon(Icons.Rounded.Close, contentDescription = "বন্ধ করুন") }
        }
    }
}

@Composable
private fun ReaderSkeleton() {
    val shade = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(14.dp)).background(HeroBrush))
        repeat(3) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(56.dp, 22.dp).clip(RoundedCornerShape(8.dp)).background(shade))
                Box(Modifier.fillMaxWidth(0.92f).height(26.dp).align(Alignment.End).clip(RoundedCornerShape(8.dp)).background(shade))
                Box(Modifier.fillMaxWidth(0.7f).height(26.dp).align(Alignment.End).clip(RoundedCornerShape(8.dp)).background(shade))
                Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(6.dp)).background(shade))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = {}, enabled = false) { Text("লোড হচ্ছে…") }
        }
    }
}
