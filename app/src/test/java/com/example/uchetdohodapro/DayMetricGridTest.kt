package com.example.uchetdohodapro

import org.junit.Assert.*
import org.junit.Test

class DayMetricGridTest {
    @Test fun fiveStandardMetricsUseLargeFirstCellAndTwoPairs() {
        assertEquals(listOf(listOf(0), listOf(1, 2), listOf(3, 4)), metricGridRows(5, true))
    }
    @Test fun arbitraryMetricCountsKeepOriginalOrder() {
        for (count in 0..50) {
            val rows = metricGridRows(count, true)
            assertEquals((0 until count).toList(), rows.flatten())
            if (count > 0) assertEquals(listOf(0), rows.first())
            assertTrue(rows.all { it.size in 1..2 })
        }
        assertEquals(listOf(listOf(0), listOf(1, 2), listOf(3)), metricGridRows(4, true))
    }
    @Test fun narrowScreensUseOneColumn() {
        assertEquals((0 until 8).map { listOf(it) }, metricGridRows(8, false))
    }
    @Test fun standardInputsKeepEmptyAndZeroDistinctAndUsePassedRates() {
        val inputs = standardDayMetricInputs(listOf("", "0", "24,5", "18", "12"), listOf(2.4, .38, 37.6, 20.0, 610.0))
        assertEquals(listOf("Пики", "Вес", "Объём", "Боксы", "Часы"), inputs.map { it.name })
        assertEquals("", inputs[0].value)
        assertEquals("0", inputs[1].value)
        assertEquals(37.6, inputs[2].rate!!, 0.0)
        assertTrue(standardDayMetricInputs(List(5) { "" }, List(5) { 0.0 }, false).all { it.rate == null })
    }
}
