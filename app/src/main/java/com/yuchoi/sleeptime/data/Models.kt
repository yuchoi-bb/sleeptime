package com.yuchoi.sleeptime.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** 버스 목적지 */
enum class Destination(val label: String) {
    H1("H1"),
    H2("H2"),
    H3("H3"),
    DSR("DSR"),
    OTHER("기타");

    companion object {
        fun fromCode(code: String?): Destination =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) } ?: if (code == null) H1 else OTHER
    }
}

/** 아침 버스 */
data class Bus(
    val id: String,
    val time: LocalTime,
    val destination: Destination,
    val memo: String = "",
    /** 노선 이름 (예: 동탄2신도시3차(호반)_H1-DSR) */
    val routeName: String = "",
    /** 노선 최초 출발 시각. time 은 우리 정류장 탑승(예상) 시각 */
    val firstDeparture: LocalTime? = null,
    /** 운행 요일 (월요일과 화~금 시간표가 다름) */
    val days: Set<DayOfWeek> = WEEKDAYS,
    /** 탑승 정류장 (비어 있으면 기본 정류장 = 한신더휴2215동) */
    val stopName: String = "",
    /** 기본 정류장보다 더 걸어야 하는 시간(분). 예: 베라체 +2, 경남아너스빌 +4 */
    val extraWalkMinutes: Int = 0,
    /** 목적지별 도착 시각 (H1·DSR 둘 다 서는 노선 등) */
    val arrivals: Map<Destination, LocalTime> = emptyMap(),
    /** 시간표에서 제외(스케줄 계산에 안 씀). 지우지 않고 숨겨 두는 용도 */
    val excluded: Boolean = false,
) {
    /** 이 버스로 갈 수 있는 목적지(H1/DSR) */
    val servedDestinations: List<Destination>
        get() = arrivals.keys.filter { it == Destination.H1 || it == Destination.DSR }
            .sortedBy { it.ordinal }.ifEmpty { listOf(destination) }

    companion object {
        val WEEKDAYS: Set<DayOfWeek> = setOf(
            DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY,
        )
        val TUE_FRI: Set<DayOfWeek> = WEEKDAYS - DayOfWeek.MONDAY
    }
}

/** 그날 무엇을 하는지 */
enum class PlanType(val label: String) {
    AUTO("자동"),       // 따로 정하지 않음: 기본 기상시간/지난주 기록으로 추정
    BUS("버스 타는 날"),
    SWIM("수영 가는 날 (버스 X)"),
    OFF("쉬는 날");
}

/** 요일별 기본값. wakeTime 이 null 이면 '정해진 기상시간 없는 날' */
data class WeekdayDefault(
    val day: DayOfWeek,
    val wakeTime: LocalTime? = null,
    val plan: PlanType = PlanType.AUTO,
    val busId: String? = null,
    /** 아침에 씻는지 (씻으면 준비 30분, 안 씻으면 10분) */
    val shower: Boolean = true,
)

/** 특정 날짜에 대한 선택 (요일 기본값보다 우선) */
data class DayOverride(
    val date: LocalDate,
    val plan: PlanType,
    val busId: String? = null,
    val wakeTime: LocalTime? = null,
    /** null 이면 요일 기본값을 따름 */
    val shower: Boolean? = null,
)

/** 수면 기록. date = 일어난 날(아침 기준) */
data class SleepRecord(
    val date: LocalDate,
    val bedTime: LocalDateTime? = null,
    val wakeTime: LocalDateTime? = null,
    val busId: String? = null,
    val shower: Boolean? = null,
)

data class Settings(
    /** 목표 수면 시간(분) */
    val targetSleepMinutes: Int = 450,
    /** 수면 주기 길이(분) */
    val cycleMinutes: Int = 90,
    /** 잠드는 데 걸리는 시간(분) */
    val fallAsleepMinutes: Int = 15,
    /** 기상 후 집을 나설 때까지 준비 시간(분): 씻는 날 */
    val prepShowerMinutes: Int = 30,
    /** 기상 후 집을 나설 때까지 준비 시간(분): 안 씻는 날 */
    val prepQuickMinutes: Int = 10,
    /** 집(동탄 힐스테이트) → 정류장(한신더휴 2215동) 도보 시간(분) */
    val walkMinutes: Int = 7,
    /** 정류장에 미리 도착해 기다리는 여유(분) */
    val bufferMinutes: Int = 3,
    /** 탑승 정류장 이름 */
    val stopName: String = "한신더휴 2215동",
    /** 자동 업데이트 확인 */
    val autoUpdate: Boolean = true,
)
