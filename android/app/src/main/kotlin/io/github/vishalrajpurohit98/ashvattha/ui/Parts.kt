package io.github.vishalrajpurohit98.ashvattha.ui

import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.vishalrajpurohit98.ashvattha.Card
import io.github.vishalrajpurohit98.ashvattha.Content

val Round = RoundedCornerShape(24.dp)

/** Sinks a little under the finger. */
@Composable
fun Modifier.press(label: String? = null, onClick: () -> Unit): Modifier {
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val s by animateFloatAsState(if (down) .96f else 1f, spring(dampingRatio = .55f, stiffness = 500f), label = "press")
    return graphicsLayer { scaleX = s; scaleY = s }.clickable(touch, null, onClickLabel = label, role = Role.Button, onClick = onClick)
}

/** Where each open card grew from. */
class Origins { var next: Pair<String, Rect>? = null; val of = HashMap<String, Rect>() }
val LocalOrigins = staticCompositionLocalOf { Origins() }

/** Like [press], and the card screen will grow out of this spot. */
@Composable
fun Modifier.growing(card: String, onClick: () -> Unit): Modifier {
    val origins = LocalOrigins.current; val here = remember { arrayOfNulls<LayoutCoordinates>(1) }
    return onGloballyPositioned { here[0] = it }.press { here[0]?.takeIf { it.isAttached }?.let { origins.next = card to Rect(it.positionInRoot(), it.size.toSize()) }; onClick() }
}

@Composable
fun WisdomCard(c: Card, content: Content, read: Boolean, modifier: Modifier, title: String = c.title, style: TextStyle = Type.heading, onClick: () -> Unit) =
    Box(modifier.growing(c.id, onClick).aspectRatio(5 / 7f).graphicsLayer { shape = Round; clip = true; compositingStrategy = CompositingStrategy.Offscreen }.landscape(c.art)) { CardFace(c, content, read, title, style) }

