package com.yuchoi.sleeptime.logic

import com.yuchoi.sleeptime.data.Destination
import java.time.LocalTime

/** 셔틀Go '공유' 텍스트에서 읽은 내용 */
data class SharedTrip(
    val routeName: String,
    /** 노선 최초 출발 (공유 텍스트에 없을 수 있음) */
    val firstDeparture: LocalTime?,
    /** 우리 정류장 탑승 시각 */
    val boarding: LocalTime?,
    /** 셔틀Go가 계산한 집(출발지) 출발 시각 */
    val leaveAt: LocalTime?,
    /** 목적지 도착 예정 */
    val arriveAt: LocalTime?,
    val stopName: String?,
    val destinationName: String?,
    val destination: Destination,
    val url: String?,
)

/**
 * 셔틀Go 공유 텍스트 두 가지 형식을 모두 읽는다.
 *
 * 형식 A (앱 공유)
 *   [셔틀Go: 셔틀 검색]
 *   (출근) 동탄2신도시2차(교대조)_H3-H2
 *   46분 · 오전 5:05 - 오전 5:51
 *   출발  05:05  힐스테이트동탄아파트
 *   탑승  05:17  한신더휴2215동(버스정류장)
 *   하차  05:51  화성캠퍼스H2
 *   https://shuttle-go.com/r/XXXX
 *
 * 형식 B (카드 텍스트)
 *   오전 7:11 - 오전 7:39
 *   동탄2신도시3차(호반)_H1-DSR
 *   368m · 07:15 노선
 *   선택한 위치 → 한신더휴2215동(버스정류장) → 화성캠퍼스H1
 */
object ShareParser {
    private val rangeRe = Regex("""(오전|오후)?\s*(\d{1,2}):(\d{2})\s*[-~–]\s*(오전|오후)?\s*(\d{1,2}):(\d{2})""")
    private val firstDepRe = Regex("""(\d{1,2}):(\d{2})\s*노선""")
    private fun stepRe(word: String) = Regex("""^$word\s+(\d{1,2}):(\d{2})\s+(.+)$""")
    private val urlRe = Regex("""https?://\S+""")
    private val destRe = Regex("""(DSR|H\d+)""", RegexOption.IGNORE_CASE)
    private val headerRe = Regex("""^\[.*]$""")
    private val kindRe = Regex("""^\((출근|퇴근|등교|하교)\)\s*""")

    fun parse(text: String): SharedTrip? {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null

        fun step(word: String): Pair<LocalTime, String>? = lines.firstNotNullOfOrNull { l ->
            stepRe(word).find(l)?.let { m -> time(m.groupValues[1], m.groupValues[2]) to m.groupValues[3].trim() }
        }
        val start = step("출발")
        val board = step("탑승")
        val alight = step("하차")

        val depIdx = lines.indexOfFirst { firstDepRe.containsMatchIn(it) }
        val firstDep = if (depIdx >= 0) firstDepRe.find(lines[depIdx])!!.let { time(it.groupValues[1], it.groupValues[2]) } else null

        var leaveAt: LocalTime? = start?.first
        var arriveAt: LocalTime? = alight?.first
        lines.firstNotNullOfOrNull { rangeRe.find(it) }?.let { m ->
            if (leaveAt == null) leaveAt = ampm(m.groupValues[1], m.groupValues[2], m.groupValues[3])
            if (arriveAt == null) arriveAt = ampm(m.groupValues[4].ifEmpty { m.groupValues[1] }, m.groupValues[5], m.groupValues[6])
        }

        // 노선 이름
        val routeName = (lines.firstOrNull { kindRe.containsMatchIn(it) }?.replace(kindRe, "")
            ?: if (depIdx > 0) (depIdx - 1 downTo 0).map { lines[it] }.firstOrNull { !rangeRe.containsMatchIn(it) } else null
            ?: lines.firstOrNull { it.contains("_") && !headerRe.matches(it) && !urlRe.containsMatchIn(it) })
            ?.trim() ?: return null

        if (board == null && firstDep == null) return null

        // 정류장 / 목적지
        var stop = board?.second
        var destName = alight?.second
        if (stop == null || destName == null) {
            val places = if (depIdx >= 0) lines.drop(depIdx + 1).filter { it != "→" && it != "->" && !urlRe.containsMatchIn(it) && !it.startsWith("*") } else emptyList()
            if (stop == null) stop = places.firstOrNull { it.contains("정류장") } ?: places.getOrNull(1)
            if (destName == null) destName = places.lastOrNull()?.takeIf { places.size >= 2 }
        }

        val code = destName?.let { destRe.findAll(it).lastOrNull()?.value }
            ?: destRe.findAll(routeName.substringAfterLast('_')).lastOrNull()?.value
        val dest = Destination.fromCode(code)

        return SharedTrip(
            routeName = routeName,
            firstDeparture = firstDep,
            boarding = board?.first,
            leaveAt = leaveAt,
            arriveAt = arriveAt,
            stopName = stop,
            destinationName = destName,
            destination = dest,
            url = lines.firstNotNullOfOrNull { urlRe.find(it)?.value },
        )
    }

    private fun time(h: String, m: String) = LocalTime.of(h.toInt() % 24, m.toInt())

    private fun ampm(ap: String, h: String, m: String): LocalTime {
        var hour = h.toInt() % 24
        if (ap == "오후" && hour < 12) hour += 12
        if (ap == "오전" && hour == 12) hour = 0
        return LocalTime.of(hour, m.toInt())
    }
}
