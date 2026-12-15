@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.yuchoi.sleeptime.ui

import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuchoi.sleeptime.BuildConfig
import com.yuchoi.sleeptime.data.Bus
import com.yuchoi.sleeptime.data.DayOverride
import com.yuchoi.sleeptime.data.Destination
import com.yuchoi.sleeptime.data.PlanType
import com.yuchoi.sleeptime.data.SleepRecord
import com.yuchoi.sleeptime.data.Store
import com.yuchoi.sleeptime.data.WeekdayDefault
import com.yuchoi.sleeptime.logic.DayRecommendation
import com.yuchoi.sleeptime.logic.Planner
import com.yuchoi.sleeptime.logic.ShareParser
import com.yuchoi.sleeptime.logic.hm
import com.yuchoi.sleeptime.logic.destText
import com.yuchoi.sleeptime.logic.ko
import com.yuchoi.sleeptime.logic.label
import com.yuchoi.sleeptime.logic.minutesText
import com.yuchoi.sleeptime.update.ReleaseInfo
import com.yuchoi.sleeptime.update.Updater
import com.yuchoi.sleeptime.widget.SleepWidget
import kotlinx.coroutines.delay
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private enum class Tab(val title: String) { HOME("오늘"), WEEK("요일"), BUS("버스"), LOG("기록"), SETTINGS("설정") }

/** 데이터가 바뀔 때마다 rev 를 올려 화면을 다시 그림 */
private class AppState(val store: Store, val context: Context) {
    var rev by mutableIntStateOf(0)
    fun changed() {
        rev++
        SleepWidget.refreshAll(context)
    }
    fun planner() = Planner(store.buses(), store.weekdayDefaults(), store.overrides(), store.records(), store.settings())
}

@Composable
fun App(resumeTick: Int, sharedText: String? = null, onShareHandled: () -> Unit = {}) {
    val context = LocalContext.current
    val state = remember { AppState(Store(context), context.applicationContext) }
    var tab by remember { mutableStateOf(Tab.HOME) }
    // 1분마다 현재 시각 갱신
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(resumeTick) {
        while (true) {
            now = LocalDateTime.now()
            delay(60_000)
        }
    }

    SleepTheme {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = {
                                Icon(
                                    when (t) {
                                        Tab.HOME -> Icons.Filled.Home
                                        Tab.WEEK -> Icons.Filled.DateRange
                                        Tab.BUS -> Icons.Filled.Place
                                        Tab.LOG -> Icons.Filled.List
                                        Tab.SETTINGS -> Icons.Filled.Settings
                                    }, contentDescription = t.title
                                )
                            },
                            label = { Text(t.title) },
                        )
                    }
                }
            },
        ) { pad ->
            val r = state.rev // 읽어서 재구성 트리거
            Column(Modifier.padding(pad).fillMaxSize()) {
                UpdateBanner(state, resumeTick)
                when (tab) {
                    Tab.HOME -> HomeScreen(state, now, r)
                    Tab.WEEK -> WeekScreen(state, r)
                    Tab.BUS -> BusScreen(state, r)
                    Tab.LOG -> LogScreen(state, r)
                    Tab.SETTINGS -> SettingsScreen(state, r)
                }
            }
            if (sharedText != null) {
                ShareImportDialog(state, sharedText) {
                    onShareHandled()
                    tab = Tab.HOME
                }
            }
        }
    }
}

// ------------------------------------------------------------------ 공통

private fun pickTime(context: Context, initial: LocalTime?, onPicked: (LocalTime) -> Unit) {
    val t = initial ?: LocalTime.of(7, 0)
    TimePickerDialog(context, { _, h, m -> onPicked(LocalTime.of(h, m)) }, t.hour, t.minute, true).show()
}

@Composable
private fun SectionCard(title: String? = null, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(16.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
            }
            content()
        }
    }
}

@Composable
private fun Muted(text: String) =
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun PlanPicker(
    plan: PlanType,
    busId: String?,
    buses: List<Bus>,
    onChange: (PlanType, String?) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PlanType.entries.forEach { p ->
            FilterChip(selected = plan == p, onClick = { onChange(p, if (p == PlanType.BUS) busId else null) }, label = { Text(p.label) })
        }
    }
    if (plan == PlanType.BUS) {
        if (buses.isEmpty()) {
            Muted("버스 탭에서 버스를 먼저 등록하세요")
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = busId == null, onClick = { onChange(PlanType.BUS, null) }, label = { Text("알아서") })
                buses.forEach { b ->
                    FilterChip(selected = busId == b.id, onClick = { onChange(PlanType.BUS, b.id) }, label = { Text(b.label()) })
                }
            }
        }
    }
}

@Composable
private fun ShowerPicker(shower: Boolean, prepShower: Int, prepQuick: Int, onChange: (Boolean) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected = shower, onClick = { onChange(true) }, label = { Text("🚿 씻음 (${prepShower}분)") })
        FilterChip(selected = !shower, onClick = { onChange(false) }, label = { Text("💨 안 씻음 (${prepQuick}분)") })
    }
}

private fun dayText(d: LocalDate) = "${d.monthValue}/${d.dayOfMonth}(${d.dayOfWeek.ko()})"

