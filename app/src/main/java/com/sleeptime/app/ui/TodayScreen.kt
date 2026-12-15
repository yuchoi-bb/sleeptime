package com.sleeptime.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sleeptime.app.data.Bus
import com.sleeptime.app.data.Destination
import com.sleeptime.app.data.Prefs
import com.sleeptime.app.data.Timetable
import com.sleeptime.app.domain.CYCLE_MIN
import com.sleeptime.app.domain.FALL_ASLEEP_MIN
import com.sleeptime.app.domain.Plan
import com.sleeptime.app.domain.SleepCalculator
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val HM = DateTimeFormatter.ofPattern("HH:mm")
private fun LocalDateTime.hm() = format(HM)

private fun dur(min: Long): String {
    val h = min / 60
    val m = min % 60
    return when {
        h > 0 && m > 0 -> "${h}시간 ${m}분"
        h > 0 -> "${h}시간"
        else -> "${m}분"
    }
}

@Composable
fun TodayScreen(prefs: Prefs) {
    var now by remember { mutableStateOf(LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)
        }
    }
    var busId by remember { mutableStateOf(prefs.busId ?: Timetable[4].id) }
    var prep by remember { mutableIntStateOf(prefs.prepMinutes) }
    val bus = Timetable.firstOrNull { it.id == busId } ?: Timetable[4]
    val plan = remember(now, bus, prep) { SleepCalculator.plan(now, bus.time, prep) }

    MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Bg)) {
        Surface(color = C.Bg, contentColor = C.Ink, modifier = Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 16.dp)
            ) {
                Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("오늘", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Text("지금 ${now.hm()}", color = C.Mute, fontSize = 15.sp, modifier = Modifier.align(Alignment.CenterVertically))
                }
                Label("내일 탈 출근 버스")
                BusRow(selectedId = bus.id) { busId = it.id; prefs.busId = it.id }
                Text(
                    "← 밀어서 다른 버스 보기",
                    color = C.Mute, fontSize = 12.sp,
                    modifier = Modifier.padding(start = 20.dp, top = 4.dp)
                )
                Hero(plan, bus, prep, Modifier.padding(horizontal = 16.dp, vertical = 16.dp))
                if (plan.cycles > 0) {
                    Timeline(plan, now, Modifier.padding(horizontal = 16.dp))
                    Label("다른 선택")
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        plan.options.forEachIndexed { i, o ->
                            OptionRow(
                                time = if (plan.sleepNow) o.wake.hm() else o.bedtime.hm(),
                                caption = (if (plan.sleepNow) "기상 · " else "취침 · ") + "${o.cycles}주기 · ${dur(o.sleepMinutes)}",
                                tag = when {
                                    i == 0 -> "추천"
                                    o.cycles >= 5 -> "충분"
                                    o.cycles == 4 -> "조금 부족"
                                    else -> "부족"
                                },
                                best = i == 0,
                            )
                        }
                    }
                }
                Label("준비 시간")
                PrepRow(prep) { prep = it; prefs.prepMinutes = it }
                Text(
                    "잠드는 시간 ${FALL_ASLEEP_MIN}분 · 1주기 ${CYCLE_MIN}분 기준",
                    color = C.Mute, fontSize = 13.sp,
                    modifier = Modifier.padding(start = 20.dp, top = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, color = C.Mute, fontSize = 14.sp, modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 8.dp))
}

@Composable
private fun DestBadge(d: Destination) {
    Text(
        "${d.label}행",
        color = destInk(d), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
        modifier = Modifier
            .clip(CircleShape)
            .background(destBg(d))
            .padding(horizontal = 8.dp, vertical = 1.dp)
    )
}

@Composable
private fun BusRow(selectedId: String, onPick: (Bus) -> Unit) {
    val start = Timetable.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = start)
    LazyRow(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(Timetable, key = { _, b -> b.id }) { _, b ->
            val sel = b.id == selectedId
            Column(
                Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (sel) C.Acc else C.Card)
                    .border(1.dp, if (sel) C.Acc else C.Line, RoundedCornerShape(18.dp))
                    .clickable { onPick(b) }
                    .widthIn(min = 88.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(b.time.format(HM), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = if (sel) C.Bg else C.Ink)
                DestBadge(b.destination)
            }
        }
    }
}

