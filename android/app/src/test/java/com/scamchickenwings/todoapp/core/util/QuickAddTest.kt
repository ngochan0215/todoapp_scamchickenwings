package com.scamchickenwings.todoapp.core.util

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** G05. Now is Tuesday 29 December 2026, 10:00. */
class QuickAddTest {
    private val now = LocalDateTime.of(2026, 12, 29, 10, 0)

    /** "title|date|time" or "title|date|start-end"; "-" when nothing is suggested. */
    private fun read(text: String): String = QuickAdd.parse(text, now)?.let {
        listOf(it.title, it.date, listOfNotNull(it.time, it.endTime).joinToString("-")).joinToString("|")
    } ?: "-"

    private fun check(vararg cases: Pair<String, String>) =
        assertEquals(cases.joinToString("\n") { "${it.first} => ${it.second}" }, cases.joinToString("\n") { "${it.first} => ${read(it.first)}" })

    @Test fun `Vietnamese days, with and without marks`() = check(
        "nộp bài thứ 6 9h" to "nộp bài|2027-01-01|09:00",
        "nop bai thu 6 9h" to "nop bai|2027-01-01|09:00",
        "Nộp bài trước thứ sáu" to "Nộp bài|2027-01-01|",
        "họp nhóm t2 14h30" to "họp nhóm|2027-01-04|14:30",
        "đi chợ chủ nhật" to "đi chợ|2027-01-03|",
        "giặt đồ CN 8h sáng" to "giặt đồ|2027-01-03|08:00",
        "mua sữa hôm nay" to "mua sữa|2026-12-29|",
        "gọi mẹ ngày mai" to "gọi mẹ|2026-12-30|",
        "gọi mẹ ngày kia lúc 8h tối" to "gọi mẹ|2026-12-31|20:00",
        "thi thử thứ 3 tuần sau" to "thi thử|2027-01-05|",
        "khám răng thứ 4 tuần tới 3h chiều" to "khám răng|2027-01-06|15:00",
        "dọn nhà cuối tuần" to "dọn nhà|2027-01-02|",
        "đóng học phí 3 ngày nữa" to "đóng học phí|2027-01-01|",
        "thứ 6 nộp bài" to "nộp bài|2027-01-01|",
    )

    @Test fun `dates are day before month, and the next one that comes`() = check(
        "nộp đồ án 15/1" to "nộp đồ án|2027-01-15|",
        "nộp đồ án thứ 6 ngày 15/1 lúc 9h" to "nộp đồ án|2027-01-15|09:00",
        "trả sách ngày 5" to "trả sách|2027-01-05|",
        "sinh nhật Lan 30 tháng 12" to "sinh nhật Lan|2026-12-30|",
        "bay 05/02/2027 6:30" to "bay|2027-02-05|06:30",
        "sai 31/2" to "-",
        "cũ 5/1/2020" to "-",
    )

    @Test fun `times and the part of the day`() = check(
        "xem phim tối nay 8h" to "xem phim|2026-12-29|20:00",
        "xem phim 8h tối nay" to "xem phim|2026-12-29|20:00",
        "chạy bộ 6h sáng mai" to "chạy bộ|2026-12-30|06:00",
        "họp 3h" to "họp|2026-12-29|15:00",
        "họp 9 giờ rưỡi" to "họp|2026-12-30|09:30",
        "họp 14:00" to "họp|2026-12-29|14:00",
        "nộp bài 12h đêm nay" to "nộp bài|2026-12-29|23:59",
        "ăn trưa 12h trưa mai" to "ăn trưa|2026-12-30|12:00",
        "sai 25h" to "-",
    )

    @Test fun `a start and an end`() = check(
        "học nhóm 13h-15h mai" to "học nhóm|2026-12-30|13:00-15:00",
        "học nhóm thứ 5 7h đến 9h tối" to "học nhóm|2026-12-31|19:00-21:00",
        "team sync tomorrow 2pm to 3:30pm" to "team sync|2026-12-30|14:00-15:30",
    )

    @Test fun `English`() = check(
        "call mom tomorrow at 9am" to "call mom|2026-12-30|09:00",
        "submit report by friday 5pm" to "submit report|2027-01-01|17:00",
        "gym next monday" to "gym|2027-01-04|",
        "dinner tonight at 8" to "dinner|2026-12-29|20:00",
        "pay rent Jan 5" to "pay rent|2027-01-05|",
        "trip in 2 weeks" to "trip|2027-01-12|",
        "lunch noon tomorrow" to "lunch|2026-12-30|12:00",
        "call mom at 9am" to "call mom|2026-12-30|09:00",
        "visa day after tomorrow" to "visa|2026-12-31|",
    )

    @Test fun `ordinary words are left alone`() = check(
        "mua sữa" to "-",
        "tôi sang nhà bà" to "-",
        "gọi Mai" to "-",
        "gọi Mai chiều nay" to "gọi Mai|2026-12-29|",
        "9h sang nhà bà" to "sang nhà bà|2026-12-30|09:00",
        "thu 10 triệu tiền nhà" to "-",
        "mua mot cai ao" to "-",
        "nghe bài Mãi mãi" to "-",
        "món 3 chén" to "-",
        "tưới cây mỗi thứ 2" to "-",
        "water plants every monday" to "-",
        "read chapter 5" to "-",
        "buy sun cream" to "-",
        "" to "-",
    )

    @Test fun `only a day or time is no todo yet`() = check("mai 9h" to "-", "thứ 6" to "-")

    @Test fun `today's weekday moves on a week once its time has passed`() {
        assertEquals(LocalDate.of(2027, 1, 5), QuickAdd.parse("họp thứ 3 9h", now)!!.date)
        assertEquals(LocalDate.of(2026, 12, 29), QuickAdd.parse("họp thứ 3 11h", now)!!.date)
    }

    @Test fun `marks typed as separate characters read the same`() {
        val split = java.text.Normalizer.normalize("nộp bài thứ 6 9h", java.text.Normalizer.Form.NFD)
        assertEquals(QuickAddResult("nộp bài", LocalDate.of(2027, 1, 1), LocalTime.of(9, 0)), QuickAdd.parse(split, now))
    }
}
