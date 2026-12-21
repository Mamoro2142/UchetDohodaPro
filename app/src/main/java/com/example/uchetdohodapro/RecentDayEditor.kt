package com.example.uchetdohodapro

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.example.uchetdohodapro.data.WorkDatabase
import com.example.uchetdohodapro.data.WorkDayEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Same editor and DAO as the work history. Never inserts a new day or changes its rates. */
@Composable
internal fun RecentDayEditor(day: WorkDayEntity, onClose: () -> Unit) {
    val context = LocalContext.current
    val dao = remember(context) { WorkDatabase.getInstance(context).workDao() }
    val scope = rememberCoroutineScope()
    val shifts = LocalIncomeSnapshot.current.shifts
    val numbers = remember(shifts) { shifts.sortedBy { it.id }.mapIndexed { index, shift -> shift.id to index + 1 }.toMap() }
    var saving by remember(day.id) { mutableStateOf(false) }
    var deleting by remember(day.id) { mutableStateOf(false) }
    var error by remember(day.id) { mutableStateOf("") }
    fun save(action: suspend () -> Unit) {
        if (saving) return
        saving = true
        error = ""
        scope.launch {
            try {
                action()
                deleting = false
                onClose()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                deleting = false
                error = e.message ?: "Не удалось изменить запись."
            } finally { saving = false }
        }
    }
    BackHandler(enabled = LocalScreenVisible.current) { if (!saving) onClose() }
    WorkDayEditScreen(day = day, shifts = shifts, shiftNumbers = numbers, saving = saving,
        onBack = { if (!saving) onClose() },
        onSave = { updated -> save { dao.updateWorkDay(updated) } },
        onDelete = { if (!saving) deleting = true }, error = error)
    if (deleting && LocalScreenVisible.current) AlertDialog(
        onDismissRequest = { if (!saving) deleting = false },
        title = { Text("Удалить рабочий день?") },
        text = { Text("Запись за ${day.date} будет удалена без возможности восстановления.") },
        confirmButton = { TextButton(enabled = !saving, onClick = { save { dao.deleteWorkDay(day.id) } }) { Text("Удалить", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(enabled = !saving, onClick = { deleting = false }) { Text("Отмена") } }
    )
}
