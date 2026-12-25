# Plan: phase 1 (local Android app)

Tracks progress only. Two sources define what to build:

- [Feature sheet](https://docs.google.com/spreadsheets/d/1WfqqmzT5cOBd4MzuH1n1hQPZ-qceF40WFUdZDl7aNYU/edit): functions (A01 to F16) and screens (S, P, N, W, L), with priorities.
- [Design doc](https://docs.google.com/document/d/1iRgiNEcJtpfM0IxcTRX_Ihyk5BkHD7-5LY3fGRr58uQ/edit): schema, business rules and architecture. "Section" below refers to this doc.

**Current step: 6** (steps 1 to 5 are done)

| Milestone | Step | Work | Status |
|---|---|---|---|
| Must have (priority 0) | 1 | Room and DataStore | Done |
| | 2 | Statistics logic | Done |
| | 3 | Repositories | Done |
| | 4 | App shell, habit screens, Dashboard habits | Done |
| | 5 | Todo screens, Dashboard todos | Done |
| | 6 | Reminders | Not started |
| | 7 | Reports, settings, demo data | Not started |
| Should have (priority 1) | 8 | 19 functions | In progress: 7 done (habits, filters, Today) |
| Nice to have (priority 2) | 9 | 14 functions, plus G01 to G05 | In progress: 6 done (A12 to A16, G01) |

## How to use this file

- Finish every priority 0 function (43) before starting priority 1, and priority 1 before priority 2.
- Each function code in **bold** appears once, in the step that completes it. Items without a bold code are supporting work.
- **[test]** marks the 18 required test cases from section 7.
- Tick an item in the same commit that finishes it. Update the table when a step starts or ends, and tick DEV? in the sheet.

A step is done when:

- every item in it is ticked
- the Android build, lint and unit tests pass
- its screens were tried on a device or emulator, in light and dark theme
- new text is in `strings.xml`, and icons have content descriptions (cheaper now than in F15)

---

# Must have (priority 0)

## 1. Room and DataStore

- [x] Entities, DAOs, `AppDatabase` version 1 and exported schema
- [x] CHECK constraints as triggers (`CheckConstraints`)
- [x] `SettingsDataStore` and the `Settings` model
- [x] Hilt modules for the database and DataStore
- [x] Unit tests for `DaysMask` and `Converters`

## 2. Statistics logic (`domain/stats`)

Pure Kotlin; today's date is always a parameter. Best streak, skipped days and target counts belong to lower-priority functions (A10, A13, A16), but their logic is built here: the schema already has them and section 7 tests most of it. Only their UI waits.

- [x] Models: `Habit`, `HabitLog`
- [x] Model: `HabitSchedule`
- [x] `ScheduleResolver`: the schedule in effect on a date (section 2a)
- [x] **A09** `StreakCalculator`: current streak, and the best streak logic
- [x] `WeeklyStats`: week range, weekly rate, and completion per day for the 7-day chart
- [x] **[test]** Today is scheduled but not checked in, yesterday was completed: the streak runs up to yesterday, not 0
- [x] **[test]** A skipped day between two completed days neither breaks nor adds to the streak
- [x] **[test]** Mon/Wed/Fri habit: no log on Tuesday does not break the streak
- [x] **[test]** Target 8, done 5: the day is not completed
- [x] **[test]** Habit starts midweek: the denominator counts from `start_date`
- [x] **[test]** Current week: days after today are not in the denominator
- [x] **[test]** Every scheduled day skipped: the denominator is 0 and the rate shows "–"
- [x] **[test]** `week_start_day` = 7: the week starts on Sunday
- [x] **[test]** Schedule changes from Mon/Wed/Fri to daily: earlier weeks keep their rate and streak
- [x] **[test]** `target_count` changes from 3 to 8: old days with 3 stay completed
- [x] **[test]** A streak across a schedule change judges each day by its own schedule
- [x] Extra test: best streak

## 3. Repositories (`data/repository`)

- [x] Way to test Room code: Robolectric, on SDK 34 because SDK 36 needs Java 21 (example: `HabitRepositoryTest`)
- [x] Tests for the `CheckConstraints` triggers
- [x] `Clock`, `TodayProvider` and `TimeModule`. Refreshing at midnight comes with F11 in step 8
- [x] `TextNormalizer`: needed now because `title_search` is NOT NULL
- [x] Model: `Todo`; mapping between entities and models
- [x] `HabitRepository`: create, edit, delete. Writes `habits` and `habit_schedules` in one transaction
- [x] `HabitRepository`: check in and undo, today only (see Decisions). Demo data (F09) and import (F13) write past logs directly, not through check-in
- [x] `TodoRepository`: create, edit, delete, mark done and not done. Alarm cancel and reset are TODOs until step 6
- [x] `SettingsRepository`. Week rows, the month calendar and the habit form follow the week start setting
- [x] **[test]** Check-in on a future date, before `start_date` or on an unscheduled day is rejected
- [x] Extra test: check-in on a past day is rejected
- [x] **[test]** Two schedule edits on one day leave one `habit_schedules` row for that day
- [x] **[test]** Moving `start_date` later is rejected when there are earlier logs

## 4. App shell, habit screens and Dashboard habits

Build one thin slice first: create a habit (S08), see it in the list (S03), check it in.

- [x] **F01** Bottom navigation with 5 tabs (S01), hidden on detail and form screens
- [x] **F02** Light theme (dark colours are in too and follow the system; choosing it in Settings is F03)
- [x] **F05** Shared empty state (P13). Use it on S02, S03, S04, S05 and S09 as each is built (`ui/components/EmptyState.kt`; on S03 so far)
- [x] **F06** Form validation with errors at the field (S08, reused by S11)
- [x] **A01** Add a habit: name, description, icon, color, start date chosen by the user (S08, date picker P07, icon and color picker P05)
- [x] **A06** Repeat daily or on chosen weekdays; at least one day is required
- [x] **A04** Edit a habit (S08). Warn when today is checked in but no longer scheduled; block moving `start_date` later when there are earlier logs
- [x] **A02** Habit list (S03). Tapping a card opens S07
- [x] **A03** Habit detail (S07), with the stats card (streaks, this month). Archive (A12), Skip (A13) and +1 (A16) are not in it yet
- [x] Habit screens judge past days by the schedule history (Habits week row, Today week strip, detail calendar)
- [x] **A05** Delete a habit after confirmation (P01). Alarm cancel is still a TODO until D01
- [x] **A07** Check in today's habit (S03, S07)
- [x] **A08** Undo a check-in: Snackbar (P11), or tap the button again
- [x] **C02** Dashboard: habits due today (S02). Tapping a tile checks in with Undo, the habit half of C06
- [x] **C04** Dashboard: habit progress bar for the day. The design shows it as the headline ("2 stickers so far") and today's week frame ("2/4"), not a bar
- [x] **F07** Data is still there after closing and reopening the app (L07): checked on the emulator

## 5. Todo screens and Dashboard todos

- [x] Add a `TodoDetailRoute` for S10
- [x] **B01** Add a todo (S11), from "+ Todo" on the Todos tab
- [x] **B07** Deadline date and optional time (P06, P07). Time waits for a date; each picker can remove its value
- [x] **B04** Edit a todo (S11), from S10's ⋮ menu
- [x] **B02** Todo list (S04), grouped Overdue, Today, each later day, No deadline. Todos done today stay struck through; older done todos wait for the Done filter (B10)
- [x] **B03** Todo detail (S10), opened from a row on S04. Shows the deadline and description; the Priority, Reminder and Repeat rows come with B08, D02 and B13
- [x] **B05** Delete a todo after confirmation (P01). Alarm cancel is still a TODO until D07
- [x] **B06** Mark done or not done (S04, S10). S04 offers Undo (P11); on S10 the button switches
- [x] **C03** Dashboard: todos due today and overdue, overdue first. Todos done today stay, struck through, whatever their deadline
- [x] **C05** Dashboard: number of habits and todos completed (header status line, Todos header, "All done for today")

## 6. Reminders (`reminder`)

Rules are in section 6.

- [ ] `ReminderScheduler`, the only place that sets or cancels alarms, and `ReminderRepository`
- [ ] Model: `Reminder`; mapping between entity and model
- [ ] Next trigger calculation in pure Kotlin, with unit tests
- [ ] **D11** Notification channel, created at app start (L05)
- [ ] **D01** Reminder time for a habit (S08, P06)
- [ ] **D02** Reminder time for a todo (S11): after now and not after the deadline
- [ ] **D03** Local notifications through AlarmManager (N01)
- [ ] **D12** Set the next reminder after an alarm fires (L03)
- [ ] **D05** Turn reminders on or off: per item (S08, S11) and the master switch (S13)
- [ ] **D07** Cancel the alarm when a todo is done, or a habit or todo is deleted (L01); set it again when a todo is marked not done
- [ ] **D06** Handle a denied notification permission (P02)
- [ ] **D10** Exact alarm permission (P03), falling back to `setAndAllowWhileIdle`
- [ ] **F04** Permission status screen (S13), rechecked on resume
- [ ] **D08** Restore alarms after a reboot or app update (L02)
- [ ] **D14** Recalculate reminders when the time zone or system time changes (L06)
- [ ] **[test]** After a time zone change, a 07:00 reminder still fires at 07:00 local time
- [ ] Try all of this on API 34 or later, including a reboot

## 7. Reports, settings and demo data

- [ ] **F09** Load demo data after confirmation (P09): habits with 30 days of history, some overdue todos. Do this first, to have data for the charts
- [ ] **E01** Weekly report (S05)
- [ ] **E02** Weekly habit completion rate
- [ ] **E03** 7-day habit chart
- [ ] **F10** Settings (S06): theme choice, week start day (Monday by default), links to S13, demo data, delete all data (P10), app version
- [ ] **F16** Unit tests for streaks, weekly rate and reminder scheduling: confirm those from steps 2 and 6 are complete

Priority 0 is complete here: the app can be demonstrated and handed over.

---

# Should have (priority 1)

## 8. Priority 1 functions

Habits and Dashboard

- [x] **A10** Best streak on S07
- [x] **A11** Completion history by day: month calendar with completed, skipped and missed days (S07). Uses the current schedule, not its history
- [x] **C01** Today's date and a greeting: the date sticker, with "Good morning", "Good afternoon" or "Good evening" above the headline (from 5:00, 12:00, 18:00), following the minute ticker
- [x] **C06** Check in or complete directly on the Dashboard, with undo (P11): habit tiles (C02) and todo boxes (C03) on S02, each with an Undo snackbar
- [x] **F11** Refresh "today" at midnight, on resume, and on time or time zone changes (L06). `TodayTicker` drives Today, Habits and habit detail; the habit form keeps the date it opened with

Todos

- [ ] **B08** Priority: high, medium, low
- [ ] **B09** Search by title, ignoring diacritics
- [x] **B10** Filters: all, today, overdue, done. Today and Overdue filter the default list in memory; combining them with search waits for B09
- [x] Long lists on S04, drafted in Figma as proposals ("S04 Todos · Proposal: long lists and history", [frames](https://www.figma.com/design/usbuKYOIalGInGnye3AzYh?node-id=59-4668)); agree on the frames before building:
  - [x] Groups beyond this week: Today, Tomorrow, each day up to 7 days ahead, then the rest of this month, then one group per month, then No deadline (`TodoSections`)
  - [x] Overdue shows its 3 oldest todos and "Show all N overdue"
  - [x] `TodoDao` loads open todos plus those done today for the default list, instead of every todo (with B10)
  - [x] Done filter as history: newest first, one group per day the todos were done ("Today", "Yesterday", then dates). Loads one date range at a time, not the whole table (with B10)
  - [x] "Jump to a day" (calendar icon in place of Sort on Done): a month calendar sheet like S07's, marking days a todo was done. Picking a day shows the todos done that day and those due that day, with a "Back to latest" banner
- [x] **B12** Overdue warning (S02, S04, S10): Overdue group and tag on S04, "Overdue since …" banner on S10, overdue rows first and "N overdue" in the Todos header on S02, all moving at the due minute
- [x] **[test]** Searching "hoc" finds "Học tiếng Anh" (`TodoRepositoryTest`; the search UI is still B09)

Reminders

- [ ] **D04** Tapping a notification opens S07 or S10; Back returns to the Dashboard
- [ ] **D15** Set exact alarms again when the permission is granted (L08)
- [ ] **D16** No habit reminder if today is already checked in or skipped (L03)

Reports

- [ ] **E04** Todos completed in the week
- [ ] **E05** Current and best streak on S05
- [ ] **E06** Switch between the previous and current week
- [x] **[test]** A todo completed at 23:59:30 on the last day of the week counts in that week (`TodoRepositoryTest`)

Settings and quality

- [ ] **F03** Dark theme
- [ ] **F12** Friendly message on database errors, no crash (P12)
- [ ] **F13** Import from JSON (S14): check `schema_version`, one transaction, set alarms again. Needs the JSON export from F08, so build that part here
- [ ] **F15** Accessibility pass: icon descriptions, system font size, no meaning by color alone

---

# Nice to have (priority 2)

## 9. Priority 2 functions

Pick in any order.

- [x] **A12** Archive and restore habits (S09): ⋮ Archive on S07, the archive icon on S03 opens S09 with Restore and Delete. Alarm cancel and re-set are still a TODO until D01
- [x] **A13** Skip a day (S07, P04): "Skip today" on S07 and a long press on a Today tile open P04; Undo skip on S07 and in the snackbar
- [x] **A14** Note when checking in (P04), shown under today's banner on S07
- [x] **A15** Reorder habits by dragging (S03), after a long press; TalkBack gets Move up and Move down
- [x] **A16** Several times a day: target field (S08), +1 button and progress (S07); partial stamp "5/8" on S03 and "5 of 8" tile on S02. Undo takes one check-in back
- [ ] **B11** Sort by deadline or priority (P08)
- [ ] **B13** Repeating todos: completing one creates the next, with its reminder
- [ ] **C07** Highlighted streak on the Dashboard
- [ ] **D09** Background check with WorkManager (L04)
- [ ] **D13** Notification buttons: complete, and snooze 10 minutes. "Complete" on yesterday's notification must not check in any day
- [ ] **[test]** Snoozing does not lose the next scheduled reminder
- [ ] **E07** Best performing habit (S05)
- [ ] **E08** Monthly heatmap (S12)
- [ ] **F08** Export to JSON or CSV (S14). JSON comes earlier with F13, so CSV is what remains
- [ ] **F14** Home screen widget with quick check-in (W01). Needs the Jetpack Glance library

### Extra features (G, added by the team)

- [x] **G01** Evening tear-off (P12): from 18:00 the Today date sticker's corner peels; tapping it opens "Wrap up today" with today's open and overdue todos, each with a switch, to move to tomorrow keeping their time. Once a day, with Undo; habits are not touched. Reminders must be set again for moved todos once step 6 exists
- [ ] **G02** Lunar date on the date sticker
- [ ] **G03** Tết break mode
- [ ] **G04** Pomodoro that adds one to a counted habit
- [ ] **G05** Natural-language quick add

---

## Decisions

Made after the sheet and design doc were written; where they differ, these apply.

- **Check-in is for today only.** A missed day stays missed and breaks the streak. The design doc allows any scheduled day from `start_date` to today, so it needs updating.
- **Users choose a habit's start date** (S08), today or later: missed days cannot be checked in, so a past start date would add days that always count as missed.
- **The week runs Monday to Sunday by default**, and users can change the start day in Settings (S06).
- **Reminder duration is postponed.** It is not in the sheet or schema, and its meaning is still to be decided.

## Open questions

1. **Default reminder time (before step 7):** it only pre-fills the time picker. It is a stored setting, but S06 lists no control for it. Proposed: add it to S06.
2. **UUID primary keys (before any release):** phase 2 needs them, and migrating is much easier before the app has real user data.

## Technical notes

- **Charts (E03, E08):** the sheet allows MPAndroidChart or Canvas. Proposed: Compose Canvas, since MPAndroidChart is View-based and adds a dependency.
- **Opening from a notification (D04):** the docs mention `NavDeepLinkBuilder`, which is built around XML navigation graphs. With Navigation Compose, use a deep link with `TaskStackBuilder`.
- **UI toolkit:** the sheet leaves Compose or XML open. The project uses Compose, so Material pickers mean the Compose Material 3 versions.

## Phase 2 (later)

Accounts and sync with the Spring Boot backend. None of it is in the feature sheet. Plan it when phase 1 is done; the design is in the doc's "Hướng có server" tab.
