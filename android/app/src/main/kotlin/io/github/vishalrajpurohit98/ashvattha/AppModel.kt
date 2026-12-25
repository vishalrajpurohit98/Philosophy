package io.github.vishalrajpurohit98.ashvattha

import android.app.Application
import android.content.Context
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
import java.io.IOException
import java.time.LocalDate

enum class ThemeMode(val label: String) { LIGHT("Light"), DARK("Dark"), AUTO("Match phone") }

/** A short message at the bottom of the screen. */
class Notice(val text: String, val undo: (() -> Unit)? = null)

class AppModel(private val app: Application) : AndroidViewModel(app) {
    val content = Content.load(app)
    private val store = Store(app.filesDir, content.cards.map { it.id }.toSet())
    private val aiStore = AiStore(app.filesDir)
    private val prefs = app.getSharedPreferences("app", Context.MODE_PRIVATE)
    private val voice = Voice(app)
    private val drone = Drone()

    val progress = store.progress
    val notices = Channel<Notice>(Channel.CONFLATED)
    val noticeFlow = notices.receiveAsFlow()
    var theme by mutableStateOf(ThemeMode.entries.find { it.name == prefs.getString("theme", null) } ?: ThemeMode.LIGHT); private set
    var ai by mutableStateOf(aiStore.load()); private set
    var droneOn by mutableStateOf(false); private set

    fun say(text: String, undo: (() -> Unit)? = null) { notices.trySend(Notice(text, undo)) }
    fun pickTheme(t: ThemeMode) { theme = t; prefs.edit().putString("theme", t.name).apply() }

    // progress
    val daily: Card get() = content.cards[((LocalDate.now().toEpochDay() * 7) % 30).toInt()]
    fun readIn(p: Progress, place: Int) = content.inPlace(place).count { it.id in p.read }
    fun markRead(c: Card) {
        store.update { it.copy(read = it.read + c.id) }
        val p = progress.value
        if (c.place !in p.lit && readIn(p, c.place) == 5) { store.update { it.copy(lit = it.lit + c.place) }; say("${content.places[c.place].name} is lit") }
    }
    fun toggleSaved(c: Card) { val was = c.id in progress.value.fav; store.update { it.copy(fav = if (was) it.fav - c.id else it.fav + c.id) }; say(if (was) "Removed from saved" else "Saved") }
    fun practised(c: Card) { if (progress.value.doneToday(c.id)) return; store.update { it.copy(done = it.done + Done(c.id, System.currentTimeMillis())) }; say("A new leaf has grown") }
    fun draft(c: Card, text: String) = store.update { it.copy(draft = if (text.isEmpty()) it.draft - c.id else it.draft + (c.id to text)) }
    fun reflect(c: Card, text: String) { store.update { it.copy(notes = it.notes + Note(c.id, text.trim(), System.currentTimeMillis()), draft = it.draft - c.id) }; say("A new leaf has grown") }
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
            try { Ai.answer(ai, c, progress.value.chat[c.id].orEmpty()).collect { text = it; live = c.id to it } }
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
