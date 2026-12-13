# Product analysis

Phase 1 of the design work. It describes what the product is today, what it is meant to become, and
what the design has to solve. Sources: the repository (`android/`, `backend/`), `docs/PLAN.md`, the
design doc (DB schema and architecture) and the feature sheet that `docs/PLAN.md` was built from.

## 1. Product overview

A todo list and habit tracker in one Android app. Phase 1 is local-first: everything is stored on the
phone (Room + DataStore), there are no accounts and no server. Phase 2 (`backend/`, Spring Boot +
PostgreSQL) will add accounts and sync; today it is a skeleton.

Two kinds of commitment live side by side:

- **Todos**: one-off (or weekly repeating) tasks with an optional deadline, priority and reminder.
- **Habits**: recurring commitments on chosen weekdays, checked in once a day (or counted up to a
  daily target), with streaks and weekly completion.

Tech: Kotlin 2.5, Jetpack Compose, Material 3, Room, DataStore, Hilt, Navigation Compose. minSdk 26,
target/compile SDK 36. There is no web, tablet-specific or desktop client.

## 2. Audiences and needs

| Audience | Context | What they need from the app |
|---|---|---|
| University and college students | Deadlines from several courses, irregular days, phone always at hand | See what is due today and what is overdue at a glance; build study habits (reading, vocabulary) |
| Young professionals, office employees | Work tasks plus personal routines, short gaps between meetings | Capture a todo in seconds; reminders that fire on time; a weekly sense of progress |
| People organising life, study and work in one place | Mix of chores, health habits and work items | One home screen for "today", without projects or setup overhead |

Shared needs: fast daily actions (check in, complete, undo), trust that data is safe on the phone,
readable Vietnamese and English text, and a look that feels personal rather than corporate.

## 3. Feature inventory

### 3.1 Implemented (in code now)

| Feature | What it does | Who uses it | Primary interaction | Depends on | UI exists | Information shown |
|---|---|---|---|---|---|---|
| App shell | `MainActivity` → `TodoTheme { AppNavHost() }` | Everyone | Launch | Compose, Navigation | Placeholder only: `DashboardRoute` shows the text "Dashboard" | – |
| Routes | Dashboard, HabitList, HabitDetail(id), HabitEdit(id?), TodoList, TodoEdit(id?), Stats, Settings declared | – | Navigation | Navigation Compose | No screens behind them yet | – |
| Theme | Default Material 3 colours and type | – | – | M3 | Yes, default | – |
| Room database | Tables for habits, habit schedules, habit logs, todos; CHECK rules as triggers | – | – | Room | No | – |
| Habit model + repository | Create, edit, archive, delete habits; check in, skip, undo; validation with `HabitError` | Habit users | Repository calls | Room, TodayProvider | No | name (≤50), description (≤200), icon (default `star`), colour, weekday mask, start date, daily target, archived flag; logs DONE/SKIPPED with count and note |
| Habit validation | NAME_EMPTY, NAME_TOO_LONG, DESCRIPTION_TOO_LONG, NO_DAYS_SELECTED, START_DATE_IN_PAST, START_DATE_AFTER_CHECK_IN, NOT_TODAY, NOT_STARTED, NOT_SCHEDULED, NOT_FOUND | – | – | HabitRepository | No | Each needs an error message in the UI |
| Todo entity + DAO | Title ≤100, priority 0/1/2, due date, due time, weekly repeat mask, done flag, done time | Todo users | – | Room | No | – |
| Settings store | themeMode, notificationsEnabled, defaultRemindTime, weekStartDay (Monday), demoDataLoaded, lastExportAt / format (JSON/CSV) | Everyone | – | DataStore | No | – |
| Time source | `TodayProvider`, `SystemClock` for testable "today" | – | – | Hilt | No | – |

### 3.2 Documented but not implemented

From the design doc, the feature sheet and `docs/PLAN.md`. Screen and popup codes are the sheet's.

