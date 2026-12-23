package com.example.uchetdohodapro

import com.example.uchetdohodapro.data.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal data class SettlementProfile(
    val fullName: String = "",
    val inn: String = "",
    val number: String = "",
    val includeRestDates: Boolean = true
)

/** Select by actual ending date, not list position or creation ID. */
internal fun latestClosedShift(shifts: List<ShiftEntity>): ShiftEntity? = shifts
    .filter { !it.isActive && it.endDate?.let(::parseStoredDate) != null }
    .maxWithOrNull(compareBy<ShiftEntity> { it.endDate?.let(::parseStoredDate) }.thenBy { it.id })

internal fun settlementRequestText(
    shift: ShiftEntity, days: List<WorkDayEntity>, pauses: List<ShiftPauseEntity>, advances: Double,
    profile: SettlementProfile = SettlementProfile(), today: LocalDate = LocalDate.now(),
    operations: List<MoneyOperationEntity> = emptyList()
): String {
    val fmt = DateTimeFormatter.ofPattern("dd.MM.uuuu")
    val periods = pauses.filter { it.shiftId == shift.id }.sortedBy { it.startDate }
    val calendar = ShiftCalendarModel(shift, days, pauses, today)
    val work = calendar.workDates()
    val weekends = calendar.restDates()
    val pauseLabels = periods.mapNotNull { p ->
        val first = work.firstOrNull() ?: return@mapNotNull null
        val from = maxOf(first, LocalDate.parse(p.startDate))
        val until = p.resumeDate?.let(LocalDate::parse)
        if (until != null && until <= from) null else from.format(fmt) + " — " +
            (until?.minusDays(1)?.format(fmt) ?: "по настоящее время")
    }
    fun field(label: String, value: String): String = if (value.isBlank()) "$label:" else "$label: ${value.trim()}"
    fun date(value: String): String = parseStoredDate(value)?.format(fmt) ?: value
    val advanceText = formatRubles(advances).replace(",00 ₽", " ₽")
    return buildString {
        appendLine("Прошу поставить на расчёт 💰")
        appendLine(field("ФИО", profile.fullName))
        appendLine("Начало вахты: ${work.firstOrNull()?.format(fmt) ?: "нет отработанных смен"}")
        appendLine("Конец вахты: ${date(shift.endDate.orEmpty())}")
        appendLine("Отработано: ${work.size}")
        appendLine("Количество выходных: ${weekends.size}")
        if (profile.includeRestDates) appendLine("Дни выходные: ${weekends.joinToString { it.format(fmt) }.ifEmpty { "нету" }}")
        if (pauseLabels.isNotEmpty()) appendLine("Пауза вахты: ${pauseLabels.joinToString()}")
        appendLine("Авансы: $advanceText")
        val deductionLines = settlementDeductionLines(shift.id, operations)
        if (deductionLines.isNotEmpty()) {
            appendLine("Доп. вычеты:")
            deductionLines.forEach { appendLine(it) }
        }
        appendLine(field("ИНН", profile.inn))
        append(field("Номер", profile.number))
    }
}

internal fun shiftReportingStart(shift: ShiftEntity, days: List<WorkDayEntity>): String =
    firstShiftWorkDate(shift.id, days)?.format(DateTimeFormatter.ofPattern("dd.MM.uuuu")) ?: "Ожидается первая смена"

internal fun sideJobSettlementText(series: SideJobSeries, profile: SettlementProfile): String {
    val fmt = DateTimeFormatter.ofPattern("dd.MM.uuuu")
    fun field(label: String, value: String) = if (value.isBlank()) "$label:" else "$label: ${value.trim()}"
    return buildString {
        appendLine("Прошу поставить на расчёт за подработки 💰")
        appendLine(field("ФИО", profile.fullName))
        appendLine("Начало подработок: ${series.start.format(fmt)}")
        appendLine("Конец подработок: ${series.end.format(fmt)}")
        appendLine("Отработано: ${series.count}")
        appendLine("Дни подработок: ${series.days.mapNotNull { parseStoredDate(it.date) }.distinct().joinToString { it.format(fmt) }}")
        appendLine(field("ИНН", profile.inn))
        append(field("Номер", profile.number))
    }
}
