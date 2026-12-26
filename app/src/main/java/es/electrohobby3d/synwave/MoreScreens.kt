// =============================================================================
// SYNWAVE - Screens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The pages behind the bar at the bottom: the list of the last one, updates, backup, help and about.
package es.electrohobby3d.synwave

import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import es.electrohobby3d.synwave.model.Feature
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/** The first six are on the bar at the bottom; the rest open from the last of them. */
enum class Page { STATUS, BROADCAST, STATIONS, PROGRAMME, ALARMS, MORE, SPECTRUM, SERVER, SETTINGS, SYSTEM, UPDATES, BACKUP, HELP, ABOUT, HISTORY, CHECKS, NODES, APP, RDS, POWER, RECEPTION, SERVER_CONFIG, SYNC, NETWORK, NOTICES, CONTINUITY, RECORDER, ROLES, MUX }

internal val STATION_PAGES = setOf(Page.STATUS, Page.BROADCAST, Page.PROGRAMME, Page.ALARMS, Page.SETTINGS, Page.SYSTEM, Page.STATIONS, Page.SYNC)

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

@Composable
fun PlainField(value: String, onChange: (String) -> Unit, label: String, leading: ImageVector? = null) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        leadingIcon = leading?.let { { Icon(it, contentDescription = null) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun Confirm(text: String, onYes: () -> Unit, onNo: () -> Unit, sensitive: Boolean = true) {
    val gate = LocalLockGate.current
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf(false) }
    val title = stringResource(R.string.lock_prompt_title)
    val subtitle = stringResource(R.string.lock_prompt_order)
    // Gone with its question, an order is not sent: the phone's answer is waited for inside the dialog.
    val yes: () -> Unit = {
        if (!sensitive || gate == null) {
            onYes()
        } else if (!asking) {
            asking = true
            scope.launch {
                val allowed = gate.allow(title, subtitle)
                asking = false
                if (allowed) onYes()
            }
        }
    }
    AlertDialog(
        onDismissRequest = onNo,
        text = { QuestionBody(text, onNo) },
        confirmButton = { TextButton(onClick = yes) { Text(stringResource(R.string.confirm)) } },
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

/** The title of a page. */
internal fun pageTitle(page: Page): Int = when (page) {
    Page.STATUS -> R.string.page_status
    Page.BROADCAST -> R.string.page_broadcast
    Page.STATIONS -> R.string.page_stations
    Page.PROGRAMME -> R.string.page_programme
    Page.ALARMS -> R.string.page_alarms
    Page.MORE -> R.string.more
    Page.SPECTRUM -> R.string.page_spectrum
    Page.SERVER -> R.string.server_page
    Page.SETTINGS -> R.string.page_settings
    Page.SYSTEM -> R.string.page_system
    Page.UPDATES -> R.string.updates
    Page.BACKUP -> R.string.backup
    Page.HELP -> R.string.help
    Page.ABOUT -> R.string.about
    Page.HISTORY -> R.string.page_history
    Page.CHECKS -> R.string.page_checks
    Page.NODES -> R.string.feature_nodes
    Page.APP -> R.string.page_app
    Page.RDS -> R.string.page_rds
    Page.POWER -> R.string.page_power
    Page.RECEPTION -> R.string.page_reception
    Page.SERVER_CONFIG -> R.string.page_server_config
    Page.SYNC -> R.string.page_sync
    Page.NETWORK -> R.string.page_network
    Page.NOTICES -> R.string.page_notices
    Page.CONTINUITY -> R.string.page_continuity
    Page.RECORDER -> R.string.page_recorder
    Page.ROLES -> R.string.page_roles
    Page.MUX -> R.string.page_mux
}

/** The last page of the bar. Updates and backup appear only for an account that may use them. */
@Composable
fun MorePage(account: AccountController, canRead: Boolean, theme: String, onTheme: (String) -> Unit, onOpen: (Page) -> Unit, onAccount: () -> Unit) {
    val rights = account.rights
    val auditor = account.session?.role == AUDITOR
    val reads = canRead && !auditor
    val history = featureOn(Feature.HISTORY) || featureOn(Feature.REPORT)
    val monitoring = buildList {
        if (reads) {
            add(Page.SPECTRUM)
            if (history) add(Page.HISTORY)
            if (featureOn(Feature.CHECKS)) add(Page.CHECKS)
            if (featureOn(Feature.NODES)) add(Page.NODES)
            if (featureOn(Feature.CONTINUITY)) add(Page.CONTINUITY)
            if (featureOn(Feature.RECORDER)) add(Page.RECORDER)
            if (featureOn(Feature.MUX)) add(Page.MUX)
        }
    }
    val stationPages = buildList {
        add(Page.SERVER)
        if (reads) add(Page.SETTINGS)
        if (reads && featureOn(Feature.RDS_EDIT)) add(Page.RDS)
        if (reads && featureOn(Feature.POWER_TIMETABLE)) add(Page.POWER)
        if (reads) add(Page.RECEPTION)
        if (reads && featureOn(Feature.SYNC)) add(Page.SYNC)
        if (reads && featureOn(Feature.NETWORK)) add(Page.NETWORK)
        if (reads && featureOn(Feature.NOTICES)) add(Page.NOTICES)
        // The server gives its configuration to an administrator only.
        if (reads && account.session?.role == ADMINISTRATOR) add(Page.SERVER_CONFIG)
        if (reads && account.session?.role == ADMINISTRATOR && featureOn(Feature.ROLES)) add(Page.ROLES)
        if (canRead) add(Page.SYSTEM)
        if (Right.SEE_UPDATES in rights) add(Page.UPDATES)
        if (Right.BACKUP in rights) add(Page.BACKUP)
    }
    val unit = LocalUnit.current
    MenuTile(Icons.Filled.Person, stringResource(R.string.account), Modifier.fillMaxWidth(), onAccount)
    listOf(
        R.string.group_monitoring to monitoring,
        R.string.group_station to stationPages,
        R.string.group_app to listOf(Page.APP, Page.HELP, Page.ABOUT),
    ).map { (title, pages) -> title to pages.filter { pageShown(unit, it) } }.filter { it.second.isNotEmpty() }.forEach { (title, pages) ->
        Heading(stringResource(title))
        Pairs(pages) { page, place -> MenuTile(pageIcon(page), stringResource(pageTitle(page)), place) { onOpen(page) } }
    }
    ThemePicker(theme, onTheme)
}

/** What a page that is not the list, the status or the server shows under its title. */
@Composable
fun PageBody(page: Page, account: AccountController, station: StationController) {
    account.notice?.let { Text(stringResource(noticeText(it), account.detail)) }
    if (account.busy) Text(stringResource(R.string.working))
    when (page) {
        Page.UPDATES -> UpdatesPage(account)
        Page.BACKUP -> BackupPage(account)
        Page.HELP -> HelpPage()
        Page.ABOUT -> AboutPage()
        else -> StationPage(page, station)
    }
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
        SettingsCard(stringResource(R.string.program_version, program.id, program.installed ?: "-"), Icons.Filled.SystemUpdate) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (status.github && Right.CHECK_UPDATES in account.rights) {
                    OutlinedButton(enabled = free, onClick = { account.check(program.id) }) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" " + stringResource(R.string.check_github))
                    }
                }
                if (mayInstall && program.canRestore) {
                    OutlinedButton(enabled = free, onClick = { restoring = program }) {
                        Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" " + stringResource(R.string.roll_back))
                    }
                }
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
    status.scheduled?.let { ScheduledCard(account, it, free) }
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
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StateTile(Icons.Filled.Lock, stringResource(R.string.passphrase), "1", if (account.backup != null) Tone.GOOD else Tone.IDLE, Modifier.weight(1f))
        StateTile(Icons.Filled.Backup, stringResource(R.string.make_backup), "2", if (account.backup != null) Tone.GOOD else Tone.IDLE, Modifier.weight(1f))
        StateTile(Icons.Filled.Save, stringResource(R.string.save_backup), "3", if (saved == true) Tone.GOOD else Tone.IDLE, Modifier.weight(1f))
    }
    Text(stringResource(R.string.backup_note), style = MaterialTheme.typography.bodySmall)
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

