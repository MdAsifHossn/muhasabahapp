package com.muhasabah.app.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.ApiException
import com.muhasabah.app.data.SessionUser
import com.muhasabah.app.ui.common.ErrorView
import com.muhasabah.app.ui.common.LoadingView
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import kotlinx.coroutines.launch

private sealed interface AccountState {
    data object Checking : AccountState
    data object LoggedOut : AccountState
    data class LoggedIn(val user: SessionUser) : AccountState
    data object Offline : AccountState
}

/**
 * Amalnama tab: native login / sign-up; once logged in, the native dashboard.
 */
@Composable
fun AccountScreen() {
    val auth = app().auth
    // Show the last known user at once (no spinner when switching tabs); re-check in the background.
    var state by remember { mutableStateOf<AccountState>(auth.cachedUser?.let { AccountState.LoggedIn(it) } ?: AccountState.Checking) }
    var check by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(check) {
        if (state !is AccountState.LoggedIn) state = AccountState.Checking
        state = try {
            auth.session()?.let { AccountState.LoggedIn(it) } ?: AccountState.LoggedOut
        } catch (e: ApiException) {
            // Offline: keep showing the dashboard if we were logged in (the WebView shows its own offline screen).
            (state as? AccountState.LoggedIn) ?: AccountState.Offline
        }
        auth.cachedUser = (state as? AccountState.LoggedIn)?.user
    }

    when (val s = state) {
        AccountState.Checking -> LoadingView()
        AccountState.Offline -> ErrorView("", offline = true, onRetry = { check++ })
        AccountState.LoggedOut -> LoginScreen(onLoggedIn = { check++ })
        is AccountState.LoggedIn -> com.muhasabah.app.ui.dashboard.DashboardHomeScreen(s.user, onLogout = {
            scope.launch {
                auth.signOut()
                auth.cachedUser = null
                com.muhasabah.app.data.AppRole.clear(context)
                state = AccountState.LoggedOut
            }
        })
    }
}

@Composable
private fun LoginScreen(onLoggedIn: () -> Unit) {
    val auth = app().auth
    val scope = rememberCoroutineScope()
    // Lets Google Password Manager / the phone's autofill service offer to save and fill the login.
    val autofill = androidx.compose.ui.platform.LocalAutofillManager.current

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var gender by rememberSaveable { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit() {
        error = null
        val register = tab == 1
        when {
            register && name.isBlank() -> return run { error = "নাম লিখুন।" }
            email.isBlank() || !email.contains('@') -> return run { error = "সঠিক ইমেইল লিখুন।" }
            password.length < 8 -> return run { error = "পাসওয়ার্ড অন্তত ৮ অক্ষরের হতে হবে।" }
            register && gender.isEmpty() -> return run { error = "পুরুষ অথবা মহিলা নির্বাচন করুন।" }
            register && password != confirm -> return run { error = "দুটি পাসওয়ার্ড মেলেনি।" }
        }
        pending = true
        scope.launch {
            try {
                if (register) auth.signUp(name.trim(), email.trim(), password, gender) else auth.signIn(email.trim(), password)
                autofill?.commit()
                password = ""
                confirm = ""
                onLoggedIn()
            } catch (e: ApiException) {
                error = e.message
            } finally {
                pending = false
            }
        }
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Text("আমলনামা", style = MaterialTheme.typography.headlineMedium)
        Text(
            "প্রতিদিনের আমলনামা, উস্তাদজির রিভিউ, গ্রুপ ও মেসেজ দেখতে প্রবেশ করুন।",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SecondaryTabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0; error = null }, text = { Text("প্রবেশ") })
                    Tab(selected = tab == 1, onClick = { tab = 1; error = null }, text = { Text("নিবন্ধন") })
                }
                if (tab == 1) {
                    OutlinedTextField(name, { name = it }, label = { Text("নাম") }, singleLine = true, modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.PersonFullName })
                }
                OutlinedTextField(
                    email, { email = it },
                    label = { Text("ইমেইল") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Username + ContentType.EmailAddress },
                )
                OutlinedTextField(
                    password, { password = it },
                    label = { Text("পাসওয়ার্ড") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "পাসওয়ার্ড দেখুন")
                        }
                    },
                    modifier = Modifier.fillMaxWidth().semantics { contentType = if (tab == 1) ContentType.NewPassword else ContentType.Password },
                )
                if (tab == 1) {
                    OutlinedTextField(
                        confirm, { confirm = it },
                        label = { Text("পাসওয়ার্ড আবার লিখুন") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.NewPassword },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("লিঙ্গ:", style = MaterialTheme.typography.bodyMedium)
                        FilterChip(selected = gender == "MALE", onClick = { gender = "MALE" }, label = { Text("পুরুষ") })
                        FilterChip(selected = gender == "FEMALE", onClick = { gender = "FEMALE" }, label = { Text("মহিলা") })
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                Button(onClick = ::submit, enabled = !pending, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    if (pending) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Text(if (tab == 0) "প্রবেশ করুন" else "নিবন্ধন করুন")
                    }
                }
            }
        }
    }
}
