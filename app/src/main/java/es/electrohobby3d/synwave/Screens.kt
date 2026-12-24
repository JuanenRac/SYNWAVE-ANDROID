// =============================================================================
// SYNWAVE - Screens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Account, updates, backup, help and about.
package es.electrohobby3d.synwave

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

enum class Page { MAIN, ACCOUNT, UPDATES, BACKUP, HELP, ABOUT, STATUS, BROADCAST, PROGRAMME, ALARMS, SETTINGS, SYSTEM }

internal fun noticeText(notice: Notice): Int = when (notice) {
    Notice.CODE_REQUIRED -> R.string.notice_code_required
    Notice.WRONG_LOGIN -> R.string.notice_wrong_login
    Notice.TOO_MANY -> R.string.notice_too_many
    Notice.NO_ACCOUNTS -> R.string.notice_no_accounts
    Notice.UNEXPECTED -> R.string.notice_unexpected
    Notice.EXPIRED -> R.string.notice_expired
    Notice.FORBIDDEN -> R.string.notice_forbidden
    Notice.REFUSED -> R.string.notice_refused
    Notice.UNREACHABLE -> R.string.notice_unreachable
    Notice.CERTIFICATE -> R.string.notice_certificate
    Notice.NO_NETWORK -> R.string.notice_no_network
    Notice.TOO_LARGE -> R.string.notice_too_large
    Notice.UP_TO_DATE -> R.string.notice_up_to_date
    Notice.PLAN_READY -> R.string.notice_plan_ready
    Notice.STARTED -> R.string.notice_started
    Notice.DOWNGRADE -> R.string.failure_downgrade
    Notice.DONE -> R.string.notice_done
    Notice.NOT_OFFERED -> R.string.notice_not_offered
}

/** A field that hides what is typed, with an eye to show it and hide it again. */
@Composable
fun SecretField(value: String, onChange: (String) -> Unit, label: String, hint: String? = null, isError: Boolean = false) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        supportingText = hint?.let { { Text(it) } },
        isError = isError,
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    painterResource(if (visible) R.drawable.ic_eye_off else R.drawable.ic_eye),
                    contentDescription = stringResource(if (visible) R.string.hide_secret else R.string.show_secret),
                )
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun PlainField(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun Confirm(text: String, onYes: () -> Unit, onNo: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNo,
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onYes) { Text(stringResource(R.string.confirm)) } },
        dismissButton = { TextButton(onClick = onNo) { Text(stringResource(R.string.cancel)) } },
    )
}

/** The saved servers: choose one, add one or delete the one in use. */
@Composable
fun ProfileRow(book: ProfileBook, onBook: (ProfileBook) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val unnamed = stringResource(R.string.profile_unnamed)
    fun label(index: Int) = book.profiles[index].name.ifBlank { "$unnamed ${index + 1}" }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            OutlinedButton(onClick = { open = true }) { Text(stringResource(R.string.profile) + ": " + label(book.active)) }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                book.profiles.indices.forEach { index ->
                    DropdownMenuItem(
                        text = { Text((if (index == book.active) "\u2713 " else "") + label(index)) },
                        onClick = {
                            open = false
                            onBook(book.select(index))
                        },
                    )
                }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(enabled = book.profiles.size < PROFILES_MAX, onClick = { onBook(book.add()) }) { Text(stringResource(R.string.profile_new)) }
        TextButton(onClick = { deleting = true }) { Text(stringResource(R.string.profile_delete)) }
    }
    if (deleting) {
        Confirm(stringResource(R.string.profile_delete_confirm, label(book.active)), {
            deleting = false
            onBook(book.remove())
        }, { deleting = false })
    }
}

