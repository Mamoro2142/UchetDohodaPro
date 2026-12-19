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
}