private class HelpTopic(val icon: ImageVector, val title: Int, val words: Int)

private val HELP_TOPICS = listOf(
    HelpTopic(Icons.Filled.Person, R.string.account, R.string.help_first_user),
    HelpTopic(Icons.Filled.Link, R.string.server_page, R.string.help_connect),
    HelpTopic(Icons.Filled.Login, R.string.sign_in, R.string.help_sign_in),
    HelpTopic(Icons.Filled.AdminPanelSettings, R.string.page_roles, R.string.help_roles),
    HelpTopic(Icons.Filled.SystemUpdate, R.string.updates, R.string.help_updates),
    HelpTopic(Icons.Filled.Backup, R.string.backup, R.string.help_backup),
    HelpTopic(Icons.Filled.Home, R.string.page_status, R.string.help_station),
    HelpTopic(Icons.Filled.Radio, R.string.page_stations, R.string.help_coding),
    HelpTopic(Icons.Filled.Tune, R.string.page_server_config, R.string.help_server_config),
    HelpTopic(Icons.Filled.Lan, R.string.page_network, R.string.help_link),
    HelpTopic(Icons.Filled.Warning, R.string.page_alarms, R.string.help_safety),
    HelpTopic(Icons.Filled.SettingsInputAntenna, R.string.page_broadcast, R.string.help_rf),
    HelpTopic(Icons.Filled.Inventory2, R.string.page_recorder, R.string.help_equipment),
    HelpTopic(Icons.Filled.Hub, R.string.page_mux, R.string.help_mux),
)

/** One card for each topic with its icon; its words open with a touch. */
@Composable
private fun HelpPage() {
    var open by rememberSaveable { mutableStateOf(-1) }
    HELP_TOPICS.forEachIndexed { index, topic ->
        val shown = open == index
        Raised(Modifier.fillMaxWidth(), onClick = { open = if (shown) -1 else index }) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconBadge(topic.icon, size = 36.dp)
                    Text(stringResource(topic.title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Icon(if (shown) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
                }
                if (shown) Text(stringResource(topic.words))
            }
        }
    }
}

@Composable
fun AboutPage() {
    val context = LocalContext.current
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }
    SynwaveLogo(96)
    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StateTile(Icons.Filled.Info, stringResource(R.string.about), stringResource(R.string.about_version, version), Tone.IDLE, Modifier.weight(1f))
        StateTile(Icons.Filled.Gavel, "GPL-3.0-or-later", "JuanenRac (Electro Hobby 3D)", Tone.IDLE, Modifier.weight(1f))
    }
    SettingsCard(stringResource(R.string.app_name), Icons.Filled.Code) { Text(stringResource(R.string.about_text)) }
}
