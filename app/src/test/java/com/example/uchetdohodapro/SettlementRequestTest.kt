package com.example.uchetdohodapro

import com.example.uchetdohodapro.data.*
import org.junit.Assert.*
import org.junit.Test

class SettlementRequestTest {
    private val testToday = java.time.LocalDate.of(2026, 11, 24)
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
        val text = settlementRequestText(closed, days, pauses, 1234.5, today = testToday)
        assertTrue(text.contains("Отработано: 4\nКоличество выходных: 1\nДни выходные: 19.11.2026\n"))
        assertTrue(text.contains("Пауза вахты: 10.11.2026 — 17.11.2026\n"))
        assertTrue(text.contains("Авансы: 1\u00A0234,50 ₽"))
        assertTrue(text.contains("Конец вахты: 20.11.2026"))
        val empty = settlementRequestText(closed, emptyList(), emptyList(), 0.0, today = testToday)
        assertTrue(empty.contains("Отработано: 0\nКоличество выходных: 0\nДни выходные: нету"))
        assertFalse(empty.contains("Пауза вахты:"))
    }
    @Test fun profileAndShortFormatKeepUniqueDatesAndAdvancePrecision() {
        val days = listOf("2026-11-08", "08.11.2026", "2026-11-11").map { WorkDayEntity(date = it, shiftId = 1) }
        val profile = SettlementProfile("Иванов Иван Иванович", "001234567890", "+7 900 000 00 00", false)
        val text = settlementRequestText(closed.copy(endDate = "11.11.2026"), days, emptyList(), 10000.0, profile, today = testToday)
        assertTrue(text.contains("ФИО: Иванов Иван Иванович\n"))
        assertTrue(text.contains("Отработано: 2\nКоличество выходных: 2\n"))
        assertFalse(text.contains("Дни выходные:"))
        assertTrue(text.contains("Авансы: 10\u00A0000 ₽\n"))
        assertTrue(text.endsWith("ИНН: 001234567890\nНомер: +7 900 000 00 00"))
        val detailed = settlementRequestText(closed.copy(endDate = "11.11.2026"), days, emptyList(), 10.01, profile.copy(includeRestDates = true), today = testToday)
        assertTrue(detailed.contains("Дни выходные: 09.11.2026, 10.11.2026\n"))
        assertTrue(detailed.contains("Авансы: 10,01 ₽"))
    }
    @Test fun sideJobDoesNotCountAsShiftWork() {
        val days = listOf(
            WorkDayEntity(date = "2026-11-08", shiftId = 1),
            WorkDayEntity(date = "2026-11-09", isSideJob = true),
            WorkDayEntity(date = "2026-11-10", shiftId = 1)
        )
        val text = settlementRequestText(closed.copy(endDate = "10.11.2026"), days, emptyList(), 0.0, today = testToday)
        assertTrue(text.contains("Отработано: 2\n"))
        assertTrue(text.contains("Количество выходных: 1\n"))
        assertTrue(text.contains("Дни выходные: 09.11.2026\n"))
    }
    @Test fun trailingRestDaysMatchCalendarInSettlement() {
        val opened = ShiftEntity(1, "2026-12-10")
        val days = listOf(WorkDayEntity(date = "2026-12-12", shiftId = 1))
        val today = java.time.LocalDate.of(2026, 12, 15)
        val text = settlementRequestText(opened, days, emptyList(), 0.0, today = today)
        assertTrue(text.contains("Начало вахты: 12.12.2026\n"))
        assertTrue(text.contains("Отработано: 1\nКоличество выходных: 2\nДни выходные: 13.12.2026, 14.12.2026\n"))
        val ended = opened.copy(isActive = false, endDate = "2026-12-14")
        assertTrue(settlementRequestText(ended, days, emptyList(), 0.0, today = today.plusDays(3)).contains("Количество выходных: 2\n"))
    }
    private fun deduction(id: Long, category: DeductionCategory, name: String = "", shiftId: Long? = 1L) =
        MoneyOperationEntity(id, shiftId, "2026-11-18", category.type, 12345, name)

    @Test fun deductionReportListsOnlySelectedShiftAndNeverAmounts() {
        val operations = listOf(
            deduction(1, DeductionCategory.VEST), deduction(2, DeductionCategory.VEST),
            deduction(3, DeductionCategory.SHOES), deduction(4, DeductionCategory.TRANSFER, shiftId = 2L),
            deduction(5, DeductionCategory.HOUSING, shiftId = null),
            MoneyOperationEntity(6, 1, "2026-11-18", ADVANCE, 99999),
            MoneyOperationEntity(7, 1, "2026-11-18", FINE, 99999)
        )
        val text = settlementRequestText(closed, emptyList(), emptyList(), 0.0, today = testToday, operations = operations)
        assertTrue(text.contains("Доп. вычеты:\nЖилетка - да, два раза\nОбувь - да\nИНН:"))
        assertFalse(text.contains("123,45"))
        assertFalse(text.contains("Трансфер"))
        assertFalse(text.contains("Проживание"))
        assertFalse(text.contains("Права"))
        val empty = settlementRequestText(closed, emptyList(), emptyList(), 0.0, today = testToday)
        assertEquals(empty, settlementRequestText(closed, emptyList(), emptyList(), 0.0, today = testToday, operations = operations.drop(3)))
    }

    @Test fun customDeductionNamesAndRepeatedOperations() {
        val ops = listOf(deduction(1, DeductionCategory.OTHER, "Перчатки"),
            deduction(2, DeductionCategory.OTHER, " перчатки "),
            deduction(3, DeductionCategory.OTHER, "Медосмотр"),
            deduction(4, DeductionCategory.OTHER),
            deduction(5, DeductionCategory.OTHER, "Справка\n  новая"))
        assertEquals(listOf("Перчатки - да, два раза", "Медосмотр - да", "Прочее - да", "Справка новая - да"), settlementDeductionLines(1, ops))
        assertEquals("Доп. вычет · Перчатки", moneyOperationTitle(ops.first()))
        assertEquals(listOf("Медосмотр - да", "Прочее - да", "Справка новая - да"), settlementDeductionLines(1, ops.drop(2)))
        assertEquals(listOf("Жилетка - да, 22 раза"), settlementDeductionLines(1, (1L..22L).map { deduction(it, DeductionCategory.VEST) }))
        assertEquals(listOf("Жилетка - да, 12 раз"), settlementDeductionLines(1, (1L..12L).map { deduction(it, DeductionCategory.VEST) }))
    }
}
