package com.muhasabah.app.ui.quran

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.muhasabah.app.data.Ayah
import com.muhasabah.app.data.Surah
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.theme.ArabicStyle

private const val BISMILLAH = "بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحِیْمِ"

/** Plain search key: Bangla/English names without diacritics or punctuation. */
private fun key(s: String) = s.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")

@Composable
fun SurahListScreen(onOpen: (Int) -> Unit) {
    val catalog = app().catalog
    val loader = rememberLoader(Unit) { catalog.surahs() }
    var query by rememberSaveable { mutableStateOf("") }

    Scaffold(topBar = { AppTopBar("আল-কুরআনুল কারীম", subtitle = "১১৪টি সূরা · বাংলা অর্থসহ") }) { padding ->
        Box(Modifier.padding(padding)) {
            LoadContent(loader) { surahs ->
                val q = key(query)
                val shown = if (q.isEmpty()) surahs else surahs.filter {
                    key(it.banglaName).contains(q) || key(it.englishName).contains(q) || it.number.toString() == query.trim() || bn(it.number) == query.trim()
                }
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            placeholder = { Text("সূরার নাম বা নম্বর লিখুন…") },
                            shape = MaterialTheme.shapes.medium,
                        )
                    }
                    items(shown, key = { it.number }) { surah -> SurahRow(surah) { onOpen(surah.number) } }
                }
            }
        }
    }
}

@Composable
private fun SurahRow(surah: Surah, onClick: () -> Unit) {
    SectionCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NumberBadge(surah.number)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(surah.banglaName.removePrefix("সূরা "), style = MaterialTheme.typography.titleMedium)
                Text(
                    "${surah.banglaMeaning} · ${bn(surah.numberOfAyahs)} আয়াত · ${if (surah.revelationType == "Meccan") "মাক্কী" else "মাদানী"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(surah.name.removePrefix("سُورَةُ "), style = ArabicStyle.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize, lineHeight = MaterialTheme.typography.titleLarge.lineHeight), color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun NumberBadge(number: Int) {
    Box(
        Modifier.size(38.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(bn(number), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
fun SurahReaderScreen(number: Int, onBack: () -> Unit, onOpen: (Int) -> Unit) {
    val application = app()
    val surahLoader = rememberLoader(Unit) { application.catalog.surahs() }
    val surah = (surahLoader.state as? com.muhasabah.app.ui.common.Load.Ready)?.value?.getOrNull(number - 1)
    val loader = rememberLoader(number) { application.api.surah(number).ayahs }

    val player = rememberAyahPlayer()

    Scaffold(
        topBar = {
            AppTopBar(
                title = surah?.banglaName ?: "সূরা ${bn(number)}",
                subtitle = surah?.let { "${it.banglaMeaning} · ${bn(it.numberOfAyahs)} আয়াত" },
                onBack = onBack,
                actions = {
                    if (player.playingIndex >= 0) {
                        IconButton(onClick = { player.stop() }) { Icon(Icons.Rounded.Stop, contentDescription = "থামান") }
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            LoadContent(loader) { ayahs ->
                LaunchedEffect(ayahs) { player.setAyahs(ayahs) }
                val listState = rememberLazyListState()
                // Keep the ayah being recited on screen.
                LaunchedEffect(player.playingIndex) {
                    if (player.playingIndex >= 0) listState.animateScrollToItem(player.playingIndex + 1)
                }
                LazyColumn(state = listState, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        if (number != 1 && number != 9) {
                            Text(
                                BISMILLAH,
                                style = ArabicStyle,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            )
                        }
                    }
                    itemsIndexed(ayahs, key = { _, a -> a.number }) { index, ayah ->
                        AyahCard(
                            ayah = ayah,
                            playing = player.playingIndex == index && player.isPlaying,
                            onPlay = { player.toggle(index) },
                        )
                    }
                    item {
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            if (number > 1) {
                                OutlinedButton(onClick = { onOpen(number - 1) }) {
                                    Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = null)
                                    Text("আগের সূরা")
                                }
                            } else {
                                Spacer(Modifier)
                            }
                            if (number < 114) {
                                OutlinedButton(onClick = { onOpen(number + 1) }) {
                                    Text("পরের সূরা")
                                    Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = null)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AyahCard(ayah: Ayah, playing: Boolean, onPlay: () -> Unit) {
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NumberBadge(ayah.numberInSurah)
                Spacer(Modifier.weight(1f))
                FilledTonalIconButton(onClick = onPlay) {
                    Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = if (playing) "থামান" else "শুনুন")
                }
            }
            // Arabic is laid out right-to-left.
            androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(ayah.arabic, style = ArabicStyle, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(ayah.bangla, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** ExoPlayer wrapper: one media item per ayah; plays on through the surah. */
class AyahPlayer(private val exo: ExoPlayer) {
    var playingIndex by mutableIntStateOf(-1)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    private var loadedFor: List<Ayah> = emptyList()

    init {
        exo.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                playingIndex = exo.currentMediaItemIndex
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) {
                    playingIndex = -1
                }
            }
        })
    }

    fun setAyahs(ayahs: List<Ayah>) {
        if (ayahs == loadedFor) return
        loadedFor = ayahs
        exo.setMediaItems(ayahs.map { MediaItem.fromUri(it.audio) })
        exo.prepare()
        playingIndex = -1
    }

    fun toggle(index: Int) {
        if (playingIndex == index) {
            if (exo.isPlaying) exo.pause() else exo.play()
            return
        }
        exo.seekTo(index, 0)
        playingIndex = index
        exo.play()
    }

    fun stop() {
        exo.pause()
        playingIndex = -1
    }

    fun release() = exo.release()
}

@Composable
private fun rememberAyahPlayer(): AyahPlayer {
    val context = LocalContext.current
    val player = remember { AyahPlayer(ExoPlayer.Builder(context).build()) }
    DisposableEffect(player) { onDispose { player.release() } }
    return player
}
