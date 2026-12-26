package io.github.vishalrajpurohit98.ashvattha.ui

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.vishalrajpurohit98.ashvattha.AppModel
import io.github.vishalrajpurohit98.ashvattha.Progress
import java.text.Normalizer

@Composable
fun Journey(m: AppModel, p: Progress, back: () -> Unit, go: (String) -> Unit) {
    var show by rememberSaveable { mutableIntStateOf(2) }
    LazyColumn(Modifier.fillMaxSize().background(tones.bg).statusBarsPadding(), contentPadding = PaddingValues(bottom = 60.dp)) {
    item { BackLine("Journey", back) }
    item { Text("Eight places, five cards each. A place lights up when you have read all its cards.", Modifier.padding(horizontal = 20.dp), tones.soft, style = Type.body) }
    item { ReadSwitch(show, m.content.cards.count { it.id !in p.read }, p.read.size, Modifier.padding(20.dp, 14.dp, 20.dp, 0.dp)) { show = it } }
    itemsIndexed(m.content.places, key = { _, x -> x.name }) { i, place ->
        val cards = remember(i, m.content) { m.content.inPlace(i) }
        val n = cards.count { it.id in p.read }; val some = cards.filter { shows(show, it.id in p.read) }
        if (some.isNotEmpty())
        Column(Modifier.padding(top = 22.dp)) {
            Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(Round).landscape(m.content.face(i).art, low = true).heightIn(min = 170.dp), Alignment.BottomStart) {
                Column(Modifier.padding(20.dp), Arrangement.spacedBy(6.dp)) {
                    Heading(place.name, color = Color.White)
                    Text(place.about, color = Color.White.copy(alpha = .92f), style = Type.label)
                    Bar(n / 5f, Modifier.padding(top = 6.dp), Color.White.copy(alpha = .3f), Color.White)
                    Text(if (n == 5) "Lit" else "$n of 5 read", color = Color.White, style = Type.small)
                }
            }
            LazyRow(Modifier.padding(top = 12.dp), contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(some, key = { it.id }) { c -> WisdomCard(c, m.content, c.id in p.read, Modifier.width(136.dp), style = Type.heading.copy(fontSize = Type.body.fontSize, lineHeight = Type.small.lineHeight)) { go("card/${c.id}") } }
            }
        }
    }
}
}

private val marks = Regex("[\\u0300-\\u036f]")
internal fun plain(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(marks, "").lowercase()

@Composable
fun SearchField(value: String, hint: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    OutlinedTextField(value, onChange, modifier.fillMaxWidth(), textStyle = Type.body, placeholder = { Text(hint, color = tones.soft, style = Type.body) },
        leadingIcon = { Glyph(Icons.SEARCH, tones.soft, Modifier.size(22.dp)) }, trailingIcon = if (value.isEmpty()) null else ({ RoundButton(Icons.CLOSE, "Clear search", back = Color.Transparent) { onChange("") } }),
        singleLine = true, shape = CircleShape, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions { focus.clearFocus() }, colors = fieldColors())
}

@Composable
fun Library(m: AppModel, p: Progress, go: (String) -> Unit) {
    var find by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("All") }
    val index = remember(m.content) { m.content.cards.map { c -> c to plain(listOf(c.title, c.ref, c.original, c.translit, c.meaning, c.why, c.depth.simple, c.depth.words.toString(), c.now, c.moods.toString(), c.story.toString()).joinToString(" ")) } }
    val word = plain(find.trim())
    var show by rememberSaveable { mutableIntStateOf(0) }
    val group = remember(word, filter, m.content) { index.filter { (c, t) -> (filter == "All" || c.isIn(filter)) && word in t }.map { it.first } }
    // A search looks through everything, read or not.
    val found = if (word.isEmpty()) group.filter { shows(show, it.id in p.read) } else group
    LazyVerticalGrid(GridCells.Adaptive(130.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 0.dp, 20.dp, 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        val whole: (androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> GridItemSpan) = { GridItemSpan(maxLineSpan) }
        item(span = whole) { Bleed { TopLine("Learn") { go("settings") } } }
        item(span = whole) {
            SearchField(find, "Search a word, verse or idea") { find = it }
        }
        if (word.isEmpty()) item(span = whole) {
            Column(Modifier.padding(bottom = 8.dp), Arrangement.spacedBy(12.dp)) {
                Row(Modifier.height(IntrinsicSize.Max), Arrangement.spacedBy(12.dp)) {
                    Tile(Icons.JOURNEY, "Journey", "${p.read.size} of ${m.content.cards.size} cards read", Modifier.weight(1f)) { go("journey/0") }
                    Tile(Icons.READ, "Stories", "${p.stories.size} of ${m.content.cards.size + m.content.tales.size} read", Modifier.weight(1f)) { go("stories/0") }
                }
                Row(Modifier.height(IntrinsicSize.Max), Arrangement.spacedBy(12.dp)) {
                    Tile(Icons.BULB, "Facts", "${p.seen.size} of ${m.content.facts.size} read", Modifier.weight(1f)) { go("facts/-1") }
                    Tile(Icons.CHAT, "Big questions", "Five thinkers answer", Modifier.weight(1f)) { go("questions/0") }
                }
                Heading("All cards", Modifier.padding(top = 10.dp))
            }
        }
        item(span = whole) { Bleed { Pills(listOf("All", "Gita", "Upanishads", "Ashtavakra", "Lao Tzu", "World"), filter) { filter = it } } }
        if (word.isEmpty()) item(span = whole) { val n = group.count { it.id in p.read }; ReadSwitch(show, group.size - n, n) { show = it } }
        items(found, key = { it.id }, contentType = { "card" }) { c -> WisdomCard(c, m.content, c.id in p.read, Modifier) { go("card/${c.id}") } }
        if (found.isEmpty()) item(span = whole) { Text(if (word.isEmpty()) nothing(show) else "No card matches. Try a simpler word, such as “mind” or “duty”.", Modifier.padding(vertical = 32.dp), tones.ink, style = Type.body) }
    }
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = tones.surface, unfocusedContainerColor = tones.surface, focusedBorderColor = tones.ink, unfocusedBorderColor = tones.line,
    focusedTextColor = tones.ink, unfocusedTextColor = tones.ink, cursorColor = tones.accent,
)

/** Lets a row use the full width of the screen inside a grid with side padding. */
@Composable
internal fun Bleed(content: @Composable () -> Unit) = androidx.compose.ui.layout.Layout(content) { l, c ->
    val more = 40.dp.roundToPx(); val x = l.first().measure(c.copy(minWidth = 0, maxWidth = c.maxWidth + more))
    layout(c.maxWidth, x.height) { x.place(-more / 2, 0) }
}
