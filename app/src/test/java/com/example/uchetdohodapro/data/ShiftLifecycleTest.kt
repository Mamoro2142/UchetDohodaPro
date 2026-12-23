package com.example.uchetdohodapro.data

import org.junit.Assert.*
import org.junit.Test

class ShiftLifecycleTest {
    private val last = ShiftEntity(id = 3, startDate = "12.12.2026", endDate = "23.12.2026",
        isActive = false, plannedWorkDays = 15)
    private val earlier = last.copy(id = 2, startDate = "01.12.2026", endDate = "10.12.2026")

    @Test fun reopenPreservesIdentityStartAndPlan() {
        assertEquals(last.copy(endDate = null, isActive = true), reopenedShift(last, listOf(earlier, last)))
    }
    @Test fun alreadyActiveIsRejected() {
        val active = last.copy(isActive = true, endDate = null)
        assertNotNull(shiftReopenError(active, listOf(active)))
    }
    @Test fun secondActiveShiftIsRejected() {
        assertNotNull(shiftReopenError(last, listOf(last, earlier.copy(isActive = true, endDate = null))))
    }
    @Test fun submittedOrReceivedDatesBlockReopening() {
        for (shift in listOf(last.copy(settlementSubmittedDate = "2026-12-23"),
            last.copy(settlementActDate = "2026-12-23"), last.copy(settlementPaidDate = "2026-12-23"))) {
            assertNotNull(shiftReopenError(shift, listOf(shift)))
        }
    }
    @Test fun olderClosedShiftCannotBeReopened() {
        assertNotNull(shiftReopenError(earlier, listOf(earlier, last)))
    }
    @Test fun laterCreatedShiftBlocksReopenEvenIfItsEndDateWasEdited() {
        assertNotNull(shiftReopenError(last, listOf(last, earlier.copy(id = 4))))
    }
    @Test fun malformedOrMissingEndIsRejected() {
        for (date in listOf(null, "invalid")) {
            val shift = last.copy(endDate = date)
            assertNotNull(shiftReopenError(shift, listOf(shift)))
        }
    }
    @Test fun latestOfEqualEndDatesUsesId() {
        val previous = last.copy(id = 2)
        assertNull(shiftReopenError(last, listOf(previous, last)))
        assertNotNull(shiftReopenError(previous, listOf(previous, last)))
    }
    @Test fun repeatedReopenIsRejected() {
        val active = reopenedShift(last, listOf(last))
        assertTrue(runCatching { reopenedShift(active, listOf(active)) }.isFailure)
    }
}
