package io.github.vishalrajpurohit98.ashvattha.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vishalrajpurohit98.ashvattha.AppModel
import io.github.vishalrajpurohit98.ashvattha.Plan
import io.github.vishalrajpurohit98.ashvattha.Progress
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** Shown on Today until the reader starts the plan or sends it away. */
@Composable
fun PlanInvite(m: AppModel, go: (String) -> Unit) = Column(Modifier.padding(20.dp, 20.dp, 20.dp, 0.dp).fillMaxWidth().clip(Round).background(tones.surface).padding(20.dp), Arrangement.spacedBy(6.dp)) {
    Heading("Read a little every day", style = Type.heading)
    Text("One card a day for 40 days, one fact a day, or both. If you miss a day, the plan waits.", color = tones.ink, style = Type.body)
    Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(10.dp)) { MainButton("See the plan") { go("plan") }; QuietButton("Not now") { m.noInvite() } }
}

/** Today's reading, at the top of the Today screen. */
@Composable
fun PlanBox(m: AppModel, p: Progress, go: (String) -> Unit) {
    val plan = p.plan; val total = m.content.course.size; val card = plan.card(m.content, m.today); val day = plan.day(m.today)
    // Without the facts in memory yet, only the card is shown.
    val fact = if (m.ready) plan.fact(m.content, p.seen, m.today) else null
    Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(Round).background(tones.surface).padding(14.dp), Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Heading(if (card != null) "Day ${day + 1} of $total" else "Your daily plan")
                val done = m.ready && plan.done(m.content, p.seen, m.today)
                Text(if (done) "Done for today" else if (card != null) m.content.places[card.place].name else "One fact for today", color = if (done) tones.accent else tones.soft, style = Type.label)
            }
            QuietButton("Timetable") { go("plan") }
        }
        if (card != null) Box(Modifier.fillMaxWidth().growing(card.id) { go("card/${card.id}") }.clip(Round).landscape(card.art).heightIn(min = 250.dp)) {
            Tick(plan.cardDone(m.today), "card", Modifier.align(Alignment.TopEnd)) { m.tickCard() }
            Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) { Text(card.title, color = Color.White, style = Type.title); Text(card.meaning, Modifier.padding(top = 2.dp), Color.White.copy(alpha = .94f), style = Type.body) }
        }
        if (plan.course && card == null) Column(Modifier.padding(6.dp), Arrangement.spacedBy(10.dp)) { Text("You have finished the 40 days.", color = tones.ink, style = Type.body); MainButton("Look back") { go("plan") } }
        if (fact != null) Box {
            FactTile(m, fact, Modifier.fillMaxWidth(), "Your fact") { go("facts/${fact.id}") }
            Tick(plan.factDone(m.today), "fact", Modifier.align(Alignment.TopEnd)) { m.tickFact() }
        } else if (m.ready && plan.daily) Column(Modifier.padding(6.dp), Arrangement.spacedBy(10.dp)) { Text("You have read every fact in your topics.", color = tones.ink, style = Type.body); QuietButton("Choose what comes next") { go("plan") } }
        if (card != null && plan.cardDone(m.today)) m.content.course.getOrNull(day + 1)?.let { Text("Tomorrow: ${it.title}", Modifier.padding(6.dp, 0.dp, 6.dp, 4.dp), tones.soft, style = Type.label) }
    }
}

