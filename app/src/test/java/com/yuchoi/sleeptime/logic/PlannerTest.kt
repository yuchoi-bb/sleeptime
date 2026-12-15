package com.yuchoi.sleeptime.logic

import com.yuchoi.sleeptime.data.Bus
import com.yuchoi.sleeptime.data.Destination
import com.yuchoi.sleeptime.data.DayOverride
import com.yuchoi.sleeptime.data.PlanType
import com.yuchoi.sleeptime.data.Settings
import com.yuchoi.sleeptime.data.SleepRecord
import com.yuchoi.sleeptime.data.WeekdayDefault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class PlannerTest {
    private val h1 = Bus("h1", LocalTime.of(7, 40), Destination.H1)
    private val dsr = Bus("dsr", LocalTime.of(8, 10), Destination.DSR)
    private val buses = listOf(dsr, h1)
    private val settings = Settings(targetSleepMinutes = 450, fallAsleepMinutes = 15, prepShowerMinutes = 50, prepQuickMinutes = 10, walkMinutes = 7, bufferMinutes = 3) // 씻으면 총 60분
    private fun weekdays(vararg w: WeekdayDefault) =
        DayOfWeek.entries.associateWith { d -> w.firstOrNull { it.day == d } ?: WeekdayDefault(d) }

    // 2026-12-10 은 목요일
    private val thu = LocalDate.of(2026, 12, 10)
    private val fri = thu.plusDays(1)

    @Test
    fun busDayBedtime() {
        val p = Planner(buses, weekdays(WeekdayDefault(DayOfWeek.FRIDAY, null, PlanType.BUS, "h1")), emptyMap(), emptyList(), settings)
        val r = p.recommend(fri, thu)
        assertEquals(h1, r.bus)
        assertEquals(LocalTime.of(6, 40), r.wakeTime)
        // 06:40 - 7h30 - 15m = 22:55 전날
        assertEquals(thu.atTime(22, 55), r.bedTime)
    }

    @Test
    fun sleepNowCatchesDsrOnly() {
        val p = Planner(buses, weekdays(), emptyMap(), emptyList(), settings)
        // 23:20 취침 → 07:05 기상 → 08:05 준비완료 → 08:10 DSR
        val g = p.guidanceNow(thu.atTime(23, 20))
        assertEquals(dsr, g.catchableBus)
        assertEquals(fri.atTime(7, 5), g.wakeAt)
        assertTrue(g.headline.contains("DSR"))
    }

    @Test
    fun sleepNowMissesEverything() {
        val p = Planner(buses, weekdays(), emptyMap(), emptyList(), settings)
        val g = p.guidanceNow(fri.atTime(1, 0)) // 08:45 기상
        assertNull(g.catchableBus)
        assertTrue(g.headline.contains("놓쳐요"))
    }

    @Test
    fun plannedBusShortage() {
        val ov = mapOf(fri to DayOverride(fri, PlanType.BUS, "h1"))
        val p = Planner(buses, weekdays(), ov, emptyList(), settings)
        val g = p.guidanceNow(thu.atTime(23, 20)) // 08:05 준비완료, H1 07:40
        assertEquals(-25, g.spareForPlannedBus)
    }

    @Test
    fun swimDayUsesLastWeekWake() {
        val lastFri = fri.minusDays(7)
        val rec = listOf(SleepRecord(lastFri, lastFri.minusDays(1).atTime(23, 0), lastFri.atTime(6, 30)))
        val ov = mapOf(fri to DayOverride(fri, PlanType.SWIM))
        val p = Planner(buses, weekdays(), ov, rec, settings)
        val r = p.recommend(fri, thu)
        assertEquals(PlanType.SWIM, r.plan)
        assertNull(r.bus)
        assertEquals(LocalTime.of(6, 30), r.wakeTime)
        assertTrue(r.wakeReason.contains("지난주"))
    }

    @Test
    fun prepLearnedFromRecords() {
        val recs = (1..3).map { i ->
            val d = thu.minusDays(i.toLong())
            SleepRecord(d, null, d.atTime(6, 50), "h1", shower = true) // 실제로는 50분 걸림
        }
        val p = Planner(buses, weekdays(), emptyMap(), recs, settings)
        assertEquals(50, p.leadMinutes(fri, thu))
        // 안 씻는 날 기록은 없으니 기본값 10 + 7 + 3
        val ov = mapOf(fri to DayOverride(fri, PlanType.BUS, "h1", shower = false))
        val p2 = Planner(buses, weekdays(), ov, recs, settings)
        assertEquals(20, p2.leadMinutes(fri, thu))
    }

    @Test
    fun noShowerLetsYouSleepLonger() {
        val ov = mapOf(fri to DayOverride(fri, PlanType.BUS, "h1", shower = false))
        val p = Planner(buses, weekdays(), ov, emptyList(), settings)
        val r = p.recommend(fri, thu)
        // 07:40 - 20분 = 07:20 기상
        assertEquals(LocalTime.of(7, 20), r.wakeTime)
        assertEquals(false, r.shower)
    }

    @Test
    fun nextMorningAfterMidnight() {
        val p = Planner(buses, weekdays(), emptyMap(), emptyList(), settings)
        assertEquals(thu, p.nextMorning(LocalDateTime.of(thu, LocalTime.of(1, 0))))
        assertEquals(fri, p.nextMorning(LocalDateTime.of(thu, LocalTime.of(22, 0))))
    }

    @Test
    fun sleepNowCycles() {
        val p = Planner(buses, weekdays(), emptyMap(), emptyList(), settings)
        // 22:40 누움 → 22:55 잠듦 → 5주기 06:25 / 6주기 07:55
        val plan = p.sleepNowPlan(thu.atTime(22, 40))
        val five = plan.options.first { it.cycles == 5 }
        assertEquals(fri.atTime(6, 25), five.wakeAt)
        // 씻음: 06:25 + 60 = 07:25 → H1 07:40, DSR 08:10
        assertEquals(listOf(h1, dsr), five.showerBuses)
        // 6주기 07:55 기상: 씻으면(60) 08:55, 안 씻으면(20) 08:15 → 둘 다 못 탐
        val six = plan.options.first { it.cycles == 6 }
        assertTrue(six.showerBuses.isEmpty())
        assertTrue(six.quickBuses.isEmpty())
        assertEquals(5, plan.bestShower?.first?.cycles)
        assertEquals(h1, plan.bestShower?.second)
        assertEquals(5, plan.bestQuick?.first?.cycles)
    }

    @Test
    fun noShowerUnlocksMoreSleep() {
        val p = Planner(buses, weekdays(), emptyMap(), emptyList(), settings)
        // 23:20 누움 → 23:35 잠듦 → 5주기 07:05. 씻음 08:05 → DSR 08:10, 안 씻음 07:25 → H1 07:40
        val plan = p.sleepNowPlan(thu.atTime(23, 20))
        assertEquals(dsr, plan.bestShower?.second)
        assertEquals(h1, plan.bestQuick?.second)
    }

    @Test
    fun cyclesToPlannedWake() {
        // 금요일 H1 07:40, 씻음(총 60분) → 06:40 기상
        val wd = weekdays(WeekdayDefault(DayOfWeek.FRIDAY, null, PlanType.BUS, "h1"))
        val p = Planner(buses, wd, emptyMap(), emptyList(), settings)
        // 23:10 누움 → 23:25 잠듦 → 06:40 까지 435분 = 4주기 + 75분
        val t = p.sleepNowPlan(thu.atTime(23, 10)).toTarget!!
        assertEquals(4, t.fullCycles)
        assertEquals(75, t.remainderMinutes)
        assertEquals(4.8, t.cycles, 0.001)
        assertEquals(false, t.aligned)
        assertEquals(fri.atTime(5, 25), t.alignedWake)
        // 06:40 - 360 - 15 = 00:25 에 누우면 딱 4주기
        assertEquals(fri.atTime(0, 25), t.alignedBedTime)
        // 22:55 누움 → 23:10 잠듦 → 06:40 = 450분 = 정확히 5주기
        val t2 = p.sleepNowPlan(thu.atTime(22, 55)).toTarget!!
        assertEquals(true, t2.aligned)
        assertEquals(5, t2.roundedCycles)
    }

    @Test
    fun timetableByWeekday() {
        // 월요일 전용 06:30 H1, 화~금 07:40 H1
        val mon = Bus("mon", LocalTime.of(6, 30), Destination.H1, days = setOf(DayOfWeek.MONDAY))
        val tf = Bus("tf", LocalTime.of(7, 40), Destination.H1, days = Bus.TUE_FRI)
        val p = Planner(listOf(mon, tf), weekdays(), emptyMap(), emptyList(), settings)
        val monday = LocalDate.of(2026, 12, 14)
        val tuesday = monday.plusDays(1)
        assertEquals(listOf(mon), p.busesOn(monday))
        assertEquals(listOf(tf), p.busesOn(tuesday))
        assertTrue(p.busesOn(LocalDate.of(2026, 12, 12)).isEmpty()) // 토요일
        // 일요일 밤 22:00 누우면 월요일 버스 기준
        val plan = p.sleepNowPlan(LocalDate.of(2026, 12, 13).atTime(22, 0))
        assertEquals(monday, plan.morning)
        assertTrue(plan.options.all { o -> o.showerBuses.all { it == mon } })
    }

    @Test
    fun defaultTimetableOnlyH1OrDsr() {
        val list = com.yuchoi.sleeptime.data.DefaultTimetable.buses
        assertEquals(16, list.size)
        assertTrue(list.none { it.routeName.contains("근거리") })
        assertTrue(list.all { b -> b.servedDestinations.any { it == Destination.H1 || it == Destination.DSR } })
        assertTrue(list.all { it.days == Bus.WEEKDAYS })
        assertTrue(list.none { it.routeName.endsWith("_H3-H2") })
        val hd = list.first { it.routeName.endsWith("3차(호반)_H1-DSR") }
        assertEquals("07:15노선 H1·DSR", hd.label())
    }

    @Test
    fun fartherStopNeedsEarlierDeparture() {
        // 베라체 탑승(도보 +2분), 06:12 탑승 (06:00 노선이라 탑승 시각 기준)
        val b = Bus("v", LocalTime.of(6, 12), Destination.H1, firstDeparture = LocalTime.of(6, 0),
            stopName = "베라체2142동", extraWalkMinutes = 2)
        val p = Planner(listOf(b), weekdays(), emptyMap(), emptyList(), settings)
        assertEquals(LocalTime.of(6, 10), p.boardBy(b))
        // 06:10 - 도보 7 - 여유 3 = 06:00 집 출발
        assertEquals(LocalTime.of(6, 0), p.leaveHomeAt(b))
    }

    @Test
    fun excludedBusIsNotScheduled() {
        val a = Bus("a", LocalTime.of(6, 53), Destination.H1)
        val b = Bus("b", LocalTime.of(7, 18), Destination.H1, excluded = true)
        val p = Planner(listOf(a, b), weekdays(), emptyMap(), emptyList(), settings)
        assertEquals(listOf(a), p.busesOn(LocalDate.of(2026, 12, 14)))
    }

    @Test
    fun nextBedOptionsAfterRecommended() {
        val p = Planner(emptyList(), weekdays(), emptyMap(), emptyList(), settings)
        val wake = LocalDate.of(2026, 12, 15).atTime(5, 20)
        val bed = wake.minusMinutes(450 + 15) // 21:35
        val next = p.nextBedOptions(wake, bed)
        assertEquals(listOf(4, 3), next.map { it.cycles })
        assertEquals(LocalTime.of(23, 5), next[0].bedTime.toLocalTime())
        assertEquals(360, next[0].sleepMinutes)
        assertEquals(LocalTime.of(0, 35), next[1].bedTime.toLocalTime())
    }

    @Test
    fun busSleepPlanLikeMockup() {
        // 07:25 DSR, 준비 30분, 도보/여유 0 → 06:55 전 기상. 23:04 에 누우면 23:19 잠듦 → 5주기 06:49 기상
        val s0 = settings.copy(walkMinutes = 0, bufferMinutes = 0)
        val b = Bus("d", LocalTime.of(7, 25), Destination.DSR)
        val p = Planner(listOf(b), weekdays(), emptyMap(), emptyList(), s0)
        val plan = p.busSleepPlan(LocalDate.of(2026, 12, 14).atTime(23, 4), b, 30)
        assertEquals(false, plan.early)
        assertEquals(5, plan.cycles)
        assertEquals(LocalTime.of(6, 49), plan.wakeAt!!.toLocalTime())
        assertEquals(36, plan.minutesToBus)
        assertEquals(LocalTime.of(23, 10), plan.latestBedForCycles!!.toLocalTime())
        assertEquals(LocalTime.of(6, 55), plan.latestWake.toLocalTime())
        assertEquals(listOf(5, 4, 3), plan.options.map { it.cycles })
        assertEquals(listOf(LocalTime.of(6, 49), LocalTime.of(5, 19), LocalTime.of(3, 49)), plan.optionWakes.map { it.toLocalTime() })
        // 낮에는 '오늘 밤' 기준: 목표 5주기, 06:55 기상, 23:10 취침
        val day = p.busSleepPlan(LocalDate.of(2026, 12, 14).atTime(15, 0), b, 30)
        assertEquals(true, day.early)
        assertEquals(LocalTime.of(6, 55), day.wakeAt!!.toLocalTime())
        assertEquals(LocalTime.of(23, 10), day.options.first().bedTime.toLocalTime())
    }
}
