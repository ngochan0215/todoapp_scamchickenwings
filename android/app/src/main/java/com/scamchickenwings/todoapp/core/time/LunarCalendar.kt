package com.scamchickenwings.todoapp.core.time

import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/** A day of the Vietnamese lunar calendar (âm lịch). [isLeapMonth] marks a tháng nhuận. */
data class LunarDate(val day: Int, val month: Int, val year: Int, val isLeapMonth: Boolean = false) {
    /** Day 15, rằm. */
    val isFullMoon: Boolean get() = day == 15

    /** Day 1, mùng 1. */
    val isNewMoon: Boolean get() = day == 1
}

/**
 * G02: solar to lunar dates, offline. Hồ Ngọc Đức's month rules (astronomical new moons and solar
 * terms) with Jean Meeus's precise formulas, at Vietnam's UTC+7, which is what Vietnamese wall calendars use; the
 * Chinese calendar (UTC+8) can differ by a day. Pure Kotlin, no Android imports.
 */
object LunarCalendar {
    /** Vietnam's time zone, in hours. Fixed: the lunar date does not follow the phone's zone. */
    private const val VIETNAM_ZONE = 7.0

    fun fromSolar(date: LocalDate): LunarDate {
        val dayNumber = julianDay(date)
        // Counted with the mean month, so it can be one off either way: 7 May 2054 is a day before new moon k.
        var k = floor((dayNumber - 2415021.076998695) / 29.530588853).toInt() + 1
        while (newMoonDay(k) > dayNumber) k--
        val monthStart = newMoonDay(k)
        var a11 = lunarMonth11(date.year)
        var b11 = a11
        var lunarYear: Int
        if (a11 >= monthStart) {
            lunarYear = date.year
            a11 = lunarMonth11(date.year - 1)
        } else {
            lunarYear = date.year + 1
            b11 = lunarMonth11(date.year + 1)
        }
        val day = dayNumber - monthStart + 1
        val diff = floor((monthStart - a11) / 29.0).toInt()
        var leap = false
        var month = diff + 11
        if (b11 - a11 > 365) {
            val leapDiff = leapMonthOffset(a11)
            if (diff >= leapDiff) {
                month = diff + 10
                leap = diff == leapDiff
            }
        }
        if (month > 12) month -= 12
        if (month >= 11 && diff < 4) lunarYear -= 1
        return LunarDate(day, month, lunarYear, leap)
    }

    /** Julian day number at noon of [date]. */
    private fun julianDay(date: LocalDate): Int = (date.toEpochDay() + 2440588).toInt()

    /**
     * The day (Julian day number, local to UTC+7) of the [k]th new moon after January 1900. Uses
     * Meeus's full new-moon series (chapter 49, accurate to seconds): the shorter series in the
     * usual published code is minutes off, which moves a new moon near midnight to the wrong day
     * (21 March 2023, so 2023 got leap month 1 instead of 2).
     */
    private fun newMoonDay(k: Int): Int = floor(newMoonUt(k - MEEUS_K_OFFSET) + 0.5 + VIETNAM_ZONE / 24).toInt()

    /** Meeus's k counts from the new moon of 6 January 2000; ours from January 1900. */
    private const val MEEUS_K_OFFSET = 1237

    /** The new moon [k] lunations after 6 January 2000, as a Julian date in UT. */
    private fun newMoonUt(k: Int): Double {
        val t = k / 1236.85
        val t2 = t * t
        val t3 = t2 * t
        val t4 = t3 * t
        var jde = 2451550.09766 + 29.530588861 * k + 0.00015437 * t2 - 0.000000150 * t3 + 0.00000000073 * t4
        val e = 1 - 0.002516 * t - 0.0000074 * t2
        val m = rad(2.5534 + 29.10535670 * k - 0.0000014 * t2 - 0.00000011 * t3)
        val mp = rad(201.5643 + 385.81693528 * k + 0.0107582 * t2 + 0.00001238 * t3 - 0.000000058 * t4)
        val f = rad(160.7108 + 390.67050284 * k - 0.0016118 * t2 - 0.00000227 * t3 + 0.000000011 * t4)
        val om = rad(124.7746 - 1.56375588 * k + 0.0020672 * t2 + 0.00000215 * t3)
        jde += -0.40720 * sin(mp) + 0.17241 * e * sin(m) + 0.01608 * sin(2 * mp) + 0.01039 * sin(2 * f) +
            0.00739 * e * sin(mp - m) - 0.00514 * e * sin(mp + m) + 0.00208 * e * e * sin(2 * m) -
            0.00111 * sin(mp - 2 * f) - 0.00057 * sin(mp + 2 * f) + 0.00056 * e * sin(2 * mp + m) -
            0.00042 * sin(3 * mp) + 0.00042 * e * sin(m + 2 * f) + 0.00038 * e * sin(m - 2 * f) -
            0.00024 * e * sin(2 * mp - m) - 0.00017 * sin(om) - 0.00007 * sin(mp + 2 * m) +
            0.00004 * sin(2 * mp - 2 * f) + 0.00004 * sin(3 * m) + 0.00003 * sin(mp + m - 2 * f) +
            0.00003 * sin(2 * mp + 2 * f) - 0.00003 * sin(mp + m + 2 * f) + 0.00003 * sin(mp - m + 2 * f) -
            0.00002 * sin(mp - m - 2 * f) - 0.00002 * sin(3 * mp + m) + 0.00002 * sin(4 * mp)
        // Planetary arguments
        PLANETARY.forEachIndexed { i, (base, perK, coefficient) ->
            val angle = base + perK * k - if (i == 0) 0.009173 * t2 else 0.0
            jde += coefficient * sin(rad(angle))
        }
        return jde - deltaT(jde)
    }

