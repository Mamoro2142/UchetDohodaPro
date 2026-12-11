package com.example.uchetdohodapro

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.uchetdohodapro.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun MoneyOperationsPanel(shiftId: Long? = null, quickActions: Boolean = false) {
    val context = LocalContext.current
    val dao = remember(context) { WorkDatabase.getInstance(context).workDao() }
    val scope = rememberCoroutineScope()
    val data = LocalIncomeSnapshot.current
    val allOperations = data.operations
    val shifts = data.shifts
    val operations = allOperations.filter { shiftId == null || it.shiftId == shiftId }
    val orderedShifts = remember(shifts) { moneyOperationShiftOrder(shifts) }
    val numbers = shifts.sortedBy { it.id }.mapIndexed { index, shift -> shift.id to index + 1 }.toMap()
    var showForm by remember { mutableStateOf(false) }
    var initialType by remember { mutableStateOf(ADVANCE) }
    var editing by remember { mutableStateOf<MoneyOperationEntity?>(null) }
    var deleting by remember { mutableStateOf<MoneyOperationEntity?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    fun money(value: Double) = formatRubles(value)

    if (quickActions) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = !busy && !showForm, modifier = Modifier.weight(1f), onClick = {
                initialType = ADVANCE; editing = null; error = ""; showForm = true
            }) { Text("+ Аванс", color = androidx.compose.ui.graphics.Color(0xFFFF8A24)) }
            OutlinedButton(enabled = !busy && !showForm, modifier = Modifier.weight(1f), onClick = {
                initialType = FINE; editing = null; error = ""; showForm = true
            }) { Text("+ Штраф", color = MaterialTheme.colorScheme.error) }
        }
    } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Авансы и штрафы", style = MaterialTheme.typography.titleMedium)
        Text("Авансы: ${money(financeTotal(operations, ADVANCE))}")
        Text("Штрафы: ${money(financeTotal(operations, FINE))}")
        Button(enabled = !busy && !showForm, modifier = Modifier.fillMaxWidth(), onClick = {
            initialType = ADVANCE; editing = null; error = ""; showForm = true
        }) { Text("Добавить аванс или штраф") }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        if (operations.isEmpty()) Text("Финансовых операций пока нет", style = MaterialTheme.typography.bodySmall)
        operations.forEach { operation ->
            Card(Modifier.fillMaxWidth().seasonalCard()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${operation.date} · ${if (operation.type == ADVANCE) "Аванс" else "Штраф"} · ${money(operation.amountMinor / 100.0)}")
                    Text(operation.shiftId?.let { numbers[it]?.let { n -> "Вахта №$n" } } ?: "Без привязки к вахте", style = MaterialTheme.typography.bodySmall)
                    if (operation.comment.isNotBlank()) Text(operation.comment)
                    Row {
                        TextButton(enabled = !busy, onClick = { editing = operation; error = ""; showForm = true }) { Text("Изменить") }
                        TextButton(enabled = !busy, onClick = { deleting = operation; error = "" }) { Text("Удалить") }
                    }
                }
            }
        }
    }
    if (showForm) {
        val current = editing
        var selectedShift by remember(current?.id, shiftId) {
            mutableStateOf(if (current != null) current.shiftId else
                shiftId ?: orderedShifts.firstOrNull()?.id)
        }
        var type by remember(current?.id) { mutableStateOf(current?.type ?: initialType) }
        var date by remember(current?.id) { mutableStateOf(current?.date ?: LocalDate.now().toString()) }
        var amount by remember(current?.id) { mutableStateOf(current?.let { BigDecimal.valueOf(it.amountMinor, 2).toPlainString() } ?: "") }
        var comment by remember(current?.id) { mutableStateOf(current?.comment ?: "") }
        var showShiftOptions by remember(current?.id) { mutableStateOf(false) }
        val accent = if (type == ADVANCE) Color(0xFFFF8A24) else Color(0xFFFF5C5C)
        val operationName = if (type == ADVANCE) "аванс" else "штраф"
        val fmt = DateTimeFormatter.ofPattern("dd.MM.uuuu")
        fun shiftTitle(shift: ShiftEntity) = "Вахта №${numbers[shift.id] ?: "—"}"
        fun shiftPeriod(shift: ShiftEntity): String {
            val start = firstShiftWorkDate(shift.id, data.days)?.format(fmt) ?: "Ожидается первая смена"
            val end = shift.endDate?.let(::parseStoredDate)?.format(fmt) ?: "по настоящее время"
            return "$start — $end"
        }
        val chosen = shifts.firstOrNull { it.id == selectedShift }
        AlertDialog(
            onDismissRequest = { if (!busy) showForm = false },
            shape = RoundedCornerShape(22.dp),
            containerColor = Color(0xFF1C2023),
            title = { Text(if (current == null) "Добавить $operationName" else "Изменить операцию", color = accent, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(ADVANCE to "Аванс", FINE to "Штраф").forEach { (kind, label) ->
                            val color = if (kind == ADVANCE) Color(0xFFFF8A24) else Color(0xFFFF5C5C)
                            Surface(modifier = Modifier.weight(1f).selectable(selected = type == kind, enabled = !busy, role = Role.RadioButton, onClick = { type = kind }),
                                shape = RoundedCornerShape(12.dp), color = if (type == kind) color.copy(alpha = 0.14f) else Color(0xFF272C30),
                                border = BorderStroke(1.dp, if (type == kind) color else Color(0xFF454A4F))) {
                                Box(Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                    Text(label, color = if (type == kind) color else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF272C30)), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("СУММА ОПЕРАЦИИ", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9DA5AB))
                            OutlinedTextField(value = amount, onValueChange = { amount = it }, enabled = !busy,
                                modifier = Modifier.fillMaxWidth(), placeholder = { Text("0,00") }, suffix = { Text("₽", color = accent, fontSize = 22.sp) },
                                textStyle = MaterialTheme.typography.headlineSmall.copy(color = accent, fontWeight = FontWeight.Bold), singleLine = true,
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
                            Text("Будет вычтено из остатка к получению", style = MaterialTheme.typography.bodySmall, color = Color(0xFF9DA5AB))
                        }
                    }
                    OutlinedTextField(value = date, onValueChange = { date = it }, enabled = !busy, modifier = Modifier.fillMaxWidth(),
                        label = { Text("Дата (ГГГГ-ММ-ДД)") }, singleLine = true)
                    Text("Применить к вахте", style = MaterialTheme.typography.titleSmall)
                    Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF272C30), border = BorderStroke(1.dp, Color(0xFF454A4F)),
                        modifier = Modifier.fillMaxWidth().clickable(enabled = !busy && shiftId == null) { showShiftOptions = !showShiftOptions }) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(chosen?.let(::shiftTitle) ?: if (current != null && current.shiftId == null) "Без привязки к вахте" else "Выберите вахту", fontWeight = FontWeight.SemiBold)
                                if (chosen != null) {
                                    Text(shiftPeriod(chosen), style = MaterialTheme.typography.bodySmall)
                                    Text(if (chosen.isActive) "Активная" else "Завершена", style = MaterialTheme.typography.labelSmall, color = if (chosen.isActive) Color(0xFF43D17D) else Color(0xFF9DA5AB))
                                }
                            }
                            if (shiftId == null) Text(if (showShiftOptions) "⌃" else "⌄", color = accent, fontSize = 20.sp)
                        }
                    }
                    if (showShiftOptions && shiftId == null) {
                        orderedShifts.forEach { shift ->
                            Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF272C30),
                                border = BorderStroke(1.dp, if (selectedShift == shift.id) accent else Color(0xFF454A4F)),
                                modifier = Modifier.fillMaxWidth().selectable(selected = selectedShift == shift.id, enabled = !busy, role = Role.RadioButton, onClick = { selectedShift = shift.id; showShiftOptions = false })) {
                                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(shiftTitle(shift), fontWeight = FontWeight.SemiBold)
                                        Text(shiftPeriod(shift), style = MaterialTheme.typography.bodySmall)
                                        Text(if (shift.isActive) "Активная" else "Завершена", style = MaterialTheme.typography.labelSmall, color = if (shift.isActive) Color(0xFF43D17D) else Color(0xFF9DA5AB))
                                    }
                                    RadioButton(selected = selectedShift == shift.id, onClick = null)
                                }
                            }
                        }
                        if (current != null && current.shiftId == null) {
                            FilterChip(enabled = !busy, selected = selectedShift == null,
                                onClick = { selectedShift = null; showShiftOptions = false }, label = { Text("Без привязки к вахте") })
                        }
                    }
                    if (shifts.isEmpty() && current == null) Text("Сначала создайте вахту", color = MaterialTheme.colorScheme.error)
                    OutlinedTextField(value = comment, onValueChange = { if (it.length <= 4000) comment = it }, enabled = !busy,
                        modifier = Modifier.fillMaxWidth(), label = { Text("Комментарий (необязательно)") }, minLines = 2, maxLines = 4)
                    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = { Button(enabled = !busy, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF111315)), onClick = {
                if (busy) return@Button
                val minor = parseOperationMinor(amount)
                when {
                    minor == null -> error = "Укажите сумму больше нуля, максимум два знака после запятой."
                    !validOperationDate(date) -> error = "Укажите правильную дату ГГГГ-ММ-ДД."
                    (selectedShift == null && !(current != null && current.shiftId == null)) ||
                        (selectedShift != null && shifts.none { it.id == selectedShift }) -> error = "Выберите существующую вахту."
                    else -> {
                        busy = true; error = ""
                        val operation = MoneyOperationEntity(current?.id ?: 0, selectedShift, date, type, minor, comment.trim())
                        scope.launch {
                            try { dao.saveMoneyOperation(operation); showForm = false; editing = null }
                            catch (e: CancellationException) { throw e }
                            catch (e: Exception) { error = e.message ?: "Не удалось сохранить операцию. Попробуйте ещё раз." }
                            finally { busy = false }
                        }
                    }
                }
            }) { Text(if (busy) "Сохранение…" else if (current == null) "Добавить $operationName" else "Сохранить") } },
            dismissButton = { TextButton(enabled = !busy, onClick = { showForm = false }) { Text("Отмена") } }
        )
    }
    deleting?.let { operation ->
        AlertDialog(onDismissRequest = { if (!busy) deleting = null },
            title = { Text("Удалить операцию?") },
            text = { Text("Изменится только остаток к получению. Заработок рабочих дней сохранится.") },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                if (busy) return@TextButton
                busy = true
                scope.launch {
                    try { dao.deleteMoneyOperation(operation.id); deleting = null }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { error = "Не удалось удалить операцию."; deleting = null }
                    finally { busy = false }
                }
            }) { Text("Удалить") } },
            dismissButton = { TextButton(enabled = !busy, onClick = { deleting = null }) { Text("Отмена") } })
    }
}

/** Active first, then newest closing date. IDs only break ties; displayed numbers remain unchanged. */
internal fun moneyOperationShiftOrder(shifts: List<ShiftEntity>): List<ShiftEntity> = shifts.sortedWith(
    compareByDescending<ShiftEntity> { it.isActive }
        .thenByDescending { (if (it.isActive) null else it.endDate?.let(::parseStoredDate)) ?: parseStoredDate(it.startDate) ?: LocalDate.MIN }
        .thenByDescending { parseStoredDate(it.startDate) ?: LocalDate.MIN }
        .thenByDescending { it.id }
)
