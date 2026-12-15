package com.yuchoi.sleeptime.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

/** SharedPreferences + JSON 으로 저장하는 단순 저장소 */
class Store(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("sleeptime", Context.MODE_PRIVATE)

    init {
        seedDefaultTimetable()
    }

    // ---------- buses ----------
    fun buses(): List<Bus> = arr("buses").map {
        Bus(
            id = it.getString("id"),
            time = LocalTime.parse(it.getString("time")),
            destination = runCatching { Destination.valueOf(it.getString("dest")) }.getOrDefault(Destination.H1),
            memo = it.optString("memo", ""),
            routeName = it.optString("route", ""),
            firstDeparture = it.optString("first").takeIf { v -> v.isNotEmpty() }?.let(LocalTime::parse),
            days = it.optString("days").takeIf { v -> v.isNotEmpty() }
                ?.split(',')?.mapNotNull { d -> runCatching { DayOfWeek.valueOf(d) }.getOrNull() }?.toSet()
                ?: Bus.WEEKDAYS,
            stopName = it.optString("stop", ""),
            extraWalkMinutes = it.optInt("xwalk", 0),
            arrivals = it.optString("arr").split(',').mapNotNull { kv ->
                val (k, v) = kv.split('=').takeIf { p -> p.size == 2 } ?: return@mapNotNull null
                runCatching { Destination.valueOf(k) to LocalTime.parse(v) }.getOrNull()
            }.toMap(),
            excluded = it.optBoolean("off", false),
        )
    }.sortedBy { it.time }

    fun saveBuses(list: List<Bus>) = put("buses", list.map {
        JSONObject().put("id", it.id).put("time", it.time.toString())
            .put("dest", it.destination.name).put("memo", it.memo)
            .put("route", it.routeName).put("first", it.firstDeparture?.toString() ?: "")
            .put("days", it.days.sortedBy { d -> d.value }.joinToString(",") { d -> d.name })
            .put("stop", it.stopName).put("xwalk", it.extraWalkMinutes).put("off", it.excluded)
            .put("arr", it.arrivals.entries.joinToString(",") { (k, v) -> "${k.name}=$v" })
    })

    /**
     * 기본 시간표(셔틀Go에서 취합, H1/DSR 노선, 월~금 공통)를 넣는다. 버전마다 한 번.
     * 같은 노선 + 같은 최초 출발이 이미 있으면 그 버스를 갱신하고,
     * H1/DSR 어디에도 안 가는 버스(H2/H3 전용)는 시간표에서 뺀다.
     */
    fun seedDefaultTimetable() {
        if (prefs.getInt("seedVersion", 0) >= DefaultTimetable.VERSION) return
        var list = buses().filter { b ->
            b.routeName !in DefaultTimetable.removedRoutes
        }.filter { b ->
            b.destination == Destination.H1 || b.destination == Destination.DSR || b.destination == Destination.OTHER ||
                b.arrivals.keys.any { it == Destination.H1 || it == Destination.DSR }
        }
        DefaultTimetable.buses.forEach { seed ->
            val existing = list.firstOrNull {
                it.routeName == seed.routeName &&
                    (it.firstDeparture == seed.firstDeparture || (it.firstDeparture == null && it.time == seed.time))
            }
            list = if (existing != null) list.map { if (it.id == existing.id) seed.copy(id = existing.id, excluded = existing.excluded) else it }
            else list + seed.copy(id = UUID.randomUUID().toString())
        }
        saveBuses(list)
        prefs.edit().putInt("seedVersion", DefaultTimetable.VERSION).apply()
    }

    fun addBus(time: LocalTime, dest: Destination, memo: String, days: Set<DayOfWeek> = Bus.WEEKDAYS) =
        saveBuses(buses() + Bus(UUID.randomUUID().toString(), time, dest, memo, days = days))

    fun updateBus(bus: Bus) = saveBuses(buses().map { if (it.id == bus.id) bus else it })

    fun setExcluded(id: String, excluded: Boolean) =
        saveBuses(buses().map { if (it.id == id) it.copy(excluded = excluded) else it })

    fun deleteBus(id: String) = saveBuses(buses().filterNot { it.id == id })

    /** 같은 노선 + 같은 최초 출발(없으면 같은 탑승 시각)이면 갱신, 아니면 시간표에 추가. */
    fun findSharedBus(routeName: String, firstDeparture: LocalTime?, boarding: LocalTime): Bus? =
        buses().firstOrNull {
            it.routeName == routeName &&
                (if (firstDeparture != null) it.firstDeparture == firstDeparture else it.time == boarding)
        }

    fun upsertSharedBus(
        routeName: String, firstDeparture: LocalTime?, boarding: LocalTime, dest: Destination, days: Set<DayOfWeek>,
    ): Bus {
        val list = buses()
        val existing = list.firstOrNull {
            it.routeName == routeName &&
                (if (firstDeparture != null) it.firstDeparture == firstDeparture else it.time == boarding)
        }
        val bus = (existing ?: Bus(UUID.randomUUID().toString(), boarding, dest)).copy(
            time = boarding, destination = dest, routeName = routeName, firstDeparture = firstDeparture,
            memo = routeName, days = days,
        )
        saveBuses(list.filterNot { it.id == bus.id } + bus)
        return bus
    }

    /** 그날 아침 준비시간(분)을 직접 정한 값. 없으면 씻기 여부로 정함 */
    fun prepMinutesOn(date: LocalDate): Int? = prefs.getInt("prep:$date", -1).takeIf { it >= 0 }

    fun savePrepMinutes(date: LocalDate, minutes: Int?) =
        prefs.edit().apply { if (minutes == null) remove("prep:$date") else putInt("prep:$date", minutes) }.apply()

    /** 노선별 '최초 출발 → 우리 정류장' 소요(분). 공유받을 때마다 학습 */
    fun routeOffset(routeName: String): Int? =
        prefs.getInt("offset:$routeName", -1).takeIf { it >= 0 }

    fun saveRouteOffset(routeName: String, minutes: Int) =
        prefs.edit().putInt("offset:$routeName", minutes).apply()

    /** 지금까지 기억한 노선 이름들 */
    fun routeNames(): List<String> = buses().map { it.routeName }.filter { it.isNotEmpty() }.distinct()

    // ---------- weekday defaults ----------
    fun weekdayDefaults(): Map<DayOfWeek, WeekdayDefault> {
        val stored = arr("weekdays").associate {
            val d = DayOfWeek.valueOf(it.getString("day"))
            d to WeekdayDefault(
                day = d,
                wakeTime = it.optString("wake").takeIf { s -> s.isNotEmpty() }?.let(LocalTime::parse),
                plan = runCatching { PlanType.valueOf(it.optString("plan")) }.getOrDefault(PlanType.AUTO),
                busId = it.optString("bus").takeIf { s -> s.isNotEmpty() },
                shower = it.optBoolean("shower", true),
            )
        }
        return DayOfWeek.entries.associateWith { stored[it] ?: WeekdayDefault(it) }
    }

    fun saveWeekdayDefault(w: WeekdayDefault) {
        val all = weekdayDefaults().toMutableMap()
        all[w.day] = w
        put("weekdays", all.values.map {
            JSONObject().put("day", it.day.name).put("wake", it.wakeTime?.toString() ?: "")
                .put("plan", it.plan.name).put("bus", it.busId ?: "").put("shower", it.shower)
        })
    }

    // ---------- day overrides ----------
    fun overrides(): Map<LocalDate, DayOverride> = arr("overrides").associate {
        val d = LocalDate.parse(it.getString("date"))
        d to DayOverride(
            date = d,
            plan = runCatching { PlanType.valueOf(it.getString("plan")) }.getOrDefault(PlanType.AUTO),
            busId = it.optString("bus").takeIf { s -> s.isNotEmpty() },
            wakeTime = it.optString("wake").takeIf { s -> s.isNotEmpty() }?.let(LocalTime::parse),
            shower = optBool(it, "shower"),
        )
    }

    fun saveOverride(o: DayOverride?, date: LocalDate) {
        val all = overrides().toMutableMap()
        if (o == null) all.remove(date) else all[date] = o
        // 오래된 것은 정리
        val cutoff = LocalDate.now().minusDays(30)
        put("overrides", all.values.filter { it.date.isAfter(cutoff) }.map {
            JSONObject().put("date", it.date.toString()).put("plan", it.plan.name)
                .put("bus", it.busId ?: "").put("wake", it.wakeTime?.toString() ?: "")
                .put("shower", it.shower?.toString() ?: "")
        })
    }

    // ---------- records ----------
    fun records(): List<SleepRecord> = arr("records").map {
        SleepRecord(
            date = LocalDate.parse(it.getString("date")),
            bedTime = it.optString("bed").takeIf { s -> s.isNotEmpty() }?.let(LocalDateTime::parse),
            wakeTime = it.optString("wake").takeIf { s -> s.isNotEmpty() }?.let(LocalDateTime::parse),
            busId = it.optString("bus").takeIf { s -> s.isNotEmpty() },
            shower = optBool(it, "shower"),
        )
    }.sortedByDescending { it.date }

    fun saveRecord(r: SleepRecord) {
        val all = records().filterNot { it.date == r.date } + r
        val cutoff = LocalDate.now().minusDays(120)
        put("records", all.filter { it.date.isAfter(cutoff) }.map {
            JSONObject().put("date", it.date.toString())
                .put("bed", it.bedTime?.toString() ?: "")
                .put("wake", it.wakeTime?.toString() ?: "")
                .put("bus", it.busId ?: "")
                .put("shower", it.shower?.toString() ?: "")
        })
    }

    fun deleteRecord(date: LocalDate) {
        put("records", records().filterNot { it.date == date }.map {
            JSONObject().put("date", it.date.toString())
                .put("bed", it.bedTime?.toString() ?: "")
                .put("wake", it.wakeTime?.toString() ?: "")
                .put("bus", it.busId ?: "")
                .put("shower", it.shower?.toString() ?: "")
        })
    }

    // ---------- settings ----------
    fun settings(): Settings = Settings(
        targetSleepMinutes = prefs.getInt("targetSleep", 450),
        fallAsleepMinutes = prefs.getInt("fallAsleep", 15),
        cycleMinutes = prefs.getInt("cycle", 90),
        prepShowerMinutes = prefs.getInt("prepShower", 30),
        prepQuickMinutes = prefs.getInt("prepQuick", 10),
        walkMinutes = prefs.getInt("walk", 7),
        bufferMinutes = prefs.getInt("buffer", 3),
        stopName = prefs.getString("stopName", null) ?: "한신더휴 2215동",
        autoUpdate = prefs.getBoolean("autoUpdate", true),
    )

    fun saveSettings(s: Settings) = prefs.edit()
        .putInt("targetSleep", s.targetSleepMinutes)
        .putInt("fallAsleep", s.fallAsleepMinutes)
        .putInt("cycle", s.cycleMinutes)
        .putInt("prepShower", s.prepShowerMinutes)
        .putInt("prepQuick", s.prepQuickMinutes)
        .putInt("walk", s.walkMinutes)
        .putInt("buffer", s.bufferMinutes)
        .putString("stopName", s.stopName)
        .putBoolean("autoUpdate", s.autoUpdate)
        .apply()

    // ---------- 공유 진단 ----------
    /** 마지막으로 공유 받은 원문 (진단용) */
    var lastShareRaw: String?
        get() = prefs.getString("lastShareRaw", null)
        set(v) = prefs.edit().putString("lastShareRaw", v).apply()

        // ---------- helpers ----------
    private fun optBool(o: JSONObject, key: String): Boolean? = when (o.optString(key, "")) {
        "true" -> true
        "false" -> false
        else -> null
    }

    private fun arr(key: String): List<JSONObject> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val a = JSONArray(raw)
            (0 until a.length()).map { a.getJSONObject(it) }
        }.getOrDefault(emptyList())
    }

    private fun put(key: String, list: List<JSONObject>) {
        val a = JSONArray()
        list.forEach { a.put(it) }
        prefs.edit().putString(key, a.toString()).apply()
    }
}