    private val PLANETARY = listOf(
        Triple(299.77, 0.107408, 0.000325), Triple(251.88, 0.016321, 0.000165),
        Triple(251.83, 26.651886, 0.000164), Triple(349.42, 36.412478, 0.000126),
        Triple(84.66, 18.206239, 0.000110), Triple(141.74, 53.303771, 0.000062),
        Triple(207.14, 2.453732, 0.000060), Triple(154.84, 7.306860, 0.000056),
        Triple(34.52, 27.261239, 0.000047), Triple(207.19, 0.121824, 0.000042),
        Triple(291.34, 1.844379, 0.000040), Triple(161.72, 24.198154, 0.000037),
        Triple(239.56, 25.513099, 0.000035), Triple(331.55, 3.592518, 0.000023),
    )

    /**
     * Which of the 12 thirty-degree sectors the sun's apparent longitude is in at the start of
     * [dayNumber] in UTC+7 (Meeus chapter 25, with nutation and aberration).
     */
    private fun sunSector(dayNumber: Int): Int {
        val ut = dayNumber - 0.5 - VIETNAM_ZONE / 24
        val t = (ut + deltaT(ut) - 2451545.0) / 36525
        val t2 = t * t
        val l0 = 280.46646 + 36000.76983 * t + 0.0003032 * t2
        val m = rad(357.52911 + 35999.05029 * t - 0.0001537 * t2)
        val c = (1.914602 - 0.004817 * t - 0.000014 * t2) * sin(m) + (0.019993 - 0.000101 * t) * sin(2 * m) +
            0.000289 * sin(3 * m)
        val omega = rad(125.04 - 1934.136 * t)
        val longitude = (l0 + c - 0.00569 - 0.00478 * sin(omega)).mod(360.0)
        return floor(longitude / 30).toInt()
    }

    /** TT − UT in days (Espenak and Meeus polynomials), for the year of Julian date [jd]. */
    private fun deltaT(jd: Double): Double {
        val y = 2000 + (jd - 2451545.0) / 365.25
        val seconds = when {
            y < 1920 -> (y - 1900).let { -2.79 + 1.494119 * it - 0.0598939 * it * it + 0.0061966 * it * it * it - 0.000197 * it * it * it * it }
            y < 1941 -> (y - 1920).let { 21.20 + 0.84493 * it - 0.076100 * it * it + 0.0020936 * it * it * it }
            y < 1961 -> (y - 1950).let { 29.07 + 0.407 * it - it * it / 233 + it * it * it / 2547 }
            y < 1986 -> (y - 1975).let { 45.45 + 1.067 * it - it * it / 260 - it * it * it / 718 }
            y < 2005 -> (y - 2000).let {
                63.86 + 0.3345 * it - 0.060374 * it * it + 0.0017275 * it * it * it +
                    0.000651814 * it * it * it * it + 0.00002373599 * it * it * it * it * it
            }
            y < 2050 -> (y - 2000).let { 62.92 + 0.32217 * it + 0.005589 * it * it }
            else -> ((y - 1820) / 100).let { -20 + 32 * it * it - 0.5628 * (2150 - y) }
        }
        return seconds / 86400
    }

    private fun rad(degrees: Double): Double = degrees * PI / 180

    /** The first day of lunar month 11 (the month with the winter solstice) that starts in [year]. */
    private fun lunarMonth11(year: Int): Int {
        val off = julianDay(LocalDate.of(year, 12, 31)) - 2415021
        val k = floor(off / 29.530588853).toInt()
        val newMoon = newMoonDay(k)
        return if (sunSector(newMoon) >= 9) newMoonDay(k - 1) else newMoon
    }

    /** In a 13-month year starting at [a11], how many months after month 11 the leap month comes. */
    private fun leapMonthOffset(a11: Int): Int {
        val k = floor((a11 - 2415021.076998695) / 29.530588853 + 0.5).toInt()
        var i = 1
        var arc = sunSector(newMoonDay(k + i))
        var last: Int
        do {
            last = arc
            i++
            arc = sunSector(newMoonDay(k + i))
        } while (arc != last && i < 14)
        return i - 1
    }
}
