package io.github.vishalrajpurohit98.ashvattha

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

/** The reminder, the widget and the shared picture, none of which need the app to be open. */
@RunWith(RobolectricTestRunner::class)
class DailyTest {
    private val c: Context = RuntimeEnvironment.getApplication()
    private fun save(b: Bitmap, name: String) = File("build/shots").apply { mkdirs() }.resolve("$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 90, it) }

    @Test fun theDayDecidesTheCard() {
        val content = Content.load(c); val start = LocalDate.of(2026, 12, 25)
        assertEquals(30, (0L until 30).map { content.daily(start.plusDays(it)).id }.toSet().size)
        assertEquals(content.daily(start).id, Content.load(c, true).daily(start).id)
    }

    @Test fun hinglishCoversEverything() {
        val en = Content.load(c); val hi = Content.load(c, true)
        en.cards.zip(hi.cards).forEach { (a, b) ->
            assertEquals(a.id, b.id); assertEquals(a.original, b.original); assertEquals(a.title, b.title); assertEquals(a.views.map { it.first }, b.views.map { it.first })
            assertTrue(a.id, a.meaning != b.meaning && a.why != b.why && a.now != b.now && a.practice != b.practice && a.story.text != b.story.text && a.views.zip(b.views).all { (x, y) -> x.second != y.second })
        }
        en.tales.zip(hi.tales).forEach { (a, b) -> assertEquals(a.scenes.size, b.scenes.size); assertTrue(a.scenes[0] != b.scenes[0]) }
        en.questions.zip(hi.questions).forEach { (a, b) -> assertEquals(a.answers.map { it.second }, b.answers.map { it.second }) }
    }

    @Test fun theReminderComesEveryDay() {
        val now = LocalDateTime.of(2026, 12, 31, 8, 0)
        assertEquals(LocalDateTime.of(2027, 1, 1, 8, 0), Reminder.next(480, now)); assertEquals(LocalDateTime.of(2026, 12, 31, 21, 30), Reminder.next(21 * 60 + 30, now))
        val alarms = shadowOf(c.getSystemService(AlarmManager::class.java)); val notes = shadowOf(c.getSystemService(NotificationManager::class.java))
        DailyReceiver().onReceive(c, Intent(Intent.ACTION_BOOT_COMPLETED)); assertEquals(0, alarms.scheduledAlarms.size)
        Prefs(c).remindAt = 480; Reminder.schedule(c); assertEquals(1, alarms.scheduledAlarms.size)
        DailyReceiver().onReceive(c, Intent(Reminder.FIRE)); assertEquals("no permission yet", 0, notes.size())
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        DailyReceiver().onReceive(c, Intent(Reminder.FIRE)); assertEquals(1, notes.size()); assertEquals(1, alarms.scheduledAlarms.size)
        val n = notes.allNotifications[0]; assertEquals(Content.load(c).daily().title, n.extras.getString("android.title"))
        assertEquals("card/${Content.load(c).daily().id}", shadowOf(n.contentIntent).savedIntent.getStringExtra(MainActivity.OPEN))
        // With a plan, the reminder names the day, and says nothing once the reading is done.
        val content = Content.load(c); val today = LocalDate.now().toString(); val file = File(c.filesDir, "progress.json")
        file.writeText(Progress(plan = Plan(on = true)).json().toString()); Reminder.show(c); assertEquals("Day 1: ${content.course[0].title}", notes.allNotifications.last().extras.getString("android.title")); assertEquals(content.course[0].id, content.cardNow(Plan(on = true)).id)
        file.writeText(Progress(plan = Plan(on = true, cards = false)).json().toString()); Reminder.show(c); assertEquals("Your fact for today", notes.allNotifications.last().extras.getString("android.title")); assertEquals("facts/f1", shadowOf(notes.allNotifications.last().contentIntent).savedIntent.getStringExtra(MainActivity.OPEN))
        file.writeText(Progress(plan = Plan(on = true, days = listOf(today), log = mapOf(today to "f1"))).json().toString()); Reminder.show(c); assertEquals(0, notes.size()); file.delete()
        Prefs(c).remindAt = -1; Reminder.schedule(c); assertEquals(0, alarms.scheduledAlarms.size)
    }

    @Test fun theWidgetShowsTheCard() {
        val card = Content.load(c).daily()
        val v = RemoteViews(c.packageName, R.layout.widget).apply { setImageViewBitmap(R.id.art, Pictures.art(card, 800, 440)); setTextViewText(R.id.title, card.title); setTextViewText(R.id.meaning, card.meaning); setTextViewText(R.id.from, card.shortRef) }.apply(c, FrameLayout(c))
        assertNotNull((v.findViewById<ImageView>(R.id.art).drawable as BitmapDrawable).bitmap); assertEquals(card.title, v.findViewById<TextView>(R.id.title).text.toString())
        v.measure(View.MeasureSpec.makeMeasureSpec(330, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(180, View.MeasureSpec.EXACTLY)); v.layout(0, 0, 330, 180)
        save(Bitmap.createBitmap(330, 180, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) }, "40-widget")
    }

    @Test fun everyCardMakesAPicture() {
        for (hinglish in listOf(false, true)) Content.load(c, hinglish).cards.forEach { x ->
            val b = Pictures.poster(c, x); assertEquals(1080, b.width); assertEquals(1350, b.height)
            if (!hinglish && x.id in setOf("g247", "asato", "epic") || hinglish && x.id == "g270") save(b, "41-poster-${x.id}")
        }
        for (hinglish in listOf(false, true)) Content.load(c, hinglish).let { all -> all.facts.forEachIndexed { n, f ->
            if (n % 7 == 0) Pictures.poster(c, f, all.topics[f.topic], all.symbols.getValue(f.symbol), 0xFF5B4FC9.toInt(), 0xFF2C2370.toInt()).let { b -> assertEquals(1350, b.height); if (n in setOf(0, 210, 448)) save(b, "42-fact-poster-${if (hinglish) "hi-" else ""}$n") }
        } }
        // Android keeps the folders of the first test's app for the whole run.
        (androidx.core.content.FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }.get(null) as MutableMap<*, *>).clear()
        val i = Pictures.share(c, Content.load(c).cards[0]); assertEquals(Intent.ACTION_CHOOSER, i.action); assertTrue(File(c.cacheDir, "share/act-then-let-go.png").length() > 10_000)
    }
}
