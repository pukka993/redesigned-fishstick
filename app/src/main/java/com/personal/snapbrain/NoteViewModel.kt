package com.personal.snapbrain

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.personal.snapbrain.data.AppDatabase
import com.personal.snapbrain.data.NoteBucket
import com.personal.snapbrain.data.NoteEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SnapBrainUiState(
    val focusNotes: List<NoteEntity> = emptyList(),
    val inboxNotes: List<NoteEntity> = emptyList(),
    val doneNotes: List<NoteEntity> = emptyList()
)

class NoteViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = AppDatabase.getInstance(application).noteDao()
    private val ctx = application.applicationContext

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage

    val uiState: StateFlow<SnapBrainUiState> = dao.observeAll()
        .map { all ->
            SnapBrainUiState(
                focusNotes = all.filter { it.bucket == NoteBucket.FOCUS },
                inboxNotes = all.filter { it.bucket == NoteBucket.INBOX },
                doneNotes = all.filter { it.bucket == NoteBucket.DONE }
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SnapBrainUiState()
        )

    fun clearToast() {
        _toastMessage.value = null
    }

    fun addQuickNote(rawText: String, addToFocusIfRoom: Boolean = true) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        viewModelScope.launch {
            val focusCount = dao.countFocus()
            val bucket = if (addToFocusIfRoom && focusCount < MAX_FOCUS) {
                NoteBucket.FOCUS
            } else {
                NoteBucket.INBOX
            }
            dao.insert(NoteEntity(text = text, bucket = bucket))
            _toastMessage.value = if (bucket == NoteBucket.FOCUS) {
                "เพิ่มเข้า 'โฟกัส' แล้ว"
            } else {
                "เก็บเข้า 'กล่องพัก' แล้ว"
            }
        }
    }

    fun toggleDone(note: NoteEntity) {
        viewModelScope.launch {
            if (note.bucket == NoteBucket.DONE) {
                dao.update(
                    note.copy(
                        bucket = NoteBucket.INBOX,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            } else {
                dao.update(
                    note.copy(
                        bucket = NoteBucket.DONE,
                        isPinned = false,
                        reminderAtMillis = null,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
                NotificationHelper.cancelPinned(ctx, note.id)
                NotificationHelper.cancelReminder(ctx, note.id)
            }
        }
    }

    fun moveToFocus(note: NoteEntity) {
        viewModelScope.launch {
            if (note.bucket == NoteBucket.FOCUS) {
                dao.update(note.copy(bucket = NoteBucket.INBOX, updatedAtMillis = System.currentTimeMillis()))
                return@launch
            }
            val count = dao.countFocus()
            if (count >= MAX_FOCUS) {
                _toastMessage.value = "โฟกัสเต็มแล้ว ($MAX_FOCUS ข้อ) เคลียร์ก่อนนะครับ"
                return@launch
            }
            dao.update(note.copy(bucket = NoteBucket.FOCUS, updatedAtMillis = System.currentTimeMillis()))
        }
    }

    fun togglePin(note: NoteEntity) {
        viewModelScope.launch {
            val newPinned = !note.isPinned
            val updated = note.copy(isPinned = newPinned, updatedAtMillis = System.currentTimeMillis())
            dao.update(updated)
            if (newPinned) {
                NotificationHelper.showPinned(ctx, updated)
                _toastMessage.value = "ปักหมุดบนแถบแจ้งเตือนแล้ว"
            } else {
                NotificationHelper.cancelPinned(ctx, note.id)
                _toastMessage.value = "เอาหมุดออกแล้ว"
            }
        }
    }

    fun setReminder(note: NoteEntity, triggerAtMillis: Long, label: String) {
        viewModelScope.launch {
            val updated = note.copy(
                reminderAtMillis = triggerAtMillis,
                updatedAtMillis = System.currentTimeMillis()
            )
            dao.update(updated)
            NotificationHelper.scheduleReminder(ctx, note.id, note.text, triggerAtMillis)
            _toastMessage.value = "ตั้งเตือน $label แล้ว"
        }
    }

    fun clearReminder(note: NoteEntity) {
        viewModelScope.launch {
            val updated = note.copy(reminderAtMillis = null, updatedAtMillis = System.currentTimeMillis())
            dao.update(updated)
            NotificationHelper.cancelReminder(ctx, note.id)
            _toastMessage.value = "ยกเลิกแจ้งเตือนแล้ว"
        }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch {
            NotificationHelper.cancelPinned(ctx, note.id)
            NotificationHelper.cancelReminder(ctx, note.id)
            dao.delete(note)
        }
    }

    fun clearAllDone() {
        viewModelScope.launch {
            dao.clearDone()
            _toastMessage.value = "ล้างรายการที่เสร็จแล้ว"
        }
    }

    companion object {
        const val MAX_FOCUS = 3
    }
}
