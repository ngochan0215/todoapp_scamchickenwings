package com.scamchickenwings.todoapp.ui.stats

import com.scamchickenwings.todoapp.domain.model.TodoDraft
import com.scamchickenwings.todoapp.domain.stats.DayResult
import com.scamchickenwings.todoapp.ui.report.stickers.StickerPageState
import com.scamchickenwings.todoapp.ui.report.stickers.StickerPageViewModel
import com.scamchickenwings.todoapp.ui.stats.month.MonthHeatState
import com.scamchickenwings.todoapp.ui.stats.month.MonthHeatViewModel
import com.scamchickenwings.todoapp.ui.stats.report.ReportState
import com.scamchickenwings.todoapp.ui.stats.report.ReportViewModel
import java.time.DayOfWeek
import java.time.YearMonth
import com.scamchickenwings.todoapp.ui.ViewModelTest
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** S05 and S12: the weekly report, the monthly heatmap and the sticker page. */
class ReportViewModelsTest : ViewModelTest() {
    @Test fun `the report shows this week and last week, and moves on at midnight on Sunday`() {
        val saved = args()
        val vm = ReportViewModel(saved, habits, todos, settings, ticker)
        val state = vm.state.watch()
        assertTrue(state.loaded<ReportState.Loaded>().isEmpty)
        val habit = newHabit(startDate = monday.minusDays(7))
        doneOn(habit, monday.minusDays(7), monday.minusDays(6))
        val todo = await { todos.create(TodoDraft("A")).also { todos.setDone(it, true) } }
        val now = state.loaded<ReportState.Loaded> { it.todosDone == 1 && it.report.habits.isNotEmpty() }
        assertFalse(now.isEmpty)
        assertEquals(0, now.report.total.done)
        assertNull(now.report.best)
        vm.showLastWeek(true)
        val last = state.loaded<ReportState.Loaded> { it.lastWeek }
        assertEquals(2, last.report.total.done)
        assertEquals(7, last.report.total.due)
        assertEquals(0, last.todosDone)
        // The choice outlives the screen being recreated.
        assertTrue(ReportViewModel(saved, habits, todos, settings, ticker).state.watch().loaded<ReportState.Loaded>().lastWeek)
        moveTo(monday.plusDays(7).atTime(0, 0))
        assertEquals(1, state.loaded<ReportState.Loaded> { it.today == monday.plusDays(7) && it.todosDone == 1 }.todosDone)
        await { todos.delete(todo); settings.setWeekStartDay(DayOfWeek.SUNDAY) }
        assertEquals(monday.minusDays(1), state.loaded<ReportState.Loaded> { it.report.week.start.dayOfWeek == DayOfWeek.SUNDAY }.report.week.start)
    }

    @Test fun `the heatmap walks the months and lists a day's habits`() {
        val vm = MonthHeatViewModel(habits, settings, ticker)
        val state = vm.state.watch()
        state.loaded<MonthHeatState.Empty>()
        val habit = newHabit(startDate = monday.minusMonths(1))
        doneOn(habit, monday.minusDays(1), monday.minusMonths(1))
        val now = state.loaded<MonthHeatState.Loaded>()
        assertEquals(monday, now.selected?.date)
        assertEquals(DayResult.NOT_COMPLETED, now.selectedHabits.single().result)
        assertTrue(now.canGoBack)
        assertFalse(now.canGoForward)
        vm.select(monday.minusDays(1))
        val picked = state.loaded<MonthHeatState.Loaded> { it.selected?.date == monday.minusDays(1) }
        assertEquals(DayResult.COMPLETED, picked.selectedHabits.single().result)
        assertTrue(picked.selected!!.allDone)
        vm.previousMonth()
        val november = state.loaded<MonthHeatState.Loaded> { it.month == YearMonth.of(2026, 11) }
        assertNull(november.selected)
        assertTrue(november.selectedHabits.isEmpty())
        assertFalse(november.canGoBack)
        assertEquals(1, november.total.done)
        vm.nextMonth()
        state.loaded<MonthHeatState.Loaded> { it.month == YearMonth.of(2026, 12) }
        breakTable("habit_logs")
        vm.retry()
        state.loaded<MonthHeatState.Failed>()
        repair("habit_logs")
        vm.retry()
        state.loaded<MonthHeatState.Loaded>()
    }

    @Test fun `the sticker page filters, picks a day, and falls back when the habit is archived`() {
        val vm = StickerPageViewModel(habits, settings, today, ticker)
        val state = vm.state.watch()
        state.loaded<StickerPageState.Empty>()
        val a = newHabit("A", startDate = monday.minusMonths(1))
        val b = newHabit("B")
        doneOn(a, monday.minusDays(1), monday.minusDays(2))
        await { habits.checkIn(b.id, monday) }
        val all = state.loaded<StickerPageState.Loaded> { it.total == 3 }
        assertEquals(monday, all.selected?.date)
        assertNull(all.filter)
        vm.showOnly(b.id)
        assertEquals(1, state.loaded<StickerPageState.Loaded> { it.filter == b.id }.total)
        await { habits.archive(b.id) }
        val fallback = state.loaded<StickerPageState.Loaded> { it.filter == null }
        assertEquals(3, fallback.total)
        assertEquals(listOf("A"), fallback.habits.map { it.name })
        vm.pick(monday.minusDays(2))
        state.loaded<StickerPageState.Loaded> { it.selected?.date == monday.minusDays(2) }
        vm.previousMonth()
        val before = state.loaded<StickerPageState.Loaded> { it.month == YearMonth.of(2026, 11) }
        assertNull(before.selected)
        assertFalse(before.canGoBack)
        assertTrue(before.canGoForward)
        vm.nextMonth()
        state.loaded<StickerPageState.Loaded> { it.month == YearMonth.of(2026, 12) }
        breakTable("habits")
        vm.retry()
        state.loaded<StickerPageState.Failed>()
    }

    @Test fun `the report recovers from a broken database`() {
        breakTable("todos")
        val vm = ReportViewModel(args(), habits, todos, settings, ticker)
        val state = vm.state.watch()
        state.loaded<ReportState.Failed>()
        repair("todos")
        vm.retry()
        state.loaded<ReportState.Loaded>()
    }
}
