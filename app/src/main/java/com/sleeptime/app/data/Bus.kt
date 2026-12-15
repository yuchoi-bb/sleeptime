package com.sleeptime.app.data

import java.time.LocalTime

enum class Destination(val label: String) { H1("H1"), DSR("DSR") }

data class Bus(val time: LocalTime, val destination: Destination) {
    val id: String get() = "$time-${destination.name}"
}

/** 예시 시간표. 실제 출근 버스 시간으로 바꿔서 쓰면 된다. */
val Timetable: List<Bus> = listOf(
    "06:50" to Destination.H1,
    "07:00" to Destination.DSR,
    "07:10" to Destination.H1,
    "07:25" to Destination.DSR,
    "07:40" to Destination.H1,
    "07:55" to Destination.DSR,
    "08:10" to Destination.H1,
    "08:25" to Destination.DSR,
    "08:40" to Destination.H1,
).map { (t, d) -> Bus(LocalTime.parse(t), d) }
