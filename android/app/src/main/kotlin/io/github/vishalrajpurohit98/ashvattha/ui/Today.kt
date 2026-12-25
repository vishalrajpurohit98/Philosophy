package io.github.vishalrajpurohit98.ashvattha.ui

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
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
    val hand = remember(mood, deal, m.content) { m.content.cards.filter { mood == null || mood in it.moods }.shuffled(Random(deal)).take(6) }
    val c = m.daily
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopLine("Ashvattha", m.droneOn, m::toggleDrone) { go("settings") }
        // One card for the day comes first. Everything else waits below it.
        Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().growing(c.id) { go("card/${c.id}") }.clip(RoundedCornerShape(32.dp)).landscape(c.art).heightIn(min = 460.dp)) {
            Row(Modifier.padding(18.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Text("Today’s card", Modifier.clip(CircleShape).background(hex(c.art.deep).copy(alpha = .55f)).padding(14.dp, 8.dp), Color.White, style = Type.label)
            }
            Column(Modifier.align(Alignment.BottomStart).padding(22.dp)) {
                Text(c.title, color = Color.White, style = Type.display)
                Text(c.meaning, Modifier.padding(top = 4.dp, bottom = 16.dp), Color.White.copy(alpha = .94f), style = Type.body)
                Text("Read today’s card", Modifier.clip(CircleShape).background(Color.White).padding(22.dp, 13.dp), hex(c.art.deep), style = Type.label)
            }
        }
        Heading("What is on your mind?", Modifier.padding(20.dp, 34.dp, 20.dp, 8.dp))
        Pills(m.content.moods, mood) { mood = if (mood == it) null else it; deal = Random.nextInt() }
        key(mood, deal) { Hand(hand, m, p, go) }
        Row(Modifier.padding(horizontal = 20.dp).height(IntrinsicSize.Max), Arrangement.spacedBy(12.dp)) {
            Tile(Icons.JOURNEY, "Journey", "${p.read.size} of ${m.content.cards.size} cards read", Modifier.weight(1f)) { tab(1) }
            Tile(Icons.TREE, "Your tree", if (p.leaves == 0) "No leaves yet" else "${p.leaves} ${if (p.leaves == 1) "leaf" else "leaves"}", Modifier.weight(1f)) { tab(4) }
        }
        val fact = m.content.factOfTheDay()
        FactTile(m, fact, Modifier.padding(20.dp, 12.dp, 20.dp, 0.dp).fillMaxWidth()) { go("facts/${fact.id}") }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Tile(icon: String, title: String, text: String, modifier: Modifier, onClick: () -> Unit) =
    Column(modifier.fillMaxHeight().press(onClick = onClick).clip(Round).background(tones.surface).padding(18.dp), Arrangement.spacedBy(4.dp)) {
        Glyph(icon, tones.accent, Modifier.size(26.dp)); Heading(title, Modifier.padding(top = 6.dp), Type.heading); Text(text, color = tones.soft, style = Type.small)
    }

/** A hand of cards to swipe through. The middle card is the largest, and it turns over when tapped. */
@Composable
private fun Hand(hand: List<Card>, m: AppModel, p: Progress, go: (String) -> Unit) {
    val state = rememberPagerState { hand.size }
    HorizontalPager(state, Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 28.dp), PaddingValues(horizontal = 20.dp), PageSize.Fixed(232.dp), beyondViewportPageCount = 1, key = { hand[it].id }) { i ->
        FlipCard(hand[i], m, hand[i].id in p.read, i == state.settledPage, Modifier.graphicsLayer {
            val off = abs((state.currentPage - i) + state.currentPageOffsetFraction).coerceAtMost(1f)
            scaleX = 1 - .08f * off; scaleY = scaleX
        }.width(232.dp).padding(end = 14.dp)) { go("card/${hand[i].id}") }
    }
}

@Composable
fun FlipCard(c: Card, m: AppModel, read: Boolean, current: Boolean, modifier: Modifier, open: (() -> Unit)?) {
    var back by rememberSaveable { mutableStateOf(false) }
    val turn by animateFloatAsState(if (back) 180f else 0f, spring(dampingRatio = .72f, stiffness = Spring.StiffnessLow), label = "turn")
    val buzz = LocalHapticFeedback.current
    LaunchedEffect(current) { if (!current) back = false }
    Box(modifier.press(if (back) "Turn back" else "Turn over") { back = !back; buzz.performHapticFeedback(HapticFeedbackType.LongPress); if (back && open != null) m.markRead(c) }
        .aspectRatio(5 / 7f).graphicsLayer { rotationY = turn; cameraDistance = 14 * density; shape = Round; clip = true }) {
        if (turn < 90f) Box(Modifier.fillMaxSize().landscape(c.art)) { CardFace(c, m.content, read, c.title, Type.title, 20.dp) }
        else Column(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }.background(Brush.verticalGradient(listOf(hex(c.art.ink[2]), hex(c.art.deep)))).padding(20.dp)) {
            Text(c.shortRef, color = Color.White.copy(alpha = .85f), style = Type.label)
            Column(Modifier.weight(1f).padding(vertical = 10.dp).verticalScroll(rememberScrollState())) { Text(c.meaning, color = Color.White, style = Type.title.copy(fontSize = Type.heading.fontSize * 1.08f, lineHeight = Type.title.lineHeight)) }
            if (open != null) MainButton("Read more", Modifier.widthIn(min = 120.dp), back = Color.White, ink = hex(c.art.deep), onClick = open)
        }
    }
}