/** The ways into the other pages. Updates and backup appear only for an account that may use them. */
@Composable
fun Menu(account: AccountController, canRead: Boolean, onOpen: (Page) -> Unit) {
    val rights = account.rights
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val session = account.session
        if (session != null) Text(stringResource(R.string.signed_in_as, session.name, stringResource(roleText(session.role))))
        if (canRead) {
            // An auditor has only the audit, which is on the system page.
            val pages = listOf(
                Page.STATUS to R.string.page_status,
                Page.BROADCAST to R.string.page_broadcast,
                Page.PROGRAMME to R.string.page_programme,
                Page.ALARMS to R.string.page_alarms,
                Page.SETTINGS to R.string.page_settings,
                Page.SYSTEM to R.string.page_system,
            )
            pages.filter { session?.role != AUDITOR || it.first == Page.SYSTEM }.forEach { (page, label) -> OutlinedButton(onClick = { onOpen(page) }) { Text(stringResource(label)) } }
        }
        OutlinedButton(onClick = { onOpen(Page.ACCOUNT) }) { Text(stringResource(if (session == null) R.string.sign_in else R.string.account)) }
        if (Right.SEE_UPDATES in rights) OutlinedButton(onClick = { onOpen(Page.UPDATES) }) { Text(stringResource(R.string.updates)) }
        if (Right.BACKUP in rights) OutlinedButton(onClick = { onOpen(Page.BACKUP) }) { Text(stringResource(R.string.backup)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { onOpen(Page.HELP) }) { Text(stringResource(R.string.help)) }
            TextButton(onClick = { onOpen(Page.ABOUT) }) { Text(stringResource(R.string.about)) }
        }
    }
}

/** Every page but the first one. */
@Composable
fun SubPage(page: Page, account: AccountController, targets: List<Target>, station: StationController, onBack: () -> Unit) {
    val back = {
        account.clearNotice()
        station.clearNotice()
        onBack()
    }
    BackHandler(onBack = back)
    // The stop button is under the scrolling part: always on the broadcast page, and on the others while there is something to stop.
    val stationPage = page in setOf(Page.STATUS, Page.BROADCAST, Page.PROGRAMME, Page.ALARMS, Page.SETTINGS, Page.SYSTEM)
    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SubPageBody(page, account, targets, station, back)
        }
        if (page == Page.BROADCAST || (stationPage && station.air.live)) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) { StopBar(station) }
        }
    }
}

@Composable
private fun SubPageBody(page: Page, account: AccountController, targets: List<Target>, station: StationController, back: () -> Unit) {
    TextButton(onClick = back) { Text(stringResource(R.string.back)) }
    val title = when (page) {
        Page.ACCOUNT -> R.string.account
        Page.UPDATES -> R.string.updates
        Page.BACKUP -> R.string.backup
        Page.HELP -> R.string.help
        Page.STATUS -> R.string.page_status
        Page.BROADCAST -> R.string.page_broadcast
        Page.PROGRAMME -> R.string.page_programme
        Page.ALARMS -> R.string.page_alarms
        Page.SETTINGS -> R.string.page_settings
        Page.SYSTEM -> R.string.page_system
        else -> R.string.about
    }
    Text(stringResource(title), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
    account.notice?.let { Text(stringResource(noticeText(it), account.detail)) }
    if (account.busy) Text(stringResource(R.string.working))
    when (page) {
        Page.ACCOUNT -> AccountPage(account, targets)
        Page.UPDATES -> UpdatesPage(account)
        Page.BACKUP -> BackupPage(account)
        Page.HELP -> HelpPage()
        Page.STATUS, Page.BROADCAST, Page.PROGRAMME, Page.ALARMS, Page.SETTINGS, Page.SYSTEM -> StationPage(page, station)
        else -> AboutPage()
    }
}

@Composable
private fun AccountPage(account: AccountController, targets: List<Target>) {
    val session = account.session
    if (session != null) {
        Text(stringResource(R.string.signed_in_as, session.name, stringResource(roleText(session.role))))
        Text(session.target.base)
        Text(stringResource(if (session.twoFactor) R.string.two_factor_on else R.string.two_factor_off))
        session.recoveryLeft?.let { Text(stringResource(R.string.recovery_codes_left, it)) }
        account.watch?.let { WatchSection(it, session) }
        Button(onClick = account::signOut) { Text(stringResource(R.string.sign_out)) }
        return
    }
    if (targets.isEmpty()) {
        Text(stringResource(R.string.sign_in_needs_server))
        return
    }
    var chosen by remember { mutableStateOf(0) }
    val target = targets[chosen.coerceIn(0, targets.size - 1)]
    val kept = remember(target.base) { account.remembered(target) }
    // Not saveable on purpose: a password never goes into the saved state of the activity.
    var user by remember(target.base) { mutableStateOf(kept?.username.orEmpty()) }
    var password by remember(target.base) { mutableStateOf(kept?.password.orEmpty()) }
    var code by remember(target.base) { mutableStateOf("") }
    var keep by remember(target.base) { mutableStateOf(kept != null) }
    if (targets.size > 1) {
        TextButton(onClick = { chosen = (chosen + 1) % targets.size }) { Text(stringResource(R.string.sign_in_other_path)) }
    }
    Text(target.base)
    PlainField(user, { user = it.take(64) }, stringResource(R.string.user_name))
    SecretField(password, { password = it.take(256) }, stringResource(R.string.password))
    PlainField(code, { code = it.take(64) }, stringResource(R.string.one_time_code))
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(value = keep, role = Role.Checkbox) {
            keep = it
            if (!it) account.forget(target)
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = keep, onCheckedChange = null, modifier = Modifier.padding(12.dp))
        Text(stringResource(R.string.remember_me))
    }
    if (keep) Text(stringResource(R.string.remember_note))
    Button(
        enabled = !account.busy && user.isNotBlank() && password.isNotEmpty(),
        onClick = {
            account.signIn(target, user.trim(), password, code.trim(), keep)
            code = ""
        },
    ) { Text(stringResource(R.string.sign_in)) }
}

