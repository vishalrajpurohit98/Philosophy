package io.github.vishalrajpurohit98.ashvattha

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Opens the app at one screen, such as "card/g247". */
private fun openAt(c: Context, screen: String, code: Int): PendingIntent = PendingIntent.getActivity(
    c, code, Intent(c, MainActivity::class.java).putExtra(MainActivity.OPEN, screen).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)
private fun millis(t: LocalDateTime) = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

/** The card for today: the one of the plan if there is a course, and otherwise the one that everybody gets. */
fun Content.cardNow(p: Plan) = p.card(this, LocalDate.now().toString()) ?: daily()
private fun saved(c: Context, content: Content) = Store.peek(c.filesDir, content.cards.map { it.id }.toSet())

/** One quiet notification a day, at the time the reader chose. */
object Reminder {
    private const val CHANNEL = "daily"
    const val FIRE = "io.github.vishalrajpurohit98.ashvattha.REMIND"
    private fun alarm(c: Context) = PendingIntent.getBroadcast(c, 1, Intent(c, DailyReceiver::class.java).setAction(FIRE), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun next(at: Int, now: LocalDateTime): LocalDateTime = now.toLocalDate().atTime(LocalTime.of(at / 60, at % 60)).let { if (it.isAfter(now)) it else it.plusDays(1) }

    fun schedule(c: Context) {
        val alarms = c.getSystemService(AlarmManager::class.java); val at = Prefs(c).remindAt
        if (at < 0) alarms.cancel(alarm(c)) else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis(next(at, LocalDateTime.now())), alarm(c))
    }
    fun allowed(c: Context) = (Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) && c.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    fun show(c: Context) {
        if (!allowed(c)) return
        val m = c.getSystemService(NotificationManager::class.java)
        // Low importance: it appears in the list without a sound.
        m.createNotificationChannel(NotificationChannel(CHANNEL, "Daily card", NotificationManager.IMPORTANCE_LOW).apply { description = "One quiet reminder a day, at the time you choose" })
        val content = Content.load(c, Prefs(c).hinglish); val p = saved(c, content); val today = LocalDate.now().toString()
        val card = if (p.plan.on) p.plan.card(content, today)?.takeIf { !p.plan.cardDone(today) } else content.daily()
        val fact = if (p.plan.factDone(today)) null else p.plan.fact(content, p.seen, today)
        // Nothing is left to read today, so there is nothing to say.
        if (card == null && fact == null) return m.cancel(1)
        val title = if (card == null) "Your fact for today" else if (p.plan.on) "Day ${p.plan.day(today) + 1}: ${card.title}" else card.title
        val text = card?.meaning ?: fact!!.question
        val more = if (card == null) text + "\n" + fact!!.answer else if (fact != null) text + "\nFact: " + fact.question else text + "\n" + card.shortRef
        m.notify(1, Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_notify).setColor(c.getColor(R.color.icon_ground)).setContentTitle(title).setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(more)).setContentIntent(openAt(c, if (card != null) "card/${card.id}" else "facts/${fact!!.id}", 1)).setAutoCancel(true).build())
    }
}

/** Today's card on the home screen. */
class DailyWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, manager: AppWidgetManager, ids: IntArray) {
        val content = Content.load(c, Prefs(c).hinglish); val card = content.cardNow(saved(c, content).plan)
        val art = Pictures.art(card, 800, 440)
        ids.forEach { id ->
            manager.updateAppWidget(id, RemoteViews(c.packageName, R.layout.widget).apply {
                setImageViewBitmap(R.id.art, art); setTextViewText(R.id.title, card.title); setTextViewText(R.id.meaning, card.meaning); setTextViewText(R.id.from, card.shortRef)
                setOnClickPendingIntent(android.R.id.background, openAt(c, "card/${card.id}", 2))
            })
        }
        // The card changes with the date. A few minutes' delay does not matter, so this never wakes the phone.
        c.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, millis(LocalDate.now().plusDays(1).atTime(0, 1)), midnight(c))
    }
    override fun onDisabled(c: Context) = c.getSystemService(AlarmManager::class.java).cancel(midnight(c))

    companion object {
        const val MIDNIGHT = "io.github.vishalrajpurohit98.ashvattha.MIDNIGHT"
        private fun midnight(c: Context) = PendingIntent.getBroadcast(c, 2, Intent(c, DailyReceiver::class.java).setAction(MIDNIGHT), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        fun refresh(c: Context) {
            val m = AppWidgetManager.getInstance(c) ?: return; val ids = m.getAppWidgetIds(ComponentName(c, DailyWidget::class.java))
            if (ids.isNotEmpty()) DailyWidget().onUpdate(c, m, ids)
        }
        fun canAdd(c: Context) = AppWidgetManager.getInstance(c)?.isRequestPinAppWidgetSupported == true
        fun add(c: Context) = AppWidgetManager.getInstance(c).requestPinAppWidget(ComponentName(c, DailyWidget::class.java), null, null)
    }
}

/** Wakes for the reminder and at midnight, and sets both alarms again after a restart, an update or a change of clock. */
class DailyReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Reminder.FIRE) Reminder.show(c)
        Reminder.schedule(c)
        if (i.action != Reminder.FIRE) DailyWidget.refresh(c)
    }
}
