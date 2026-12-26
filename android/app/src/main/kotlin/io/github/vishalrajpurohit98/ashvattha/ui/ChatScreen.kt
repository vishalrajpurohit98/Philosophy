package io.github.vishalrajpurohit98.ashvattha.ui

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.vishalrajpurohit98.ashvattha.AppModel
import io.github.vishalrajpurohit98.ashvattha.Subject
import io.github.vishalrajpurohit98.ashvattha.Progress

private val HINTS_HI = listOf("Aasaan shabdon mein samjhaiye", "Main ise aaj kaise use karun?", "Kaun isse asehmat hai?", "Explain this in English")
private val HINTS = listOf("Explain this simply", "How can I use this today?", "Who disagrees with this?", "इसे हिंदी में समझाइए")

private val FACT_HI = listOf("Aasaan shabdon mein samjhaiye", "Aisa kyun hota hai?", "Rozmarra ki zindagi se ek example dijiye", "Kya yeh sach mein sahi hai?", "Yeh philosophy se kaise juda hai?")
private val FACT = listOf("Explain it simply", "Why does this happen?", "Give me an example from daily life", "Is this really true?", "How does this connect to philosophy?")

/** Shows bold text and bullet points the way the model meant them. */
fun styled(t: String): AnnotatedString = buildAnnotatedString {
    t.lines().forEachIndexed { i, raw ->
        if (i > 0) append('\n')
        val heading = Regex("^#{1,4} +").find(raw)
        val line = (if (heading != null) "**" + raw.drop(heading.value.length).replace("**", "") + "**" else raw).replace(Regex("^\\s*[-*] +"), "•  ")
        line.split("**").let { parts -> parts.forEachIndexed { k, s -> if (k % 2 == 1 && k < parts.lastIndex) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(s) } else append(if (k % 2 == 1) "**$s" else s) } }
    }
}

@Composable
fun ChatScreen(m: AppModel, p: Progress, c: Subject, back: () -> Unit, go: (String) -> Unit) {
    val chat = p.chat[c.id].orEmpty(); val live = m.live?.takeIf { it.first == c.id }?.second
    var text by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    val send = { q: String -> if (q.isNotBlank() && m.live == null) { text = ""; m.ask(c, q) { text = it } } }
    LaunchedEffect(chat.size) { list.animateScrollToItem(0) }
    Column(Modifier.fillMaxSize().background(tones.bg).statusBarsPadding().navigationBarsPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            RoundButton(Icons.BACK, "Back", onClick = back)
            Column(Modifier.weight(1f)) { Text(c.title, color = tones.ink, style = Type.heading, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(if (m.ai.ready) "${m.ai.provider.label}, ${m.ai.list.find { it.id == m.ai.model }?.name ?: m.ai.model}" else "No model connected", color = tones.soft, style = Type.small, maxLines = 1) }
            if (chat.isNotEmpty() && live == null) RoundButton(Icons.CLOSE, "Clear chat") { m.clearChat(c) }
        }
        val title = if (c.fact) "Ask about this fact" else "Ask about this card"
        if (!m.ai.ready) Column(Modifier.widthIn(max = 720.dp).padding(24.dp), Arrangement.spacedBy(14.dp)) {
            Heading(title); Text("Connect a free AI model first. You need a key from Groq, OpenRouter, Google Gemini or another provider.", color = tones.ink, style = Type.body)
            MainButton("Connect a model") { go("settings/ai") }
        } else {
            // The list grows upwards, so the newest message is item 0 and stays in view while it is written.
            Reading(m, Modifier.weight(1f)) { LazyColumn(Modifier.fillMaxHeight().widthIn(max = 720.dp).fillMaxWidth(), list, PaddingValues(16.dp, 12.dp), true, Arrangement.spacedBy(10.dp)) {
                if (live != null) item(key = "live") { if (live.isEmpty()) Waiting() else Bubble(live, false) }
                itemsIndexed(chat.asReversed(), key = { i, _ -> chat.size - i }) { _, x -> Bubble(x.text, x.user) }
                if (chat.isEmpty() && live == null) item { Column(Modifier.padding(8.dp), Arrangement.spacedBy(8.dp)) { Heading(title, Modifier.padding(bottom = 6.dp)); (if (c.fact) { if (m.content.hinglish) FACT_HI else FACT } else if (m.content.hinglish) HINTS_HI else HINTS).forEach { h -> Pill(h, false) { send(h) } } } }
            } }
            m.chatError?.takeIf { it.first == c.id }?.let { Text(it.second, Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(20.dp, 4.dp).semantics { liveRegion = LiveRegionMode.Polite }, tones.accent, style = Type.label) }
            Row(Modifier.widthIn(max = 720.dp).padding(16.dp, 6.dp), Arrangement.spacedBy(10.dp), Alignment.Bottom) {
                OutlinedTextField(text, { text = it.take(2000); m.chatError = null }, Modifier.weight(1f), textStyle = Type.body, placeholder = { Text("Type a question", color = tones.soft, style = Type.body) }, maxLines = 5,
                    shape = RoundedCornerShape(28.dp), keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences), colors = fieldColors())
                if (m.live != null) RoundButton(Icons.STOP, "Stop", Modifier.padding(bottom = 4.dp), on = true) { m.stop() } else RoundButton(Icons.SEND, "Send", Modifier.padding(bottom = 4.dp), on = true) { send(text) }
            }
            Text("AI can be wrong, so check important points.", Modifier.padding(bottom = 10.dp), tones.soft, style = Type.small)
        }
    }
}

@Composable
private fun Bubble(text: String, user: Boolean) = Box(Modifier.fillMaxWidth(), if (user) Alignment.CenterEnd else Alignment.CenterStart) {
    val shape = RoundedCornerShape(22.dp, 22.dp, if (user) 6.dp else 22.dp, if (user) 22.dp else 6.dp)
    SelectionContainer(Modifier.widthIn(max = 560.dp).padding(start = if (user) 40.dp else 0.dp).clip(shape).background(if (user) tones.ink else tones.surface).padding(16.dp, 11.dp)) {
        Text(remember(text) { if (user) AnnotatedString(text) else styled(text) }, color = if (user) tones.bg else tones.ink, style = Type.body)
    }
}

@Composable
private fun Waiting() = Row(Modifier.clip(CircleShape).background(tones.surface).padding(18.dp, 16.dp).semantics { contentDescription = "Waiting for the answer" }, Arrangement.spacedBy(6.dp)) {
    val t = rememberInfiniteTransition(label = "wait")
    repeat(3) { i -> val a by t.animateFloat(.25f, 1f, infiniteRepeatable(tween(500, i * 150), RepeatMode.Reverse), label = "dot"); Box(Modifier.graphicsLayer { alpha = a }.size(9.dp).clip(CircleShape).background(tones.accent)) }
}
