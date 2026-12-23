
package com.example.uchetdohodapro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.uchetdohodapro.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Background = Color(0xFF111315)
private val Panel = Color(0xFF1C2023)
private val PanelLight = Color(0xFF272C30)
private val Orange = Color(0xFFFF8A24)
private val Green = Color(0xFF43D17D)
private val Red = Color(0xFFFF5C5C)
private val MainText = Color(0xFFF4F5F6)
private val SecondaryText = Color(0xFF9DA5AB)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Orange,
                    secondary = Green,
                    background = Background,
                    surface = Panel,
                    onPrimary = Color.Black,
                    onBackground = MainText,
                    onSurface = MainText
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Background
                ) {
                    IncomePreferencesHost { StartupHost { IncomeDataHost { MoneyAnimationHost { WinterThemeHost { IncomeApp() } } } } }
                }
            }
        }
    }
}

@Composable
private fun IncomeApp() {
    val startup = LocalStartup.current
    val catalog = observeGroupCatalog()
    val context = LocalContext.current
    val tariffHistoryFlow = remember(context) { WorkDatabase.getInstance(context).workDao().observeTariffHistory() }
    val tariffHistory by tariffHistoryFlow.collectAsState(initial = null)
    var helpReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Let the existing Room loading screen draw first; the index is CPU work, not UI work.
        withFrameNanos { }
        withContext(Dispatchers.Default) { prepareHelpCatalog() }
        helpReady = true
    }
    val history = tariffHistory
    SideEffect { if (catalog != null && history != null) startup.complete(2) }
    if (catalog == null || history == null || !helpReady) return
    SideEffect { startup.complete(3) }
    CompositionLocalProvider(LocalPreparedGroupCatalog provides catalog, LocalPreparedTariffHistory provides history) {
        PreparedIncomeApp(catalog)
    }
}

private const val PAGE_MAIN = 0
private const val PAGE_DAY = 1
private const val PAGE_HISTORY = 2
private const val PAGE_TARIFFS = 3
private const val PAGE_UPDATES = 4
private const val PAGE_HELP = 5
private const val PAGE_LOADING = 6
private const val PAGE_RECENT_EDIT = 7

