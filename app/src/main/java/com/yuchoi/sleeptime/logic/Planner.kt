package com.yuchoi.sleeptime.logic

import com.yuchoi.sleeptime.data.Bus
import com.yuchoi.sleeptime.data.DayOverride
import com.yuchoi.sleeptime.data.PlanType
import com.yuchoi.sleeptime.data.Settings
import com.yuchoi.sleeptime.data.SleepRecord
import com.yuchoi.sleeptime.data.WeekdayDefault
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

fun LocalTime.hm(): String = format(DateTimeFormatter.ofPattern("HH:mm"))
fun LocalDateTime.hm(): String = toLocalTime().hm()
fun DayOfWeek.ko(): String = "월화수목금토일"[value - 1].toString()
fun Bus.destText(): String = servedDestinations.joinToString("·") { it.label }
fun Bus.label(): String = firstDeparture?.let { "${it.hm()}노선 ${destText()}" } ?: "${time.hm()} ${destText()}"
fun minutesText(m: Int): String {
    val h = m / 60
    val mm = m % 60
    return when {
        h == 0 -> "${mm}분"
        mm == 0 -> "${h}시간"
        else -> "${h}시간 ${mm}분"
    }
}

/** 지난주(최근 7일) 기록으로 계산한 통계 */
data class WeekStats(
    val recordCount: Int,
    val avgSleepMinutes: Int?,
    /** 씻는 날 실제 기상→버스 출발 중앙값 */
    val leadShower: Int?,
    /** 안 씻는 날 실제 기상→버스 출발 중앙값 */
    val leadQuick: Int?,
    val avgWake: LocalTime?,
    val wakeByWeekday: Map<DayOfWeek, LocalTime>,
)

/** 특정 날짜(아침)에 대한 추천 */
data class DayRecommendation(
    val date: LocalDate,
    val plan: PlanType,
    val bus: Bus?,
    val wakeTime: LocalTime?,
    val wakeReason: String,
    val bedTime: LocalDateTime?,
    val isOverride: Boolean,
    val shower: Boolean,
    /** 기상 → 버스 출발까지(분) */
    val leadMinutes: Int,
    /** 권장 취침을 놓쳤을 때 다음 권장 취침(주기 끝에 깨는 시각) */
    val nextBedOptions: List<BedOption> = emptyList(),
    /** 권장 취침으로 잘 수 있는 시간(분, 잠드는 시간 제외) */
    val sleepMinutes: Int? = null,
)

/** 취침 후보: 이때 누우면 n주기(sleepMinutes) 자고 기상 */
data class BedOption(val cycles: Int, val bedTime: LocalDateTime, val sleepMinutes: Int)

/** "지금 자면?" 안내 */
data class NowGuidance(
    val now: LocalDateTime,
    val wakeAt: LocalDateTime,
    val catchableBus: Bus?,
    val catchableBusWithDest: Map<String, Bus>,
    val morning: DayRecommendation,
    /** 계획된 버스(있다면) 기준 여유 시간(분). 음수면 부족 */
    val spareForPlannedBus: Int?,
    val headline: String,
    val detail: String,
)

/** "지금 누우면" n 주기 후 기상 옵션 */
data class CycleOption(
    val cycles: Int,
    val wakeAt: LocalDateTime,
    val sleepMinutes: Int,
    /** 씻고 나가도 탈 수 있는 버스 (빠른 순) */
    val showerBuses: List<Bus>,
    /** 안 씻고 나가면 탈 수 있는 버스 (빠른 순) */
    val quickBuses: List<Bus>,
)

/** 지금 자면 계획된 기상시간까지 몇 주기인지 */
data class CyclesToWake(
    val target: LocalDateTime,
    val reason: String,
    /** 예: 4.7 */
    val cycles: Double,
    val fullCycles: Int,
    /** 마지막 주기에서 몇 분 지난 시점에 깨는지 */
    val remainderMinutes: Int,
    /** 주기 끝 근처(±10분)에 깨면 true */
    val aligned: Boolean,
    /** 반올림한 주기 수 (aligned 일 때 표시용) */
    val roundedCycles: Int,
    /** 주기를 맞추려면: 이 시각에 일어나기 (fullCycles 주기) */
    val alignedWake: LocalDateTime,
    /** 주기를 맞추려면: 이 시각에 눕기 (같은 기상시간, fullCycles 주기) */
    val alignedBedTime: LocalDateTime,
)

