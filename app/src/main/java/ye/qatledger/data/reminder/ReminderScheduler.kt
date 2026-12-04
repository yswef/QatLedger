package ye.qatledger.data.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * تذكير يومي محلي (بدون إنترنت): AlarmManager يطلق إشعاراً
 * إذا لم يُقفل يوم اليوم بعد. يُعاد جدولته كل يوم عند الإطلاق.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (canNotify) {
            val open = PendingIntent.getActivity(
                context, 0,
                Intent(context, ye.qatledger.MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notification = NotificationCompat.Builder(context, ye.qatledger.QatApp.CHANNEL_REMINDER)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("دفتر القات — تذكير")
                .setContentText("لم تُقفل يوم اليوم بعد. سجّل حركة اليوم ثم أقفل اليومية.")
                .setAutoCancel(true)
                .setContentIntent(open)
                .build()
            manager?.notify(1001, notification)
        }
        // جدولة اليوم التالي
        val hour = intent.getIntExtra("hour", 20)
        val minute = intent.getIntExtra("minute", 0)
        ReminderScheduler.schedule(context, hour, minute)
    }
}

object ReminderScheduler {

    fun schedule(context: Context, hour: Int, minute: Int) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("hour", hour)
            putExtra("minute", minute)
        }
        val pending = PendingIntent.getBroadcast(
            context, 42, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val now = LocalTime.now()
        val targetTime = if (now.isBefore(LocalTime.of(hour, minute))) LocalTime.of(hour, minute)
        else LocalTime.of(hour, minute)
        val next = LocalDate.now().atTime(targetTime).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            .let { if (it <= System.currentTimeMillis()) it + 24 * 60 * 60 * 1000 else it }

        alarm.setInexactRepeating(
            AlarmManager.RTC_WAKEUP, next,
            AlarmManager.INTERVAL_DAY, pending
        )
    }

    fun cancel(context: Context) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = PendingIntent.getBroadcast(
            context, 42, Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        alarm.cancel(pending)
    }
}
