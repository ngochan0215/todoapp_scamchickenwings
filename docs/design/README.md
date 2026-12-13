# Todo App — product design

Design proposal v1 for the Android todo + habit tracker. The Figma file is the single source of truth
for the UI; these documents explain the reasoning.

**Figma**: https://www.figma.com/design/usbuKYOIalGInGnye3AzYh — "Todo App — Product Design & Design
System".

| Document | Contents |
|---|---|
| [product-analysis.md](product-analysis.md) | What exists in code, what is documented, journeys, UX problems, open questions |
| [design-research.md](design-research.md) | 11 references with URLs, licensing, synthesis |
| [visual-direction.md](visual-direction.md) | Directions A/B/C and why A was chosen |
| [design-system.md](design-system.md) | Tokens (HEX, light/dark), type, spacing, layout, motion, components, UX rules, M3 mapping |

## 1. Overview

A local-first Android app where students and young professionals keep today's todos and daily
habits in one place. Today the app has a data layer (Room, DataStore, HabitRepository) but no
screens; this design defines all phase-1 screens from the feature sheet.

## 2. Direction: "The Day Page"

The app is today's page in a planner. A big date block, white sheets on a cool grey-blue desk, ink
text, a thin red margin rule beside todos and **one yellow highlighter** for "today". Pen colours carry
meaning: blue scheduled, green done, red overdue, amber priority and streaks. Todos have a box on the
left; habits get a round stamp on the right that lands slightly rotated. Chosen over a generic
productivity workspace (too much like Todoist/Notion) and a mascot companion (too childish, too costly).

## 3. System summary

- 80 variables: `Primitives`, `Color` (Light/Dark), `Spacing`, `Radius`.
- 11 text styles: Bricolage Grotesque (display) + Be Vietnam Pro (UI, Vietnamese-ready).
- 3 effect styles; motion tokens 100 / 200 / 250 / 150 ms.
- 26 component sets + 40 Lucide icon components, all with Auto Layout and token bindings.
- Contrast checked: text ≥ 4.5:1, controls ≥ 3:1 in both modes.

## 4. Screen inventory

Codes follow the feature sheet. Mobile frames are 412 × 917.

| Code | Screen | States designed |
|---|---|---|
| S02 | Today | Default, after check-in, dark, empty, loading, all done, database error, Vietnamese text |
| S03 | Habits | Default, empty |
| S04 | Todos | Grouped by date, Overdue filter, search with no result, empty |
| S05 | Report | Default, no data |
| S06 | Settings | Default |
| S07 | Habit detail | Done today, partial (8 glasses), ⋮ menu open |
| S08 | New/Edit habit | Filled, validation errors |
| S09 | Archived habits | Default |
| S10 | Todo detail | Overdue, done |
| S11 | New/Edit todo | Empty, filled, errors |
| S12 | Year heatmap | Day selected |
| S13 | Permissions | Exact alarms not allowed |
| S14 | Backup and restore | After an export |
| P01 | Delete todo dialog | – |
| P04 | Check-in sheet | – |
| P05 | Icon and colour sheet | – |
| P08 | Sort sheet | – |
| P09 | Load demo data dialog | – |
| P10 | Delete all data dialog | – |
| P11, P12, P13 | Undo snackbar, error banner, empty states | Inside the screens above |
| – | Tablet Today, Desktop Today, Desktop Todos with detail | **Proposal** |

Not designed: P02/P03 permission rationale (use the Info dialog), P06/P07 date and time pickers (use
themed M3 pickers), import preview, onboarding, phase-2 accounts and sync.

## 5. Key UX decisions

1. Today shows habits first, then todos, under the date; overdue todos raise one banner, not a list.
2. Box vs stamp: two different gestures for two different commitments.
3. Completing and checking in are one tap with Undo; dialogs only for irreversible deletes.
4. No Inbox or Upcoming screen: Todos are grouped by date (Overdue, Today, next days, No deadline).
5. Every state = colour + icon/word; heatmap and calendar cells have spoken labels.
6. Validation in plain words under the field; the form never loses input.
7. Local-first honesty: Settings shows last export and exact-alarm permission status.

## 6. Figma page structure

| Page | Contents |
|---|---|
| 00 Overview | Cover, principles, page guide, screen inventory with Designed / Proposal / Not designed |
| 01 Moodboard | Six reference apps (screenshots, inspiration only), other references, directions A/B/C |
| 02 Foundations | Colour light and dark, typography, spacing, radius, elevation, layout and breakpoints, motion, icons |
| 03 Components | Icons, atoms, composed components with variants |
| 04 Mobile | All mobile screens in sections by feature; sheets and dialogs section |
| 05 Tablet & Desktop | Adaptive layouts (proposal) |
| 06 Prototypes | Flow 1 "Today: check in, undo, add todo, go to Todos"; Flow 2 "Todos: filter, sort, open, mark done, edit" |

## 7. For developers

- Read values from Figma variables, not from screenshots. Dev Mode shows the token name on each fill.
- Implement `TodoTheme` with the mapping in design-system.md §9: M3 `ColorScheme` for standard slots,
  an `ExtendedColors` `CompositionLocal` for done / attention / highlight / margin / habit colours.
- Add Be Vietnam Pro and Bricolage Grotesque as font resources (or downloadable fonts); verify the
  Bricolage Grotesque licence first.
- Build the custom pieces as composables: `TodoCheckbox`, `HabitStamp`, `DeadlineTag`,
  `PriorityTag`, `DayCell`, `TodoRow`, `HabitRow`. Everything else is a themed M3 component.
- Map repository errors (`HabitError`) to the messages shown in S08 and S11.
- Strings in the designs are English; put them in `strings.xml` so a Vietnamese translation can follow.
- Respect `themeMode` and `weekStartDay` from settings in every screen.

## 8. Limitations and unresolved decisions

- The design has not been tested with users.
- No web or desktop client exists; page 05 is a proposal.
- Prototypes cover two flows; check-in sheet, habit forms and settings are static.
- Screenshots from App Store listings are on the moodboard for reference only; remove them before
  sharing the file publicly.
- The Bricolage Grotesque licence and the Figma Community kit licences were not verified.
- The Impeccable skill was not available, so no Impeccable review was run.
- Open: Settings as a tab or a top-bar icon; how weekly repeating todos appear when done; import
  replace vs merge; first-run experience; final UI language(s).
