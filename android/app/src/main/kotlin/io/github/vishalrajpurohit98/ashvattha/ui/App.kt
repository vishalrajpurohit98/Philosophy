package io.github.vishalrajpurohit98.ashvattha.ui

import io.github.vishalrajpurohit98.ashvattha.Ai
import io.github.vishalrajpurohit98.ashvattha.Card
import androidx.compose.ui.util.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.CompositionLocalProvider
import android.provider.Settings
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.AnimatedVisibility
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.vishalrajpurohit98.ashvattha.AppModel
import kotlinx.coroutines.flow.collectLatest

private val TABS = listOf("Today" to Icons.TODAY, "Learn" to Icons.CARDS, "You" to Icons.TREE)

/** Three main screens, with cards, stories, chats and settings opening on top of them. */
@Composable
fun App(m: AppModel) {
    val p by m.progress.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // Each open screen is a short text such as "card/g247", so that it survives when Android closes the app.
    val open = rememberSaveable(saver = listSaver<SnapshotStateList<String>, String>({ it.toList() }, { mutableStateListOf<String>().apply { addAll(it) } })) { mutableStateListOf() }
    val kept = rememberSaveableStateHolder(); val bar = remember { SnackbarHostState() }
    val resolver = LocalContext.current.contentResolver
    val origins = remember { Origins() }; var pushed by remember { mutableStateOf(true) }; var showing by remember { mutableStateOf("") }
    val go = { s: String ->
        if (open.lastOrNull() != s) {
            // A card that was tapped grows out of its small picture. One that was opened in another way fades in.
            // With animations off in the phone's settings, there is nothing to grow.
            val still = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
            val from = origins.next?.takeIf { !still }?.takeIf { s.startsWith("card/") && s.split("/")[1] == it.first }?.second
            if (from == null) origins.of.remove(s) else origins.of[s] = from
            origins.next = null; pushed = true; open.remove(s); open.add(s)
        }
    }
    val back: () -> Unit = { pushed = false; open.removeLastOrNull()?.let { kept.removeState(it); m.hush() } }
    LaunchedEffect(m.request) { m.request?.let { m.request = null; if (m.welcomed) go(it) } }
    LaunchedEffect(Unit) { m.noticeFlow.collectLatest { n -> if (bar.showSnackbar(n.text, if (n.undo == null) null else "Undo", duration = if (n.undo == null) SnackbarDuration.Short else SnackbarDuration.Long) == SnackbarResult.ActionPerformed) n.undo?.invoke() } }

    CompositionLocalProvider(LocalOrigins provides origins) { Box(Modifier.fillMaxSize().background(tones.bg)) {
        Column(if (open.isEmpty() && m.welcomed) Modifier.fillMaxSize() else Modifier.fillMaxSize().clearAndSetSemantics { }) {
            AnimatedContent(tab, Modifier.weight(1f).statusBarsPadding(), { fadeIn(tween(220)) togetherWith fadeOut(tween(90)) }, label = "tab") { t ->
                kept.SaveableStateProvider("tab$t") {
                    when (t) { 0 -> Today(m, p, go); 1 -> Library(m, p, go); else -> Tree(m, p, go) }
                }
            }
            NavigationBar(containerColor = tones.surface) {
                TABS.forEachIndexed { i, (name, icon) ->
                    NavigationBarItem(tab == i, { tab = i }, { Glyph(icon, if (tab == i) tones.bg else tones.soft, Modifier.size(24.dp)) }, label = { Text(name, style = Type.small) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = tones.ink, selectedTextColor = tones.ink, unselectedTextColor = tones.soft))
                }
            }
        }
        AnimatedContent(open.lastOrNull(), transitionSpec = {
            val slideIn = fadeIn(tween(240)) + slideInVertically(tween(320)) { it / 10 } + scaleIn(tween(320), .96f)
            val slideOut = fadeOut(tween(220)) + slideOutVertically(tween(260)) { it / 12 } + scaleOut(tween(260), .96f)
            val enter = if (!pushed || targetState == null || targetState in origins.of) EnterTransition.None else slideIn
            val exit = if (pushed) ExitTransition.KeepUntilTransitionsFinished else if (initialState in origins.of) ExitTransition.KeepUntilTransitionsFinished else slideOut
            // The deeper screen is always on top, both on the way in and on the way out.
            ContentTransform(enter, exit, open.size.toFloat(), null)
        }, label = "open") { s ->
            // An open screen covers the one below, so touches must not fall through.
            if (s != null) Growing(origins.of[s]?.takeIf { pushed || s.split("/")[1] == showing }, m.content.card(s.split("/").getOrElse(1) { "" }), { pushed }, { s in open }) {
                kept.SaveableStateProvider(s) {
                    val a = s.split("/")
                    when (a[0]) {
                        "card" -> CardScreen(m, p, a[1], a.getOrNull(2)?.toIntOrNull() ?: 0, back, go) { showing = it }
                        "chat" -> remember(a[1], m.content) { m.content.card(a[1])?.let(Ai::about) ?: m.content.fact(a[1])?.let { Ai.about(it, m.content.topics[it.topic].name) } }?.let { ChatScreen(m, p, it, back, go) }
                        "plan" -> PlanScreen(m, p, back, go)
                        "read" -> m.content.card(a[1])?.let { ReadScreen(m, it, back) }
                        "facts" -> FactsScreen(m, p, a[1], back, go)
                        "journey" -> Journey(m, p, back, go)
                        "stories" -> Stories(m, p, back, go)
                        "questions" -> Questions(m, back, go)
                        "tale" -> TaleScreen(m, p, a[1].toInt(), back) { back(); go("card/$it") }
                        else -> SettingsScreen(m, p, a.getOrNull(1) == "ai", back, go)
                    }
                }
            }
        }
        SnackbarHost(bar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(bottom = 80.dp)) { d ->
            Snackbar(d, Modifier.padding(horizontal = 8.dp), shape = RoundedCornerShape(20.dp), containerColor = tones.ink, contentColor = tones.bg, actionColor = if (tones.dark) hex("#C92F4F") else hex("#FF8E9E"))
        }
        m.party?.let { key(it) { Celebration(m, it) { if (m.party === it) m.party = null } } }
        AnimatedVisibility(!m.welcomed, enter = EnterTransition.None, exit = fadeOut(tween(350)) + scaleOut(tween(350), 1.06f)) { Welcome(m) { m.finishWelcome(); if (it.isNotEmpty()) go(it) } }
    } }
    BackHandler(tab != 0 && open.isEmpty()) { tab = 0 }
    BackHandler(open.isNotEmpty(), back)
}

