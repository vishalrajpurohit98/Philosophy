package io.github.vishalrajpurohit98.ashvattha

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class LogicTest {
    @get:Rule val dir = TemporaryFolder()
    private val content = Content.load(RuntimeEnvironment.getApplication())
    private val known = content.cards.map { it.id }.toSet()
    private fun until(what: String, f: () -> Boolean) { repeat(100) { if (f()) return; Thread.sleep(20) }; throw AssertionError(what) }

    @Test fun contentIsComplete() {
        assertEquals(40, known.size); assertEquals(8, content.places.size)
        assertEquals(550, content.facts.size); assertEquals(550, content.facts.map { it.id }.toSet().size); assertEquals(13, content.topics.size)
        content.facts.forEach { f -> assertTrue(f.card in known || f.card.isEmpty()); assertTrue(f.symbol in content.symbols); assertTrue(f.answer.isNotEmpty()) }
        content.topics.indices.forEach { t -> assertTrue(content.facts.count { it.topic == t } >= 25) }
        val hinglish = Content.load(RuntimeEnvironment.getApplication(), true)
        content.cards.zip(hinglish.cards).forEach { (a, b) -> assertEquals(a.id, b.id); assertTrue(a.depth.full != b.depth.full && a.depth.full.length > 700 && a.depth.words.size == b.depth.words.size) }
        content.facts.zip(hinglish.facts).forEach { (a, b) -> assertEquals(a.id, b.id); assertTrue(a.question != b.question) }
        assertEquals(40, (0L until 40).map { content.daily(java.time.LocalDate.ofEpochDay(20000 + it)).id }.toSet().size)
        assertEquals(550, (0L until 550).map { content.factOfTheDay(java.time.LocalDate.ofEpochDay(20000 + it)).id }.toSet().size)
        assertEquals(listOf("laoz", "lao1", "lao11", "lao33", "lao64", "lao15"), content.cards.filter { it.isIn("Lao Tzu") }.map { it.id })
        content.places.indices.forEach { assertEquals(5, content.inPlace(it).size) }
        content.cards.forEach { c -> assertTrue(c.symbol in content.symbols); assertTrue(c.moods.all { it in content.moods }) }
        content.ideas.forEach { i -> i.links.forEach { n -> assertTrue(content.ideas.any { it.name == n }) }; i.cards.forEach { assertTrue(it in known) } }
        val scenes = RuntimeEnvironment.getApplication().assets.list("scenes")!!.toSet()
        content.cards.forEach { assertTrue("s_${it.id}.webp" in scenes) }
        content.tales.forEachIndexed { i, t -> t.scenes.indices.forEach { assertTrue("t_${i}_$it.webp" in scenes) } }
    }

    @Test fun progressSurvivesARestart() {
        val s = Store(dir.root, known)
        s.update { it.copy(read = setOf("g247"), notes = listOf(Note("tat", "नमस्ते \"quoted\"", 5)), chat = mapOf("tat" to listOf(Msg(true, "Why?"), Msg(false, "Because")))) }
        until("not written") { Store(dir.root, known).progress.value.notes.isNotEmpty() }
        val back = Store(dir.root, known).progress.value
        assertEquals("नमस्ते \"quoted\"", back.notes[0].text); assertEquals(2, back.chat["tat"]!!.size); assertEquals(setOf("g247"), back.read)
    }

    @Test fun backupsAddUpWithoutDoubles() {
        val a = Progress(read = setOf("g247"), notes = listOf(Note("tat", "x", 5)), chat = mapOf("tat" to listOf(Msg(true, "a"))))
        val b = Progress(read = setOf("tat"), notes = listOf(Note("tat", "x", 5), Note("tat", "y", 6)), chat = mapOf("tat" to listOf(Msg(true, "a"), Msg(false, "b"))))
        val m = a.merge(b).merge(b)
        assertEquals(2, m.read.size); assertEquals(2, m.notes.size); assertEquals(2, m.chat["tat"]!!.size)
    }

    @Test fun websiteBackupsOpenAndDamagedOnesAreSafe() {
        val s = Store(dir.root, known)
        val web = """{"app":"ashvattha","version":2,"made":"2026-12-24T17:01:00.000Z","data":{"read":["g247","tat"],"fav":["tat"],"notes":[{"card":"tat","t":1700000000000,"text":"old note"}],"done":[{"card":"g247","t":1700000000001}],"lit":[2],"facts":["f3","x"],"draft":{"tat":"d"},"chat":{"tat":[{"r":"user","c":"q"},{"r":"assistant","c":"a"}]},"saved":1,"backup":2}}"""
        val p = s.unpack(web).progress
        assertEquals(2, p.read.size); assertEquals("old note", p.notes[0].text); assertEquals("d", p.draft["tat"]); assertEquals(setOf("f3"), p.facts); assertTrue(p.chat["tat"]!![0].user)
        val odd = s.unpack("""{"app":"ashvattha","data":{"read":["zzz",4,"tat"],"notes":[{"card":"zzz","t":1},{"card":"tat","t":"bad"},7],"done":"x","chat":{"tat":"x"},"lit":[99],"fav":null}}""").progress
        assertEquals(setOf("tat"), odd.read); assertEquals(0, odd.notes.size); assertEquals(0, odd.lit.size)
        assertThrows(BadBackup::class.java) { s.unpack("{\"app\"") }; assertThrows(BadBackup::class.java) { s.unpack("{\"app\":\"other\",\"data\":{}}") }
        s.update { p }; assertEquals(p.notes, s.unpack(s.pack()).progress.notes)
    }

    @Test fun modelListsKeepOnlyFreeChatModels() {
        val or = Ai.parseModels(Provider.OPENROUTER, """{"data":[{"id":"a/paid","created":9,"pricing":{"prompt":"0.1","completion":"0"}},{"id":"b/free","name":"B (free)","created":5,"pricing":{"prompt":"0","completion":"0"},"architecture":{"output_modalities":["text"]}},{"id":"c/pics","created":7,"pricing":{"prompt":"0","completion":"0"},"architecture":{"output_modalities":["image"]}},{"id":"r/auto","created":8,"pricing":{"prompt":"-1","completion":"-1"}},{"id":"d/new","created":6,"pricing":{"prompt":"0","completion":"0"}}]}""")
        assertEquals(listOf("d/new", "b/free"), or.map { it.id }); assertEquals("B", or[1].name)
        val groq = Ai.parseModels(Provider.GROQ, """{"data":[{"id":"whisper-large-v3","created":1},{"id":"openai/gpt-oss-120b","created":2},{"id":"gone","created":9,"active":false}]}""")
        assertEquals("openai/gpt-oss-120b", Ai.pick(Provider.GROQ, groq)); assertEquals(1, groq.size)
        val g = Ai.parseModels(Provider.GEMINI, """{"models":[{"name":"models/gemini-2.5-flash","displayName":"Old","supportedGenerationMethods":["generateContent"]},{"name":"models/gemini-3.5-flash","displayName":"New","supportedGenerationMethods":["generateContent"]},{"name":"models/gemini-embedding-1","supportedGenerationMethods":["embedContent"]}]}""")
        assertEquals("gemini-3.5-flash", Ai.pick(Provider.GEMINI, g)); assertEquals(2, g.size)
    }

    @Test fun streamedAnswersAreRead() {
        assertEquals("Hi", Ai.piece("""data: {"choices":[{"delta":{"content":"Hi"}}]}""", false))
        assertNull(Ai.piece("""data: {"choices":[{"delta":{"content":null,"reasoning":"x"}}]}""", false)); assertNull(Ai.piece("data: [DONE]", false)); assertNull(Ai.piece(": OPENROUTER PROCESSING", false)); assertNull(Ai.piece("", false))
        assertEquals("ok", Ai.piece("""data: {"candidates":[{"content":{"parts":[{"text":"no","thought":true},{"text":"ok"}]}}]}""", true))
        assertThrows(AiError::class.java) { Ai.piece("""data: {"error":{"message":"stopped"}}""", false) }
        assertEquals("Answer", Ai.clean("<think>hmm</think>\nAnswer")); assertEquals("", Ai.clean("<think>still thinking"))
    }

    @Test fun readMarksAreKeptInBackups() {
        val a = Progress(seen = setOf("f1", "f550"), stories = setOf("t0", "g247")); val known = setOf("g247")
        val b = Progress.from(a.json(), known); assertEquals(a.seen, b.seen); assertEquals(a.stories, b.stories)
        assertEquals(setOf("f1", "f550", "f2"), b.merge(Progress(seen = setOf("f2"))).seen)
        assertEquals(emptySet<String>(), Progress.from(org.json.JSONObject("""{"stories":["t9","nope"],"seen":["x"]}"""), known).stories)
    }

    @Test fun theCourseWaitsForTheReader() {
        assertEquals((0..7).flatMap { listOf(it, it, it, it, it) }, content.course.map { it.place })
        var p = Progress(plan = Plan(on = true, facts = false)); val a = content.course[0].id; val b = content.course[1].id
        assertEquals(a, p.plan.card(content, "2027-01-01")?.id)
        // Another card changes nothing. Today's card finishes the day, and only one day at a time.
        p = p.markCard(content, b, true, "2027-01-01"); assertEquals(0, p.plan.days.size)
        p = p.markCard(content, a, true, "2027-01-01"); assertEquals(listOf("2027-01-01"), p.plan.days); assertEquals(a, p.plan.card(content, "2027-01-01")?.id); assertTrue(p.plan.done(content, p.seen, "2027-01-01"))
        assertEquals(0, p.markCard(content, a, false, "2027-01-01").plan.days.size); assertTrue(b in p.reopenCard("2027-01-01").read)
        // Five missed days later it is still day 2, and a card that was read before still gets its day.
        assertEquals(1, p.plan.day("2027-01-06")); assertEquals(b, p.plan.card(content, "2027-01-06")?.id)
        p = p.markCard(content, b, true, "2027-01-06"); assertEquals(2, p.plan.days.size)
        val all = Plan(on = true, facts = false, days = (1..40).map { java.time.LocalDate.of(2027, 1, 1).plusDays(it.toLong()).toString() })
        assertEquals(content.course[39].id, all.card(content, all.days.last())?.id); assertNull(all.card(content, "2027-06-01")); assertTrue(all.done(content, emptySet(), "2027-06-01"))
    }

    @Test fun theDailyFactChangesTopicAndNeverRepeats() {
        var p = Progress(plan = Plan(on = true, cards = false, topics = setOf(0, 5))); val start = java.time.LocalDate.of(2027, 1, 1); val got = ArrayList<Fact>()
        repeat(12) { d -> val day = start.plusDays(d * 2L).toString(); val f = p.plan.fact(content, p.seen, day)!!; assertEquals(f, p.plan.fact(content, p.seen, start.plusDays(d * 2L + 1).toString())); p = p.markFact(content, f.id, true, day); assertEquals(f, p.plan.fact(content, p.seen, day)); got += f }
        assertEquals(12, got.toSet().size); assertEquals(List(6) { listOf(0, 5) }.flatten(), got.map { it.topic })
        val last = start.plusDays(22).toString(); assertEquals(got.last().id, p.markFact(content, got.last().id, false, last).plan.fact(content, p.seen - got.last().id, last)?.id)
        val every = content.facts.map { it.id }.toSet(); assertNull(p.plan.fact(content, every, "2028-01-01")); assertEquals(0, p.plan.copy(again = "2028-01-01").fact(content, every, "2028-01-01")?.topic)
        assertNull(Plan(on = false).fact(content, emptySet(), "2027-01-01"))
    }

    @Test fun thePlanIsInTheBackup() {
        val plan = Plan(true, true, false, setOf(2, 7), listOf("2027-01-01", "2027-01-03"), mapOf("2027-01-02" to "f9"), "2027-01-02")
        val p = Progress(plan = plan, doubts = setOf("f41"), chat = mapOf("f41" to listOf(Msg(true, "Why?"))), draft = mapOf("f41" to "no")); val b = Progress.from(p.json(), known)
        assertEquals(plan, b.plan); assertEquals(p.doubts, b.doubts); assertEquals(p.chat, b.chat); assertTrue(b.draft.isEmpty())
        assertEquals(plan, Progress(plan = Plan(on = true)).merge(p).plan); assertEquals(Plan(), Progress.from(JSONObject("{}"), known).plan)
        assertEquals(Plan(on = true), Plan.from(JSONObject("""{"on":true,"days":["soon",4],"topics":[99],"log":{"x":"f1","2027-01-01":"zz"},"again":"never"}""")))
    }
}
