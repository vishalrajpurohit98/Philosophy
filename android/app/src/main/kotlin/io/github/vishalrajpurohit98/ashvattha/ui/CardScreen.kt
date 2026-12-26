package io.github.vishalrajpurohit98.ashvattha.ui

import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.layout.FlowRow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlin.math.roundToInt
import java.io.IOException
import io.github.vishalrajpurohit98.ashvattha.Pictures
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowCompat
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.clickable
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.activity.compose.LocalActivity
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

private val TABS = listOf("Meaning", "Story", "Practice")

/** Makes the text inside larger or smaller, as the reader chose. */
@Composable
fun Reading(m: AppModel, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * m.textSize)) { Box(modifier) { content() } }
}

/** One card, full screen. Swipe sideways for the next one. */
@Composable
fun CardScreen(m: AppModel, p: Progress, id: String, tab: Int, back: () -> Unit, go: (String) -> Unit, shown: (String) -> Unit) {
    val all = m.content.cards
    val state = rememberPagerState(m.content.card(id)?.index ?: 0) { all.size }
    val card = all[state.currentPage]
    LaunchedEffect(state.settledPage) { m.hush(); shown(all[state.settledPage].id) }
    // The Ask button leaves while the reader moves down the text, and returns on the way up.
    var asking by remember { mutableStateOf(true) }
    LaunchedEffect(state.currentPage) { asking = true }
    val watch = remember { object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset { if (available.y < -6) asking = false else if (available.y > 6) asking = true; return Offset.Zero }
    } }
    var past by remember { mutableStateOf(false) }
    BarIcons(dark = if (past) !tones.dark else hex(card.art.sky[0]).luminance() > .4f)
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize().background(tones.bg).nestedScroll(watch)) {
        HorizontalPager(state, Modifier.fillMaxSize(), key = { all[it].id }) { i -> CardPage(m, p, all[i], if (all[i].id == id) tab else 0, go) { if (i == state.currentPage) past = it } }
        // Over the picture the buttons are glass. Over the text they get a plain bar, so that no line runs behind them.
        val glass by animateColorAsState(if (past) tones.surface else Color.Black.copy(alpha = .38f), label = "glass"); val line by animateColorAsState(if (past) tones.ink else Color.White, label = "line")
        val bar by animateColorAsState(if (past) tones.bg else tones.bg.copy(alpha = 0f), label = "bar")
        Row(Modifier.fillMaxWidth().background(bar).statusBarsPadding().padding(16.dp, 10.dp), Arrangement.spacedBy(8.dp)) {
            RoundButton(Icons.BACK, "Back", back = glass, ink = line, onClick = back)
            Spacer(Modifier.weight(1f))
            RoundButton(Icons.CHECK, if (card.id in p.read) "Mark as not read" else "Mark as read", on = card.id in p.read, back = glass, ink = line) { m.toggleRead(card) }
            RoundButton(Icons.HEART, if (card.id in p.fav) "Remove from saved" else "Save this card", on = card.id in p.fav, back = glass, ink = line) { m.toggleSaved(card) }
            Box {
                var more by remember { mutableStateOf(false) }
                RoundButton(Icons.MORE, "More", back = glass, ink = line) { more = true }
                DropdownMenu(more, { more = false }, shape = RoundedCornerShape(20.dp), containerColor = tones.surface) {
                    Entry(Icons.LISTEN, "Listen to the verse") { more = false; m.listen(card) }
                    Entry(Icons.READ, "Reading view") { more = false; go("read/${card.id}") }
                    Entry(Icons.SHARE, "Share as a picture") {
                        more = false
                        scope.launch { try { context.startActivity(withContext(Dispatchers.Default) { Pictures.share(context, card) }) } catch (e: IOException) { m.say("The picture could not be made. Check that the phone has free space.") } }
                    }
                }
            }
        }
        AnimatedVisibility(asking, Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp), enter = fadeIn() + scaleIn(initialScale = .7f), exit = fadeOut() + scaleOut(targetScale = .7f)) {
            Row(Modifier.semantics(true) { contentDescription = "Ask about this card" }.press { go("chat/${card.id}") }.clip(CircleShape).background(tones.ink).padding(22.dp, 15.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Glyph(Icons.CHAT, tones.bg, Modifier.size(20.dp)); Text("Ask", color = tones.bg, style = Type.label)
            }
        }
    }
}

@Composable
private fun Entry(icon: String, text: String, onClick: () -> Unit) = DropdownMenuItem({ Text(text, color = tones.ink, style = Type.body) }, onClick, leadingIcon = { Glyph(icon, tones.ink, Modifier.size(22.dp)) })

/** Dark or light clock and battery icons, to suit what is behind them. */
@Composable
fun BarIcons(dark: Boolean) {
    val activity = LocalActivity.current ?: return; val usual = !tones.dark
    DisposableEffect(dark) {
        val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        bars.isAppearanceLightStatusBars = dark
        onDispose { bars.isAppearanceLightStatusBars = usual }
    }
}

