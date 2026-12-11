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
    private fun stepRe(word: String) = Regex("""^$word\s*:?\s*(\d{1,2}):(\d{2})\s*(.*)$""")
    private val urlRe = Regex("""https?://\S+""")
    private val destRe = Regex("""(DSR|H\d+)""", RegexOption.IGNORE_CASE)
    private val headerRe = Regex("""^\[.*]$""")
    private val kindRe = Regex("""^\((출근|퇴근|등교|하교)\)\s*""")

    /** 눈에 안 보이는 문자 제거, 특수 공백(NBSP, 전각 공백 등)·탭을 일반 공백으로, 연속 공백은 하나로 */
    fun normalize(text: String): String = text
        .replace(Regex("[\\u200B-\\u200F\\u2060\\uFEFF\\u00AD]"), "")
        .replace(Regex("[\\t\\u00A0\\u1680\\u2000-\\u200A\\u202F\\u205F\\u3000]"), " ")
        .replace("\r\n", "\n").replace('\r', '\n')
        .replace("：", ":")
        .lines().joinToString("\n") { it.replace(Regex(" {2,}"), " ").trim() }

    fun parse(text: String): SharedTrip? {
        val lines = normalize(text).lines().map { it.trim() }.filter { it.isNotEmpty() }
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

        // 탑승 시각, 최초 출발, 집 출발(→ +도보) 중 하나는 있어야 버스 시간을 정할 수 있음
        if (board == null && firstDep == null && leaveAt == null) return null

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

    /** 받은 문자 하나를 눈에 보이게: 일반 문자는 그대로, 특수 문자는 ⟨U+XXXX⟩ */
    private fun visible(c: Char): String = when {
        c == ' ' -> "·"
        c == '\t' -> "⟨TAB⟩"
        c == '\r' -> "⟨CR⟩"
        c.code in 0x21..0x7E -> c.toString()
        Character.UnicodeBlock.of(c) == Character.UnicodeBlock.HANGUL_SYLLABLES -> c.toString()
        else -> "⟨U+%04X⟩".format(c.code)
    }

    /**
     * 공유 받은 문자열 진단 리포트.
     * - 원문 각 줄을 특수 문자까지 보이게 출력
     * - 정규화 후 각 항목(노선/출발/탑승/하차/시간범위/최초출발)을 찾았는지
     */
    fun diagnose(text: String): String = buildString {
        val raw = text.split('\n')
        appendLine("== 받은 문자열 ==")
        appendLine("길이 ${text.length}자 · ${raw.size}줄")
        raw.forEachIndexed { i, l -> appendLine("${i + 1}: " + l.map(::visible).joinToString("")) }

        val special = text.filter { c ->
            !(c.code in 0x20..0x7E || c == '\n' || Character.UnicodeBlock.of(c) == Character.UnicodeBlock.HANGUL_SYLLABLES)
        }.groupingBy { it }.eachCount()
        appendLine()
        appendLine("== 특수 문자 ==")
        if (special.isEmpty()) appendLine("없음")
        special.forEach { (c, n) -> appendLine("U+%04X ×%d %s".format(c.code, n, Character.getName(c.code) ?: "")) }

        val lines = normalize(text).lines().map { it.trim() }.filter { it.isNotEmpty() }
        fun mark(ok: Boolean) = if (ok) "✅" else "❌"
        fun find(word: String) = lines.firstNotNullOfOrNull { l -> stepRe(word).find(l)?.value }
        appendLine()
        appendLine("== 항목 검사 (정규화 후) ==")
        val route = lines.firstOrNull { kindRe.containsMatchIn(it) }
            ?: lines.firstOrNull { it.contains("_") && !headerRe.matches(it) && !urlRe.containsMatchIn(it) }
        appendLine("${mark(route != null)} 노선: ${route ?: "-"}")
        listOf("출발", "탑승", "하차").forEach { w -> val f = find(w); appendLine("${mark(f != null)} $w: ${f ?: "-"}") }
        val range = lines.firstNotNullOfOrNull { rangeRe.find(it)?.value }
        appendLine("${mark(range != null)} 시간범위: ${range ?: "-"}")
        val fd = lines.firstNotNullOfOrNull { firstDepRe.find(it)?.value }
        appendLine("${mark(fd != null)} 최초출발: ${fd ?: "-"}")
        val url = lines.firstNotNullOfOrNull { urlRe.find(it)?.value }
        appendLine("${mark(url != null)} 링크: ${url ?: "-"}")
        appendLine()
        appendLine("== 결과 ==")
        val r = runCatching { parse(text) }
        appendLine(
            r.fold(
                { t -> t?.let { "✅ 읽음: ${it.routeName} / 탑승 ${it.boarding} / 최초 ${it.firstDeparture} / ${it.destination}" } ?: "❌ 읽지 못함" },
                { e -> "❌ 오류: ${e::class.simpleName}: ${e.message}" },
            )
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
