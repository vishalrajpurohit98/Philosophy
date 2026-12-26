package io.github.vishalrajpurohit98.ashvattha

import android.util.AtomicFile
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.Executors

@Immutable data class Note(val card: String, val text: String, val at: Long)
@Immutable data class Done(val card: String, val at: Long)
@Immutable data class Msg(val user: Boolean, val text: String)

/** Everything the reader has done. The backup format is the same as the website's. */
@Immutable
data class Progress(
    val read: Set<String> = emptySet(), val fav: Set<String> = emptySet(), val facts: Set<String> = emptySet(),
    /** Facts and stories that are marked as read. A story has the id of its card, or t0 to t2 for the picture stories. */
    val seen: Set<String> = emptySet(), val stories: Set<String> = emptySet(),
    val notes: List<Note> = emptyList(), val done: List<Done> = emptyList(),
    val lit: Set<Int> = emptySet(), val draft: Map<String, String> = emptyMap(),
    val chat: Map<String, List<Msg>> = emptyMap(), val backup: Long = 0, val saved: Long = 0,
    val plan: Plan = Plan(),
    /** Facts that the reader doubts. */
    val doubts: Set<String> = emptySet(),
) {
    val leaves get() = notes.size + done.size
    fun doneToday(card: String) = done.any { it.card == card && day(it.at) == LocalDate.now() }

    fun merge(o: Progress) = copy(
        read = read + o.read, fav = fav + o.fav, facts = facts + o.facts, seen = seen + o.seen, stories = stories + o.stories, doubts = doubts + o.doubts, plan = if (o.plan.days.size + o.plan.log.size > plan.days.size + plan.log.size) o.plan else plan, lit = lit + o.lit,
        notes = (notes + o.notes).distinct(), done = (done + o.done).distinct(), draft = o.draft + draft,
        chat = (chat.keys + o.chat.keys).associateWith { k -> maxOf(chat[k].orEmpty(), o.chat[k].orEmpty(), compareBy { it.size }) },
    )

    fun summary(): String {
        fun n(c: Int, w: String) = "$c $w${if (c == 1) "" else "s"}"
        return listOf(n(read.size, "card") + " read", n(stories.size, "story").replace("storys", "stories") + " read", n(seen.size, "fact") + " read", "${fav.size + facts.size} saved", n(notes.size, "reflection"), n(done.size, "practice"), n(plan.days.size, "plan day"), n(chat.count { it.value.isNotEmpty() }, "chat")).joinToString(", ")
    }

    fun json(): JSONObject = JSONObject()
        .put("read", JSONArray(read.toList())).put("fav", JSONArray(fav.toList())).put("lit", JSONArray(lit.toList())).put("facts", JSONArray(facts.toList())).put("seen", JSONArray(seen.toList())).put("stories", JSONArray(stories.toList())).put("doubts", JSONArray(doubts.toList())).put("plan", plan.json())
        .put("notes", JSONArray(notes.map { JSONObject().put("card", it.card).put("t", it.at).put("text", it.text) }))
        .put("done", JSONArray(done.map { JSONObject().put("card", it.card).put("t", it.at) }))
        .put("draft", JSONObject(draft)).put("backup", backup).put("saved", saved)
        .put("chat", JSONObject(chat.mapValues { (_, l) -> JSONArray(l.map { JSONObject().put("r", if (it.user) "user" else "assistant").put("c", it.text) }) }))

    companion object {
        fun day(t: Long): LocalDate = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate()

        /** Reads saved data or a backup, and leaves out anything that is damaged or unknown. */
        fun from(o: JSONObject?, known: Set<String>): Progress {
            if (o == null) return Progress()
            fun list(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.opt(it) } }.orEmpty()
            fun ids(k: String) = list(k).filterIsInstance<String>().filter { it in known }.toSet()
            fun factIds(k: String) = list(k).filterIsInstance<String>().filter { it.matches(Regex("f\\d{1,3}")) }.toSet()
            fun entries(k: String) = list(k).filterIsInstance<JSONObject>().filter { it.optString("card") in known && it.optLong("t") > 0 }
            val fact = Regex("f\\d{1,3}")
            fun <T> map(k: String, facts: Boolean, f: (JSONObject, String) -> T?) = o.optJSONObject(k)?.let { m ->
                m.keys().asSequence().filter { it in known || (facts && it.matches(fact)) }.mapNotNull { id -> f(m, id)?.let { id to it } }.toMap()
            }.orEmpty()
            return Progress(
                ids("read"), ids("fav"), factIds("facts"), factIds("seen"), list("stories").filterIsInstance<String>().filter { it in known || it.matches(Regex("t[0-2]")) }.toSet(),
                entries("notes").map { Note(it.getString("card"), it.optString("text").take(4000), it.getLong("t")) },
                entries("done").map { Done(it.getString("card"), it.getLong("t")) },
                list("lit").mapNotNull { (it as? Number)?.toInt() }.filter { it in 0..7 }.toSet(),
                map("draft", false) { m, id -> m.optString(id).take(2000) },
                map("chat", true) { m, id ->
                    m.optJSONArray(id)?.let { a ->
                        (0 until a.length()).mapNotNull { a.optJSONObject(it) }.filter { it.optString("r") in setOf("user", "assistant") }
                            .map { Msg(it.getString("r") == "user", it.optString("c").take(20000)) }.takeLast(60)
                    }
                },
                o.optLong("backup"), o.optLong("saved"), Plan.from(o.optJSONObject("plan")), factIds("doubts"),
            )
        }
    }
}

class BadBackup(message: String) : Exception(message)
class Backup(val made: String, val progress: Progress)

/** Keeps the progress in memory and writes every change to one file, in the background and never half-written. */
class Store(dir: File, private val known: Set<String>) {
    companion object {
        /** For the reminder and the widget, which run without the app. */
        fun peek(dir: File, known: Set<String>) = try { Progress.from(JSONObject(String(AtomicFile(File(dir, "progress.json")).readFully())), known) } catch (e: IOException) { Progress() } catch (e: JSONException) { Progress() }
    }
    private val file = AtomicFile(File(dir, "progress.json"))
    private val writer = Executors.newSingleThreadExecutor()
    private val state = MutableStateFlow(peek(dir, known))
    val progress = state.asStateFlow()

    fun update(f: (Progress) -> Progress) {
        val old = state.value
        val new = f(old)
        if (new == old) return
        state.value = new.copy(saved = System.currentTimeMillis())
        val snapshot = state.value
        writer.execute {
            if (state.value !== snapshot) return@execute // a newer change is already waiting
            val out = file.startWrite()
            try { out.write(snapshot.json().toString().toByteArray()); file.finishWrite(out) } catch (e: IOException) { file.failWrite(out) }
        }
    }

    fun pack(): String = JSONObject().put("app", "ashvattha").put("version", 2).put("made", Instant.now().toString()).put("data", state.value.json()).toString(1)

    fun unpack(text: String): Backup {
        val o = try { JSONObject(text.trim()) } catch (e: JSONException) { throw BadBackup("This is not a complete backup. Check that all the text is there.") }
        val data = o.optJSONObject("data")
        if (o.optString("app") != "ashvattha" || data == null) throw BadBackup("This file is not a backup from this app.")
        return Backup(o.optString("made"), Progress.from(data, known))
    }
}