/** Long texts come with an empty line between paragraphs. */
@Composable
private fun Paragraphs(text: String, style: TextStyle = Type.body) = text.split("\n\n").forEach { Text(it, color = tones.ink, style = style) }

@Composable
private fun Panel(title: String, text: String) = Column(Modifier.fillMaxWidth().clip(Round).background(tones.surface).padding(18.dp)) {
    Text(title, color = tones.ink, style = Type.strong); Text(text, Modifier.padding(top = 2.dp), tones.ink, style = Type.body)
}

@Composable
private fun CardPage(m: AppModel, p: Progress, c: Card, first: Int, go: (String) -> Unit, past: (Boolean) -> Unit) {
    var deep by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(first.coerceIn(TABS.indices)) }
    val scope = rememberCoroutineScope(); val scroll = rememberScrollState(); val edge = with(LocalDensity.current) { 320.dp.toPx() }
    val covered by remember { derivedStateOf { scroll.value > edge } }
    LaunchedEffect(covered) { past(covered) }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(scroll)) {
        Box(Modifier.fillMaxWidth().height(380.dp).graphicsLayer { translationY = scroll.value * .4f; alpha = 1 - (scroll.value / (380.dp.toPx())).coerceIn(0f, 1f) * .5f }.landscape(c.art)) {
            Column(Modifier.align(Alignment.BottomStart).padding(24.dp, 24.dp, 24.dp, 56.dp)) {
                Heading(c.title, style = Type.display.copy(fontSize = Type.display.fontSize * 1.12f, lineHeight = Type.display.lineHeight * 1.08f), color = Color.White)
                Text(c.ref, Modifier, Color.White.copy(alpha = .92f), style = Type.label)
            }
        }
        Reading(m) { Column(Modifier.offset(y = (-32).dp).fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(tones.bg), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(24.dp, 26.dp, 24.dp, 14.dp)) {
                Text(c.original, color = tones.ink, style = Type.verse.copy(localeList = LocaleList(c.lang)))
                Text(c.translit, Modifier.padding(top = 6.dp), tones.soft, style = Type.body.copy(fontStyle = FontStyle.Italic))
            }
            // Three equal tabs, so that every one is always in view.
            Row(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 20.dp).clip(CircleShape).background(tones.surface).padding(4.dp).selectableGroup()) {
                TABS.forEachIndexed { i, t ->
                    val back by animateColorAsState(if (tab == i) tones.ink else tones.surface, label = "tab")
                    Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape).background(back).selectable(tab == i, role = Role.Tab) { tab = i }, Alignment.Center) { Text(t, color = if (tab == i) tones.bg else tones.ink, style = Type.label, maxLines = 1) }
                }
            }
            AnimatedContent(tab, Modifier.widthIn(max = 720.dp).fillMaxWidth(), { (fadeIn() + slideInVertically { it / 14 }) togetherWith fadeOut() }, label = "tab") { n ->
                Column(Modifier.fillMaxWidth().heightIn(min = 260.dp).padding(24.dp, 20.dp, 24.dp, 100.dp), Arrangement.spacedBy(12.dp)) {
                    when (n) {
                        0 -> {
                            Heading(c.meaning)
                            Column(Modifier.padding(top = 4.dp).fillMaxWidth().clip(Round).background(hex(c.art.deep)).padding(18.dp)) {
                                Text("In simple words", color = Color.White.copy(alpha = .85f), style = Type.label)
                                Text(c.depth.simple, Modifier.padding(top = 4.dp), Color.White, style = Type.body.copy(fontSize = Type.body.fontSize * 1.1f, lineHeight = Type.body.lineHeight * 1.1f))
                            }
                            Panel("From daily life", c.depth.example)
                            // The short meaning comes first. The rest opens for those who want it.
                            QuietButton(if (deep) "Show less" else "Go deeper", Modifier.padding(top = 4.dp).fillMaxWidth()) { deep = !deep }
                            AnimatedVisibility(deep) { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Heading("What is happening here", Modifier.padding(top = 10.dp), Type.heading); Text(c.why, color = tones.ink, style = Type.body)
                            Paragraphs(c.depth.deeper)
                            Panel("Easy to misunderstand", c.depth.careful)
                            Heading("Key words", Modifier.padding(top = 14.dp), Type.heading)
                            FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) { c.depth.words.forEach { (word, sense) ->
                                Column(Modifier.clip(RoundedCornerShape(16.dp)).background(tones.surface).padding(14.dp, 9.dp)) { Text(word, color = tones.ink, style = Type.strong); Text(sense, color = tones.soft, style = Type.small) }
                            } }
                            Heading("Other ways to see it", Modifier.padding(top = 14.dp), Type.heading)
                            c.views.forEach { (who, what) -> Panel(who, what) }
                            } }
                            ReadButton("this card", c.id in p.read) { m.toggleRead(c) }
                            // The tabs may be far up by now.
                            MainButton("Next: the story", Modifier.fillMaxWidth()) { tab = 1; scope.launch { scroll.animateScrollTo(edge.toInt()) } }
                        }
                        1 -> {
                            Scene("s_${c.id}", "Illustration for ${c.story.title}", Modifier.fillMaxWidth().aspectRatio(1.6f).clip(Round))
                            Heading(c.story.title)
                            var full by rememberSaveable { mutableStateOf(false) }
                            AnimatedContent(full, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "story") { long ->
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) { Paragraphs(if (long) c.depth.full else c.story.text) }
                            }
                            MainButton(if (full) "Show the short version" else "Read the full story", Modifier.padding(top = 4.dp)) { full = !full }
                            ReadButton("this story", c.id in p.stories) { m.toggleStory(c.id) }
                            Text(c.story.from, color = tones.soft, style = Type.small)
                            if (c.story.tale >= 0) QuietButton("See this story in pictures") { go("tale/${c.story.tale}") }
                        }
                        else -> {
                            Heading(c.now); Panel("Try it today", c.practice)
                            val done = p.doneToday(c.id); MainButton(if (done) "Done today" else "I did this", enabled = !done) { m.practised(c) }
                            Spacer(Modifier.height(10.dp)); Reflect(m, p, c)
                        }
                    }
                }
            }
        } }
    }
}