@Composable
private fun Hero(plan: Plan, bus: Bus, prep: Int, modifier: Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(C.Acc)
            .padding(20.dp)
    ) {
        val ink = C.Bg
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(bus.time.format(HM), color = ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            DestBadge(bus.destination)
            Text(if (plan.sleepNow) "버스 · 지금 자면" else "버스 · 추천", color = ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Spacer(Modifier.height(6.dp))
        when {
            plan.cycles == 0 -> {
                Text("1주기도 어려워요", color = ink, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 40.sp)
                Text(
                    "${plan.wakeBy.hm()}에 일어나야 해서 ${dur(maxOf(0, plan.availableMinutes))}밖에 못 자요.",
                    color = ink, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp)
                )
            }
            plan.sleepNow -> {
                Text("${plan.cycles}주기 · ${plan.wake.hm()} 기상", color = ink, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 42.sp)
                val spare = Duration.between(plan.wake, plan.busAt).toMinutes()
                Text("${dur(plan.cycles * CYCLE_MIN)} 수면 · 버스까지 ${dur(spare)} 여유", color = ink, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(plan.deadline.hm()) }
                        append("까지만 누우면 ${plan.cycles}주기를 지킬 수 있어요.")
                    },
                    color = ink, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp)
                )
            }
            else -> {
                Text("${plan.bedtime.hm()}에 누우세요", color = ink, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 42.sp)
                Text(
                    "${plan.cycles}주기 · ${dur(plan.cycles * CYCLE_MIN)} 자고 ${plan.wake.hm()} 기상 (준비 ${prep}분)",
                    color = ink, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun Timeline(plan: Plan, now: LocalDateTime, modifier: Modifier) {
    val start = if (plan.sleepNow) now else plan.bedtime
    val spare = Duration.between(plan.wake, plan.wakeBy).toMinutes().coerceAtLeast(0)
    val total = (FALL_ASLEEP_MIN + plan.cycles * CYCLE_MIN + spare).toFloat()
    Column(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(C.Card)
        ) {
            Seg(FALL_ASLEEP_MIN / total, C.Line, "")
            repeat(plan.cycles) { Seg(CYCLE_MIN / total, C.Cycle, "${it + 1}") }
            if (spare > 0) Seg(spare / total, C.Spare, "")
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text((if (plan.sleepNow) "지금 " else "취침 ") + start.hm(), color = C.Mute, fontSize = 13.sp)
            Text("기상 ${plan.wakeBy.hm()} 전", color = C.Mute, fontSize = 13.sp)
        }
    }
}

@Composable
private fun RowScope.Seg(weight: Float, color: Color, text: String) {
    Box(
        Modifier
            .weight(weight)
            .fillMaxHeight()
            .padding(end = 2.dp)
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        if (text.isNotEmpty()) Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun OptionRow(time: String, caption: String, tag: String, best: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(C.Card)
            .border(1.dp, if (best) C.Ok else C.Line, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(time, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Text(caption, color = C.Mute, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(
            tag,
            fontSize = 13.sp,
            color = if (best) C.Bg else if (tag == "부족") C.Wake else C.Mute,
            fontWeight = if (best) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier
                .clip(CircleShape)
                .background(if (best) C.Ok else C.Spare)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun PrepRow(prep: Int, onChange: (Int) -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(10, 30).forEach { p ->
            val on = prep == p
            OutlinedButton(
                onClick = { onChange(p) },
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (on) C.Wake else C.Card,
                    contentColor = if (on) C.Bg else C.Ink
                ),
                border = BorderStroke(1.dp, if (on) C.Wake else C.Line),
                contentPadding = PaddingValues(horizontal = 14.dp)
            ) { Text("${p}분", fontWeight = if (on) FontWeight.Bold else FontWeight.Normal) }
        }
        Spacer(Modifier.width(4.dp))
        RoundBtn("−") { onChange((prep - 5).coerceAtLeast(5)) }
        Text("${prep}분", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        RoundBtn("+") { onChange((prep + 5).coerceAtMost(120)) }
    }
}

@Composable
private fun RoundBtn(text: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = CircleShape,
        colors = ButtonDefaults.outlinedButtonColors(containerColor = C.Card, contentColor = C.Ink),
        border = BorderStroke(1.dp, C.Line),
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.size(44.dp)
    ) { Text(text, fontSize = 18.sp) }
}
