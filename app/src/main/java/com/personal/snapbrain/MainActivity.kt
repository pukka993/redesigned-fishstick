package com.personal.snapbrain

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personal.snapbrain.data.NoteBucket
import com.personal.snapbrain.data.NoteEntity
import com.personal.snapbrain.ui.theme.SnapBrainTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val viewModel: NoteViewModel by viewModels()

    private val startVoiceSignal = mutableIntStateOf(0)
    private val focusInputSignal = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationHelper.ensureChannels(this)
        handleLaunchIntent(intent)

        setContent {
            SnapBrainTheme {
                SnapBrainApp(
                    viewModel = viewModel,
                    startVoiceSignal = startVoiceSignal.intValue,
                    focusInputSignal = focusInputSignal.intValue
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_START_VOICE, false)) {
            startVoiceSignal.intValue += 1
        } else {
            focusInputSignal.intValue += 1
        }
    }

    companion object {
        const val EXTRA_START_VOICE = "extra_start_voice"
        const val EXTRA_AUTO_FOCUS = "extra_auto_focus"
    }
}

@Composable
private fun SnapBrainApp(
    viewModel: NoteViewModel,
    startVoiceSignal: Int,
    focusInputSignal: Int
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var inputText by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = โฟกัส, 1 = กล่องพัก, 2 = เสร็จแล้ว
    var reminderTarget by remember { mutableStateOf<NoteEntity?>(null) }

    val focusRequester = remember { FocusRequester() }

    // Notification permission launcher (Android 13+)
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    // Voice-to-text launcher
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotEmpty()) {
                viewModel.addQuickNote(spoken, addToFocusIfRoom = (selectedTab == 0))
            }
        }
    }

    fun launchVoice() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "th-TH")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "พูดสิ่งที่ต้องการจด...")
        }
        try {
            voiceLauncher.launch(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "เครื่องนี้ยังไม่มีบริการแปลงเสียงเป็นข้อความ", Toast.LENGTH_SHORT).show()
        }
    }

    fun ensureNotifPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Auto-focus keyboard immediately on launch or Quick Settings tile tap
    LaunchedEffect(focusInputSignal) {
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {
        }
    }

    // Auto-launch voice when tapped from Widget mic button
    LaunchedEffect(startVoiceSignal) {
        if (startVoiceSignal > 0) {
            launchVoice()
        }
    }

    // Show quick feedback snackbar
    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            QuickCaptureBar(
                text = inputText,
                onTextChange = { inputText = it },
                onSubmit = {
                    if (inputText.isNotBlank()) {
                        viewModel.addQuickNote(
                            rawText = inputText,
                            addToFocusIfRoom = (selectedTab == 0)
                        )
                        inputText = ""
                    }
                },
                onMicClick = { launchVoice() },
                focusRequester = focusRequester
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Compact Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "สมองสำรอง",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "จดก่อน ลืมทีหลัง · โฟกัสทีละ ${NoteViewModel.MAX_FOCUS} เรื่อง",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (selectedTab == 2 && state.doneNotes.isNotEmpty()) {
                    TextButton(onClick = { viewModel.clearAllDone() }) {
                        Text("ล้างทั้งหมด")
                    }
                }
            }

            // Simple 3-tab bar
            val tabs = listOf(
                "โฟกัส (${state.focusNotes.size}/${NoteViewModel.MAX_FOCUS})",
                "กล่องพัก (${state.inboxNotes.size})",
                "เสร็จ (${state.doneNotes.size})"
            )
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = title,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            val currentList = when (selectedTab) {
                0 -> state.focusNotes
                1 -> state.inboxNotes
                else -> state.doneNotes
            }

            if (currentList.isEmpty()) {
                EmptyState(selectedTab = selectedTab)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(currentList, key = { it.id }) { note ->
                        NoteCard(
                            note = note,
                            onToggleDone = { viewModel.toggleDone(note) },
                            onToggleFocus = { viewModel.moveToFocus(note) },
                            onTogglePin = {
                                ensureNotifPermission()
                                viewModel.togglePin(note)
                            },
                            onReminderClick = {
                                ensureNotifPermission()
                                reminderTarget = note
                            },
                            onDelete = { viewModel.deleteNote(note) }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(8.dp)) }
                }
            }
        }
    }

    // One-tap snooze / reminder dialog
    reminderTarget?.let { target ->
        ReminderDialog(
            note = target,
            onDismiss = { reminderTarget = null },
            onSelect = { millis, label ->
                viewModel.setReminder(target, millis, label)
                reminderTarget = null
            },
            onClear = {
                viewModel.clearReminder(target)
                reminderTarget = null
            }
        )
    }
}

