package com.example.uchetdohodapro

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.uchetdohodapro.data.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val TrackingOrange = Color(0xFFFF8A24)
private val TrackingGreen = Color(0xFF43D17D)
private val TrackingBlue = Color(0xFF66B7EF)
private val TrackingPanel = Color(0xFF1C2023)

/** One shared mode per shift card; tapping any duration changes all displayed durations. */
@Composable
private fun SettlementDurationRow(
    label: String,
    color: Color,
    style: TextStyle,
    weight: FontWeight,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(
            role = Role.Button,
            onClickLabel = "Переключить календарные и рабочие дни",
            onClick = onToggle
        ).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, modifier = Modifier.weight(1f), color = color, style = style, fontWeight = weight)
        Text("⇄", color = color, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
internal fun SettlementRequestButton(
    shift: ShiftEntity, days: List<WorkDayEntity>, pauses: List<ShiftPauseEntity>, advances: Double, enabled: Boolean
) {
    if (shift.isActive) return
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val operations = LocalIncomeSnapshot.current.operations
    val dao = remember(context) { WorkDatabase.getInstance(context).workDao() }
    val scope = rememberCoroutineScope()
    var menu by remember(shift.id) { mutableStateOf(false) }
    var submissionDraft by remember(shift.id) { mutableStateOf(LocalDate.now()) }
    var pending by remember(shift.id) { mutableStateOf<SettlementEvent?>(null) }
    var editingReceipt by remember(shift.id) { mutableStateOf(false) }
    var busy by remember(shift.id) { mutableStateOf(false) }
    var error by remember(shift.id) { mutableStateOf<String?>(null) }
    var today by remember(shift.id) { mutableStateOf(LocalDate.now()) }
    // Calendar days are the default. Keep the choice only in the UI state, not in Room.
    var businessDays by rememberSaveable(shift.id) { mutableStateOf(false) }
    val dayMode = if (businessDays) SettlementDayMode.BUSINESS else SettlementDayMode.CALENDAR
    val toggleDayMode: () -> Unit = { businessDays = !businessDays }
    val end = shift.endDate?.let(::parseStoredDate)
    val submitted = shift.settlementSubmittedDate?.let(LocalDate::parse)
    val act = shift.settlementActDate?.let(LocalDate::parse)
    val paid = shift.settlementPaidDate?.let(LocalDate::parse)
    val visible = LocalScreenVisible.current
    LaunchedEffect(shift.id, submitted, paid, visible) {
        today = LocalDate.now()
        if (visible && submitted != null && paid == null) while (true) {
            delay(30_000L)
            today = LocalDate.now()
        }
    }
    val fmt = remember { DateTimeFormatter.ofPattern("dd.MM.uuuu") }
    fun copyText() {
        clipboard.setText(AnnotatedString(settlementRequestText(shift, days, pauses, advances, loadSettlementProfile(context), operations = operations)))
        Toast.makeText(context, "Заявление на расчёт скопировано", Toast.LENGTH_SHORT).show()
    }
    fun openReceipt(event: SettlementEvent, edit: Boolean = false) {
        error = null
        today = LocalDate.now()
        editingReceipt = edit
        pending = event
    }
    fun record(event: SettlementEvent, date: LocalDate = LocalDate.now(), edit: Boolean = false) {
        if (busy) return
        error = null
        busy = true
        scope.launch {
            try {
                if (event == SettlementEvent.SUBMIT) dao.saveSettlementSubmissionDate(shift.id, date, edit)
                else dao.saveSettlementReceiptDate(shift.id, event, date, edit)
                today = LocalDate.now()
                if (event == SettlementEvent.SUBMIT && !edit) copyText()
                menu = false
                pending = null
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = e.message ?: "Не удалось сохранить дату" }
            finally { busy = false }
        }
    }
    if (submitted == null) {
        Button(onClick = { error = null; today = LocalDate.now(); submissionDraft = today; menu = true }, enabled = enabled && !busy, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = TrackingOrange, contentColor = Color(0xFF111315))) {
            Text("Подать на расчёт")
        }
    } else {
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = TrackingPanel)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(if (paid != null) "Оплата получена" else "Подано на расчёт",
                    color = if (act != null) TrackingGreen else TrackingBlue, fontWeight = FontWeight.Bold)
                ReceiptDateRow("Дата подачи: ${submitted.format(fmt)}", enabled && !busy) { openReceipt(SettlementEvent.SUBMIT, true) }
                HorizontalDivider()
                if (act == null) {
                    Text("Ожидание акта", style = MaterialTheme.typography.titleMedium)
                    SettlementDurationRow(dayMode.durationLabel(submitted, today), TrackingOrange, MaterialTheme.typography.headlineSmall, FontWeight.Bold, toggleDayMode)
                    Button(onClick = { openReceipt(SettlementEvent.ACT) }, enabled = enabled && !busy, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = TrackingOrange, contentColor = Color(0xFF111315))) { Text("Пришёл акт") }
                } else {
                    SettlementDurationRow("Акт получен через ${dayMode.durationLabel(submitted, act)}", TrackingGreen, MaterialTheme.typography.bodyLarge, FontWeight.Medium, toggleDayMode)
                    ReceiptDateRow("Дата акта: ${act.format(fmt)}", enabled && !busy) { openReceipt(SettlementEvent.ACT, true) }
                    HorizontalDivider()
                    if (paid == null) {
                        Text("Ожидание оплаты", style = MaterialTheme.typography.titleMedium)
                        SettlementDurationRow(dayMode.durationLabel(act, today), TrackingOrange, MaterialTheme.typography.headlineSmall, FontWeight.Bold, toggleDayMode)
                        Button(onClick = { openReceipt(SettlementEvent.PAID) }, enabled = enabled && !busy, modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = TrackingOrange, contentColor = Color(0xFF111315))) { Text("Пришла оплата") }
                    } else {
                        SettlementDurationRow("Оплата получена через ${dayMode.durationLabel(act, paid)}", TrackingGreen, MaterialTheme.typography.bodyLarge, FontWeight.Medium, toggleDayMode)
                        ReceiptDateRow("Дата оплаты: ${paid.format(fmt)}", enabled && !busy) { openReceipt(SettlementEvent.PAID, true) }
                        HorizontalDivider()
                        Text("Общий срок ожидания", style = MaterialTheme.typography.bodyMedium)
                        SettlementDurationRow(dayMode.durationLabel(submitted, paid), TrackingGreen, MaterialTheme.typography.titleLarge, FontWeight.Bold, toggleDayMode)
                    }
                }
                Text(
                    if (businessDays) "Пн–Пт, без дня начала. Нажмите на срок для показа календарных дней."
                    else "Все дни, без дня начала. Нажмите на срок для показа рабочих дней.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(onClick = { copyText() }, enabled = enabled && !busy, modifier = Modifier.fillMaxWidth()) { Text("Скопировать расчёт") }
            }
        }
    }
    if (!menu && pending == null) error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    if (menu && pending == null) AlertDialog(onDismissRequest = { if (!busy) menu = false }, title = { Text("Расчёт по вахте") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { copyText(); menu = false }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Скопировать расчёт") }
            Text("Только копирование данных, без начала ожидания.", style = MaterialTheme.typography.bodySmall)
            ReceiptDateRow("Дата подачи: ${submissionDraft.format(fmt)}", !busy && end != null && end <= today) { openReceipt(SettlementEvent.SUBMIT) }
            Text("Укажите фактическую дату подачи, даже если заявление отправлено раньше.", style = MaterialTheme.typography.bodySmall)
            if (end == null || end > today) Text("Проверьте дату окончания вахты.", color = MaterialTheme.colorScheme.error)
            Button(onClick = { record(SettlementEvent.SUBMIT, submissionDraft) }, enabled = !busy && end != null && submissionDraft in end..today, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = TrackingOrange, contentColor = Color(0xFF111315))) { Text("Подать на расчёт") }
            Text("Копирует текст и запускает отсчёт. Отправьте заявление работодателю самостоятельно.", style = MaterialTheme.typography.bodySmall)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }, confirmButton = { TextButton(onClick = { menu = false }, enabled = !busy) { Text("Отмена") } })
    pending?.let { event ->
        val lower = when (event) {
            SettlementEvent.SUBMIT -> end
            SettlementEvent.ACT -> submitted
            SettlementEvent.PAID -> act
        }
        val upper = when (event) {
            SettlementEvent.SUBMIT -> minOf(today, act ?: today)
            SettlementEvent.ACT -> minOf(today, paid ?: today)
            SettlementEvent.PAID -> today
        }
        val existing = when (event) {
            SettlementEvent.SUBMIT -> submitted ?: submissionDraft
            SettlementEvent.ACT -> act
            SettlementEvent.PAID -> paid
        }
        if (lower != null && lower <= upper) {
            key(shift.id, event, editingReceipt) {
                SettlementReceiptDateDialog(
                    event = event, editing = editingReceipt,
                    initial = (existing ?: today).coerceIn(lower, upper),
                    earliest = lower, latest = upper, busy = busy, error = error,
                    onDismiss = { if (!busy) { pending = null; error = null } },
                    onSave = { date ->
                        if (event == SettlementEvent.SUBMIT && !editingReceipt) {
                            submissionDraft = date
                            pending = null
                            error = null
                        } else record(event, date, editingReceipt)
                    }
                )
            }
        } else {
            AlertDialog(onDismissRequest = { if (!busy) pending = null },
                title = { Text("Проверьте даты расчёта") },
                text = { Text("Нет допустимых дат. Проверьте дату предыдущего этапа и системную дату телефона.") },
                confirmButton = { TextButton(onClick = { pending = null }, enabled = !busy) { Text("Закрыть") } })
        }
    }
}

