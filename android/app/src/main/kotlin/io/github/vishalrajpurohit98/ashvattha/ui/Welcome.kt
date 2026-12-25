package io.github.vishalrajpurohit98.ashvattha.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vishalrajpurohit98.ashvattha.AppModel
import io.github.vishalrajpurohit98.ashvattha.Party
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private class Bit(r: Random) { val x = r.nextFloat(); val from = r.nextFloat() * .35f; val sway = 14 + r.nextFloat() * 34; val turn = r.nextFloat() * 720 - 360; val size = .7f + r.nextFloat() * .9f; val color = r.nextInt(8); val phase = r.nextFloat() * 6 }

/** Leaves drift over the screen for two seconds. For a lit place, its card rises in the middle as well. */
@Composable
fun Celebration(m: AppModel, party: Party, done: () -> Unit) {
    val time = remember { Animatable(0f) }; val rise = remember { Animatable(0f) }; val buzz = LocalHapticFeedback.current
    val bits = remember { Random(party.hashCode()).let { r -> List(if (party.place == null) 16 else 34) { Bit(r) } } }
    val leaves = remember { m.content.places.indices.map { hex(m.content.face(it).art.sky[1]) } }
    LaunchedEffect(Unit) {
        buzz.performHapticFeedback(HapticFeedbackType.LongPress)
        launch { rise.animateTo(1f, spring(dampingRatio = .6f, stiffness = 220f)) }
        time.animateTo(1f, tween(2100, easing = LinearEasing))
        if (party.place != null) delay(1900) // time to read the name, also when animations are off
        done()
    }
    Canvas(Modifier.fillMaxSize()) {
        val dp = density
        bits.forEach { b ->
            val t = ((time.value - b.from) / (1 - b.from)).coerceIn(0f, 1f)
            if (t > 0f && t < 1f) withTransform({
                translate(b.x * size.width + sin(t * 2 * PI.toFloat() + b.phase) * b.sway * dp, -40 * dp + t * (size.height + 80 * dp)); rotate(b.turn * t, Offset.Zero); scale(b.size * dp, b.size * dp, Offset.Zero)
            }) { drawPath(Bark.leaf, leaves[b.color], ((1 - t) * 1.6f).coerceAtMost(1f)) }
        }
    }
    party.place?.let { i ->
        val place = m.content.places[i]; val art = m.content.face(i).art
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = rise.value.coerceIn(0f, 1f) }.background(Color.Black.copy(alpha = .5f)).clickable(null, null, onClickLabel = "Close", onClick = done), Alignment.Center) {
            Box(Modifier.graphicsLayer { val s = .7f + .3f * rise.value; scaleX = s; scaleY = s; translationY = (1 - rise.value) * 120.dp.toPx() }.width(280.dp).clip(RoundedCornerShape(32.dp)).landscape(art).height(380.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                Column(Modifier.align(Alignment.BottomStart).padding(24.dp)) { Text("${place.name} is lit", color = Color.White, style = Type.display); Text("You have read all five of its cards.", color = Color.White.copy(alpha = .92f), style = Type.body) }
            }
        }
    }
}

private val PURPOSES = listOf(Triple("Calm my mind", "Draw a card for how you feel", 0), Triple("Understand the Gita and Upanishads", "Follow the journey, one place at a time", 1), Triple("Ask big questions", "Hear five thinkers on one question", 2), Triple("Build a daily habit", "One card a day, with a quiet reminder", 0))

/** Three short screens for a new reader. [done] gets the main screen to start on. */
@Composable
fun Welcome(m: AppModel, done: (Int) -> Unit) {
    val state = rememberPagerState { 3 }; val scope = rememberCoroutineScope(); var purpose by rememberSaveable { mutableIntStateOf(-1) }
    val sample = m.content.card("g247")!!
    Column(Modifier.fillMaxSize().background(tones.bg).clickable(null, null) { }.statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(20.dp, 10.dp), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) {
            repeat(3) { Box(Modifier.width(if (it == state.currentPage) 26.dp else 8.dp).height(8.dp).clip(CircleShape).background(if (it == state.currentPage) tones.accent else tones.line)) }
            Spacer(Modifier.weight(1f)); Text("Skip", Modifier.clip(CircleShape).clickable(role = Role.Button) { done(0) }.padding(14.dp, 12.dp), tones.soft, style = Type.label)
        }
        HorizontalPager(state, Modifier.weight(1f).widthIn(max = 560.dp)) { page ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp, 12.dp), Arrangement.spacedBy(12.dp)) {
                when (page) {
                    0 -> {
                        Heading("What brings you here?", style = Type.display); Text("Old words for today’s life, from the Gita, the Upanishads and thinkers around the world.", Modifier.padding(bottom = 6.dp), tones.soft, style = Type.body)
                        PURPOSES.forEachIndexed { i, (title, text, _) ->
                            val on = purpose == i
                            Column(Modifier.fillMaxWidth().clip(Round).background(if (on) tones.ink else tones.surface).selectable(on, role = Role.RadioButton) { purpose = i }.padding(18.dp, 15.dp)) { Text(title, color = if (on) tones.bg else tones.ink, style = Type.strong); Text(text, color = if (on) tones.bg else tones.soft, style = Type.label) }
                        }
                    }
                    1 -> {
                        Heading("Every card has two sides", style = Type.display); Text("Tap this one to turn it over.", color = tones.soft, style = Type.body)
                        FlipCard(sample, m, false, state.currentPage == 1, Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp).width(250.dp), null)
                        Text("Behind it are a story, a practice for today and a place for your own thoughts.", color = tones.ink, style = Type.body)
                    }
                    else -> {
                        Heading("Make it yours", style = Type.display); Text("You can change all of this later in Settings.", color = tones.soft, style = Type.body)
                        Column(Modifier.fillMaxWidth().clip(Round).background(tones.surface).padding(18.dp), Arrangement.spacedBy(8.dp)) {
                            Text("Read in", color = tones.ink, style = Type.strong)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("English" to false, "Hinglish" to true).forEach { (t, h) -> Pill(t, m.content.hinglish == h, back = if (m.content.hinglish == h) tones.ink else tones.bg) { m.pickLanguage(h) } } }
                            Text(sample.meaning, color = tones.ink, style = Type.body)
                        }
                        Column(Modifier.fillMaxWidth().clip(Round).background(tones.surface).padding(18.dp), Arrangement.spacedBy(8.dp)) { Text("Daily reminder", color = tones.ink, style = Type.strong); ReminderChoice(m) }
                    }
                }
            }
        }
        MainButton(if (state.currentPage == 2) "Begin" else "Next", Modifier.padding(20.dp, 12.dp).fillMaxWidth()) { if (state.currentPage == 2) done(PURPOSES.getOrNull(purpose)?.third ?: 0) else scope.launch { state.animateScrollToPage(state.currentPage + 1) } }
    }
}
