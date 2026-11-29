package com.example.util

import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale

data class SimpleDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int,   // 1..31
) : Comparable<SimpleDate> {

    override fun compareTo(other: SimpleDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    fun toIso(): String = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    fun toBr(): String = String.format(Locale.US, "%02d/%02d/%04d", day, month, year)

    fun toDayMonth(): String = String.format(Locale.US, "%02d/%02d", day, month)

    /** Returns 1 = Segunda, 2 = Terça, 3 = Quarta, 4 = Quinta, 5 = Sexta, 6 = Sábado, 7 = Domingo */
    fun isoDayOfWeek(): Int {
        val cal = GregorianCalendar(year, month - 1, day)
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
    }

    fun plusDays(days: Int): SimpleDate {
        val cal = GregorianCalendar(year, month - 1, day)
        cal.add(Calendar.DAY_OF_MONTH, days)
        return SimpleDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun toEpochMillisUtc(): Long {
        val cal = GregorianCalendar(java.util.TimeZone.getTimeZone("UTC"))
        cal.clear()
        cal.set(year, month - 1, day, 12, 0, 0)
        return cal.timeInMillis
    }
}

object DateUtils {
    fun today(): SimpleDate {
        val cal = Calendar.getInstance()
        return SimpleDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

    fun fromUtcMillis(millis: Long): SimpleDate {
        val cal = GregorianCalendar(java.util.TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = millis
        return SimpleDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun parseBr(input: String): SimpleDate? {
        val cleaned = input.trim()
        val parts = cleaned.split("/")
        if (parts.size != 3) return null
        val d = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val y = parts[2].toIntOrNull() ?: return null
        if (y !in 1990..2100 || m !in 1..12 || d !in 1..31) return null
        val cal = GregorianCalendar(y, m - 1, d)
        cal.isLenient = false
        return try {
            val checkY = cal.get(Calendar.YEAR)
            val checkM = cal.get(Calendar.MONTH) + 1
            val checkD = cal.get(Calendar.DAY_OF_MONTH)
            if (checkY == y && checkM == m && checkD == d) SimpleDate(y, m, d) else null
        } catch (_: Exception) {
            null
        }
    }

    fun parseIso(input: String): SimpleDate? {
        val parts = input.trim().split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..31) return null
        return SimpleDate(y, m, d)
    }

    fun isoToBr(iso: String): String = parseIso(iso)?.toBr() ?: iso

    fun isoToDayMonth(iso: String): String = parseIso(iso)?.toDayMonth() ?: iso

    fun generateDatesInRange(
        startBr: String,
        endBr: String,
        weekdays: Set<Int>,
    ): List<SimpleDate> {
        if (weekdays.isEmpty()) return emptyList()
        val start = parseBr(startBr) ?: return emptyList()
        val end = parseBr(endBr) ?: return emptyList()
        if (end < start) return emptyList()

        val result = mutableListOf<SimpleDate>()
        var current = start
        var safety = 0
        while (current <= end && safety < 400) {
            if (current.isoDayOfWeek() in weekdays) {
                result.add(current)
            }
            current = current.plusDays(1)
            safety++
        }
        return result
    }

    fun weekdayShortLabel(day: Int): String = when (day) {
        1 -> "Seg"
        2 -> "Ter"
        3 -> "Qua"
        4 -> "Qui"
        5 -> "Sex"
        6 -> "Sáb"
        7 -> "Dom"
        else -> ""
    }

    fun weekdayFullLabel(day: Int): String = when (day) {
        1 -> "Segunda-feira"
        2 -> "Terça-feira"
        3 -> "Quarta-feira"
        4 -> "Quinta-feira"
        5 -> "Sexta-feira"
        6 -> "Sábado"
        7 -> "Domingo"
        else -> ""
    }

    fun formatGrade(value: Double): String = String.format(Locale("pt", "BR"), "%.2f", value)

    fun parseGrade(text: String): Double? {
        val normalized = text.trim().replace(",", ".")
        return normalized.toDoubleOrNull()
    }
}
