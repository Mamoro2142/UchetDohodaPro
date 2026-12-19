
package com.example.uchetdohodapro

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.example.uchetdohodapro.data.dayFromInput
import com.example.uchetdohodapro.data.parseNonNegativeNumber
import com.example.uchetdohodapro.data.ShiftEntity
import com.example.uchetdohodapro.data.TariffEntity
import com.example.uchetdohodapro.data.WorkDayEntity
import com.example.uchetdohodapro.data.WorkDatabase
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WorkDayScreen(onBack: () -> Unit = {}, initialDate: String? = null, initialShiftId: Long? = null) {
    val catalog = observeGroupCatalog()
    if (catalog == null) { CircularProgressIndicator(); return }
    if (!catalog.configured) { LegacyWorkDayScreen(onBack, initialDate, initialShiftId); return }
    val context = LocalContext.current
    val dao = remember(context) { WorkDatabase.getInstance(context).workDao() }
    val scope = rememberCoroutineScope()
    val shifts = LocalIncomeSnapshot.current.shifts
    val numbers = remember(shifts) { shifts.sortedBy { it.id }.mapIndexed { i, shift -> shift.id to i + 1 }.toMap() }
    var saving by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    GroupedDayForm(catalog, null, initialDate, initialShiftId, shifts, numbers, saving, onBack, onSave = { day ->
        if (!saving && !saved) { saving = true; error = ""; scope.launch {
            try { dao.insertWorkDay(day); saved = true }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { error = e.message ?: "Не удалось сохранить день" }
            finally { saving = false }
        } }
    }, error = error, saved = saved)
}

