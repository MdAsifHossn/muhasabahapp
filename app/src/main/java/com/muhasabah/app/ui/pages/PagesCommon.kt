package com.muhasabah.app.ui.pages

import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.util.LruCache
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.muhasabah.app.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.muhasabah.app.ui.common.app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import com.muhasabah.app.ui.theme.palette
import com.muhasabah.app.ui.common.HeroCard

// ── Small shared pieces for this feature's screens ───────────────────────

/** Muted text on the hero. */
val PagesHeroMuted: Color @Composable get() = palette.onHeroMuted
/** Gold accent that stays readable as text on light cards (the palette's gold in dark mode). */
val PagesGold: Color @Composable get() = com.muhasabah.app.ui.amal.AmalGold
/** Light gold for use on the hero and on generated book covers. */
val PagesGoldSoft: Color @Composable get() = palette.gold

/** Hero band like the website's `hero-surface` — the shared [HeroCard]. */
@Composable
fun PagesHero(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    HeroCard(modifier, shape = MaterialTheme.shapes.large) { content() }
}

/** Search box with a clear button; [onSearch] fires on the keyboard's search key. */
@Composable
fun PagesSearchField(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, onSearch: (() -> Unit)? = null) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) IconButton(onClick = { onValueChange(""); onSearch?.invoke() }) { Icon(Icons.Rounded.Close, contentDescription = "মুছুন") }
        },
        placeholder = { Text(placeholder, maxLines = 1) },
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
    )
}

/** A horizontal row of single-choice chips. */
@Composable
fun <T> PagesChipRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, color: @Composable (T) -> Color? = { null }) {
    LazyRow(modifier, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 0.dp)) {
        items(options, key = { it.second }) { (value, label) ->
            val tone = color(value) ?: MaterialTheme.colorScheme.primary
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(label, fontWeight = FontWeight.SemiBold) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = tone, selectedLabelColor = MaterialTheme.colorScheme.surface),
            )
        }
    }
}

/** Small rounded tag. */
@Composable
fun PagesTag(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.background(color.copy(alpha = 0.13f), MaterialTheme.shapes.small).padding(horizontal = 10.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        color = color,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
fun PagesLabelValue(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, Modifier.width(84.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun PagesEmpty(title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

// ── System actions ───────────────────────────────────────────────────────

fun pagesCopy(context: Context, text: String, success: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("text", text))
    Toast.makeText(context, com.muhasabah.app.ui.common.Lang.t(success), Toast.LENGTH_SHORT).show()
}

fun pagesShare(context: Context, title: String, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(Intent.createChooser(send, "শেয়ার করুন")) }
}

/** Opens a file/URL (PDF, EPUB, external site) in the system app, like the website's target=_blank. */
fun pagesOpenExternal(context: Context, url: String) {
    val ok = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    if (!ok) Toast.makeText(context, com.muhasabah.app.ui.common.Lang.t("এটি খোলার মতো কোনো অ্যাপ পাওয়া যায়নি"), Toast.LENGTH_SHORT).show()
}

/** Saves a file to Downloads with the system download manager. */
fun pagesDownload(context: Context, url: String, title: String) {
    runCatching {
        val name = Uri.parse(url).lastPathSegment ?: "book.pdf"
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(title)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
        (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
        Toast.makeText(context, com.muhasabah.app.ui.common.Lang.t("ডাউনলোড শুরু হয়েছে"), Toast.LENGTH_SHORT).show()
    }.onFailure { pagesOpenExternal(context, url) }
}

// ── Remote images (book covers) ──────────────────────────────────────────

private val imageCache = object : LruCache<String, ImageBitmap>(24 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
}

/** Loads [url] with the app's HTTP client (disk-cached), downsampled to about [maxWidthPx]. */
@Composable
fun PagesRemoteImage(url: String, modifier: Modifier = Modifier, maxWidthPx: Int = 480, placeholder: @Composable () -> Unit = {}) {
    val client = app().http
    var bitmap by remember(url) { mutableStateOf(imageCache.get(url)) }
    LaunchedEffect(url) {
        if (bitmap != null) return@LaunchedEffect
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = client.newCall(Request.Builder().url(url).build()).execute().use { if (it.isSuccessful) it.body.bytes() else null }
                    ?: return@runCatching null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= maxWidthPx) sample *= 2
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
            }.getOrNull()
        }?.also { imageCache.put(url, it) }
    }
    val b = bitmap
    if (b != null) Image(b, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop) else Box(modifier) { placeholder() }
}
