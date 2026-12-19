package com.example.uchetdohodapro

import java.time.LocalDate
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToLong

internal data class MotivationKey(val group: Long, val metric: String)
internal data class MotivationMetric(val key: MotivationKey, val name: String, val quantity: Double, val rate: Double)
internal data class MotivationDay(val date: LocalDate, val sideJob: Boolean, val metrics: List<MotivationMetric>) {
    val income get() = metrics.sumOf { it.quantity * it.rate }
    val keys get() = metrics.map { it.key }.toSet()
}
internal enum class MotivationKind { GOAL, NEAR_RECORD, ABOVE, ACHIEVED, RECORD, GROWTH, COMPARE, SUPPORT }
internal data class MotivationHint(val kind: MotivationKind, val text: String, val goal: Double? = null, val remaining: Double? = null)

// 90 templates; the variant is stable while typing, rotates with the date, and never invents measurements.
internal val motivationTemplates = mapOf(
    MotivationKind.GOAL to listOf(
        "Ещё %s — и %s за смену!", "До %2\$s осталось %1\$s.", "Всего %s до планки в %s!", "Ещё %s — цель %s уже близко.",
        "Следующая отметка: %2\$s. Осталось %1\$s.", "Прибавь %s — получится не меньше %s.", "До красивой суммы %2\$s — всего %1\$s.", "Ещё %s, и планка %s взята!", "%2\$s за смену? До цели %1\$s.", "До следующей цели (%2\$s) — %1\$s.",
        "До отметки %2\$s не хватает всего %1\$s.",
        "Ещё %1\$s — и можно отметить достижение %2\$s.",
        "Цель %2\$s совсем рядом: ещё %1\$s.",
        "Всего %1\$s отделяют от суммы %2\$s.",
        "До результата в %2\$s осталось %1\$s.",
        "Почти %2\$s за смену — осталось %1\$s.",
        "Следующая круглая сумма — %2\$s. До неё %1\$s.",
        "Ещё %1\$s помогут достичь %2\$s.",
        "До новой денежной отметки %2\$s — %1\$s.",
        "Сумма %2\$s уже близко: ещё %1\$s.",
        "Небольшой шаг до %2\$s — %1\$s.",
        "Ещё %1\$s, чтобы выйти на %2\$s.",
        "До планки %2\$s осталось только %1\$s.",
        "Ближайшая цель — %2\$s. Нужно ещё %1\$s.",
        "Если добавить %1\$s, получится не меньше %2\$s.",
        "До %2\$s за сегодня — всего %1\$s.",
        "Ещё %1\$s — и результат достигнет %2\$s.",
        "Отметка %2\$s в пределах досягаемости: %1\$s.",
        "До следующей круглой суммы %2\$s осталось %1\$s.",
        "Для достижения %2\$s достаточно ещё %1\$s.",
        "Ещё %1\$s до заработка в %2\$s.",
        "До красивого результата в %2\$s — %1\$s.",
        "Планка %2\$s близка. Осталось %1\$s.",
        "Ещё %1\$s — и сумма будет не ниже %2\$s.",
        "До цели на сегодня (%2\$s) — ещё %1\$s.",
        "Всего %1\$s до результата в %2\$s.",
        "Следующий ориентир — %2\$s, осталось %1\$s.",
        "До отметки %2\$s можно добраться, добавив %1\$s.",
        "Ещё %1\$s — и следующая цель %2\$s достигнута.",
        "До %2\$s осталось немного: %1\$s."),
    MotivationKind.NEAR_RECORD to listOf(
        "До нового рекорда — %s.", "Ещё %s до личного рекорда!", "Личный рекорд близко: %s.", "До обновления рекорда осталось %s.",
        "Ещё %s — и прежний максимум позади.", "До новой вершины осталось %s.", "До лучшего результата — %s.", "Рекорд в пределах досягаемости: %s."),
    MotivationKind.ABOVE to listOf(
        "Сегодня на %s выше среднего!", "Заработок на %s выше привычного.", "Результат превосходит средний на %s.", "На %s больше среднего за последние смены.",
        "Хороший результат: +%s к среднему.", "Средняя планка превышена на %s.", "Сегодняшний доход выше среднего на %s.", "Выше обычного результата на %s!"),
    MotivationKind.ACHIEVED to listOf(
        "Планка в %s взята!", "Отметка %s пройдена!", "Цель %s достигнута.", "Новая денежная отметка: %s!", "Результат уже выше планки %s.", "Денежная цель %s выполнена!"),
    MotivationKind.RECORD to listOf(
        "Новый личный рекорд: %s!", "Лучший результат: %s!", "Личная вершина обновлена: %s.", "Предыдущий максимум позади: %s!",
        "Новая планка — %s!", "Твой новый максимум: %s.", "Рекорд среди сопоставимых смен: %s!", "Сегодня новый рекорд: %s!"),
    MotivationKind.GROWTH to listOf(
        "Средний доход последних пяти смен вырос на %s.", "Рост за последние пять смен: %s.", "Последние пять смен на %s выше предыдущих пяти.", "Средний заработок растёт: +%s.",
        "%s подряд выше прежнего среднего!", "Стабильный результат: %s подряд выше среднего.", "Хороший темп: %s подряд выше среднего.", "Уже %s подряд выше прежней средней планки."),
    MotivationKind.COMPARE to listOf(
        "Сегодня больше, чем в прошлую смену: %s.", "К прошлому результату прибавилось %s.", "По сравнению с прошлой сменой: +%s.", "Прежний результат превышен на %s.", "Сегодня прибавка к прошлой смене — %s.", "Результат лучше предыдущего на %s."),
    MotivationKind.SUPPORT to listOf(
        "Каждая смена — часть общего результата.", "Не каждая смена должна быть рекордной.", "Стабильность важнее единичных рекордов.", "Ещё один рабочий день в копилку.", "Сегодняшний результат — часть общего прогресса.", "Главное — сохранять комфортный темп.")
)