@Composable
private fun LegacyWorkDayScreen(onBack: () -> Unit = {}, initialDate: String? = null, initialShiftId: Long? = null) {
    val context = LocalContext.current

    val dao = remember(context) {
        WorkDatabase.getInstance(context).workDao()
    }

    val scope = rememberCoroutineScope()

    var date by remember {
        mutableStateOf(
            initialDate ?: SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.getDefault()
            ).format(Date())
        )
    }

    var picks by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var volume by remember { mutableStateOf("") }
    var boxes by remember { mutableStateOf("") }
    var hours by remember { mutableStateOf("") }

    val preparedCatalog = LocalPreparedGroupCatalog.current
    var tariffs by remember {
        mutableStateOf<TariffEntity?>(preparedCatalog?.tariffs)
    }

    val availableShifts = LocalIncomeSnapshot.current.shifts
    val activeShiftId = availableShifts.firstOrNull { it.isActive }?.id
    var automaticShift by remember { mutableStateOf(initialShiftId == null) }
    var selectedShiftId by remember { mutableStateOf<Long?>(initialShiftId) }
    var isSideJob by remember { mutableStateOf(false) }
    var showShiftPicker by remember { mutableStateOf(false) }

    // Порядковые номера вахт.
    // Внутренние ID базы данных не изменяются.
    val shiftNumbers = remember(availableShifts) {
        availableShifts.sortedBy { it.id }.mapIndexed { index, shift ->
            shift.id to (index + 1)
        }.toMap()
    }

    fun shiftNumber(shiftId: Long?): Int? {
        return shiftId?.let { shiftNumbers[it] }
    }

    var error by remember {
        mutableStateOf("")
    }

    var saved by remember {
        mutableStateOf(false)
    }

    var saving by remember {
        mutableStateOf(false)
    }

    var savedShiftId by remember {
        mutableStateOf<Long?>(null)
    }

    LaunchedEffect(dao) {
        dao.observeTariffs().collect { value ->
            tariffs = value
        }
    }

    val targetShiftId = if (isSideJob) null else if (automaticShift) activeShiftId else selectedShiftId

    val inputValues = listOf(picks, weight, volume, boxes, hours)
    val previewDay = dayFromInput(date, inputValues, tariffs ?: TariffEntity(), targetShiftId).copy(isSideJob = isSideJob)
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
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF272C30),
                contentColor = Color(0xFFF4F5F6)
            )
        ) {
            Text("← Назад")
        }

        DayEditorHeader("НОВЫЙ РАБОЧИЙ ДЕНЬ", isSideJob, !saving && !saved, true) {
            isSideJob = it
            error = ""
        }

        Card(
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF202428)
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().seasonalCard(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    "ПРИВЯЗКА К ВАХТЕ",
                    color = Color(0xFFB8BEC3),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    if (isSideJob) {
                        "Подработка"
                    } else if (targetShiftId != null) {
                        "Вахта №${
                            shiftNumber(targetShiftId) ?: "—"
                        }"
                    } else {
                        "Без привязки к вахте"
                    },
                    color = if (isSideJob) { SideJobBlue } else if (targetShiftId != null) {
                        Color(0xFF43D17D)
                    } else {
                        Color(0xFFFF9800)
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    if (isSideJob) {
                        "Заработок от подработки учитывается отдельно от вахты."
                    } else if (targetShiftId != null) {
                        "Рабочий день будет привязан к этой вахте."
                    } else {
                        "Рабочий день сохранится без привязки к вахте."
                    },
                    color = Color(0xFFB8BEC3),
                    fontSize = 12.sp
                )
            }
        }

        if (!isSideJob) OutlinedButton(enabled = !saving && !saved, onClick = { showShiftPicker = true }) {
            Text("Изменить привязку к вахте")
        }

        OutlinedTextField(
            enabled = !saving,
            value = date,
            onValueChange = {
                date = it
                saved = false
            },
            label = {
                Text("Дата (ГГГГ-ММ-ДД)")
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Раздел", color = Color(0xFFFF8A24), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        val currentRates = tariffs ?: TariffEntity()
        DayMetricGrid(
            metrics = standardDayMetricInputs(
                listOf(picks, weight, volume, boxes, hours),
                listOf(currentRates.picksRate, currentRates.weightRate, currentRates.volumeRate, currentRates.boxesRate, currentRates.hoursRate),
                tariffs != null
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
                saved = false
            }
        )

        Card(
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF202428)
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().seasonalCard(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    "Предварительный заработок",
                    color = Color(0xFFB8BEC3)
                )

                Text(
                    if (income.isFinite()) formatRubles(income) else "Проверьте показатели",
                    color = Color(0xFF4CAF50),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                DayMotivation(previewDay, tariffs != null && inputValues.all { it.isBlank() || parseNonNegativeNumber(it) != null })
            }
        }

        if (tariffs == null) {
            Text(
                "Сначала настрой тарифы в профиле.",
                color = Color(0xFFFF9800)
            )
        }

        if (error.isNotBlank()) {
            Text(
                error,
                color = Color(0xFFFF5252)
            )
        }

        if (saved) {
            Text(
                if (isSideJob) {
                    "Подработка сохранена!"
                } else if (savedShiftId != null) {
                    "Рабочий день сохранён в вахту №${
                        shiftNumber(savedShiftId) ?: "—"
                    }!"
                } else {
                    "Рабочий день сохранён без привязки к вахте!"
                },
                color = Color(0xFF43D17D)
            )
        }

        Button(
            onClick = {
                if (saving || saved) return@Button
                val parser = SimpleDateFormat(
                    "yyyy-MM-dd",
                    Locale.getDefault()
                ).apply {
                    isLenient = false
                }

                val parsedDate = runCatching {
                    parser.parse(date)?.let {
                        parser.format(it)
                    }
                }.getOrNull()

                val values = listOf(
                    picks,
                    weight,
                    volume,
                    boxes,
                    hours
                )

                val invalid = values.any { value ->
                    val number = parseNonNegativeNumber(value)

                    value.isNotBlank() &&
                        (
                            number == null ||
                            !number.isFinite() ||
                            number < 0
                        )
                }

                val currentTariffs = tariffs

                when {
                    parsedDate == null || parsedDate != date -> {
                        error =
                            "Укажи дату в формате ГГГГ-ММ-ДД."
                    }

                    invalid -> {
                        error =
                            "Показатели должны быть числами не меньше нуля."
                    }

                    currentTariffs == null -> {
                        error =
                            "Сначала настрой и сохрани тарифы."
                    }

                    else -> {
                        val draft = dayFromInput(parsedDate, values, currentTariffs)
                        if (!draft.calculateIncome().isFinite()) {
                            error = "Сумма слишком велика. Проверьте показатели и тарифы."
                            return@Button
                        }
                        error = ""
                        saving = true

                        // Сохранение продолжится в Части 3.
                        
        
                        scope.launch {
                            try {
                                // Получаем внутренний ID
                                // активной вахты из базы данных.
                                val shiftId =
                                    if (isSideJob) null else if (automaticShift) dao.getActiveShift()?.id else selectedShiftId

                                dao.insertWorkDay(draft.copy(shiftId = shiftId, isSideJob = isSideJob))

                                savedShiftId = shiftId
                                saved = true

                            } catch (e: Exception) {
                                error =
                                    "Не удалось сохранить рабочий день: ${
                                        e.message ?: "неизвестная ошибка"
                                    }"
                            } finally {
                                saving = false
                            }
                        }
                    }
                }
            },
            enabled = !saving && !saved,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFFF9800),
                contentColor = Color.Black
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                if (saving) {
                    "СОХРАНЕНИЕ..."
                } else if (saved) {
                    "РАБОЧИЙ ДЕНЬ СОХРАНЁН"
                } else {
                    "СОХРАНИТЬ РАБОЧИЙ ДЕНЬ"
                },
                fontWeight = FontWeight.Bold
            )
        }
    }
    if (showShiftPicker) {
        AlertDialog(onDismissRequest = { showShiftPicker = false },
            title = { Text("Выбрать вахту") },
            text = {
                Column(Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState())) {
                    TextButton(onClick = { automaticShift = true; isSideJob = false; saved = false; showShiftPicker = false }) { Text("Активная вахта автоматически") }
                    TextButton(onClick = { automaticShift = false; selectedShiftId = null; isSideJob = false; saved = false; showShiftPicker = false }) { Text("Без привязки к вахте") }
                    availableShifts.sortedBy { it.id }.forEach { shift ->
                        TextButton(onClick = { automaticShift = false; selectedShiftId = shift.id; isSideJob = false; saved = false; showShiftPicker = false }) {
                            Text("Вахта №${shiftNumber(shift.id)}: ${shift.startDate} — ${shift.endDate ?: "идёт"}")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showShiftPicker = false }) { Text("Закрыть") } })
    }
}

