package com.yuchoi.sleeptime.logic

import com.yuchoi.sleeptime.data.Bus
import com.yuchoi.sleeptime.data.DayOverride
import com.yuchoi.sleeptime.data.Destination
import com.yuchoi.sleeptime.data.PlanType
import com.yuchoi.sleeptime.data.Settings
import com.yuchoi.sleeptime.data.WeekdayDefault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    }

    @Test
    fun parsesAppShareFormat() {
        val text = """
            [셔틀Go: 셔틀 검색]
            (출근) 동탄2신도시2차(교대조)_H3-H2
            46분 · 오전 5:05 - 오전 5:51

            출발  05:05  힐스테이트동탄아파트
            탑승  05:17  한신더휴2215동(버스정류장)
            하차  05:51  화성캠퍼스H2

            https://shuttle-go.com/r/LRSomix8OVnH
            * 도착 예상시간은 실제와 다를 수 있습니다.
        """.trimIndent()
        val t = ShareParser.parse(text)!!
        assertEquals("동탄2신도시2차(교대조)_H3-H2", t.routeName)
        assertNull(t.firstDeparture)
        assertEquals(LocalTime.of(5, 17), t.boarding)
        assertEquals(LocalTime.of(5, 5), t.leaveAt)
        assertEquals(LocalTime.of(5, 51), t.arriveAt)
        assertEquals("한신더휴2215동(버스정류장)", t.stopName)
        assertEquals("화성캠퍼스H2", t.destinationName)
        assertEquals(Destination.H2, t.destination)
        assertEquals("https://shuttle-go.com/r/LRSomix8OVnH", t.url)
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

    @Test
    fun parsesWithUnicodeSpaces() {
        // 실제 공유: 줄맞춤에 NBSP/전각 공백/탭, 눈에 안 보이는 문자가 섞여 있을 수 있음
        val nb = "\u00A0"
        val text = "\uFEFF[셔틀Go: 셔틀 검색]\r\n" +
            "(출근)${nb}동탄2신도시2차(교대조)_H1\r\n" +
            "45분${nb}·${nb}오전${nb}5:05${nb}-${nb}오전${nb}5:50\r\n\r\n" +
            "출발${nb}${nb}05:05${nb}${nb}힐스테이트동탄아파트\r\n" +
            "\u200E탑승\t05:17\u3000한신더휴2215동(버스정류장)\r\n" +
            "하차\u2002\u200205:50\u2002\u2002화성캠퍼스H1\r\n\r\n" +
            "https://shuttle-go.com/r/QtWVc9I9hmnV\r\n" +
            "* 도착 예상시간은 실제와 다를 수 있습니다."
        val t = ShareParser.parse(text)!!
        assertEquals("동탄2신도시2차(교대조)_H1", t.routeName)
        assertEquals(LocalTime.of(5, 17), t.boarding)
        assertEquals(LocalTime.of(5, 5), t.leaveAt)
        assertEquals(LocalTime.of(5, 50), t.arriveAt)
        assertEquals("한신더휴2215동(버스정류장)", t.stopName)
        assertEquals("화성캠퍼스H1", t.destinationName)
        assertEquals(Destination.H1, t.destination)
    }

    @Test
    fun fallsBackToLeaveTimeWhenNoBoardingLine() {
        val t = ShareParser.parse("[셔틀Go: 셔틀 검색]\n(출근) 노선X_H1\n45분 · 오전 5:05 - 오전 5:50")!!
        assertEquals("노선X_H1", t.routeName)
        assertNull(t.boarding)
        assertEquals(LocalTime.of(5, 5), t.leaveAt)
    }

    @Test
    fun diagnoseShowsSpecialCharsAndChecks() {
        val nb = "\u00A0"
        val r = ShareParser.diagnose("(출근)${nb}노선X_H1\n탑승${nb}05:17${nb}정류장\n하차 05:50 화성캠퍼스H1")
        assertTrue(r.contains("⟨U+00A0⟩"))
        assertTrue(r.contains("U+00A0 ×3"))
        assertTrue(r.contains("✅ 노선: (출근) 노선X_H1"))
        assertTrue(r.contains("✅ 탑승"))
        assertTrue(r.contains("❌ 출발"))
        assertTrue(r.contains("✅ 읽음"))
    }

    @Test
    fun diagnoseUnreadable() {
        val r = ShareParser.diagnose("안녕하세요")
        assertTrue(r.contains("❌ 읽지 못함"))
    }
}
