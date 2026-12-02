package com.vazhniedaty.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Модель и расчёты «Важных дат»: без Android, чтобы их можно было проверять
 * обычными unit-тестами на компьютере. Хранилище — в DatesStore.kt.
 */
internal val DATE_TIME_PATTERN = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale("ru"))
internal val SHORT_DATE_PATTERN = DateTimeFormatter.ofPattern("d MMM yyyy", Locale("ru"))

internal data class ImportantDate(
    val id: Long,
    val title: String,
    val startedAt: LocalDateTime,
    val notes: String = ""
)

internal data class Elapsed(val years: Int, val months: Int, val days: Int, val hours: Int, val minutes: Int)

// ---------------------------------------------------------------------------
// Расчёт «сколько прошло»
// ---------------------------------------------------------------------------

internal fun elapsedFor(start: LocalDateTime): Elapsed {
    val now = LocalDateTime.now()
    if (start.isAfter(now)) return Elapsed(0, 0, 0, 0, 0)
    var period = Period.between(start.toLocalDate(), now.toLocalDate())
    var anchor = start.plusYears(period.years.toLong()).plusMonths(period.months.toLong()).plusDays(period.days.toLong())
    if (anchor.isAfter(now)) {
        period = Period.between(start.toLocalDate(), now.toLocalDate().minusDays(1))
        anchor = start.plusYears(period.years.toLong()).plusMonths(period.months.toLong()).plusDays(period.days.toLong())
    }
    val minutes = ChronoUnit.MINUTES.between(anchor, now).coerceAtLeast(0)
    return Elapsed(period.years, period.months, period.days, (minutes / 60).toInt(), (minutes % 60).toInt())
}

internal fun elapsedValues(elapsed: Elapsed): List<Pair<Int, String>> {
    val values = mutableListOf<Pair<Int, String>>()
    if (elapsed.years > 0) values += elapsed.years to plural(elapsed.years, "год", "года", "лет")
    if (elapsed.months > 0 || elapsed.years > 0) values += elapsed.months to plural(elapsed.months, "месяц", "месяца", "месяцев")
    values += elapsed.days to plural(elapsed.days, "день", "дня", "дней")
    values += elapsed.hours to plural(elapsed.hours, "час", "часа", "часов")
    values += elapsed.minutes to plural(elapsed.minutes, "минута", "минуты", "минут")
    return values
}

/** Полное число дней от начала до сегодня (для будущих дат — отрицательное). */
internal fun totalDaysFor(start: LocalDateTime): Int =
    ChronoUnit.DAYS.between(start.toLocalDate(), LocalDate.now()).toInt()

internal val MILESTONES = listOf(
    10, 30, 50, 100, 200, 300, 365, 500, 700, 1000, 1095, 1500, 1825, 2000,
    2555, 3000, 3650, 5000, 7300, 10000, 15000, 20000
)

internal fun milestoneText(item: ImportantDate, totalDays: Int): String? {
    if (totalDays < 0) return null
    val next = MILESTONES.firstOrNull { it > totalDays } ?: return null
    val date = item.startedAt.toLocalDate().plusDays(next.toLong())
    val left = next - totalDays
    val formatted = date.format(SHORT_DATE_PATTERN)
    return if (left <= 365) {
        "Круглая дата: $next дней — $formatted (через $left ${plural(left, "день", "дня", "дней")})"
    } else {
        "Круглая дата: $next дней — $formatted"
    }
}

internal fun plural(number: Int, one: String, few: String, many: String): String {
    val value = kotlin.math.abs(number)
    val n = value % 100
    if (n in 11..14) return many
    return when (value % 10) { 1 -> one; 2, 3, 4 -> few; else -> many }
}

// ---------------------------------------------------------------------------
// Хранение и обмен
// ---------------------------------------------------------------------------

internal fun encodeDates(dates: List<ImportantDate>): String = JSONArray().apply {
    dates.forEach { item ->
        put(JSONObject().apply {
            put("id", item.id)
            put("title", item.title)
            put("startedAt", item.startedAt.toString())
            put("notes", item.notes)
        })
    }
}.toString()

internal fun decodeDates(raw: String?): List<ImportantDate> = runCatching {
    if (raw.isNullOrBlank()) emptyList() else JSONArray(raw).let { array ->
        List(array.length()) { index -> readDate(array.getJSONObject(index), index.toLong()) }
    }
}.getOrDefault(emptyList())

internal fun readDate(item: JSONObject, fallbackId: Long): ImportantDate {
    val time = when {
        item.has("startedAt") -> item.getString("startedAt")
        item.has("start") -> item.getString("start") + "T00:00"
        else -> LocalDateTime.now().toString()
    }
    return ImportantDate(
        id = if (item.has("id")) item.getLong("id") else System.currentTimeMillis() + fallbackId,
        title = item.optString("title", "Без названия"),
        startedAt = LocalDateTime.parse(time),
        notes = item.optString("notes", "")
    )
}

/** Читает и «наш» формат (объект с dates), и голый массив записей. */
internal fun parseDates(text: String): List<ImportantDate>? = runCatching {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return@runCatching emptyList()
    val array = if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed).getJSONArray("dates")
    List(array.length()) { index -> readDate(array.getJSONObject(index), index.toLong()) }
}.getOrNull()

internal fun buildExportJson(dates: List<ImportantDate>): String {
    val root = JSONObject().apply {
        put("app", "com.vazhniedaty.app")
        put("appName", "Важные даты")
        put("schema", 2)
        put("exportedAt", LocalDateTime.now().withNano(0).toString())
        put("count", dates.size)
    }
    val array = JSONArray()
    dates.forEach { item ->
        array.put(JSONObject().apply {
            put("id", item.id)
            put("title", item.title)
            put("startedAt", item.startedAt.toString())
            put("notes", item.notes)
        })
    }
    root.put("dates", array)
    return root.toString(2)
}
