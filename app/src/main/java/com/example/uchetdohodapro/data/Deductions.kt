package com.example.uchetdohodapro.data

import java.math.BigDecimal
import java.util.Locale

/** Categories are encoded in the existing operation type column; no Room schema change. */
internal enum class DeductionCategory(val type: String, val title: String) {
    VEST("deduction_vest", "Жилетка"),
    SHOES("deduction_shoes", "Обувь"),
    HOUSING("deduction_housing", "Проживание"),
    LICENSE("deduction_license", "Права"),
    TRANSFER("deduction_transfer", "Трансфер"),
    OTHER("deduction_other", "Прочее")
}
internal fun deductionCategory(type: String): DeductionCategory? = DeductionCategory.entries.firstOrNull { it.type == type }
internal fun validMoneyOperationType(type: String): Boolean = type == ADVANCE || type == FINE || deductionCategory(type) != null
internal fun deductionTotal(operations: List<MoneyOperationEntity>): Double = operations
    .filter { deductionCategory(it.type) != null }.sumOf { BigDecimal.valueOf(it.amountMinor, 2) }.toDouble()
internal fun moneyOperationTitle(type: String): String = when (type) {
    ADVANCE -> "Аванс"
    FINE -> "Штраф"
    else -> deductionCategory(type)?.let { "Доп. вычет · ${it.title}" } ?: "Неизвестная операция"
}

/** The existing comment column is the optional custom name for OTHER only. */
internal fun deductionDisplayName(operation: MoneyOperationEntity): String? {
    val category = deductionCategory(operation.type) ?: return null
    if (category != DeductionCategory.OTHER) return category.title
    return operation.comment.replace(Regex("[\\s\\p{Z}\\p{Cc}]+"), " ").trim().ifEmpty { category.title }
}

internal fun moneyOperationTitle(operation: MoneyOperationEntity): String =
    deductionDisplayName(operation)?.let { "Доп. вычет · $it" } ?: moneyOperationTitle(operation.type)

private fun deductionCountText(count: Int): String = when (count) {
    1 -> "да"
    2 -> "да, два раза"
    3 -> "да, три раза"
    4 -> "да, четыре раза"
    5 -> "да, пять раз"
    6 -> "да, шесть раз"
    7 -> "да, семь раз"
    8 -> "да, восемь раз"
    9 -> "да, девять раз"
    10 -> "да, десять раз"
    else -> "да, $count ${if (count % 100 !in 11..14 && count % 10 in 2..4) "раза" else "раз"}"
}

/** Only actual operations belonging to the selected shift; never include amounts. */
internal fun settlementDeductionLines(shiftId: Long, operations: List<MoneyOperationEntity>): List<String> {
    val named = operations.asSequence().filter { it.shiftId == shiftId && it.amountMinor > 0 }
        .mapNotNull { operation -> deductionDisplayName(operation)?.let { name -> Triple(deductionCategory(operation.type)!!, name, operation.id) } }
        .sortedWith(compareBy<Triple<DeductionCategory, String, Long>> { it.first.ordinal }.thenBy { it.third })
        .groupBy { it.second.lowercase(Locale.ROOT) }
    return named.values.map { entries -> "${entries.first().second} - ${deductionCountText(entries.size)}" }
}
