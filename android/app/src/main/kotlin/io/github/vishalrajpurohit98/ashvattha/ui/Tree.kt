package io.github.vishalrajpurohit98.ashvattha.ui

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vishalrajpurohit98.ashvattha.AppModel
import io.github.vishalrajpurohit98.ashvattha.Note
import io.github.vishalrajpurohit98.ashvattha.Progress
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun date(t: Long): String = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

/** The upside-down tree, always grown the same way: its branches, and the places where leaves can sit. */
internal object Bark {
    class Limb(val path: Path, val width: Float); class Spot(val x: Float, val y: Float, val angle: Float)
    val limbs = ArrayList<Limb>(); val spots: List<Spot>
    val roots = listOf(-150, -95, -45, 40, 90, 155).mapIndexed { i, d -> Limb(Path().apply { moveTo(260f, 126f); cubicTo(260 + d * .2f, 80f, 260 + d * .7f, 70f, 260f + d, if (i % 2 == 1) 14f else 28f) }, 9 - kotlin.math.abs(d) / 30f) }
    val leaf = PathParser().parsePathString("M0 0C10 -2 16 6 13 14 10 21 3 24 0 34-3 24-10 21-13 14-16 6-10-2 0 0Z").toPath()
    init {
        var s = 7L; fun r(): Double { s = s * 16807 % 2147483647; return s / 2147483647.0 }
        val found = ArrayList<Pair<Double, Spot>>()
        fun grow(x: Double, y: Double, a: Double, l: Double, d: Int) {
            val x2 = x + cos(a) * l; val y2 = y + sin(a) * l; val k = (r() - .5) * l * .35
            limbs += Limb(Path().apply { moveTo(x.toFloat(), y.toFloat()); quadraticTo(((x + x2) / 2 + k).toFloat(), ((y + y2) / 2).toFloat(), x2.toFloat(), y2.toFloat()) }, floatArrayOf(2.5f, 4f, 7f, 12f, 20f)[d])
            fun spot(px: Double, py: Double, pa: Double) { found += r() to Spot(px.toFloat(), py.toFloat(), (pa * 180 / PI - 90).toFloat()) }
            if (d < 2) { spot(x2, y2, a + (r() - .5) * 1.2); spot((x + x2) / 2 + k / 2, (y + y2) / 2, a + if (r() > .5) 1 else -1) }
            if (d == 0) return
            val n = if (d > 2) 3 else 2
            for (i in 0 until n) grow(x2, y2, (a + (i - (n - 1) / 2.0) * (if (d > 2) .72 else .62) + (r() - .5) * .3).coerceIn(.2, 2.95), l * (.7 + r() * .14), d - 1)
        }
        grow(260.0, 120.0, PI / 2, 120.0, 4)
        spots = found.sortedBy { it.first }.map { it.second }.take(60)
    }
}