/** 오늘 탭: 특정 버스를 기준으로 '지금 자면 몇 주기' 계산 결과 */
data class BusSleepPlan(
    val bus: Bus,
    val morning: LocalDate,
    val prepMinutes: Int,
    /** 이 버스를 타려면 늦어도 일어나야 하는 시각 */
    val latestWake: LocalDateTime,
    /** 잠드는 시각(지금+잠드는 시간, 이른 시간대면 권장 기준) */
    val asleepAt: LocalDateTime,
    /** 아직 이른 시간(목표 주기보다 여유가 많음) → '오늘 밤' 기준 안내 */
    val early: Boolean,
    /** 추천 주기 수. 0 이면 주기를 맞출 수 없음 */
    val cycles: Int,
    val wakeAt: LocalDateTime?,
    val sleepMinutes: Int,
    /** 기상 → 버스까지(분) */
    val minutesToBus: Int?,
    /** 이 시각까지만 누우면 cycles 주기를 지킬 수 있음 */
    val latestBedForCycles: LocalDateTime?,
    val targetCycles: Int,
    /** 다른 선택: 주기 수 내림차순 (첫 번째가 추천) */
    val options: List<BedOption>,
    val optionWakes: List<LocalDateTime>,
)

data class SleepNowPlan(
    val now: LocalDateTime,
    val asleepAt: LocalDateTime,
    val morning: LocalDate,
    val options: List<CycleOption>,
    /** 씻는 경우: 버스를 탈 수 있으면서 가장 많이 잘 수 있는 기상 + 그때 탈 첫 버스 */
    val bestShower: Pair<CycleOption, Bus>?,
    /** 안 씻는 경우 */
    val bestQuick: Pair<CycleOption, Bus>?,
    /** 계획된 기상시간까지 주기 수 (기상시간을 알 수 없으면 null) */
    val toTarget: CyclesToWake?,
)

