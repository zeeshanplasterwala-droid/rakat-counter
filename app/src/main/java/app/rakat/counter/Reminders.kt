package app.rakat.counter

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Optional nightly notification asking about prayers that are not marked yet. Runs fully on the phone. */
object Reminders {
    private const val WORK = "nightly_prayer_reminder"
    private const val CHANNEL = "prayer_reminders"
    private const val NOTIFICATION_ID = 1001

    /** (Re)schedule at a new time. */
    fun schedule(context: Context, hour: Int, minute: Int) =
        enqueue(context, hour, minute, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE)

    /** Make sure it is scheduled, without moving an existing schedule. */
    fun ensure(context: Context, hour: Int, minute: Int) =
        enqueue(context, hour, minute, ExistingPeriodicWorkPolicy.KEEP)

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
    }

    private fun enqueue(context: Context, hour: Int, minute: Int, policy: ExistingPeriodicWorkPolicy) {
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(hour, minute)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delayMinutes = Duration.between(now, next).toMinutes()
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, policy, request)
    }

    fun show(context: Context, unmarked: List<Fard>) {
        val nm = NotificationManagerCompat.from(context)
        if (!nm.areNotificationsEnabled()) return
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL, "Prayer reminders", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val names = unmarked.joinToString(", ") { it.label }
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setColor(0xFF1F6F4A.toInt())
            .setContentTitle("Did you pray today?")
            .setContentText("Not marked yet: $names")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            nm.notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // notification permission was removed
        }
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val record = TrackerStore(applicationContext).get(LocalDate.now())
        val unmarked = Fard.entries.filter { record.marks[it.ordinal] == Mark.NONE }
        if (unmarked.isNotEmpty()) Reminders.show(applicationContext, unmarked)
        return Result.success()
    }
}
