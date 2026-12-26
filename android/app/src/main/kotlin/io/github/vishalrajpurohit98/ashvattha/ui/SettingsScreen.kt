package io.github.vishalrajpurohit98.ashvattha.ui

import java.time.format.FormatStyle
import java.time.format.DateTimeFormatter
import java.time.LocalTime
import io.github.vishalrajpurohit98.ashvattha.Reminder
import io.github.vishalrajpurohit98.ashvattha.DailyWidget
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.selection.toggleable
import android.os.Build
import android.Manifest
import android.content.ClipData
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.vishalrajpurohit98.ashvattha.AppModel
import io.github.vishalrajpurohit98.ashvattha.Backup
import io.github.vishalrajpurohit98.ashvattha.BadBackup
import io.github.vishalrajpurohit98.ashvattha.Progress
import io.github.vishalrajpurohit98.ashvattha.Provider
import io.github.vishalrajpurohit98.ashvattha.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

private suspend fun write(c: Context, to: Uri, text: String) = withContext(Dispatchers.IO) {
    try { (c.contentResolver.openOutputStream(to, "wt") ?: throw IOException()).use { it.write(text.toByteArray()) }; true } catch (e: IOException) { false } catch (e: SecurityException) { false }
}
private suspend fun read(c: Context, from: Uri): String? = withContext(Dispatchers.IO) {
    try { (c.contentResolver.openInputStream(from) ?: throw IOException()).use { s -> s.readNBytesCompat(20_000_000) } } catch (e: IOException) { null } catch (e: SecurityException) { null }
}
/** Reads at most [max] bytes. A longer file is not a backup from this app. */
private fun java.io.InputStream.readNBytesCompat(max: Int): String {
    val out = java.io.ByteArrayOutputStream(); val part = ByteArray(65536)
    while (true) { val n = read(part); if (n < 0) return out.toString("UTF-8"); out.write(part, 0, n); if (out.size() > max) throw IOException() }
}

