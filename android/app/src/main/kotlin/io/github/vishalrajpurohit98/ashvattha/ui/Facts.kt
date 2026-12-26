package io.github.vishalrajpurohit98.ashvattha.ui

import io.github.vishalrajpurohit98.ashvattha.plain
import androidx.compose.ui.semantics.Role
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.vishalrajpurohit98.ashvattha.AppModel
import io.github.vishalrajpurohit98.ashvattha.Fact
import io.github.vishalrajpurohit98.ashvattha.Pictures
import io.github.vishalrajpurohit98.ashvattha.Progress
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Each topic has a light and a deep colour. White text is clear on both. */
internal val INKS = listOf("#5B4FC9" to "#2C2370", "#C93356" to "#6D1236", "#2B4A94" to "#0D1238", "#1F7A54" to "#0B3A2A", "#B45A14" to "#6B2A12", "#8A5A12" to "#3E2408", "#137A8A" to "#06333F", "#C2440E" to "#5E1A08", "#7A4A36" to "#33190F", "#3F62C9" to "#1B2566", "#8A3FB0" to "#3A1452", "#B8322E" to "#551010", "#3C7050" to "#142E22")
internal fun Modifier.topic(t: Int) = background(Brush.linearGradient(INKS[t].let { listOf(hex(it.first), hex(it.second)) }))

/** One fact on the Today screen. */
@Composable
fun FactTile(m: AppModel, f: Fact, modifier: Modifier, title: String = "Fact of the day", onClick: () -> Unit) =
    Box(modifier.press(onClick = onClick).clip(Round).topic(f.topic)) {
        Glyph(m.content.symbols.getValue(f.symbol), Color.White.copy(alpha = .16f), Modifier.align(Alignment.BottomEnd).offset(24.dp, 26.dp).size(150.dp), 48f, 2f)
        Column(Modifier.padding(20.dp), Arrangement.spacedBy(6.dp)) {
            Text("$title: ${m.content.topics[f.topic].name}", color = Color.White.copy(alpha = .9f), style = Type.label)
            Text(f.question, color = Color.White, style = Type.title); Text(f.answer, color = Color.White, style = Type.body)
        }
    }

