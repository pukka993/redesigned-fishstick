package com.personal.snapbrain.data

import androidx.room.Entity
import androidx.room.PrimaryKey

object NoteBucket {
    const val FOCUS = "FOCUS"
    const val INBOX = "INBOX"
    const val DONE = "DONE"
}

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val text: String,
    val bucket: String = NoteBucket.INBOX,
    val isPinned: Boolean = false,
    val reminderAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)
