package com.example.uchetdohodapro

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

    if (!quickActions) {
        Text("Авансы, доп. вычеты и штрафы", style = MaterialTheme.typography.titleMedium)
        Text("Авансы: ${money(financeTotal(operations, ADVANCE))}")
        Text("Доп. вычеты: ${money(deductionTotal(operations))}")
        Text("Штрафы: ${money(financeTotal(operations, FINE))}")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(ADVANCE to "+ Аванс", DeductionCategory.VEST.type to "+ Доп. вычет", FINE to "+ Штраф").forEach { (kind, label) ->
            OutlinedButton(enabled = !busy && !showForm, modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp), onClick = {
                    initialType = kind; editing = null; error = ""; showForm = true
                }) { Text(label, color = operationAccent(kind), fontSize = 11.sp,
                    maxLines = 2, textAlign = TextAlign.Center) }
        }
    }
    if (!quickActions) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        if (operations.isEmpty()) Text("Финансовых операций пока нет", style = MaterialTheme.typography.bodySmall)
        operations.forEach { operation ->
            Card(Modifier.fillMaxWidth().seasonalCard()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${operation.date} · ${moneyOperationTitle(operation)} · ${money(operation.amountMinor / 100.0)}")
                    Text(operation.shiftId?.let { numbers[it]?.let { n -> "Вахта №$n" } } ?: "Без привязки к вахте", style = MaterialTheme.typography.bodySmall)
                    if (operation.type != DeductionCategory.OTHER.type && operation.comment.isNotBlank()) Text(operation.comment)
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
        var comment by remember(current?.id) { mutableStateOf(current?.takeIf { it.type != DeductionCategory.OTHER.type }?.comment.orEmpty()) }
        var otherName by remember(current?.id) { mutableStateOf(current?.takeIf { it.type == DeductionCategory.OTHER.type }?.comment.orEmpty()) }
        var showShiftOptions by remember(current?.id) { mutableStateOf(false) }
        val isDeduction = deductionCategory(type) != null
        var categoryChosen by remember(current?.id) { mutableStateOf(current?.let { deductionCategory(it.type) != null } ?: false) }
        val accent = operationAccent(type)
        val operationName = when { type == ADVANCE -> "аванс"; isDeduction -> "доп. вычет"; else -> "штраф" }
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
                        listOf(ADVANCE to "Аванс", DeductionCategory.VEST.type to "Доп. вычет", FINE to "Штраф").forEach { (kind, label) ->
                            val color = operationAccent(kind)
                            val selected = if (deductionCategory(kind) != null) isDeduction else type == kind
                            Surface(modifier = Modifier.weight(1f).selectable(selected = selected, enabled = !busy, role = Role.RadioButton, onClick = {
                                if (!selected) { type = kind; categoryChosen = false }
                            }), shape = RoundedCornerShape(12.dp), color = if (selected) color.copy(alpha = 0.14f) else Color(0xFF272C30),
                                border = BorderStroke(1.dp, if (selected) color else Color(0xFF454A4F))) {
                                Box(Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                    Text(label, color = if (selected) color else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                    if (isDeduction) {
                        Text("Категория вычета", style = MaterialTheme.typography.titleSmall)
                        DeductionCategory.entries.chunked(2).forEach { categories ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                categories.forEach { category ->
                                    FilterChip(modifier = Modifier.weight(1f), enabled = !busy,
                                        selected = categoryChosen && type == category.type,
                                        onClick = { type = category.type; categoryChosen = true; error = "" },
                                        label = { Text(category.title, fontSize = 12.sp) })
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
                    if (type == DeductionCategory.OTHER.type) {
                        OutlinedTextField(value = otherName, onValueChange = { if (it.length <= 4000) otherName = it }, enabled = !busy,
                            modifier = Modifier.fillMaxWidth(), label = { Text("Название вычета (необязательно)") },
                            placeholder = { Text("Например, перчатки") }, singleLine = true,
                            supportingText = { Text("Это название попадёт в заявление на расчёт вместо «Прочее».") })
                    } else {
                        OutlinedTextField(value = comment, onValueChange = { if (it.length <= 4000) comment = it }, enabled = !busy,
                            modifier = Modifier.fillMaxWidth(), label = { Text("Комментарий (необязательно)") }, minLines = 2, maxLines = 4)
                    }
                    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = { Button(enabled = !busy, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF111315)), onClick = {
                if (busy) return@Button
                val minor = parseOperationMinor(amount)
                when {
                    isDeduction && !categoryChosen -> error = "Выберите категорию вычета."
                    minor == null -> error = "Укажите сумму больше нуля, максимум два знака после запятой."
                    !validOperationDate(date) -> error = "Укажите правильную дату ГГГГ-ММ-ДД."
                    (selectedShift == null && !(current != null && current.shiftId == null)) ||
                        (selectedShift != null && shifts.none { it.id == selectedShift }) -> error = "Выберите существующую вахту."
                    else -> {
                        busy = true; error = ""
                        val operation = MoneyOperationEntity(current?.id ?: 0, selectedShift, date, type, minor, (if (type == DeductionCategory.OTHER.type) otherName else comment).trim())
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

private fun operationAccent(type: String): Color = when {
    type == ADVANCE -> Color(0xFFFF8A24)
    deductionCategory(type) != null -> Color(0xFFEBC55A)
    else -> Color(0xFFFF5C5C)
}

/** Active first, then newest closing date. IDs only break ties; displayed numbers remain unchanged. */
internal fun moneyOperationShiftOrder(shifts: List<ShiftEntity>): List<ShiftEntity> = shifts.sortedWith(
    compareByDescending<ShiftEntity> { it.isActive }
        .thenByDescending { (if (it.isActive) null else it.endDate?.let(::parseStoredDate)) ?: parseStoredDate(it.startDate) ?: LocalDate.MIN }
        .thenByDescending { parseStoredDate(it.startDate) ?: LocalDate.MIN }
        .thenByDescending { it.id }
)
