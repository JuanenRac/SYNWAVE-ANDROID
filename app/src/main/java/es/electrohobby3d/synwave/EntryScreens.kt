// =============================================================================
// SYNWAVE - EntryScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The screens around the application: the splash, the sign-in and the account box.
package es.electrohobby3d.synwave

import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.Surface
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import kotlinx.coroutines.delay

/** The official mark, the same picture as the icon of the application. */
@Composable
fun SynwaveLogo(size: Int) {
    Image(painterResource(R.drawable.ic_logo), contentDescription = null, modifier = Modifier.size(size.dp))
}

/** The first second: the mark appears over the application, which is already at work underneath. */
@Composable
fun SynwaveSplash(onDone: () -> Unit) {
    val appear = remember { Animatable(0f) }
    val leave = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        appear.animateTo(1f, tween(400))
        delay(300)
        leave.animateTo(0f, tween(250))
        onDone()
    }
    Box(Modifier.fillMaxSize().alpha(leave.value).background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        Column(Modifier.scale(0.85f + 0.15f * appear.value), horizontalAlignment = Alignment.CenterHorizontally) {
            SynwaveLogo(128)
            Spacer(Modifier.height(20.dp))
            Text("SYNWAVE", fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = 6.sp, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.tagline), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** While the session kept from the last time is tried: the sign-in is not shown for a moment and then taken away. */
@Composable
fun RestoringScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SynwaveLogo(72)
            CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
            Text(stringResource(R.string.restoring))
        }
    }
}

/**
 * The sign-in: where the transmitter is, the user and the password, and the one-time code when the account asks for it.
 * Reading without an account stays possible, with a token or with none.
 */
