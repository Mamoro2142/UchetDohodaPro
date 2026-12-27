package com.example.uchetdohodapro

import com.example.uchetdohodapro.data.*
import org.junit.Assert.*
import org.junit.Test

class Upgrade112Test {
    @Test fun glyphsKeepGroupingAndDecimalPlaces() {
        val a = moneyGlyphs(formatRubles(999.99)).toMap()
        val b = moneyGlyphs(formatRubles(1000.01)).toMap()
        assertEquals('9', a["int-0"])
        assertEquals('0', b["int-0"])
        assertEquals('1', b["int-3"])
        assertEquals('0', b["frac-0"])
        assertEquals('1', b["frac-1"])
        for (v in listOf(0.0, -999.99, 999999.99, 1000000.01)) {
            val text = formatRubles(v); val glyphs = moneyGlyphs(text)
            assertEquals(text, glyphs.map { it.second }.joinToString(""))
            assertEquals(glyphs.size, glyphs.map { it.first }.distinct().size)
        }
    }
    @Test fun displayedAmountIsRememberedSeparatelyPerPage() {
        val memory = MoneyDisplayMemory()
        assertEquals("0", memory.previous("home", "0"))
        memory.shown("home", "123")
        assertEquals("123", memory.previous("home", "456"))
        assertEquals("456", memory.previous("statistics", "456"))
        memory.shown("home", "456")
        assertEquals("456", memory.previous("home", "456"))
    }
    @Test fun retentionDoesNotSelectManualFiles() {
        val auto = (1L..6L).map { AutoBackup.fileName(it, "00000000-0000-0000-0000-000000000000") }
        assertEquals(auto.take(3).reversed(), AutoBackup.obsolete(auto + listOf("UchetDohodaPro-backup.json", "photo.jpg"), 3))
        assertTrue(AutoBackup.obsolete(auto, 7).isEmpty())
    }
    @Test fun recordsUseSavedRatesAndDistinctDatesForStreak() {
        val shift = ShiftEntity(1, "2026-11-01")
        val days = listOf(WorkDayEntity(1, "2026-11-01", picks=4.0, picksRate=2.0, shiftId=1),
            WorkDayEntity(2, "02.11.2026", picks=7.0, picksRate=1.0, boxes=0.0, shiftId=1),
            WorkDayEntity(3, "2026-11-02", picks=3.0, picksRate=1.0, shiftId=1),
            WorkDayEntity(4, "2026-11-04", weight=5.0, weightRate=3.0, shiftId=1))
        val r = personalRecords(days, listOf(shift))
        assertEquals(4L, r.bestDay!!.id)
        assertEquals(33.0, r.bestShiftIncome!!, 0.0)
        assertEquals(listOf(7.0, 5.0, null, 0.0, null), r.maxima)
        assertEquals(2, r.streak)
        val first = IncomeSnapshot(days.dropLast(1), listOf(shift), emptyList(), emptyList())
        val next = first.copy(days = days)
        assertTrue(isNewRecord(first, next))
        assertFalse(isNewRecord(next, next))
        assertFalse(isNewRecord(next, first))
        assertEquals(0, personalRecords(emptyList(), emptyList()).streak)
    }

    @Test fun streakContinuesFromClosedShiftIntoSideJobs() {
        val shift = ShiftEntity(1, "2026-12-01", "2026-12-12", false)
        val days = (1..15).map { day ->
            WorkDayEntity(id = day.toLong(), date = java.time.LocalDate.of(2026, 12, day).toString(),
                picks = 1.0, picksRate = 1.0, shiftId = if (day <= 12) 1L else null, isSideJob = day > 12)
        }
        val records = personalRecords(days.reversed(), listOf(shift))
        assertEquals(15, records.streak)
        assertEquals(12.0, records.bestShiftIncome!!, 0.0)
        val before = IncomeSnapshot(days.take(14), listOf(shift), emptyList(), emptyList())
        assertTrue(isNewRecord(before, before.copy(days = days)))
    }

    @Test fun streakContinuesBetweenDifferentShiftsAndUnassignedDays() {
        val shifts = listOf(ShiftEntity(1, "2026-12-28", "2026-12-29", false), ShiftEntity(2, "2027-01-01"))
        val days = listOf(
            WorkDayEntity(1, "2026-12-28", shiftId = 1),
            WorkDayEntity(2, "2026-12-29", shiftId = 1),
            WorkDayEntity(3, "2026-12-30", isSideJob = true),
            WorkDayEntity(4, "2026-12-31"),
            WorkDayEntity(5, "2027-01-01", shiftId = 2))
        assertEquals(5, personalRecords(days, shifts).streak)
    }

    @Test fun missingDayBreaksStreakAndHistoricalMaximumSurvives() {
        val days = (1..15).filter { it != 13 }.map { day ->
            WorkDayEntity(day.toLong(), java.time.LocalDate.of(2026, 12, day).toString(),
                shiftId = if (day <= 12) 1L else null, isSideJob = day > 12)
        }
        val shifts = listOf(ShiftEntity(1, "2026-12-01", "2026-12-12", false))
        assertEquals(12, personalRecords(days, shifts).streak)
        val filled = days + WorkDayEntity(16, "2026-12-13", isSideJob = true)
        assertEquals(15, personalRecords(filled, shifts).streak)
        assertEquals(12, personalRecords(filled.filterNot { it.id == 16L }, shifts).streak)
    }

    @Test fun streakDeduplicatesDatesAcrossEmploymentTypesAndIgnoresInvalidDates() {
        val days = listOf(WorkDayEntity(1, "2026-12-01", shiftId = 1),
            WorkDayEntity(2, "01.12.2026", isSideJob = true),
            WorkDayEntity(3, "2026-12-02"), WorkDayEntity(4, "2026-12-02", shiftId = 2),
            WorkDayEntity(5, "2026-02-30"))
        assertEquals(2, personalRecords(days, emptyList()).streak)
        assertEquals(0, personalRecords(listOf(days.last()), emptyList()).streak)
        assertEquals(0, personalRecords(emptyList(), emptyList()).streak)
    }
}
