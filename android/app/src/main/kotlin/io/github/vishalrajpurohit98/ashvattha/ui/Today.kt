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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import io.github.vishalrajpurohit98.ashvattha.AppModel
import io.github.vishalrajpurohit98.ashvattha.Card
import io.github.vishalrajpurohit98.ashvattha.Progress
import kotlin.math.abs
import kotlin.random.Random

@Composable
fun Today(m: AppModel, p: Progress, go: (String) -> Unit, tab: (Int) -> Unit) {
    var mood by rememberSaveable { mutableStateOf<String?>(null) }
    var deal by rememberSaveable { mutableStateOf(Random.nextInt()) }
    val hand = remember(mood, deal) { m.content.cards.filter { mood == null || mood in it.moods }.shuffled(Random(deal)).take(6) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopLine("Ashvattha", m.droneOn, m::toggleDrone) { go("settings") }
        Heading("What is on your mind?", Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        Pills(m.content.moods, mood) { mood = if (mood == it) null else it; deal = Random.nextInt() }
        key(mood, deal) { Hand(hand, m, p, go) }

        val c = m.daily
        Column(Modifier.padding(horizontal = 20.dp), Arrangement.spacedBy(16.dp)) {
            Heading("Today’s card")
            Box(Modifier.fillMaxWidth().press { go("card/${c.id}") }.clip(Round).landscape(c.art, low = true).heightIn(min = 230.dp), Alignment.BottomStart) {
                Column(Modifier.padding(20.dp)) {
                    Text(c.now, color = Color.White, style = Type.title)
                    Text("An old line about this moment, from ${c.ref}.", Modifier.padding(top = 8.dp), Color.White.copy(alpha = .9f), style = Type.small)
                }
            }
            Column(Modifier.fillMaxWidth().press { tab(1) }.clip(Round).background(tones.surface).padding(20.dp), Arrangement.spacedBy(10.dp)) {
                Heading(if (p.read.isEmpty()) "Start the journey" else "Continue the journey", style = Type.heading)
                Text("${p.read.size} of 30 cards read", color = tones.soft, style = Type.label)
                Bar(p.read.size / 30f)
            }
            Row(Modifier.fillMaxWidth().press { tab(4) }.clip(Round).background(tones.surface).padding(20.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                Glyph(Icons.TREE, tones.accent, Modifier.width(34.dp).aspectRatio(1f))
                Column { Heading("Your tree", style = Type.heading); Text(if (p.leaves == 0) "Write one reflection to grow the first leaf." else "${p.leaves} ${if (p.leaves == 1) "leaf" else "leaves"} so far", color = tones.soft, style = Type.label) }
            }
            Spacer(Modifier)
        }
    }
}

/** A hand of cards to swipe through. The middle card is the largest, and it turns over when tapped. */
@Composable
private fun Hand(hand: List<Card>, m: AppModel, p: Progress, go: (String) -> Unit) {
    val state = rememberPagerState { hand.size }
    HorizontalPager(state, Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 28.dp), PaddingValues(horizontal = 20.dp), PageSize.Fixed(264.dp), beyondViewportPageCount = 1, key = { hand[it].id }) { i ->
        FlipCard(hand[i], m, hand[i].id in p.read, i == state.settledPage, Modifier.graphicsLayer {
            val off = abs((state.currentPage - i) + state.currentPageOffsetFraction).coerceAtMost(1f)
            scaleX = 1 - .08f * off; scaleY = scaleX
        }.width(264.dp).padding(end = 14.dp)) { go("card/${hand[i].id}") }
    }
}

@Composable
fun FlipCard(c: Card, m: AppModel, read: Boolean, current: Boolean, modifier: Modifier, open: () -> Unit) {
    var back by rememberSaveable { mutableStateOf(false) }
    val turn by animateFloatAsState(if (back) 180f else 0f, spring(dampingRatio = .72f, stiffness = Spring.StiffnessLow), label = "turn")
    val buzz = LocalHapticFeedback.current
    LaunchedEffect(current) { if (!current) back = false }
    Box(modifier.press(if (back) "Turn back" else "Turn over") { back = !back; buzz.performHapticFeedback(HapticFeedbackType.LongPress); if (back) m.markRead(c) }
        .aspectRatio(5 / 7f).graphicsLayer { rotationY = turn; cameraDistance = 14 * density; shape = Round; clip = true }) {
        if (turn < 90f) Box(Modifier.fillMaxSize().landscape(c.art)) { CardFace(c, m.content, read, c.title, Type.title, 20.dp) }
        else Column(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }.background(Brush.verticalGradient(listOf(hex(c.art.ink[2]), hex(c.art.deep)))).padding(20.dp)) {
            Text(c.shortRef, color = Color.White.copy(alpha = .85f), style = Type.label)
            Column(Modifier.weight(1f).padding(vertical = 10.dp).verticalScroll(rememberScrollState())) { Text(c.meaning, color = Color.White, style = Type.title.copy(fontSize = Type.heading.fontSize * 1.08f, lineHeight = Type.title.lineHeight)) }
            MainButton("Read more", Modifier.widthIn(min = 120.dp), back = Color.White, ink = hex(c.art.deep), onClick = open)
        }
    }
}
