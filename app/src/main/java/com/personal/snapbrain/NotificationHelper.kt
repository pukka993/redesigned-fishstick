package com.personal.snapbrain

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.personal.snapbrain.data.NoteEntity

object NotificationHelper {
    const val CHANNEL_PINNED = "snapbrain_pinned"
    const val CHANNEL_REMINDER = "snapbrain_reminder"

    const val ACTION_MARK_DONE = "com.personal.snapbrain.ACTION_MARK_DONE"
    const val ACTION_SHOW_REMINDER = "com.personal.snapbrain.ACTION_SHOW_REMINDER"
    const val EXTRA_NOTE_ID = "extra_note_id"
    const val EXTRA_NOTE_TEXT = "extra_note_text"

    private const val PINNED_ID_OFFSET = 10_000
    private const val REMINDER_ID_OFFSET = 50_000

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val pinnedChannel = NotificationChannel(
            CHANNEL_PINNED,
            "ปักหมุดกันลืม",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "แสดงข้อความสำคัญค้างไว้บนแถบแจ้งเตือน"
            setShowBadge(false)
        }

        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDER,
            "การแจ้งเตือนเวลา",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "แจ้งเตือนเมื่อถึงเวลาที่คุณตั้งไว้"
        }

        manager.createNotificationChannel(pinnedChannel)
        manager.createNotificationChannel(reminderChannel)
    }

    fun showPinned(context: Context, note: NoteEntity) {
        ensureChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            (PINNED_ID_OFFSET + note.id).toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_MARK_DONE
            putExtra(EXTRA_NOTE_ID, note.id)
        }
        val donePending = PendingIntent.getBroadcast(
            context,
            (PINNED_ID_OFFSET + note.id).toInt(),
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_PINNED)
            .setSmallIcon(R.drawable.ic_quick_note)
            .setContentTitle("ปักหมุดกันลืม")
            .setContentText(note.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(note.text))
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, "ทำเสร็จแล้ว", donePending)
            .build()

        manager.notify((PINNED_ID_OFFSET + note.id).toInt(), notification)
    }

    fun cancelPinned(context: Context, noteId: Long) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel((PINNED_ID_OFFSET + noteId).toInt())
    }

    fun showReminder(context: Context, noteId: Long, text: String) {
        ensureChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            (REMINDER_ID_OFFSET + noteId).toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_MARK_DONE
            putExtra(EXTRA_NOTE_ID, noteId)
        }
        val donePending = PendingIntent.getBroadcast(
            context,
            (REMINDER_ID_OFFSET + noteId).toInt(),
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_quick_note)
            .setContentTitle("เตือนความจำ · สมองสำรอง")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, "ทำเสร็จแล้ว", donePending)
            .build()

        manager.notify((REMINDER_ID_OFFSET + noteId).toInt(), notification)
    }

    fun scheduleReminder(context: Context, noteId: Long, text: String, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_SHOW_REMINDER
            putExtra(EXTRA_NOTE_ID, noteId)
            putExtra(EXTRA_NOTE_TEXT, text)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            (REMINDER_ID_OFFSET + noteId).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent
        )
    }

    fun cancelReminder(context: Context, noteId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_SHOW_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            (REMINDER_ID_OFFSET + noteId).toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel((REMINDER_ID_OFFSET + noteId).toInt())
    }
}
