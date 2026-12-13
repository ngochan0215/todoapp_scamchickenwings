# Design research

Phase 2. Real products and resources studied before choosing a direction. Screenshots of the six
apps are on page **01 Moodboard** of the Figma file
(https://www.figma.com/design/usbuKYOIalGInGnye3AzYh). They come from public App Store listings and
are there as **inspiration only**; they are © their owners and must not ship in the product.

Research tools used: web search and page fetches, plus the UI UX Pro Max skill (style, palette, type
and UX searches). The Impeccable skill was **not available** in this environment and was not used.

## 1. References

### 1.1 Todoist
- URL: https://apps.apple.com/app/todoist-to-do-list-planner/id572688855
- Identity: calm, efficient, red brand accent on white; "productivity tool for everyone".
- Layout: Inbox / Today / Upcoming / projects; list rows with a round checkbox on the left.
- Colours: white surfaces, red accent, priority flags in red / orange / blue.
- Type: system sans, medium weight titles.
- Components: priority-coloured checkbox rings, date chips, quick-add bar with natural language.
- Patterns: quick add from anywhere, swipe to schedule, Undo after completing.
- Strengths: completion is fast; priority readable at a glance through the ring colour.
- Weaknesses: generic look; many concepts (projects, labels, filters) for a student's needs.
- Inspiration taken: checkbox on the left, Undo instead of confirmation, priority with colour plus
  label. Avoid: the project/label hierarchy and the red brand.

### 1.2 TickTick
- URL: https://apps.apple.com/app/ticktick-to-do-list-calendar/id626144601
- Identity: feature-rich all-in-one (tasks, habits, focus timer, calendar).
- Layout: tab bar with many tools; habits in a separate grid.
- Colours: blue accent, themes; dense.
- Components: habit check-in circles, calendar views, Pomodoro.
- Strengths: shows that tasks and habits together is a real need.
- Weaknesses: crowded; habits feel bolted on; settings-heavy.
- Inspiration taken: tasks and habits in one app, a habit check-in on the home screen. Avoid: feature
  sprawl, the focus timer.

### 1.3 Things 3
- URL: https://apps.apple.com/app/things-3/id904237743
- Identity: crafted, quiet, "paper-like" calm; Apple Design Award winner.
- Layout: Today / Upcoming / Anytime / Someday; generous whitespace; headings by date.
- Colours: white, soft greys, blue accent, yellow star for Today.
- Type: strong hierarchy, large bold screen titles.
- Components: square-ish checkbox, date headings, the "Magic Plus" add button.
- Strengths: date-grouped Upcoming list; one yellow accent for "today"; delightful completion.
- Weaknesses: iOS only, paid; no habits.
- Inspiration taken: grouping by date (our Todos screen), one warm accent for "today", large titles.

### 1.4 Structured
- URL: https://apps.apple.com/app/structured-daily-planner/id1499198946
- Identity: colourful day timeline.
- Layout: vertical timeline of the day with coloured blocks.
- Colours: user colours per item on a light background.
- Strengths: the day as the hero; time is visible.
- Weaknesses: a time-blocking calendar is not in our scope.
- Inspiration taken: the date/day as the screen hero. Avoid: the timeline.

### 1.5 (Not Boring) Habits
- URL: https://apps.apple.com/app/not-boring-habits/id1593891243
- Identity: playful, 3D, sound and haptics, award-winning.
- Strengths: completion feels physical and rewarding.
- Weaknesses: heavy visuals, novelty may tire in long-term daily use; less readable data.
- Inspiration taken: make a check-in a tactile moment (our rubber-stamp). Avoid: 3D and heavy motion.

### 1.6 HabitKit
- URL: https://apps.apple.com/app/habitkit-habit-tracker/id6443918070
- Identity: dark, data-forward, GitHub-style heatmaps per habit.
- Components: habit cards with a contribution grid; colour per habit.
- Strengths: progress over time visible at a glance.
- Weaknesses: colours alone carry meaning; dark-only feel.
- Inspiration taken: per-habit colour and the year heatmap (our S12). Avoid: colour-only states.

### 1.7 Hobonichi Techo (paper planner)
- URL: https://www.1101.com/store/techo/en/2025/all_about/original/
- Identity: the beloved daily-page planner: one page per day, a grid, a date block, a quote line.
- Inspiration taken: the **day page** metaphor, the date block, a ruled line, a pen colour system.

### 1.8 Google — expressive Material design research
- URL: https://design.google/library/expressive-material-design-google-research
- Finding: expressive, emotional design (shape, colour, motion with purpose) helped users find key
  actions faster and was preferred, notably by younger users — without losing usability.
- Inspiration taken: permission to be expressive in a few, meaningful places (stamp, highlighter),
  while keeping M3 behaviour.

### 1.9 Linear — "How we redesigned the Linear UI"
- URL: https://linear.app/now/how-we-redesigned-the-linear-ui
- Finding: reduce colour, build on a few neutral steps plus contrast, let content lead.
- Inspiration taken: a mostly neutral, cool grey palette with colour reserved for meaning.

### 1.10 Material 3 Design Kit (Figma)
- URL: https://material.io/blog/material-3-figma-design-kit
- Use: component anatomy and states for Android (navigation bar, rail, sheets, pickers, snackbars).
- Inspiration taken: M3 sizes (48 dp targets, 80 dp bar, 64 dp top bar) and state layers.

### 1.11 Figma Community: "Habit Tracker App" and "Streaks UI Kit"
- URLs: https://www.figma.com/community/file/1312036587788327672 and
  https://www.figma.com/community/file/1608678217487974340
- Licence: CC BY 4.0 **according to the search listing only; not verified** on the file page.
- Use: browsed for patterns only. **Nothing was copied** into our file.

## 2. Licensing

| Resource | Licence | How it is used |
|---|---|---|
| App Store screenshots (1.1–1.6) | © their owners | Moodboard only, labelled "Inspiration only". Not for the product. |
| Hobonichi, Google, Linear articles | © their owners | Ideas only |
| Material 3 kit | Google, free to use for M3 design | Anatomy and sizes; our components are our own |
| Figma Community kits (1.11) | CC BY 4.0 per listing, unverified | Not used in the file |
| Lucide icons 0.469.0 | ISC | Imported as `icon/*` components; can ship |
| Be Vietnam Pro | SIL OFL 1.1 (https://fontsource.org/fonts/be-vietnam-pro/about) | UI text; can ship |
| Bricolage Grotesque | Believed SIL OFL (Google Fonts); **not verified** | Display text; verify before shipping |

## 3. Editable templates vs inspiration

No template was used. Searches on ThemeForest and UI8 found nothing that fitted an Android todo +
habit app with Vietnamese support, and the community kits' licences were unverified. Every component
in the Figma file was built from scratch with our own variables. The references are inspiration only.

## 4. Synthesis

1. **Students and young workers want both tasks and habits** (TickTick proves demand), but tools that
   merge them feel crowded. → Keep two clear sections on one Today page, with different gestures.
2. **The best apps own one memorable visual idea** (Things' yellow star, Not Boring's 3D, Hobonichi's
   day page). → Our idea: the day page with one highlighter and a pen colour code.
3. **Completion must be instant and forgiving.** Every reference uses Undo, none confirms a
   completion. → Undo snackbar; dialogs only for irreversible actions.
4. **Date grouping beats separate views** for a small product. → No Inbox or Upcoming screen; Todos
   grouped by date.
5. **Colour alone fails** (HabitKit, many heatmaps). → Every state has a colour *and* an icon, word or
   shape.
6. **Expressive, not childish** (Google research vs Not Boring's novelty). → Expressive moments are
   small: a stamp landing, a yellow highlight; the rest is calm, neutral and dense enough for daily use.
7. **Gaps no reference fills**: Vietnamese-ready typography; honest local-first states (export
   reminders, permission status for exact alarms).

## Sources

- https://apps.apple.com/app/todoist-to-do-list-planner/id572688855
- https://apps.apple.com/app/ticktick-to-do-list-calendar/id626144601
- https://apps.apple.com/app/things-3/id904237743
- https://apps.apple.com/app/structured-daily-planner/id1499198946
- https://apps.apple.com/app/not-boring-habits/id1593891243
- https://apps.apple.com/app/habitkit-habit-tracker/id6443918070
- https://www.1101.com/store/techo/en/2025/all_about/original/
- https://design.google/library/expressive-material-design-google-research
- https://developer.apple.com/news/?id=9ab1g4r3
- https://linear.app/now/how-we-redesigned-the-linear-ui
- https://material.io/blog/material-3-figma-design-kit
- https://www.figma.com/community/file/1312036587788327672
- https://www.figma.com/community/file/1608678217487974340
- https://fontsource.org/fonts/be-vietnam-pro/about
- https://tubikstudio.com/blog/?p=2617 (read partly; page was truncated)