/** The part of a growing screen that shows. A plain rounded outline is cut by the phone itself. A free path here is costly to draw and stopped the test emulator. */
private data class Window(val tall: Float, val round: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Rounded(RoundRect(0f, 0f, size.width, tall, CornerRadius(round)))
}

/** Grows its content out of [from], the small card's place on the screen, and shrinks it back there when it closes. */
@Composable
private fun AnimatedVisibilityScope.Growing(from: Rect?, card: Card?, opening: () -> Boolean, stays: () -> Boolean, content: @Composable () -> Unit) {
    val t by transition.animateFloat({ if (targetState == EnterExitState.Visible) tween(440, easing = FastOutSlowInEasing) else tween(340, easing = FastOutSlowInEasing) }, label = "grow") {
        when (it) { EnterExitState.PreEnter -> if (opening()) 0f else 1f; EnterExitState.Visible -> 1f; EnterExitState.PostExit -> if (stays()) 1f else 0f }
    }
    Box(Modifier.fillMaxSize().graphicsLayer {
        if (from != null && t < 1f) {
            val s = lerp(from.width / size.width, 1f, t)
            transformOrigin = TransformOrigin(0f, 0f); scaleX = s; scaleY = s; translationX = lerp(from.left, 0f, t); translationY = lerp(from.top, 0f, t)
            val tall = lerp(from.height, size.height, t) / s; val round = lerp(24.dp.toPx(), 0f, t) / s
            clip = true; shape = Window(tall, round)
        }
    }.pointerInput(Unit) { detectTapGestures { } }) {
        content()
        // The small card's own picture lies on top at first, so that the change is not seen.
        if (from != null && card != null && t < .6f) Box(Modifier.fillMaxWidth().aspectRatio(from.width / from.height).graphicsLayer { alpha = (1 - t / .6f).coerceIn(0f, 1f) }.landscape(card.art))
    }
}
