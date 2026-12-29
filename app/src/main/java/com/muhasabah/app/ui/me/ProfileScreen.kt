package com.muhasabah.app.ui.me

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wc
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muhasabah.app.data.site.ME_PROFILE_PATH
import com.muhasabah.app.data.site.MeProfile
import com.muhasabah.app.data.site.meChangeEmail
import com.muhasabah.app.data.site.meChangePassword
import com.muhasabah.app.data.site.meSetGender
import com.muhasabah.app.data.site.meUpdateName
import com.muhasabah.app.data.site.parseMeProfile
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.common.rememberToast
import kotlinx.coroutines.launch
import com.muhasabah.app.ui.theme.palette
import com.muhasabah.app.ui.common.HeroCard

/** The website's /dashboard/profile — প্রোফাইল ও নিরাপত্তা. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeProfileScreen() {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader(Unit, cacheFirst = false) { parseMeProfile(site.page(ME_PROFILE_PATH)) }
    Scaffold(topBar = { AppTopBar("প্রোফাইল ও নিরাপত্তা", subtitle = "নাম, ইমেইল ও পাসওয়ার্ড", onBack = nav::back) }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { profile ->
                PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ProfileHero(profile)
                        if (profile.needsGender) GenderCard(profile, loader.refresh)
                        NameCard(profile, loader.refresh)
                        EmailCard(profile.email, loader.refresh)
                        PasswordCard()
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileHero(p: MeProfile) {
    val pal = palette
    HeroCard(shape = RoundedCornerShape(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(pal.heroGlass)
                    .border(1.dp, pal.onHero.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(p.name.trim().take(1), color = pal.gold, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, color = pal.onHero, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                    listOf(p.roleLabel, p.genderLabel).filter { it.isNotBlank() }.forEach {
                        MeBadge(it, container = pal.heroGlass, content = pal.onHero)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        HeroLine(Icons.Rounded.Email, p.email)
        if (p.joined.isNotBlank()) HeroLine(Icons.Rounded.CalendarMonth, "যোগদান: ${p.joined}")
    }
}

@Composable
private fun HeroLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Icon(icon, contentDescription = null, tint = palette.onHeroMuted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = palette.onHero.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun GenderCard(profile: MeProfile, onDone: () -> Unit) {
    val client = app().http
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<String?>(null) }
    MeCard("আপনি ভাই নাকি বোন?", Icons.Rounded.Wc, "এটি ঠিক না করা পর্যন্ত আপনি শুধু সাধারণ আমলগুলো দেখবেন। একবার নির্ধারণের পর শুধু উস্তাদজি পরিবর্তন করতে পারবেন।") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("MALE" to "পুরুষ", "FEMALE" to "নারী").forEach { (value, label) ->
                OutlinedButton(
                    onClick = {
                        busy = value
                        scope.launch {
                            try {
                                meSetGender(client, profile, value)
                                toast("সংরক্ষিত হয়েছে — এখন আপনার জন্য নির্ধারিত আমল দেখানো হবে।")
                                onDone()
                            } catch (e: Exception) {
                                toast(e.meMessage("দুঃখিত, কোনো একটি সমস্যা হয়েছে।"))
                            } finally { busy = null }
                        }
                    },
                    enabled = busy == null,
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                ) {
                    if (busy == value) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text(label)
                }
            }
        }
    }
}

@Composable
private fun NameCard(profile: MeProfile, onDone: () -> Unit) {
    val client = app().http
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    var name by remember(profile.name) { mutableStateOf(profile.name) }
    var busy by remember { mutableStateOf(false) }
    MeCard("নাম পরিবর্তন", Icons.Rounded.Person) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(100) },
            label = { Text("নাম") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                if (name.trim().length < 2) { toast("নাম কমপক্ষে ২ অক্ষরের হতে হবে।"); return@Button }
                busy = true
                scope.launch {
                    try {
                        meUpdateName(client, profile, name)
                        toast("নাম আপডেট হয়েছে।")
                        onDone()
                    } catch (e: Exception) {
                        toast(e.meMessage("দুঃখিত, কোনো একটি সমস্যা হয়েছে।"))
                    } finally { busy = false }
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary) else Text("সংরক্ষণ") }
    }
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, label: String, hint: String? = null) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        supportingText = hint?.let { { Text(it) } },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = if (visible) "লুকান" else "দেখান")
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun EmailCard(currentEmail: String, onDone: () -> Unit) {
    val site = app().site
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    MeCard("ইমেইল পরিবর্তন", Icons.Rounded.Email, "নতুন ইমেইলই হবে আপনার লগইন ইমেইল। নিশ্চিত করতে বর্তমান পাসওয়ার্ড লাগবে।") {
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                append(com.muhasabah.app.ui.common.Lang.t("বর্তমান ইমেইল: "))
                pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface))
                append(currentEmail)
                pop()
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = it.trim() },
            label = { Text("নতুন ইমেইল") },
            placeholder = { Text("name@example.com") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth(),
        )
        PasswordField(password, { password = it }, "বর্তমান পাসওয়ার্ড", "নিরাপত্তার জন্য প্রয়োজন")
        error?.let { MeAlert(it) }
        Button(
            onClick = {
                error = null
                if (email.isBlank()) { error = "সঠিক ইমেইল দিন।"; return@Button }
                if (password.isEmpty()) { error = "বর্তমান পাসওয়ার্ড দিন।"; return@Button }
                busy = true
                scope.launch {
                    try {
                        val (ok, message) = site.meChangeEmail(email, password)
                        if (!ok) error = message
                        else {
                            email = ""; password = ""
                            toast(message)
                            onDone()
                        }
                    } catch (e: Exception) {
                        error = e.meMessage("ইমেইল পরিবর্তন করা যায়নি। আবার চেষ্টা করুন।")
                    } finally { busy = false }
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            else { Icon(Icons.Rounded.Email, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("ইমেইল পরিবর্তন করুন") }
        }
    }
}

@Composable
private fun PasswordCard() {
    val client = app().http
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    MeCard("পাসওয়ার্ড পরিবর্তন", Icons.Rounded.Key, "পরিবর্তনের পর অন্য সব ডিভাইস থেকে স্বয়ংক্রিয়ভাবে লগআউট হবে।") {
        PasswordField(current, { current = it }, "বর্তমান পাসওয়ার্ড")
        PasswordField(next, { next = it }, "নতুন পাসওয়ার্ড", "কমপক্ষে ৮ অক্ষর")
        PasswordField(confirm, { confirm = it }, "নতুন পাসওয়ার্ড আবার")
        error?.let { MeAlert(it) }
        Button(
            onClick = {
                error = null
                when {
                    current.isEmpty() -> { error = "বর্তমান পাসওয়ার্ড দিন।"; return@Button }
                    next.length < 8 -> { error = "নতুন পাসওয়ার্ড কমপক্ষে ৮ অক্ষরের হতে হবে।"; return@Button }
                    next != confirm -> { error = "নতুন পাসওয়ার্ড দুটি মিলছে না।"; return@Button }
                    next == current -> { error = "নতুন পাসওয়ার্ড বর্তমানটির থেকে আলাদা হতে হবে।"; return@Button }
                }
                busy = true
                scope.launch {
                    try {
                        val result = meChangePassword(client, current, next)
                        if (result != null) error = result
                        else {
                            current = ""; next = ""; confirm = ""
                            toast("পাসওয়ার্ড পরিবর্তন হয়েছে। অন্য সব ডিভাইস থেকে লগআউট করা হয়েছে।")
                        }
                    } catch (e: Exception) {
                        error = e.meMessage("পাসওয়ার্ড পরিবর্তন করা যায়নি। আবার চেষ্টা করুন।")
                    } finally { busy = false }
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            else { Icon(Icons.Rounded.Key, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("পাসওয়ার্ড পরিবর্তন করুন") }
        }
    }
}
