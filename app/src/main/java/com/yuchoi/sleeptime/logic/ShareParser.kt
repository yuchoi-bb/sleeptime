package com.yuchoi.sleeptime.logic

import com.yuchoi.sleeptime.data.Destination
import java.time.LocalTime

/** 셔틀Go '공유' 텍스트에서 읽은 내용 */
data class SharedTrip(
    val routeName: String,
    val firstDeparture: LocalTime,
    /** 셔틀Go가 계산한 집(선택한 위치) 출발 시각 */
    val leaveAt: LocalTime?,
    /** 목적지 도착 예정 */
    val arriveAt: LocalTime?,
    val stopName: String?,
    val destinationName: String?,
    val destination: Destination,
    val walkMeters: Int?,
)

/**
 * 예)
 * 오전 7:11 - 오전 7:39
 * 동탄2신도시3차(호반)_H1-DSR
 * 368m · 07:15 노선
 * 선택한 위치
 * →
 * 한신더휴2215동(버스정류장)
 * →
 * 화성캠퍼스H1
 */
object ShareParser {
    private val rangeRe = Regex("""(오전|오후)?\s*(\d{1,2}):(\d{2})\s*[-~–]\s*(오전|오후)?\s*(\d{1,2}):(\d{2})""")
    private val firstDepRe = Regex("""(\d{1,2}):(\d{2})\s*노선""")
    private val metersRe = Regex("""([\d,]+)\s*m\b""")

    fun parse(text: String): SharedTrip? {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null

        val depIdx = lines.indexOfFirst { firstDepRe.containsMatchIn(it) }
        if (depIdx < 0) return null
        val dm = firstDepRe.find(lines[depIdx])!!
        val firstDep = LocalTime.of(dm.groupValues[1].toInt() % 24, dm.groupValues[2].toInt())
        val meters = metersRe.find(lines[depIdx])?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull()

        var leaveAt: LocalTime? = null
        var arriveAt: LocalTime? = null
        lines.firstNotNullOfOrNull { rangeRe.find(it) }?.let { m ->
            leaveAt = toTime(m.groupValues[1], m.groupValues[2], m.groupValues[3])
            arriveAt = toTime(m.groupValues[4].ifEmpty { m.groupValues[1] }, m.groupValues[5], m.groupValues[6])
        }

        // 노선 이름: '노선' 줄 바로 위에서 시간 범위가 아닌 줄
        val routeName = (depIdx - 1 downTo 0).map { lines[it] }
            .firstOrNull { !rangeRe.containsMatchIn(it) } ?: "셔틀"

        // 경로: '→' 로 구분된 장소들. [출발지, 탑승 정류장, 목적지]
        val places = lines.drop(depIdx + 1).filter { it != "→" && it != "->" }
        val stop = places.firstOrNull { it.contains("정류장") } ?: places.getOrNull(1)
        val destName = places.lastOrNull()?.takeIf { places.size >= 2 }

        val dest = when {
            destName?.contains("DSR", ignoreCase = true) == true -> Destination.DSR
            destName?.contains("H1", ignoreCase = true) == true -> Destination.H1
            routeName.contains("DSR", ignoreCase = true) && !routeName.contains("H1", ignoreCase = true) -> Destination.DSR
            else -> Destination.H1
        }
        return SharedTrip(routeName, firstDep, leaveAt, arriveAt, stop, destName, dest, meters)
    }

    private fun toTime(ampm: String, h: String, m: String): LocalTime {
        var hour = h.toInt() % 24
        if (ampm == "오후" && hour < 12) hour += 12
        if (ampm == "오전" && hour == 12) hour = 0
        return LocalTime.of(hour, m.toInt())
    }
}
