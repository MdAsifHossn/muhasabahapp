package com.muhasabah.app.ui.pages

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.Html
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import com.muhasabah.app.ui.common.Lang
import com.muhasabah.app.ui.common.OwnText
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muhasabah.app.data.site.PagesAssets
import com.muhasabah.app.data.site.SalatDua
import com.muhasabah.app.data.site.SalatDuaData
import com.muhasabah.app.data.site.pagesNormalizeSearch
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.dashboard.categoryColor
import com.muhasabah.app.ui.theme.ArabicStyle
import com.muhasabah.app.ui.theme.palette
import com.muhasabah.app.ui.theme.tuned

/** Stage colours (website STAGE_TONES), tuned for the current mode. */
@Composable
private fun stageColor(stage: String): Color = when (stage) {
    "শুরু" -> categoryColor("SALAH")
    "কিয়াম ও কিরাআত" -> categoryColor("QURAN")
    "রুকু" -> Color(0xFF0284C7).tuned() // sky: no palette slot for it
    "কওমা" -> categoryColor("SELF_DISCIPLINE")
    "সিজদা" -> categoryColor("DHIKR")
    "জলসা" -> categoryColor("CHARACTER")
    "তাশাহহুদ" -> palette.warning
    "সমাপ্তি" -> palette.success
    "সালামের পর" -> categoryColor("SERVICE")
    "বিতর ও বিশেষ" -> categoryColor("READING")
    else -> MaterialTheme.colorScheme.primary
}

private fun plainText(d: SalatDua) = "${d.title} (${d.location})\n\n${d.arabic}\n\nঅর্থ: ${d.meaning}\n(সূত্র: ${d.reference})"

/** Website /prayer/duas — নামাজের প্রয়োজনীয় আরবি ও অর্থ (তাকবীর থেকে সালাম). */
@Composable
fun SalatDuasScreen() {
    val navigator = nav()
    val context = LocalContext.current
    val loader = rememberLoader(Unit) { PagesAssets.salatDuas(context) }
    Scaffold(topBar = { AppTopBar("নামাজ", subtitle = "সালাত শিক্ষা ও অনুধাবন", onBack = { navigator.back() }) }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { SalatContent(it) }
        }
    }
}