@Composable
private fun Tick(done: Boolean, what: String, modifier: Modifier, onClick: () -> Unit) =
    RoundButton(if (done) Icons.CHECK else Icons.MARK, if (done) "Today’s $what is done" else "Mark today’s $what as read", modifier.padding(12.dp), on = done, back = Color.White, ink = hex("#1B1722"), onClick = onClick)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanScreen(m: AppModel, p: Progress, back: () -> Unit, go: (String) -> Unit) {
    val plan = p.plan; val total = m.content.course.size
    Column(Modifier.fillMaxSize().background(tones.bg).statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 32.dp)) {
        BackLine("Daily plan", back)
        Column(Modifier.padding(horizontal = 20.dp), Arrangement.spacedBy(16.dp)) {
            if (!plan.on) Text("The plan gives you a little to read each day, and it waits if you miss one. Your timetable appears here when you start.", color = tones.soft, style = Type.body)
            if (plan.on && plan.course && plan.day(m.today) >= total) Finished(m, p, go)
            if (plan.course) Course(m, plan, go)
            if (plan.on) Month(m, plan)
            Column(Modifier.fillMaxWidth().clip(Round).background(tones.surface).padding(20.dp), Arrangement.spacedBy(12.dp)) {
                Heading(if (plan.on) "What you read" else "What would you like each day?", style = Type.heading)
                Choice("Philosophy", "One card a day for 40 days, place after place", plan.cards) { on -> m.editPlan { it.copy(cards = on, facts = it.facts || !on) } }
                Choice("Facts", "One fact a day that you have not read", plan.facts) { on -> m.editPlan { it.copy(facts = on, cards = it.cards || !on) } }
                if (plan.facts) {
                    Text("Topics for your facts", color = tones.ink, style = Type.strong)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TopicPill("All", plan.topics.isEmpty()) { m.editPlan { it.copy(topics = emptySet()) } }
                        m.content.topics.forEachIndexed { i, t -> TopicPill(t.name, i in plan.topics) { m.editPlan { it.copy(topics = if (i in it.topics) it.topics - i else it.topics + i) } } }
                    }
                    if (plan.on && m.ready && plan.fact(m.content, p.seen, m.today) == null) { Text("You have read every fact in these topics. Choose another topic, or read them again.", color = tones.ink, style = Type.body); QuietButton("Read them again") { m.editPlan { it.copy(again = m.today) } } }
                }
                if (!plan.on) MainButton("Start the plan", Modifier.padding(top = 6.dp).fillMaxWidth()) { m.editPlan { it.copy(on = true) }; m.say("Your plan starts today") }
            }
            if (plan.on) {
                Column(Modifier.fillMaxWidth().clip(Round).background(tones.surface).padding(20.dp), Arrangement.spacedBy(12.dp)) { Heading("Reminder", style = Type.heading); ReminderChoice(m); Text("It stays silent on days when you have already finished.", color = tones.soft, style = Type.label) }
                QuietButton("Turn the plan off", Modifier.fillMaxWidth()) { m.editPlan { it.copy(on = false) }; m.say("The plan is off. Your days are kept.") }
            }
        }
    }
}

@Composable
private fun Choice(title: String, note: String, on: Boolean, change: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = change), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) { Text(title, color = tones.ink, style = Type.strong); Text(note, color = tones.soft, style = Type.label) }
    Switch(on, null)
}

@Composable
private fun TopicPill(text: String, on: Boolean, onClick: () -> Unit) = Box(Modifier.padding(vertical = 4.dp).heightIn(min = 48.dp).clip(CircleShape).background(if (on) tones.ink else tones.bg).toggleable(on, role = Role.Checkbox) { onClick() }.padding(18.dp, 13.dp)) { Text(text, color = if (on) tones.bg else tones.ink, style = Type.label) }

/** The 40 days, five to a place. A finished day opens its card again. */
@Composable
private fun Course(m: AppModel, plan: Plan, go: (String) -> Unit) = Column(Modifier.fillMaxWidth().clip(Round).background(tones.surface).padding(20.dp), Arrangement.spacedBy(6.dp)) {
    val now = plan.day(m.today); val done = plan.days.size; val total = m.content.course.size
    Heading("$done of $total days done"); Bar(done / total.toFloat(), Modifier.padding(vertical = 4.dp))
    m.content.places.forEachIndexed { row, place ->
        Text(place.name, Modifier.padding(top = 8.dp), tones.soft, style = Type.label)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
            for (i in row * 5 until row * 5 + 5) {
                val c = m.content.course[i]; val open = i < done || i == now
                Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape).background(if (i < done) tones.ink else tones.bg).then(if (i == now) Modifier.border(2.5.dp, tones.accent, CircleShape) else Modifier)
                    .then(if (open) Modifier.clickable(role = Role.Button) { go("card/${c.id}") } else Modifier)
                    .semantics { contentDescription = "Day ${i + 1}, " + (if (i < done) "${c.title}, done" else if (i == now) "${c.title}, today" else "still to come") }, Alignment.Center) {
                    Text("${i + 1}", Modifier.clearAndSetSemantics { }, if (i < done) tones.bg else if (i == now) tones.ink else tones.soft, style = Type.label)
                }
            }
        }
    }
}

