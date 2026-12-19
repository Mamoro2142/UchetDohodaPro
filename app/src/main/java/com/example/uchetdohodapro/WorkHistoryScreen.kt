
package com.example.uchetdohodapro

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.uchetdohodapro.data.ShiftEntity
import com.example.uchetdohodapro.data.uniqueWorkDayCount
import com.example.uchetdohodapro.data.parseNonNegativeNumber
import com.example.uchetdohodapro.data.editableNumber
import com.example.uchetdohodapro.data.WorkDatabase
import com.example.uchetdohodapro.data.WorkDayEntity
import com.example.uchetdohodapro.data.groups
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

private val HistoryBackground = Color(0xFF111315)
private val HistoryPanel = Color(0xFF1C2023)
private val HistoryPanelLight = Color(0xFF272C30)
private val HistoryOrange = Color(0xFFFF8A24)
private val HistoryGreen = Color(0xFF43D17D)
private val HistoryRed = Color(0xFFFF5C5C)
private val HistoryText = Color(0xFFF4F5F6)
private val HistoryMuted = Color(0xFF9DA5AB)

@Composable
fun WorkHistoryScreen() {
    val context = LocalContext.current
    val dao = remember(context) {
        WorkDatabase.getInstance(context).workDao()
    }
    val scope = rememberCoroutineScope()

    val data = LocalIncomeSnapshot.current
    val days = data.days
    val shifts = data.shifts
    var dayFilter by remember { mutableStateOf(0) }
    val visibleDays = when (dayFilter) {
        1 -> days.filter { it.shiftId != null }
        2 -> days.filter { it.shiftId == null && !it.isSideJob }
        3 -> days.filter { it.isSideJob }
        else -> days
    }

    // Единая нумерация существующих вахт: 1, 2, 3...
    // ID в базе данных не изменяем.
    val shiftNumbers = remember(shifts) {
        shifts.sortedBy { it.id }
            .mapIndexed { index, shift -> shift.id to (index + 1) }
            .toMap()
    }

    var editingDay by remember {
        mutableStateOf<WorkDayEntity?>(null)
    }

    var deletingDay by remember {
        mutableStateOf<WorkDayEntity?>(null)
    }

    var saving by remember {
        mutableStateOf(false)
    }

    var operationError by remember {
        mutableStateOf("")
    }

    BackHandler(enabled = LocalScreenVisible.current && editingDay != null) {
        if (!saving) {
            editingDay = null
            operationError = ""
        }
    }

    if (editingDay != null) {
        val day = editingDay!!

        WorkDayEditScreen(
            day = day,
            shifts = shifts,
            shiftNumbers = shiftNumbers,
            saving = saving,
            onBack = {
                if (!saving) {
                    editingDay = null
                    operationError = ""
                }
            },
            onSave = { updated ->
                if (!saving) {
                    saving = true
                    scope.launch {
                        try {
                            dao.updateWorkDay(updated)
                            editingDay = null
                            operationError = ""
                        } catch (e: Exception) {
                            operationError =
                                e.message ?: "Не удалось сохранить изменения."
                        } finally {
                            saving = false
                        }
                    }
                }
            },
            onDelete = {
                deletingDay = day
            },
            error = operationError
        )
    } else {
        val total = days.sumOf {
            it.calculateIncome()
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            WinterPageHeader()
            Text(
                "ИСТОРИЯ РАБОЧИХ ДНЕЙ",
                color = HistoryOrange,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth().seasonalCard(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = HistoryPanel
                ),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    Modifier.padding(18.dp)
                ) {
                    Text(
                        "Всего заработано",
                        color = HistoryMuted
                    )

                    Text(
                        formatRubles(total),
                        color = HistoryGreen,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        "Рабочих дней: ${uniqueWorkDayCount(days)}",
                        color = HistoryText
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                "Нажми на рабочий день, чтобы изменить его или выбрать тип дня.",
                color = HistoryMuted,
                fontSize = 12.sp
            )

            Spacer(Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Все", 1 to "Вахта").forEach { (id, label) ->
                    FilterChip(selected = dayFilter == id, onClick = { dayFilter = id }, label = { Text(label) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2 to "Без вахты", 3 to "Подработки").forEach { (id, label) ->
                    FilterChip(selected = dayFilter == id, onClick = { dayFilter = id }, label = { Text(label) })
                }
            }
            if (visibleDays.isEmpty()) {
                Text(
                    "Нет рабочих дней в этой категории.",
                    color = HistoryMuted
                )
            } else {
                LazyColumn(
                    verticalArrangement =
                        Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        visibleDays,
                        key = { it.id }
                    ) { day ->
                        WorkHistoryCard(
                            day = day,
                            shiftNumbers = shiftNumbers,
                            onClick = {
                                operationError = ""
                                editingDay = day
                            }
                        )
                    }
                }
            }
        }
    }

    if (deletingDay != null) {
        val dayToDelete = deletingDay!!

        AlertDialog(
            onDismissRequest = {
                if (!saving) {
                    deletingDay = null
                }
            },
            containerColor = HistoryPanel,
            title = {
                Text(
                    "Удалить рабочий день?",
                    color = HistoryText
                )
            },
            text = {
                Text(
                    "Запись за ${dayToDelete.date} будет удалена без возможности восстановления.",
                    color = HistoryMuted
                )
            },
            confirmButton = {
                Button(
                    enabled = !saving,
                    onClick = {
                        if (!saving) {
                            saving = true
                            scope.launch {
                                try {
                                    dao.deleteWorkDay(
                                        dayToDelete.id
                                    )
                                    deletingDay = null
                                    editingDay = null
                                    operationError = ""
                                } catch (e: Exception) {
                                    deletingDay = null
                                    operationError =
                                        "Не удалось удалить запись."
                                } finally {
                                    saving = false
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HistoryRed,
                        contentColor = Color.Black
                    )
                ) {
                    Text("Удалить")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !saving,
                    onClick = {
                        deletingDay = null
                    }
                ) {
                    Text(
                        "Отмена",
                        color = HistoryText
                    )
                }
            }
        )
    }
}

@Composable
private fun WorkHistoryCard(
    day: WorkDayEntity,
    shiftNumbers: Map<Long, Int>,
    onClick: () -> Unit
) {
    val groups = remember(day) { day.groups() }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .seasonalCard(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = HistoryPanelLight
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            Modifier.padding(16.dp)
        ) {
            Text(
                day.date,
                color = HistoryText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(4.dp))
            Text(
                groups.joinToString(", ") { it.name },
                color = HistoryOrange,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))

            Text(
                formatRubles(day.calculateIncome()),
                color = HistoryGreen,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(8.dp))

            Text(
                if (day.isSideJob) {
                    "Подработка"
                } else if (day.shiftId != null) {
                    shiftNumbers[day.shiftId]?.let { "Вахта №$it" }
                        ?: "Вахта недоступна"
                } else {
                    "Без привязки к вахте"
                },
                color = if (day.isSideJob) {
                    Color(0xFF66B7EF)
                } else if (day.shiftId != null) {
                    HistoryOrange
                } else {
                    HistoryMuted
                },
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(Modifier.height(8.dp))

            if (day.groupsJson != null) {
                GroupedDayBreakdown(day, showGroupHeaders = groups.size > 1)
            } else {
            if (day.picks != null) {
                Text(
                    "Пики: ${day.picks}",
                    color = HistoryText
                )
            }

            if (day.weight != null) {
                Text(
                    "Вес: ${day.weight}",
                    color = HistoryText
                )
            }

            if (day.volume != null) {
                Text(
                    "Объём: ${day.volume}",
                    color = HistoryText
                )
            }

            if (day.boxes != null) {
                Text(
                    "Боксы: ${day.boxes}",
                    color = HistoryText
                )
            }

            if (day.hours != null) {
                Text(
                    "Часы: ${day.hours}",
                    color = HistoryText
                )
            }
            }
        }
    }
}

@Composable
internal fun WorkDayEditScreen(
    day: WorkDayEntity,
    shifts: List<ShiftEntity>,
    shiftNumbers: Map<Long, Int>,
    saving: Boolean,
    onBack: () -> Unit,
    onSave: (WorkDayEntity) -> Unit,
    onDelete: () -> Unit,
    error: String
) {
    val catalog = observeGroupCatalog()
    if (catalog == null) { CircularProgressIndicator(); return }
    if (day.groupsJson != null || catalog.configured) {
        GroupedDayForm(catalog, day, day.date, day.shiftId, shifts, shiftNumbers, saving, onBack, onSave, onDelete, error)
        return
    }
    var date by remember(day.id) {
        mutableStateOf(day.date)
    }

    var picks by remember(day.id) {
        mutableStateOf(day.picks.toInputText())
    }

    var weight by remember(day.id) {
        mutableStateOf(day.weight.toInputText())
    }

    var volume by remember(day.id) {
        mutableStateOf(day.volume.toInputText())
    }

    var boxes by remember(day.id) {
        mutableStateOf(day.boxes.toInputText())
    }

    var hours by remember(day.id) {
        mutableStateOf(day.hours.toInputText())
    }

    var selectedShiftId by remember(day.id) {
        mutableStateOf(day.shiftId)
    }

    var isSideJob by remember(day.id) { mutableStateOf(day.isSideJob) }

    var showShiftPicker by remember {
        mutableStateOf(false)
    }

    var validationError by remember(day.id) {
        mutableStateOf("")
    }

    val previewDay = day.copy(date = date, shiftId = if (isSideJob) null else selectedShiftId, isSideJob = isSideJob,
        picks = parseNonNegativeNumber(picks), weight = parseNonNegativeNumber(weight),
        volume = parseNonNegativeNumber(volume), boxes = parseNonNegativeNumber(boxes), hours = parseNonNegativeNumber(hours))
    val income = previewDay.calculateIncome()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        WinterPageHeader()
        Button(
            onClick = onBack,
            enabled = !saving,
            colors = ButtonDefaults.buttonColors(
                containerColor = HistoryPanelLight,
                contentColor = HistoryText
            )
        ) {
            Text("← Назад")
        }

        DayEditorHeader("РЕДАКТИРОВАНИЕ ДНЯ", isSideJob, !saving, false) {
            isSideJob = it
            validationError = ""
        }

        OutlinedTextField(
            value = date,
            onValueChange = {
                date = it
            },
            label = {
                Text("Дата (ГГГГ-ММ-ДД)")
            },
            singleLine = true,
            enabled = !saving,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Раздел", color = HistoryOrange, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        DayMetricGrid(
            metrics = standardDayMetricInputs(
                listOf(picks, weight, volume, boxes, hours),
                listOf(day.picksRate, day.weightRate, day.volumeRate, day.boxesRate, day.hoursRate)
            ),
            enabled = !saving,
            onValueChange = { index, value ->
                when (index) {
                    0 -> picks = value
                    1 -> weight = value
                    2 -> volume = value
                    3 -> boxes = value
                    4 -> hours = value
                }
            }
        )

        Card(
            modifier = Modifier.fillMaxWidth().seasonalCard(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = HistoryPanel
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                Modifier.padding(16.dp)
            ) {
                Text(
                    "ПРИВЯЗКА К ВАХТЕ",
                    color = HistoryMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    if (isSideJob) {
                        "Подработка"
                    } else if (selectedShiftId != null) {
                        shiftNumbers[selectedShiftId]?.let { "Вахта №$it" }
                            ?: "Вахта недоступна"
                    } else {
                        "Без привязки"
                    },
                    color = if (isSideJob) SideJobBlue else HistoryOrange,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(12.dp))

                if (!isSideJob) OutlinedButton(
                    onClick = {
                        showShiftPicker = true
                    },
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Изменить привязку к вахте")
                }
            }
        }

        
        Card(
            modifier = Modifier.fillMaxWidth().seasonalCard(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = HistoryPanel
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                Modifier.padding(16.dp)
            ) {
                Text(
                    "Заработок за день",
                    color = HistoryMuted
                )

                Text(
                    if (income.isFinite()) formatRubles(income) else "Проверьте показатели",
                    color = HistoryGreen,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                DayMotivation(previewDay, listOf(picks, weight, volume, boxes, hours).all { it.isBlank() || parseNonNegativeNumber(it) != null })
            }
        }

        Text(
            "Расчёт использует тарифы, сохранённые для этого дня.",
            color = HistoryMuted,
            fontSize = 12.sp
        )

        if (validationError.isNotBlank()) {
            Text(
                validationError,
                color = HistoryRed
            )
        }

        if (error.isNotBlank()) {
            Text(
                error,
                color = HistoryRed
            )
        }

        Button(
            onClick = {
                val parser = SimpleDateFormat(
                    "yyyy-MM-dd",
                    Locale.getDefault()
                ).apply {
                    isLenient = false
                }

                val parsedDate = runCatching {
                    parser.parse(date)?.let {
                        SimpleDateFormat(
                            "yyyy-MM-dd",
                            Locale.getDefault()
                        ).format(it)
                    }
                }.getOrNull()

                val inputs = listOf(
                    picks,
                    weight,
                    volume,
                    boxes,
                    hours
                )

                val invalid = inputs.any { value ->
                    val number = parseNonNegativeNumber(value)

                    value.isNotBlank() &&
                        (
                            number == null ||
                            !number.isFinite() ||
                            number < 0.0
                        )
                }

                when {
                    parsedDate == null ||
                        parsedDate != date -> {
                        validationError =
                            "Укажи правильную дату в формате ГГГГ-ММ-ДД."
                    }

                    invalid || !income.isFinite() -> {
                        validationError =
                            "Показатели должны быть числами не меньше нуля."
                    }

                    !isSideJob && selectedShiftId != null &&
                        shifts.none {
                            it.id == selectedShiftId
                        } -> {
                        validationError =
                            "Выбранная вахта больше не существует."
                    }

                    else -> {
                        validationError = ""

                        onSave(
                            day.copy(
                                date = date,
                                picks = picks.toOptionalNumber(),
                                weight = weight.toOptionalNumber(),
                                volume = volume.toOptionalNumber(),
                                boxes = boxes.toOptionalNumber(),
                                hours = hours.toOptionalNumber(),
                                shiftId = if (isSideJob) null else selectedShiftId,
                                isSideJob = isSideJob
                            )
                        )
                    }
                }
            },
            enabled = !saving,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = HistoryOrange,
                contentColor = Color.Black
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                if (saving) {
                    "СОХРАНЯЕМ..."
                } else {
                    "СОХРАНИТЬ ИЗМЕНЕНИЯ"
                },
                fontWeight = FontWeight.Bold
            )
        }

        OutlinedButton(
            onClick = onDelete,
            enabled = !saving,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = HistoryRed
            )
        ) {
            Text("Удалить рабочий день")
        }
    }

    if (showShiftPicker) {
        AlertDialog(
            onDismissRequest = {
                showShiftPicker = false
            },
            containerColor = HistoryPanel,
            title = {
                Text(
                    "Выбрать вахту",
                    color = HistoryText
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 350.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement =
                        Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            selectedShiftId = null
                            isSideJob = false
                            showShiftPicker = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Без привязки к вахте")
                    }

                    shifts.sortedBy { it.id }.forEach { shift ->
                        OutlinedButton(
                            onClick = {
                                selectedShiftId = shift.id
                                isSideJob = false
                                showShiftPicker = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Вахта №${shiftNumbers[shift.id] ?: "—"}" +
                                    if (shift.isActive) {
                                        " (активна)"
                                    } else {
                                        " (завершена)"
                                    }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showShiftPicker = false
                    }
                ) {
                    Text("Закрыть")
                }
            }
        )
    }
}

private fun Double?.toInputText(): String = editableNumber(this)

private fun String.toOptionalNumber(): Double? = parseNonNegativeNumber(this)
