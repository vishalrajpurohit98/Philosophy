package io.github.vishalrajpurohit98.ashvattha.ui

import io.github.vishalrajpurohit98.ashvattha.Progress
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.vishalrajpurohit98.ashvattha.AppModel
import io.github.vishalrajpurohit98.ashvattha.Content
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun Questions(m: AppModel, back: () -> Unit, go: (String) -> Unit) {
    var asked by rememberSaveable { mutableIntStateOf(0) }
    LazyColumn(Modifier.fillMaxSize().background(tones.bg).statusBarsPadding(), contentPadding = PaddingValues(bottom = 60.dp)) {
        item { BackLine("Big questions", back) }
        item {
            Text("Five thinkers answer one question.", Modifier.padding(horizontal = 20.dp), tones.soft, style = Type.body)
            Pills(m.content.questions.map { it.q }, m.content.questions[asked].q, Modifier.padding(vertical = 10.dp)) { q -> asked = m.content.questions.indexOfFirst { it.q == q } }
        }
        val question = m.content.questions[asked]
        itemsIndexed(question.answers) { i, (text, from) ->
            val s = m.content.sages[i]
            Row(Modifier.padding(20.dp, 6.dp).fillMaxWidth().clip(Round).background(tones.surface).padding(16.dp), Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(52.dp).clip(CircleShape).background(if (s.back.equals("#fff", true)) hex("#DAD6F6") else hex(s.back)), Alignment.Center) { Glyph(m.content.symbols.getValue(s.symbol), hex(s.ink), Modifier.size(32.dp), 48f, 2.2f) }
                Column { Heading(s.name, style = Type.heading); Text(text, Modifier.padding(vertical = 4.dp), tones.ink, style = Type.body); Text(from, color = tones.soft, style = Type.small) }
            }
        }
        item {
            Column(Modifier.padding(20.dp, 6.dp).fillMaxWidth().clip(Round).background(tones.ink).padding(18.dp)) {
                Text("Where they meet and part", color = tones.bg, style = Type.heading); Text(question.meet, Modifier.padding(top = 6.dp), tones.bg, style = Type.body)
            }
        }
        item { Heading("Web of ideas", Modifier.padding(20.dp, 32.dp, 20.dp, 4.dp)); Text("Tap an idea to bring it to the centre.", Modifier.padding(horizontal = 20.dp), tones.soft, style = Type.body); Web(m.content, go) }
    }
}

/** The stories told in pictures, then the story of every card. */
@Composable
fun Stories(m: AppModel, p: Progress, back: () -> Unit, go: (String) -> Unit) {
    var show by rememberSaveable { mutableIntStateOf(0) }
    val tales = m.content.tales.indices.filter { shows(show, "t$it" in p.stories) }; val cards = m.content.cards.filter { shows(show, it.id in p.stories) }
    LazyVerticalGrid(GridCells.Adaptive(130.dp), Modifier.fillMaxSize().background(tones.bg).statusBarsPadding(), contentPadding = PaddingValues(20.dp, 0.dp, 20.dp, 60.dp), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) { Bleed { BackLine("Stories", back) } }
        item(span = { GridItemSpan(maxLineSpan) }) { ReadSwitch(show, m.content.tales.size + m.content.cards.size - p.stories.size, p.stories.size) { show = it } }
        items(tales, key = { "t$it" }, span = { GridItemSpan(maxLineSpan) }) { i -> TaleCard(m, i, Modifier.fillMaxWidth(), "t$i" in p.stories) { go("tale/$i") } }
        if (cards.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Heading("One for every card", Modifier.padding(top = 14.dp)) }
        items(cards, key = { it.id }) { c -> WisdomCard(c, m.content, c.id in p.stories, Modifier, c.story.title) { go("card/${c.id}/1") } }
        if (tales.isEmpty() && cards.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Text(nothing(show), Modifier.padding(vertical = 32.dp), tones.ink, style = Type.body) }
    }
}

@Composable
fun TaleCard(m: AppModel, i: Int, modifier: Modifier, read: Boolean, onClick: () -> Unit) {
    val t = m.content.tales[i]
    Column(modifier.press(onClick = onClick).clip(Round).background(tones.surface)) {
        Scene("t_${i}_${if (i == 1) 1 else 3}", null, Modifier.fillMaxWidth().aspectRatio(1.6f))
        Column(Modifier.padding(16.dp, 14.dp)) { Heading(t.title, style = Type.heading); Text(if (read) "Read, ${t.from}" else t.from, color = tones.soft, style = Type.small) }
    }
}