/** With a [note], the section starts closed and shows only the note. */
@Composable
private fun Section(title: String, note: String? = null, content: @Composable () -> Unit) {
    var open by rememberSaveable { mutableStateOf(note == null) }
    Column(Modifier.fillMaxWidth().clip(Round).background(tones.surface).padding(20.dp), Arrangement.spacedBy(12.dp)) {
        if (note == null) Heading(title) else Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = if (open) "Close" else "Open") { open = !open }) {
            Heading(title); if (!open) Text(note, color = tones.soft, style = Type.label)
        }
        if (open) content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(m: AppModel, p: Progress, onlyAi: Boolean, back: () -> Unit, go: (String) -> Unit) {
    val context = LocalContext.current; val scope = rememberCoroutineScope(); val clip = LocalClipboard.current; val links = LocalUriHandler.current
    var found by remember { mutableStateOf<Backup?>(null) }; var message by remember { mutableStateOf("") }; var paste by remember { mutableStateOf("") }
    fun check(t: String) {
        found = null; message = ""
        if (t.isBlank()) return
        try { val b = m.unpack(t); found = b; message = "This backup has ${b.progress.summary()}." } catch (e: BadBackup) { message = e.message.orEmpty() }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { to -> if (to != null) scope.launch { if (write(context, to, m.backupText())) m.backedUp() else m.say("The file could not be saved. Try another folder.") } }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { from -> if (from != null) scope.launch { val t = read(context, from); if (t == null) { found = null; message = "This file could not be read." } else check(t) } }

    Column(Modifier.fillMaxSize().background(tones.bg).statusBarsPadding().imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(20.dp, 12.dp, 20.dp, 28.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { RoundButton(Icons.BACK, "Back", onClick = back); Heading(if (onlyAi) "Connect a model" else "Settings", style = Type.display) }
        Column(Modifier.widthIn(max = 720.dp), Arrangement.spacedBy(16.dp)) {
            if (!onlyAi) {
            Section("Theme") { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { ThemeMode.entries.forEach { t -> Choice(t.label, m.theme == t) { m.pickTheme(t) } } } }
            Section("Language") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Choice("English", !m.content.hinglish) { m.pickLanguage(false) }; Choice("Hinglish", m.content.hinglish) { m.pickLanguage(true) } }
                Text("For meanings, explanations, stories and practices. Card titles and buttons stay in English.", color = tones.soft, style = Type.label)
            }
            Section("Text size") {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { TextSize(m, tones.bg) }
                Reading(m) { Text(m.daily.meaning, color = tones.ink, style = Type.body) }
            }
            Section("Daily plan") {
                Row(Modifier.fillMaxWidth().toggleable(p.plan.on, role = Role.Switch) { on -> m.editPlan { it.copy(on = on) } }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Text("A card a day for 40 days, and a fact a day", Modifier.weight(1f), tones.ink, style = Type.body); Switch(p.plan.on, null) }
                QuietButton("Open the plan") { go("plan") }
            }
            Section("Daily reminder") { ReminderChoice(m) }
            if (remember { DailyWidget.canAdd(context) }) Section("Home screen widget") {
                Text("Shows today’s card without opening the app.", color = tones.ink, style = Type.body); QuietButton("Add the widget") { DailyWidget.add(context) }
            }
            Section("Background sound") {
                Row(Modifier.fillMaxWidth().toggleable(m.droneOn, role = Role.Switch) { m.toggleDrone() }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Text("Play a soft tanpura", Modifier.weight(1f), tones.ink, style = Type.body); Switch(m.droneOn, null) }
            }
            Section("Backup", "Last backup: ${if (p.backup == 0L) "never" else date(p.backup)}") {
                Text("Saved on this phone after every change.", color = tones.ink, style = Type.body)
                Text(p.summary(), color = tones.soft, style = Type.label)
                Text("Last backup: ${if (p.backup == 0L) "never" else date(p.backup)}. Uninstalling the app removes your progress, so keep a backup.", color = tones.soft, style = Type.label)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MainButton("Save backup file") { save.launch("ashvattha-backup-${LocalDate.now()}.json") }
                    QuietButton("Copy as text") { scope.launch { clip.setClipEntry(ClipData.newPlainText("Ashvattha backup", m.backupText()).toClipEntry()); m.backedUp() } }
                }
            }
            Section("Restore", "Bring back your progress from a backup") {
                Text("Choose a backup file, or paste the text of a backup. Backups from the website work too.", color = tones.ink, style = Type.body)
                QuietButton("Choose file") { open.launch(arrayOf("*/*")) }
                OutlinedTextField(paste, { paste = it; check(it) }, Modifier.fillMaxWidth(), textStyle = Type.small, placeholder = { Text("Paste backup text here", color = tones.soft, style = Type.body) }, maxLines = 4, shape = RoundedCornerShape(20.dp), colors = fieldColors())
                if (message.isNotEmpty()) Text(message, color = tones.ink, style = Type.label)
                found?.let { b -> FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val use = { replace: Boolean -> m.restore(b, replace); found = null; message = ""; paste = "" }
                    MainButton("Add to my progress") { use(false) }; QuietButton("Replace my progress") { use(true) }
                } }
            }
            }
            Section("AI chat", if (onlyAi) null else "Ask questions with your own free key") {
                val s = m.ai; var show by remember { mutableStateOf(false) }; var choose by rememberSaveable { mutableStateOf(false) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Provider.entries.forEach { x -> Choice(x.label, s.provider == x) { m.updateAi(s.copy(provider = x)); choose = false } } }
                Text(s.provider.note, color = tones.soft, style = Type.label)
                if (s.provider == Provider.CUSTOM) OutlinedTextField(s.address, { m.updateAi(s.copy(address = it)) }, Modifier.fillMaxWidth(), label = { Text("Address") }, placeholder = { Text("https://example.com/v1", color = tones.soft) }, singleLine = true, shape = RoundedCornerShape(20.dp), textStyle = Type.body, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), colors = fieldColors())
                OutlinedTextField(s.key, m::updateKey, Modifier.fillMaxWidth(), label = { Text(if (s.provider == Provider.CUSTOM) "API key, if needed" else "${s.provider.label} API key") }, singleLine = true, shape = RoundedCornerShape(20.dp), textStyle = Type.body,
                    visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false), colors = fieldColors())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    if (s.provider.keyPage.isNotEmpty()) TextLink("Get a key") { links.openUri(s.provider.keyPage) }
                    if (s.key.isNotEmpty()) { TextLink(if (show) "Hide key" else "Show key") { show = !show }; TextLink("Remove key") { m.updateKey("") } }
                }
                Text("The key is encrypted on this phone and sent only to ${if (s.provider == Provider.CUSTOM) "the address above" else s.provider.label}. Backups never include it.", color = tones.soft, style = Type.label)
                MainButton(if (m.fetching) "Fetching" else if (s.list.isEmpty()) "Fetch latest models" else "Refresh models", enabled = !m.fetching) { m.fetchModels() }
                if (m.aiMessage.isNotEmpty()) Text(m.aiMessage, color = tones.ink, style = Type.label)
                if (s.list.isNotEmpty()) {
                    Text("Model", color = tones.ink, style = Type.strong)
                    QuietButton((s.list.find { it.id == s.model }?.name ?: "Choose a model") + if (choose) "" else "  (change)", Modifier.fillMaxWidth()) { choose = !choose }
                    if (choose) LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(20.dp)).background(tones.bg)) {
                        items(s.list, key = { it.id }) { x ->
                            Column(Modifier.fillMaxWidth().clickable { m.updateAi(s.copy(models = s.models + (s.provider to x.id))); choose = false }.padding(16.dp, 11.dp)) {
                                Text(x.name, color = if (x.id == s.model) tones.accent else tones.ink, style = Type.label); if (x.created > 0) Text("Added ${date(x.created * 1000)}", color = tones.soft, style = Type.small)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun clock(at: Int): String = LocalTime.of(at / 60, at % 60).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))

/** Turns the reminder on or off and sets its time. Also used by the welcome. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderChoice(m: AppModel) {
    val context = LocalContext.current
    var wanted by rememberSaveable { mutableIntStateOf(8 * 60) }; var picking by rememberSaveable { mutableStateOf(false) }; var blocked by remember { mutableStateOf(false) }
    val on = m.remindAt >= 0
    fun start(at: Int) { wanted = at; if (Reminder.allowed(context)) { blocked = false; m.remind(at) } else blocked = true }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { start(wanted) }
    fun request(at: Int) { wanted = at; if (Build.VERSION.SDK_INT >= 33 && !Reminder.allowed(context)) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else start(at) }
    Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch) { if (it) request(wanted) else m.remind(-1) }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text("One quiet notification a day", Modifier.weight(1f), tones.ink, style = Type.body); Switch(on, null)
    }
    if (on) QuietButton("At ${clock(m.remindAt)}  (change)") { picking = true }
    Text(if (blocked) "Notifications are off for this app. Turn them on in your phone’s settings, then try again." else if (on) "It makes no sound. To save battery, Android may show it a little late." else "It shows the day’s line, without a sound.", color = if (blocked) tones.accent else tones.soft, style = Type.label)
    if (picking) {
        val state = rememberTimePickerState(m.remindAt.coerceAtLeast(0) / 60, m.remindAt.coerceAtLeast(0) % 60)
        AlertDialog({ picking = false }, confirmButton = { TextButton({ picking = false; request(state.hour * 60 + state.minute) }) { Text("Set") } }, dismissButton = { TextButton({ picking = false }) { Text("Cancel") } }, text = { TimePicker(state) })
    }
}

@Composable
private fun Choice(text: String, on: Boolean, onClick: () -> Unit) = Pill(text, on, Modifier, if (on) tones.ink else tones.bg, onClick)

@Composable
private fun TextLink(text: String, onClick: () -> Unit) = Text(text, Modifier.clickable(onClick = onClick).padding(vertical = 12.dp), tones.accent, style = Type.label.copy(textDecoration = TextDecoration.Underline))
