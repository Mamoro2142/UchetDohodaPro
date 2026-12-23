
package com.example.uchetdohodapro

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.uchetdohodapro.data.*

private val StatsBackground = Color(0xFF111315)
private val StatsPanel = Color(0xFF1C2023)
private val StatsPanelLight = Color(0xFF272C30)
private val StatsOrange = Color(0xFFFF8A24)
private val StatsGreen = Color(0xFF43D17D)
private val StatsText = Color(0xFFF4F5F6)
private val StatsSecondary = Color(0xFF9DA5AB)

private fun statsMoney(value: Double): String {
    return formatRubles(value)
}

@Composable
fun StatisticsScreen() {
    val data = LocalIncomeSnapshot.current
    val days = data.days
    val operations = data.operations
    val advances = financeTotal(operations, ADVANCE)
    val fines = financeTotal(operations, FINE)
    val deductions = deductionTotal(operations)

    val totalIncome = days.sumOf {
        it.calculateIncome()
    }

    val averageIncome = if (days.isNotEmpty()) {
        totalIncome / uniqueWorkDayCount(days)
    } else {
        0.0
    }

    val bestDay = days.maxByOrNull {
        it.calculateIncome()
    }

    val dayMonthlyIncome = days.groupBy { parseStoredDate(it.date)?.toString()?.take(7) }
        .filterKeys { it != null }.mapKeys { it.key!! }.mapValues { (_, values) -> values.sumOf { it.calculateIncome() } }

    val monthlyIncome = (dayMonthlyIncome.keys + operations.map { it.date.take(7) }).associateWith {
        dayMonthlyIncome[it] ?: 0.0
    }.toSortedMap(compareByDescending { it })

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StatsBackground)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        WinterPageHeader()
        Text(
            "УЧЁТ ДОХОДА",
            color = StatsOrange,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "Статистика",
            color = StatsText,
            fontSize = 29.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(6.dp))

        Text(
            "Анализ твоего заработка",
            color = StatsSecondary,
            fontSize = 14.sp
        )

        Spacer(Modifier.height(22.dp))

        Card(
            modifier = Modifier.fillMaxWidth().seasonalCard(22.dp),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = StatsPanel
            )
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    "ЗАРАБОТАНО ВСЕГО",
                    color = StatsSecondary,
                    fontSize = 12.sp
                )

                Spacer(Modifier.height(8.dp))

                AnimatedMoney(statsMoney(totalIncome), color = StatsGreen, fontSize = 32.sp, counter = "statistics")
                Text("Авансы: ${statsMoney(advances)}")
                Text("Штрафы: ${statsMoney(fines)}")
                Text("Доп. вычеты: ${statsMoney(deductions)}")
                Text("Остаток к получению: ${statsMoney(totalIncome - advances - fines - deductions)}")
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatsSmallCard(
                modifier = Modifier.weight(1f),
                title = "Рабочие дни",
                value = uniqueWorkDayCount(days).toString()
            )

            StatsSmallCard(
                modifier = Modifier.weight(1f),
                title = "Среднее за день",
                value = statsMoney(averageIncome)
            )
        }

        Spacer(Modifier.height(14.dp))

        Card(
            modifier = Modifier.fillMaxWidth().seasonalCard(18.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = StatsPanel
            )
        ) {
            Column(Modifier.padding(18.dp)) {
                Text(
                    "ЛУЧШИЙ ДЕНЬ",
                    color = StatsSecondary,
                    fontSize = 12.sp
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    if (bestDay != null) {
                        statsMoney(bestDay.calculateIncome())
                    } else {
                        "Нет данных"
                    },
                    color = StatsGreen,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )

                if (bestDay != null) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        bestDay.date,
                        color = StatsSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        val sideJobs = days.filter { it.isSideJob }
        if (sideJobs.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth().seasonalCard(18.dp), shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = StatsPanel)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ПОДРАБОТКИ", color = Color(0xFF66B7EF), fontWeight = FontWeight.Bold)
                    Text(statsMoney(sideJobs.sumOf { it.calculateIncome() }), color = StatsGreen, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("Рабочих дней: ${uniqueWorkDayCount(sideJobs)}", color = StatsText)
                    Text("Включено в общий заработок, но не в доход вахт.", color = StatsSecondary, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        RecordsPanel(data)
        GroupIncomePanel(days, includeRecords = true)
        Spacer(Modifier.height(24.dp))

        Text(
            "ДОХОД ПО МЕСЯЦАМ",
            color = StatsSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        Spacer(Modifier.height(12.dp))

        if (monthlyIncome.isEmpty()) {
            Text(
                "Пока нет данных для статистики",
                color = StatsSecondary,
                fontSize = 14.sp
            )
        } else {
            val maxIncome = monthlyIncome.values
                .maxOrNull()
                ?.coerceAtLeast(1.0) ?: 1.0

            monthlyIncome.forEach { (month, income) ->
                val fraction = (
                    income / maxIncome
                ).toFloat().coerceIn(0f, 1f)

                Card(
                    modifier = Modifier.fillMaxWidth().seasonalCard(16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = StatsPanel
                    )
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement =
                                Arrangement.SpaceBetween
                        ) {
                            Text(
                                month,
                                color = StatsText,
                                fontSize = 15.sp
                            )

                            Text(
                                statsMoney(income),
                                modifier = Modifier.testTag("monthly-income-$month"),
                                color = StatsGreen,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        val monthlyOperations = operations.filter { it.date.startsWith(month) }
                        val monthAdvances = financeTotal(monthlyOperations, ADVANCE)
                        val monthFines = financeTotal(monthlyOperations, FINE)
                        val monthDeductions = deductionTotal(monthlyOperations)
                        Text("Авансы: ${statsMoney(monthAdvances)} · Штрафы: ${statsMoney(monthFines)}", color = StatsSecondary)
                        if (monthDeductions > 0) Text("Доп. вычеты: ${statsMoney(monthDeductions)}", color = StatsSecondary)
                        Text("Остаток: ${statsMoney(income - monthAdvances - monthFines - monthDeductions)}", color = StatsText)
                        Spacer(Modifier.height(12.dp))

                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .background(
                                    StatsPanelLight,
                                    RoundedCornerShape(8.dp)
                                )
                        ) {
                            androidx.compose.foundation.layout.Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .height(10.dp)
                                    .background(
                                        StatsOrange,
                                        RoundedCornerShape(8.dp)
                                    )
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
            }
        }

        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun StatsSmallCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String
) {
    Card(
        modifier = modifier.seasonalCard(18.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = StatsPanelLight
        )
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                title,
                color = StatsSecondary,
                fontSize = 12.sp
            )

            Spacer(Modifier.height(8.dp))

            Text(
                value,
                color = StatsText,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
