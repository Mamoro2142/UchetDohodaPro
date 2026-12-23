package com.example.uchetdohodapro.data

/** Only the latest closed shift may be reopened, before submitting for settlement. */
internal fun shiftReopenError(shift: ShiftEntity, shifts: List<ShiftEntity>): String? {
    if (shift.isActive || shift.endDate?.let(::parseStoredDate) == null)
        return "Вахта не завершена"
    if (shifts.any { it.isActive }) return "Сначала завершите другую активную вахту"
    if (shift.settlementSubmittedDate != null || shift.settlementActDate != null || shift.settlementPaidDate != null)
        return "Вахта уже подана на расчёт"
    val latest = shifts.filter { !it.isActive && it.endDate?.let(::parseStoredDate) != null }
        .maxWithOrNull(compareBy<ShiftEntity> { it.endDate?.let(::parseStoredDate) }.thenBy { it.id })
    if (latest?.id != shift.id) return "Можно продолжить только последнюю завершённую вахту"
    // Do not turn a past period into an open interval that overlaps a later-created shift.
    if (shifts.any { it.id > shift.id }) return "После этой вахты уже была создана другая вахта"
    return null
}

internal fun reopenedShift(shift: ShiftEntity, shifts: List<ShiftEntity>): ShiftEntity {
    val error = shiftReopenError(shift, shifts)
    require(error == null) { error ?: "Нельзя продолжить вахту" }
    return shift.copy(endDate = null, isActive = true)
}
