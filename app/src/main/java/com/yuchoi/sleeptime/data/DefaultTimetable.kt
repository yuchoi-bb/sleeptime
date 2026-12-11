package com.yuchoi.sleeptime.data

import java.time.LocalTime

/**
 * 셔틀Go에서 취합한 기본 아침 시간표 (힐스테이트동탄아파트 출발, 월~금 공통).
 * H1 또는 DSR 에 서는 노선만 (H3/H2 를 경유해도 H1·DSR 에 서면 포함).
 * 시간표를 고치면 VERSION 을 올리면 앱이 다음 실행 때 다시 반영한다.
 */
object DefaultTimetable {
    const val VERSION = 2

    const val HANSIN = "한신더휴2215동"
    const val VERACHE = "베라체2142동"

    private fun t(s: String) = LocalTime.parse(s)

    private fun bus(
        route: String, first: String, board: String, h1: String?, dsr: String? = null,
        stop: String = HANSIN, extraWalk: Int = 0,
    ) = Bus(
        id = "",
        time = t(board),
        destination = if (h1 == null && dsr != null) Destination.DSR else Destination.H1,
        memo = route,
        routeName = route,
        firstDeparture = t(first),
        days = Bus.WEEKDAYS,
        stopName = stop,
        extraWalkMinutes = extraWalk,
        arrivals = buildMap {
            h1?.let { put(Destination.H1, t(it)) }
            dsr?.let { put(Destination.DSR, t(it)) }
        },
    )

    private const val P = "동탄2신도시"
    /** 기본 시간표에서 뺀 노선: 이미 저장돼 있으면 다음 실행 때 지운다 */
    val removedRoutes = setOf("(근거리셔틀)동탄2신도시목동_H1")

    val buses: List<Bus> = listOf(
        bus("${P}2차(교대조)_H1", "05:00", "05:17", "05:50"),
        bus("${P}한신더휴(직행)_H3-H1-DSR", "06:10", "06:10", "06:32", "06:35"),
        bus("${P}디레이크부영_H3-H1-DSR", "06:00", "06:12", "06:39", "06:41", stop = VERACHE, extraWalk = 2),
        bus("${P}3차(호반)_H1(중형)", "06:20", "06:22", "06:44"),
        bus("${P}3차(호반)_H1", "06:50", "06:53", "07:19"),
        bus("${P}반도9차_H1", "06:40", "06:57", "07:30"),
        bus("${P}3차(호반)_H1-DSR", "07:15", "07:18", "07:46", "07:46"),
        bus("${P}반도9차_H3-H1", "07:10", "07:30", "08:07"),
        bus("${P}3차(호반)_H2-H1", "07:40", "07:43", "08:14"),
        bus("${P}반도9차_H1-DSR", "07:40", "07:59", "08:35", "08:38"),
        bus("${P}3차(호반)_H2-H1", "08:00", "08:02", "08:30"),
        bus("${P}3차(호반)_H2-H1", "08:30", "08:34", "09:00"),
        bus("${P}반도9차_H1-DSR", "08:30", "08:50", "09:23", "09:27"),
        bus("${P}반도9차_H1-DSR", "08:40", "09:01", "09:31", "09:35"),
        bus("${P}3차(호반)_H2-H1", "09:00", "09:04", "09:29"),
        bus("${P}반도9차_H3-H2-H1", "09:00", "09:19", "10:01"),
    )
}
