
package com.example.uchetdohodapro

import androidx.activity.compose.BackHandler
import com.example.uchetdohodapro.data.parseStoredDate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.uchetdohodapro.data.ShiftEntity
import com.example.uchetdohodapro.data.WorkDatabase
import com.example.uchetdohodapro.data.financeTotal
import com.example.uchetdohodapro.data.ADVANCE
import com.example.uchetdohodapro.data.FINE
import com.example.uchetdohodapro.data.deductionTotal
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import com.example.uchetdohodapro.data.shiftReopenError
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import com.example.uchetdohodapro.data.uniqueWorkDayCount

@Composable
fun ShiftScreen(
    onDetailsVisibilityChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current

    val dao = remember(context) {
        WorkDatabase.getInstance(context).workDao()
    }

    val scope = rememberCoroutineScope()

    val data = LocalIncomeSnapshot.current
    val shifts = data.shifts
    val workDays = data.days
    val operations = data.operations
    val pauses = data.pauses
    val latestClosedId = latestClosedShift(shifts)?.id

    val activeShift = shifts.firstOrNull {
        it.isActive
    }

    val formatter = remember {
        DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT)
    }

    fun today(): String {
        return LocalDate.now().format(formatter)
    }

    fun shiftDaysCount(shiftId: Long): Int {
        return uniqueWorkDayCount(workDays.filter { it.shiftId == shiftId })
    }

    fun shiftIncome(shiftId: Long): Double {
        return workDays
            .filter { it.shiftId == shiftId }
            .sumOf { it.calculateIncome() }
    }

    fun money(value: Double): String {
        return formatRubles(value)
    }

    // Порядковые номера вместо внутренних ID.
    // Сортируем по ID создания, а не по положению
    // в списке, возвращённом базой данных.
    val shiftNumbers = remember(shifts) {
        shifts
            .sortedBy { it.id }
            .mapIndexed { index, shift ->
                shift.id to (index + 1)
            }
            .toMap()
    }

    fun shiftNumber(shiftId: Long): String = shiftNumbers[shiftId]?.toString() ?: "—"

    var creatingShift by remember { mutableStateOf(false) }
    var closingShift by remember { mutableStateOf<ShiftEntity?>(null) }
    var reopeningShift by remember { mutableStateOf<ShiftEntity?>(null) }
    var closeFromDateEditor by remember { mutableStateOf(false) }
    var editingShift by remember {
        mutableStateOf<ShiftEntity?>(null)
    }

    var deletingShift by remember {
        mutableStateOf<ShiftEntity?>(null)
    }

    var selectedShift by remember {
        mutableStateOf<ShiftEntity?>(null)
    }
    DisposableEffect(selectedShift != null) {
    onDetailsVisibilityChanged(selectedShift != null)

    onDispose {
        onDetailsVisibilityChanged(false)
    }
    }

    var startDate by remember {
        mutableStateOf("")
    }

    var endDate by remember {
        mutableStateOf("")
    }

    var errorMessage by remember {
        mutableStateOf<String?>(null)
    }

    var operationError by remember {
        mutableStateOf<String?>(null)
    }

    var busy by remember {
        mutableStateOf(false)
    }

    // Системный жест "Назад" закрывает
    // подробную статистику выбранной вахты.
    BackHandler(
        enabled = LocalScreenVisible.current && selectedShift != null
    ) {
        selectedShift = null
    }

    val detailsShift = shifts.firstOrNull { it.id == selectedShift?.id }
    LaunchedEffect(selectedShift?.id, shifts) {
        if (selectedShift != null && detailsShift == null) selectedShift = null
    }

    val preparedDetail = detailsShift ?: activeShift ?: latestClosedShift(shifts)
    val detailOpen = detailsShift != null
    RetainedScreenDeck(active = if (detailOpen) 1 else 0, modifier = Modifier.fillMaxSize()) {
    ScreenSlot(!detailOpen) {

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            WinterPageHeader()
            Text(
                text = "Управление вахтами",
                style = MaterialTheme.typography.headlineSmall
            )

            if (operationError != null) {
                Text(
                    text = operationError!!,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (activeShift == null) {
                Button(
                    onClick = { creatingShift = true },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Начать вахту")
                }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth().seasonalCard()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement =
                            Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Активная вахта №${
                                shiftNumber(activeShift.id)
                            }",
                            color = Color(0xFF43D17D)
                        )

                        Text(
                            "Начало: ${shiftReportingStart(activeShift, workDays)}"
                        )

                        Text(
                            "Рабочих дней: ${
                                shiftDaysCount(activeShift.id)
                            }"
                        )

                        Text(
                            "Заработано: ${
                                money(shiftIncome(activeShift.id))
                            }",
                            color = Color(0xFF43D17D),
                            style = MaterialTheme.typography.titleLarge
                        )

                        CompactShiftPlan(activeShift, shiftDaysCount(activeShift.id), enabled = !busy)

                        Button(
                            onClick = {
                                operationError = null
                                closeFromDateEditor = false
                                closingShift = activeShift.copy(endDate = today(), isActive = false)
                            },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Завершить вахту")
                        }
                    }
                }
            }

            HorizontalDivider()

            Text(
                text = "История вахт",
                style = MaterialTheme.typography.titleLarge
            )

            if (shifts.isEmpty()) {
                Text("Вахт пока нет")
            }
            var archiveExpanded by rememberSaveable { mutableStateOf(false) }
            val visibleShifts = shifts.filter { it.isActive || it.id == latestClosedId }
                .sortedByDescending { it.isActive }
            val archivedShifts = shifts.filterNot { it.isActive || it.id == latestClosedId }
                .sortedWith(compareByDescending<ShiftEntity> { parseStoredDate(it.endDate ?: it.startDate) }.thenByDescending { it.id })
            val cardContent: @Composable (ShiftEntity) -> Unit = { shift ->
              key(shift.id) {
                Card(
                    modifier = Modifier.fillMaxWidth().seasonalCard()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement =
                            Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (shift.isActive) {
                                "Вахта №${shiftNumber(shift.id)} — активна"
                            } else {
                                "Вахта №${shiftNumber(shift.id)} — завершена"
                            },
                            color = if (shift.isActive) {
                                Color(0xFF43D17D)
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            style = MaterialTheme.typography.titleMedium
                        )

                        Text(
                            "Начало: ${shiftReportingStart(shift, workDays)}"
                        )

                        Text(
                            "Окончание: ${shift.endDate ?: "—"}"
                        )

                        HorizontalDivider()

                        Text(
                            "Рабочих дней: ${
                                shiftDaysCount(shift.id)
                            }"
                        )

                        Text(
                            "Заработано: ${
                                money(shiftIncome(shift.id))
                            }",
                            color = Color(0xFF43D17D),
                            style = MaterialTheme.typography.titleLarge
                        )

                        val shiftOperations = operations.filter { it.shiftId == shift.id }
                        val advances = financeTotal(shiftOperations, ADVANCE)
                        val fines = financeTotal(shiftOperations, FINE)
                        val deductions = deductionTotal(shiftOperations)
                        Text("Авансы: ${money(advances)} · Штрафы: ${money(fines)}")
                        if (deductions > 0) Text("Доп. вычеты: ${money(deductions)}")
                        Text("Остаток к получению: ${money(shiftIncome(shift.id) - advances - fines - deductions)}")

                        Button(
                            onClick = {
                                selectedShift = shift
                            },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF8A24),
                                contentColor = Color(0xFF111315)
                            )
                        ) {
                            Text("Подробная статистика")
                        }

                        OutlinedButton(
                            onClick = {
                                editingShift = shift
                                startDate = shift.startDate
                                endDate = shift.endDate ?: ""
                                errorMessage = null
                            },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Изменить даты")
                        }

                        if (shift.isActive) {
                            key(shift.id) {
                                ShiftPlanEditButton(shift, enabled = !busy)
                            }
                        }
                        key(shift.id) {
                            ShiftPauseControls(shift, enabled = !busy)
                        }

                        if (!shift.isActive) {
                            if (shift.id == latestClosedId) {
                                ReopenShiftButton(shift, shifts, !busy) {
                                    operationError = null
                                    reopeningShift = shift
                                }
                            }
                            SettlementRequestButton(
                                shift = shift,
                                days = workDays,
                                pauses = pauses,
                                advances = advances,
                                enabled = !busy
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                deletingShift = shift
                                operationError = null
                            },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = Color(0xFFFF5C5C)
                            )
                        ) {
                            Text("Удалить вахту")
                        }
                    }
                }
            }

              }
            visibleShifts.forEach { cardContent(it) }
            if (archivedShifts.isNotEmpty()) {
                OutlinedButton(onClick = { archiveExpanded = !archiveExpanded }, modifier = Modifier.fillMaxWidth()) {
                    Text("Архив вахт · ${archivedShifts.size}  ${if (archiveExpanded) "▴" else "▾"}")
                }
                AnimatedVisibility(visible = archiveExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        archivedShifts.forEach { cardContent(it) }
                    }
                }
            }
            val unassignedDays = workDays.filter {
                it.shiftId == null && !it.isSideJob
            }

            SideJobSeriesPanel(workDays)

            if (unassignedDays.isNotEmpty()) {
                HorizontalDivider()

                Text(
                    "Рабочие дни без вахты",
                    style = MaterialTheme.typography.titleMedium
                )

                Text(
                    "Количество: ${unassignedDays.size}"
                )

                Text(
                    "Заработано: ${
                        money(
                            unassignedDays.sumOf {
                                it.calculateIncome()
                            }
                        )
                    }",
                    color = Color(0xFFFF9800),
                    style = MaterialTheme.typography.titleLarge
                )

                Text(
                    "Эти дни можно привязать к вахте в истории рабочих дней.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
    ScreenSlot(detailOpen) {
        preparedDetail?.let { detail -> key(detail.id) {
            ShiftDetailsScreen(shift = detail, shiftNumber = shiftNumbers.getValue(detail.id),
                onBack = { selectedShift = null },
                onReopen = if (!detail.isActive && detail.id == latestClosedId) {
                    { operationError = null; reopeningShift = detail }
                } else null)
        } }
    }
    }
    
    closingShift?.let { shift ->
        AlertDialog(
            onDismissRequest = { if (!busy) closingShift = null },
            title = { Text("Завершить вахту?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Дата окончания: ${shift.endDate}")
                    Text("Отработано смен: ${shiftDaysCount(shift.id)}")
                    Text("Заработано: ${money(shiftIncome(shift.id))}", color = Color(0xFF43D17D))
                    Text("Вахта будет перенесена в историю. Все записи сохранятся.")
                    if (pauses.any { it.shiftId == shift.id && it.resumeDate == null }) {
                        Text("Открытая пауза завершится вместе с вахтой.")
                    }
                    operationError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    busy = true
                    operationError = null
                    scope.launch {
                        try {
                            dao.closeShift(shift.id, requireNotNull(shift.endDate),
                                if (closeFromDateEditor) shift.startDate else null)
                            closingShift = null
                            editingShift = null
                            runCatching { AutoBackup.afterShift(context) }
                        } catch (e: CancellationException) { throw e }
                        catch (e: Exception) { operationError = e.message ?: "Не удалось завершить вахту" }
                        finally { busy = false }
                    }
                }) { Text("Завершить") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { closingShift = null }) { Text("Отмена") } }
        )
    }
    reopeningShift?.let { shift ->
        AlertDialog(
            onDismissRequest = { if (!busy) reopeningShift = null },
            title = { Text("Продолжить вахту №${shiftNumber(shift.id)}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Дата окончания будет удалена. Вахта снова станет активной. Рабочие дни, тарифы, авансы, штрафы и план смен сохранятся.")
                    operationError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    busy = true
                    operationError = null
                    scope.launch {
                        try {
                            dao.reopenShift(shift.id)
                            reopeningShift = null
                            selectedShift = null
                        } catch (e: CancellationException) { throw e }
                        catch (e: Exception) { operationError = e.message ?: "Не удалось продолжить вахту" }
                        finally { busy = false }
                    }
                }) { Text("Продолжить", color = Color(0xFF43D17D)) }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { reopeningShift = null }) { Text("Отмена") } }
        )
    }

    if (creatingShift) {
        ShiftPlanDialog(title = "Начать вахту", initial = null, onDismiss = { creatingShift = false },
            onSave = { plan ->
                dao.insertShift(ShiftEntity(startDate = today(), plannedWorkDays = plan))
            })
    }

    if (deletingShift != null) {
        val shift = deletingShift!!

        AlertDialog(
            onDismissRequest = {
                if (!busy) {
                    deletingShift = null
                }
            },
            title = {
                Text(
                    "Удалить вахту №${shiftNumber(shift.id)}?"
                )
            },
            text = {
                Column(
                    verticalArrangement =
                        Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Вы действительно хотите удалить эту вахту?"
                    )

                    Text(
                        "Рабочих дней: ${
                            shiftDaysCount(shift.id)
                        }"
                    )

                    Text(
                        "Заработано: ${
                            money(shiftIncome(shift.id))
                        }",
                        color = Color(0xFF43D17D)
                    )

                    Text(
                        "Все рабочие дни и финансовые операции сохранятся без привязки. Заработок и тарифы не изменятся."
                    )

                    if (shift.isActive) {
                        Text(
                            "Внимание: это активная вахта. После удаления новые рабочие дни будут сохраняться без привязки, пока вы не начнёте новую вахту.",
                            color = Color(0xFFFF9800)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        if (!busy) {
                            busy = true
                            operationError = null

                            scope.launch {
                                try {
                                    dao.deleteShiftSafely(
                                        shift.id
                                    )

                                    deletingShift = null
                                } catch (e: Exception) {
                                    operationError =
                                        "Не удалось удалить вахту."
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    }
                ) {
                    Text(
                        "Удалить",
                        color = Color(0xFFFF5C5C)
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        deletingShift = null
                    }
                ) {
                    Text("Отмена")
                }
            }
        )
    }

    if (editingShift != null && closingShift == null) {
        AlertDialog(
            onDismissRequest = {
                if (!busy) {
                    editingShift = null
                }
            },
            title = {
                Text("Редактирование вахты")
            },
            text = {
                Column(
                    verticalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = {
                            startDate = it
                            errorMessage = null
                        },
                        label = {
                            Text("Дата начала (дд.ММ.гггг)")
                        },
                        singleLine = true,
                        enabled = !busy
                    )

                    OutlinedTextField(
                        value = endDate,
                        onValueChange = {
                            endDate = it
                            errorMessage = null
                        },
                        label = {
                            Text("Дата окончания (необязательно)")
                        },
                        singleLine = true,
                        enabled = !busy
                    )

                    if (!busy) {
                        Text("Финансовые операции (сохраняются отдельно)", style = MaterialTheme.typography.labelMedium)
                        MoneyOperationsPanel(shiftId = editingShift!!.id, quickActions = true)
                    }
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage!!,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        val shift = editingShift
                            ?: return@TextButton

                        val start = runCatching {
                            LocalDate.parse(
                                startDate,
                                formatter
                            )
                        }.getOrNull()

                        val end = if (endDate.isBlank()) {
                            null
                        } else {
                            runCatching {
                                LocalDate.parse(
                                    endDate,
                                    formatter
                                )
                            }.getOrNull()
                        }

                        when {
                            start == null -> {
                                errorMessage =
                                    "Неверная дата начала"
                            }

                            endDate.isNotBlank() &&
                                end == null -> {
                                errorMessage =
                                    "Неверная дата окончания"
                            }

                            end != null &&
                                end.isBefore(start) -> {
                                errorMessage =
                                    "Окончание раньше начала"
                            }

                            shift.isActive &&
                                endDate.isBlank() &&
                                shifts.any {
                                    it.id != shift.id &&
                                    it.isActive
                                } -> {
                                errorMessage =
                                    "Уже существует другая активная вахта"
                            }

                            shift.isActive && end != null -> {
                                errorMessage = null
                                operationError = null
                                closeFromDateEditor = true
                                closingShift = shift.copy(startDate = startDate, endDate = endDate, isActive = false)
                            }

                            else -> {
                                busy = true
                                errorMessage = null

                                scope.launch {
                                    try {
                                        dao.updateShift(
                                            shift.copy(
                                                startDate = startDate,
                                                endDate = if (
                                                    shift.isActive
                                                ) {
                                                    endDate.ifBlank {
                                                        null
                                                    }
                                                } else {
                                                    endDate.ifBlank {
                                                        shift.endDate
                                                    }
                                                },
                                                isActive =
                                                    shift.isActive &&
                                                    endDate.isBlank()
                                            )
                                        )

                                        if (shift.isActive && endDate.isNotBlank()) runCatching { AutoBackup.afterShift(context) }
                                        editingShift = null
                                        operationError = null
                                    } catch (e: Exception) {
                                        errorMessage =
                                            e.message ?: "Не удалось сохранить даты вахты."
                                    } finally {
                                        busy = false
                                    }
                                }
                            }
                        }
                    }
                ) {
                    Text("Сохранить")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        editingShift = null
                    }
                ) {
                    Text("Отмена")
                }
            }
        )
    }
}


@Composable
internal fun ReopenShiftButton(shift: ShiftEntity, shifts: List<ShiftEntity>, enabled: Boolean, onClick: () -> Unit) {
    val reason = shiftReopenError(shift, shifts)
    // Submitted shifts are deliberately not offered a destructive undo.
    if (reason == null) {
        OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF43D17D))) {
            Text("Продолжить вахту")
        }
    }
}
