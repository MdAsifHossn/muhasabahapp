package com.muhasabah.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.SessionUser
import com.muhasabah.app.data.site.meSetHideAmalnama
import kotlinx.coroutines.launch
import com.muhasabah.app.ui.theme.heroBrush
import com.muhasabah.app.ui.theme.palette

/**
 * Account menu that slides up from the avatar: dashboard, profile, amalnama privacy, theme, reminders,
 * staff panel and log out — instead of jumping straight to a settings page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountMenuSheet(user: SessionUser, staff: Boolean, admin: Boolean = false, onDismiss: () -> Unit, onOpen: (String) -> Unit, onLogout: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp)) {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(CircleShape).background(heroBrush), contentAlignment = Alignment.Center) {
                    Text(user.name.trim().take(1).ifBlank { "?" }, color = palette.onHero, style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(user.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (user.email.isNotBlank()) Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    if (staff) "উস্তাদ" else if (admin) "অ্যাডমিন" else "সদস্য",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            HorizontalDivider(Modifier.padding(top = 14.dp, bottom = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
            MenuRow(Icons.Rounded.Dashboard, "ড্যাশবোর্ড", "আজকের আমলনামা, নোটিশ ও পরিসংখ্যান") { onOpen("/dashboard") }
            if (staff || admin) MenuRow(Icons.Rounded.AdminPanelSettings, if (staff) "উস্তাদ প্যানেল" else "অ্যাডমিন প্যানেল", "সবার আজকের অবস্থা, খাতা ও রিভিউ") { onOpen("/dashboard/ustad") }
            MenuRow(Icons.Rounded.ManageAccounts, "প্রোফাইল ও নিরাপত্তা", "নাম, ইমেইল ও পাসওয়ার্ড") { onOpen("/dashboard/profile") }
            PrivacyRow()
            MenuRow(Icons.Rounded.Palette, "থিম ও চেহারা", "লাইট, ডার্ক ও ৪২টি রঙের থিম") { onOpen("/dashboard/settings") }
            MenuRow(Icons.Rounded.NotificationsActive, "রিমাইন্ডার", "নামাজ ও নিষিদ্ধ সময়ের নোটিফিকেশন") { onOpen("/dashboard/prayer") }
            HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
            MenuRow(Icons.AutoMirrored.Rounded.Logout, "লগআউট", null, tint = MaterialTheme.colorScheme.error) { confirm = true }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("লগআউট করবেন?") },
            text = { Text("এই ফোন থেকে আপনার অ্যাকাউন্ট বের হয়ে যাবে।") },
            confirmButton = { TextButton(onClick = { confirm = false; onLogout() }) { Text("লগআউট", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("বাতিল") } },
        )
    }
}

/** "আমার আমলনামা গোপন রাখুন" right in the menu: reads the current value from the profile page, flips it with setHideAmalnama. */
@Composable
internal fun PrivacyRow() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val site = app().site
    val prefs = remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    var hidden by remember { mutableStateOf(prefs.getBoolean("hideAmalnama", false)) }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.compose.runtime.LaunchedEffect(Unit) {
        runCatching { com.muhasabah.app.data.site.parseMeProfile(site.page(com.muhasabah.app.data.site.ME_PROFILE_PATH)).hideAmalnama }
            .onSuccess { hidden = it; prefs.edit().putBoolean("hideAmalnama", it).apply() }
        busy = false
    }
    fun toggle(next: Boolean) {
        if (busy) return
        busy = true; error = null
        val before = hidden
        hidden = next
        scope.launch {
            try {
                site.meSetHideAmalnama(next)
                prefs.edit().putBoolean("hideAmalnama", next).apply()
            } catch (e: Exception) {
                hidden = before
                error = "পরিবর্তন করা যায়নি, আবার চেষ্টা করুন।"
            } finally { busy = false }
        }
    }
    val tint = MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().clickable(enabled = !busy) { toggle(!hidden) }.padding(horizontal = 20.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text("আমলনামা গোপন রাখুন", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(
                error ?: if (hidden) "চালু — উস্তাদ/অ্যাডমিন আপনার আমলনামা দেখবেন না" else "বন্ধ — উস্তাদ/অ্যাডমিন দেখে পরামর্শ দিতে পারবেন",
                style = MaterialTheme.typography.bodySmall,
                color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
        androidx.compose.material3.Switch(checked = hidden, onCheckedChange = { toggle(it) }, enabled = !busy)
    }
}

@Composable
private fun MenuRow(icon: ImageVector, title: String, note: String?, tint: Color = MaterialTheme.colorScheme.primary, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = if (note == null) tint else MaterialTheme.colorScheme.onSurface)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (note != null) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
