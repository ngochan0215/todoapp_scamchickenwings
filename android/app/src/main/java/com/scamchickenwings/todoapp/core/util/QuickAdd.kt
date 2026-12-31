package com.scamchickenwings.todoapp.core.util

import java.text.Normalizer
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/** G05: what a sentence such as "nộp bài thứ 6 9h" says: "nộp bài", Friday, 09:00. */
data class QuickAddResult(val title: String, val date: LocalDate, val time: LocalTime?, val endTime: LocalTime? = null)

/**
 * G05: finds the day and time in a Vietnamese or English sentence, on the device. Works with and
 * without diacritics. Days are day/month, as in Vietnam. Pure Kotlin.
 *
 * It only suggests, so an unusual sentence may be read wrongly without harm; still, a word that is
 * spelled with other marks ("sang", "tôi", "mãi") is not taken for "sáng", "tối" or "mai".
 */
object QuickAdd {
    /** Null when there is no day or time in [text], or nothing else. */
    fun parse(text: String, now: LocalDateTime): QuickAddResult? {
        val sentence = Sentence(Normalizer.normalize(text, Normalizer.Form.NFC))
        val today = now.toLocalDate()

        val times = sentence.all(TIMES) { it.toTime() }
        val end = times.lastOrNull()?.takeIf { last ->
            times.size > 1 && sentence.isRange(times[times.size - 2].range.last + 1, last.range.first)
        }
        val time = if (end != null) times[times.size - 2] else times.lastOrNull()
        val used = listOfNotNull(time?.range?.let { it.first..(end ?: time).range.last })
        val date = sentence.all(DATES) { it.toDate(today) }
            .lastOrNull { found -> used.none { found.range.first <= it.last && found.range.last >= it.first } }
        if (date == null && time == null) return null

        // "tối mai 8h": the part of the day belongs to the date, but says which 8 o'clock is meant.
        // "8h-10h tối": said once, it goes for both ends.
        val at = time?.value?.let { it.at(it.part ?: end?.value?.part ?: date?.value?.part) }
        if (time != null && at == null) return null
        val until = end?.value?.let { it.at(it.part ?: time?.value?.part ?: date?.value?.part) }?.takeIf { at != null && it > at }
        val day = when {
            date != null -> date.value.on(today, at != null && at < now.toLocalTime())
            at!! < now.toLocalTime() -> today.plusDays(1)
            else -> today
        }
        val title = sentence.without(used + listOfNotNull(date?.range))
        return if (title.isEmpty()) null else QuickAddResult(title, day, at, until)
    }

    /** The text beside a copy without marks and capitals, letter for letter, so positions are the same. */
    private class Sentence(private val text: String) {
        private val plain = String(CharArray(text.length) { plain(text[it]) })
        private val hasMarks = text.indices.any { text[it].lowercaseChar() != plain[it] }

        /** The matches that [read] can make sense of, in order; of two at one place, only the longer. */
        fun <T : Any> all(patterns: List<Regex>, read: (MatchResult) -> T?): List<Found<T>> =
            patterns
                .flatMap { it.findAll(plain) }
                .filter { spelledAsMeant(it.range) }
                .mapNotNull { match -> read(match)?.let { Found(match.range, it) } }
                .let { found ->
                    found.filterNot { a -> found.any { b -> b !== a && b.covers(a) } }.distinctBy { it.range }.sortedBy { it.range.last }
                }

        /** Whether what stands between two times makes them a start and an end: "9h-11h", "9h đến 11h". */
        fun isRange(from: Int, to: Int): Boolean = from <= to && plain.substring(from, to).trim() in RANGE_WORDS

        private fun spelledAsMeant(range: IntRange): Boolean = WORD.findAll(plain, range.first)
            .takeWhile { it.range.first <= range.last }
            .all { word ->
                val meant = MARKED[word.value] ?: return@all true
                val written = text.substring(word.range)
                when {
                    // "gọi Mai chiều nay": a name inside the sentence.
                    word.value == "mai" && written[0].isUpperCase() && word.range.first > 0 -> false
                    // Without marks it is nearly always "một", one.
                    word.value == "mot" && !hasMarks -> "ngay" in plain.substring(range)
                    hasMarks -> written.lowercase() in meant
                    else -> true
                }
            }