/** One month, with a mark for the card and one for the fact on each day that something was read. */
@Composable
private fun Month(m: AppModel, plan: Plan) {
    var back by rememberSaveable { mutableIntStateOf(0) }
    val today = LocalDate.parse(m.today); val month = YearMonth.from(today).minusMonths(back.toLong())
    Column(Modifier.fillMaxWidth().clip(Round).background(tones.surface).padding(16.dp), Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Heading(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), Modifier.weight(1f).padding(start = 4.dp), Type.heading)
            RoundButton(Icons.BACK, "Earlier month", back = tones.bg) { back++ }
            if (back > 0) RoundButton(Icons.NEXT, "Later month", back = tones.bg) { back-- }
        }
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }) { listOf("M", "T", "W", "T", "F", "S", "S").forEach { Box(Modifier.weight(1f), Alignment.Center) { Text(it, color = tones.soft, style = Type.small) } } }
        val first = month.atDay(1).dayOfWeek.value - 1
        for (week in 0..(first + month.lengthOfMonth() - 1) / 7) Row(Modifier.fillMaxWidth()) {
            for (k in 0..6) {
                val n = week * 7 + k - first + 1
                if (n !in 1..month.lengthOfMonth()) Box(Modifier.weight(1f)) else {
                    val d = month.atDay(n).toString(); val card = d in plan.days; val fact = d in plan.log
                    Column(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "$n " + listOfNotNull("card read".takeIf { card }, "fact read".takeIf { fact }).joinToString(" and ").ifEmpty { "nothing read" } }.padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(32.dp).clip(CircleShape).background(if (d == m.today) tones.ink else Color.Transparent), Alignment.Center) { Text("$n", Modifier.clearAndSetSemantics { }, if (d == m.today) tones.bg else tones.ink, style = Type.small) }
                        Row(Modifier.padding(top = 2.dp).heightIn(min = 7.dp), Arrangement.spacedBy(3.dp)) { if (card) Mark(tones.accent); if (fact) Mark(FACT) }
                    }
                }
            }
        }
        Row(Modifier.padding(4.dp, 8.dp, 4.dp, 0.dp), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) { Mark(tones.accent); Text("Card", Modifier.padding(end = 12.dp), tones.soft, style = Type.small); Mark(FACT); Text("Fact", color = tones.soft, style = Type.small) }
    }
}
private val FACT = hex("#2F9E94")
@Composable private fun Mark(c: Color) = Box(Modifier.size(7.dp).clip(CircleShape).background(c))

/** The end of the course: what the reader kept, and a way to begin again. */
@Composable
private fun Finished(m: AppModel, p: Progress, go: (String) -> Unit) = Column(Modifier.fillMaxWidth().clip(Round).background(tones.surface).padding(vertical = 20.dp), Arrangement.spacedBy(12.dp)) {
    val side = Modifier.padding(horizontal = 20.dp); val saved = m.content.cards.filter { it.id in p.fav }; val notes = p.notes.sortedByDescending { it.at }.take(3)
    Heading("You finished the 40 days", side)
    Text("Forty cards, one at a time. " + if (saved.isEmpty() && notes.isEmpty()) "Any card can be opened again below." else "This is what you kept along the way.", side, tones.ink, style = Type.body)
    if (saved.isNotEmpty()) LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) { items(saved, key = { it.id }) { c -> WisdomCard(c, m.content, c.id in p.read, Modifier.width(128.dp), style = Type.strong) { go("card/${c.id}") } } }
    notes.forEach { n -> Column(side.fillMaxWidth().clip(Round).background(tones.bg).padding(16.dp, 12.dp)) { Text(m.content.card(n.card)?.title.orEmpty(), color = tones.soft, style = Type.label); Text(n.text, color = tones.ink, style = Type.body) } }
    QuietButton("Start the 40 days again", side.fillMaxWidth()) { val old = p.plan.days; m.editPlan { it.copy(days = emptyList()) }; m.say("Day 1 is ready") { m.editPlan { it.copy(days = old) } } }
}