private class Picked(val uri: Uri, val name: String, val size: Long)

@Composable
private fun UpdatesPage(account: AccountController) {
    LaunchedEffect(account.session) { account.refreshUpdates() }
    OutlinedButton(enabled = !account.busy, onClick = { account.refreshUpdates() }) { Text(stringResource(R.string.refresh)) }
    val status = account.updates ?: return
    if (!status.enabled || (!status.github && !status.upload)) Text(stringResource(R.string.updates_off))
    if (status.busy) Text(stringResource(R.string.updates_busy))
    val mayInstall = Right.INSTALL_UPDATES in account.rights
    val free = !account.busy && !status.busy
    var restoring by remember { mutableStateOf<Program?>(null) }
    status.programs.forEach { program ->
        Text(stringResource(R.string.program_version, program.id, program.installed ?: "-"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (status.github && Right.CHECK_UPDATES in account.rights) {
                OutlinedButton(enabled = free, onClick = { account.check(program.id) }) { Text(stringResource(R.string.check_github)) }
            }
            if (mayInstall && program.canRestore) {
                OutlinedButton(enabled = free, onClick = { restoring = program }) { Text(stringResource(R.string.roll_back)) }
            }
        }
    }
    restoring?.let { program ->
        Confirm(stringResource(R.string.roll_back_confirm, program.id), {
            restoring = null
            account.rollback(program.id)
        }, { restoring = null })
    }
    var installing by remember { mutableStateOf(false) }
    status.plan?.let { plan ->
        Text(stringResource(R.string.plan, plan.component, plan.current ?: "-", plan.version))
        if (mayInstall && plan.installable) Button(enabled = free, onClick = { installing = true }) { Text(stringResource(R.string.install)) }
        if (!plan.installable) Text(stringResource(R.string.not_installable))
        if (installing) {
            Confirm(stringResource(R.string.install_confirm, plan.component, plan.version), {
                installing = false
                account.install()
            }, { installing = false })
        }
    }
    account.order?.let { order ->
        val again = order.plan?.let { stringResource(R.string.install_again, it.component, it.version) }
            ?: stringResource(R.string.roll_back_again, order.component)
        Confirm(again, { account.confirmOrder() }, { account.dropOrder() })
    }
    status.report?.let { Text(stringResource(R.string.last_update, it)) }
    if (mayInstall && status.upload) PackageUpload(account, free)
}

@Composable
private fun PackageUpload(account: AccountController, free: Boolean) {
    val context = LocalContext.current
    var archive by remember { mutableStateOf<Picked?>(null) }
    var signature by remember { mutableStateOf("") }
    fun picked(uri: Uri): Picked? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
            if (it.moveToFirst()) Picked(uri, it.getString(0).orEmpty(), it.getLong(1)) else null
        }
    }.getOrNull()
    val chooseArchive = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        archive = uri?.let(::picked)
    }
    val chooseSignature = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        signature = uri?.let { chosen ->
            runCatching {
                context.contentResolver.openInputStream(chosen)?.use { input ->
                    val buffer = ByteArray(SIGNATURE_MAX_BYTES + 1)
                    var length = 0
                    while (length < buffer.size) {
                        val read = input.read(buffer, length, buffer.size - length)
                        if (read < 0) break
                        length += read
                    }
                    if (length > SIGNATURE_MAX_BYTES) "" else String(buffer, 0, length, Charsets.UTF_8).trim()
                }
            }.getOrNull()
        }.orEmpty()
    }
    OutlinedButton(onClick = { chooseArchive.launch(arrayOf("*/*")) }) { Text(stringResource(R.string.choose_package)) }
    OutlinedButton(onClick = { chooseSignature.launch(arrayOf("*/*")) }) { Text(stringResource(R.string.choose_signature)) }
    val file = archive ?: return
    Text(file.name)
    val component = componentOfPackage(file.name, SYSTEM_PREFIX)
    if (component == null || file.size <= 0 || file.size > PACKAGE_MAX_BYTES) {
        Text(stringResource(R.string.wrong_package))
        return
    }
    Button(
        enabled = free && signature.isNotEmpty(),
        onClick = {
            val resolver = context.applicationContext.contentResolver
            account.upload(Upload(component, file.name, signature, file.size) { requireNotNull(resolver.openInputStream(file.uri)) })
        },
    ) { Text(stringResource(R.string.upload_package)) }
}

