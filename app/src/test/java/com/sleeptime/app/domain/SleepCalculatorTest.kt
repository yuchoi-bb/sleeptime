package com.sleeptime.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class SleepCalculatorTest {
    private fun at(s: String) = LocalDateTime.parse(s)

    @Test fun sleepNowAtNight() {
        // 23:30 + 15분 = 23:45 잠듦, 07:40 버스 - 40분 = 07:00 기상 마감 → 435분 → 4주기
        val p = SleepCalculator.plan(at("2026-12-15T23:30"), LocalTime.of(7, 40), 40)
        assertTrue(p.sleepNow)
        assertEquals(at("2026-12-16T07:40"), p.busAt)
        assertEquals(at("2026-12-16T07:00"), p.wakeBy)
        assertEquals(4, p.cycles)
        assertEquals(at("2026-12-16T05:45"), p.wake)
        // 07:00 - 360분 - 15분 = 00:45 까지 누우면 4주기 유지
        assertEquals(at("2026-12-16T00:45"), p.deadline)
        assertEquals(listOf(4, 3, 2), p.options.map { it.cycles })
    }

    @Test fun afterMidnightBusIsSameDay() {
        val p = SleepCalculator.plan(at("2026-12-16T01:00"), LocalTime.of(7, 40), 40)
        assertEquals(at("2026-12-16T07:40"), p.busAt)
        assertEquals(3, p.cycles) // 01:15 ~ 07:00 = 345분
        assertEquals(at("2026-12-16T05:45"), p.wake)
    }

    @Test fun tooEarlyRecommendsBedtimeForSixCycles() {
        val p = SleepCalculator.plan(at("2026-12-15T14:00"), LocalTime.of(7, 40), 40)
        assertFalse(p.sleepNow)
        assertEquals(6, p.cycles)
        assertEquals(at("2026-12-16T07:00"), p.wake)
        assertEquals(at("2026-12-15T21:45"), p.bedtime)
        assertEquals(at("2026-12-15T23:15"), p.options[1].bedtime) // 5주기
    }

    @Test fun shorterPrepGivesMoreTime() {
        val p40 = SleepCalculator.plan(at("2026-12-16T00:50"), LocalTime.of(7, 40), 40)
        val p10 = SleepCalculator.plan(at("2026-12-16T00:50"), LocalTime.of(7, 40), 10)
        assertEquals(3, p40.cycles)
        assertEquals(4, p10.cycles)
    }

    @Test fun noFullCycle() {
        val p = SleepCalculator.plan(at("2026-12-16T06:00"), LocalTime.of(7, 40), 40)
        assertEquals(0, p.cycles)
    }
}