/** All facts in one list. [start] is a topic number, or the id of the fact to show first. */
@Composable
fun FactsScreen(m: AppModel, p: Progress, start: String, back: () -> Unit, go: (String) -> Unit) {
    val names = listOf("All") + m.content.topics.map { it.name } + "Saved" + (if (p.doubts.isNotEmpty()) listOf("Reported") else emptyList())
    val savedAt = m.content.topics.size + 1; val context = LocalContext.current
    var pick by rememberSaveable { mutableIntStateOf(start.toIntOrNull()?.plus(1) ?: 0) }; if (pick > names.lastIndex) pick = 0
    var find by rememberSaveable { mutableStateOf("") }
    // One chosen fact, a search and, at first, the saved ones show everything, read or not.
    var topics by rememberSaveable { mutableIntStateOf(if (start.startsWith("f")) 2 else 0) }; var kept by rememberSaveable { mutableIntStateOf(2) }; val show = if (pick >= savedAt) kept else topics
    val word = plain(find.trim()); val whole = word.isNotEmpty()
    // A fact that is removed from the saved ones stays until the reader leaves the list.
    val group = remember(pick, word, m.content) {
        fun fits(f: Fact) = pick == 0 || (if (pick == savedAt) f.id in p.facts else if (pick > savedAt) f.id in p.doubts else f.topic == pick - 1)
        if (word.isEmpty()) m.content.facts.filter(::fits) else m.content.factWords.filter { (f, t) -> word in t && fits(f) }.map { it.first }
    }
    val list = if (whole) group else group.filter { shows(show, it.id in p.seen) }
    val state = rememberLazyListState(if (pick == 0) list.indexOfFirst { it.id == start }.coerceAtLeast(0) else 0)
    // A new choice starts at the top, but coming back from a card does not.
    var shown by rememberSaveable { mutableStateOf("$pick $word $show") }
    LaunchedEffect(pick, word, show) { if (shown != "$pick $word $show") { shown = "$pick $word $show"; state.scrollToItem(0) } }
    Column(Modifier.fillMaxSize().background(tones.bg).statusBarsPadding()) {
        BackLine("Facts", back)
        SearchField(find, "Search ${m.content.factCount} facts", Modifier.padding(20.dp, 6.dp, 20.dp, 0.dp)) { find = it }
        Pills(names, names[pick], Modifier.padding(vertical = 8.dp)) { pick = names.indexOf(it) }
        if (!whole && group.isNotEmpty()) { val n = group.count { it.id in p.seen }; ReadSwitch(show, group.size - n, n, Modifier.padding(20.dp, 0.dp, 20.dp, 8.dp)) { if (pick >= savedAt) kept = it else topics = it } }
        if (pick > savedAt) QuietButton("Send this list", Modifier.padding(20.dp, 0.dp, 20.dp, 8.dp).fillMaxWidth()) {
            val text = "Facts to check in Ashvattha:\n" + m.content.facts.filter { it.id in p.doubts }.joinToString("\n") { "${it.id}: ${it.question}" }
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Send this list"))
        }
        if (list.isEmpty()) Text(if (!whole && group.isNotEmpty()) nothing(show) else if (word.isEmpty()) "Nothing saved yet. Tap the heart on a fact to keep it here." else "No fact has this word. Try a shorter one, or choose All.", Modifier.padding(20.dp, 32.dp), tones.ink, style = Type.body)
        else LazyColumn(Modifier.weight(1f), state, PaddingValues(20.dp, 4.dp, 20.dp, 48.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(list, key = { it.id }) { f -> FactRow(m, f, f.id in p.facts, f.id in p.seen, f.id in p.doubts, f.id == start, Modifier.animateItem(), go) }
        }
    }
}

@Composable
private fun FactRow(m: AppModel, f: Fact, saved: Boolean, read: Boolean, doubted: Boolean, first: Boolean, modifier: Modifier, go: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(first) }
    val scope = rememberCoroutineScope(); val context = LocalContext.current
    Column(modifier.fillMaxWidth().clip(Round).background(tones.surface).clickable(onClickLabel = if (open) "Show less" else "Read more") { open = !open }.padding(18.dp, 16.dp, 10.dp, 8.dp)) {
        Text(f.question, Modifier.padding(end = 8.dp), tones.ink, style = Type.heading)
        Text(f.answer, Modifier.padding(top = 4.dp, end = 8.dp), tones.ink, style = Type.body)
        AnimatedVisibility(open) {
            Column(Modifier.padding(top = 10.dp, end = 8.dp), Arrangement.spacedBy(10.dp)) {
                if (f.why.isNotEmpty()) { Text(f.why, color = tones.ink, style = Type.body); Text(f.use, color = tones.ink, style = Type.strong) }
                Text(if (f.source.isEmpty()) "Not yet checked against a source." else "Source: ${f.source}", color = tones.soft, style = Type.small)
                MainButton("Ask about this fact", Modifier.fillMaxWidth()) { go("chat/${f.id}") }
                m.content.card(f.card)?.let { c -> QuietButton("Related card: ${c.title}") { go("card/${c.id}") } }
                Text(if (doubted) "Remove my report" else "Report this fact", Modifier.clickable(role = Role.Button) { m.toggleDoubt(f.id) }.padding(vertical = 12.dp), tones.accent, style = Type.label)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(9.dp).clip(Round).background(hex(INKS[f.topic].first)))
            Text(m.content.topics[f.topic].name + if (!open) ", tap for more" else "", Modifier.weight(1f).padding(start = 8.dp), tones.soft, style = Type.small)
            RoundButton(if (read) Icons.CHECK else Icons.MARK, if (read) "Mark as not read" else "Mark as read", on = read, back = Color.Transparent) { m.toggleSeen(f.id) }
            RoundButton(Icons.SHARE, "Share as a picture", back = Color.Transparent) {
                scope.launch {
                    val (from, to) = INKS[f.topic].let { hex(it.first).toArgb() to hex(it.second).toArgb() }
                    try { context.startActivity(withContext(Dispatchers.Default) { Pictures.share(context, f, m.content.topics[f.topic], m.content.symbols.getValue(f.symbol), from, to) }) } catch (e: IOException) { m.say("The picture could not be made. Check that the phone has free space.") }
                }
            }
            RoundButton(Icons.HEART, if (saved) "Remove from saved" else "Save this fact", on = saved, back = Color.Transparent) { m.toggleFact(f.id) }
        }
    }
}
