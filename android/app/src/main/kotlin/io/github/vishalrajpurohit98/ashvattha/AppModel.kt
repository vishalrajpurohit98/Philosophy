package io.github.vishalrajpurohit98.ashvattha

import kotlin.concurrent.thread
import java.time.LocalDate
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
    // The key is locked by the phone, and unlocking it takes a moment. The first screen does not wait for that.
    var ai by mutableStateOf(AiSettings()); private set
    private var aiChanged = false
    /** False for the very first frames, which show only the top of Today, so that the app appears sooner. */
    var settled by mutableStateOf(false)
    /** True once the facts, the long texts and the search lists are in memory. */
    var ready by mutableStateOf(false); private set
    private fun warm() { val c = content; ready = false; viewModelScope.launch { withContext(Dispatchers.Default) { c.warm() }; if (content === c) ready = true } }
    init { warm(); viewModelScope.launch { val s = withContext(Dispatchers.IO) { aiStore.load() }; if (!aiChanged) ai = s } }
    var droneOn by mutableStateOf(false); private set

    fun say(text: String, undo: (() -> Unit)? = null) { notices.trySend(Notice(text, undo)) }
    fun pickTheme(t: ThemeMode) { theme = t; prefs.theme = t }
    fun pickLanguage(hinglish: Boolean) { if (content.hinglish == hinglish) return; prefs.hinglish = hinglish; content = Content.load(app, hinglish); warm(); thread { DailyWidget.refresh(app) } }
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
    var today by mutableStateOf(LocalDate.now().toString()); private set
    /** The app may stay in memory over midnight. */
    fun newDay() { today = LocalDate.now().toString() }

    // the plan
    var invited by mutableStateOf(!prefs.noInvite); private set
    fun noInvite() { invited = false; prefs.noInvite = true }
    fun editPlan(f: (Plan) -> Plan) { store.update { it.copy(plan = f(it.plan)) }; val c = app; thread { Thread.sleep(400); DailyWidget.refresh(c) } }
    /** The check beside today's card in the plan. */
    fun tickCard() {
        val c = progress.value.plan.card(content, today) ?: return
        if (progress.value.plan.cardDone(today)) { store.update { it.reopenCard(today) }; return }
        markRead(c); if (progress.value.plan.days.size == content.course.size) { party = Party(null); say("You have finished the 40 days") }
    }
    fun tickFact() { val p = progress.value; p.plan.fact(content, p.seen, today)?.let { setSeen(it.id, !p.plan.factDone(today)) } }
    fun readIn(p: Progress, place: Int) = content.inPlace(place).count { it.id in p.read }
    fun markRead(c: Card) {
        store.update { it.markCard(content, c.id, true, today) }
        val p = progress.value
        if (c.place !in p.lit && readIn(p, c.place) == 5) { store.update { it.copy(lit = it.lit + c.place) }; party = Party(c.place) }
    }
    /** Nothing counts as read until the reader says so. */
    fun toggleRead(c: Card) { val off = { store.update { it.markCard(content, c.id, false, today) } }; if (c.id in progress.value.read) { off(); said(false) { markRead(c) } } else { markRead(c); said(true, off) } }
    fun toggleStory(id: String) = flip(id in progress.value.stories) { on -> store.update { it.copy(stories = if (on) it.stories + id else it.stories - id) } }
    fun toggleSeen(id: String) = flip(id in progress.value.seen) { setSeen(id, it) }
    private fun setSeen(id: String, on: Boolean) = store.update { it.markFact(content, id, on, today) }
    fun toggleDoubt(id: String) { val was = id in progress.value.doubts; store.update { it.copy(doubts = if (was) it.doubts - id else it.doubts + id) }; say(if (was) "Report removed" else "Added to your reported facts") }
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
    fun updateAi(s: AiSettings) { aiChanged = true; ai = s; aiMessage = ""; viewModelScope.launch(Dispatchers.IO) { aiStore.save(s) } }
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
                aiMessage = "Found ${l.size} models. " + if (ai.ready) "You can now ask questions on any card or fact." else "Add your key to start chatting."
            } catch (e: AiError) { aiMessage = e.message.orEmpty() } finally { fetching = false }
        }
    }

    /** The answer that is arriving now: which card it is for, and its text so far. */
    var live by mutableStateOf<Pair<String, String>?>(null); private set
    var chatError by mutableStateOf<Pair<String, String>?>(null)
    private var job: Job? = null
    fun stop() { job?.cancel() }
    fun clearChat(c: Subject) { val old = progress.value.chat[c.id].orEmpty(); store.update { it.copy(chat = it.chat - c.id) }; say("Chat cleared") { store.update { it.copy(chat = it.chat + (c.id to old)) } } }

    /** Sends a question. If nothing comes back, the question is handed to [onFail] so that the reader need not type it again. */
    fun ask(c: Subject, question: String, onFail: (String) -> Unit) {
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
