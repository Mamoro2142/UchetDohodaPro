package com.example.uchetdohodapro

import com.example.uchetdohodapro.data.*
import org.junit.Assert.*
import org.junit.Test

class SettlementRequestTest {
    private val closed = ShiftEntity(1, "08.11.2026", "20.11.2026", false)
    @Test fun selectsByEndDateNotIdAndIgnoresActive() {
        val older = closed.copy(id = 8, endDate = "2026-11-10")
        val active = ShiftEntity(9, "21.11.2026")
        assertEquals(closed, latestClosedShift(listOf(active, older, closed)))
        assertNull(latestClosedShift(listOf(active)))
        assertEquals(9L, latestClosedShift(listOf(closed, active.copy(isActive = false, endDate = "2026-11-24")))?.id)
        assertEquals(8L, latestClosedShift(listOf(closed, older.copy(endDate = "2026-11-20")))?.id)
        assertEquals(older, latestClosedShift(listOf(active, older)))
    }
    @Test fun textUsesOnlySelectedShiftAndExcludesPauseFromRest() {
        val days = listOf(8, 9, 18, 20).map { WorkDayEntity(date = "2026-11-${it.toString().padStart(2, '0')}", shiftId = 1) } + WorkDayEntity(date = "2026-11-19", shiftId = 9)
        val pauses = listOf(ShiftPauseEntity(1, 1, "2026-11-10", "2026-11-18"), ShiftPauseEntity(2, 9, "2026-11-19"))
        val text = settlementRequestText(closed, days, pauses, 1234.5)
        assertTrue(text.contains("Отработано: 4\nКоличество выходных: 1\nДни выходные: 19.11.2026\n"))
        assertTrue(text.contains("Пауза вахты: 10.11.2026 — 17.11.2026\n"))
        assertTrue(text.contains("Авансы: 1\u00A0234,50 ₽"))
        assertTrue(text.contains("Конец вахты: 20.11.2026"))
        val empty = settlementRequestText(closed, emptyList(), emptyList(), 0.0)
        assertTrue(empty.contains("Отработано: 0\nКоличество выходных: 0\nДни выходные: нету"))
        assertFalse(empty.contains("Пауза вахты:"))
    }
    @Test fun profileAndShortFormatKeepUniqueDatesAndAdvancePrecision() {
        val days = listOf("2026-11-08", "08.11.2026", "2026-11-11").map { WorkDayEntity(date = it, shiftId = 1) }
        val profile = SettlementProfile("Иванов Иван Иванович", "001234567890", "+7 900 000 00 00", false)
        val text = settlementRequestText(closed, days, emptyList(), 10000.0, profile)
        assertTrue(text.contains("ФИО: Иванов Иван Иванович\n"))
        assertTrue(text.contains("Отработано: 2\nКоличество выходных: 2\n"))
        assertFalse(text.contains("Дни выходные:"))
        assertTrue(text.contains("Авансы: 10\u00A0000 ₽\n"))
        assertTrue(text.endsWith("ИНН: 001234567890\nНомер: +7 900 000 00 00"))
        val detailed = settlementRequestText(closed, days, emptyList(), 10.01, profile.copy(includeRestDates = true))
        assertTrue(detailed.contains("Дни выходные: 09.11.2026, 10.11.2026\n"))
        assertTrue(detailed.contains("Авансы: 10,01 ₽"))
    }
    @Test fun sideJobDoesNotCountAsShiftWork() {
        val days = listOf(
            WorkDayEntity(date = "2026-11-08", shiftId = 1),
            WorkDayEntity(date = "2026-11-09", isSideJob = true),
            WorkDayEntity(date = "2026-11-10", shiftId = 1)
        )
        val text = settlementRequestText(closed, days, emptyList(), 0.0)
        assertTrue(text.contains("Отработано: 2\n"))
        assertTrue(text.contains("Количество выходных: 1\n"))
        assertTrue(text.contains("Дни выходные: 09.11.2026\n"))
    }
}
