package com.example.uchetdohodapro

import com.example.uchetdohodapro.data.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class SettlementProgressTest {
    private fun d(s: String) = LocalDate.parse(s)
    private val shift = ShiftEntity(1, "2026-11-12", "2026-12-11", false)

    @Test fun excludesWeekendAndStartDate() {
        assertEquals(0L, settlementBusinessDays(d("2026-12-11"), d("2026-12-13")))
        assertEquals(1L, settlementBusinessDays(d("2026-12-11"), d("2026-12-14")))
        assertEquals(5L, settlementBusinessDays(d("2026-12-11"), d("2026-12-18")))
        assertEquals(0L, settlementBusinessDays(d("2026-12-14"), d("2026-12-14")))
    }

    @Test fun stagesFreezeAndRepeatedActionsDoNotResetDates() {
        val submitted = advanceSettlement(shift, SettlementEvent.SUBMIT, d("2026-12-15"))
        assertEquals(submitted, advanceSettlement(submitted, SettlementEvent.SUBMIT, d("2026-12-16")))
        val act = advanceSettlement(submitted, SettlementEvent.ACT, d("2026-12-18"))
        assertEquals(act, advanceSettlement(act, SettlementEvent.ACT, d("2026-12-21")))
        val paid = advanceSettlement(act, SettlementEvent.PAID, d("2026-12-25"))
        assertEquals(paid, advanceSettlement(paid, SettlementEvent.PAID, d("2026-12-28")))
        assertEquals(3L, settlementBusinessDays(d(paid.settlementSubmittedDate!!), d(paid.settlementActDate!!)))
        assertEquals(5L, settlementBusinessDays(d(paid.settlementActDate!!), d(paid.settlementPaidDate!!)))
        assertEquals(8L, settlementBusinessDays(d(paid.settlementSubmittedDate!!), d(paid.settlementPaidDate!!)))
    }

    @Test fun rejectsInvalidTransitions() {
        assertTrue(runCatching { advanceSettlement(shift, SettlementEvent.ACT, d("2026-12-15")) }.isFailure)
        assertTrue(runCatching { advanceSettlement(shift, SettlementEvent.PAID, d("2026-12-15")) }.isFailure)
        assertTrue(runCatching { advanceSettlement(shift, SettlementEvent.SUBMIT, d("2026-12-10")) }.isFailure)
        assertTrue(runCatching { advanceSettlement(shift.copy(isActive = true, endDate = null), SettlementEvent.SUBMIT, d("2026-12-15")) }.isFailure)
        val submitted = advanceSettlement(shift, SettlementEvent.SUBMIT, d("2026-12-15"))
        assertTrue(runCatching { advanceSettlement(submitted, SettlementEvent.ACT, d("2026-12-14")) }.isFailure)
    }
    @Test fun recordsActualDatesAndRecalculatesAfterCorrection() {
        val today = d("2026-12-29")
        val submitted = advanceSettlement(shift, SettlementEvent.SUBMIT, d("2026-12-15"))
        val act = setSettlementReceiptDate(submitted, SettlementEvent.ACT, d("2026-12-18"), today)
        assertEquals("2026-12-18", act.settlementActDate)
        val paid = setSettlementReceiptDate(act, SettlementEvent.PAID, d("2026-12-25"), today)
        assertEquals("2026-12-25", paid.settlementPaidDate)
        val correctedAct = setSettlementReceiptDate(paid, SettlementEvent.ACT, d("2026-12-17"), today, true)
        assertEquals("2026-12-15", correctedAct.settlementSubmittedDate)
        assertEquals("2026-12-25", correctedAct.settlementPaidDate)
        assertEquals(2L, settlementBusinessDays(d(correctedAct.settlementSubmittedDate!!), d(correctedAct.settlementActDate!!)))
        assertEquals(6L, settlementBusinessDays(d(correctedAct.settlementActDate!!), d(correctedAct.settlementPaidDate!!)))
        val correctedPaid = setSettlementReceiptDate(correctedAct, SettlementEvent.PAID, d("2026-12-24"), today, true)
        assertEquals(5L, settlementBusinessDays(d(correctedPaid.settlementActDate!!), d(correctedPaid.settlementPaidDate!!)))
        assertEquals(7L, settlementBusinessDays(d(correctedPaid.settlementSubmittedDate!!), d(correctedPaid.settlementPaidDate!!)))
        assertEquals(correctedPaid, setSettlementReceiptDate(correctedPaid, SettlementEvent.ACT, d("2026-12-18"), today))
    }

    @Test fun rejectsFutureAndOutOfOrderCorrections() {
        val today = d("2026-12-29")
        val submitted = advanceSettlement(shift, SettlementEvent.SUBMIT, d("2026-12-15"))
        val act = setSettlementReceiptDate(submitted, SettlementEvent.ACT, d("2026-12-18"), today)
        val paid = setSettlementReceiptDate(act, SettlementEvent.PAID, d("2026-12-25"), today)
        assertTrue(runCatching { setSettlementReceiptDate(submitted, SettlementEvent.ACT, d("2026-12-14"), today) }.isFailure)
        assertTrue(runCatching { setSettlementReceiptDate(submitted, SettlementEvent.ACT, d("2026-12-30"), today) }.isFailure)
        assertTrue(runCatching { setSettlementReceiptDate(submitted, SettlementEvent.ACT, d("2026-12-18"), today, true) }.isFailure)
        assertTrue(runCatching { setSettlementReceiptDate(paid, SettlementEvent.ACT, d("2026-12-26"), today, true) }.isFailure)
        assertTrue(runCatching { setSettlementReceiptDate(paid, SettlementEvent.ACT, d("2026-12-14"), today, true) }.isFailure)
        assertTrue(runCatching { setSettlementReceiptDate(paid, SettlementEvent.PAID, d("2026-12-17"), today, true) }.isFailure)
        assertTrue(runCatching { setSettlementReceiptDate(paid, SettlementEvent.PAID, d("2026-12-30"), today, true) }.isFailure)
        assertTrue(runCatching { setSettlementReceiptDate(submitted, SettlementEvent.SUBMIT, d("2026-12-16"), today, true) }.isFailure)
        assertTrue(runCatching { setSettlementReceiptDate(submitted, SettlementEvent.PAID, d("2026-12-19"), today) }.isFailure)
        val sameDay = setSettlementReceiptDate(act, SettlementEvent.PAID, d("2026-12-18"), today)
        assertEquals(0L, settlementBusinessDays(d(sameDay.settlementActDate!!), d(sameDay.settlementPaidDate!!)))
    }
    @Test fun backdatedSubmissionStartsCounterAtActualDate() {
        val today = d("2026-12-16")
        val finished = shift.copy(endDate = "2026-12-09")
        val submitted = setSettlementSubmissionDate(finished, d("2026-12-10"), today)
        assertEquals("2026-12-10", submitted.settlementSubmittedDate)
        assertEquals(4L, settlementBusinessDays(d(submitted.settlementSubmittedDate!!), today))
        assertEquals(submitted, setSettlementSubmissionDate(submitted, today, today))
    }

    @Test fun correctSubmissionAfterPaymentWithoutResettingReceipts() {
        val today = d("2026-12-16")
        val finished = shift.copy(endDate = "2026-12-09")
        val submitted = setSettlementSubmissionDate(finished, d("2026-12-11"), today)
        val act = setSettlementReceiptDate(submitted, SettlementEvent.ACT, d("2026-12-14"), today)
        val paid = setSettlementReceiptDate(act, SettlementEvent.PAID, d("2026-12-16"), today)
        val corrected = setSettlementSubmissionDate(paid, d("2026-12-10"), today, true)
        assertEquals(paid.settlementActDate, corrected.settlementActDate)
        assertEquals(paid.settlementPaidDate, corrected.settlementPaidDate)
        assertEquals(2L, settlementBusinessDays(d(corrected.settlementSubmittedDate!!), d(corrected.settlementActDate!!)))
        assertEquals(4L, settlementBusinessDays(d(corrected.settlementSubmittedDate!!), d(corrected.settlementPaidDate!!)))
    }

    @Test fun rejectsSubmissionOutsideChronologicalBounds() {
        val today = d("2026-12-16")
        val finished = shift.copy(endDate = "2026-12-09")
        assertTrue(runCatching { setSettlementSubmissionDate(finished, d("2026-12-08"), today) }.isFailure)
        assertTrue(runCatching { setSettlementSubmissionDate(finished, d("2026-12-17"), today) }.isFailure)
        assertTrue(runCatching { setSettlementSubmissionDate(finished, today, today, true) }.isFailure)
        val submitted = setSettlementSubmissionDate(finished, d("2026-12-10"), today)
        val act = setSettlementReceiptDate(submitted, SettlementEvent.ACT, d("2026-12-14"), today)
        assertTrue(runCatching { setSettlementSubmissionDate(act, d("2026-12-15"), today, true) }.isFailure)
        assertTrue(runCatching { setSettlementReceiptDate(act, SettlementEvent.PAID, d("2026-12-13"), today) }.isFailure)
        val paid = setSettlementReceiptDate(act, SettlementEvent.PAID, d("2026-12-14"), today)
        assertTrue(runCatching { setSettlementReceiptDate(paid, SettlementEvent.PAID, d("2026-12-13"), today, true) }.isFailure)
        assertEquals(0L, settlementBusinessDays(d(paid.settlementActDate!!), d(paid.settlementPaidDate!!)))
    }
    @Test fun calendarAndBusinessModesCountActualDates() {
        val start = d("2026-12-10")
        val end = d("2026-12-16")
        assertEquals(6L, SettlementDayMode.CALENDAR.daysBetween(start, end))
        assertEquals(4L, SettlementDayMode.BUSINESS.daysBetween(start, end))
        val friday = d("2026-12-11")
        val sunday = d("2026-12-13")
        assertEquals(2L, SettlementDayMode.CALENDAR.daysBetween(friday, sunday))
        assertEquals(0L, SettlementDayMode.BUSINESS.daysBetween(friday, sunday))
        for (mode in SettlementDayMode.values()) {
            assertEquals(0L, mode.daysBetween(start, start))
            assertEquals(0L, mode.daysBetween(end, start))
        }
        assertEquals(2L, SettlementDayMode.CALENDAR.daysBetween(d("2028-02-28"), d("2028-03-01")))
    }

    @Test fun bothModesPreservePaidMilestonesAndAddUp() {
        val submission = d("2026-12-11")
        val act = d("2026-12-14")
        val payment = d("2026-12-16")
        val closed = advanceSettlement(advanceSettlement(advanceSettlement(shift, SettlementEvent.SUBMIT, submission), SettlementEvent.ACT, act), SettlementEvent.PAID, payment)
        for (mode in SettlementDayMode.values()) {
            assertEquals(mode.daysBetween(submission, payment), mode.daysBetween(submission, act) + mode.daysBetween(act, payment))
            assertEquals(if (mode == SettlementDayMode.CALENDAR) 5L else 3L, mode.daysBetween(submission, payment))
        }
        assertEquals(submission.toString(), closed.settlementSubmittedDate)
        assertEquals(act.toString(), closed.settlementActDate)
        assertEquals(payment.toString(), closed.settlementPaidDate)
    }

    @Test fun dayModeLabelsUseCorrectRussianInflections() {
        val values = listOf(0L, 1L, 2L, 5L, 11L, 14L, 21L, 22L, 111L)
        val calendar = listOf("0 календарных дней", "1 календарный день", "2 календарных дня", "5 календарных дней", "11 календарных дней", "14 календарных дней", "21 календарный день", "22 календарных дня", "111 календарных дней")
        val business = listOf("0 рабочих дней", "1 рабочий день", "2 рабочих дня", "5 рабочих дней", "11 рабочих дней", "14 рабочих дней", "21 рабочий день", "22 рабочих дня", "111 рабочих дней")
        assertEquals(calendar, values.map(SettlementDayMode.CALENDAR::label))
        assertEquals(business, values.map(SettlementDayMode.BUSINESS::label))
        assertEquals("6 календарных дней", SettlementDayMode.CALENDAR.durationLabel(d("2026-12-10"), d("2026-12-16")))
    }
}
