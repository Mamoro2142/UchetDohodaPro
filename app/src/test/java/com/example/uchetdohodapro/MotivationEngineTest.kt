package com.example.uchetdohodapro

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class MotivationEngineTest {
    private val date = LocalDate.of(2026, 12, 16)
    private fun day(q: Double, rate: Double = 10.4, offset: Long = 0, name: String = "Боксы", group: Long = 2, side: Boolean = false) =
        MotivationDay(date.minusDays(offset), side, listOf(MotivationMetric(MotivationKey(group, "custom:metric"), name, q, rate)))
    private val past = listOf(day(750.0, offset = 1), day(800.0, offset = 2), day(760.0, offset = 3))
    private val current = day(7250.56 / 10.4)

    @Test fun ninetyTemplatesAndEightCategories() {
        assertEquals(90, motivationTemplates.values.sumOf { it.size })
        assertEquals(8, motivationTemplates.size)
        assertEquals(40, motivationTemplates.getValue(MotivationKind.GOAL).size)
    }
    @Test fun exactExampleAndCurrentTariff() {
        val hint = chooseMotivation(current, past)!!
        assertEquals(MotivationKind.GOAL, hint.kind)
        assertEquals(7500.0, hint.goal!!, 0.001)
        assertEquals(249.44, hint.remaining!!, 0.001)
        assertTrue(hint.text.contains("24 бокса"))
    }
    @Test fun renameUsesStableIdAndUnknownNamesAreSafe() {
        assertTrue(chooseMotivation(day(7250.56 / 10.4, name = "Артикул"), past)!!.text.contains("24 артикула"))
        assertTrue(chooseMotivation(day(7250.56 / 10.4, name = "Параметр X"), past)!!.text.contains("Параметр X"))
    }
    @Test fun comparableHistoryExcludesOtherGroupsSideJobsAndFuture() {
        assertEquals(MotivationKind.SUPPORT, chooseMotivation(current, past.map { it.copy(sideJob = true) })!!.kind)
        assertEquals(MotivationKind.SUPPORT, chooseMotivation(current, listOf(day(800.0, offset=1, group=3),day(800.0,offset=2,group=3),day(800.0,offset=3,group=3)))!!.kind)
        assertEquals(3, motivationHistory(current, past + day(9999.0) + day(9999.0, offset = -1)).size)
    }
    @Test fun noFalseRecordsAndNoUnrealisticTargets() {
        assertEquals(MotivationKind.SUPPORT, chooseMotivation(current, past.take(2))!!.kind)
        assertEquals(MotivationKind.RECORD, chooseMotivation(day(900.0), past)!!.kind)
        assertNull(chooseMotivation(day(0.0), past))
        assertNotEquals(MotivationKind.GOAL, chooseMotivation(day(100.0, rate=1.0), past)!!.kind)
    }
    @Test fun sameDateAggregatesAndDoesNotInflateSampleCount() {
        val duplicate = day(25.0, offset=1)
        val history = motivationHistory(current, past + duplicate)
        assertEquals(3, history.size)
        assertEquals(775.0, history.first().metrics.sumOf { it.quantity }, 0.001)
    }
    @Test fun templatesRotateWithoutChangingDuringSameDay() {
        val first = chooseMotivation(current, past)
        assertEquals(first, chooseMotivation(current, past))
        val texts = (0L..39L).map { chooseMotivation(current.copy(date = date.plusDays(it)), past)!!.text }
        assertEquals(40, texts.distinct().size)
    }
}