@Composable
fun BoxScope.CardFace(c: Card, content: Content, read: Boolean, title: String, style: TextStyle, pad: Dp = 16.dp) {
    // The dark disc keeps the white lines clear on any sky.
    Box(Modifier.padding(pad - 4.dp).size(40.dp).clip(CircleShape).background(hex(c.art.deep).copy(alpha = .55f)), Alignment.Center) { Glyph(content.symbols.getValue(c.symbol), Color.White, Modifier.size(25.dp), 48f, 3f) }
    if (read) Box(Modifier.align(Alignment.TopEnd).padding(pad - 4.dp).size(28.dp).clip(CircleShape).background(hex(c.art.deep).copy(alpha = .55f)).semantics { contentDescription = "Read" }, Alignment.Center) { Glyph(Icons.CHECK, Color.White, Modifier.size(17.dp), stroke = 3f) }
    Column(Modifier.align(Alignment.BottomStart).padding(pad)) {
        Text(title, style = style, color = Color.White, maxLines = 4, overflow = TextOverflow.Ellipsis)
        Text(c.shortRef, Modifier, Color.White.copy(alpha = .88f), style = Type.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun RoundButton(icon: String, label: String, modifier: Modifier = Modifier, on: Boolean = false, back: Color = tones.surface, ink: Color = tones.ink, onClick: () -> Unit) =
    Box(modifier.size(48.dp).clip(CircleShape).background(if (on) tones.accent else back).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label }, Alignment.Center) {
        Glyph(icon, if (on) tones.onAccent else ink, Modifier.size(22.dp))
    }

@Composable
fun MainButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, back: Color = tones.accent, ink: Color = tones.onAccent, onClick: () -> Unit) =
    Box(modifier.heightIn(min = 50.dp).press(onClick = { if (enabled) onClick() }).clip(CircleShape).background(if (enabled) back else tones.line).padding(horizontal = 24.dp, vertical = 13.dp), Alignment.Center) {
        Text(text, color = if (enabled) ink else tones.ink, style = Type.label)
    }

@Composable
fun QuietButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Box(modifier.heightIn(min = 50.dp).press(onClick = onClick).clip(CircleShape).border(1.5.dp, tones.line, CircleShape).padding(horizontal = 22.dp, vertical = 13.dp), Alignment.Center) { Text(text, color = tones.ink, style = Type.label) }

@Composable
fun Pill(text: String, on: Boolean, modifier: Modifier = Modifier, back: Color = if (on) tones.ink else tones.surface, onClick: () -> Unit) =
    Box(modifier.heightIn(min = 48.dp).padding(vertical = 3.dp).clip(CircleShape).background(back).selectable(on, role = Role.Tab, onClick = onClick).padding(horizontal = 18.dp, vertical = 11.dp), Alignment.Center) {
        Text(text, color = if (on) tones.bg else tones.ink, style = Type.label, maxLines = 1)
    }

@Composable
fun Pills(all: List<String>, picked: String?, modifier: Modifier = Modifier, edge: Dp = 20.dp, onPick: (String) -> Unit) {
    val state = rememberLazyListState()
    // Bring the chosen one fully into view.
    LaunchedEffect(picked) {
        val i = all.indexOf(picked); val v = state.layoutInfo
        if (i >= 0 && v.visibleItemsInfo.none { it.index == i && it.offset >= 0 && it.offset + it.size <= v.viewportEndOffset - v.afterContentPadding }) state.animateScrollToItem(i)
    }
    LazyRow(modifier, state, contentPadding = PaddingValues(horizontal = edge), horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(all, key = { it }) { Pill(it, it == picked) { onPick(it) } } }
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier, style: TextStyle = Type.title, color: Color = tones.ink) = Text(text, modifier.semantics { heading() }, color, style = style)

@Composable
fun Bar(part: Float, modifier: Modifier = Modifier, back: Color = tones.line, fill: Color = tones.accent) {
    val w by animateFloatAsState(part.coerceIn(0f, 1f), spring(stiffness = 120f), label = "bar")
    Box(modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(back)) { Box(Modifier.fillMaxWidth(w).fillMaxHeight().clip(CircleShape).background(fill)) }
}

/** The top of each main screen. */
@Composable
fun TopLine(title: String, onSettings: () -> Unit) =
    Row(Modifier.fillMaxWidth().padding(20.dp, 12.dp, 20.dp, 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Heading(title, Modifier.weight(1f), Type.display)
        RoundButton(Icons.SETTINGS, "Settings", onClick = onSettings)
    }

/** The top of a screen that was opened from another one. */
@Composable
fun BackLine(title: String, back: () -> Unit) =
    Row(Modifier.fillMaxWidth().padding(20.dp, 12.dp, 20.dp, 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { RoundButton(Icons.BACK, "Back", onClick = back); Heading(title, Modifier.weight(1f)) }

@Composable
fun Tile(icon: String, title: String, text: String, modifier: Modifier, onClick: () -> Unit) =
    Column(modifier.fillMaxHeight().press(onClick = onClick).clip(Round).background(tones.surface).padding(16.dp), Arrangement.spacedBy(2.dp)) {
        Glyph(icon, tones.accent, Modifier.size(26.dp)); Heading(title, Modifier.padding(top = 6.dp), Type.heading); Text(text, color = tones.soft, style = Type.small)
    }

/** Marks a card, a story or a fact as read, or takes the mark away. */
@Composable
fun ReadButton(what: String, read: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Row(modifier.fillMaxWidth().heightIn(min = 50.dp).press(onClick = onClick).clip(CircleShape).background(if (read) tones.ink else tones.surface).padding(horizontal = 24.dp, vertical = 13.dp), Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        Glyph(Icons.CHECK, if (read) tones.bg else tones.ink, Modifier.size(20.dp), stroke = 2.4f); Text(if (read) "Read, tap to undo" else "Mark $what as read", color = if (read) tones.bg else tones.ink, style = Type.label)
    }

/** What a list shows: 0 what is still to read, 1 what is read, 2 both. */
@Composable
fun ReadSwitch(show: Int, unread: Int, read: Int, modifier: Modifier = Modifier, onPick: (Int) -> Unit) =
    Row(modifier.fillMaxWidth().clip(CircleShape).background(tones.surface).padding(4.dp).selectableGroup()) {
        listOf("To read $unread", "Read $read", "All").forEachIndexed { i, t ->
            Box(Modifier.weight(1f).heightIn(min = 44.dp).clip(CircleShape).background(if (show == i) tones.ink else tones.surface).selectable(show == i, role = Role.RadioButton) { onPick(i) }, Alignment.Center) { Text(t, color = if (show == i) tones.bg else tones.ink, style = Type.label, maxLines = 1) }
        }
    }
fun shows(show: Int, read: Boolean) = show == 2 || read == (show == 1)
fun nothing(show: Int) = if (show == 1) "Nothing is marked as read here yet." else "You have read everything here."
