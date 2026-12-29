package com.muhasabah.app.ui.account

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Man
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Woman
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import com.muhasabah.app.ui.common.bounceClick
import com.muhasabah.app.ui.common.softShadow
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
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import com.muhasabah.app.ui.common.Text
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
    val activity = androidx.activity.compose.LocalActivity.current
    val p = com.muhasabah.app.ui.theme.palette

    var tab by rememberSaveable { mutableIntStateOf(0) }
    val name = rememberTextFieldState()
    val email = rememberTextFieldState()
    val password = rememberTextFieldState()
    val confirm = rememberTextFieldState()
    var gender by rememberSaveable { mutableStateOf("") }
    var pending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    // The login that came from the phone's password manager (no need to offer saving it again).
    var fromManager by remember { mutableStateOf<Pair<String, String>?>(null) }
    var askedManager by rememberSaveable { mutableStateOf(false) }

    // Offer the phone's saved login (Google Password Manager / Samsung Pass …) once, when the form is empty.
    LaunchedEffect(Unit) {
        if (askedManager || activity == null || email.text.isNotEmpty()) return@LaunchedEffect
        askedManager = true
        Credentials.load(activity)?.let { (id, pw) ->
            email.setTextAndPlaceCursorAtEnd(id)
            password.setTextAndPlaceCursorAtEnd(pw)
            fromManager = id to pw
        }
    }

    fun submit() {
        error = null
        val register = tab == 1
        val mail = email.text.toString().trim()
        val pw = password.text.toString()
        when {
            register && name.text.isBlank() -> return run { error = "নাম লিখুন।" }
            mail.isBlank() || !mail.contains('@') -> return run { error = "সঠিক ইমেইল লিখুন।" }
            pw.length < 8 -> return run { error = "পাসওয়ার্ড অন্তত ৮ অক্ষরের হতে হবে।" }
            register && gender.isEmpty() -> return run { error = "পুরুষ অথবা মহিলা নির্বাচন করুন।" }
            register && pw != confirm.text.toString() -> return run { error = "দুটি পাসওয়ার্ড মেলেনি।" }
        }
        pending = true
        scope.launch {
            try {
                if (register) auth.signUp(name.text.toString().trim(), mail, pw, gender) else auth.signIn(mail, pw)
                // Ask the phone to remember this login (the system shows its own "Save password?" sheet).
                if (activity != null && fromManager != (mail to pw)) Credentials.save(activity, mail, pw)
                password.clearText()
                confirm.clearText()
                onLoggedIn()
            } catch (e: ApiException) {
                error = e.message
            } finally {
                pending = false
            }
        }
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        com.muhasabah.app.ui.common.HeroCard(padding = 18.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                androidx.compose.foundation.Image(
                    androidx.compose.ui.res.painterResource(com.muhasabah.app.R.drawable.app_logo),
                    contentDescription = null,
                    modifier = Modifier.size(58.dp).clip(RoundedCornerShape(18.dp)),
                )
                Column(Modifier.weight(1f)) {
                    Text(if (tab == 0) "আস্সালামু আলাইকুম" else "স্বাগতম", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = p.onHero)
                    Text(
                        if (tab == 0) "আমলনামা, উস্তাদজির রিভিউ, গ্রুপ ও বার্তা দেখতে প্রবেশ করুন।" else "নতুন অ্যাকাউন্ট খুলে প্রতিদিনের আমল লিখে রাখুন।",
                        style = MaterialTheme.typography.bodyMedium, color = p.onHeroMuted,
                    )
                }
            }
        }

        com.muhasabah.app.ui.common.AppCard {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Segmented(
                    options = listOf("প্রবেশ" to Icons.AutoMirrored.Rounded.Login, "নিবন্ধন" to Icons.Rounded.PersonAdd),
                    selected = tab,
                    onSelect = { tab = it; error = null },
                )
                if (tab == 1) {
                    OutlinedTextField(
                        name,
                        label = { Text("নাম") },
                        leadingIcon = { Icon(Icons.Rounded.Person, null) },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.PersonFullName },
                    )
                }
                OutlinedTextField(
                    email,
                    label = { Text("ইমেইল") },
                    leadingIcon = { Icon(Icons.Rounded.Email, null) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    shape = MaterialTheme.shapes.large,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Username + ContentType.EmailAddress },
                )
                PasswordField(password, "পাসওয়ার্ড", if (tab == 1) ContentType.NewPassword else ContentType.Password, onDone = if (tab == 0) ::submit else null)
                if (tab == 1) {
                    PasswordField(confirm, "পাসওয়ার্ড আবার লিখুন", ContentType.NewPassword, onDone = null)
                    Text("আপনি কে?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GenderCard("পুরুষ", Icons.Rounded.Man, gender == "MALE", Modifier.weight(1f)) { gender = "MALE"; error = null }
                        GenderCard("মহিলা", Icons.Rounded.Woman, gender == "FEMALE", Modifier.weight(1f)) { gender = "FEMALE"; error = null }
                    }
                }
                error?.let {
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.errorContainer).padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(20.dp))
                        Text(it, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Button(
                    onClick = ::submit, enabled = !pending,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                ) {
                    if (pending) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Text(if (tab == 0) "প্রবেশ করুন" else "অ্যাকাউন্ট খুলুন", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                TextButton(onClick = { tab = 1 - tab; error = null }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(if (tab == 0) "অ্যাকাউন্ট নেই? নিবন্ধন করুন" else "আগেই অ্যাকাউন্ট আছে? প্রবেশ করুন")
                }
            }
        }
    }
}