@Composable
private fun PreparedIncomeApp(catalog: GroupCatalog) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var page by rememberSaveable { mutableIntStateOf(PAGE_MAIN) }
    var recentEditId by rememberSaveable { mutableStateOf<Long?>(null) }
    var shiftDetailsOpen by remember { mutableStateOf(false) }
    val startup = LocalStartup.current
    var prepared by remember { mutableIntStateOf(0) }
    var ready by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val activeShiftId = LocalIncomeSnapshot.current.shifts.firstOrNull { it.isActive }?.id
    // A prepared empty editor is replaced when its source rates, active shift or date changes.
    // Never refresh a draft while the user is editing it.
    val currentSeed = Triple(LocalDate.now().toString(), catalog, activeShiftId)
    var daySeed by remember { mutableStateOf(currentSeed) }
    var tariffSeed by remember { mutableStateOf(catalog) }
    var daySession by remember { mutableIntStateOf(0) }
    var tariffSession by remember { mutableIntStateOf(0) }
    var historySession by remember { mutableIntStateOf(0) }
    SideEffect {
        if (page != PAGE_DAY && daySeed != currentSeed) daySeed = currentSeed
        if (page != PAGE_TARIFFS && tariffSeed != catalog) tariffSeed = catalog
    }
    fun navigate(target: Int) {
        focus.clearFocus(force = true)
        if (page == PAGE_DAY && target != PAGE_DAY) daySession++
        if (page == PAGE_TARIFFS && target != PAGE_TARIFFS) tariffSession++
        if (page == PAGE_HISTORY && target != PAGE_HISTORY) historySession++
        if (target == PAGE_DAY) daySeed = Triple(LocalDate.now().toString(), catalog, activeShiftId)
        if (target == PAGE_TARIFFS) tariffSeed = catalog
        page = target
        if (target != PAGE_RECENT_EDIT) recentEditId = null
    }
    fun selectTab(index: Int) {
        focus.clearFocus(force = true)
        selectedTab = index
    }
    LaunchedEffect(Unit) {
        // Compose one retained page per rendered frame. The loader is already visible.
        for (step in 1..9) {
            withFrameNanos { }
            prepared = step
            withFrameNanos { }
            startup.complete(3 + step)
            // Allow the overlay to draw the new status before composing another page.
            withFrameNanos { }
        }
        ready = true
        withFrameNanos { }
        startup.finish()
    }
    BackHandler(enabled = true) {
        if (ready) when {
            page != PAGE_MAIN -> navigate(PAGE_MAIN)
            selectedTab != 0 -> selectTab(0)
            else -> Unit
        }
    }
    val visible = if (ready) page else PAGE_LOADING
    RetainedScreenDeck(active = visible,
        underlay = if (visible == PAGE_HELP) PAGE_MAIN else null,
        modifier = Modifier.fillMaxSize()) {
        ScreenSlot(visible == PAGE_MAIN) {
            if (prepared >= 1) Scaffold(containerColor = Background, bottomBar = {
                NavigationBar(containerColor = Panel, contentColor = MainText) {
                    val tabs = listOf("Главная", "Вахта", "Статистика", "Профиль")
                    val symbols = listOf("⌂", "▣", "▥", "⚙")
                    tabs.forEachIndexed { index, title ->
                        NavigationBarItem(selected = selectedTab == index, onClick = { selectTab(index) },
                            icon = { Text(symbols[index], fontSize = 20.sp,
                                color = if (selectedTab == index) Orange else SecondaryText) },
                            label = { Text(title, fontSize = 10.sp) })
                    }
                }
            }) { padding ->
                var horizontalDrag by remember { mutableFloatStateOf(0f) }
                RetainedScreenDeck(active = selectedTab,
                    modifier = Modifier.fillMaxSize().padding(padding).background(Background)
                        .pointerInput(selectedTab, shiftDetailsOpen) {
                            if (selectedTab != 1 || !shiftDetailsOpen) {
                                detectHorizontalDragGestures(
                                    onDragStart = { horizontalDrag = 0f },
                                    onHorizontalDrag = { change, amount -> horizontalDrag += amount; change.consume() },
                                    onDragEnd = {
                                        val threshold = 90.dp.toPx()
                                        when {
                                            horizontalDrag < -threshold && selectedTab < 3 -> selectTab(selectedTab + 1)
                                            horizontalDrag > threshold && selectedTab > 0 -> selectTab(selectedTab - 1)
                                        }
                                        horizontalDrag = 0f
                                    }, onDragCancel = { horizontalDrag = 0f })
                            }
                        }) {
                    ScreenSlot(selectedTab == 0) {
                        HomeScreen(onAddClick = { navigate(PAGE_DAY) }, onHistoryClick = { navigate(PAGE_HISTORY) },
                            onHelpClick = { navigate(PAGE_HELP) }, onEditRecent = { day ->
                                recentEditId = day.id
                                navigate(PAGE_RECENT_EDIT)
                            })
                    }
                    ScreenSlot(selectedTab == 1) {
                        if (prepared >= 2) ShiftScreen(onDetailsVisibilityChanged = { shiftDetailsOpen = it })
                    }
                    ScreenSlot(selectedTab == 2) { if (prepared >= 3) StatisticsScreen() }
                    ScreenSlot(selectedTab == 3) {
                        if (prepared >= 4) ProfileScreen(onTariffsClick = { navigate(PAGE_TARIFFS) },
                            onUpdateHistoryClick = { navigate(PAGE_UPDATES) })
                    }
                }
            }
        }
        ScreenSlot(visible == PAGE_DAY) {
            if (prepared >= 5) key(daySession, daySeed) { WorkDayScreen(onBack = { navigate(PAGE_MAIN) }, initialDate = daySeed.first) }
        }
        ScreenSlot(visible == PAGE_HISTORY) {
            if (prepared >= 6) key(historySession) {
                Column(Modifier.fillMaxSize().background(Background)) {
                    TextButton(onClick = { navigate(PAGE_MAIN) }, modifier = Modifier.padding(start = 12.dp, top = 8.dp)) {
                        Text("← Назад", color = Orange)
                    }
                    Box(Modifier.weight(1f)) { WorkHistoryScreen() }
                }
            }
        }
        ScreenSlot(visible == PAGE_TARIFFS) {
            if (prepared >= 7) key(tariffSession, tariffSeed) { TariffsScreen(onBack = { navigate(PAGE_MAIN) }) }
        }
        ScreenSlot(visible == PAGE_UPDATES) { if (prepared >= 8) UpdateHistoryScreen(onBack = { navigate(PAGE_MAIN) }) }
        ScreenSlot(visible == PAGE_HELP) { if (prepared >= 9) HelpSheet(onDismiss = { navigate(PAGE_MAIN) }) }
        ScreenSlot(visible == PAGE_LOADING) { }
        ScreenSlot(visible == PAGE_RECENT_EDIT) {
            if (page == PAGE_RECENT_EDIT) {
                val days = LocalIncomeSnapshot.current.days
                val day = remember(recentEditId) { days.firstOrNull { it.id == recentEditId } }
                if (day != null) key(day.id) {
                    RecentDayEditor(day, onClose = { navigate(PAGE_MAIN) })
                } else {
                    Column(Modifier.fillMaxSize().background(Background).padding(20.dp)) {
                        Text("Запись больше не доступна.")
                        TextButton(onClick = { navigate(PAGE_MAIN) }) { Text("Назад") }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    onAddClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onHelpClick: () -> Unit,
    onEditRecent: (WorkDayEntity) -> Unit
) {
    val prefs = LocalIncomePreferences.current
    val appearance = checkNotNull(LocalWinterAppearance.current)
    val winterEnabled = appearance.enabled
    val winterHintSeen = appearance.hintSeen
    val winterPhase = LocalWinterPhase.current
    // When the theme is off, only the Home toggle needs animation.
    val togglePhase = winterPhase ?: rememberWinterPhase()

    val data = LocalIncomeSnapshot.current
    val days = data.days
    val shifts = data.shifts
    val operations = data.operations
    val activeShift = shifts.firstOrNull { it.isActive }
    val currentDays = days.filter { activeShift != null && it.shiftId == activeShift.id }
    val currentOperations = operations.filter { activeShift != null && it.shiftId == activeShift.id }
    val advances = financeTotal(currentOperations, ADVANCE)
    val fines = financeTotal(currentOperations, FINE)
    val deductions = deductionTotal(currentOperations)

    val totalIncome = currentDays.sumOf {
        it.calculateIncome()
    }

    val totalShifts = shifts.size
    val totalWorkDays = uniqueWorkDayCount(days)
    val recentDays = days.take(3)

    fun money(value: Double): String {
        return formatRubles(value)
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = 20.dp,
                    vertical = 18.dp
                )
        ) {
            WinterPageHeader()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "УЧЁТ ДОХОДА",
                        color = Orange,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Главная", color = MainText, fontSize = 29.sp, fontWeight = FontWeight.Bold)
                    Text("Твой заработок под контролем", color = SecondaryText, fontSize = 14.sp)
                }
                WinterToggle(winterEnabled, togglePhase, onToggle = appearance::toggle)
                TelegramChannelButton()
                HelpButton(onClick = onHelpClick)
            }

            if (showWinterHint(winterEnabled, winterHintSeen)) {
                Spacer(Modifier.height(4.dp))
                WinterHint()
            }
            Spacer(Modifier.height(22.dp))

            if (prefs.visible(HomeBlock.INCOME)) {
            Card(
                modifier = Modifier.fillMaxWidth().seasonalCard(22.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Panel
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp)
                ) {
                    Text(
                        if (activeShift == null) "НЕТ АКТИВНОЙ ВАХТЫ" else "ЗАРАБОТАНО ЗА ВАХТУ",
                        color = SecondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.height(8.dp))

                    AnimatedMoney(money(totalIncome), color = Green, fontSize = 34.sp, counter = "home")

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement =
                            Arrangement.SpaceBetween
                    ) {
                        MiniValue(
                            "Начислено",
                            money(totalIncome),
                            Green
                        )

                        MiniValue(
                            "Авансы",
                            money(advances),
                            Orange
                        )

                        MiniValue(
                            "Штрафы",
                            money(fines),
                            Red
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    if (deductions > 0) {
                        Text("Доп. вычеты: ${money(deductions)}", color = SecondaryText)
                        Spacer(Modifier.height(6.dp))
                    }
                    Text("Остаток к получению: ${money(totalIncome - advances - fines - deductions)}", color = MainText)
                }
            }

            Spacer(Modifier.height(14.dp))
            }
            if (prefs.visible(HomeBlock.PROGRESS) && activeShift?.plannedWorkDays != null) {
                ShiftProgressCard(activeShift, currentDays, winterPhase)
                Spacer(Modifier.height(14.dp))
            }

            if (prefs.visible(HomeBlock.SUMMARY) || prefs.visible(HomeBlock.AGENCY)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                horizontalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {
                if (prefs.visible(HomeBlock.SUMMARY)) Card(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = PanelLight
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        horizontalArrangement =
                            Arrangement.SpaceEvenly,
                        verticalAlignment =
                            Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment =
                                Alignment.CenterHorizontally,
                            verticalArrangement =
                                Arrangement.Center
                        ) {
                            Text(
                                "ВСЕГО ВАХТ",
                                color = SecondaryText,
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                textAlign = TextAlign.Center
                            )

                            Spacer(Modifier.height(8.dp))

                            Text(
                                totalShifts.toString(),
                                color = Orange,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment =
                                Alignment.CenterHorizontally,
                            verticalArrangement =
                                Arrangement.Center
                        ) {
                            Text(
                                "РАБОЧИХ ДНЕЙ",
                                color = SecondaryText,
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                textAlign = TextAlign.Center
                            )

                            Spacer(Modifier.height(8.dp))

                            Text(
                                totalWorkDays.toString(),
                                color = Green,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (prefs.visible(HomeBlock.AGENCY)) Card(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = PanelLight
                    )
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val textSize = (
                            maxWidth.value / 8.5f
                        ).coerceIn(16f, 30f)

                        Text(
                            text = "Кадры 24",
                            color = Orange,
                            fontSize = textSize.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            }

            Button(
                onClick = onAddClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Orange,
                    contentColor = Color.Black
                )
            ) {
                Text(
                    "+  Добавить рабочий день",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(8.dp))
            MoneyOperationsPanel(quickActions = true)
            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = onHistoryClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    "История рабочих дней",
                    fontSize = 15.sp,
                    color = Orange,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (prefs.visible(HomeBlock.RECENT)) {
            Spacer(Modifier.height(20.dp))

            Text(
                "ПОСЛЕДНИЕ ЗАПИСИ",
                color = SecondaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )

            Spacer(Modifier.height(10.dp))

            if (recentDays.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Panel
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment =
                            Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Пока нет записей",
                            color = MainText,
                            fontSize = 16.sp
                        )

                        Spacer(Modifier.height(5.dp))

                        Text(
                            "Добавленные рабочие дни появятся здесь",
                            color = SecondaryText,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                recentDays.forEach { day ->
                    Card(
                        onClick = { onEditRecent(day) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Panel
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement =
                                Arrangement.SpaceBetween,
                            verticalAlignment =
                                Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(day.date, color = MainText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                if (day.isSideJob) Text("Подработка", color = Color(0xFF66B7EF), fontSize = 12.sp)
                            }

                            Text(
                                money(day.calculateIncome()),
                                color = Green,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
    }
}

@Composable
private fun MiniValue(
    title: String,
    value: String,
    color: Color
) {
    Column {
        Text(
            title,
            color = SecondaryText,
            fontSize = 11.sp
        )

        Spacer(Modifier.height(4.dp))

        Text(
            value,
            color = color,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
@Composable
private fun ProfileScreen(
    onTariffsClick: () -> Unit,
    onUpdateHistoryClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(22.dp)
    ) {
        WinterPageHeader()
        Text(
            "УЧЁТ ДОХОДА",
            color = Orange,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "Профиль",
            color = MainText,
            fontSize = 29.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(22.dp))

        Card(
            modifier = Modifier.fillMaxWidth().seasonalCard(18.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = Panel
            )
        ) {
            Column(
                modifier = Modifier.padding(18.dp)
            ) {
                Text(
                    "Расчёт заработка",
                    color = MainText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    "Настрой стоимость пиков, веса, объёма, боксов и часов.",
                    color = SecondaryText,
                    fontSize = 13.sp
                )

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = onTariffsClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Orange,
                        contentColor = Color.Black
                    )
                ) {
                    Text(
                        "Настроить тарифы",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Card(
            modifier = Modifier.fillMaxWidth().seasonalCard(18.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = Panel
            )
        ) {
            Column(
                modifier = Modifier.padding(18.dp)
            ) {
                Text(
                    "Резервная копия",
                    color = MainText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(5.dp))

                BackupControls()
            }
        }
        Spacer(Modifier.height(14.dp))
        MoneyOperationsPanel()
        Spacer(Modifier.height(14.dp))
        SettlementProfileCard()
        Spacer(Modifier.height(20.dp))
        HomePreferencesCard()
        Spacer(Modifier.height(14.dp))
        UpdateHistoryEntry(onClick = onUpdateHistoryClick)
    }
}