@Composable
private fun RecommendationText(rec: DayRecommendation) {
    when {
        rec.plan == PlanType.SWIM -> Text("🏊 수영 가는 날 · 버스 안 탐", fontWeight = FontWeight.Bold)
        rec.plan == PlanType.OFF -> Text("🛋 쉬는 날", fontWeight = FontWeight.Bold)
        rec.bus != null -> Text("🚌 ${rec.bus.label()} 버스 (${rec.bus.destText()} 행)", fontWeight = FontWeight.Bold)
    }
    if (rec.wakeTime != null && rec.bedTime != null) {
        Text("⏰ 기상 ${rec.wakeTime.hm()}  ·  🌙 권장 취침 ${rec.bedTime.hm()}", fontSize = 18.sp, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary)
        rec.sleepMinutes?.let { Text("😴 ${minutesText(it)} 잘 수 있어요 (잠드는 시간 제외)", fontWeight = FontWeight.Bold) }
        rec.nextBedOptions.forEachIndexed { i, o ->
            Text("${if (i == 0) "다음 권장" else "그다음"} ${o.bedTime.hm()} 취침 → ${minutesText(o.sleepMinutes)} (${o.cycles}주기)")
        }
        Muted("기준: ${rec.wakeReason}")
    } else {
        Muted("정해진 기상시간이 없어요. 요일 탭에서 기본 기상시간을 넣거나 기록을 쌓아주세요.")
    }
}

// ------------------------------------------------------------------ 홈

// 오늘 탭 색상 (시안 기준)
private val H1Bg = Color(0xFFFFD3C2)
private val H1Fg = Color(0xFF8A2D10)
private val DsrBg = Color(0xFFC9F2DE)
private val DsrFg = Color(0xFF0F5A3A)
private val Lavender = Color(0xFFC9B8FF)
private val OnLavender = Color(0xFF15122B)
private val CycleBar = Color(0xFF5B4FB0)
private val Mint = Color(0xFF9FE6C8)
private val Salmon = Color(0xFFFF9C7A)

