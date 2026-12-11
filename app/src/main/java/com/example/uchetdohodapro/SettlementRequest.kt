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
    profile: SettlementProfile = SettlementProfile()
): String {
    val fmt = DateTimeFormatter.ofPattern("dd.MM.uuuu")
    val periods = pauses.filter { it.shiftId == shift.id }.sortedBy { it.startDate }
    val work = days.filter { it.shiftId == shift.id }.mapNotNull { parseStoredDate(it.date) }.distinct().sorted()
    val weekends = work.zipWithNext().flatMap { (a, b) ->
        generateSequence(a.plusDays(1)) { it.plusDays(1) }.takeWhile { it < b }
            .filter { d -> periods.none { it.contains(d) } }.toList()
    }
    val pauseLabels = periods.map { p ->
        LocalDate.parse(p.startDate).format(fmt) + " — " +
            (p.resumeDate?.let { LocalDate.parse(it).minusDays(1).format(fmt) } ?: "по настоящее время")
    }
    fun field(label: String, value: String): String = if (value.isBlank()) "$label:" else "$label: ${value.trim()}"
    fun date(value: String): String = parseStoredDate(value)?.format(fmt) ?: value
    val advanceText = formatRubles(advances).replace(",00 ₽", " ₽")
    return buildString {
        appendLine("Прошу поставить на расчёт 💰")
        appendLine(field("ФИО", profile.fullName))
        appendLine("Начало вахты: ${date(shift.startDate)}")
        appendLine("Конец вахты: ${date(shift.endDate.orEmpty())}")
        appendLine("Отработано: ${work.size}")
        appendLine("Количество выходных: ${weekends.size}")
        if (profile.includeRestDates) appendLine("Дни выходные: ${weekends.joinToString { it.format(fmt) }.ifEmpty { "нету" }}")
        if (pauseLabels.isNotEmpty()) appendLine("Пауза вахты: ${pauseLabels.joinToString()}")
        appendLine("Авансы: $advanceText")
        appendLine(field("ИНН", profile.inn))
        append(field("Номер", profile.number))
    }
}
