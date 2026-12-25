package io.github.vishalrajpurohit98.ashvattha.ui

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

private val TABS = listOf("Today" to Icons.TODAY, "Journey" to Icons.JOURNEY, "Explore" to Icons.EXPLORE, "Cards" to Icons.CARDS, "Tree" to Icons.TREE)

/** Five main screens, with cards, stories, chats and settings opening on top of them. */
@Composable
fun App(m: AppModel) {
    val p by m.progress.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // Each open screen is a short text such as "card/g247", so that it survives when Android closes the app.
    val open = rememberSaveable(saver = listSaver<SnapshotStateList<String>, String>({ it.toList() }, { mutableStateListOf<String>().apply { addAll(it) } })) { mutableStateListOf() }
    val kept = rememberSaveableStateHolder(); val bar = remember { SnackbarHostState() }
    val go = { s: String -> if (open.lastOrNull() != s) { open.remove(s); open.add(s) } }
    val back: () -> Unit = { open.removeLastOrNull()?.let { kept.removeState(it); m.hush() } }
    LaunchedEffect(Unit) { m.noticeFlow.collectLatest { n -> if (bar.showSnackbar(n.text, if (n.undo == null) null else "Undo", duration = if (n.undo == null) SnackbarDuration.Short else SnackbarDuration.Long) == SnackbarResult.ActionPerformed) n.undo?.invoke() } }

    Box(Modifier.fillMaxSize().background(tones.bg)) {
        Column(if (open.isEmpty()) Modifier.fillMaxSize() else Modifier.fillMaxSize().clearAndSetSemantics { }) {
            AnimatedContent(tab, Modifier.weight(1f).statusBarsPadding(), { fadeIn(tween(220)) togetherWith fadeOut(tween(90)) }, label = "tab") { t ->
                kept.SaveableStateProvider("tab$t") {
                    when (t) { 0 -> Today(m, p, go) { tab = it }; 1 -> Journey(m, p, go); 2 -> Explore(m, go); 3 -> Library(m, p, go); else -> Tree(m, p, go) }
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
            if (targetState != null && initialState !in open.dropLast(1).plus(null) || targetState == null || (initialState != null && initialState !in open)) fadeIn(tween(200)) togetherWith (fadeOut(tween(220)) + slideOutVertically(tween(260)) { it / 12 } + scaleOut(tween(260), .96f))
            else (fadeIn(tween(240)) + slideInVertically(tween(320)) { it / 10 } + scaleIn(tween(320), .96f)) togetherWith fadeOut(tween(200))
        }, label = "open") { s ->
            // An open screen covers the one below, so touches must not fall through.
            if (s != null) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
                kept.SaveableStateProvider(s) {
                    val a = s.split("/")
                    when (a[0]) {
                        "card" -> CardScreen(m, p, a[1], a.getOrNull(2)?.toIntOrNull() ?: 0, back, go)
                        "chat" -> m.content.card(a[1])?.let { ChatScreen(m, p, it, back, go) }
                        "tale" -> TaleScreen(m, a[1].toInt(), back) { back(); go("card/$it") }
                        else -> SettingsScreen(m, p, back)
                    }
                }
            }
        }
        SnackbarHost(bar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(bottom = 80.dp)) { d ->
            Snackbar(d, Modifier.padding(horizontal = 8.dp), shape = RoundedCornerShape(20.dp), containerColor = tones.ink, contentColor = tones.bg, actionColor = if (tones.dark) hex("#C92F4F") else hex("#FF8E9E"))
        }
    }
    BackHandler(tab != 0 && open.isEmpty()) { tab = 0 }
    BackHandler(open.isNotEmpty(), back)
}
