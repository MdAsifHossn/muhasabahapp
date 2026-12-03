package com.muhasabah.app.ui.me

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.ApiException
import com.muhasabah.app.data.QuranResponse
import com.muhasabah.app.data.Surah
import com.muhasabah.app.data.site.MeQuranOffline
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadingView
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.theme.ArabicStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Live connectivity (the website's online/offline badge). */
@Composable
private fun rememberOnline(): Boolean {
    val context = LocalContext.current
    val cm = remember { context.getSystemService(ConnectivityManager::class.java) }
    fun check() = cm?.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    var online by remember { mutableStateOf(check()) }
    DisposableEffect(cm) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { online = true }
            override fun onLost(network: Network) { online = check() }
        }
        runCatching { cm?.registerDefaultNetworkCallback(callback) }
        onDispose { runCatching { cm?.unregisterNetworkCallback(callback) } }
    }
    return online
}

/** The website's /dashboard/offline — নেট ছাড়া কুরআন: save every surah on the phone. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeOfflineQuranScreen() {
    val context = LocalContext.current
    val application = app()
    val nav = nav()
    val online = rememberOnline()
    var surahs by remember { mutableStateOf<List<Surah>>(emptyList()) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { MeQuranOffline.refresh(context) }
        surahs = runCatching { application.catalog.surahs() }.getOrDefault(emptyList())
    }
    val saved by MeQuranOffline.saved.collectAsState()
    val batch by MeQuranOffline.state.collectAsState()
    var bytes by remember { mutableLongStateOf(0L) }
    LaunchedEffect(saved.size, batch?.running) { bytes = withContext(Dispatchers.IO) { MeQuranOffline.bytesUsed(context) } }
    var notice by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    val running = batch?.running == true

    fun start(targets: List<Int>) {
        if (targets.all { it in saved }) { notice = "এই তালিকার সব সূরা আগে থেকেই সেভ করা আছে।"; return }
        if (!online) { notice = "ইন্টারনেট সংযোগ নেই — নেট চালু করে আবার চেষ্টা করুন।"; return }
        notice = null
        MeQuranOffline.download(context, application.http, targets)
    }

    val filtered = remember(surahs, query) {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) surahs else surahs.filter { "${it.number} ${bn(it.number)} ${it.banglaName} ${it.englishName}".lowercase().contains(needle) }
    }

    Scaffold(topBar = { AppTopBar("নেট ছাড়া কুরআন", subtitle = "সূরাগুলো ফোনে সেভ করে রাখুন", onBack = nav::back) }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text(
                    "ইন্টারনেট থাকলে সূরাগুলো একবার সেভ করে রাখুন — এরপর নেট ছাড়াই পড়তে পারবেন।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MeStat("অফলাইনে প্রস্তুত", "${bn(saved.size)}/${bn(MeQuranOffline.TOTAL)}", Modifier.weight(1f), note = "সেভ করা সূরা", icon = Icons.Rounded.CheckCircle)
                    MeStat("স্টোরেজ", bn(Formatter.formatShortFileSize(context, bytes)), Modifier.weight(1f), note = "কুরআনের ডেটা", icon = Icons.Rounded.Storage)
                    MeStat("সংযোগ", if (online) "অনলাইন" else "অফলাইন", Modifier.weight(1f), note = if (online) "নেটওয়ার্ক আছে" else "নেট ছাড়াই পড়া যাবে", icon = if (online) Icons.Rounded.Wifi else Icons.Rounded.WifiOff)
                }
            }
            item {
                MeCard("সূরা সেভ করুন", Icons.Rounded.Download, "একসাথে সর্বোচ্চ ৪টি করে ডাউনলোড হবে, একটি ব্যর্থ হলেও বাকিগুলো চলতে থাকবে। আগে সেভ করা সূরা বাদ যাবে, তাই যেকোনো সময় থামিয়ে আবার শুরু করলে বাকি অংশ থেকেই নেবে।") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (running) {
                            OutlinedButton(onClick = { MeQuranOffline.cancel() }) { Text("এখনই থামান") }
                        } else {
                            Button(onClick = { start((1..10).toList()) }) { Icon(Icons.Rounded.Download, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("শুরুর ১০ সূরা") }
                            Button(onClick = { start((1..MeQuranOffline.TOTAL).toList()) }) { Icon(Icons.Rounded.Download, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("পুরো কুরআন (${bn(MeQuranOffline.TOTAL)} সূরা)") }
                            val failures = batch?.failures.orEmpty()
                            if (failures.isNotEmpty()) {
                                OutlinedButton(onClick = { start(failures) }) { Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("ব্যর্থগুলো আবার (${bn(failures.size)})") }
                            }
                        }
                        OutlinedButton(onClick = { confirmClear = true }, enabled = !running && saved.isNotEmpty()) {
                            Icon(Icons.Rounded.Delete, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(6.dp))
                            Text("সব মুছুন", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    notice?.let {
                        Text(it, Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(10.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    val b = batch
                    if (b != null) {
                        val progress = if (b.total == 0) 0 else minOf(100, Math.round(b.completed * 100f / b.total))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row {
                                Text(
                                    (if (b.running) "সেভ হচ্ছে…" else "সম্পন্ন") + if (b.total > 0) " • ${bn(b.completed)}/${bn(b.total)} সূরা" else "",
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                                )
                                Text("${bn(progress)}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            LinearProgressIndicator(
                                progress = { progress / 100f },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)),
                                color = if (!b.running && b.failed > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text("সফল: ${bn(b.saved)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                Text("ব্যর্থ: ${bn(b.failed)}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = if (b.failed > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (!b.running && b.failed > 0) Text("নেট ঠিক থাকলে “ব্যর্থগুলো আবার” চাপুন।", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        Text("সেভ করা সূরার পাশে “সেভ করা” ব্যাজ দেখা যাবে।", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("সূরার তালিকা", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("পড়তে চাওয়া সূরায় চাপ দিন — সেভ করা থাকলে নেট ছাড়াই খুলবে।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(query, { query = it }, leadingIcon = { Icon(Icons.Rounded.Search, null) }, placeholder = { Text("সূরা খুঁজুন...") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
            if (surahs.isNotEmpty() && filtered.isEmpty()) {
                item { Text("কোনো সূরা পাওয়া যায়নি", Modifier.fillMaxWidth().padding(24.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(filtered, key = { it.number }) { surah ->
                val isSaved = surah.number in saved
                SectionCard(onClick = { nav.open("me/offline/${surah.number}") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (isSaved) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) { Text(bn(surah.number), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(surah.banglaName, fontWeight = FontWeight.Bold)
                            Text("${surah.englishName} • ${bn(surah.numberOfAyahs)} আয়াত", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isSaved) MeBadge("সেভ করা", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        else Text("নেই", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("সব মুছবেন?") },
            text = { Text("শুধু কুরআনের সেভ করা ডেটা মুছে ফেলবেন? অ্যাপের বাকি ডেটা অক্ষত থাকবে।") },
            confirmButton = { TextButton(onClick = { confirmClear = false; MeQuranOffline.clear(context) }) { Text("মুছুন", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("বাতিল") } },
        )
    }
}

private sealed interface ReadState {
    data object Loading : ReadState
    data class Ready(val data: QuranResponse, val fromDevice: Boolean) : ReadState
    data class Failed(val message: String, val canSave: Boolean) : ReadState
}

private const val BISMILLAH = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ"

/** Offline reader: the saved copy first, the network otherwise (like the website's offline reader). */
@Composable
fun MeOfflineReaderScreen(number: Int) {
    val context = LocalContext.current
    val application = app()
    val nav = nav()
    val online = rememberOnline()
    var attempt by remember { mutableStateOf(0) }
    var state by remember { mutableStateOf<ReadState>(ReadState.Loading) }
    var surah by remember { mutableStateOf<Surah?>(null) }
    val saved by MeQuranOffline.saved.collectAsState()
    val batch by MeQuranOffline.state.collectAsState()

    LaunchedEffect(number, attempt, number in saved) {
        surah = runCatching { application.catalog.surahs().firstOrNull { it.number == number } }.getOrNull()
        state = ReadState.Loading
        state = loadSurah(context, application.api, number)
    }

    Scaffold(
        topBar = {
            AppTopBar(
                surah?.banglaName ?: "সূরা ${bn(number)}",
                subtitle = surah?.let { "${it.englishName} • ${bn(it.numberOfAyahs)} আয়াত" },
                onBack = nav::back,
                actions = {
                    val s = state
                    if (s is ReadState.Ready) {
                        MeBadge(if (s.fromDevice) "ফোনে সেভ করা" else if (online) "অনলাইন" else "অফলাইন")
                        Spacer(Modifier.width(12.dp))
                    }
                },
            )
        },
    ) { padding ->
        when (val s = state) {
            ReadState.Loading -> LoadingView(Modifier.padding(padding))
            is ReadState.Failed -> Column(
                Modifier.padding(padding).fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Rounded.ErrorOutline, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.tertiary)
                Spacer(Modifier.height(12.dp))
                Text(s.message, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (s.canSave && online) {
                        Button(onClick = { MeQuranOffline.download(context, application.http, listOf(number)) }, enabled = batch?.running != true) {
                            Icon(Icons.Rounded.Download, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("এখন সেভ করুন")
                        }
                    }
                    OutlinedButton(onClick = { attempt++ }) { Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("আবার চেষ্টা") }
                }
            }
            is ReadState.Ready -> LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!s.fromDevice && number !in saved) {
                    item {
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(14.dp)) {
                            Row(Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Rounded.MenuBook, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("এই সূরাটি এখনো ফোনে সেভ করা নেই", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = { MeQuranOffline.download(context, application.http, listOf(number)) }, enabled = batch?.running != true) { Text("সেভ করুন") }
                            }
                        }
                    }
                }
                if (number != 1 && number != 9) {
                    item {
                        Text(
                            BISMILLAH,
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(12.dp),
                            style = ArabicStyle.copy(textDirection = TextDirection.Rtl),
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                items(s.data.ayahs, key = { it.number }) { ayah ->
                    SectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(30.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                                    Text(bn(ayah.numberInSurah), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                            Text(ayah.arabic, Modifier.fillMaxWidth(), style = ArabicStyle.copy(textDirection = TextDirection.Rtl), textAlign = TextAlign.Right)
                            if (ayah.bangla.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Text(ayah.bangla, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

private suspend fun loadSurah(context: Context, api: com.muhasabah.app.data.ContentApi, number: Int): ReadState {
    MeQuranOffline.read(context, number)?.let { return ReadState.Ready(it, fromDevice = true) }
    return try {
        ReadState.Ready(api.surah(number), fromDevice = false)
    } catch (e: ApiException) {
        if (e.offline) ReadState.Failed("অফলাইনে এই সূরাটি সেভ করা নেই — ইন্টারনেট সংযোগ থাকলে নিচের বাটনে চেপে সেভ করুন।", canSave = true)
        else ReadState.Failed(e.message ?: "কুরআনের তথ্য পাওয়া যায়নি।", canSave = false)
    } catch (e: Exception) {
        ReadState.Failed("কুরআনের তথ্য পাওয়া যায়নি।", canSave = false)
    }
}