        fun without(ranges: List<IntRange>): String =
            text.filterIndexed { index, _ -> ranges.none { index in it } }
                .replace(Regex("\\s+"), " ")
                .replace(Regex("\\s+([,.;])"), "$1")
                .trim(' ', ',', ';', '-', '–')

        private fun plain(letter: Char): Char = when (val lower = letter.lowercaseChar()) {
            'đ' -> 'd'
            else -> Normalizer.normalize(lower.toString(), Normalizer.Form.NFD)[0]
        }
    }

    private class Found<T>(val range: IntRange, val value: T) {
        fun covers(other: Found<T>): Boolean =
            range.first <= other.range.first && range.last >= other.range.last && range != other.range
    }

    private enum class Part { MORNING, NOON, AFTERNOON, EVENING, NIGHT }

    /** [isExact]: written so that it can only mean the morning. [isFixed]: "9pm" and "noon" need no part of the day. */
    private class Hour(val hour: Int, val minute: Int, val part: Part?, val isExact: Boolean = true, val isFixed: Boolean = false) {
        fun at(part: Part?): LocalTime? {
            val h = when {
                isFixed -> hour
                part == null -> if (!isExact && hour in 1..5) hour + 12 else hour // "họp 3h" is in the afternoon
                hour > 12 -> hour
                part == Part.MORNING -> hour % 12
                part == Part.NOON -> if (hour in 1..3) hour + 12 else hour
                part == Part.AFTERNOON -> hour % 12 + 12
                // Midnight ends the day that was named, so it is the day's last minute.
                hour == 12 -> return if (minute == 0) LocalTime.of(23, 59) else null
                part == Part.EVENING -> hour + 12
                else -> if (hour in 0..4) hour else hour + 12
            }
            return if (h in 0..23 && minute in 0..59) LocalTime.of(h, minute) else null
        }
    }

    /** [on] gives the day; a weekday or date that is today moves on when its time has [passed]. */
    private class Day(val part: Part?, val on: (today: LocalDate, passed: Boolean) -> LocalDate)

    private const val PART = "(?:sang|trua|chieu|toi|dem)"
    private const val FROM = "(?<![\\p{L}\\d/:.])"
    private const val TO = "(?![\\p{L}\\d/:])"
    private val WORD = Regex("[a-z]+")

    /** Common words that mean something else with other marks. */
    private val MARKED = mapOf(
        "sang" to setOf("sáng"), "toi" to setOf("tối", "tới"), "dem" to setOf("đêm"), "chieu" to setOf("chiều"),
        "trua" to setOf("trưa"), "mai" to setOf("mai"), "mot" to setOf("mốt"), "may" to setOf("may"), "han" to setOf("hạn"),
        "thu" to setOf("thứ"), "mon" to setOf("mon"), "sat" to setOf("sat"), "sun" to setOf("sun"),
    )

    private const val HOUR_VI = "(?:(?:vao |luc |at )+)?(?<h>\\d{1,2}) ?(?:h|gio)(?: ?(?<m>\\d{2})| (?<half>ruoi))?"
    private const val CLOCK = "(?:(?:vao |luc |at |by )+)?(?<h>\\d{1,2}):(?<m>\\d{2})"

    /** In "8h tối nay" the evening goes with the day. */
    private const val NOT_OF_DAY = "(?! (?:nay|mai|mot)(?![a-z]))"

    private val RANGE_WORDS = setOf("-", "–", "den", "to")

    private val TIMES: List<Regex> = listOf(
        // 9h, 9h30, 9 giờ 30, 9 giờ rưỡi, 8h tối; each also alone, for "9h sang nhà Lan"
        "$HOUR_VI(?: (?<part>$PART)$NOT_OF_DAY)",
        HOUR_VI,
        // 9:30, 21:00, 9:30 pm
        "$CLOCK(?: (?<part>$PART)$NOT_OF_DAY)",
        "$CLOCK(?: ?(?<ap>am|pm))?",
        // 9am, 9 pm
        "(?:(?:at |by )+)?(?<h>\\d{1,2}) ?(?<ap>am|pm)",
        // at 9
        "at (?<h>\\d{1,2})",
        "(?:at )?(?<word>noon|midnight)",
    ).map { Regex(FROM + it + TO) }