@Composable
private fun DestPill(d: Destination) {
    val (bg, fg) = when (d) {
        Destination.DSR -> DsrBg to DsrFg
        else -> H1Bg to H1Fg
    }
    Text(
        "${d.label}행", color = fg, fontWeight = FontWeight.Bold, fontSize = 13.sp,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Composable
private fun HomeScreen(state: AppState, now: LocalDateTime, rev: Int) {
    val planner = remember(rev, now) { state.planner() }
    val settings = remember(rev) { state.store.settings() }
    val morning = planner.nextMorning(now)
    val rec = remember(rev, now) { planner.recommend(morning, now.toLocalDate()) }
    val buses = remember(rev, morning) { planner.busesOn(morning) }
    val customPrep = remember(rev, morning) { state.store.prepMinutesOn(morning) }
    val prep = customPrep ?: planner.prepFor(rec.shower)

    // 기본 선택: 계획된 버스 > 목표 주기를 지킬 수 있는 첫 버스 > 마지막 버스
    val selected: Bus? = remember(rev, now, prep) {
        rec.bus?.takeIf { rec.plan == PlanType.BUS && it in buses }
            ?: buses.firstOrNull { planner.busSleepPlan(now, it, prep).cycles >= planner.targetCycles }
            ?: buses.lastOrNull()
    }
    val plan = remember(selected, now, prep) { selected?.let { planner.busSleepPlan(now, it, prep) } }

    fun saveOverride(busId: String?, shower: Boolean?) {
        val ov = state.store.overrides()[morning]
        val wd = state.store.weekdayDefaults().getValue(morning.dayOfWeek)
        val base = ov ?: DayOverride(morning, wd.plan, wd.busId, null, null)
        state.store.saveOverride(
            base.copy(plan = if (busId != null) PlanType.BUS else base.plan, busId = busId ?: base.busId,
                shower = shower ?: base.shower), morning)
        state.changed()
    }

    LazyColumn(contentPadding = PaddingValues(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1) 내일 탈 출근 버스 (가로로 밀어서 보기)
        item {
            Column {
                Text("${if (morning == now.toLocalDate()) "오늘" else "내일"} 탈 출근 버스 · ${dayText(morning)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))
                Spacer(Modifier.height(10.dp))
                if (buses.isEmpty()) {
                    Muted("  ${dayText(morning)} 운행 버스가 없어요. 버스 탭에서 시간표를 확인해 주세요.")
                } else {
                    val listState = rememberLazyListState()
                    LaunchedEffect(selected?.id) {
                        val idx = buses.indexOfFirst { it.id == selected?.id }
                        if (idx > 0) listState.scrollToItem(maxOf(0, idx - 1))
                    }
                    LazyRow(state = listState, contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(buses, key = { it.id }) { b ->
                            val sel = b.id == selected?.id
                            Column(
                                Modifier.width(120.dp).clip(RoundedCornerShape(22.dp))
                                    .background(if (sel) Lavender else MaterialTheme.colorScheme.surface)
                                    .border(1.dp, if (sel) Lavender else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(22.dp))
                                    .clickable { saveOverride(b.id, null) }
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                            ) {
                                Text(b.time.hm(), fontSize = 26.sp, fontWeight = FontWeight.Bold,
                                    color = if (sel) OnLavender else MaterialTheme.colorScheme.onSurface)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    b.servedDestinations.forEach { DestPill(it) }
                                }
                                if (b.stopName.isNotEmpty() && b.extraWalkMinutes > 0) {
                                    Spacer(Modifier.height(4.dp))
                                    Text("${b.stopName.take(3)} +${b.extraWalkMinutes}분", fontSize = 11.sp,
                                        color = if (sel) OnLavender else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("← 밀어서 다른 버스 보기", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp))
                }
            }
        }

        // 2) 큰 카드: 지금 자면 몇 주기 · 몇 시 기상
        if (plan != null) item {
            Column(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(Lavender).padding(22.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(plan.bus.time.hm(), color = OnLavender, fontWeight = FontWeight.Bold)
                    plan.bus.servedDestinations.forEach { DestPill(it) }
                    Text("버스 · " + if (plan.early) "오늘 밤" else "지금 자면", color = OnLavender, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                if (plan.cycles == 0 || plan.wakeAt == null) {
                    Text("주기를 맞추기 어려워요", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = OnLavender)
                    Spacer(Modifier.height(6.dp))
                    Text("${plan.latestWake.hm()}까지 일어나야 이 버스를 탈 수 있어요.", color = OnLavender)
                } else {
                    Text("${plan.cycles}주기 · ${plan.wakeAt.hm()} 기상", fontSize = 38.sp, fontWeight = FontWeight.ExtraBold,
                        color = OnLavender, lineHeight = 44.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(buildString {
                        append("${minutesText(plan.sleepMinutes)} 수면")
                        plan.minutesToBus?.let { append(" · 버스까지 ${minutesText(it)} 여유") }
                    }, color = OnLavender)
                    Spacer(Modifier.height(6.dp))
                    plan.latestBedForCycles?.let { bed ->
                        Text(buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(bed.hm()) }
                            append("까지만 누우면 ${plan.cycles}주기를 지킬 수 있어요.")
                        }, color = OnLavender)
                    }
                    if (!plan.early && plan.cycles < plan.targetCycles) {
                        Spacer(Modifier.height(4.dp))
                        Text("목표 ${plan.targetCycles}주기보다 ${plan.targetCycles - plan.cycles}주기 부족해요.", color = OnLavender, fontSize = 13.sp)
                    }
                }
            }
        }

        // 3) 주기 막대
        if (plan != null && plan.cycles > 0) item {
            val start = if (plan.early) plan.asleepAt.minusMinutes(settings.fallAsleepMinutes.toLong()) else now
            val lead = java.time.Duration.between(start, plan.asleepAt).toMinutes().coerceAtLeast(1)
            val tail = java.time.Duration.between(plan.wakeAt, plan.latestWake).toMinutes()
            Column(Modifier.padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)) {
                    Spacer(Modifier.weight(lead.toFloat()).fillMaxHeight())
                    (1..plan.cycles).forEach { k ->
                        Box(Modifier.weight(settings.cycleMinutes.toFloat()).fillMaxHeight().padding(horizontal = 2.dp)
                            .background(CycleBar), contentAlignment = Alignment.Center) {
                            Text("$k", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (tail > 0) Spacer(Modifier.weight(tail.toFloat()).fillMaxHeight())
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth()) {
                    Muted(if (plan.early) "취침 ${start.hm()}" else "지금 ${now.hm()}")
                    Spacer(Modifier.weight(1f))
                    Muted("기상 ${plan.latestWake.hm()} 전")
                }
            }
        }

        // 4) 다른 선택
        if (plan != null && plan.options.isNotEmpty()) {
            item {
                Text("다른 선택", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))
            }
            items(plan.options.indices.toList(), key = { "opt$it" }) { i ->
                val o = plan.options[i]
                val wake = plan.optionWakes[i]
                val best = i == 0
                val (badge, badgeBg, badgeFg) = when {
                    best && o.cycles >= plan.targetCycles -> Triple("추천", Mint, DsrFg)
                    best -> Triple("최선", Mint, DsrFg)
                    o.cycles >= plan.targetCycles - 1 -> Triple("조금 부족", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> Triple("부족", MaterialTheme.colorScheme.surfaceVariant, Salmon)
                }
                Row(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(if (best) 1.5.dp else 1.dp, if (best) Mint else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(18.dp))
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text((if (plan.early) o.bedTime else wake).hm(), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(10.dp))
                    Muted((if (plan.early) "취침" else "기상") + " · ${o.cycles}주기 · ${minutesText(o.sleepMinutes)}")
                    Spacer(Modifier.weight(1f))
                    Text(badge, color = badgeFg, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(badgeBg).padding(horizontal = 12.dp, vertical = 8.dp))
                }
            }
        }

        // 5) 준비 시간: 10분 / 30분 단축 + 직접 조절
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text("준비 시간", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(settings.prepQuickMinutes to false, settings.prepShowerMinutes to true).forEach { (m, sh) ->
                        val on = prep == m
                        Text("${m}분", fontWeight = FontWeight.Bold,
                            color = if (on) OnLavender else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) Salmon else Color.Transparent)
                                .border(1.dp, if (on) Salmon else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(50))
                                .clickable { state.store.savePrepMinutes(morning, null); saveOverride(null, sh) }
                                .padding(horizontal = 20.dp, vertical = 14.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    fun setPrep(v: Int) { state.store.savePrepMinutes(morning, v.coerceIn(0, 120)); state.changed() }
                    CircleButton("−") { setPrep(prep - 5) }
                    Text("${prep}분", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    CircleButton("+") { setPrep(prep + 5) }
                }
                Spacer(Modifier.height(12.dp))
                Muted("잠드는 시간 ${settings.fallAsleepMinutes}분 · 1주기 ${settings.cycleMinutes}분 · 도보 ${settings.walkMinutes}분 + 여유 ${settings.bufferMinutes}분 기준")
            }
        }

        // 6) 기록
        item {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val d = planner.nextMorning(LocalDateTime.now())
                    val old = state.store.records().firstOrNull { it.date == d }
                    state.store.saveRecord((old ?: SleepRecord(d)).copy(bedTime = LocalDateTime.now().withSecond(0).withNano(0)))
                    state.changed()
                }) { Text("🌙 지금 잘게요") }
                OutlinedButton(onClick = {
                    val n = LocalDateTime.now().withSecond(0).withNano(0)
                    val d = n.toLocalDate()
                    val old = state.store.records().firstOrNull { it.date == d }
                    val todayRec = planner.recommend(d, d.minusDays(1))
                    val busId = old?.busId ?: todayRec.bus?.id?.takeIf { todayRec.plan == PlanType.BUS }
                    state.store.saveRecord((old ?: SleepRecord(d)).copy(wakeTime = n, busId = busId, shower = old?.shower ?: todayRec.shower))
                    state.changed()
                }) { Text("☀️ 일어났어요") }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun CircleButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.surfaceVariant, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun SleepNowCard(sn: com.yuchoi.sleeptime.logic.SleepNowPlan, now: LocalDateTime) {
    SectionCard("지금 누우면? (${sn.asleepAt.hm()} 잠듦 기준)") {
        sn.toTarget?.let { t ->
            Text("⏰ 기상 ${t.target.hm()}까지 ${if (t.aligned) "약 ${t.roundedCycles}" else "${t.cycles}"}주기 " +
                "(${minutesText(java.time.Duration.between(sn.asleepAt, t.target).toMinutes().toInt())})",
                fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Muted("기준: ${t.reason}")
            if (t.aligned) {
                Text("✅ 주기가 끝날 때쯤 깨서 개운할 거예요", color = MaterialTheme.colorScheme.primary)
            } else {
                Text("⚠️ ${t.fullCycles}주기 + ${t.remainderMinutes}분 → 깊은 잠 중에 깨요", color = MaterialTheme.colorScheme.error)
                Muted("· ${t.alignedWake.hm()}에 일어나면 딱 ${t.fullCycles}주기")
                Muted("· 또는 ${t.alignedBedTime.hm()}에 누우면 ${t.target.hm()} 기상이 딱 ${t.fullCycles}주기")
            }
            Spacer(Modifier.height(8.dp))
        }
        Muted("잠드는 데 걸리는 시간 후 90분 주기가 끝나는 시각에 깨는 게 개운해요")
        Spacer(Modifier.height(8.dp))
        sn.bestShower?.let { (o, b) ->
            Text("🚿 씻으면: ${o.wakeAt.hm()} 기상 (${o.cycles}주기 · ${minutesText(o.sleepMinutes)}) → ${b.label()}",
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        } ?: Text("🚿 씻으면: 주기에 맞춰 탈 수 있는 버스가 없어요", color = MaterialTheme.colorScheme.error)
        sn.bestQuick?.let { (o, b) ->
            Text("💨 안 씻으면: ${o.wakeAt.hm()} 기상 (${o.cycles}주기 · ${minutesText(o.sleepMinutes)}) → ${b.label()}",
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        } ?: Text("💨 안 씻으면: 주기에 맞춰 탈 수 있는 버스가 없어요", color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(8.dp))
        HorizontalDivider()
        Spacer(Modifier.height(6.dp))
        sn.options.forEach { o ->
            val best = o == sn.bestShower?.first || o == sn.bestQuick?.first
            Column(Modifier.padding(vertical = 3.dp)) {
                Text("${o.cycles}주기 · ${o.wakeAt.hm()} 기상 (${minutesText(o.sleepMinutes)})" + if (best) "  ⭐" else "",
                    fontWeight = if (best) FontWeight.Bold else FontWeight.Normal)
                Muted("  🚿 " + (o.showerBuses.takeIf { it.isNotEmpty() }?.joinToString(", ") { it.label() } ?: "탈 수 있는 버스 없음"))
                Muted("  💨 " + (o.quickBuses.takeIf { it.isNotEmpty() }?.joinToString(", ") { it.label() } ?: "탈 수 있는 버스 없음"))
            }
        }
    }
}

// ------------------------------------------------------------------ 요일

@Composable
private fun WeekScreen(state: AppState, rev: Int) {
    val context = LocalContext.current
    val defaults = remember(rev) { state.store.weekdayDefaults() }
    val buses = remember(rev) { state.store.buses() }
    val planner = remember(rev) { state.planner() }
    val settings = remember(rev) { state.store.settings() }
    val today = LocalDate.now()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Muted("요일마다 기본 기상시간과 그날 할 일을 정해두세요. 기상시간이 없는 날은 비워두면 지난주 기록으로 추정해요.") }
        items(DayOfWeek.entries.toList()) { day ->
            val w = defaults.getValue(day)
            val next = (1..7).map { today.plusDays(it.toLong()) }.first { it.dayOfWeek == day }
            val rec = planner.recommend(next, today)
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${day.ko()}요일", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        pickTime(context, w.wakeTime) { t -> state.store.saveWeekdayDefault(w.copy(wakeTime = t)); state.changed() }
                    }) { Text(w.wakeTime?.let { "기상 ${it.hm()}" } ?: "기상시간 없음") }
                    if (w.wakeTime != null) {
                        TextButton(onClick = { state.store.saveWeekdayDefault(w.copy(wakeTime = null)); state.changed() }) { Text("지우기") }
                    }
                }
                Spacer(Modifier.height(6.dp))
                PlanPicker(w.plan, w.busId, buses.filter { day in it.days }) { p, b ->
                    state.store.saveWeekdayDefault(w.copy(plan = p, busId = b)); state.changed()
                }
                Spacer(Modifier.height(4.dp))
                ShowerPicker(w.shower, settings.prepShowerMinutes, settings.prepQuickMinutes) { sh ->
                    state.store.saveWeekdayDefault(w.copy(shower = sh)); state.changed()
                }
                Spacer(Modifier.height(6.dp))
                HorizontalDivider()
                Spacer(Modifier.height(6.dp))
                Muted("다음 ${dayText(next)} 안내")
                RecommendationText(rec)
            }
        }
    }
}

// ------------------------------------------------------------------ 버스

@Composable
private fun BusScreen(state: AppState, rev: Int) {
    val context = LocalContext.current
    val buses = remember(rev) { state.store.buses() }
    val planner = remember(rev) { state.planner() }
    val today = LocalDate.now()
    var newTime by remember { mutableStateOf(LocalTime.of(7, 30)) }
    var newDest by remember { mutableStateOf(Destination.H1) }
    var newDays by remember { mutableStateOf(Bus.WEEKDAYS) }
    var memo by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Bus?>(null) }

    // 요일 그룹: 월요일 / 화~금 / 그 밖
    val groups = listOf(
        "월요일" to DayOfWeek.MONDAY,
        "화~금" to DayOfWeek.TUESDAY,
        "토·일" to DayOfWeek.SATURDAY,
    )

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Muted("셔틀Go 노선 카드에서 '공유 → Koala' 하면 이 시간표에 추가돼요. 언제 잘지는 이 시간표로 계산해요.")
        }
        groups.forEach { (title, rep) ->
            val list = buses.filter { rep in it.days || (rep == DayOfWeek.SATURDAY && DayOfWeek.SUNDAY in it.days) }
            if (list.isEmpty() && rep == DayOfWeek.SATURDAY) return@forEach
            val date = (1..7).map { today.plusDays(it.toLong()) }.first { it.dayOfWeek == rep }
            val prep = planner.leadMinutes(date, today)
            item {
                Text("$title 시간표", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp))
                Muted("기상→버스 ${minutesText(prep)} (${if (planner.showerOn(date)) "씻는 날" else "안 씻는 날"} 기준)")
            }
            if (list.isEmpty()) item { Muted("등록된 버스가 없어요") }
            items(list, key = { "$title-${it.id}" }) { b ->
                SectionCard {
                    Row(Modifier.clickable { editing = b }.alpha(if (b.excluded) 0.45f else 1f),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            if (b.excluded) Text("🚫 시간표에서 제외됨", color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                            Text("${b.time.hm()} 탑승 · ${b.destText()}행", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            Muted(
                                listOfNotNull(
                                    b.firstDeparture?.let { "${it.hm()} 노선" },
                                    b.stopName.takeIf { it.isNotEmpty() }?.let { st ->
                                        if (b.extraWalkMinutes > 0) "$st 탑승(도보 +${b.extraWalkMinutes}분)" else "$st 탑승"
                                    },
                                    b.arrivals.entries.sortedBy { it.key.ordinal }.takeIf { it.isNotEmpty() }
                                        ?.joinToString(" · ") { (d, t) -> "${d.label} ${t.hm()} 도착" },
                                    b.routeName.ifEmpty { b.memo }.takeIf { it.isNotEmpty() },
                                    daysText(b.days),
                                ).joinToString(" · ")
                            )
                            val wake = planner.boardBy(b).minusMinutes(prep.toLong())
                            Text("${wake.hm()} 기상 · ${planner.leaveHomeAt(b).hm()} 집 출발 · ${planner.bedTimeForBus(b, date, today).hm()} 취침",
                                color = MaterialTheme.colorScheme.primary)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Switch(checked = !b.excluded, onCheckedChange = { on ->
                                state.store.setExcluded(b.id, !on); state.changed()
                            })
                            Text(if (b.excluded) "제외" else "포함", fontSize = 11.sp)
                        }
                        IconButton(onClick = { state.store.deleteBus(b.id); state.changed() }) {
                            Icon(Icons.Filled.Delete, contentDescription = "삭제")
                        }
                    }
                }
            }
        }
        item {
            SectionCard("직접 추가") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickTime(context, newTime) { newTime = it } }) { Text("탑승 ${newTime.hm()}") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Destination.entries.filter { it != Destination.OTHER }.forEach { d ->
                        FilterChip(selected = newDest == d, onClick = { newDest = d }, label = { Text("${d.label}행") })
                    }
                }
                DaysPicker(newDays) { newDays = it }
                OutlinedTextField(memo, { memo = it }, label = { Text("메모 (노선 이름 등, 선택)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Button(enabled = newDays.isNotEmpty(), onClick = {
                    state.store.addBus(newTime, newDest, memo.trim(), newDays); memo = ""; state.changed()
                }) { Text("추가") }
            }
        }
    }

    editing?.let { e ->
        var bus by remember(e) { mutableStateOf(e) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("버스 수정") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (bus.routeName.isNotEmpty()) Text(bus.routeName, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = { pickTime(context, bus.time) { bus = bus.copy(time = it) } }) {
                        Text("탑승 ${bus.time.hm()}")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = {
                            pickTime(context, bus.firstDeparture ?: bus.time.minusMinutes(3)) { bus = bus.copy(firstDeparture = it) }
                        }) { Text(bus.firstDeparture?.let { "${it.hm()} 노선 (최초 출발)" } ?: "최초 출발 입력") }
                        if (bus.firstDeparture != null) TextButton(onClick = { bus = bus.copy(firstDeparture = null) }) { Text("지우기") }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Destination.entries.filter { it != Destination.OTHER }.forEach { d ->
                            FilterChip(selected = bus.destination == d, onClick = { bus = bus.copy(destination = d) }, label = { Text("${d.label}행") })
                        }
                    }
                    if (bus.stopName.isNotEmpty()) Text("탑승 정류장: ${bus.stopName}")
                    MinutesRow("기본 정류장보다 더 걷는 시간", bus.extraWalkMinutes, 1, 0, 30) { bus = bus.copy(extraWalkMinutes = it) }
                    Text("운행 요일")
                    DaysPicker(bus.days) { bus = bus.copy(days = it) }
                }
            },
            confirmButton = {
                TextButton(enabled = bus.days.isNotEmpty(), onClick = {
                    state.store.updateBus(bus); editing = null; state.changed()
                }) { Text("저장") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("취소") } },
        )
    }
}