private fun moneyText(n: Double): String = String.format(Locale.forLanguageTag("ru-RU"), if (n == floor(n)) "%,.0f ₽" else "%,.2f ₽", n)
private fun percent(n: Double): String = String.format(Locale.forLanguageTag("ru-RU"), "%.1f%%", n)
private fun quantityText(n: Double): String = if (n == floor(n)) String.format(Locale.forLanguageTag("ru-RU"), "%,.0f", n) else String.format(Locale.forLanguageTag("ru-RU"), "%,.2f", n)
private fun units(metric: MotivationMetric, n: Double): String {
    val integer = n == floor(n)
    val last = n.toLong() % 10
    val form = if (!integer || n.toLong() % 100 in 11..14) 2 else if (last == 1L) 0 else if (last in 2L..4L) 1 else 2
    val name = metric.name.trim().lowercase(Locale.ROOT)
    val label = when (name) {
        "боксы", "бокс" -> listOf("бокс", "бокса", "боксов")[form]
        "пики", "пик" -> listOf("пик", "пика", "пиков")[form]
        "артикул", "артикулы" -> listOf("артикул", "артикула", "артикулов")[form]
        "вес" -> "кг"
        "объём", "объем" -> "ед. по показателю «${metric.name}»"
        "часы", "час" -> listOf("час", "часа", "часов")[form]
        else -> "ед. по показателю «${metric.name}»"
    }
    return "${quantityText(n)} $label"
}

private fun hint(kind: MotivationKind, date: LocalDate, vararg args: String, goal: Double? = null, remaining: Double? = null): MotivationHint {
    val templates = motivationTemplates.getValue(kind)
    val index = ((date.toEpochDay() % templates.size + templates.size) % templates.size).toInt()
    return MotivationHint(kind, String.format(Locale.ROOT, templates[index], *args), goal, remaining)
}

/** Group by calendar day and stable IDs, not display names. Exclude current/future dates and other job types. */
internal fun motivationHistory(current: MotivationDay, history: List<MotivationDay>): List<MotivationDay> = history
    .filter { it.date < current.date && it.sideJob == current.sideJob }
    .groupBy { it.date }.map { (date, rows) ->
        MotivationDay(date, current.sideJob, rows.flatMap { it.metrics })
    }.filter { it.keys == current.keys && it.income.isFinite() && it.income > 0 }
    .sortedByDescending { it.date }