| Feature | What it does | Primary interaction | Depends on | Designed in Figma |
|---|---|---|---|---|
| S02 Today | Habits due today and today's todos, progress, overdue warning | Tap stamp / checkbox | HabitRepository, TodoRepository (missing) | Yes, 8 states |
| S03 Habits | All active habits with week marks; reorder; archive entry | Long-press drag or Move up/down | HabitRepository | Yes, + empty |
| S04 Todos | Todos grouped by date, filters All/Today/Overdue/Done, search, sort | Chips, search, checkbox | TodoRepository | Yes, 4 states |
| S05 Report | Weekly completion rate, streaks, best habit, todos done | Week switch | `domain/stats` (missing) | Yes, + no data |
| S06 Settings | Theme, week start, reminders, default reminder time, permissions, backup, archived, demo data, delete all | Rows, switches | DataStore | Yes |
| S07 Habit detail | Stats, month calendar of done/skipped/missed, check-in, undo | Stamp, menu | HabitRepository, stats | Yes, 3 states |
| S08 Habit form | Name, description, icon, colour, weekdays, target, reminder, start date; warns if today's schedule changes after a check-in | Fields, toggles | HabitRepository | Yes, filled + errors |
| S09 Archived habits | Restore or delete | Buttons | HabitRepository | Yes |
| S10 Todo detail | All fields, mark done, edit, delete | Buttons, menu | TodoRepository | Yes, overdue + done |
| S11 Todo form | Title, description, priority, deadline date/time, weekly repeat, reminder | Fields, pickers | TodoRepository, ReminderScheduler | Yes, empty / filled / errors |
| S12 Year heatmap | Completion per day over months | Tap a day | stats | Yes |
| S13 Permissions | Notifications and exact alarms status, link to system settings | Buttons | Android permissions | Yes |
| S14 Backup | Export JSON/CSV, import JSON | Buttons, file picker | export package | Yes (import preview not designed) |
| P01 Delete confirm | Confirm irreversible delete | Dialog | – | Yes |
| P02/P03 Permission rationale | Explain before asking | Dialog | – | No (use Dialog Info) |
| P04 Check-in sheet | Note or skip | Bottom sheet | HabitRepository | Yes |
| P05 Icon and colour | Choose habit icon and colour | Bottom sheet | – | Yes |
| P06/P07 Time and date | Pickers | M3 pickers | – | No (use themed M3 pickers) |
| P08 Sort | Deadline or priority | Bottom sheet | – | Yes |
| P09 Load demo data | Confirm | Dialog | Demo seeder | Yes |
| P10 Delete all | Confirm | Dialog | Repositories | Yes |
| P11 Undo snackbar | Undo complete / check-in / delete | Snackbar | – | Yes |
| P12 DB error | Data failed to load | Banner | – | Yes |
| P13 Empty states | Per screen | – | – | Yes |
| Reminders | Alarm per habit/todo; exact alarms off by default on Android 14+ | System notification | ReminderScheduler | Settings and permission screens only |
| Phase 2 | Accounts, sync | – | backend | Not designed |

Business rules the UI must show: a todo is overdue when its deadline has passed and it is not done;
weekly rate = completed ÷ (scheduled − skipped), shown as "–" when the denominator is 0; streaks are
kept by skips but not increased; a reminder must be in the future and not after the deadline; "delete
all" clears everything. Categories were dropped from scope.

### 3.3 Potential suggestions (not in scope, not built)

Marked as proposals everywhere they appear.

- Quick add from Today with natural dates ("tomorrow 17:00").
- Home-screen widget for today's habits and todos.
- Tablet and desktop layouts (page 05 of the Figma file) once a client exists.
- A first-run screen that offers demo data or an empty start.
- Import preview screen before overwriting data.
- Focus timer (seen in TickTick) — not recommended for phase 1.

## 4. Main user journeys

1. **Morning check**: open app → Today shows habits due and today's todos → overdue banner → tap
   Review → Todos filtered to Overdue.
2. **Check in a habit**: tap the stamp on Today → stamp lands, progress updates, Undo snackbar for a
   few seconds. Partial habits (8 glasses) count up one per tap.
3. **Capture a todo**: Add button "Todo" → New todo → title, optional deadline/priority → Save todo →
   back to the list with the item in its date group.
4. **Complete a todo**: tick the box → strikethrough, "Done 09:12" → Undo snackbar.
5. **Plan ahead** (the app has no Upcoming view): Todos tab, grouped by date (Overdue, Today, Fri 18
   Dec, …, No deadline) → sort by deadline or priority.
6. **Review the week**: Report → rate, bars per day, streaks, best habit → Year heatmap.
7. **Manage habits**: Habits → card → detail (calendar, stats) → ⋮ Edit / Archive / Delete.
8. **Protect data**: Settings → Backup and restore → Export JSON; Delete all data with confirmation.

## 5. Current UX problems

- There is no UI: every screen beyond a placeholder has to be built, so the design must be complete
  enough to implement without guessing (states, copy, validation messages).
- Default M3 theme gives the app no identity; it would look like every template.
- Two item types with different rules (todos vs habits) risk being drawn the same way and confusing
  users ("why can't I tick this habit tomorrow?").
- Many repository errors (NOT_TODAY, NOT_SCHEDULED, START_DATE_AFTER_CHECK_IN) need friendly copy and
  must be prevented in the UI where possible.
- Exact alarms denied by default on Android 14+ means reminders can be late without the user knowing.
- Vietnamese text is longer and has stacked diacritics; tight layouts and some fonts break.

## 6. Design opportunities

- A distinct identity from the planner metaphor: the day's date as the hero, one highlighter colour.
- Different gestures for different commitments: box for todos, stamp for habits.
- Satisfying, quick completion with Undo rather than confirmation dialogs.
- State shown by colour *and* symbol or word, which also serves accessibility.
- Honest empty, loading and error states that build trust in local storage.

## 7. Assumptions and unresolved questions

Assumptions made (documented, not asked):

- UI copy is English in the designs; a Vietnamese check frame verifies fit. Final language set is
  open.
- Phone reference size 412 × 917 dp.
- Week starts Monday by default (matches the settings default).
- Bottom navigation has five tabs: Today, Habits, Todos, Report, Settings (all routes exist).
- "Today ↔ Upcoming" in the brief maps to Today ↔ Todos grouped by date.

Open questions:

1. Should Settings be a tab or reached from a top-bar icon (frees a tab slot)?
2. Is a weekly repeating todo one row that resets, or a new row per occurrence? (affects Done list)
3. What does import do with existing data — replace or merge?
4. Should reminders appear as a separate list anywhere?
5. Is there a first-run experience?