// ------------------------------------------------------------------ 기록

@Composable
private fun LogScreen(state: AppState, rev: Int) {
    val context = LocalContext.current
    val records = remember(rev) { state.store.records() }
    val buses = remember(rev) { state.store.buses() }
    var editing by remember { mutableStateOf<SleepRecord?>(null) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Muted("날짜는 일어난 날 기준이에요")
                Spacer(Modifier.weight(1f))
                Button(onClick = {
                    val d = LocalDate.now()
                    editing = records.firstOrNull { it.date == d } ?: SleepRecord(d)
                }) { Text("오늘 기록") }
            }
        }
        if (records.isEmpty()) item { Muted("아직 기록이 없어요. 오늘 탭의 '지금 잘게요/일어났어요' 버튼을 써보세요.") }
        items(records, key = { it.date.toString() }) { r ->
            val bus = r.busId?.let { id -> buses.firstOrNull { it.id == id } }
            SectionCard {
                Row(Modifier.clickable { editing = r }, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(dayText(r.date), fontWeight = FontWeight.Bold)
                        Text("취침 ${r.bedTime?.let { "${it.dayOfMonth}일 ${it.hm()}" } ?: "-"}  ·  기상 ${r.wakeTime?.hm() ?: "-"}")
                        if (r.bedTime != null && r.wakeTime != null) {
                            Muted("수면 ${minutesText(java.time.Duration.between(r.bedTime, r.wakeTime).toMinutes().toInt().coerceAtLeast(0))}")
                        }
                        bus?.let { Muted("탄 버스 ${it.label()}") }
                        r.shower?.let { Muted(if (it) "🚿 씻음" else "💨 안 씻음") }
                    }
                    IconButton(onClick = { state.store.deleteRecord(r.date); state.changed() }) {
                        Icon(Icons.Filled.Delete, contentDescription = "삭제")
                    }
                }
            }
        }
    }

    editing?.let { e ->
        var rec by remember(e) { mutableStateOf(e) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("${dayText(rec.date)} 기록") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        pickTime(context, rec.bedTime?.toLocalTime() ?: LocalTime.of(23, 30)) { t ->
                            // 정오 이후 시각이면 전날 밤으로 간주
                            val day = if (t.hour >= 12) rec.date.minusDays(1) else rec.date
                            rec = rec.copy(bedTime = day.atTime(t))
                        }
                    }) { Text("취침 ${rec.bedTime?.hm() ?: "선택"}") }
                    OutlinedButton(onClick = {
                        pickTime(context, rec.wakeTime?.toLocalTime()) { t -> rec = rec.copy(wakeTime = rec.date.atTime(t)) }
                    }) { Text("기상 ${rec.wakeTime?.hm() ?: "선택"}") }
                    Text("아침에 씻었나요?")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = rec.shower == true, onClick = { rec = rec.copy(shower = true) }, label = { Text("🚿 씻음") })
                        FilterChip(selected = rec.shower == false, onClick = { rec = rec.copy(shower = false) }, label = { Text("💨 안 씻음") })
                    }
                    Text("탄 버스")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = rec.busId == null, onClick = { rec = rec.copy(busId = null) }, label = { Text("안 탐") })
                        buses.forEach { b ->
                            FilterChip(selected = rec.busId == b.id, onClick = { rec = rec.copy(busId = b.id) }, label = { Text(b.label()) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { state.store.saveRecord(rec); editing = null; state.changed() }) { Text("저장") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("취소") } },
        )
    }
}

