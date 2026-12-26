package io.github.vishalrajpurohit98.ashvattha

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ThemeMode(val label: String) { LIGHT("Light"), DARK("Dark"), AUTO("Match phone") }

class Party(val place: Int?)

/** A short message at the bottom of the screen. */
class Notice(val text: String, val undo: (() -> Unit)? = null)

class AppModel(private val app: Application) : AndroidViewModel(app) {
    val prefs = Prefs(app)
    /** All the words, in the language the reader chose. */
    var content by mutableStateOf(Content.load(app, prefs.hinglish)); private set
    private val store = Store(app.filesDir, content.cards.map { it.id }.toSet())
    val progress = store.progress
    private val aiStore = AiStore(app.filesDir)
    private val voice = Voice(app)
    private val drone = Drone()

    val notices = Channel<Notice>(Channel.CONFLATED)
    val noticeFlow = notices.receiveAsFlow()
    var theme by mutableStateOf(prefs.theme); private set
    var ai by mutableStateOf(aiStore.load()); private set
    var droneOn by mutableStateOf(false); private set

    fun say(text: String, undo: (() -> Unit)? = null) { notices.trySend(Notice(text, undo)) }
    fun pickTheme(t: ThemeMode) { theme = t; prefs.theme = t }
    fun pickLanguage(hinglish: Boolean) { if (content.hinglish == hinglish) return; prefs.hinglish = hinglish; content = Content.load(app, hinglish); DailyWidget.refresh(app) }
    var textSize by mutableStateOf(prefs.textSize); private set
    fun pickTextSize(s: Float) { textSize = s.coerceIn(.85f, 1.5f); prefs.textSize = textSize }
    var welcomed by mutableStateOf(prefs.welcomed || progress.value != Progress()); private set
    fun finishWelcome() { welcomed = true; prefs.welcomed = true }
    var remindAt by mutableStateOf(prefs.remindAt); private set
    /** Minutes after midnight, or -1 for no reminder. */
    fun remind(at: Int) { remindAt = at; prefs.remindAt = at; Reminder.schedule(app) }

    /** A screen that a notification or the widget asked for. */
    var request by mutableStateOf<String?>(null)
    /** What is being celebrated now: a lit place, or a new leaf if [Party.place] is null. */
    var party by mutableStateOf<Party?>(null)

    // progress
    val daily: Card get() = content.daily()
    fun readIn(p: Progress, place: Int) = content.inPlace(place).count { it.id in p.read }
    fun markRead(c: Card) {
        store.update { it.copy(read = it.read + c.id) }
        val p = progress.value
        if (c.place !in p.lit && readIn(p, c.place) == 5) { store.update { it.copy(lit = it.lit + c.place) }; party = Party(c.place) }
    }
    /** Nothing counts as read until the reader says so. */
    fun toggleRead(c: Card) { if (c.id in progress.value.read) { store.update { it.copy(read = it.read - c.id) }; said(false) { markRead(c) } } else { markRead(c); said(true) { store.update { it.copy(read = it.read - c.id) } } } }
    fun toggleStory(id: String) = flip(id in progress.value.stories) { on -> store.update { it.copy(stories = if (on) it.stories + id else it.stories - id) } }
    fun toggleSeen(id: String) = flip(id in progress.value.seen) { on -> store.update { it.copy(seen = if (on) it.seen + id else it.seen - id) } }
    private fun flip(was: Boolean, set: (Boolean) -> Unit) { set(!was); said(!was) { set(was) } }
    private fun said(read: Boolean, undo: () -> Unit) = say(if (read) "Marked as read" else "Moved back to To read", undo)
    fun toggleSaved(c: Card) { val was = c.id in progress.value.fav; store.update { it.copy(fav = if (was) it.fav - c.id else it.fav + c.id) }; say(if (was) "Removed from saved" else "Saved") }
    fun toggleFact(id: String) { val was = id in progress.value.facts; store.update { it.copy(facts = if (was) it.facts - id else it.facts + id) }; say(if (was) "Removed from saved" else "Saved") }
    fun practised(c: Card) { if (progress.value.doneToday(c.id)) return; store.update { it.copy(done = it.done + Done(c.id, System.currentTimeMillis())) }; party = Party(null); say("A new leaf has grown") }
    fun draft(c: Card, text: String) = store.update { it.copy(draft = if (text.isEmpty()) it.draft - c.id else it.draft + (c.id to text)) }
    fun reflect(c: Card, text: String) { store.update { it.copy(notes = it.notes + Note(c.id, text.trim(), System.currentTimeMillis()), draft = it.draft - c.id) }; party = Party(null); say("A new leaf has grown") }
    fun delete(n: Note) { store.update { it.copy(notes = it.notes - n) }; say("Reflection deleted") { store.update { it.copy(notes = it.notes + n) } } }