@Composable
fun Tree(m: AppModel, p: Progress, go: (String) -> Unit) {
    val all = remember(p.notes, p.done) { (p.notes.map { it.at to it } + p.done.map { it.at to it }).sortedByDescending { it.first } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        item { TopLine("You") { go("settings") } }
        item { Text("Like the tree in Gita 15.1, yours has its roots above. A leaf grows each time you practise or write a thought.", Modifier.padding(20.dp, 0.dp, 20.dp, 14.dp), tones.soft, style = Type.body) }
        item { Picture(m, all.asReversed().map { (_, e) -> m.content.card(if (e is Note) e.card else (e as io.github.vishalrajpurohit98.ashvattha.Done).card)!!.place }) }
        item {
            Column(Modifier.fillMaxWidth().padding(20.dp, 20.dp, 20.dp, 6.dp), Arrangement.spacedBy(10.dp)) {
                Heading(if (all.isEmpty()) "No leaves yet" else "${all.size} ${if (all.size == 1) "leaf" else "leaves"}")
                if (all.isEmpty()) { Text("Open a card, choose Practice and write a line or two. Your first leaf will grow here.", color = tones.ink, style = Type.body); MainButton("Open today’s card") { go("card/${m.daily.id}/2") } }
            }
        }
        val saved = m.content.cards.filter { it.id in p.fav }
        if (saved.isNotEmpty() || p.facts.isNotEmpty()) item {
            Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 18.dp), Arrangement.spacedBy(12.dp)) {
                Heading("Saved", Modifier.padding(horizontal = 20.dp))
                if (saved.isNotEmpty()) LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(saved, key = { it.id }) { c -> WisdomCard(c, m.content, c.id in p.read, Modifier.width(136.dp), style = Type.strong) { go("card/${c.id}") } }
                }
                if (p.facts.isNotEmpty()) QuietButton("${p.facts.size} saved ${if (p.facts.size == 1) "fact" else "facts"}", Modifier.padding(horizontal = 20.dp)) { go("facts/${m.content.topics.size}") }
            }
        }
        if (all.isNotEmpty()) item { Heading("Your thoughts and practices", Modifier.fillMaxWidth().padding(20.dp, 6.dp)) }
        items(all, key = { (t, e) -> "$t${e::class.simpleName}${e.hashCode()}" }) { (t, e) ->
            val note = e as? Note; val c = m.content.card(note?.card ?: (e as io.github.vishalrajpurohit98.ashvattha.Done).card)!!
            Column(Modifier.animateItem().padding(20.dp, 6.dp).fillMaxWidth().clip(Round).background(tones.surface).clickable { go("card/${c.id}") }.padding(18.dp, 14.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(c.title, Modifier.weight(1f), tones.ink, style = Type.strong); Text(date(t), color = tones.soft, style = Type.small) }
                Text(note?.text ?: "Practice done", color = if (note == null) tones.soft else tones.ink, style = Type.body)
                if (note != null) Text("Delete", Modifier.clickable { m.delete(note) }.padding(top = 12.dp, end = 16.dp, bottom = 8.dp), tones.accent, style = Type.label)
            }
        }
    }
}

@Composable
private fun Picture(m: AppModel, leaves: List<Int>) {
    val grown = remember { Animatable(0f) }
    LaunchedEffect(leaves.size) { grown.snapTo(if (leaves.size > 1) .4f else 0f); grown.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
    val art = remember { m.content.inPlace(5)[0].art }; val dark = tones.dark
    val sky = if (dark) listOf(hex("#3A1E45"), hex("#1E1B25")) else listOf(hex("#FFDCCB"), hex("#FFF3EC")); val bark = if (dark) hex("#C58AB4") else hex("#7D3069")
    val colors = remember { m.content.places.indices.map { hex(m.content.face(it).art.sky[1]) } }
    Canvas(Modifier.padding(horizontal = 20.dp).widthIn(max = 560.dp).fillMaxWidth().aspectRatio(520 / 540f).clip(Round).semantics { contentDescription = "An upside-down tree with ${leaves.size} leaves" }) {
        drawRect(Brush.verticalGradient(sky))
        scale(size.width / 520, Offset.Zero) {
            drawCircle(hex(art.sun), 54f, Offset(410f, 120f), if (dark) .85f else 1f)
            (Bark.roots + Bark.limbs).forEach { drawPath(it.path, bark, style = Stroke(it.width, cap = StrokeCap.Round)) }
            Bark.spots.forEachIndexed { i, s ->
                val on = i < leaves.size
                // Leaves open one after another, and the newest opens last.
                val g = if (on) ((grown.value * (leaves.size + 6) - i) / 6).coerceIn(0f, 1f) * 1.2f else .75f
                withTransform({ translate(s.x, s.y); rotate(s.angle, Offset.Zero); scale(g, g, Offset.Zero) }) { drawPath(Bark.leaf, if (on) colors[leaves[i]] else bark, if (on) 1f else .16f) }
            }
        }
    }
}