internal fun chooseMotivation(current: MotivationDay, history: List<MotivationDay>): MotivationHint? {
    val income = current.income
    if (!income.isFinite() || income <= 0 || income > 1e12 || current.metrics.isEmpty()) return null
    val comparable = motivationHistory(current, history)
    val recent = comparable.take(10)
    val date = current.date
    if (recent.size < 3) return hint(MotivationKind.SUPPORT, date)
    val average = recent.map { it.income }.average()
    val best = comparable.maxOf { it.income }
    val byMetric = current.metrics.filter { it.quantity > 0 && it.rate > 0 && it.rate.isFinite() }.mapNotNull { m ->
        val quantities = recent.map { d -> d.metrics.filter { it.key == m.key }.sumOf { it.quantity } }
        val historicalMax = comparable.maxOf { d -> d.metrics.filter { it.key == m.key }.sumOf { it.quantity } }
        val typical = quantities.average()
        if (typical <= 0 || !typical.isFinite()) null else Triple(m, typical, historicalMax)
    }
    // Avoid claiming a record for the first observation or for a different group/metric combination.
    val recordMetric = byMetric.firstOrNull { (m, _, max) -> m.quantity > max + 1e-8 }
    if (recordMetric != null) return hint(MotivationKind.RECORD, date, units(recordMetric.first, recordMetric.first.quantity))
    if (income > best + 0.005) return hint(MotivationKind.RECORD, date, moneyText(income))
    fun plausible(m: MotivationMetric, typical: Double, max: Double, extra: Double): Boolean =
        extra.isFinite() && extra >= 1 && extra <= floor(typical * 0.15) && m.quantity + extra <= max * 1.15
    val nearRecord = byMetric.mapNotNull { (m, typical, max) ->
        val extra = floor(max - m.quantity) + 1
        if (plausible(m, typical, max, extra) && extra <= typical * 0.05) m to extra else null
    }.minByOrNull { it.second }
    if (nearRecord != null) return hint(MotivationKind.NEAR_RECORD, date, units(nearRecord.first, nearRecord.second))
    val roundedIncome = income * 100.0
    val cents = roundedIncome.roundToLong()
    val goal = (cents / 50_000 + 1) * 500.0
    val gap = goal - income
    val achieved = floor(income / 500) * 500
    if (achieved > 0 && income - achieved <= 0.005) return hint(MotivationKind.ACHIEVED, date, moneyText(achieved))
    val options = byMetric.mapNotNull { (m, typical, max) ->
        var extra = ceil(gap / m.rate).coerceAtLeast(1.0)
        if (income + extra * m.rate < goal - 1e-8) extra += 1
        if (plausible(m, typical, max, extra)) Triple(m, extra, extra / typical) else null
    }.sortedBy { it.third }
    if (options.isNotEmpty()) {
        val (m, extra) = options.first()
        val text = units(m, extra)
        return hint(MotivationKind.GOAL, date, text, moneyText(goal), goal = goal, remaining = gap)
    }
    if (average > 0 && income >= average * 1.05) return hint(MotivationKind.ABOVE, date, percent((income / average - 1) * 100))
    if (recent.size >= 5) {
        val baseline = recent.drop(2).map { it.income }.average()
        if (baseline > 0 && income > baseline && recent.take(2).all { it.income > baseline }) {
            val template = motivationTemplates.getValue(MotivationKind.GROWTH)[4 + ((date.toEpochDay() % 4 + 4) % 4).toInt()]
            return MotivationHint(MotivationKind.GROWTH, String.format(Locale.ROOT, template, "три смены"))
        }
    }
    if (recent.size == 10) {
        val older = recent.drop(5).map { it.income }.average()
        val newer = recent.take(5).map { it.income }.average()
        if (older > 0 && newer >= older * 1.05) {
            val template = motivationTemplates.getValue(MotivationKind.GROWTH)[((date.toEpochDay() % 4 + 4) % 4).toInt()]
            return MotivationHint(MotivationKind.GROWTH, String.format(Locale.ROOT, template, percent((newer / older - 1) * 100)))
        }
    }
    val previous = recent.first().income
    if (income > previous + 0.005) return hint(MotivationKind.COMPARE, date, moneyText(income - previous))
    return hint(MotivationKind.SUPPORT, date)
}
