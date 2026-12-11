package com.example.uchetdohodapro

import com.example.uchetdohodapro.data.ShiftEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyOperationShiftOrderTest {
    @Test fun activeFirstThenActualEndDateNotId() {
        val old = ShiftEntity(99, "01.10.2026", "20.10.2026", false)
        val recent = ShiftEntity(2, "01.11.2026", "2026-11-30", false)
        val active = ShiftEntity(1, "01.12.2026")
        assertEquals(listOf(active, recent, old), moneyOperationShiftOrder(listOf(old, active, recent)))
        assertEquals(listOf(recent, old), moneyOperationShiftOrder(listOf(old, recent)))
        assertEquals(emptyList<ShiftEntity>(), moneyOperationShiftOrder(emptyList()))
    }
}