/** Only the words. The controls leave while the reader reads; a tap brings them back. */
@Composable
fun ReadScreen(m: AppModel, c: Card, back: () -> Unit) {
    var controls by remember { mutableStateOf(true) }
    val scroll = rememberScrollState(); val view = LocalView.current; val activity = LocalActivity.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        val bars = activity?.let { WindowCompat.getInsetsController(it.window, it.window.decorView) }
        // Only the clock and icons. Hiding the navigation bar too makes Android show a pop-up about it.
        bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE; bars?.hide(WindowInsetsCompat.Type.statusBars())
        onDispose { view.keepScreenOn = false; bars?.show(WindowInsetsCompat.Type.statusBars()) }
    }
    LaunchedEffect(scroll.isScrollInProgress) { if (scroll.isScrollInProgress && scroll.value > 0) controls = false }
    Box(Modifier.fillMaxSize().background(tones.bg).clickable(null, null, onClickLabel = if (controls) "Hide the controls" else "Show the controls") { controls = !controls }) {
        Reading(m) { Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(28.dp, 104.dp, 28.dp, 72.dp), Arrangement.spacedBy(18.dp), Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 620.dp).fillMaxWidth(), Arrangement.spacedBy(18.dp)) {
                val body = Type.body.copy(fontSize = Type.body.fontSize * 1.1f, lineHeight = Type.body.lineHeight * 1.2f)
                Heading(c.title, style = Type.display); Text(c.original, color = tones.ink, style = Type.verse.copy(localeList = LocaleList(c.lang)))
                Text(c.translit, color = tones.soft, style = body.copy(fontStyle = FontStyle.Italic)); Heading(c.meaning, Modifier.padding(top = 8.dp)); Text(c.depth.simple, color = tones.ink, style = body.copy(fontWeight = FontWeight.Bold)); Text(c.why, color = tones.ink, style = body)
                Paragraphs(c.depth.deeper, body); Text(c.depth.example, color = tones.ink, style = body); Text(c.depth.careful, color = tones.ink, style = body)
                c.views.forEach { (who, what) -> Column { Text(who, color = tones.ink, style = body.copy(fontWeight = FontWeight.Bold)); Text(what, color = tones.ink, style = body) } }
                Heading(c.story.title, Modifier.padding(top = 18.dp)); Paragraphs(c.depth.full, body); Text("${c.ref}. Story: ${c.story.from}.", color = tones.soft, style = Type.small)
            }
        } }
        AnimatedVisibility(controls, Modifier.fillMaxWidth(), enter = fadeIn(), exit = fadeOut()) {
            Row(Modifier.fillMaxWidth().background(tones.bg.copy(alpha = .96f)).padding(16.dp, 22.dp, 16.dp, 10.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                RoundButton(Icons.BACK, "Back", onClick = back); Spacer(Modifier.weight(1f)); TextSize(m)
            }
        }
    }
}

@Composable
fun TextSize(m: AppModel, back: Color = tones.surface) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
    listOf(Triple("A", "Smaller text", -.1f), Triple("A", "Larger text", .1f)).forEachIndexed { i, (t, label, by) ->
        Box(Modifier.size(48.dp).clip(CircleShape).background(back).clickable(role = Role.Button) { m.pickTextSize(m.textSize + by) }.semantics { contentDescription = label }, Alignment.Center) { Text(t, Modifier.clearAndSetSemantics { }, tones.ink, style = if (i == 0) Type.label else Type.title) }
        if (i == 0) Text("${(m.textSize * 100).roundToInt()}%", color = tones.ink, style = Type.label)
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
    Text("Saved only on this phone. Your reflections are on the You screen.", color = tones.soft, style = Type.small)
}