    private fun MatchResult.toTime(): Hour? {
        when (get("word")) {
            "noon" -> return Hour(12, 0, null, isFixed = true)
            "midnight" -> return Hour(12, 0, Part.NIGHT)
        }
        val digits = get("h") ?: return null
        val hour = digits.toInt()
        val minute = get("m")?.toInt() ?: if (get("half") != null) 30 else 0
        if (hour > 23 || minute > 59) return null
        return when (get("ap")) {
            "am" -> if (hour in 1..12) Hour(hour % 12, minute, null, isFixed = true) else null
            "pm" -> if (hour in 1..12) Hour(hour % 12 + 12, minute, null, isFixed = true) else null
            // "03:00" is how a clock writes the night.
            else -> Hour(hour, minute, get("part")?.toPart(), isExact = digits.startsWith("0"))
        }
    }

    private const val MONTHS = "jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?"
    private const val BEFORE_VI = "(?:(?:vao|truoc|han) )*"
    private const val BEFORE_EN = "(?:(?:on|by|before|due) )*"

    /** In "thứ 6 ngày 15/1" the date is what counts. */
    private const val WEEKDAY_VI = "(?:(?:thu (?:[2-7]|hai|ba|tu|nam|sau|bay)|t[2-7]|chu nhat|cn),? )?"

    /** "mỗi thứ 2" is a repeating todo, which one deadline cannot say. */
    private const val NOT_REPEATING = "(?<!moi )(?<!hang )(?<!every )"

    private val DATES: List<Regex> = listOf(
        "$BEFORE_VI(?:(?<part>$PART) )?hom nay",
        "$BEFORE_VI(?<part>$PART) (?<rel>nay|mai|mot)",
        "$BEFORE_VI(?:ngay )?(?<rel>mai|mot|(?<=ngay )kia)(?: (?<part>$PART))",
        "$BEFORE_VI(?:ngay )?(?<rel>mai|mot|(?<=ngay )kia)",
        "$BEFORE_VI(?:(?<part>$PART) )?(?:thu (?<vi>[2-7]|hai|ba|tu|nam|sau|bay)|t(?<vi>[2-7])|(?<sun>chu nhat|cn))(?: (?<week>tuan (?:sau|toi|nay)|nay|toi))?"
            .replace("t(?<vi>", "t(?<vi2>"),
        "$BEFORE_VI(?:cuoi tuan)(?: (?<week>sau|toi|nay))?",
        "$BEFORE_VI$WEEKDAY_VI(?:ngay )?(?<d>\\d{1,2})[/](?<mo>\\d{1,2})(?:[/](?<y>\\d{4}))?",
        "$BEFORE_VI$WEEKDAY_VI(?:ngay )?(?<d>\\d{1,2}) thang (?<mo>\\d{1,2})(?: nam (?<y>\\d{4}))?",
        "$BEFORE_VI${WEEKDAY_VI}ngay (?<d>\\d{1,2})",
        "(?<n>\\d{1,2}) (?<unit>ngay|tuan) (?:nua|toi)",
        "tuan (?<nextweek>sau|toi)",
        "$BEFORE_EN(?<en>today|tonight|tomorrow night|tomorrow morning|tomorrow afternoon|tomorrow evening|tomorrow|tmr|day after tomorrow|the day after tomorrow)",
        "$BEFORE_EN(?:(?<week>next|this) )?(?<day>mon|tues?|wed(?:nes)?|thu(?:rs)?|fri|sat(?:ur)?|sun)day(?: (?<part>morning|afternoon|evening|night))?",
        // Short names are also words ("sun", "sat"), so they need something that makes them a day.
        "(?:(?:(?:on|by|before|due) )+(?:(?<week>next|this) )?|(?<week2>next|this) )(?<day>mon|tue|wed|thu|fri|sat|sun)",
        "(?<day>mon|tue|wed|fri|sat|sun)(?= *(?:at )?\\d| *$)",
        "in (?<n>\\d{1,2}|an?|one|two|three) (?<unit>days?|weeks?)",
        "next (?<nextweek>week)",
        "(?:this )?(?<weekend>weekend)",
        "$BEFORE_EN(?<mname>$MONTHS) (?<d>\\d{1,2})(?:st|nd|rd|th)?(?:,? (?<y>\\d{4}))?",
        "$BEFORE_EN(?<d>\\d{1,2})(?:st|nd|rd|th)? (?<mname>$MONTHS)(?: (?<y>\\d{4}))?",
        "$BEFORE_EN(?<y>\\d{4})-(?<mo>\\d{2})-(?<d>\\d{2})",
    ).map { Regex(FROM + NOT_REPEATING + it + TO) }

