# Todo App — product design

Design proposal v2 (Dec 2026, "Calendar sticker book") for the Android todo + habit tracker. The Figma file is the single source of truth
for the UI; these documents explain the reasoning.

**Figma**: https://www.figma.com/design/usbuKYOIalGInGnye3AzYh — "Todo App — Product Design & Design
System".

| Document | Contents |
|---|---|
| [product-analysis.md](product-analysis.md) | What exists in code, what is documented, journeys, UX problems, open questions |
| [design-research.md](design-research.md) | 11 references with URLs, licensing, synthesis |
| [visual-direction.md](visual-direction.md) | v2 "Calendar sticker book" and how it was chosen; v1 "The Day Page" (superseded) |
| [design-system.md](design-system.md) | Tokens (HEX, light/dark), type, spacing, layout, motion, components, UX rules, M3 mapping |

## 1. Overview

A local-first Android app where students and young professionals keep today's todos and daily
habits in one place. Today the app has a data layer (Room, DataStore, HabitRepository) but no
screens; this design defines all phase-1 screens from the feature sheet.

## 2. Direction: "Calendar sticker book"

Your day as a sticker book. Today's date is a page torn from a Vietnamese *lịch bloc* wall calendar,
stuck tilted on a bright blue header; every habit you keep earns a die-cut sticker in that habit's
colour, and a 7-frame week strip fills up with them. Todos stay calm: flat white cards with a square
box on the left. Status colours still carry meaning (blue scheduled, green done, red overdue, amber
priority and streaks), always with an icon or word. It replaced v1 "The Day Page" (a planner page with
one yellow highlighter), which felt too serious. See [visual-direction.md](visual-direction.md).

## 3. System summary

- 92 variables: `Primitives`, `Color` (Light/Dark, incl. new `brand/*`, `sticker/*`, `fab/*`),
  `Spacing`, `Radius`.
- 11 text styles: Baloo 2 ExtraBold (display) + Be Vietnam Pro (UI); both Vietnamese-ready.
- Styles: 5 more variables each in `Style · Tết` and `Style · Sen` (Light/Dark), with 9 and 8 artwork
  components.
- 3 effect styles; motion tokens 100 / 200 / 250 / 150 ms; one signature moment (sticker lands).
- 27 component sets (new: Week frame) + Date sticker + 40 Lucide icon components, with Auto Layout and
  token bindings.
- Contrast checked: text ≥ 4.5:1, outlines ≥ 3:1 in both modes.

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
| S12 | Year heatmap (the app has a monthly sticker page instead, not drawn yet) | Day selected |
| S13 | Permissions | Exact alarms not allowed |
| S14 | Backup and restore | After an export |
| P01 | Delete todo dialog | – |
| P04 | Check-in sheet | – |
| P05 | Icon and colour sheet | – |
| P08 | Sort sheet | – |
| P09 | Load demo data dialog | – |
| P10 | Delete all data dialog | – |
| P11, P12, P13 | Undo snackbar, error banner, empty states | Inside the screens above |
| G12 | Tết style | Today light, dark and all done; the Style choice in Settings |
| G13 | Sen style | Today light, dark and all done; the Style choice in Settings |
| – | Tablet Today, Desktop Today, Desktop Todos with detail | **Proposal** |

Not designed: P02/P03 permission rationale (use the Info dialog), P06/P07 date and time pickers (use
themed M3 pickers), import preview, onboarding, phase-2 accounts and sync.

## 5. Key UX decisions

1. Today shows a sideways row of habit stickers first, then todos, under the date; the overdue count
   sits in the Todos header so two todos fit above the add button.
2. Box vs sticker: two different gestures for two different commitments.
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
| 03 Components | Icons, atoms, composed components with variants, Tết and Sen style artwork |
| 04 Mobile | All mobile screens in sections by feature, incl. G12 Tết and G13 Sen styles; sheets and dialogs section |
| 05 Tablet & Desktop | Adaptive layouts (proposal) |
| 06 Prototypes | Flow 1 "Today: check in, undo, add todo, go to Todos"; Flow 2 "Todos: filter, sort, open, mark done, edit" |

## 7. For developers

- Read values from Figma variables, not from screenshots. Dev Mode shows the token name on each fill.
- Implement `TodoTheme` with the mapping in design-system.md §9: M3 `ColorScheme` for standard slots,
  an `ExtendedColors` `CompositionLocal` for brand / sticker / fab / done / attention / highlight colours.
- Add Be Vietnam Pro and Baloo 2 as font resources (or downloadable fonts). Baloo 2 is SIL OFL 1.1
  (google/fonts `ofl/baloo2/OFL.txt`, checked Dec 2026).
- Build the custom pieces as composables: `TodoCheckbox`, `HabitSticker`, `DateSticker`, `WeekStrip`, `DeadlineTag`,
  `PriorityTag`, `DayCell`, `TodoRow`, `HabitRow`. Everything else is a themed M3 component.
- Map repository errors (`HabitError`) to the messages shown in S08 and S11.
- Strings in the designs are English. The app also has Vietnamese: every new text goes in both
  `values/strings.xml` and `values-vi/strings.xml`, with the words of the "Vietnamese text check" frame.
- The language choice in Settings (S06) is not drawn: it follows the "Theme" segment.
- Respect `themeMode` and `weekStartDay` from settings in every screen.

## 8. Limitations and unresolved decisions

- The design has not been tested with users.
- No web or desktop client exists; page 05 is a proposal.
- Prototypes cover two flows; check-in sheet, habit forms and settings are static.
- Screenshots from App Store listings are on the moodboard for reference only; remove them before
  sharing the file publicly.
- The Figma Community kit licences were not verified. Dark-mode stickers were checked for contrast
  but only the Today dark frame shows them; other dark screens were not drawn.
- v2 was chosen through Impeccable's direction round; its finish review results are in the final
  report of that change, not here.
- Open: Settings as a tab or a top-bar icon; how weekly repeating todos appear when done; import
  replace vs merge; first-run experience.
