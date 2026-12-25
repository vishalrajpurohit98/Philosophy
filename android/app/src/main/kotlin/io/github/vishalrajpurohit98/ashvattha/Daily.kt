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

/** Opens the app at one card. */
private fun openCard(c: Context, card: Card, code: Int): PendingIntent = PendingIntent.getActivity(
    c, code, Intent(c, MainActivity::class.java).putExtra(MainActivity.OPEN, "card/${card.id}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)
private fun millis(t: LocalDateTime) = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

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
        val card = Content.load(c, Prefs(c).hinglish).daily()
        m.notify(1, Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_notify).setColor(c.getColor(R.color.icon_ground)).setContentTitle(card.title).setContentText(card.meaning)
            .setStyle(Notification.BigTextStyle().bigText(card.meaning + "\n" + card.shortRef)).setContentIntent(openCard(c, card, 1)).setAutoCancel(true).build())
    }
}

/** Today's card on the home screen. */
class DailyWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, manager: AppWidgetManager, ids: IntArray) {
        val card = Content.load(c, Prefs(c).hinglish).daily()
        val art = Pictures.art(card, 800, 440)
        ids.forEach { id ->
            manager.updateAppWidget(id, RemoteViews(c.packageName, R.layout.widget).apply {
                setImageViewBitmap(R.id.art, art); setTextViewText(R.id.title, card.title); setTextViewText(R.id.meaning, card.meaning); setTextViewText(R.id.from, card.shortRef)
                setOnClickPendingIntent(android.R.id.background, openCard(c, card, 2))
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