@Composable
private fun SalatContent(data: SalatDuaData) {
    val context = LocalContext.current
    val nav = nav()
    var stage by rememberSaveable { mutableStateOf("সব") }
    var search by rememberSaveable { mutableStateOf("") }
    var activeStep by rememberSaveable { mutableStateOf<Int?>(null) }

    val filtered = remember(stage, search, data) {
        val q = pagesNormalizeSearch(search)
        data.duas.filter { d ->
            (stage == "সব" || d.stage == stage) &&
                (q.isEmpty() || pagesNormalizeSearch("${d.title} ${d.meaning} ${d.arabic} ${d.location} ${d.stage} ${d.reference}").contains(q))
        }
    }
    val groups = remember(filtered) { filtered.groupBy { it.stage }.toList() }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(
                "তাকবীর থেকে সালাম পর্যন্ত প্রতিটি রুকনে পঠিতব্য আয়াত, তাসবীহ ও দু'আর বিশুদ্ধ আরবি পাঠ এবং প্রামাণ্য বাংলা অর্থ (উচ্চারণহীন বিশুদ্ধ সংকলন)।",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PagesTag("শুরু থেকে শেষ পর্যন্ত", MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("${bn(data.duas.size)}টি দু'আ, সূরা ও যিকির", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        "বিশুদ্ধ আরবি পাঠ ও তার বাংলা অনুবাদ—উচ্চারণহীন প্রামাণ্য সংকলন। কার্ডে চাপ দিলে পূর্ণ পাঠ ও সূত্র খুলবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { pagesCopy(context, fullGuide(data.duas), "নামাজের সকল দু'আ ও অর্থ কপি করা হয়েছে") }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("সব কপি")
                        }
                        Button(onClick = { printGuide(context, filtered) }) {
                            Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("পিডিএফ / প্রিন্ট")
                        }
                    }
                    PagesSearchField(search, { search = it }, "খুঁজুন… (যেমন: সানা, রুকু, সিজদা, কুনূত, ইখলাস)")
                    PagesChipRow((listOf("সব") + data.stages).map { it to it }, stage, { stage = it }, color = { if (it == "সব") null else stageColor(it) })
                }
            }
        }
        groups.forEach { (stageName, list) ->
            item(key = "h-$stageName") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    PagesTag(stageName, stageColor(stageName))
                    HorizontalDivider(Modifier.weight(1f).padding(horizontal = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Text("${bn(list.size)}টি", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(list, key = { it.step }) { d -> DuaCard(d) { activeStep = d.step } }
        }
        if (filtered.isEmpty()) item { PagesEmpty("কোনো দু'আ পাওয়া যায়নি।", "ভিন্ন শব্দ বা ধাপ নির্বাচন করুন।") }
        item {
            SectionCard(onClick = { nav.openSite("/dua") }) {
                Text("দৈনন্দিন জীবনের আরও দোয়া ও যিকির পড়ুন", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    val activeIndex = filtered.indexOfFirst { it.step == activeStep }
    if (activeIndex >= 0) {
        DuaSheet(
            dua = filtered[activeIndex],
            hasPrev = activeIndex > 0,
            hasNext = activeIndex < filtered.size - 1,
            onPrev = { activeStep = filtered[activeIndex - 1].step },
            onNext = { activeStep = filtered[activeIndex + 1].step },
            onDismiss = { activeStep = null },
        )
    }
}

@Composable
private fun DuaCard(d: SalatDua, onClick: () -> Unit) {
    val tone = stageColor(d.stage)
    SectionCard(onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(Modifier.size(32.dp).background(tone, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                    Text(bn(d.step), color = MaterialTheme.colorScheme.surface, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    com.muhasabah.app.ui.common.OwnText(d.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    com.muhasabah.app.ui.common.OwnText(d.location, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                OwnText(d.arabic, style = ArabicStyle.copy(fontSize = 22.sp, lineHeight = 42.sp), color = tone, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
            }
            OwnText(d.meaning, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.muhasabah.app.ui.common.OwnText(d.reference, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("পড়ুন", style = MaterialTheme.typography.labelMedium, color = tone, fontWeight = FontWeight.SemiBold)
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = tone, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DuaSheet(dua: SalatDua, hasPrev: Boolean, hasNext: Boolean, onPrev: () -> Unit, onNext: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val tone = stageColor(dua.stage)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column {
                com.muhasabah.app.ui.common.OwnText("${bn(dua.step)}. ${dua.title}", style = MaterialTheme.typography.titleLarge)
                com.muhasabah.app.ui.common.OwnText("${dua.stage} · ${dua.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(Modifier.fillMaxWidth().background(tone.copy(alpha = 0.1f), MaterialTheme.shapes.large).padding(16.dp)) {
                androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    OwnText(dua.arabic, style = ArabicStyle.copy(fontSize = 28.sp, lineHeight = 56.sp), color = tone, modifier = Modifier.fillMaxWidth())
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("বাংলা অর্থ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                OwnText(dua.meaning, style = MaterialTheme.typography.bodyLarge)
            }
            dua.note?.takeIf { it.isNotBlank() }?.let {
                OwnText(it, Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium).padding(12.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("দলিল:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                PagesTag(dua.reference, MaterialTheme.colorScheme.primary)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onPrev, enabled = hasPrev) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = null)
                    Text("আগেরটি")
                }
                FilledTonalButton(onClick = { pagesCopy(context, plainText(dua), "${dua.title} কপি করা হয়েছে") }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("কপি")
                }
                OutlinedButton(onClick = onNext, enabled = hasNext) {
                    Text("পরেরটি")
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun fullGuide(duas: List<SalatDua>): String {
    val header = "নামাজের প্রয়োজনীয় আরবি ও অর্থ (তাকবীর থেকে সালাম)\nউৎস: আমলনামা\n========================================\n\n"
    return header + duas.joinToString("\n----------------------------------------\n\n") { d ->
        "[ধাপ ${d.step}] ${d.title} (${d.location})\n${d.arabic}\nঅর্থ: ${d.meaning}\nসূত্র: ${d.reference}\n"
    }
}

@Suppress("StaticFieldLeak")
private var printingView: WebView? = null

/** Website "পিডিএফ / প্রিন্ট": the whole (filtered) guide through Android's print / save-as-PDF. */
private fun printGuide(context: Context, duas: List<SalatDua>) {
    fun esc(s: String) = Html.escapeHtml(s)
    val body = duas.joinToString("") { d ->
        "<article><h3>${bn(d.step)}. ${esc(d.title)} <small>(${esc(d.location)})</small></h3>" +
            "<p class='ar' dir='rtl' lang='ar'>${esc(d.arabic)}</p><p>${esc(d.meaning)}</p>" +
            "<p class='ref'>দলিল: ${esc(d.reference)}</p>" + (d.note?.let { "<p class='note'>${esc(it)}</p>" } ?: "") + "</article>"
    }
    val html = """<!doctype html><html><head><meta charset="utf-8"><style>
        body{font-family:sans-serif;color:#000;padding:8px} h1{font-size:22px;margin:0 0 4px} .sub{font-size:13px;margin:0 0 16px}
        article{page-break-inside:avoid;border:1px solid #ddd;margin-bottom:12px;padding:10px;border-radius:6px}
        h3{font-size:15px;margin:0} small{font-weight:normal} .ar{font-size:22px;line-height:2;text-align:right;font-family:serif;margin:8px 0}
        p{font-size:13px;margin:4px 0} .ref{font-size:11px} .note{font-size:11px;font-style:italic}
        </style></head><body><h1>নামাজের গুরুত্বপূর্ণ আরবি ও বাংলা অর্থ</h1><p class="sub">তাকবীরে তাহরীমা থেকে সালাম পর্যন্ত — আমলনামা সংকলন</p>$body</body></html>"""
    val webView = WebView(context)
    printingView = webView // keep a reference until printing starts
    webView.webViewClient = object : WebViewClient() {
        override fun onPageFinished(view: WebView, url: String?) {
            val manager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            manager.print("নামাজের দু'আ ও অর্থ", view.createPrintDocumentAdapter("salat-duas"), PrintAttributes.Builder().build())
        }
    }
    webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
}
