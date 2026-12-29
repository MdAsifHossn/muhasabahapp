package com.muhasabah.app.ui.names

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import com.muhasabah.app.ui.common.Lang
import com.muhasabah.app.ui.common.OwnText
import com.muhasabah.app.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muhasabah.app.data.AllahName
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.quran.NumberBadge
import com.muhasabah.app.ui.theme.ArabicStyle

@Composable
fun NamesScreen(onBack: () -> Unit) {
    val catalog = app().catalog
    val loader = rememberLoader(Unit) { catalog.names() }
    var query by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf(-1) }

    Scaffold(topBar = { AppTopBar("আল্লাহর ৯৯ নাম", subtitle = "আসমাউল হুসনা · অর্থ ও ব্যাখ্যা", onBack = onBack) }) { padding ->
        Box(Modifier.padding(padding)) {
            LoadContent(loader) { names ->
                val q = query.trim().lowercase()
                val shown = if (q.isEmpty()) names else names.filter {
                    it.bangla.lowercase().contains(q) || it.meaning.lowercase().contains(q) || it.transliteration.lowercase().contains(q)
                }
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            placeholder = { Text("নাম বা অর্থ খুঁজুন…") },
                            shape = MaterialTheme.shapes.medium,
                        )
                    }
                    items(shown, key = { it.id }) { name ->
                        NameCard(name, expanded = open == name.id) { open = if (open == name.id) -1 else name.id }
                    }
                }
            }
        }
    }
}

@Composable
private fun NameCard(name: AllahName, expanded: Boolean, onClick: () -> Unit) {
    SectionCard(Modifier.animateContentSize(), onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NumberBadge(name.id)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    OwnText(name.bangla, style = MaterialTheme.typography.titleMedium)
                    OwnText(name.meaning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OwnText(name.arabic, style = ArabicStyle.copy(fontSize = 24.sp, lineHeight = 36.sp), color = MaterialTheme.colorScheme.primary)
            }
            if (expanded) {
                if (name.explanation.isNotBlank()) com.muhasabah.app.ui.common.OwnText(name.explanation, style = MaterialTheme.typography.bodyMedium)
                if (name.reflection.isNotBlank()) {
                    OwnText("${Lang.t("আমলের শিক্ষা:")} ${name.reflection}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
                name.evidence?.label?.takeIf { it.isNotBlank() }?.let {
                    Text("দলিল: $it", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
