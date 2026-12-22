package com.example.uchetdohodapro.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class SettlementEvent { SUBMIT, ACT, PAID }

/** Counts Mon–Fri in (start, end]; the initial day is zero. */
internal fun settlementBusinessDays(start: LocalDate, end: LocalDate): Long {
    if (end <= start) return 0
    val elapsed = ChronoUnit.DAYS.between(start, end)
    val weeks = elapsed / 7
    return weeks * 5 + (1..(elapsed % 7).toInt()).count { offset ->
        start.plusDays(weeks * 7 + offset).dayOfWeek !in setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    }
}

/** Display-only counting mode. Both exclude the initial date and include the end date. */
internal enum class SettlementDayMode {
    CALENDAR, BUSINESS;

    fun daysBetween(start: LocalDate, end: LocalDate): Long = when (this) {
        CALENDAR -> ChronoUnit.DAYS.between(start, end).coerceAtLeast(0L)
        BUSINESS -> settlementBusinessDays(start, end)
    }

    fun label(days: Long): String {
        val form = when {
            days % 100 in 11L..14L -> 2
            days % 10 == 1L -> 0
            days % 10 in 2L..4L -> 1
            else -> 2
        }
        val unit = when (this) {
            CALENDAR -> listOf("календарный день", "календарных дня", "календарных дней")[form]
            BUSINESS -> listOf("рабочий день", "рабочих дня", "рабочих дней")[form]
        }
        return "$days $unit"
    }

    fun durationLabel(start: LocalDate, end: LocalDate): String = label(daysBetween(start, end))
}

internal fun validateSettlementProgress(shift: ShiftEntity) {
    fun parse(value: String?): LocalDate? = value?.let { LocalDate.parse(it) }
    val submitted = parse(shift.settlementSubmittedDate)
    val act = parse(shift.settlementActDate)
    val paid = parse(shift.settlementPaidDate)
    if (submitted == null) {
        require(act == null && paid == null) { "Сначала подайте на расчёт" }
        return
    }
    val end = shift.endDate?.let(::parseStoredDate)
    require(!shift.isActive && end != null && submitted >= end) { "Дата подачи не может быть раньше окончания вахты" }
    require(act == null || act >= submitted) { "Дата акта раньше подачи" }
    require(paid == null || (act != null && paid >= act)) { "Дата оплаты раньше акта" }
}

/** Keep recorded milestones immutable on repeated actions. */
internal fun advanceSettlement(shift: ShiftEntity, event: SettlementEvent, date: LocalDate): ShiftEntity {
    require(!shift.isActive) { "Сначала завершите вахту" }
    validateSettlementProgress(shift)
    val updated = when (event) {
        SettlementEvent.SUBMIT -> if (shift.settlementSubmittedDate != null) shift else shift.copy(settlementSubmittedDate = date.toString())
        SettlementEvent.ACT -> {
            require(shift.settlementSubmittedDate != null) { "Сначала подайте на расчёт" }
            if (shift.settlementActDate != null) shift else shift.copy(settlementActDate = date.toString())
        }
        SettlementEvent.PAID -> {
            require(shift.settlementActDate != null) { "Сначала подтвердите получение акта" }
            if (shift.settlementPaidDate != null) shift else shift.copy(settlementPaidDate = date.toString())
        }
    }
    validateSettlementProgress(updated)
    return updated
}

/** Record or explicitly correct the actual submission date, preserving later milestones. */
internal fun setSettlementSubmissionDate(
    shift: ShiftEntity, date: LocalDate, today: LocalDate, editExisting: Boolean = false
): ShiftEntity {
    require(!shift.isActive) { "Сначала завершите вахту" }
    require(date <= today) { "Дата подачи не может быть в будущем" }
    validateSettlementProgress(shift)
    if (!editExisting) return advanceSettlement(shift, SettlementEvent.SUBMIT, date)
    require(shift.settlementSubmittedDate != null) { "Сначала подайте на расчёт" }
    val updated = shift.copy(settlementSubmittedDate = date.toString())
    validateSettlementProgress(updated)
    return updated
}

/** Record an actual receipt date, or explicitly correct an existing receipt.
 * Ordinary repeat confirmations remain idempotent; corrections preserve other milestones.
 */
internal fun setSettlementReceiptDate(
    shift: ShiftEntity, event: SettlementEvent, date: LocalDate, today: LocalDate,
    editExisting: Boolean = false
): ShiftEntity {
    require(event == SettlementEvent.ACT || event == SettlementEvent.PAID) { "Можно изменить дату акта или оплаты" }
    require(!shift.isActive) { "Сначала завершите вахту" }
    require(date <= today) { "Дата получения не может быть в будущем" }
    validateSettlementProgress(shift)
    if (!editExisting) return advanceSettlement(shift, event, date)
    val updated = when (event) {
        SettlementEvent.ACT -> {
            require(shift.settlementActDate != null) { "Сначала подтвердите получение акта" }
            shift.copy(settlementActDate = date.toString())
        }
        SettlementEvent.PAID -> {
            require(shift.settlementPaidDate != null) { "Сначала подтвердите получение оплаты" }
            shift.copy(settlementPaidDate = date.toString())
        }
        SettlementEvent.SUBMIT -> error("Дата подачи не изменяется")
    }
    validateSettlementProgress(updated)
    return updated
}
