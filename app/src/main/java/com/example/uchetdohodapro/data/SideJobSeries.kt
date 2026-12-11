package com.example.uchetdohodapro.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

internal data class SideJobSeries(val days: List<WorkDayEntity>, val closed: Boolean) {
    val start: LocalDate get() = requireNotNull(parseStoredDate(days.first().date))
    val end: LocalDate get() = requireNotNull(parseStoredDate(days.last().date))
    val fixed: Boolean get() = days.first().sideJobSeriesId != null
    val count: Int get() = uniqueWorkDayCount(days)
    val income: Double get() = days.sumOf { it.calculateIncome() }
    val ids: List<Long> get() = days.map { it.id }
}

/** A gap of exactly five calendar days starts a new series. Explicitly closed series never absorb new days. */
internal fun sideJobSeries(days: List<WorkDayEntity>, today: LocalDate): List<SideJobSeries> {
    val sorted = days.filter { it.isSideJob && it.shiftId == null && parseStoredDate(it.date) != null }
        .sortedWith(compareBy<WorkDayEntity> { parseStoredDate(it.date) }.thenBy { it.id })
    val result = mutableListOf<SideJobSeries>()
    val current = mutableListOf<WorkDayEntity>()
    fun flush(forceClosed: Boolean) {
        if (current.isEmpty()) return
        val last = requireNotNull(parseStoredDate(current.last().date))
        result += SideJobSeries(current.toList(), forceClosed || ChronoUnit.DAYS.between(last, today) >= 5)
        current.clear()
    }
    for (day in sorted) {
        if (day.sideJobSeriesId != null) { flush(true); continue }
        if (current.isNotEmpty() && ChronoUnit.DAYS.between(parseStoredDate(current.last().date)!!, parseStoredDate(day.date)!!) >= 5) flush(true)
        current += day
    }
    flush(false)
    result += sorted.filter { it.sideJobSeriesId != null }.groupBy { it.sideJobSeriesId }.values.map { SideJobSeries(it, true) }
    return result.sortedWith(compareBy<SideJobSeries> { it.start }.thenBy { it.days.first().id })
}

/** Operational opening date remains unchanged; reporting starts at the first actual linked work day. */
internal fun firstShiftWorkDate(shiftId: Long, days: List<WorkDayEntity>): LocalDate? =
    days.asSequence().filter { it.shiftId == shiftId && !it.isSideJob }.mapNotNull { parseStoredDate(it.date) }.minOrNull()
