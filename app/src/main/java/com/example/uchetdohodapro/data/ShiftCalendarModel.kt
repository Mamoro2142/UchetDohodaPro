package com.example.uchetdohodapro.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class ShiftDayStatus { WORK, REST, PAUSE, NONE }

/** Derive calendar and progress from persisted records; do not create synthetic work days. */
class ShiftCalendarModel(
    private val shift: ShiftEntity,
    days: List<WorkDayEntity>,
    pauses: List<ShiftPauseEntity>,
    private val today: LocalDate = LocalDate.now()
) {
    private val byDate = days.filter { it.shiftId == shift.id && !it.isSideJob }
        .mapNotNull { day -> parseStoredDate(day.date)?.let { it to day } }.groupBy({ it.first }, { it.second })
    private val periods = pauses.filter { it.shiftId == shift.id }.sortedBy { it.startDate }
    private val firstWork = byDate.keys.minOrNull()
    private val start = parseStoredDate(shift.startDate)
    private val end = shift.endDate?.let(::parseStoredDate)
    // The active shift includes only elapsed days. A completed shift includes its declared end date.
    private val restThrough = if (shift.isActive) today.minusDays(1)
        else minOf(end ?: byDate.keys.maxOrNull() ?: today.minusDays(1), today)
    val workCount: Int get() = byDate.size
    fun workDates(): List<LocalDate> = byDate.keys.sorted()
    fun records(date: LocalDate): List<WorkDayEntity> = byDate[date].orEmpty()
    fun pause(date: LocalDate): ShiftPauseEntity? = if (firstWork == null || date < firstWork) null else periods.firstOrNull { it.contains(date) && (it.resumeDate != null || date <= today) }
    fun status(date: LocalDate): ShiftDayStatus = when {
        date in byDate -> ShiftDayStatus.WORK
        pause(date) != null -> ShiftDayStatus.PAUSE
        firstWork != null && date > firstWork && date <= restThrough -> ShiftDayStatus.REST
        else -> ShiftDayStatus.NONE
    }
    fun canAdd(date: LocalDate): Boolean = status(date) == ShiftDayStatus.REST &&
        start != null && date >= start && (end == null || date <= end) && date <= today
    fun monthDates(month: YearMonth): List<LocalDate> = (1..month.lengthOfMonth()).map(month::atDay)
    fun income(date: LocalDate): Double = records(date).sumOf { it.calculateIncome() }
    // Only elapsed pause days enter totals, even when a future return date was selected.
    fun elapsedPauseCount(): Long = periods.sumOf { p ->
        val first = firstWork ?: return@sumOf 0L
        val from = maxOf(first, LocalDate.parse(p.startDate))
        val until = minOf(p.resumeDate?.let(LocalDate::parse) ?: today.plusDays(1), today.plusDays(1))
        ChronoUnit.DAYS.between(from, until).coerceAtLeast(0)
    }
    /** Use the same rule for calendar, chronology, and settlement text. No database rows are created. */
    fun restDates(): List<LocalDate> {
        val first = firstWork ?: return emptyList()
        if (first >= restThrough) return emptyList()
        return generateSequence(first.plusDays(1)) { it.plusDays(1) }
            .takeWhile { it <= restThrough }
            .filter { status(it) == ShiftDayStatus.REST }.toList()
    }
    fun restCount(): Long = restDates().size.toLong()
}
