package com.sleeptime.app.domain

import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

const val FALL_ASLEEP_MIN = 15L
const val CYCLE_MIN = 90L
const val MAX_CYCLES = 6

data class Option(val cycles: Int, val bedtime: LocalDateTime, val wake: LocalDateTime) {
    val sleepMinutes: Long get() = cycles * CYCLE_MIN
}

data class Plan(
    /** 버스 출발 시각 (오늘 이미 지났으면 내일). */
    val busAt: LocalDateTime,
    /** 늦어도 이때는 일어나야 한다: 버스 − 준비 시간. */
    val wakeBy: LocalDateTime,
    /** 추천 주기 수. 0이면 1주기도 못 잔다. */
    val cycles: Int,
    /** 추천 취침(누울) 시각. 지금 바로 자야 하면 now. */
    val bedtime: LocalDateTime,
    /** 추천 기상 시각 (마지막 주기가 끝나는 때). */
    val wake: LocalDateTime,
    /** 이 시각이 지나서 누우면 주기가 하나 줄어든다. */
    val deadline: LocalDateTime,
    /** 지금 바로 자는 게 추천인지 (false면 bedtime까지 기다려도 된다). */
    val sleepNow: Boolean,
    /** 지금 자면 실제로 잘 수 있는 분. */
    val availableMinutes: Long,
    val options: List<Option>,
)

object SleepCalculator {

    fun plan(now: LocalDateTime, bus: LocalTime, prepMinutes: Int): Plan {
        var busAt = now.toLocalDate().atTime(bus)
        if (!busAt.isAfter(now)) busAt = busAt.plusDays(1)
        val wakeBy = busAt.minusMinutes(prepMinutes.toLong())

        val sleepStart = now.plusMinutes(FALL_ASLEEP_MIN)
        val available = Duration.between(sleepStart, wakeBy).toMinutes()
        val fit = if (available < 0) 0 else (available / CYCLE_MIN).toInt()

        return if (fit > MAX_CYCLES) {
            // 너무 이르다: 6주기가 기상 시간에 딱 맞게 끝나도록 취침 시간을 알려준다.
            val bed = wakeBy.minusMinutes(MAX_CYCLES * CYCLE_MIN + FALL_ASLEEP_MIN)
            Plan(
                busAt, wakeBy, MAX_CYCLES, bed, wakeBy, bed, sleepNow = false,
                availableMinutes = available,
                options = (MAX_CYCLES downTo MAX_CYCLES - 2).map { k ->
                    Option(k, bedtimeFor(wakeBy, k), wakeBy)
                },
            )
        } else {
            val wake = sleepStart.plusMinutes(fit * CYCLE_MIN)
            val deadline = wakeBy.minusMinutes(fit * CYCLE_MIN + FALL_ASLEEP_MIN)
            Plan(
                busAt, wakeBy, fit, now, wake, deadline, sleepNow = true,
                availableMinutes = available,
                options = (fit downTo maxOf(1, fit - 2)).map { k ->
                    Option(k, now, sleepStart.plusMinutes(k * CYCLE_MIN))
                },
            )
        }
    }

    /** 주기 수로 정해진 기상 시각에 맞추려면 몇 시에 누워야 하는지. */
    fun bedtimeFor(wake: LocalDateTime, cycles: Int): LocalDateTime =
        wake.minusMinutes(cycles * CYCLE_MIN + FALL_ASLEEP_MIN)
}
