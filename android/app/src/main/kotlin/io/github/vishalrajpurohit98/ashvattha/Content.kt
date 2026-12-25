package io.github.vishalrajpurohit98.ashvattha

import android.content.Context
import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

/** The words and pictures of the app. They are read once from assets/content.json. */
@Immutable data class Layer(val path: String, val color: String, val alpha: Float)
@Immutable data class Art(val sky: List<String>, val sunX: Float, val sunY: Float, val sunR: Float, val sun: String, val deep: String, val ink: List<String>, val layers: List<Layer>)
@Immutable data class Story(val title: String, val from: String, val text: String, val tale: Int)
@Immutable data class Card(
    val id: String, val place: Int, val source: String, val symbol: String, val title: String, val ref: String,
    val original: String, val lang: String, val translit: String, val meaning: String, val why: String,
    val views: List<Pair<String, String>>, val now: String, val practice: String, val moods: List<String>,
    val story: Story, val art: Art, val index: Int,
) {
    val shortRef get() = ref.substringBefore(" (").replace(" Upanishad", "").replace("Bhagavad ", "")
    val group get() = when (source) { "g" -> "Gita"; "u" -> "Upanishads"; else -> "World" }
}
@Immutable data class Place(val name: String, val about: String, val symbol: String)
@Immutable data class Sage(val name: String, val symbol: String, val back: String, val ink: String)
@Immutable data class Question(val q: String, val answers: List<Pair<String, String>>, val meet: String)
@Immutable data class Idea(val name: String, val about: String, val links: List<String>, val cards: List<String>)
@Immutable data class Tale(val title: String, val from: String, val card: String, val scenes: List<String>)

@Immutable
class Content(json: String) {
    private val o = JSONObject(json)
    val cards = o.getJSONArray("cards").objects().mapIndexed { i, c ->
        val a = c.getJSONObject("art"); val s = c.getJSONObject("story"); val sun = a.getJSONArray("sun")
        Card(
            c.getString("id"), c.getInt("place"), c.getString("source"), c.getString("symbol"), c.getString("title"), c.getString("ref"),
            c.getString("original"), c.getString("lang"), c.getString("translit"), c.getString("meaning"), c.getString("why"),
            c.getJSONArray("views").pairs(), c.getString("now"), c.getString("practice"), c.getJSONArray("moods").strings(),
            Story(s.getString("title"), s.getString("from"), s.getString("text"), s.getInt("tale")),
            Art(
                a.getJSONArray("sky").strings(), sun.getDouble(0).toFloat(), sun.getDouble(1).toFloat(), sun.getDouble(2).toFloat(), sun.getString(3),
                a.getString("deep"), a.getJSONArray("ink").strings(),
                a.getJSONArray("layers").arrays().map { Layer(it.getString(0), it.getString(1), it.getDouble(2).toFloat()) },
            ), i,
        )
    }
    val places = o.getJSONArray("places").objects().map { Place(it.getString("name"), it.getString("about"), it.getString("symbol")) }
    val moods = o.getJSONArray("moods").strings()
    val sages = o.getJSONArray("sages").objects().map { Sage(it.getString("name"), it.getString("symbol"), it.getString("back"), it.getString("ink")) }
    val questions = o.getJSONArray("questions").objects().map { Question(it.getString("q"), it.getJSONArray("answers").pairs(), it.getString("meet")) }
    val ideas = o.getJSONArray("ideas").objects().map { Idea(it.getString("name"), it.getString("about"), it.getJSONArray("links").strings(), it.getJSONArray("cards").strings()) }
    val tales = o.getJSONArray("tales").objects().map { Tale(it.getString("title"), it.getString("from"), it.getString("card"), it.getJSONArray("scenes").strings()) }
    val symbols = o.getJSONObject("symbols").let { s -> s.keys().asSequence().associateWith { s.getString(it) } }

    private val byId = cards.associateBy { it.id }
    fun card(id: String) = byId[id]
    fun inPlace(p: Int) = cards.filter { it.place == p }
    /** An idea is linked if either side names the other. */
    fun linked(name: String) = (ideas.first { it.name == name }.links + ideas.filter { name in it.links }.map { it.name }).distinct()

    companion object {
        fun load(c: Context) = Content(c.assets.open("content.json").bufferedReader().use { it.readText() })
    }
}

fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
fun JSONArray.arrays() = (0 until length()).map { getJSONArray(it) }
fun JSONArray.strings() = (0 until length()).map { getString(it) }
fun JSONArray.pairs() = arrays().map { it.getString(0) to it.getString(1) }