    private fun MatchResult.toDate(today: LocalDate): Day? {
        val part = get("part")?.toPart()
        val nextWeek = (get("week") ?: get("week2"))?.let { "sau" in it || "toi" in it || it == "next" } == true
        weekday()?.let { return Day(part) { day, passed -> weekdayFrom(day, it, nextWeek, passed) } }
        get("rel")?.let { rel ->
            val days = when (rel) { "nay" -> 0L; "mai" -> 1L; else -> 2L }
            return Day(part) { day, _ -> day.plusDays(days) }
        }
        get("en")?.let { words ->
            val days = when { "after" in words && "afternoon" !in words -> 2L; words == "today" || words == "tonight" -> 0L; else -> 1L }
            return Day(if (words == "tonight") Part.EVENING else words.substringAfter(' ', "").toPart()) { day, _ -> day.plusDays(days) }
        }
        get("n")?.let { n ->
            val count = n.toLongOrNull() ?: when (n) { "two" -> 2L; "three" -> 3L; else -> 1L }
            val weeks = get("unit")!!.let { it == "tuan" || it.startsWith("week") }
            return Day(null) { day, _ -> if (weeks) day.plusWeeks(count) else day.plusDays(count) }
        }
        if (get("nextweek") != null) return Day(null) { day, _ -> day.plusWeeks(1) }
        get("d")?.let { d -> return calendarDay(d.toInt(), get("mo")?.toInt() ?: get("mname")?.toMonth(), get("y")?.toInt(), today) }
        if ("hom nay" in value) return Day(part) { day, _ -> day }
        // What is left is the weekend, which starts on Saturday.
        return Day(null) { day, _ -> weekdayFrom(day, DayOfWeek.SATURDAY, nextWeek, false) }
    }

    private fun weekdayFrom(today: LocalDate, wanted: DayOfWeek, nextWeek: Boolean, passed: Boolean): LocalDate = when {
        nextWeek -> today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)).with(TemporalAdjusters.nextOrSame(wanted))
        passed -> today.with(TemporalAdjusters.next(wanted))
        else -> today.with(TemporalAdjusters.nextOrSame(wanted))
    }

    private fun MatchResult.weekday(): DayOfWeek? {
        if (get("sun") != null) return DayOfWeek.SUNDAY
        (get("vi") ?: get("vi2"))?.let { name ->
            return DayOfWeek.of((name.toIntOrNull() ?: (VI_DAYS.indexOf(name) + 2)) - 1)
        }
        val english = get("day") ?: return null
        return DayOfWeek.entries.first { it.name.startsWith(english.take(3).uppercase()) }
    }

    private val VI_DAYS = listOf("hai", "ba", "tu", "nam", "sau", "bay")

    /** Without a year, or a month, the next time that day comes. Null for a day that does not exist. */
    private fun calendarDay(day: Int, month: Int?, year: Int?, today: LocalDate): Day? {
        fun date(y: Int, m: Int): LocalDate? = try {
            LocalDate.of(y, m, day)
        } catch (_: DateTimeException) {
            null
        }
        val found = when {
            month == null -> (0L..2L).map { today.withDayOfMonth(1).plusMonths(it) }
                .mapNotNull { date(it.year, it.monthValue) }.firstOrNull { it >= today }
            year != null -> date(year, month)?.takeIf { it >= today }
            // Up to eight years, for 29 February.
            else -> (0..8).mapNotNull { date(today.year + it, month) }.firstOrNull { it >= today }
        } ?: return null
        return Day(null) { _, _ -> found }
    }

    private fun String.toMonth(): Int = MONTH_NAMES.indexOf(take(3)) + 1

    private val MONTH_NAMES = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

    private fun String.toPart(): Part? = when (this) {
        "sang", "morning" -> Part.MORNING
        "trua" -> Part.NOON
        "chieu", "afternoon" -> Part.AFTERNOON
        "toi", "evening" -> Part.EVENING
        "dem", "night" -> Part.NIGHT
        else -> null
    }

    /** Null too when the pattern has no such group. */
    private operator fun MatchResult.get(name: String): String? = try {
        groups[name]?.value
    } catch (_: IllegalArgumentException) {
        null
    }
}
