package io.github.vishalrajpurohit98.ashvattha

import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.ViewModelProvider
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runners.model.Statement
import org.robolectric.RuntimeEnvironment
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

/** Uses the app the way a reader does. Each step also saves a picture to build/shots. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h914dp-420dpi")
class ScreensTest {
    private val ui = createAndroidComposeRule<MainActivity>()
    /** Every test but the one for the welcome starts as a reader who has seen it. */
    private val seen = TestRule { base, d -> object : Statement() { override fun evaluate() {
        val app = RuntimeEnvironment.getApplication()
        // Android keeps the first test's Application here for the whole run, and with it the saved choices.
        ViewModelProvider.AndroidViewModelFactory::class.java.getDeclaredField("_instance").apply { isAccessible = true }.set(null, null)
        Prefs(app).welcomed = d.methodName != "welcomeANewReader"; base.evaluate() } } }
    @get:Rule val rules: RuleChain = RuleChain.outerRule(seen).around(ui)

    private fun shot(name: String) {
        // Pictures load on another thread, which the test clock does not know about.
        repeat(6) { Thread.sleep(60); ui.waitForIdle() }
        shotNow(name)
    }
    private fun shotNow(name: String) {
        val b = ui.runOnUiThread { ui.activity.window.decorView.let { v -> Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) } } }
        File("build/shots").apply { mkdirs() }.resolve("$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 90, it) }
    }
    private fun text(t: String) = ui.onAllNodesWithText(t, substring = true).onFirst()
    private fun tap(t: String) = ui.onAllNodes(hasText(t) and hasClickAction()).onLast().performClick()
    /** For buttons lower on a page: scrolls there first. A message or the Ask button may lie over the spot, so this does not go by position. */
    private fun press(t: String) { ui.onAllNodes(hasText(t) and hasClickAction()).onLast().performScrollTo().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    /** Pills off the edge of the screen do not exist yet, so their row must move first. */
    private fun pill(t: String) { ui.onAllNodes(hasScrollToNodeAction() and hasAnyDescendant(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))).onLast().performScrollToNode(hasText(t)); tap(t); ui.waitForIdle() }
    private fun topic(t: String) { ui.onAllNodes(hasText(t) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).onFirst().performClick(); ui.waitForIdle() }
    private fun SemanticsNodeInteraction.there() = apply { assertExists() }
    private fun back() { ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
    /** The facts and long texts are read on another thread just after the start. */
    private fun model() = ViewModelProvider(ui.activity)[AppModel::class.java].also { m -> var n = 0; while (!m.ready && n++ < 400) { Thread.sleep(25); ui.waitForIdle() }; assertTrue(m.ready); ui.waitForIdle() }
    private fun icon(d: String) = ui.onNodeWithContentDescription(d)

    @Test fun walkThroughTheApp() {
        text("What is on your mind?").there(); shot("01-today")
        tap("Anger"); shot("02-anger")
        ui.onAllNodes(SemanticsMatcher("can be turned over") { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Turn over" }).onFirst().performSemanticsAction(SemanticsActions.OnClick); shot("03-turned")
        press("Read more"); icon("Ask about this card").there(); shot("04-card")
        text("In simple words").there(); text("From daily life").there(); ui.onAllNodesWithText("Key words").assertCountEquals(0); press("Go deeper"); text("What is happening here").performScrollTo(); shot("04b-deeper"); text("Key words").performScrollTo(); shot("04c-words"); press("Next: the story"); shot("05-story"); press("Read the full story"); text("Show the short version").there(); shot("05b-full-story"); press("Meaning"); text("Other ways to see it").performScrollTo(); shot("06-views"); press("Practice"); ui.waitForIdle(); press("I did this"); text("Done today").there(); shot("07-practice")
        press("Grow a leaf"); text("Write a line first.").there()
        ui.onNode(hasSetTextAction()).performScrollTo().performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("I waited before replying.")) }; press("Grow a leaf"); shot("08-reflect")
        icon("Save this card").performClick(); icon("Remove from saved").there()
        back(); text("What is on your mind?").there()
        tap("You"); text("2 leaves").there(); text("Saved").performScrollTo(); shot("09-tree"); ui.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("I waited before replying.")); shot("09b-thoughts")
        tap("Learn"); ui.waitForIdle(); shot("12-learn"); tap("Journey"); ui.waitForIdle(); text("of 5 read").there(); shot("10-journey"); back()
        tap("Big questions"); ui.waitForIdle(); text("Five thinkers").there(); shot("11-questions"); back(); tap("Stories"); ui.waitForIdle(); shot("14-stories"); back()
        ui.onNode(hasSetTextAction()).performTextInput("mustard"); ui.onAllNodesWithText("Big questions").assertCountEquals(0); ui.onAllNodes(hasClickAction() and hasText("Worn-out clothes")).onFirst().performClick(); tap("Story"); text("begs for medicine").there(); back()
        icon("Clear search").performClick(); ui.onNode(hasSetTextAction()).performTextInput("zzzz"); text("No card matches").there()
        back(); text("What is on your mind?").there()
    }

    @Test fun welcomeANewReader() {
        text("What brings you here?").there(); tap("Understand the Gita and Upanishads"); shot("25-welcome-1"); tap("Next"); ui.waitForIdle()
        press("Hinglish"); text("Aapka haq sirf karm par hai").there(); shot("28-welcome-3"); tap("Begin"); ui.waitForIdle()
        text("Eight places, five cards each").there(); text("Dharm aur karm.").there()
        ui.activityRule.scenario.recreate(); ui.onAllNodesWithText("What brings you here?").assertCountEquals(0)
    }

    @Test fun hinglishReadingAndTextSize() {
        icon("Settings").performClick(); tap("Hinglish"); shot("29-settings-hinglish"); back()
        tap("Learn"); ui.onNode(hasSetTextAction()).performTextInput("chidiya"); ui.onAllNodes(hasClickAction() and hasText("Act, then let go")).onFirst().performClick()
        text("Aapka haq sirf karm par hai").there(); tap("Story"); text("Chidiya ki aankh").there(); shot("30-hinglish-story")
        icon("More").performClick(); ui.waitForIdle(); shot("30b-more"); tap("Reading view"); ui.waitForIdle(); icon("Larger text").performClick(); icon("Larger text").performClick(); text("120%").there(); shot("31-reading"); back()
        icon("More").there(); back(); back(); tap("Learn"); ui.waitForIdle(); icon("Clear search").performClick(); ui.waitForIdle(); tap("Big questions"); text("Main kaun hoon?").there(); back()
        tap("Today"); shot("32-today-hinglish")
    }

    @Test fun factsAndNewCards() {
        model(); text("Fact of the day").performScrollTo(); shot("40-today-fact")
        tap("Learn"); ui.waitForIdle(); tap("Facts"); ui.waitForIdle(); shot("41-facts"); text("One long evening").there(); text("Three days. Spread-out").there()
        text("One long evening").performClick(); ui.waitForIdle(); text("Source: Cepeda").there(); shot("43-fact-open")
        ui.onAllNodesWithContentDescription("Share as a picture").onFirst().there(); ui.onAllNodesWithContentDescription("Save this fact").onFirst().performClick(); icon("Remove from saved").there()
        ui.onNode(hasSetTextAction()).performTextInput("three hearts"); ui.waitForIdle(); shot("42-fact-search"); icon("Clear search").performClick(); ui.waitForIdle()
        text("One long evening").there(); press("Related card: The first step"); text("In simple words").there(); shot("44-new-card"); back()
        pill("Saved"); text("One long evening").there(); ui.onAllNodesWithContentDescription("Share as a picture").assertCountEquals(1); back(); text("All cards").there()
        tap("You"); ui.waitForIdle(); press("1 saved fact"); ui.waitForIdle(); text("One long evening").there(); back(); tap("Learn"); ui.waitForIdle()
        for ((group, card) in listOf("Ashtavakra" to "What binds you", "Lao Tzu" to "Let the mud settle")) {
            ui.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("All cards")); pill(group); shot("45-$group")
            ui.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText(card)); ui.onAllNodes(hasClickAction() and hasText(card)).onFirst().performClick(); ui.waitForIdle(); shot("46-$group-card"); tap("Story"); shot("47-$group-story"); back()
        }
        tap("Today"); ui.waitForIdle(); text("Ashvattha").performScrollTo(); icon("Settings").performClick(); ui.waitForIdle(); tap("Hinglish"); model(); back(); ui.waitForIdle(); text("Fact of the day").performScrollTo().performClick(); ui.waitForIdle(); topic("Shareer"); text("Kiske shareer mein").there(); text("Bachche ke. Lagbhag 300").there(); shot("48-hinglish-fact")
    }

    @Test fun theDailyPlan() {
        val m = model(); press("See the plan"); shot("60-plan-start"); press("Start the plan"); shot("61-plan"); text("0 of 40 days done").there(); text("What you read").performScrollTo(); shot("62-plan-choices"); back()
        text("Day 1 of 40").there(); text("Your fact: Mind").there(); ui.onAllNodesWithText("Fact of the day", substring = true).assertCountEquals(0); shot("63-today-plan")
        // The card's own button finishes the day too.
        ui.onAllNodes(hasClickAction() and hasText(m.content.course[0].title)).onFirst().performClick(); ui.waitForIdle(); icon("Mark as read").performClick(); back(); icon("Today’s card is done").there(); text("Tomorrow: ${m.content.course[1].title}").there()
        ui.onNodeWithContentDescription("Mark today’s fact as read").performScrollTo().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle(); text("Done for today").there(); shot("64-today-done"); assertEquals(setOf("f1"), m.progress.value.seen)
        press("Timetable"); text("1 of 40 days done").there(); ui.onNodeWithContentDescription("Day 1, ${m.content.course[0].title}, done").there(); shot("65-plan-day-1"); press("Turn the plan off"); back(); text("Today’s card").there()
        ui.runOnUiThread { m.editPlan { Plan(on = true, days = (1..40).map { "2026-10-${"%02d".format(it.coerceAtMost(30))}" }) }; m.toggleSaved(m.content.cards[3]); m.reflect(m.content.cards[3], "I washed the cup slowly.") }; Thread.sleep(50)
        ui.mainClock.advanceTimeBy(6000); ui.waitForIdle(); press("Look back"); text("You finished the 40 days").there(); shot("66-finished"); press("Start the 40 days again"); text("0 of 40 days done").there()
    }

    @Test fun askingAboutAFact() {
        val m = model(); tap("Learn"); ui.waitForIdle(); tap("Facts"); ui.waitForIdle(); topic("Body"); ui.onNode(hasSetTextAction()).performTextInput("100,000 times"); ui.waitForIdle()
        text("Your heart beats about").performClick(); ui.waitForIdle(); text("Not yet checked").there(); shot("70-fact-open"); press("Report this fact"); assertEquals(setOf("f81"), m.progress.value.doubts); text("Remove my report").there()
        press("Ask about this fact"); text("Connect a free AI model first").there()
        ui.runOnUiThread { m.updateAi(AiSettings(Provider.GROQ, mapOf(Provider.GROQ to "k"), mapOf(Provider.GROQ to "x"))) }; ui.waitForIdle(); text("Is this really true?").there(); shot("71-fact-chat"); back()
        icon("Clear search").performClick(); ui.waitForIdle(); pill("Reported"); text("Send this list").there(); text("Your heart beats about").there(); shot("72-reported")
        val brief = Ai.about(m.content.fact("f81")!!, "Body").brief; assertTrue("has not been checked" in brief && "Topic: Body" in brief); assertTrue("Source: CERN" in Ai.about(m.content.fact("f458")!!, "Inventions").brief)
    }

    @Test fun markAsRead() {
        val m = ViewModelProvider(ui.activity)[AppModel::class.java]; fun grid(t: String) = ui.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText(t))
        tap("Learn"); ui.waitForIdle(); grid("To read 40"); shot("50-to-read"); val c = m.content.cards.first()
        grid(c.title); ui.onAllNodes(hasClickAction() and hasText(c.title)).onFirst().performClick(); ui.waitForIdle(); assertEquals("opening is not reading", emptySet<String>(), m.progress.value.read)
        press("Mark this card as read"); shot("51-marked"); assertEquals(setOf(c.id), m.progress.value.read); icon("Mark as not read").there()
        press("Read, tap to undo"); assertEquals(emptySet<String>(), m.progress.value.read); icon("Mark as read").performClick(); assertEquals(setOf(c.id), m.progress.value.read)
        tap("Story"); press("Mark this story as read"); assertEquals(setOf(c.id), m.progress.value.stories); back()
        grid("To read 39"); ui.onAllNodes(hasClickAction() and hasText(c.title)).assertCountEquals(0); press("Read 1"); ui.onAllNodes(hasClickAction() and hasText(c.title)).onFirst().there(); shot("52-read"); press("To read 39")
        grid("Stories"); tap("Stories"); ui.waitForIdle(); text("To read 42").there(); tap("Read 1"); text(c.story.title).there(); shot("53-stories-read"); back()
        grid("Facts"); tap("Facts"); ui.waitForIdle(); text("To read 550").there(); ui.onAllNodesWithContentDescription("Mark as read").onFirst().performClick(); ui.waitForIdle(); text("To read 549").there(); shot("54-facts-marked")
        assertEquals(1, m.progress.value.seen.size); tap("Undo"); ui.waitForIdle(); text("To read 550").there(); tap("Read 0"); text("Nothing is marked as read here yet.").there(); back()
        grid("Journey"); tap("Journey"); ui.waitForIdle(); press("Read 1"); shot("55-journey-read"); text(c.title).there(); back()
    }

    @Test fun lightingAPlace() {
        ui.runOnUiThread { val m = ViewModelProvider(ui.activity)[AppModel::class.java]; ui.mainClock.autoAdvance = false; m.content.inPlace(1).forEach { m.markRead(it) } }
        repeat(45) { ui.mainClock.advanceTimeByFrame() }
        text("The river is lit").there(); shotNow("33-lit"); ui.mainClock.advanceTimeBy(6000); ui.mainClock.autoAdvance = true; ui.waitForIdle()
        ui.onAllNodesWithText("The river is lit").assertCountEquals(0)
    }

    @Test fun growingCard() {
        tap("Learn"); ui.waitForIdle(); ui.mainClock.autoAdvance = false
        ui.onAllNodes(hasClickAction() and hasText("Act, then let go")).onFirst().performClick()
        repeat(9) { ui.mainClock.advanceTimeByFrame() }; shotNow("34-growing-a"); repeat(6) { ui.mainClock.advanceTimeByFrame() }; shotNow("35-growing-b")
        ui.mainClock.advanceTimeBy(1500); ui.mainClock.autoAdvance = true; icon("More").there()
        ui.mainClock.autoAdvance = false; ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; repeat(12) { ui.mainClock.advanceTimeByFrame() }; shotNow("36-shrinking"); ui.mainClock.autoAdvance = true
        text("Search a word").there()
    }

    @Test fun picturesStoriesAndThemes() {
        tap("Learn"); ui.waitForIdle(); tap("Stories"); ui.waitForIdle(); text("The boy who questioned Death").performClick(); shot("15-tale")
        repeat(4) { tap("Next"); ui.waitForIdle() }; tap("Open its card"); text("Good or pleasant").there(); back()
        text("The boy who questioned Death").there(); back()
        icon("Settings").performClick(); shot("16-settings"); tap("Dark"); shot("17-dark-settings"); press("Backup")
        ui.onAllNodes(hasText("Copy as text") and hasClickAction()).onFirst().performScrollTo().performClick(); ui.waitForIdle()
        back(); shot("18-dark-learn"); tap("Today"); shot("19-dark-today"); tap("You"); shot("20-dark-tree")
        ui.activityRule.scenario.recreate(); text("Like the tree in Gita 15.1").there()
    }

    /** A small server on this computer stands in for the AI provider. */
    @Test fun askingAQuestion() {
        var asked = ""; var code = 200
        val server = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            while (!server.isClosed) try {
                server.accept().use { s ->
                    val r = s.getInputStream().bufferedReader(); val first = r.readLine(); var size = 0
                    while (true) { val l = r.readLine(); if (l.isNullOrEmpty()) break; if (l.startsWith("Content-Length", true)) size = l.substringAfter(":").trim().toInt() }
                    val status: Int; val body: String
                    if ("/models" in first) { status = 200; body = """{"data":[{"id":"small-llama","created":1790000000},{"id":"tts-1","created":1}]}""" } else {
                        val sent = StringBuilder(); var bytes = 0
                        while (bytes < size) { val c = r.read().toChar(); sent.append(c); bytes += c.toString().toByteArray().size }
                        asked = sent.toString(); status = code
                        body = if (code == 200) "data: {\"choices\":[{\"delta\":{\"content\":\"It means **do the work**\"}}]}\n\ndata: {\"choices\":[{\"delta\":{\"content\":\".\\n- Let the result be.\"}}]}\n\ndata: [DONE]\n\n" else """{"error":{"message":"slow down"}}"""
                    }
                    val b = body.toByteArray()
                    s.getOutputStream().apply { write("HTTP/1.1 $status X\r\nContent-Length: ${b.size}\r\nConnection: close\r\n\r\n".toByteArray()); write(b); flush() }
                }
            } catch (e: java.io.IOException) { /* closed */ }
        }
        try {
            icon("Settings").performClick()
            press("AI chat")
            ui.onAllNodes(hasText("Other") and hasClickAction()).onFirst().performScrollTo().performClick()
            ui.onNode(hasSetTextAction() and hasText("Address")).performScrollTo().performTextInput("http://127.0.0.1:${server.localPort}/v1")
            ui.onNode(hasText("Fetch latest models") and hasClickAction()).performScrollTo().performClick()
            ui.waitUntil(8000) { ui.onAllNodesWithText("Found 1 models", substring = true).fetchSemanticsNodes().isNotEmpty() }; shot("21-models")
            back(); tap("Learn"); ui.waitForIdle(); ui.onAllNodes(hasClickAction() and hasText("Act, then let go")).onFirst().performClick(); icon("Ask about this card").performClick(); shot("22-chat-empty")
            tap("Explain this simply")
            ui.waitUntil(8000) { ui.onAllNodesWithText("Let the result be", substring = true).fetchSemanticsNodes().isNotEmpty() }
            check("Act, then let go" in asked && "Explain this simply" in asked); shot("23-chat")
            code = 429; ui.onNode(hasSetTextAction()).performTextInput("And then?"); icon("Send").performClick()
            ui.waitUntil(8000) { ui.onAllNodesWithText("You have reached", substring = true).fetchSemanticsNodes().isNotEmpty() }
            ui.onNode(hasSetTextAction() and hasText("And then?")).assertExists(); shot("24-chat-error")
        } finally { server.close() }
    }
}
