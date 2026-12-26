package io.github.vishalrajpurohit98.ashvattha

import java.text.Normalizer
import java.time.LocalDate
import android.content.Context
import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

/** The longer explanation of a card, and its story in full. */
@Immutable data class Depth(val simple: String, val deeper: String, val example: String, val careful: String, val words: List<Pair<String, String>>, val full: String)
@Immutable data class Topic(val name: String, val symbol: String)
@Immutable data class Fact(val id: String, val topic: Int, val symbol: String, val card: String, val source: String, val question: String, val answer: String, val why: String, val use: String)

@Immutable data class Layer(val path: String, val color: String, val alpha: Float)
@Immutable data class Art(val sky: List<String>, val sunX: Float, val sunY: Float, val sunR: Float, val sun: String, val deep: String, val ink: List<String>, val layers: List<Layer>)
@Immutable data class Story(val title: String, val from: String, val text: String, val tale: Int)
@Immutable data class Card(
    val id: String, val place: Int, val source: String, val symbol: String, val title: String, val ref: String,
    val original: String, val lang: String, val translit: String, val meaning: String, val why: String,
    val views: List<Pair<String, String>>, val now: String, val practice: String, val moods: List<String>,
    val story: Story, private val long: Lazy<Depth>, val art: Art, val index: Int,
) {
    /** The longer explanation. Its file is read the first time that any card needs it. */
    val depth get() = long.value
    val shortRef get() = ref.substringBefore(" (").replace(" Upanishad", "").replace("Bhagavad ", "")
    val group get() = when (source) { "g" -> "Gita"; "u" -> "Upanishads"; "a" -> "Ashtavakra"; "l" -> "Lao Tzu"; else -> "World" }
    /** The older water card is by Laozi too. It stays at the crossroads, but the filter finds it. */
    fun isIn(group: String) = this.group == group || (group == "Lao Tzu" && "Laozi" in ref)
}
@Immutable data class Place(val name: String, val about: String, val symbol: String)
@Immutable data class Sage(val name: String, val symbol: String, val back: String, val ink: String)
@Immutable data class Question(val q: String, val answers: List<Pair<String, String>>, val meet: String)
@Immutable data class Idea(val name: String, val about: String, val links: List<String>, val cards: List<String>)
@Immutable data class Tale(val title: String, val from: String, val card: String, val scenes: List<String>)

/**
 * The words and pictures of the app, from assets. Only the core is read at the start.
 * The long texts, the facts and the search lists follow when they are first needed, or when [warm] prepares them.
 */