// ------------------------------------------------------------------ 설정

@Composable
private fun MinutesRow(label: String, value: Int, step: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f))
        TextButton(onClick = { onChange((value - step).coerceAtLeast(min)) }) { Text("−", fontSize = 20.sp) }
        Text(minutesText(value), Modifier.width(90.dp), fontWeight = FontWeight.Bold)
        TextButton(onClick = { onChange((value + step).coerceAtMost(max)) }) { Text("+", fontSize = 20.sp) }
    }
}

@Composable
private fun SettingsScreen(state: AppState, rev: Int) {
    val s = remember(rev) { state.store.settings() }
    var showDiag by remember { mutableStateOf(false) }
    fun save(n: com.yuchoi.sleeptime.data.Settings) { state.store.saveSettings(n); state.changed() }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SectionCard("수면") {
                MinutesRow("목표 수면시간", s.targetSleepMinutes, 15, 240, 720) { save(s.copy(targetSleepMinutes = it)) }
                MinutesRow("잠드는 데 걸리는 시간", s.fallAsleepMinutes, 5, 0, 90) { save(s.copy(fallAsleepMinutes = it)) }
                MinutesRow("수면 주기 길이", s.cycleMinutes, 5, 70, 120) { save(s.copy(cycleMinutes = it)) }
                MinutesRow("준비시간 · 씻는 날", s.prepShowerMinutes, 5, 0, 120) { save(s.copy(prepShowerMinutes = it)) }
                MinutesRow("준비시간 · 안 씻는 날", s.prepQuickMinutes, 5, 0, 120) { save(s.copy(prepQuickMinutes = it)) }
                MinutesRow("집→${s.stopName} 도보", s.walkMinutes, 1, 0, 60) { save(s.copy(walkMinutes = it)) }
                MinutesRow("정류장 도착 여유", s.bufferMinutes, 1, 0, 30) { save(s.copy(bufferMinutes = it)) }
                Muted("기상→버스 출발 = 준비 + 도보 + 여유 → 씻으면 ${minutesText(s.prepShowerMinutes + s.walkMinutes + s.bufferMinutes)}, " +
                    "안 씻으면 ${minutesText(s.prepQuickMinutes + s.walkMinutes + s.bufferMinutes)}. " +
                    "지난주에 '탄 버스'가 기록된 날이 있으면 실제 기록(중앙값)을 우선 사용해요.")
            }
        }
        item {
            SectionCard("앱 업데이트") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("실행 시 새 버전 자동 다운로드", Modifier.weight(1f))
                    Switch(checked = s.autoUpdate, onCheckedChange = { save(s.copy(autoUpdate = it)) })
                }
                Muted("현재 버전 ${BuildConfig.VERSION_NAME} · github.com/${BuildConfig.UPDATE_REPO}")
            }
        }
        item {
            SectionCard("셔틀Go 공유 진단") {
                val raw = state.store.lastShareRaw
                if (raw == null) Muted("아직 공유 받은 내용이 없어요")
                else {
                    Muted("마지막으로 받은 공유 내용을 분석해요")
                    OutlinedButton(onClick = { showDiag = true }) { Text("마지막 공유 진단 보기") }
                    if (showDiag) ShareDiagnosisDialog(raw, "마지막 공유 진단") { showDiag = false }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ 업데이트 배너

private sealed interface UpdateUi {
    data object Idle : UpdateUi
    data class Downloading(val release: ReleaseInfo) : UpdateUi
    data class Ready(val release: ReleaseInfo, val file: File) : UpdateUi
    data class Failed(val msg: String) : UpdateUi
}

@Composable
private fun UpdateBanner(state: AppState, resumeTick: Int) {
    val context = LocalContext.current
    // resumeTick 이 바뀌면(설치 권한 화면에서 돌아오면) 버튼 문구를 다시 계산
    val canInstall = remember(resumeTick) { Updater.canInstall(context) }
    var ui by remember { mutableStateOf<UpdateUi>(UpdateUi.Idle) }
    var progress by remember { mutableFloatStateOf(0f) }
    var checked by remember { mutableStateOf(false) }
    var dismissed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (checked || !state.store.settings().autoUpdate) return@LaunchedEffect
        checked = true
        val rel = runCatching { Updater.checkLatest() }.getOrNull() ?: return@LaunchedEffect
        if (!Updater.isNewer(rel.version)) return@LaunchedEffect
        val existing = Updater.apkFile(context, rel)
        if (existing.exists() && existing.length() > 0) {
            ui = UpdateUi.Ready(rel, existing)
            return@LaunchedEffect
        }
        ui = UpdateUi.Downloading(rel)
        ui = runCatching { Updater.download(context, rel) { progress = it } }
            .fold({ UpdateUi.Ready(rel, it) }, { UpdateUi.Failed(it.message ?: "다운로드 실패") })
    }

    val cur = ui
    if (dismissed || cur is UpdateUi.Idle) return
    Card(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(12.dp)) {
            when (cur) {
                is UpdateUi.Downloading -> {
                    Text("새 버전 ${cur.release.version} 다운로드 중…")
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }
                is UpdateUi.Ready -> {
                    Text("새 버전 ${cur.release.version} 준비 완료", fontWeight = FontWeight.Bold)
                    if (cur.release.notes.isNotBlank()) Muted(cur.release.notes.take(200))
                    Row {
                        Button(onClick = {
                            if (Updater.canInstall(context)) Updater.install(context, cur.file)
                            else Updater.openInstallPermissionSettings(context)
                        }) { Text(if (canInstall) "지금 설치" else "설치 권한 허용하기") }
                        TextButton(onClick = { dismissed = true }) { Text("나중에") }
                    }
                }
                is UpdateUi.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("업데이트 실패: ${cur.msg}", Modifier.weight(1f))
                    TextButton(onClick = { dismissed = true }) { Text("닫기") }
                }
                UpdateUi.Idle -> Unit
            }
        }
    }
}