/** Two-way switch where the chosen side is unmistakable: a filled, raised pill slides under it. */
@Composable
private fun Segmented(options: List<Pair<String, androidx.compose.ui.graphics.vector.ImageVector>>, selected: Int, onSelect: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier.fillMaxWidth().height(52.dp).clip(shape).background(cs.surfaceVariant.copy(alpha = 0.7f)).padding(4.dp),
    ) {
        val w = maxWidth / options.size
        val x by animateDpAsState(w * selected, spring(dampingRatio = 0.75f, stiffness = 500f), label = "seg")
        Box(
            Modifier.offset(x = x).width(w).fillMaxHeight()
                .softShadow(shape, 6.dp)
                .clip(shape).background(cs.primary),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, (label, icon) ->
                val on = i == selected
                val color by animateColorAsState(if (on) cs.onPrimary else cs.onSurfaceVariant, label = "segText")
                Row(
                    Modifier.weight(1f).fillMaxHeight().clip(shape)
                        .semantics { this.selected = on; role = Role.Tab }
                        .clickable { onSelect(i) },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(label, color = color, style = MaterialTheme.typography.titleSmall, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}

/** Big tappable gender card: when chosen it fills with the theme colour and shows a check mark. */
@Composable
private fun GenderCard(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    val bg by animateColorAsState(if (selected) cs.primary else cs.surfaceVariant.copy(alpha = 0.5f), label = "gBg")
    val fg by animateColorAsState(if (selected) cs.onPrimary else cs.onSurfaceVariant, label = "gFg")
    val scale by animateFloatAsState(if (selected) 1.03f else 1f, spring(dampingRatio = 0.5f), label = "gScale")
    Box(
        modifier.graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape).background(bg)
            .border(2.dp, if (selected) cs.primary else cs.outlineVariant, shape)
            .semantics { this.selected = selected; role = Role.RadioButton }
            .bounceClick(onClick = onClick)
            .padding(vertical = 14.dp),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(34.dp))
            Text(label, color = fg, style = MaterialTheme.typography.titleMedium, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
        }
        if (selected) {
            Icon(
                Icons.Rounded.CheckCircle, "নির্বাচিত", tint = cs.onPrimary,
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 8.dp).size(20.dp),
            )
        }
    }
}

@Composable
private fun PasswordField(state: TextFieldState, label: String, type: ContentType, onDone: (() -> Unit)?) {
    var show by remember { mutableStateOf(false) }
    OutlinedSecureTextField(
        state,
        label = { Text(label) },
        leadingIcon = { Icon(Icons.Rounded.Lock, null) },
        textObfuscationMode = if (show) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        trailingIcon = {
            IconButton(onClick = { show = !show }) {
                Icon(if (show) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "পাসওয়ার্ড দেখুন")
            }
        },
        shape = MaterialTheme.shapes.large,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = if (onDone != null) ImeAction.Done else ImeAction.Next),
        onKeyboardAction = if (onDone != null) KeyboardActionHandler { onDone() } else null,
        modifier = Modifier.fillMaxWidth().semantics { contentType = type },
    )
}

/** The phone's password manager through Android Credential Manager (save after login, offer on the login form). */
private object Credentials {
    suspend fun load(activity: android.app.Activity): Pair<String, String>? = try {
        val result = androidx.credentials.CredentialManager.create(activity).getCredential(
            activity,
            androidx.credentials.GetCredentialRequest(listOf(androidx.credentials.GetPasswordOption())),
        )
        (result.credential as? androidx.credentials.PasswordCredential)?.let { it.id to it.password }
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        null // none saved, or the user closed the sheet
    }

    suspend fun save(activity: android.app.Activity, id: String, password: String) {
        try {
            androidx.credentials.CredentialManager.create(activity)
                .createCredential(activity, androidx.credentials.CreatePasswordRequest(id, password))
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            android.util.Log.i("Muhasabah", "password not saved: ${e.javaClass.simpleName}")
        }
    }
}