@Composable
fun LoginScreen(view: LinkView, book: ProfileBook, account: AccountController, localNetworkDenied: Boolean, onBook: (ProfileBook) -> Unit, onBrowse: () -> Unit) {
    val saved = settingsOf(book.current)
    var ethernet by rememberSaveable(book.active, book.profiles.size) { mutableStateOf(saved.ethernetAddress) }
    var screenWifi by rememberSaveable(book.active, book.profiles.size) { mutableStateOf(saved.screenWifiAddress) }
    var fingerprint by rememberSaveable(book.active, book.profiles.size) { mutableStateOf(saved.fingerprint) }
    var browsing by rememberSaveable { mutableStateOf(false) }
    var about by rememberSaveable { mutableStateOf(false) }
    var firstUser by rememberSaveable { mutableStateOf(false) }
    var other by remember(book.active) { mutableStateOf(false) }

    val typed = ServerSettings(ethernet.trim(), screenWifi.trim(), fingerprint.trim(), saved.choice)
    val places = endpoints(typed).map(::targetOf)
    // The address that last answered, unless the other one is asked for.
    val answered = places.indexOfFirst { it.network == view.path?.name }.coerceAtLeast(0)
    val target = if (places.isEmpty()) null else places[(answered + if (other) 1 else 0) % places.size]
    val kept = remember(target?.base) { target?.let(account::remembered) }
    // Not saveable on purpose: a password and a token never go into the saved state of the activity.
    var user by remember(target?.base) { mutableStateOf(kept?.username.orEmpty()) }
    var password by remember(target?.base) { mutableStateOf(kept?.password.orEmpty()) }
    var keep by remember(target?.base) { mutableStateOf(kept != null) }
    var token by remember { mutableStateOf(SessionToken.value) }
    var code by remember(target?.base) { mutableStateOf("") }
    var codeStep by remember(target?.base) { mutableStateOf(false) }
    if (account.notice == Notice.CODE_REQUIRED) codeStep = true

    val ethernetWrong = ethernet.isNotBlank() && parseAddress(ethernet) == null
    val screenWifiWrong = screenWifi.isNotBlank() && parseAddress(screenWifi) == null
    val fingerprintWrong = fingerprint.isNotBlank() && parseFingerprint(fingerprint) == null
    val tokenWrong = token.isNotBlank() && !isToken(token.trim())
    val wrong = ethernetWrong || screenWifiWrong || fingerprintWrong
    val plain = listOf(ethernet, screenWifi).mapNotNull(::parseAddress).filter { !it.secure }

    /** The addresses typed become the ones of the server in use, as the page of the server would save them. */
    fun keepServer() = onBook(book.update(profileOf(book.current.name, typed)))

    fun signIn() {
        val to = target ?: return
        keepServer()
        account.signIn(to, user.trim(), password, code.trim(), keep)
        code = ""
    }

    if (firstUser) {
        AlertDialog(
            onDismissRequest = { firstUser = false },
            confirmButton = { TextButton(onClick = { firstUser = false }) { Text(stringResource(R.string.close)) } },
            title = { Text(stringResource(R.string.no_user_yet)) },
            text = { Text(stringResource(R.string.help_first_user), modifier = Modifier.verticalScroll(rememberScrollState())) },
        )
    }
    if (about) {
        AlertDialog(
            onDismissRequest = { about = false },
            confirmButton = { TextButton(onClick = { about = false }) { Text(stringResource(R.string.close)) } },
            title = { Text(stringResource(R.string.about)) },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) { AboutPage() } },
        )
    }

    // The same way in as the other applications of the family: the mark on a soft gradient and the fields on one card.
    val glow = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f).compositeOver(MaterialTheme.colorScheme.background)
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(glow, MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background)))
            .safeDrawingPadding().imePadding(),
    ) {
        IconButton(onClick = { about = true }, modifier = Modifier.align(Alignment.TopEnd)) {
            Icon(Icons.Filled.Info, contentDescription = stringResource(R.string.about))
        }
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SynwaveLogo(84)
            Text("SYNWAVE", fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 5.sp, color = MaterialTheme.colorScheme.onBackground)
            Text(stringResource(R.string.tagline), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth(),
            ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ConnectionCard(view, localNetworkDenied)

            if (codeStep && !browsing) {
                Text(stringResource(R.string.two_factor_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.one_time_code), textAlign = TextAlign.Center)
                PlainField(code, { code = it.take(64) }, stringResource(R.string.code))
                Button(enabled = !account.busy && code.isNotBlank(), onClick = ::signIn, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.sign_in))
                }
                TextButton(onClick = {
                    codeStep = false
                    code = ""
                    account.clearNotice()
                }) { Text(stringResource(R.string.back)) }
            } else {
                if (book.profiles.size > 1) {
                    Text(stringResource(R.string.saved_servers), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    val unnamed = stringResource(R.string.profile_unnamed)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        book.profiles.forEachIndexed { index, profile ->
                            FilterChip(
                                selected = index == book.active, enabled = !account.busy, onClick = { onBook(book.select(index)) },
                                label = { Text(profile.name.ifBlank { "$unnamed ${index + 1}" }, maxLines = 1) },
                            )
                        }
                    }
                }
                AddressField(ethernet, { ethernet = it }, R.string.ethernet_address, ethernetWrong, R.string.address_wrong)
                AddressField(screenWifi, { screenWifi = it }, R.string.screen_wifi_address, screenWifiWrong, R.string.address_wrong)
                AddressField(fingerprint, { fingerprint = it }, R.string.fingerprint, fingerprintWrong, R.string.fingerprint_wrong)
                if (parseAddress(screenWifi)?.secure == true && fingerprint.isBlank()) Text(stringResource(R.string.fingerprint_needed))
                if (plain.isNotEmpty()) Text(stringResource(if (fingerprint.isBlank()) R.string.plain_http_warning else R.string.plain_http_fingerprint), color = MaterialTheme.colorScheme.error)
                if (places.size > 1) TextButton(onClick = { other = !other }) { Text(stringResource(R.string.sign_in_other_path)) }

                if (browsing) {
                    SecretField(token, { token = it }, stringResource(R.string.token), stringResource(if (tokenWrong) R.string.token_wrong else R.string.token_hint), tokenWrong)
                    Button(
                        enabled = !wrong && !tokenWrong && places.isNotEmpty(),
                        onClick = {
                            SessionToken.value = token.trim()
                            keepServer()
                            onBrowse()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) { Text(stringResource(R.string.connect)) }
                } else {
                    PlainField(user, { user = it.take(64) }, stringResource(R.string.user_name), Icons.Filled.Person)
                    SecretField(password, { password = it.take(256) }, stringResource(R.string.password), leading = Icons.Filled.Lock)
                    Row(
                        modifier = Modifier.fillMaxWidth().toggleable(value = keep, role = Role.Checkbox) {
                            keep = it
                            if (!it) target?.let(account::forget)
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = keep, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                        Text(stringResource(R.string.remember_me))
                    }
                    Button(
                        enabled = !account.busy && !wrong && target != null && user.isNotBlank() && password.isNotEmpty(),
                        onClick = ::signIn,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (account.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.sign_in), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
            account.notice?.takeIf { it != Notice.CODE_REQUIRED }?.let {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                    Text(stringResource(noticeText(it), account.detail), color = MaterialTheme.colorScheme.error)
                }
            }
            }
            }
            if (!codeStep) {
                TextButton(onClick = {
                    browsing = !browsing
                    account.clearNotice()
                }) { Text(stringResource(if (browsing) R.string.browse_off else R.string.browse_on)) }
                TextButton(onClick = { firstUser = true }) { Text(stringResource(R.string.no_user_yet)) }
                Text(
                    stringResource(if (keep) R.string.remember_note else R.string.session_note),
                    fontSize = 12.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Who is signed in and where; the sign-out is here. Without an account it leads to the sign-in. */
@Composable
fun ProfileDialog(account: AccountController, onSignIn: () -> Unit, onDismiss: () -> Unit) {
    val session = account.session
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
        title = { Text(stringResource(R.string.account)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (session == null) {
                    Text(stringResource(R.string.reading_only))
                    Button(onClick = onSignIn, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.sign_in)) }
                } else {
                    Text(stringResource(R.string.signed_in_as, session.name, stringResource(roleText(session.role))))
                    Text(session.target.base)
                    Text(stringResource(if (session.twoFactor) R.string.two_factor_on else R.string.two_factor_off))
                    session.recoveryLeft?.let { Text(stringResource(R.string.recovery_codes_left, it)) }
                    account.watch?.let { WatchSection(it, session) }
                    Button(
                        onClick = {
                            onDismiss()
                            account.signOut()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.sign_out)) }
                }
            }
        },
    )
}
