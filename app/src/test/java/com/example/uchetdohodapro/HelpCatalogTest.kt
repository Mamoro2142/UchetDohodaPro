package com.example.uchetdohodapro

import org.junit.Assert.*
import org.junit.Test

class HelpCatalogTest {
    @Test fun catalogHasAllApprovedTopicsAndIllustratedSteps() {
        val topics = helpCatalog.flatMap { it.topics }
        assertEquals(8, helpCatalog.size)
        assertEquals(52, topics.size)
        assertEquals(52, topics.map { it.question }.distinct().size)
        assertTrue(topics.all { it.steps.size in 2..5 && it.steps.all { s -> s.screen.isNotBlank() && s.control.isNotBlank() && s.instruction.isNotBlank() } })
    }
    @Test fun shiftSearchKeepsCategoriesAndMatchesRussianWordForms() {
        val results = searchHelp("вахта")
        assertTrue(results.size > 1)
        assertEquals(results, searchHelp("ВАХТА"))
        assertEquals(results, searchHelp("вахты"))
        assertEquals(9, results.first { it.name == "Управление вахтами" }.topics.size)
    }
    @Test fun blankNoResultsCaseAndMultiWordSearch() {
        assertEquals(helpCatalog, searchHelp("  "))
        assertTrue(searchHelp("zzzxq123").isEmpty())
        assertEquals(searchHelp("расчёт"), searchHelp("расчет"))
        assertTrue(searchHelp("акт оплата").flatMap { it.topics }.any { it.question == "Как рассчитываются сроки ожидания акта и оплаты?" })
        assertTrue(searchHelp("резервная копия").any { it.name == "Резервное копирование" })
    }
    @Test fun everyQuestionCanBeFound() {
        helpCatalog.flatMap { it.topics }.forEach { topic ->
            assertTrue(topic.question, searchHelp(topic.question).flatMap { it.topics }.contains(topic))
        }
    }
}