class Planner(
    private val buses: List<Bus>,
    private val weekdays: Map<DayOfWeek, WeekdayDefault>,
    private val overrides: Map<LocalDate, DayOverride>,
    private val records: List<SleepRecord>,
    private val settings: Settings,
) {
    /** 시간표에서 제외한 버스는 스케줄 계산에 쓰지 않는다 */
    private val sortedBuses = buses.filterNot { it.excluded }.sortedBy { it.time }

    /** 그날(아침) 운행하는 버스만 — 저장된 시간표 기준 */
    fun busesOn(date: LocalDate): List<Bus> = sortedBuses.filter { date.dayOfWeek in it.days }

    fun stats(today: LocalDate): WeekStats {
        val from = today.minusDays(7)
        val week = records.filter { !it.date.isBefore(from) && it.date.isBefore(today.plusDays(1)) }

        val sleeps = week.mapNotNull { r ->
            val b = r.bedTime ?: return@mapNotNull null
            val w = r.wakeTime ?: return@mapNotNull null
            Duration.between(b, w).toMinutes().toInt().takeIf { it in 120..960 }
        }

        fun leads(shower: Boolean) = week.filter { it.shower == shower }.mapNotNull { r ->
            val w = r.wakeTime ?: return@mapNotNull null
            val bus = r.busId?.let { id -> buses.firstOrNull { it.id == id } } ?: return@mapNotNull null
            Duration.between(w.toLocalTime(), boardBy(bus)).toMinutes().toInt().takeIf { it in 5..180 }
        }

        val wakes = week.mapNotNull { it.wakeTime }
        val byDay = wakes.groupBy { it.dayOfWeek }.mapValues { (_, v) -> avgTime(v.map { it.toLocalTime() }) }

        return WeekStats(
            recordCount = week.size,
            avgSleepMinutes = sleeps.takeIf { it.isNotEmpty() }?.average()?.toInt(),
            leadShower = median(leads(true)),
            leadQuick = median(leads(false)),
            avgWake = wakes.takeIf { it.isNotEmpty() }?.let { avgTime(it.map { w -> w.toLocalTime() }) },
            wakeByWeekday = byDay,
        )
    }

    /** 정류장까지 이동 + 대기 여유(분) */
    val walkAndBuffer: Int get() = settings.walkMinutes + settings.bufferMinutes

    /** 그날 아침에 씻는지: 날짜 선택 > 요일 기본값 */
    fun showerOn(date: LocalDate): Boolean =
        overrides[date]?.shower ?: weekdays[date.dayOfWeek]?.shower ?: true

    /** 준비시간(분): 씻으면 30, 안 씻으면 10 (설정값) */
    fun prepFor(shower: Boolean): Int = if (shower) settings.prepShowerMinutes else settings.prepQuickMinutes

    /**
     * 기상 → 버스 출발까지 필요한 총 시간(분) = 준비(씻기 여부) + 도보 + 여유.
     * 지난주에 같은 조건(씻음/안 씻음)으로 '탄 버스'가 기록된 날이 있으면 실제 기록 중앙값을 우선 사용.
     */
    fun leadMinutes(date: LocalDate, today: LocalDate = date.minusDays(1)): Int {
        val shower = showerOn(date)
        val st = stats(today)
        val learned = if (shower) st.leadShower else st.leadQuick
        return learned ?: (prepFor(shower) + walkAndBuffer)
    }

    /** 씻기 여부별 기상→버스 출발(분). 지난주 같은 조건 기록이 있으면 그 값 */
    fun leadFor(shower: Boolean, today: LocalDate): Int {
        val st = stats(today)
        return (if (shower) st.leadShower else st.leadQuick) ?: (prepFor(shower) + walkAndBuffer)
    }

    val targetCycles: Int get() = maxOf(1, Math.round(settings.targetSleepMinutes.toDouble() / settings.cycleMinutes).toInt())

    /** 이 버스를 타려면 늦어도 일어나야 하는 시각 */
    fun latestWakeFor(bus: Bus, morning: LocalDate, prepMinutes: Int): LocalDateTime =
        morning.atTime(boardBy(bus)).minusMinutes((prepMinutes + walkAndBuffer).toLong())

    /**
     * 오늘 탭 계산. 지금 누우면(잠드는 시간 후) 버스를 놓치지 않는 가장 많은 주기와 기상 시각.
     * 아직 이른 시간(목표 주기보다 시간이 남음)이면 '늦어도 일어날 시각' 기준으로 목표 주기 취침 시각을 안내.
     */
    fun busSleepPlan(now: LocalDateTime, bus: Bus, prepMinutes: Int, maxCycles: Int = 6): BusSleepPlan {
        val morning = nextMorning(now)
        val c = settings.cycleMinutes.toLong()
        val fall = settings.fallAsleepMinutes.toLong()
        val latestWake = latestWakeFor(bus, morning, prepMinutes)
        val asleepNow = now.plusMinutes(fall)
        val avail = Duration.between(asleepNow, latestWake).toMinutes()
        val possible = if (avail < 0) 0 else minOf(maxCycles.toLong(), avail / c).toInt()
        val target = targetCycles
        val early = possible > target
        val n = if (early) target else possible
        val asleep = if (early) latestWake.minusMinutes(n * c) else asleepNow
        val wake = if (n > 0) asleep.plusMinutes(n * c) else null
        val options = if (n == 0) emptyList() else (n downTo maxOf(1, n - 2)).map { k ->
            val w = if (early) latestWake else asleepNow.plusMinutes(k * c)
            BedOption(k, w.minusMinutes(k * c + fall), (k * c).toInt())
        }
        val optionWakes = options.map { it.bedTime.plusMinutes(it.cycles * c + fall) }
        return BusSleepPlan(
            bus = bus, morning = morning, prepMinutes = prepMinutes, latestWake = latestWake,
            asleepAt = asleep, early = early, cycles = n, wakeAt = wake, sleepMinutes = (n * c).toInt(),
            minutesToBus = wake?.let { Duration.between(it, morning.atTime(bus.time)).toMinutes().toInt() },
            latestBedForCycles = if (n > 0) latestWake.minusMinutes(n * c + fall) else null,
            targetCycles = target, options = options, optionWakes = optionWakes,
        )
    }

    /**
     * 지금 누우면: 잠드는 시간(15분) 후부터 주기(90분) 단위로 깨는 시각을 계산하고,
     * 각 기상 시각에 씻음/안 씻음으로 탈 수 있는 버스를 찾는다.
     */
    fun sleepNowPlan(now: LocalDateTime, cycleRange: IntRange = 3..6): SleepNowPlan {
        val today = now.toLocalDate()
        val morning = nextMorning(now)
        val asleep = now.plusMinutes(settings.fallAsleepMinutes.toLong())
        val leadS = leadFor(true, today)
        val leadQ = leadFor(false, today)
        val options = cycleRange.map { n ->
            val sleep = n * settings.cycleMinutes
            val wake = asleep.plusMinutes(sleep.toLong())
            fun catchable(lead: Int): List<Bus> {
                if (wake.toLocalDate() != morning) return emptyList()
                val ready = wake.plusMinutes(lead.toLong())
                if (ready.toLocalDate() != morning) return emptyList()
                return busesOn(morning).filter { !boardBy(it).isBefore(ready.toLocalTime()) }
            }
            CycleOption(n, wake, sleep, catchable(leadS), catchable(leadQ))
        }
        fun best(pick: (CycleOption) -> List<Bus>) =
            options.filter { pick(it).isNotEmpty() }.maxByOrNull { it.cycles }?.let { it to pick(it).first() }
        val rec = recommend(morning, today)
        val toTarget = rec.wakeTime?.let { w ->
            cyclesToWake(asleep, morning.atTime(w), rec.wakeReason.ifEmpty { "계획된 기상시간" })
        }
        return SleepNowPlan(now, asleep, morning, options, best { it.showerBuses }, best { it.quickBuses }, toTarget)
    }

    fun cyclesToWake(asleep: LocalDateTime, target: LocalDateTime, reason: String): CyclesToWake? {
        val mins = Duration.between(asleep, target).toMinutes().toInt()
        if (mins <= 0) return null
        val c = settings.cycleMinutes
        val full = mins / c
        val rem = mins % c
        val aligned = rem <= 10 || rem >= c - 10
        val rounded = if (rem >= c - 10) full + 1 else full
        return CyclesToWake(
            target = target,
            reason = reason,
            cycles = Math.round(mins * 10.0 / c) / 10.0,
            fullCycles = full,
            remainderMinutes = rem,
            aligned = aligned,
            roundedCycles = rounded,
            alignedWake = asleep.plusMinutes(full.toLong() * c),
            alignedBedTime = target.minusMinutes(full.toLong() * c + settings.fallAsleepMinutes),
        )
    }

    fun cyclesText(t: CyclesToWake): String =
        if (t.aligned) "기상 ${t.target.hm()}까지 약 ${t.roundedCycles}주기 ✅ 주기 끝에 깨요"
        else "기상 ${t.target.hm()}까지 ${t.cycles}주기 ⚠️ 깊은 잠 중에 깨요"

    /** 위젯/요약용 한 줄 */
    fun sleepNowSummary(plan: SleepNowPlan): String {
        val s = plan.bestShower
        val q = plan.bestQuick
        return when {
            s == null && q == null -> "지금 누우면 주기에 맞춰선 버스를 못 타요"
            else -> buildString {
                s?.let { (o, b) -> append("🚿 ${o.wakeAt.hm()} 기상(${o.cycles}주기) → ${b.label()}") }
                if (s != null && q != null) append("\n")
                q?.let { (o, b) -> append("💨 ${o.wakeAt.hm()} 기상(${o.cycles}주기) → ${b.label()}") }
            }
        }.let { base -> plan.toTarget?.let { cyclesText(it) + "\n" + base } ?: base }
    }

    /**
     * 정류장에 도착해 있어야 하는 기준 시각(여유 빼기 전).
     * 출발지가 가까운 노선(최초 출발 → 탑승 5분 이내)은 일찍 올 수 있으므로 최초 출발 시각 기준.
     * 기본 정류장(한신더휴)이 아닌 곳에서 타면 추가 도보(extraWalkMinutes)만큼 앞당겨, 기본 정류장 기준 시각으로 환산.
     */
    fun boardBy(bus: Bus): LocalTime {
        val first = bus.firstDeparture
        val gap = first?.let { Duration.between(it, bus.time).toMinutes() }
        val at = if (first != null && gap != null && gap in 0..NEAR_ORIGIN_MINUTES) first else bus.time
        // 기본 정류장보다 먼 정류장이면 그만큼 일찍 나서야 하므로 기준 시각을 앞당긴다
        return at.minusMinutes(bus.extraWalkMinutes.toLong())
    }

    /** 이 버스를 타려면 집에서 나서야 하는 시각 */
    fun leaveHomeAt(bus: Bus): LocalTime = boardBy(bus).minusMinutes(walkAndBuffer.toLong())

    private fun sleepNeed(): Long = (settings.targetSleepMinutes + settings.fallAsleepMinutes).toLong()

    /** 이 버스를 타려면 몇 시에 누워야 하는지 */
    fun bedTimeForBus(bus: Bus, date: LocalDate, today: LocalDate = date.minusDays(1)): LocalDateTime =
        date.atTime(boardBy(bus)).minusMinutes(leadMinutes(date, today).toLong()).minusMinutes(sleepNeed())

    fun recommend(date: LocalDate, today: LocalDate = date.minusDays(1)): DayRecommendation {
        val override = overrides[date]
        val def = weekdays[date.dayOfWeek] ?: WeekdayDefault(date.dayOfWeek)
        val plan = override?.plan ?: def.plan
        val busId = if (override != null) override.busId else def.busId
        val explicitWake = override?.wakeTime ?: def.wakeTime
        val st = stats(today)
        val shower = showerOn(date)
        val prep = leadMinutes(date, today)

        var bus: Bus? = null
        var wake: LocalTime? = null
        var reason = ""

        val fallbackWake: Pair<LocalTime, String>? = when {
            explicitWake != null && override?.wakeTime != null -> explicitWake to "직접 입력한 기상시간"
            explicitWake != null -> explicitWake to "${date.dayOfWeek.ko()}요일 기본 기상시간"
            st.wakeByWeekday[date.dayOfWeek] != null ->
                st.wakeByWeekday.getValue(date.dayOfWeek) to "지난주 ${date.dayOfWeek.ko()}요일 기상 기록"
            st.avgWake != null -> st.avgWake to "지난주 평균 기상시간"
            else -> null
        }

        when (plan) {
            PlanType.BUS -> {
                bus = busId?.let { id -> busesOn(date).firstOrNull { it.id == id } }
                if (bus == null) {
                    // 버스를 고르지 않았으면: 기상시간으로 탈 수 있는 첫 버스, 그것도 없으면 첫 버스
                    bus = fallbackWake?.let { (w, _) -> firstCatchable(w, prep, date) } ?: busesOn(date).firstOrNull()
                }
                if (bus != null) {
                    wake = boardBy(bus).minusMinutes(prep.toLong())
                    reason = "${bus.label()} 버스 · ${leaveHomeAt(bus).hm()} 집에서 출발 (${if (shower) "씻고" else "안 씻고"} 기상 후 ${minutesText(prep)})"
                } else if (fallbackWake != null) {
                    wake = fallbackWake.first
                    reason = fallbackWake.second
                }
            }
            PlanType.SWIM, PlanType.AUTO, PlanType.OFF -> {
                if (fallbackWake != null && !(plan == PlanType.OFF && explicitWake == null)) {
                    wake = fallbackWake.first
                    reason = fallbackWake.second
                }
                if (plan == PlanType.AUTO && wake != null) {
                    bus = firstCatchable(wake, prep, date)
                }
            }
        }

        val bed = wake?.let { date.atTime(it).minusMinutes(sleepNeed()) }
        val next = if (wake != null && bed != null) nextBedOptions(date.atTime(wake), bed) else emptyList()
        return DayRecommendation(date, plan, bus, wake, reason, bed, override != null, shower, prep, next,
            sleepMinutes = bed?.let { settings.targetSleepMinutes })
    }

    /** 권장 취침 이후에 누워도 주기 끝에 깨는 다음 취침 시각들 (예: 5주기 다음 → 4주기, 3주기) */
    fun nextBedOptions(wake: LocalDateTime, bed: LocalDateTime, count: Int = 2): List<BedOption> {
        val c = settings.cycleMinutes
        val maxCycles = (settings.targetSleepMinutes + c - 1) / c
        return (maxCycles downTo 1).map { n ->
            BedOption(n, wake.minusMinutes(n.toLong() * c + settings.fallAsleepMinutes), n * c)
        }.filter { it.bedTime.isAfter(bed) }.take(count)
    }

    fun firstCatchable(wake: LocalTime, prep: Int, date: LocalDate): Bus? {
        val ready = wake.plusMinutes(prep.toLong())
        // 자정을 넘기는 경우(새벽) 단순 비교가 깨지지 않도록 아침 시간대만 고려
        return busesOn(date).firstOrNull { !boardBy(it).isBefore(ready) && !ready.isBefore(wake) }
    }

    fun nextMorning(now: LocalDateTime): LocalDate =
        if (now.hour < 4) now.toLocalDate() else now.toLocalDate().plusDays(1)

    fun guidanceNow(now: LocalDateTime): NowGuidance {
        val today = now.toLocalDate()
        val wakeAt = now.plusMinutes(sleepNeed())
        val morningDate = nextMorning(now)
        val morning = recommend(morningDate, today)
        val prep = morning.leadMinutes

        val sameMorning = wakeAt.toLocalDate() == morningDate
        val catchable = if (sameMorning) firstCatchable(wakeAt.toLocalTime(), prep, morningDate) else null
        val dayBuses = busesOn(morningDate)
        val ready = wakeAt.toLocalTime().plusMinutes(prep.toLong())
        val byDest = if (sameMorning) {
            val ok = dayBuses.filter { !boardBy(it).isBefore(ready) }
            ok.flatMap { b -> b.servedDestinations.map { it.label to b } }
                .groupBy({ it.first }, { it.second }).mapValues { it.value.first() }
        } else emptyMap()

        val planned = morning.bus.takeIf { morning.plan == PlanType.BUS }
        val spare = planned?.let { b ->
            if (!sameMorning) null
            else Duration.between(ready, boardBy(b)).toMinutes().toInt()
        }

        val day = "${morningDate.monthValue}/${morningDate.dayOfMonth}(${morningDate.dayOfWeek.ko()})"
        val headline: String
        val detail: String
        when {
            // 낮(09~19시)에는 "지금 자면"이 의미 없으니 오늘 밤 권장 취침을 안내
            now.hour in 9..18 -> {
                headline = morning.bedTime?.let { "오늘 밤 권장 취침 ${it.hm()}" } ?: "아직 잘 시간이 아니에요"
                detail = buildString {
                    morning.wakeTime?.let { append("$day ${it.hm()} 기상") }
                    morning.bus?.takeIf { morning.plan != PlanType.SWIM && morning.plan != PlanType.OFF }
                        ?.let { append(" · ${it.label()} (${leaveHomeAt(it).hm()} 집 출발)") }
                    if (morning.plan == PlanType.SWIM) append(" · 수영 가는 날")
                    if (morning.plan == PlanType.OFF) append(" · 쉬는 날")
                    if (isEmpty()) append("셔틀Go에서 내일 버스를 공유하거나 요일 기본 기상시간을 넣어주세요")
                }
            }
            morning.plan == PlanType.SWIM -> {
                headline = "$day 수영 가는 날 · 지금 자면 ${wakeAt.hm()} 기상"
                detail = morning.bedTime?.let { "권장 취침 ${it.hm()} (${morning.wakeTime?.hm()} 기상)" }
                    ?: "버스 안 타는 날이에요"
            }
            morning.plan == PlanType.OFF -> {
                headline = "$day 쉬는 날 · 지금 자면 ${wakeAt.hm()} 기상"
                detail = morning.bedTime?.let { "권장 취침 ${it.hm()}" } ?: "푹 자세요 😴"
            }
            dayBuses.isEmpty() -> {
                headline = "지금 자면 ${wakeAt.hm()} 기상"
                val why = if (sortedBuses.isEmpty()) "셔틀Go에서 시간표를 공유해 주세요" else "$day 운행 버스 없음"
                detail = morning.bedTime?.let { "권장 취침 ${it.hm()} · $why" } ?: why
            }
            planned != null && spare != null -> {
                headline = if (spare >= 0) "지금 자면 ${planned.label()} 버스 OK ✅"
                else "지금 자면 ${planned.label()} 버스는 ${-spare}분 부족 ⚠️"
                detail = buildString {
                    append("${wakeAt.hm()} 기상")
                    if (spare >= 0) append(" · 여유 ${minutesText(spare)}")
                    else catchable?.let { append(" → ${it.label()} 가능") }
                    morning.bedTime?.let { append(" · 권장 취침 ${it.hm()}") }
                }
            }
            catchable != null -> {
                headline = "지금 자면 ${catchable.label()} 버스 탈 수 있어요"
                detail = buildString {
                    append("${wakeAt.hm()} 기상 · ${leaveHomeAt(catchable).hm()} 집에서 출발")
                    morning.bedTime?.let { append(" · 권장 취침 ${it.hm()}") }
                }
            }
            else -> {
                headline = "지금 자면 아침 버스를 모두 놓쳐요 ⚠️"
                detail = "${wakeAt.hm()} 기상 · 마지막 버스 ${dayBuses.last().label()}"
            }
        }

        return NowGuidance(now, wakeAt, catchable, byDest, morning, spare, headline, detail)
    }

    companion object {
        const val NEAR_ORIGIN_MINUTES = 5L

        fun avgTime(times: List<LocalTime>): LocalTime {
            val avg = times.map { it.toSecondOfDay().toLong() }.average().toLong()
            return LocalTime.ofSecondOfDay(avg).withSecond(0).withNano(0)
        }

        fun median(xs: List<Int>): Int? {
            if (xs.isEmpty()) return null
            val s = xs.sorted()
            return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2
        }
    }
}