@Immutable
class Content(private val file: (String) -> String, val hinglish: Boolean = false) {
    private val o = JSONObject(file("core"))
    /** The Hinglish text, or null for English. Titles, names and sources are the same in both. */
    private val hi: JSONObject? = if (hinglish) JSONObject(file("core-hi")) else null
    private val depths by lazy {
        val en = JSONArray(file("deep")).objects(); val x = if (hinglish) JSONArray(file("deep-hi")).objects() else en
        en.zip(x).map { (e, d) -> Depth(d.getString("simple"), d.getString("deeper"), d.getString("example"), d.getString("careful"), e.getJSONArray("words").pairs().mapIndexed { n, w -> w.first to (if (hinglish) d.getJSONArray("words").getString(n) else w.second) }, d.getString("full")) }
    }
    val cards = o.getJSONArray("cards").objects().mapIndexed { i, c ->
        val x = hi?.getJSONObject("cards")?.getJSONObject(c.getString("id"))
        val a = c.getJSONObject("art"); val s = c.getJSONObject("story"); val sun = a.getJSONArray("sun")
        Card(
            c.getString("id"), c.getInt("place"), c.getString("source"), c.getString("symbol"), c.getString("title"), c.getString("ref"),
            c.getString("original"), c.getString("lang"), c.getString("translit"), (x ?: c).getString("meaning"), (x ?: c).getString("why"),
            c.getJSONArray("views").pairs().mapIndexed { n, v -> v.first to (x?.getJSONArray("views")?.getString(n) ?: v.second) }, (x ?: c).getString("now"), (x ?: c).getString("practice"), c.getJSONArray("moods").strings(),
            Story(x?.getString("title") ?: s.getString("title"), s.getString("from"), x?.getString("story") ?: s.getString("text"), s.getInt("tale")),
            lazy { depths[i] },
            Art(
                a.getJSONArray("sky").strings(), sun.getDouble(0).toFloat(), sun.getDouble(1).toFloat(), sun.getDouble(2).toFloat(), sun.getString(3),
                a.getString("deep"), a.getJSONArray("ink").strings(),
                a.getJSONArray("layers").arrays().map { Layer(it.getString(0), it.getString(1), it.getDouble(2).toFloat()) },
            ), i,
        )
    }
    val places = o.getJSONArray("places").objects().mapIndexed { i, it -> Place(it.getString("name"), hi?.getJSONArray("places")?.getString(i) ?: it.getString("about"), it.getString("symbol")) }
    val moods = o.getJSONArray("moods").strings()
    val sages = o.getJSONArray("sages").objects().map { Sage(it.getString("name"), it.getString("symbol"), it.getString("back"), it.getString("ink")) }
    val questions = o.getJSONArray("questions").objects().mapIndexed { i, it ->
        val x = hi?.getJSONArray("questions")?.getJSONObject(i)
        Question((x ?: it).getString("q"), it.getJSONArray("answers").pairs().mapIndexed { n, a -> (x?.getJSONArray("answers")?.getString(n) ?: a.first) to a.second }, (x ?: it).getString("meet"))
    }
    val ideas = o.getJSONArray("ideas").objects().map { Idea(it.getString("name"), hi?.getJSONObject("ideas")?.getString(it.getString("name")) ?: it.getString("about"), it.getJSONArray("links").strings(), it.getJSONArray("cards").strings()) }
    val tales = o.getJSONArray("tales").objects().mapIndexed { i, it ->
        val x = hi?.getJSONArray("tales")?.getJSONObject(i) ?: it
        Tale(x.getString("title"), it.getString("from"), it.getString("card"), x.getJSONArray("scenes").strings())
    }
    val topics = o.getJSONArray("topics").objects().mapIndexed { i, it -> Topic(hi?.getJSONArray("topics")?.getString(i) ?: it.getString("name"), it.getString("symbol")) }
    val factCount = o.getInt("factCount")
    val facts by lazy { val x0 = if (hinglish) JSONArray(file("facts-hi")).objects() else null; JSONArray(file("facts")).objects().mapIndexed { i, it ->
        val x = x0?.get(i) ?: it
        Fact(it.getString("id"), it.getInt("topic"), it.getString("symbol"), it.getString("card"), it.getString("source"), x.getString("q"), x.getString("a"), x.getString("why"), x.getString("use"))
    } }
    private val factById by lazy { facts.associateBy { it.id } }
    fun fact(id: String) = factById[id]
    /** What a search looks through. */
    val cardWords by lazy { cards.map { c -> c to plain(listOf(c.title, c.ref, c.original, c.translit, c.meaning, c.why, c.depth.simple, c.depth.words.toString(), c.now, c.moods.toString(), c.story.title, c.story.text, c.views.toString()).joinToString(" ")) } }
    val factWords by lazy { facts.map { it to plain("${it.question} ${it.answer} ${it.why}") } }
    /** Reads everything that the start left out. Not for the main thread. */
    fun warm() { factWords; cardWords; factById }
    /** The 40 days of the plan: place after place, five cards each. */
    val course = cards.sortedBy { it.place }
    val symbols = o.getJSONObject("symbols").let { s -> s.keys().asSequence().associateWith { s.getString(it) } }

    private val byId = cards.associateBy { it.id }
    fun card(id: String) = byId[id]
    fun inPlace(p: Int) = cards.filter { it.place == p }
    /** The card whose picture stands for a place. */
    fun face(p: Int) = inPlace(p)[listOf(0, 1, 0, 1, 0, 4, 3, 4)[p]]
    /** An idea is linked if either side names the other. */
    fun linked(name: String) = (ideas.first { it.name == name }.links + ideas.filter { name in it.links }.map { it.name }).distinct()

    /** The card of the day. Everybody gets the same one, and all of them come round. */
    fun daily(day: LocalDate = LocalDate.now()) = cards[((day.toEpochDay() * 7) % cards.size).toInt()]
    fun factOfTheDay(day: LocalDate = LocalDate.now()) = facts[((day.toEpochDay() * 211) % facts.size).toInt()]

    companion object {
        fun load(c: Context, hinglish: Boolean = false) = c.applicationContext.assets.let { a -> Content({ n -> a.open("$n.json").bufferedReader().use { it.readText() } }, hinglish) }
    }
}

private val marks = Regex("[\\u0300-\\u036f]")
/** Without accents and capitals, so that “dharma” finds “Dharma” and “jnana” finds “jñāna”. */
fun plain(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(marks, "").lowercase()

fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
fun JSONArray.arrays() = (0 until length()).map { getJSONArray(it) }
fun JSONArray.strings() = (0 until length()).map { getString(it) }
fun JSONArray.pairs() = arrays().map { it.getString(0) to it.getString(1) }
