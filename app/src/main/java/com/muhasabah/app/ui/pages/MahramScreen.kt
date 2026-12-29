package com.muhasabah.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import com.muhasabah.app.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.site.MahramData
import com.muhasabah.app.data.site.PagesAssets
import com.muhasabah.app.data.site.pagesNormalizeSearch
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.theme.palette

private val MAHRAM_STATUSES = listOf(
    "all" to "সব সম্পর্ক",
    "mahram" to "মাহরাম",
    "non-mahram" to "গায়রে মাহরাম",
    "conditional" to "শর্তসাপেক্ষ",
    "spouse" to "স্বামী / স্ত্রী",
)

@Composable
private fun statusColor(status: String): Color = when (status) {
    "mahram" -> palette.success
    "conditional" -> palette.warning
    "spouse" -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** Website /mahram — মাহরাম ও গায়রে মাহরাম. */
@Composable
fun MahramScreen() {
    val navigator = nav()
    val context = LocalContext.current
    val loader = rememberLoader(Unit) { PagesAssets.mahrams(context) }
    Scaffold(topBar = { AppTopBar("মাহরাম ও গায়রে মাহরাম", subtitle = "পরিবার ও সম্পর্ক", onBack = { navigator.back() }) }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { MahramContent(it) }
        }
    }
}

@Composable
private fun MahramContent(data: MahramData) {
    var audience by rememberSaveable { mutableStateOf("men") }
    var status by rememberSaveable { mutableStateOf("all") }
    var query by rememberSaveable { mutableStateOf("") }
    val term = pagesNormalizeSearch(query)
    val relations = data.relations.filter {
        it.audience == audience && (status == "all" || it.status == status) &&
            pagesNormalizeSearch("${it.name} ${it.note} ${it.category}").contains(term)
    }
    val sources = data.sources.associateBy { it.id }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(
                "কাছের মানুষ, ভিন্ন সম্পর্ক। নারী ও পুরুষের জন্য সম্পর্কের তালিকা, প্রয়োজনীয় শর্ত ও দলিল একসঙ্গে।",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Row(
                Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.large)
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), MaterialTheme.shapes.large)
                    .padding(16.dp),
            ) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("সম্পর্ক বুঝি, সীমারেখা জানি", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text(
                        "মাহরাম হলেন যাঁর সঙ্গে বিবাহ স্থায়ীভাবে নিষিদ্ধ। সাময়িক বিবাহ-নিষেধ, একসঙ্গে বড় হওয়া বা পারিবারিক ঘনিষ্ঠতা কাউকে মাহরাম করে না। স্বামী-স্ত্রীর সম্পর্ক আলাদা করে দেখানো হয়েছে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        SegmentedButton(selected = audience == "men", onClick = { audience = "men" }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("পুরুষের জন্য") }
                        SegmentedButton(selected = audience == "women", onClick = { audience = "women" }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("নারীর জন্য") }
                    }
                    PagesSearchField(query, { query = it }, "সম্পর্ক খুঁজুন: খালা, ভাবী, দেবর…")
                    PagesChipRow(MAHRAM_STATUSES, status, { status = it })
                }
            }
        }
        item {
            Text(
                "${bn(relations.size)}টি সম্পর্কের শ্রেণি · ${if (audience == "men") "পুরুষের" else "নারীর"} দৃষ্টিকোণ থেকে",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(relations, key = { it.id }) { r ->
            SectionCard {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.weight(1f))
                        PagesTag(MAHRAM_STATUSES.first { it.first == r.status }.second, statusColor(r.status))
                    }
                    Spacer(Modifier.height(8.dp))
                    com.muhasabah.app.ui.common.OwnText(r.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    com.muhasabah.app.ui.common.OwnText(r.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (r.note.isNotEmpty()) {
                        com.muhasabah.app.ui.common.OwnText(r.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        (sources[r.source]?.label ?: "") + if (r.status == "non-mahram") " · সাধারণ ভিত্তি" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        if (relations.isEmpty()) {
            item { PagesEmpty("কোনো সম্পর্ক মেলেনি।", "অন্য শব্দ বা ধরন বাছুন।") }
        }
        item {
            Column(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.large).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("শর্তগুলো মনে রাখুন", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "দুধসম্পর্কের বয়স, পরিমাণ ও প্রমাণ নিয়ে ফিকহি শর্ত ও মতভেদ আছে। শুধু “দুধভাই” বলা বা একবার দুধ খাওয়ার কথা শোনা থেকে চূড়ান্ত সিদ্ধান্ত নেবেন না। জটিল সম্পর্কের ক্ষেত্রে যোগ্য আলেমের কাছে বিস্তারিত জানিয়ে নিশ্চিত হোন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "এই তালিকা সম্পর্ক চেনার সহায়িকা। মাহরাম হলেও শালীনতা ও ব্যক্তিগত নিরাপত্তার সীমা বজায় থাকে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