@Composable
private fun Web(c: Content, go: (String) -> Unit) {
    var centre by rememberSaveable { mutableStateOf("Atman") }
    val links = remember(centre) { c.linked(centre) }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(12.dp), Alignment.Center) {
        val side = minOf(maxWidth, 420.dp); val px = with(LocalDensity.current) { side.toPx() }
        val r = px / 2 - with(LocalDensity.current) { 50.dp.toPx() }; val ink = tones.line
        fun spot(name: String): Offset = links.indexOf(name).let { i -> if (i < 0) Offset.Zero else (-PI / 2 + i * 2 * PI / links.size).let { Offset((cos(it) * r).toFloat(), (sin(it) * r).toFloat()) } }
        Box(Modifier.size(side), Alignment.Center) {
            val places = c.ideas.associate { idea ->
                val to = spot(idea.name)
                idea.name to animateIntOffsetAsState(IntOffset(to.x.roundToInt(), to.y.roundToInt()), spring(dampingRatio = .8f, stiffness = 140f), label = idea.name)
            }
            Canvas(Modifier.fillMaxSize()) { links.forEach { n -> places.getValue(n).value.let { drawLine(ink, center, center + Offset(it.x.toFloat(), it.y.toFloat()), 2.dp.toPx()) } } }
            c.ideas.forEach { idea ->
                val here = idea.name == centre; val shown = here || idea.name in links
                val seen by animateFloatAsState(if (shown) 1f else 0f, label = "seen")
                if (seen > .01f) Box(Modifier.offset { places.getValue(idea.name).value }.graphicsLayer { alpha = seen; scaleX = .6f + .4f * seen; scaleY = scaleX }.size(if (here) 112.dp else 96.dp).clip(CircleShape)
                    .background(if (here) tones.ink else tones.surface).clickable(enabled = shown && !here) { centre = idea.name }, Alignment.Center) {
                    Text(if (idea.name == "Consciousness") "Conscious-\nness" else idea.name, color = if (here) tones.bg else tones.ink, style = if (here) Type.heading else Type.label, textAlign = TextAlign.Center)
                }
            }
        }
    }
    val idea = c.ideas.first { it.name == centre }
    Column(Modifier.padding(horizontal = 20.dp)) {
        Heading(idea.name); Text(idea.about, Modifier.padding(top = 4.dp, bottom = 8.dp), tones.ink, style = Type.body)
        Pills(idea.cards.map { c.card(it)!!.title }, null, edge = 0.dp) { t -> go("card/${c.cards.first { it.title == t }.id}") }
    }
}

@Composable
fun TaleScreen(m: AppModel, p: Progress, i: Int, back: () -> Unit, open: (String) -> Unit) {
    val t = m.content.tales[i]; val state = rememberPagerState { t.scenes.size }; val scope = rememberCoroutineScope(); val last = state.currentPage == t.scenes.lastIndex
    Column(Modifier.fillMaxSize().background(tones.bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.padding(20.dp, 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { RoundButton(Icons.BACK, "Back", onClick = back); Heading(t.title, Modifier.weight(1f)); val read = "t$i" in p.stories; RoundButton(Icons.CHECK, if (read) "Mark as not read" else "Mark as read", on = read) { m.toggleStory("t$i") } }
        HorizontalPager(state, Modifier.weight(1f)) { n -> Reading(m) {
            // The picture moves in slowly while its page is open.
            val zoom by animateFloatAsState(if (state.settledPage == n) 1.08f else 1f, tween(7000), label = "zoom")
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp, 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.widthIn(max = 720.dp).fillMaxWidth().aspectRatio(1.6f).clip(Round)) { Scene("t_${i}_$n", "Scene ${n + 1}", Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom }) }
                Text(t.scenes[n], Modifier.widthIn(max = 720.dp).padding(top = 22.dp), tones.ink, style = Type.body.copy(fontSize = Type.heading.fontSize, lineHeight = Type.title.lineHeight * 1.05f))
            }
        } }
        Row(Modifier.fillMaxWidth().padding(20.dp, 12.dp), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) {
            t.scenes.indices.forEach { n -> val w by animateFloatAsState(if (n == state.currentPage) 26f else 8f, label = "dot"); Box(Modifier.width(w.dp).height(8.dp).clip(CircleShape).background(if (n == state.currentPage) tones.accent else tones.line)) }
            Spacer(Modifier.weight(1f))
            MainButton(if (last) "Open its card" else "Next") { if (last) open(t.card) else scope.launch { state.animateScrollToPage(state.currentPage + 1) } }
        }
    }
}