@Composable
private fun BackupPage(account: AccountController) {
    val context = LocalContext.current
    var passphrase by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var saved by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val content = account.backup
        if (uri != null && content != null) {
            saved = runCatching {
                requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(content.toByteArray()) }
            }.isSuccess
            if (saved == true) account.backupSaved()
        }
    }
    Text(stringResource(R.string.backup_note))
    SecretField(passphrase, { passphrase = it.take(256) }, stringResource(R.string.passphrase), stringResource(R.string.passphrase_hint, PASSPHRASE_MIN))
    SecretField(again, { again = it.take(256) }, stringResource(R.string.passphrase_again), isError = again.isNotEmpty() && again != passphrase)
    Button(
        enabled = !account.busy && passphrase.length >= PASSPHRASE_MIN && passphrase == again,
        onClick = {
            saved = null
            account.makeBackup(passphrase)
            passphrase = ""
            again = ""
        },
    ) { Text(stringResource(R.string.make_backup)) }
    if (account.backup != null) {
        Button(onClick = { save.launch("$SYSTEM_PREFIX-backup.json") }) { Text(stringResource(R.string.save_backup)) }
    }
    saved?.let { Text(stringResource(if (it) R.string.backup_saved else R.string.backup_not_saved)) }
}

@Composable
private fun HelpPage() {
    listOf(R.string.help_connect, R.string.help_sign_in, R.string.help_roles, R.string.help_updates, R.string.help_backup, R.string.help_station, R.string.help_rf)
        .forEach { Text(stringResource(it), modifier = Modifier.fillMaxWidth()) }
}

@Composable
private fun AboutPage() {
    val context = LocalContext.current
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }
    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
    Text(stringResource(R.string.about_version, version))
    Text("JuanenRac (Electro Hobby 3D)")
    Text("GPL-3.0-or-later")
    Text(stringResource(R.string.about_text))
}