@Composable
private fun QuickCaptureBar(
    text: String,
    onTextChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onMicClick: () -> Unit,
    focusRequester: FocusRequester
) {
    Surface(
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = { Text("คิดอะไรออก พิมพ์ไว้ก่อนเลย...") },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSubmit() })
            )

            Spacer(modifier = Modifier.width(8.dp))

            if (text.isBlank()) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable { onMicClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "พูดเพื่อจด",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable { onSubmit() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = "บันทึก",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteCard(
    note: NoteEntity,
    onToggleDone: () -> Unit,
    onToggleFocus: () -> Unit,
    onTogglePin: () -> Unit,
    onReminderClick: () -> Unit,
    onDelete: () -> Unit
) {
    val isDone = note.bucket == NoteBucket.DONE
    val isFocus = note.bucket == NoteBucket.FOCUS

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isFocus) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isFocus) 2.dp else 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onToggleDone,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (isDone) "นำกลับ" else "ทำเสร็จแล้ว",
                        tint = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = note.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isDone) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                    )

                    AnimatedVisibility(visible = note.isPinned || note.reminderAtMillis != null) {
                        Row(
                            modifier = Modifier.padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (note.isPinned) {
                                FilterChip(
                                    selected = true,
                                    onClick = onTogglePin,
                                    label = { Text("ปักหมุดอยู่", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                            note.reminderAtMillis?.let { millis ->
                                val fmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
                                FilterChip(
                                    selected = true,
                                    onClick = onReminderClick,
                                    label = { Text("เตือน ${fmt.format(Date(millis))}", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isDone) {
                    IconButton(onClick = onToggleFocus, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = if (isFocus) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = if (isFocus) "ย้ายไปกล่องพัก" else "ปักเข้าโฟกัส",
                            tint = if (isFocus) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onTogglePin, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "ปักหมุดแจ้งเตือน",
                            tint = if (note.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onReminderClick, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = "ตั้งเวลาเตือน",
                            tint = if (note.reminderAtMillis != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    IconButton(onClick = onToggleDone, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Restore,
                            contentDescription = "นำกลับมาทำ",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "ลบ",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyState(selectedTab: Int) {
    val (title, subtitle) = when (selectedTab) {
        0 -> "โฟกัสว่างอยู่!" to "พิมพ์หรือกดปุ่มไมค์ด้านล่างเพื่อจดสิ่งที่ต้องทำตอนนี้ได้เลย"
        1 -> "กล่องพักสะอาดมาก" to "ความคิดที่จดไว้เกิน 3 ข้อจะมารวมอยู่ที่นี่"
        else -> "ยังไม่มีรายการที่ทำเสร็จ" to "ติ๊กวงกลมหน้างานเมื่อทำเสร็จ รายการจะมาเก็บไว้ที่นี่"
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReminderDialog(
    note: NoteEntity,
    onDismiss: () -> Unit,
    onSelect: (Long, String) -> Unit,
    onClear: () -> Unit
) {
    val now = System.currentTimeMillis()
    val tomorrow9 = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, 9)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("เตือนเรื่องนี้เมื่อไหร่?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = note.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = { onSelect(now + 15 * 60_000L, "อีก 15 นาที") },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("อีก 15 นาที") }
                TextButton(
                    onClick = { onSelect(now + 30 * 60_000L, "อีก 30 นาที") },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("อีก 30 นาที") }
                TextButton(
                    onClick = { onSelect(now + 2 * 60 * 60_000L, "อีก 2 ชั่วโมง") },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("อีก 2 ชั่วโมง") }
                TextButton(
                    onClick = { onSelect(tomorrow9, "พรุ่งนี้ 09:00 น.") },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("พรุ่งนี้ 09:00 น.") }

                if (note.reminderAtMillis != null) {
                    TextButton(
                        onClick = onClear,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("ยกเลิกการแจ้งเตือน") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("ปิด") }
        }
    )
}
