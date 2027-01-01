# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

Students (university and college) and young professionals, roughly 18–28, with equal priority. They
juggle deadlines from courses or work alongside personal routines, check the app many times a day
in short moments, mostly one-handed on the phone. Many write and read in Vietnamese.

## Product Purpose

One place for today's todos and daily habits. Todos are one-off or weekly-repeating tasks with an
optional deadline, priority and reminder; habits are commitments on chosen weekdays, checked in once
a day or counted up to a daily target, with streaks and weekly completion. Success: people open it
every day, see what matters today at a glance, and keep their streaks.

## Positioning

- Todos and habits together on one home screen, without the clutter of all-in-one planners.
- Private and on the phone: no account, data stays on the device in phase 1.
- Made for Vietnamese users: Vietnamese text and diacritics are first-class.
- Fun to come back to daily: checking in should feel rewarding enough to keep a streak.

## Operating Context

Daily rituals: a morning look at today, check-ins through the day, adding a todo between classes or
meetings, an evening review, a weekly look at the report. Reminders arrive as Android notifications;
exact alarms are denied by default on Android 14+.

## Capabilities and Constraints

- Native Android: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Hilt. minSdk 26, SDK 36.
- Phase 1 local-first; phase 2 (accounts, sync via `backend/`) is not built.
- Screens from the feature sheet: Today, Habits, Todos, Report, Settings (5-tab navigation), habit
  detail and form, archived habits, todo detail and form, year heatmap, permissions, backup and
  restore, plus sheets and dialogs. The screen list, navigation, states and flows are fixed; layout
  and look may change.
- Business rules: overdue = deadline passed and not done; weekly rate = done ÷ (scheduled − skipped),
  "–" when 0; skips keep a streak but don't extend it; reminder must be in the future and not after
  the deadline. Todo categories (B14, B15) group todos under one topic.
  An AI planner drafts todos and habits from a goal; it needs the server and only proposes (step 10 in
  `docs/PLAN.md`); projects are out of scope.
  Showing todos and habits in Google Calendar (G06 to G08) is planned as opt-in, one way.
- Theme modes: system, light, dark. Week start configurable, default Monday.
- UI languages: English and Vietnamese, following the phone unless one is chosen in Settings.
- Undecided: Settings as tab vs top-bar icon, weekly-repeat display, first-run
  experience.

## Brand Commitments

- Todos and habits are checked differently: a tick box for todos, a stamp-style check-in for habits.
- Each status (done, overdue, scheduled, priority) keeps one clear colour plus an icon or word.
- Personality: playful, attractive, fluid, not strict or corporate; it must not feel childish, must
  stay readable at a glance, and must not use tiring amounts of motion.

## Evidence on Hand

- Figma design proposal v1: https://www.figma.com/design/usbuKYOIalGInGnye3AzYh (style "The Day
  Page", to be replaced; screens, states and flows remain valid).
- Research and analysis: `docs/design/`.
- Sample content in designs is synthetic. No users, testimonials or metrics exist; do not invent any.

## Product Principles

1. Today first: the most frequent visit must answer "what's left today" in one glance.
2. One tap for daily actions, with Undo instead of confirmation.
3. Honest states: overdue, skipped and errors are shown plainly, never hidden or shamed.
4. Rewarding, not demanding: streaks motivate without guilt.
5. Works in Vietnamese as well as English.

## Accessibility & Inclusion

Text contrast 4.5:1 and controls 3:1 in light and dark; touch targets 48 dp; state never by colour
alone; TalkBack labels on cells and icon buttons; font scaling; respects "remove animations".
