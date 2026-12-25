package io.github.vishalrajpurohit98.ashvattha.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import io.github.vishalrajpurohit98.ashvattha.AppModel
import io.github.vishalrajpurohit98.ashvattha.Fact
import io.github.vishalrajpurohit98.ashvattha.Progress
import io.github.vishalrajpurohit98.ashvattha.Topic
import kotlin.math.absoluteValue

/** Each topic has a light and a deep colour. White text is clear on both. */
private val INKS = listOf("#5B4FC9" to "#2C2370", "#C93356" to "#6D1236", "#2B4A94" to "#0D1238", "#1F7A54" to "#0B3A2A", "#B45A14" to "#6B2A12")
private fun Modifier.topic(t: Int) = background(Brush.linearGradient(INKS[t].let { listOf(hex(it.first), hex(it.second)) }))

@Composable
fun TopicTile(m: AppModel, i: Int, t: Topic, onClick: () -> Unit) =
    Box(Modifier.width(148.dp).press(onClick = onClick).clip(Round).topic(i).heightIn(min = 148.dp)) {
        Glyph(m.content.symbols.getValue(t.symbol), Color.White.copy(alpha = .2f), Modifier.align(Alignment.TopEnd).offset(22.dp, (-14).dp).size(112.dp), 48f, 2f)
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) { Text(t.name, color = Color.White, style = Type.heading); Text("${m.content.facts.count { it.topic == i }} facts", color = Color.White.copy(alpha = .9f), style = Type.small) }
    }

/** One question on the Today screen. */
@Composable
fun FactTile(m: AppModel, f: Fact, modifier: Modifier, onClick: () -> Unit) =
    Box(modifier.press(onClick = onClick).clip(Round).topic(f.topic)) {
        Glyph(m.content.symbols.getValue(f.symbol), Color.White.copy(alpha = .16f), Modifier.align(Alignment.BottomEnd).offset(24.dp, 26.dp).size(150.dp), 48f, 2f)
        Column(Modifier.padding(20.dp), Arrangement.spacedBy(6.dp)) {
            Text("Fact of the day: ${m.content.topics[f.topic].name}", color = Color.White.copy(alpha = .9f), style = Type.label)
            Text(f.question, color = Color.White, style = Type.title); Text("Guess first, then tap", Modifier.padding(top = 4.dp), Color.White.copy(alpha = .9f), style = Type.small)
        }
    }

/** Facts to swipe through. Each shows a question, and turns over to the answer. [start] is a topic number or the id of one fact. */
@Composable
fun FactsScreen(m: AppModel, p: Progress, start: String, back: () -> Unit, go: (String) -> Unit) {
    val names = listOf("All") + m.content.topics.map { it.name } + "Saved"
    var pick by rememberSaveable { mutableIntStateOf(start.toIntOrNull()?.plus(1) ?: 0) }
    // A fact that is removed from the saved ones stays until the reader leaves the list.
    val list = remember(pick, m.content) { m.content.facts.filter { pick == 0 || (if (pick == names.lastIndex) it.id in p.facts else it.topic == pick - 1) } }
    Column(Modifier.fillMaxSize().background(tones.bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.padding(20.dp, 12.dp, 20.dp, 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { RoundButton(Icons.BACK, "Back", onClick = back); Heading("Facts", Modifier.weight(1f)) }
        Pills(names, names[pick], Modifier.padding(vertical = 6.dp)) { pick = names.indexOf(it) }
        if (list.isEmpty()) Text("Nothing saved yet. Tap the heart on a fact to keep it here.", Modifier.padding(20.dp, 32.dp), tones.ink, style = Type.body)
        else key(pick) {
            val state = rememberPagerState(if (pick == 0) list.indexOfFirst { it.id == start }.coerceAtLeast(0) else 0) { list.size }
            HorizontalPager(state, Modifier.weight(1f).padding(vertical = 10.dp), PaddingValues(horizontal = 24.dp), pageSpacing = 14.dp, key = { list[it].id }) { i ->
                Box(Modifier.fillMaxSize().graphicsLayer { val far = (state.currentPage - i + state.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f); scaleX = 1 - .06f * far; scaleY = scaleX }, Alignment.Center) { FactCard(m, list[i], list[i].id in p.facts, state.settledPage == i, go) }
            }
            Text("${state.currentPage + 1} of ${list.size}", Modifier.align(Alignment.CenterHorizontally).padding(bottom = 14.dp), tones.soft, style = Type.label)
        }
    }
}

@Composable
private fun FactCard(m: AppModel, f: Fact, saved: Boolean, here: Boolean, go: (String) -> Unit) {
    var turned by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(here) { if (!here) turned = false }
    val turn by animateFloatAsState(if (turned) 180f else 0f, spring(dampingRatio = .75f, stiffness = Spring.StiffnessLow), label = "turn")
    Box(Modifier.widthIn(max = 560.dp).fillMaxSize().graphicsLayer { rotationY = turn; cameraDistance = 16 * density }) {
        if (turn < 90f) Box(Modifier.fillMaxSize().press("Turn over") { turned = true }.clip(Big).topic(f.topic)) {
            Glyph(m.content.symbols.getValue(f.symbol), Color.White.copy(alpha = .15f), Modifier.align(Alignment.BottomEnd).offset(56.dp, 40.dp).size(320.dp), 48f, 1.6f)
            Text(m.content.topics[f.topic].name, Modifier.padding(24.dp), Color.White.copy(alpha = .9f), style = Type.label)
            Text(f.question, Modifier.align(Alignment.CenterStart).padding(24.dp), Color.White, style = Type.display)
            Text("Guess first, then tap", Modifier.align(Alignment.BottomStart).padding(24.dp).clip(CircleShape).background(Color.White).padding(20.dp, 12.dp), hex(INKS[f.topic].second), style = Type.label)
        }
        else Reading(m, Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }.clip(Big).background(tones.surface)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Row(Modifier.fillMaxWidth().topic(f.topic).padding(24.dp, 18.dp, 14.dp, 18.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    Text(f.question, Modifier.weight(1f), Color.White, style = Type.label)
                    RoundButton(Icons.HEART, if (saved) "Remove from saved" else "Save this fact", on = saved, back = Color.Black.copy(alpha = .3f), ink = Color.White) { m.toggleFact(f.id) }
                }
                Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
                    Heading(f.answer); Text(f.why, color = tones.ink, style = Type.body)
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(tones.bg).padding(18.dp)) { Text("Why it matters", color = tones.ink, style = Type.strong); Text(f.use, Modifier.padding(top = 2.dp), tones.ink, style = Type.body) }
                    Text("Source: ${f.source}", color = tones.soft, style = Type.small)
                    QuietButton("Related card: ${m.content.card(f.card)!!.title}") { go("card/${f.card}") }
                    Spacer(Modifier.size(4.dp))
                }
            }
        }
    }
}

private val Big = RoundedCornerShape(30.dp)
