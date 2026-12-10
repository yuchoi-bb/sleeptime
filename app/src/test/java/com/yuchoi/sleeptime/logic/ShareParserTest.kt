package com.yuchoi.sleeptime.logic

import com.yuchoi.sleeptime.data.Bus
import com.yuchoi.sleeptime.data.DayOverride
import com.yuchoi.sleeptime.data.Destination
import com.yuchoi.sleeptime.data.PlanType
import com.yuchoi.sleeptime.data.Settings
import com.yuchoi.sleeptime.data.WeekdayDefault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class ShareParserTest {
    private val sample = """
        오전 7:11 - 오전 7:39
        동탄2신도시3차(호반)_H1-DSR
        368m · 07:15 노선
        선택한 위치
        →
        한신더휴2215동(버스정류장)
        →
        화성캠퍼스H1
    """.trimIndent()

    @Test
    fun parsesShuttleGoShare() {
        val t = ShareParser.parse(sample)!!
        assertEquals("동탄2신도시3차(호반)_H1-DSR", t.routeName)
        assertEquals(LocalTime.of(7, 15), t.firstDeparture)
        assertEquals(LocalTime.of(7, 11), t.leaveAt)
        assertEquals(LocalTime.of(7, 39), t.arriveAt)
        assertEquals("한신더휴2215동(버스정류장)", t.stopName)
        assertEquals("화성캠퍼스H1", t.destinationName)
        assertEquals(Destination.H1, t.destination)
        assertEquals(368, t.walkMeters)
    }

    @Test
    fun parsesWithoutTimeRange() {
        val t = ShareParser.parse(sample.lines().drop(1).joinToString("\n"))!!
        assertEquals("동탄2신도시3차(호반)_H1-DSR", t.routeName)
        assertNull(t.leaveAt)
    }

    @Test
    fun pmTimes() {
        val t = ShareParser.parse("오후 12:05 - 오후 1:10\n노선A_DSR\n100m · 12:10 노선\n선택한 위치\n→\nX정류장\n→\nDSR")!!
        assertEquals(LocalTime.of(12, 5), t.leaveAt)
        assertEquals(LocalTime.of(13, 10), t.arriveAt)
        assertEquals(Destination.DSR, t.destination)
    }

    @Test
    fun rejectsUnrelatedText() {
        assertNull(ShareParser.parse("안녕하세요"))
    }

    @Test
    fun nearOriginRouteUsesFirstDeparture() {
        // 07:15 최초 출발, 07:18 탑승 → 가까운 출발지라 07:15 기준. 도보 7 + 여유 3 → 07:05 집 출발
        val bus = Bus("s", LocalTime.of(7, 18), Destination.H1, routeName = "R", firstDeparture = LocalTime.of(7, 15))
        val settings = Settings(prepShowerMinutes = 30, prepQuickMinutes = 10, walkMinutes = 7, bufferMinutes = 3)
        val fri = LocalDate.of(2026, 12, 11)
        val wd = DayOfWeek.entries.associateWith { WeekdayDefault(it) }
        val p = Planner(listOf(bus), wd, mapOf(fri to DayOverride(fri, PlanType.BUS, "s", shower = false)), emptyList(), settings)
        assertEquals(LocalTime.of(7, 5), p.leaveHomeAt(bus))
        assertEquals(LocalTime.of(6, 55), p.recommend(fri).wakeTime)
        assertEquals("07:15노선 H1", bus.label())
    }
}
