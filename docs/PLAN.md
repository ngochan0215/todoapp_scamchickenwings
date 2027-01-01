# Plan: phase 1 (local Android app)

Tracks progress only. Two sources define what to build:

- [Feature sheet](https://docs.google.com/spreadsheets/d/1WfqqmzT5cOBd4MzuH1n1hQPZ-qceF40WFUdZDl7aNYU/edit): functions (A01 to H06) and screens (S, P, N, W, L), with priorities.
- [Design doc](https://docs.google.com/document/d/1iRgiNEcJtpfM0IxcTRX_Ihyk5BkHD7-5LY3fGRr58uQ/edit): schema, business rules and architecture. "Section" below refers to this doc.

**Current step: 10** (steps 1 to 9 are done)

| Milestone | Step | Work | Status |
|---|---|---|---|
| Must have (priority 0) | 1 | Room and DataStore | Done |
| | 2 | Statistics logic | Done |
| | 3 | Repositories | Done |
| | 4 | App shell, habit screens, Dashboard habits | Done |
| | 5 | Todo screens, Dashboard todos | Done |
| | 6 | Reminders | Done |
| | 7 | Reports, settings, demo data | Done |
| Should have (priority 1) | 8 | 19 functions | Done |
| Nice to have (priority 2) | 9 | 14 functions, plus B14, B15 and G01 to G11 | Done |
| Phase 2 (needs the server) | 10 | AI planner, H01 to H06 | In progress |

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
- [x] `TodoRepository`: create, edit, delete, mark done and not done. Alarms follow through `ReminderRepository` (step 6)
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
- [x] **A05** Delete a habit after confirmation (P01)
- [x] **A07** Check in today's habit (S03, S07)
- [x] **A08** Undo a check-in: Snackbar (P11), or tap the button again
- [x] **C02** Dashboard: habits due today (S02). Tapping a tile checks in with Undo, the habit half of C06
- [x] **C04** Dashboard: habit progress bar for the day. The design shows it as the headline ("2 stickers so far") and today's week frame ("2/4"), not a bar
- [x] **F07** Data is still there after closing and reopening the app (L07): checked on the emulator

## 5. Todo screens and Dashboard todos

- [x] Add a `TodoDetailRoute` for S10
- [x] **B01** Add a todo (S11), from "+ Todo" on the Todos tab
- [x] **B07** Deadline date and optional time (P06, P07). Time waits for a date; each picker can remove its value. An optional end time (database version 3) waits for the start time and must come after it on the same day; the todo is then overdue after its end
- [x] **B04** Edit a todo (S11), from S10's ⋮ menu
- [x] **B02** Todo list (S04), grouped Overdue, Today, each later day, No deadline. Todos done today stay struck through; older done todos wait for the Done filter (B10)
- [x] **B03** Todo detail (S10), opened from a row on S04. Shows the deadline, priority, repeat days, reminder and description
- [x] **B05** Delete a todo after confirmation (P01)
- [x] **B06** Mark done or not done (S04, S10). S04 offers Undo (P11); on S10 the button switches
- [x] **C03** Dashboard: todos due today and overdue, overdue first. Todos done today stay, struck through, whatever their deadline
- [x] **C05** Dashboard: number of habits and todos completed (header status line, Todos header, "All done for today")

## 6. Reminders (`reminder`)

Rules are in section 6.

- [x] `ReminderScheduler`, the only place that sets or cancels alarms, and `ReminderRepository`
- [x] Model: `HabitReminder`, `TodoReminder`; mapping between entity and model
- [x] Next trigger calculation in pure Kotlin, with unit tests
- [x] **D11** Notification channel, created at app start (L05)
- [x] **D01** Reminder time for a habit (S08, P06)
- [x] **D02** Reminder time for a todo (S11): after now and not after the deadline
- [x] **D03** Local notifications through AlarmManager (N01)
- [x] **D12** Set the next reminder after an alarm fires (L03)
- [x] **D05** Turn reminders on or off: per item (S08, S11) and the master switch (S13)
- [x] **D07** Cancel the alarm when a todo is done, or a habit or todo is deleted (L01); set it again when a todo is marked not done
- [x] **D06** Handle a denied notification permission (P02): the form warns under the switch and offers to allow it, or opens system settings once Android stops asking
- [x] **D10** Exact alarm permission (P03), falling back to `setAndAllowWhileIdle`
- [x] **F04** Permission status screen (S13), rechecked on resume
- [x] **D08** Restore alarms after a reboot or app update (L02)
- [x] **D14** Recalculate reminders when the time zone or system time changes (L06)
- [x] **[test]** After a time zone change, a 07:00 reminder still fires at 07:00 local time (`ReminderSchedulerTest`)
- [x] Try all of this on API 34 or later, including a reboot

## 7. Reports, settings and demo data

- [x] **F09** Load demo data after confirmation (P09): 5 habits with a month or more of check-ins, 15 todos (some overdue, one repeating) and 2 categories, next to what is already there
- [x] **E01** Weekly report (S05)
- [x] **E02** Weekly habit completion rate
- [x] **E03** 7-day habit chart
- [x] **F10** Settings (S06): theme choice, week start day (Monday by default), default reminder time, links to S09, S13, S14 and S17, demo data, delete all data (P10, which offers a backup first), app version
- [x] **F16** Unit tests for streaks, weekly rate and reminder scheduling: confirm those from steps 2 and 6 are complete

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

- [x] **B08** Priority: high, medium, low (S11, S10). Rows on S04 and Today show a flag and the word for high and low; medium is the usual one and shows nothing
- [x] **B09** Search by title, ignoring diacritics: the search icon on S04. It works together with the filters; on All it also finds todos done on earlier days
- [x] **B10** Filters: all, today, overdue, done. Today and Overdue filter the default list in memory
- [x] Long lists on S04, drafted in Figma as proposals ("S04 Todos · Proposal: long lists and history", [frames](https://www.figma.com/design/usbuKYOIalGInGnye3AzYh?node-id=59-4668)); agree on the frames before building:
  - [x] Groups beyond this week: Today, Tomorrow, each day up to 7 days ahead, then the rest of this month, then one group per month, then No deadline (`TodoSections`)
  - [x] Overdue shows its 3 oldest todos and "Show all N overdue"
  - [x] `TodoDao` loads open todos plus those done today for the default list, instead of every todo (with B10)
  - [x] Done filter as history: newest first, one group per day the todos were done ("Today", "Yesterday", then dates). Loads one date range at a time, not the whole table (with B10)
  - [x] "Jump to a day" (calendar icon in place of Sort on Done): a month calendar sheet like S07's, marking days a todo was done. Picking a day shows the todos done that day and those due that day, with a "Back to latest" banner
- [x] **B12** Overdue warning (S02, S04, S10): Overdue group and tag on S04, "Overdue since …" banner on S10, overdue rows first and "N overdue" in the Todos header on S02, all moving at the due minute
- [x] **[test]** Searching "hoc" finds "Học tiếng Anh" (`TodoRepositoryTest`)

Reminders

- [x] **D04** Tapping a notification opens S07 or S10; Back returns to the Dashboard. Over an open form it goes on top, so nothing typed is lost
- [x] **D15** Set exact alarms again when the permission is granted (L08)
- [x] **D16** No habit reminder if today is already checked in or skipped (L03)

Reports

- [x] **E04** Todos completed in the week
- [x] **E05** Current and best streak on S05
- [x] **E06** Switch between the previous and current week
- [x] **[test]** A todo completed at 23:59:30 on the last day of the week counts in that week (`TodoRepositoryTest`)

Settings and quality

- [x] **F03** Dark theme: System, Light or Dark in Settings (S06)
- [x] **F12** Friendly message on database errors, no crash (P12): a screen that can't be read shows a banner with "Try again", and a form that can't be saved keeps what was typed (`ui/DataLoading.kt`)
- [x] **F13** Import from JSON (S14): checks `schema_version`, shows what is in the file, then replaces everything in one transaction and sets the alarms again. A damaged file changes nothing
- [x] **F15** Accessibility pass: icon descriptions, system font size (chips, stickers and calendar cells grow with it), no meaning by color alone
- [x] Vietnamese, and a language choice in Settings (S06): System, English or Tiếng Việt. Notifications, the widget, dates, demo data and the planner follow it. Not in the feature sheet. New text goes in both `strings.xml` files

---

# Nice to have (priority 2)

## 9. Priority 2 functions

Pick in any order.

- [x] **A12** Archive and restore habits (S09): ⋮ Archive on S07, the archive icon on S03 opens S09 with Restore and Delete
- [x] **A13** Skip a day (S07, P04): "Skip today" on S07 and a long press on a Today tile open P04; Undo skip on S07 and in the snackbar
- [x] **A14** Note when checking in (P04), shown under today's banner on S07
- [x] **A15** Reorder habits by dragging (S03), after a long press; TalkBack gets Move up and Move down
- [x] **A16** Several times a day: target field (S08), +1 button and progress (S07); partial stamp "5/8" on S03 and "5 of 8" tile on S02. Undo takes one check-in back
- [x] **B11** Sort by deadline or priority (P08). By priority the groups are High, Medium and Low; the Done history is always newest first
- [x] **B13** Repeating todos: completing one creates the next, with its reminder. One finished late skips the days that have passed; marking it not done takes the next one away again, unless it was changed
- [x] **C07** Highlighted streak on the Dashboard: the longest one running now, from 3 days. Tapping it opens the habit
- [x] **D09** Background check with WorkManager (L04), every 12 hours
- [x] **D13** Notification buttons: complete (+1 on a counted habit), and snooze 10 minutes. "Complete" on yesterday's notification must not check in any day
- [x] **[test]** Snoozing does not lose the next scheduled reminder (`ReminderSchedulerTest`)
- [x] **E07** Best performing habit (S05)
- [x] **E08** Monthly heatmap (S12). The sticker page (G09) shows the same month as stickers; both open from S05
- [x] **F08** Export to JSON or CSV (S14). JSON holds every table and the settings, without the Google Calendar connection; CSV is a zip with one file per table
- [x] **F14** Home screen widget with quick check-in (W01), with Jetpack Glance: today's habits; tapping a sticker checks in or takes it back, tapping a name opens the habit (`ui/widget`)

### Extra features (G, added by the team)

- [x] **G01** Evening tear-off (P12): from 18:00 the Today date sticker's corner peels; tapping it opens "Wrap up today" with today's open and overdue todos, each with a switch, to move to tomorrow keeping their time. Once a day, with Undo; habits are not touched. A reminder moves with its todo
- [x] **G02** Lunar date on the date sticker: "Lunar 17/11" under the weekday, with a filled moon on day 15 and an outlined one on day 1. Computed offline at UTC+7 (`core/time/LunarCalendar`, Meeus's precise new moons and solar terms)
- [x] **G03** Break mode (from Settings, "Take a break"): a first and last day off, up to 90 days, with the Tết holiday (New Year's Eve to day 5) suggested. On those days every habit pauses: no reminders, streaks stay as they are, and the days do not count in the rates. Checking in still counts. One planned break at a time, and it can end early. Table `habit_breaks` (database version 5)
- [x] **G04** Focus timer (from S07 and S10): 15, 25 or 50 minutes, then a break if wanted. A finished session adds one to a habit counted more than once a day; other habits and todos get a button instead. One timer at a time. It keeps running when the app is closed, and a notification says when the time is up
- [x] **G05** Natural-language quick add (S11): typing "nộp bài thứ 6 9h-11h" as the title of a new todo suggests the date and times; nothing changes until "Use" is tapped. Vietnamese (with or without accents) and English, worked out offline (`core/util/QuickAdd`)

### Styles (G12, G13)

- [x] Design the Tết style in Figma (section "G12 Tết style"): Today light, dark and all done, and the choice in Settings
- [x] **G12** Tết style: "Style" in Settings (S06), Basic, Tết or Sen, next to Theme. It changes the header, active tab and date sticker, adds a branch with hoa mai and hoa đào to the Today header, lets petals fall slowly behind Today's content, and shows bánh chưng, bánh tét, lì xì and a firework burst on "All done". The app never switches by itself. The choice is part of a backup
- [ ] Maybe later: offer the Tết style in the weeks before Tết (6 Feb 2027)
- [x] Design the Sen (lotus) style in Figma (section "G13 Sen style"), with the same screens
- [x] **G13** Sen style, the third choice, on the same setup as G12 and usable all year: teal header, lotus and dragonfly artwork, pink petals falling, and a lotus that opens on "All done"
- [ ] Maybe later: Trung Thu and Christmas styles. Not designed yet

### Stickers and streaks (G09 to G11)

Light rewards for habits, built on the stickers and streaks the app already has. All three are worked out from the saved check-ins, with no database change.

- [x] **G09** Monthly sticker page (S12, from S05): each day shows the stickers earned that day, so the month fills up; a day with nothing done is a grey ×. Chips show one habit alone, and tapping a day lists its habits. Archived habits keep their stickers but are never counted as missed
- [x] **G10** Milestone stickers at 7, 30 and 100 completed days in a row, shown on S07. They come from the best streak, so a broken streak does not take them away
- [x] **G11** Kind comeback after a broken streak: S07 shows "Best: 23 days. Start again today" instead of only 0. On a day the habit is not scheduled, it names the next scheduled day
- [x] **[test]** Extra: milestones at 6, 7, 30 and 100 days and after a broken streak; the comeback line on scheduled and unscheduled days, and for a habit never completed

### Todo categories (local, no server needed)

A category groups todos under one topic, such as "Live healthier" or "Phu Quoc trip". Useful without AI, and the AI planner (step 10) needs it.

- [x] Table `categories` (`id`, `name` of 1 to 50 characters, `icon`, `sort_order`, `created_at`, `updated_at`) and a nullable `todos.category_id` (foreign key, ON DELETE SET NULL, indexed). Database version 4
- [x] **B14** Create, rename and delete categories (S15, from the folder icon on S04). Deleting one keeps its todos, without a category. Names are unique, ignoring case
- [x] **B15** Put a todo in a category (S11, P14); see a category's todos and progress, such as "3 of 8" (S15). A todo has at most one category
- [x] Include categories in the JSON export and import (F08, F13), and in "delete all data" (P10)

### Google Calendar (G06 to G08, no server needed)

Shows deadlines, and habits if wanted, next to the user's other plans. Do it after step 6, because habits have no time of day until D01, and before the AI planner.

- [ ] Google Cloud project with the Calendar API and an OAuth client for the app. Check whether the `calendar.app.created` permission needs Google's review before a public release. In testing mode only 100 listed users can connect, and they must reconnect every 7 days
- [x] **G06** Connect and disconnect (S17, from Settings): ask for permission with `AuthorizationClient`, then create a separate "Todo App" calendar. Off by default, with a notice that titles are sent to Google. Disconnecting asks whether to delete that calendar.
- [x] **G07** Show todos: a date and time makes a timed event that lasts until the end time, or has no length without one (the app never makes one up), a date alone an all-day event, no deadline nothing. Editing or moving a todo updates its event, deleting removes it, and a done todo keeps its event with "✓" before the title. Todos done before the day of connecting are left out
- [x] **G08** Show habits with a time as events repeating on their weekdays. The user chooses the start and an optional end time on S08, as todos do in B07; no made-up length. Separate switch, off by default. Changing the schedule ends the old repeating event and starts a new one; archiving or deleting ends it
- [x] Table `calendar_events` (database version 2) linking each todo or habit to its Google event. It stores what was last sent instead of a pending state, and each sync sends the differences, so nothing is missed when the app stops halfway. No cascade from todos or habits: the row must outlive a deleted item until its event is deleted too
- [x] A WorkManager job sends pending changes when online and retries without creating duplicates
- [x] States on S17: not connected, syncing, offline, permission needed again, error, calendar deleted in Google
- [x] "Delete all data" (P10) also disconnects, and asks about the Google calendar
- [x] **[test]** Extra: mapping of todos and `days_mask` to events, in pure Kotlin
- [x] **[test]** Extra: a todo created and deleted offline sends nothing; one deleted offline after syncing removes its event later

Rules: one way only, from the app to Google, so edits made in Google Calendar do not come back and may be overwritten. Events have no Google alerts, because the app already reminds, and do not mark the user as busy.

---

# Phase 2: AI planner

## 10. Plan todos with AI (H)

The user types or says a goal ("I'm going to Phu Quoc in 4 days, I'll swim and go around, help me plan"). The AI drafts a category with todos, plus habits for things done regularly; the user keeps, edits or drops each one; only then is anything created.

**Needs first:** reminders and reports (steps 6 and 7), B08 (priority), B14 and B15. It does not need sync. The first version works without an account; sign-in comes with accounts from phase 2 (see Decisions). The planner is optional: the rest of the app keeps working offline and without an account.

### Before users get it

- [ ] Try the prompt by hand on about 10 real goals in Vietnamese and English with the model on Groq. Check that the plans are useful and not generic, that todos and habits are split sensibly, and the dates, wording and tokens used. If the plans are not good enough, stop here. Still open: it needs an API key

### First version

- [x] **H05** Server package `ai`: `POST /ai/plans` (goal, today's date, time zone, language) returns a draft and creates nothing. Daily limits per phone and for the whole server (table `ai_usage`: caller, day, count)
- [x] **H01** Plan screen (S16): type a goal, get a draft with a category name, the assumptions made, and todos with title, description, deadline and priority. Opened from the top bar of Todos (S04) and Habits (S03)
- [x] **H06** The draft also suggests habits for things done regularly ("sleep early", "drink water"): name, weekdays and daily target. One-off tasks stay todos. Habits start today and have no category; a draft with only habits creates no category
- [x] **H03** Review the draft: tick, untick or edit each todo and habit, then add the ticked ones. A use case creates the category, todos and habits through `TodoRepository` and `HabitRepository` in one transaction, with one Undo for all
- [x] States on S16: generating (draft cards fill in one by one), offline, daily limit reached, AI error, goal too vague, goal refused
- [ ] Sign-in for the planner, the daily limit per user and the "signed out" state, once `/auth` exists. `callerOf` in `PlanController` is the place to change
- [x] Notice on first use: the text is sent to an AI service
- [x] **[test]** Extra, server: a draft with a past date, a title over 100 characters, a habit name over 50, no weekday, or too many items is corrected or rejected
- [x] **[test]** Extra, app: rejecting a draft leaves the database unchanged; approving adds only the ticked items; if one fails, none are added

### After that

- [ ] **H04** Ask for changes ("fewer todos, I'm bringing a baby"), with `POST /ai/plans/revise` (goal, current draft, the change wanted). Items the user edited by hand stay as they are
- [ ] **H02** Speak the goal: Android turns speech into text (Vietnamese or English), and the user can correct it before sending

Design rules:

- **The AI only proposes.** It cannot write, change or delete data. Approved items go through the Repositories into Room, like ones added by hand, so the same checks apply and sync later uploads them. There is no separate "create todos" API.
- **A form with a draft, not an open chat.** One request gives one draft in a fixed JSON schema. It is easier to review, test and keep cheap than a free conversation.
- **The AI key stays on the server**, never in the app. The server does not store or log goals.
- **Audio does not go to our server.** The phone's speech service handles it, and depending on the phone, that service may use the network.
- **Dates:** the app sends today's date and time zone, so "in 4 days" becomes a real date. The server checks every date again.

---

## Decisions

Made after the sheet and design doc were written; where they differ, these apply.

- **Check-in is for today only.** A missed day stays missed and breaks the streak. The design doc allows any scheduled day from `start_date` to today, so it needs updating.
- **Users choose a habit's start date** (S08), today or later: missed days cannot be checked in, so a past start date would add days that always count as missed.
- **The week runs Monday to Sunday by default**, and users can change the start day in Settings (S06).
- **Reminder duration is postponed.** It is not in the sheet or schema, and its meaning is still to be decided.
- **The AI planner uses Groq**, not Claude, and a mock for now. The server gives sample plans until `AI_PROVIDER=groq` and `GROQ_API_KEY` are set, in `backend/.env` or the environment. The `nodb` profile runs the planner without PostgreSQL, for trying it out and for the class demo on Render (`render.yaml`, steps in the README). The model is `openai/gpt-oss-120b`: a production model with strict structured outputs. Groq still throws a whole plan away when the model breaks an enum, so the icons are only described in the schema and `PlanChecker` replaces an unknown one; a thrown-away draft is asked for once more. Keep token use low: effort `low`, a short system prompt, a capped number of items and short descriptions. The model name is in the server config, so it can change without a code change.
- **The first planner works before accounts exist**, so the feature can be tried early. A phone is known only by a random id it could change, so the server also has a limit for all phones together: 10 plans a day per phone and 300 in all (`AI_DAILY_LIMIT`, `AI_DAILY_LIMIT_TOTAL`). Provisional: the report describes it for signed-in users.
- **AI plans may suggest habits as well as todos** (H06), from the first version, because goals like "live healthier" are mostly habits.
- **Google Calendar is one way, from the app to Google** (G06 to G08), in its own calendar and off by default. Two-way sync would bring conflicts and accidental deletions.
- **Importing a backup replaces the data in the app** (F13) instead of merging: rows have no id that is the same on two phones, so merging could only double them. The app asks first and shows what is in the file.
- **Rewards stay light and only for habits** (G09 to G11). No points, levels, coins or leaderboards, no rewards for todos, and no punishment for a missed day.

## Open questions

1. **UUID primary keys (before any release):** phase 2 needs them, and migrating is much easier before the app has real user data.
2. **AI budget (before step 10):** whose Groq account is used, on which plan (its own limits may be lower than ours), where the server runs, and whether the limits of 10 and 300 plans a day are right.
3. **UI for S15, S16, S17, P14, G03 to G05, G08 and G09 to G11:** not in Figma yet. Draw them before building. S12 is still drawn as a year heatmap; the app has the monthly sticker page, built from that frame's chips and day card and S07's month card. The milestones and comeback line on S07 follow the habit stamp and stats card. The break screen, focus timer, quick-add banner, habit time fields and the banners on Today follow S07, S08, S11 and S13. S16 follows the todo and habit forms and the Todos list, and S17 the patterns of S13 and S14; draw them in Figma to match, or change the app to the drawings.
4. **Styles (G12, G13):** what the falling petals cost in battery, measured on a phone; whether and when the app offers the Tết style; whether the home screen widget changes too (it keeps the basic colours for now).

## Technical notes

- **Charts (E03, E08):** plain Compose, no chart library. The sheet also allows MPAndroidChart, but it is View-based and adds a dependency.
- **Opening from a notification (D04):** `MainActivity` is singleTop and hands the tapped habit or todo to `AppNavHost`, which puts it on top of Today. No `NavDeepLinkBuilder` (XML navigation graphs) or `TaskStackBuilder`, which would restart the app's only activity and lose an open form.
- **Snooze (D13):** kept in `next_trigger_at` like any trigger, and told apart by not falling on a whole minute, so the schema is unchanged.
- **UI toolkit:** the sheet leaves Compose or XML open. The project uses Compose, so Material pickers mean the Compose Material 3 versions.

## Phase 2 (later)

Accounts and sync with the Spring Boot backend. Only the AI planner (step 10) is in the feature sheet. Plan the rest when phase 1 is done; the design is in the doc's "Hướng có server" tab.