// ------------------------------------------------------------------ 셔틀Go 공유 받기

/** 공유 받은 문자열을 그대로 분석해서 보여주고 복사할 수 있게 */
@Composable
private fun ShareDiagnosisDialog(text: String, title: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val report = remember(text) { ShareParser.diagnose(text) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                Muted("셔틀Go 노선 카드의 '공유'로 보냈는데도 안 되면 '진단 복사'를 눌러 개발자에게 보내주세요.")
                Spacer(Modifier.height(8.dp))
                Text(report, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Koala 공유 진단", report))
                Toast.makeText(context, "진단 내용을 복사했어요", Toast.LENGTH_SHORT).show()
            }) { Text("진단 복사") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("닫기") } },
    )
}

@Composable
private fun DaysPicker(days: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected = days == setOf(DayOfWeek.MONDAY), onClick = { onChange(setOf(DayOfWeek.MONDAY)) }, label = { Text("월") })
        FilterChip(selected = days == Bus.TUE_FRI, onClick = { onChange(Bus.TUE_FRI) }, label = { Text("화~금") })
        FilterChip(selected = days == Bus.WEEKDAYS, onClick = { onChange(Bus.WEEKDAYS) }, label = { Text("월~금") })
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        DayOfWeek.entries.forEach { d ->
            FilterChip(
                selected = d in days,
                onClick = { onChange(if (d in days) days - d else days + d) },
                label = { Text(d.ko()) },
            )
        }
    }
}

