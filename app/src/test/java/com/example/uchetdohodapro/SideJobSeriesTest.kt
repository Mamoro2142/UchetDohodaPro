package com.example.uchetdohodapro

import com.example.uchetdohodapro.data.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class SideJobSeriesTest {
    private fun date(d: Int) = LocalDate.of(2026, 12, d)
    private fun job(d: Int, fixed: Long? = null) = WorkDayEntity(id = d.toLong(), date = date(d).toString(), isSideJob = true, picks = 10.0, picksRate = 5.0, sideJobSeriesId = fixed)
    @Test fun fourDayGapJoinsAndFiveSplits() {
        val result = sideJobSeries(listOf(job(14), job(5), job(1), job(9)), date(14))
        assertEquals(listOf(3, 1), result.map { it.count })
        assertTrue(result.first().closed)
        assertFalse(result.last().closed)
        assertEquals(150.0, result.first().income, 0.0)
    }
    @Test fun expirationAndManualClosure() {
        assertFalse(sideJobSeries(listOf(job(1)), date(5)).single().closed)
        assertTrue(sideJobSeries(listOf(job(1)), date(6)).single().closed)
        val result = sideJobSeries(listOf(job(1, 1), job(4, 1), job(5)), date(5))
        assertEquals(listOf(2, 1), result.map { it.count })
        assertTrue(result.first().fixed)
        assertFalse(result.last().closed)
    }
    @Test fun requestAndReportStartUseActualDays() {
        val series = sideJobSeries(listOf(job(1), job(4), job(6).copy(isSideJob = false)), date(10)).single()
        val text = sideJobSettlementText(series, SettlementProfile("Иванов", "001", "123"))
        assertTrue(text.contains("ФИО: Иванов\n"))
        assertTrue(text.contains("Отработано: 2\nДни подработок: 01.12.2026, 04.12.2026"))
        val shift = ShiftEntity(7, "10.11.2026", "20.11.2026", false)
        val days = listOf(WorkDayEntity(date = "2026-11-13", shiftId = 7), WorkDayEntity(date = "2026-11-15", shiftId = 7), WorkDayEntity(date = "2026-11-11", isSideJob = true))
        val request = settlementRequestText(shift, days, emptyList(), 0.0)
        assertTrue(request.contains("Начало вахты: 13.11.2026\n"))
        assertTrue(request.contains("Отработано: 2\nКоличество выходных: 1\n"))
        assertEquals("13.11.2026", shiftReportingStart(shift, days))
        assertEquals("10.11.2026", shift.startDate)
        assertEquals("Ожидается первая смена", shiftReportingStart(shift, emptyList()))
    }
}
