package com.personal.snapbrain

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.personal.snapbrain.data.AppDatabase
import com.personal.snapbrain.data.NoteBucket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val noteId = intent.getLongExtra(NotificationHelper.EXTRA_NOTE_ID, -1L)
        if (noteId <= 0L) return

        when (intent.action) {
            NotificationHelper.ACTION_SHOW_REMINDER -> {
                val text = intent.getStringExtra(NotificationHelper.EXTRA_NOTE_TEXT) ?: "มีสิ่งที่ต้องทำ"
                NotificationHelper.showReminder(context, noteId, text)
            }

            NotificationHelper.ACTION_MARK_DONE -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val dao = AppDatabase.getInstance(context).noteDao()
                        val note = dao.getById(noteId)
                        if (note != null) {
                            dao.update(
                                note.copy(
                                    bucket = NoteBucket.DONE,
                                    isPinned = false,
                                    reminderAtMillis = null,
                                    updatedAtMillis = System.currentTimeMillis()
                                )
                            )
                        }
                        NotificationHelper.cancelPinned(context, noteId)
                        NotificationHelper.cancelReminder(context, noteId)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
