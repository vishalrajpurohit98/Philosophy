package io.github.vishalrajpurohit98.ashvattha.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import io.github.vishalrajpurohit98.ashvattha.AppModel
import io.github.vishalrajpurohit98.ashvattha.Card
import io.github.vishalrajpurohit98.ashvattha.Progress

private val TABS = listOf("Meaning", "Story", "Views", "Practice", "Reflect")

/** One card, full screen. Swipe sideways for the next one. */
@Composable
fun CardScreen(m: AppModel, p: Progress, id: String, tab: Int, back: () -> Unit, go: (String) -> Unit) {
    val all = m.content.cards
    val state = rememberPagerState(m.content.card(id)?.index ?: 0) { all.size }
    val card = all[state.currentPage]
    LaunchedEffect(state.settledPage) { m.hush(); m.markRead(all[state.settledPage]) }
    Box(Modifier.fillMaxSize().background(tones.bg)) {
        HorizontalPager(state, Modifier.fillMaxSize(), key = { all[it].id }) { i -> CardPage(m, p, all[i], if (all[i].id == id) tab else 0, go) }
        val glass = Color.Black.copy(alpha = .32f)
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(16.dp, 10.dp), Arrangement.spacedBy(10.dp)) {
            RoundButton(Icons.BACK, "Back", back = glass, ink = Color.White, onClick = back)
            Spacer(Modifier.weight(1f))
            RoundButton(Icons.LISTEN, "Listen to the verse", back = glass, ink = Color.White) { m.listen(card) }
            RoundButton(Icons.HEART, if (card.id in p.fav) "Remove from saved" else "Save this card", on = card.id in p.fav, back = glass, ink = Color.White) { m.toggleSaved(card) }
        }
        Row(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp).semantics(true) { contentDescription = "Ask about this card" }.press { go("chat/${card.id}") }.clip(CircleShape).background(tones.ink).padding(22.dp, 15.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Glyph(Icons.CHAT, tones.bg, Modifier.size(20.dp)); Text("Ask", color = tones.bg, style = Type.label)
        }
    }
}

@Composable
private fun CardPage(m: AppModel, p: Progress, c: Card, first: Int, go: (String) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(first) }
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(scroll)) {
        Box(Modifier.fillMaxWidth().height(380.dp).graphicsLayer { translationY = scroll.value * .4f; alpha = 1 - (scroll.value / (380.dp.toPx())).coerceIn(0f, 1f) * .5f }.landscape(c.art)) {
            Column(Modifier.align(Alignment.BottomStart).padding(24.dp, 24.dp, 24.dp, 56.dp)) {
                Heading(c.title, style = Type.display.copy(fontSize = Type.display.fontSize * 1.12f, lineHeight = Type.display.lineHeight * 1.08f), color = Color.White)
                Text(c.ref, Modifier, Color.White.copy(alpha = .92f), style = Type.label)
            }
        }
        Column(Modifier.offset(y = (-32).dp).fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(tones.bg), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(24.dp, 26.dp, 24.dp, 14.dp)) {
                Text(c.original, color = tones.ink, style = Type.verse.copy(localeList = LocaleList(c.lang)))
                Text(c.translit, Modifier.padding(top = 6.dp), tones.soft, style = Type.body.copy(fontStyle = FontStyle.Italic))
            }
            Pills(TABS, TABS[tab], Modifier.widthIn(max = 720.dp).fillMaxWidth()) { tab = TABS.indexOf(it) }
            AnimatedContent(tab, Modifier.widthIn(max = 720.dp).fillMaxWidth(), { (fadeIn() + slideInVertically { it / 14 }) togetherWith fadeOut() }, label = "tab") { n ->
                Column(Modifier.fillMaxWidth().heightIn(min = 260.dp).padding(24.dp, 18.dp, 24.dp, 100.dp), Arrangement.spacedBy(12.dp)) {
                    when (n) {
                        0 -> { Heading(c.meaning); Text(c.why, color = tones.ink, style = Type.body) }
                        1 -> {
                            Scene("s_${c.id}", "Illustration for ${c.story.title}", Modifier.fillMaxWidth().aspectRatio(1.6f).clip(Round))
                            Heading(c.story.title); Text(c.story.text, color = tones.ink, style = Type.body); Text(c.story.from, color = tones.soft, style = Type.small)
                            if (c.story.tale >= 0) MainButton("See the full story in pictures") { go("tale/${c.story.tale}") }
                        }
                        2 -> c.views.forEach { (who, what) -> Column(Modifier.fillMaxWidth().clip(Round).background(tones.surface).padding(18.dp)) { Text(who, color = tones.ink, style = Type.strong); Text(what, Modifier.padding(top = 2.dp), tones.ink, style = Type.body) } }
                        3 -> {
                            Heading(c.now)
                            Column(Modifier.fillMaxWidth().clip(Round).background(tones.surface).padding(18.dp)) { Text("Try it today", color = tones.ink, style = Type.strong); Text(c.practice, Modifier.padding(top = 2.dp), tones.ink, style = Type.body) }
                            val done = p.doneToday(c.id); MainButton(if (done) "Done today" else "I did this", enabled = !done) { m.practised(c) }
                        }
                        else -> Reflect(m, p, c)
                    }
                }
            }
        }
    }
}

@Composable
private fun Reflect(m: AppModel, p: Progress, c: Card) {
    var text by rememberSaveable(c.id) { mutableStateOf(p.draft[c.id].orEmpty()) }
    var error by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    Heading("What does this line touch in your life?")
    OutlinedTextField(text, { text = it.take(2000); error = false; m.draft(c, text) }, Modifier.fillMaxWidth().heightIn(min = 140.dp), textStyle = Type.body, shape = RoundedCornerShape(20.dp), isError = error,
        placeholder = { Text("Write a line or two", color = tones.soft, style = Type.body) }, supportingText = if (error) ({ Text("Write a line first.") }) else null, colors = fieldColors())
    MainButton("Grow a leaf") { if (text.isBlank()) error = true else { m.reflect(c, text); text = ""; focus.clearFocus() } }
    Text("Saved only on this phone. Your reflections are on the Tree screen.", color = tones.soft, style = Type.small)
}