    // backup
    fun backupText() = store.pack()
    fun backedUp() { store.update { it.copy(backup = System.currentTimeMillis()) }; say("Backup created") }
    fun unpack(text: String) = store.unpack(text)
    fun restore(b: Backup, replace: Boolean) {
        val before = progress.value
        store.update { (if (replace) b.progress else it.merge(b.progress)).copy(backup = it.backup) }
        say("Progress restored") { store.update { before } }
    }

    // sound
    fun listen(c: Card) { voice.read(c)?.let { say(it) } }
    fun hush() = voice.hush()
    fun toggleDrone() {
        droneOn = !droneOn
        if (!droneOn) drone.stop() else viewModelScope.launch { withContext(Dispatchers.Default) { drone.start() }; if (!droneOn) drone.stop() }
    }
    fun quiet() { voice.hush(); if (droneOn) toggleDrone() }

    // AI
    var fetching by mutableStateOf(false); private set
    var aiMessage by mutableStateOf(""); private set
    fun updateAi(s: AiSettings) { ai = s; aiMessage = ""; viewModelScope.launch(Dispatchers.IO) { aiStore.save(s) } }
    fun updateKey(k: String) = updateAi(ai.copy(keys = ai.keys + (ai.provider to k.trim())))
    fun fetchModels() {
        if (fetching) return
        fetching = true; aiMessage = ""
        val asked = ai
        viewModelScope.launch {
            try {
                val l = Ai.models(asked); val p = asked.provider
                val chosen = ai.models[p].takeIf { m -> l.any { it.id == m } } ?: Ai.pick(p, l)
                updateAi(ai.copy(lists = ai.lists + (p to l), models = ai.models + (p to chosen), fetched = ai.fetched + (p to System.currentTimeMillis())))
                aiMessage = "Found ${l.size} models. " + if (ai.ready) "You can now ask questions on any card." else "Add your key to start chatting."
            } catch (e: AiError) { aiMessage = e.message.orEmpty() } finally { fetching = false }
        }
    }

    /** The answer that is arriving now: which card it is for, and its text so far. */
    var live by mutableStateOf<Pair<String, String>?>(null); private set
    var chatError by mutableStateOf<Pair<String, String>?>(null)
    private var job: Job? = null
    fun stop() { job?.cancel() }
    fun clearChat(c: Card) { val old = progress.value.chat[c.id].orEmpty(); store.update { it.copy(chat = it.chat - c.id) }; say("Chat cleared") { store.update { it.copy(chat = it.chat + (c.id to old)) } } }

    /** Sends a question. If nothing comes back, the question is handed to [onFail] so that the reader need not type it again. */
    fun ask(c: Card, question: String, onFail: (String) -> Unit) {
        if (live != null) return
        val q = Msg(true, question.trim())
        fun chat(f: (List<Msg>) -> List<Msg>) = store.update { it.copy(chat = it.chat + (c.id to f(it.chat[c.id].orEmpty()))) }
        chat { it + q }; chatError = null; live = c.id to ""
        job = viewModelScope.launch {
            var text = ""
            try { Ai.answer(ai, c, content.hinglish, progress.value.chat[c.id].orEmpty()).collect { text = it; live = c.id to it } }
            catch (e: AiError) { chatError = c.id to e.message.orEmpty() }
            catch (e: CancellationException) { /* the reader pressed Stop: keep what came */ }
            finally {
                if (text.isNotEmpty()) chat { it + Msg(false, text) } else { chat { if (it.lastOrNull() == q) it.dropLast(1) else it }; onFail(q.text) }
                live = null
            }
        }
    }

    override fun onCleared() { voice.close(); drone.stop() }
}
