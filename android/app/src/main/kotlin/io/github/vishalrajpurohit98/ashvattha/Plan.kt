package io.github.vishalrajpurohit98.ashvattha

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

/**
 * The daily plan: one card a day for 40 days, one fact a day, or both.
 * It waits for the reader. A day counts when its reading is done, so a missed day moves nothing. Dates are texts such as "2026-12-27".
 */
@Immutable
data class Plan(
    val on: Boolean = false, val cards: Boolean = true, val facts: Boolean = true,
    /** Topic numbers. None chosen means all of them. */
    val topics: Set<Int> = emptySet(),
    /** The date on which each day of the course was finished. */
    val days: List<String> = emptyList(),
    /** The fact that was read on each date. */
    val log: Map<String, String> = emptyMap(),
    /** The date on which a further round of the facts began, or nothing. */
    val again: String = "",
) {
    val course get() = on && cards
    val daily get() = on && facts
    fun cardDone(today: String) = days.isNotEmpty() && days.last() >= today
    fun factDone(today: String) = today in log
    /** Which day of the course is shown, from 0. 40 means that all are finished. */
    fun day(today: String) = if (cardDone(today)) days.size - 1 else days.size
    fun card(c: Content, today: String): Card? = if (course) c.course.getOrNull(day(today)) else null

    /** Today's fact. The topics take turns, and facts that were already read are left out. Null if none is left. */
    fun fact(c: Content, seen: Set<String>, today: String): Fact? {
        if (!daily) return null
        log[today]?.let { return c.fact(it) }
        val from = topics.filter { it in c.topics.indices }.sorted().ifEmpty { c.topics.indices.toList() }
        val used = if (again.isEmpty()) seen else log.filterKeys { it >= again }.values.toSet()
        return from.indices.firstNotNullOfOrNull { k -> val t = from[(log.size + k) % from.size]; c.facts.firstOrNull { it.topic == t && it.id !in used } }
    }

    /** True when nothing is left to read today. */
    fun done(c: Content, seen: Set<String>, today: String) = (!course || cardDone(today) || days.size >= c.course.size) && (!daily || factDone(today) || fact(c, seen, today) == null)

    fun json(): JSONObject = JSONObject().put("on", on).put("cards", cards).put("facts", facts).put("topics", JSONArray(topics.sorted())).put("days", JSONArray(days)).put("log", JSONObject(log)).put("again", again)

    companion object {
        private val date = Regex("\\d{4}-\\d{2}-\\d{2}")
        fun from(o: JSONObject?): Plan {
            if (o == null) return Plan()
            fun list(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.opt(it) } }.orEmpty()
            val log = o.optJSONObject("log")
            return Plan(
                o.optBoolean("on"), o.optBoolean("cards", true), o.optBoolean("facts", true), list("topics").mapNotNull { (it as? Number)?.toInt() }.filter { it in 0..12 }.toSet(),
                list("days").filterIsInstance<String>().filter { it.matches(date) }.sorted().take(40),
                log?.keys()?.asSequence()?.filter { it.matches(date) && log.optString(it).matches(Regex("f\\d{1,3}")) }?.associateWith { log.getString(it) }.orEmpty(),
                o.optString("again").takeIf { it.matches(date) }.orEmpty(),
            )
        }
    }
}

// The next three keep the plan in step with the marks. A mark on today's reading finishes it, and taking the mark away opens it again.
fun Progress.markCard(c: Content, id: String, on: Boolean, today: String): Progress {
    val p = if (on) copy(read = read + id) else copy(read = read - id)
    return when {
        on && !plan.cardDone(today) && plan.card(c, today)?.id == id -> p.copy(plan = plan.copy(days = plan.days + today))
        !on && plan.days.lastOrNull() == today && plan.card(c, today)?.id == id -> p.copy(plan = plan.copy(days = plan.days.dropLast(1)))
        else -> p
    }
}
fun Progress.markFact(c: Content, id: String, on: Boolean, today: String): Progress {
    val p = if (on) copy(seen = seen + id) else copy(seen = seen - id)
    return when {
        on && !plan.factDone(today) && plan.fact(c, seen, today)?.id == id -> p.copy(plan = plan.copy(log = plan.log + (today to id)))
        !on && plan.log[today] == id -> p.copy(plan = plan.copy(log = plan.log - today))
        else -> p
    }
}
/** The check in the plan itself. A card that was read before the plan keeps its mark when its day is opened again. */
fun Progress.reopenCard(today: String) = if (plan.days.lastOrNull() == today) copy(plan = plan.copy(days = plan.days.dropLast(1))) else this