@Composable
private fun ReceiptDateRow(label: String, enabled: Boolean, onEdit: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = onEdit, enabled = enabled) { Text("Изменить", color = if (enabled) TrackingOrange else MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

private const val ReceiptDayMillis = 86_400_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettlementReceiptDateDialog(
    event: SettlementEvent, editing: Boolean, initial: LocalDate,
    earliest: LocalDate, latest: LocalDate, busy: Boolean, error: String?,
    onDismiss: () -> Unit, onSave: (LocalDate) -> Unit
) {
    // Material date picker represents calendar dates as UTC midnight, not local instants.
    val allowed = remember(earliest, latest) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                LocalDate.ofEpochDay(utcTimeMillis / ReceiptDayMillis) in earliest..latest
            override fun isSelectableYear(year: Int): Boolean = year in earliest.year..latest.year
        }
    }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.toEpochDay() * ReceiptDayMillis,
        initialDisplayedMonthMillis = initial.toEpochDay() * ReceiptDayMillis,
        yearRange = earliest.year..latest.year, selectableDates = allowed
    )
    val selected = state.selectedDateMillis?.let { LocalDate.ofEpochDay(it / ReceiptDayMillis) }
    val label = when (event) {
        SettlementEvent.SUBMIT -> "Дата подачи на расчёт"
        SettlementEvent.ACT -> "Дата получения акта"
        SettlementEvent.PAID -> "Дата получения оплаты"
    }
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { selected?.let(onSave) }, enabled = !busy && selected != null && selected in earliest..latest) {
                Text(if (editing) "Сохранить" else "Подтвердить")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Отмена") } }
    ) {
        Column {
            DatePicker(state = state, title = {
                Text(label, modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp),
                    style = MaterialTheme.typography.titleSmall)
            }, showModeToggle = true)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)) }
        }
    }
}