fun daysText(days: Set<DayOfWeek>): String = when (days) {
    Bus.WEEKDAYS -> "월~금"
    Bus.TUE_FRI -> "화~금"
    DayOfWeek.entries.toSet() -> "매일"
    else -> days.sortedBy { it.value }.joinToString("·") { it.ko() }
}

/**
 * 셔틀Go 공유 = 버스 시간표 전달. 스케줄(내일 탈 버스)은 잡지 않고 시간표에만 추가한다.
 * 스케줄은 저장된 시간표로 앱이 계산.
 */
@Composable
private fun ShareImportDialog(state: AppState, text: String, onDone: () -> Unit) {
    val trip = remember(text) {
        state.store.lastShareRaw = text
        runCatching { ShareParser.parse(text) }.getOrNull()
    }
    if (trip == null) {
        ShareDiagnosisDialog(text, title = "셔틀 정보를 못 읽었어요", onDismiss = onDone)
        return
    }

    val context = LocalContext.current
    val settings = remember { state.store.settings() }
    // 노선별 '최초 출발 → 우리 정류장' 학습값
    val learnedOffset = remember { state.store.routeOffset(trip.routeName) }
    // 탑승: 공유의 '탑승' 시각 > 최초 출발 + 학습값(기본 3분) > 집 출발 + 도보
    val boarding = trip.boarding
        ?: trip.firstDeparture?.plusMinutes((learnedOffset ?: 3).toLong())
        ?: trip.leaveAt!!.plusMinutes(settings.walkMinutes.toLong())
    var firstDep by remember {
        mutableStateOf(trip.firstDeparture ?: learnedOffset?.let { boarding.minusMinutes(it.toLong()) })
    }
    val existing = remember { state.store.findSharedBus(trip.routeName, firstDep, boarding) }
    var days by remember { mutableStateOf(existing?.days ?: Bus.WEEKDAYS) }
    var saved by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDone,
        title = {
            Text(
                when {
                    saved -> "🐨 시간표에 저장했어요"
                    existing != null -> "🚌 시간표의 버스를 갱신할까요?"
                    else -> "🚌 버스 시간표에 추가할까요?"
                }
            )
        },
        text = {
            Column(
                Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(trip.routeName, fontWeight = FontWeight.Bold)
                Text("${trip.destination.label}행" + (trip.destinationName?.let { " ($it)" } ?: ""))
                Muted("${trip.stopName ?: settings.stopName} 탑승 ${boarding.hm()}" +
                    (trip.arriveAt?.let { " · ${it.hm()} 도착" } ?: ""))
                if (!saved) {
                    Spacer(Modifier.height(4.dp))
                    Text("운행 요일")
                    DaysPicker(days) { days = it }
                    Spacer(Modifier.height(4.dp))
                    Text("노선 최초 출발 시각")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = {
                            pickTime(context, firstDep ?: boarding.minusMinutes(3)) { firstDep = it }
                        }) { Text(firstDep?.let { "${it.hm()} 노선" } ?: "입력 (선택)") }
                        if (firstDep != null) TextButton(onClick = { firstDep = null }) { Text("지우기") }
                    }
                    Muted(
                        when {
                            trip.firstDeparture != null -> "공유 내용에서 읽었어요"
                            firstDep != null -> "지난번 이 노선 기록으로 추정했어요 (탑승 ${learnedOffset}분 전)"
                            else -> "셔틀Go 카드의 'OO:OO 노선' 시각. 출발지가 가까운 노선은 이 시각 기준으로 일찍 나가도록 안내해요"
                        }
                    )
                    Muted("공유한 버스는 시간표에만 저장돼요. 언제 잘지는 저장된 시간표 전체로 계산해요.")
                } else {
                    Muted("${daysText(days)} 운행 · 시간표 ${state.store.buses().size}대")
                    HorizontalDivider()
                    // 저장된 시간표 기준 안내
                    val p = state.planner()
                    val sn = p.sleepNowPlan(LocalDateTime.now())
                    val n = p.busesOn(sn.morning).size
                    Text("${dayText(sn.morning)} 운행 버스 ${n}대 기준", fontWeight = FontWeight.Bold)
                    if (n == 0) Muted("이날은 시간표에 운행 버스가 없어요")
                    sn.bestShower?.let { (o, b) ->
                        Text("🚿 씻으면: ${o.wakeAt.hm()} 기상(${o.cycles}주기) → ${b.label()} (${p.leaveHomeAt(b).hm()} 집 출발)")
                    }
                    sn.bestQuick?.let { (o, b) ->
                        Text("💨 안 씻으면: ${o.wakeAt.hm()} 기상(${o.cycles}주기) → ${b.label()} (${p.leaveHomeAt(b).hm()} 집 출발)")
                    }
                    if (n > 0 && sn.bestShower == null && sn.bestQuick == null) {
                        Muted("지금 누우면 주기에 맞춰 탈 수 있는 버스가 없어요")
                    }
                }
            }
        },
        confirmButton = {
            if (!saved) {
                TextButton(enabled = days.isNotEmpty(), onClick = {
                    val fd = firstDep
                    state.store.upsertSharedBus(trip.routeName, fd, boarding, trip.destination, days)
                    if (fd != null && (trip.boarding != null || trip.leaveAt != null)) {
                        val off = java.time.Duration.between(fd, boarding).toMinutes().toInt()
                        if (off in 0..120) state.store.saveRouteOffset(trip.routeName, off)
                    }
                    state.changed()
                    saved = true
                }) { Text(if (existing != null) "갱신" else "시간표에 추가") }
            } else {
                TextButton(onClick = onDone) { Text("확인") }
            }
        },
        dismissButton = { if (!saved) TextButton(onClick = onDone) { Text("취소") } },
    )
}
