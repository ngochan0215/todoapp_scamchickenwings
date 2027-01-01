# Design system — "Calendar sticker book"

v2 (Dec 2026), replacing v1 "The Day Page". The Figma file is the source of truth:
https://www.figma.com/design/usbuKYOIalGInGnye3AzYh — page 02 Foundations (tokens), 03 Components.
Everything below exists in Figma as variables, styles and components with the same names. Variable
names from v1 were kept where the role is unchanged, so bindings carried over; values changed.

## 1. Colour

### 1.1 Primitives (collection `Primitives`)

| Group | Steps |
|---|---|
| paper | 0 #FFFFFF · 100 #F4F5FB · 200 #E9EBF7 · 300 #D8DCEE |
| graphite | 300 #A9AFC8 · 400 #9097B2 · 500 #767D99 · 550 #6E7591 · 600 #565D78 · 700 #454B63 |
| ink | 50 #EEF0FA · 600 #2C2F45 · 700 #22243A · 800 #1A1C2E · 850 #16161D · 900 #111225 · 950 #0B0C18 |
| blue | 100 #E1E8FF · 300 #9DB4FF · 500 #2D5BFF (brand field) · 600 #2346E0 (text) · 900 #1B2F80 |
| green | 100 #DDF7C4 · 300 #A6E86B · 600 #2F7A12 · 900 #23401A |
| red | 100 #FFE3E6 · 200 #FFB8C0 · 300 #FF8E99 · 500 #E0303F (calendar strip) · 600 #C42232 · 800 #7A2B33 · 900 #5A1B22 |
| amber | 100 #FFF0C2 · 300 #FFCB4D · 700 #8A4B00 · 900 #4D3508 |
| sticker | lime #C8F03C · pink #FF5C93 · orange #FF8A3D · lime-2 #C8F03C · teal #2EC4B6 · sky #4DA8FF · violet #7B6CFF · orchid #C86BFA · pebble #8A93A8 |

Sticker colours are the user's choice for a habit: its icon tile, its done stickers, its week marks
and calendar days. Icons and text on them are always ink #16161D (≥ 4.6:1 on every one; violet is the
lowest). They never carry state on their own: a done sticker also has a tick.

### 1.2 Semantic tokens (collection `Color`, modes Light / Dark)

Components use only these.

| Token | Light | Dark | Use |
|---|---|---|---|
| brand/field | #2D5BFF | #2346E0 | Today header, nav and sidebar active marker |
| brand/on-field | #FFFFFF | #FFFFFF | Text and icons on the brand field |
| brand/calendar-strip | #E0303F | #C42232 | Month strip of the date sticker only |
| sticker/done | #FF5C93 | #FF5C93 | Default done-sticker fill (screens override with the habit's colour) |
| sticker/edge | #FFFFFF | #EEF0FA | Die-cut edge; body of the date sticker and today's week frame |
| sticker/on | #16161D | #16161D | Ticks and text on stickers |
| sticker/slot | #767D99 | #767D99 | Dashed outline of an empty slot (due habit, scheduled day) |
| sticker/ink-blue | #2D5BFF | #2346E0 | Date numeral and today label on light sticker paper |
| fab/fill · fab/on | #16161D · #C8F03C | #C8F03C · #16161D | Add button |
| bg/page | #F4F5FB | #111225 | Paper behind everything |
| bg/surface | #FFFFFF | #1A1C2E | Cards: rows, sheets, bars |
| bg/elevated | #FFFFFF | #22243A | Menus, dialogs, sheets |
| bg/sunken | #E9EBF7 | #0B0C18 | Segments, tracks, "not today" slots |
| bg/inverse | #16161D | #EEF0FA | Snackbar, scrim (40 %) |
| text/primary | #16161D | #EEF0FA | Titles, body |
| text/secondary | #454B63 | #A9AFC8 | Supporting text |
| text/disabled | #9097B2 | #565D78 | Disabled labels (exempt from contrast) |
| text/inverse | #FFFFFF | #111225 | On bg/inverse and action/primary |
| border/rule | #D8DCEE | #2C2F45 | Dividers |
| border/control | #6E7591 | #767D99 | Checkbox, field and chip outlines (≥ 3:1) |
| border/margin | #FFB8C0 | #7A2B33 | Unused in v2 (the margin line is hidden); kept so old bindings resolve |
| action/primary | #16161D | #EEF0FA | Primary button, selected chip |
| highlight/fill · highlight/on | #C8F03C · #16161D | same | Lime fill under ink text (rare) |
| schedule/fg · /container | #2346E0 · #E1E8FF | #9DB4FF · #1B2F80 | Dates, reminders, info, partial count |
| done/fg · /container | #2F7A12 · #DDF7C4 | #A6E86B · #23401A | Done todos, report bars, success |
| overdue/fg · /container | #C42232 · #FFE3E6 | #FF8E99 · #5A1B22 | Overdue, errors, delete |
| attention/fg · /container | #8A4B00 · #FFF0C2 | #FFCB4D · #4D3508 | High priority, streaks, warnings |

Rules:
- Brand blue is a **field**, not a status colour: the header and the "you are here" marker. Status
  blue (schedule/fg) is a different, darker token.
- Calendar red appears only on the date sticker's month strip; everywhere else red means overdue or
  destructive.
- Every state uses colour plus an icon, word or shape (tick, dashed outline, skip icon, ×).
- Contrast (checked with a script, Dec 2026): all text pairs ≥ 4.5:1 and outlines ≥ 3:1, light and
  dark, after the finish review raised the dark slot outline (was 2.59:1) and darkened the week-frame
  tint (white labels were 3.95:1). Tightest now: white on the calendar strip 4.5:1 (12 sp ExtraBold),
  slot outline 4.07:1 light / 4.13:1 dark.
- Missed days use a grey ×, never red: red is only overdue and destructive.

### 1.3 Seasonal style: Tết (collection `Style · Tết`, modes Light / Dark; G12)

An optional style. Each token replaces one `Color` token while the style is on; all others stay.

| Token | Light | Dark | Replaces |
|---|---|---|---|
| tet/field | #96262C | #6E1A20 | brand/field |
| tet/on-field | #FFFFFF | #FFFFFF | brand/on-field |
| tet/calendar-strip | #FFCB4D | #F2B632 | brand/calendar-strip |
| tet/on-strip | #5A1B22 | #5A1B22 | brand/on-field, for the month text only |
| tet/ink | #96262C | #96262C | sticker/ink-blue |

Artwork (page 03, "Tết style artwork"): `tet/branch-both` (hoa mai and hoa đào), `tet/hoa-mai`, `tet/hoa-dao`,
`tet/petal-mai`, `tet/petal-dao`, `tet/li-xi`, `tet/banh-chung`, `tet/banh-tet`, `tet/firework`. They are decoration, so TalkBack skips them.
Contrast, calculated from the values above: white on the field 8.04:1 light / 11.47:1 dark, month on
the strip 8.61:1 / 7.13:1, numeral on the paper 8.04:1 / 7.08:1.

### 1.4 Sen (lotus) style (collection `Style · Sen`, modes Light / Dark; G13)

Works like the Tết style, but fits all year.

| Token | Light | Dark | Replaces |
|---|---|---|---|
| sen/field | #24625D | #184642 | brand/field |
| sen/on-field | #FFFFFF | #FFFFFF | brand/on-field |
| sen/calendar-strip | #F4B3C8 | #E59DB6 | brand/calendar-strip |
| sen/on-strip | #4E1A33 | #4E1A33 | brand/on-field, for the month text only |
| sen/ink | #24625D | #24625D | sticker/ink-blue |

Artwork (page 03, "Sen style artwork"): `sen/pond-corner`, `sen/hoa-sen`, `sen/nu-sen`, `sen/la-sen`,
`sen/dai-sen`, `sen/chuon-chuon`, `sen/petal-dam`, `sen/petal-nhat`. Decoration too, so TalkBack skips them.
Contrast, calculated from the values above: white on the field 7.05:1 light / 10.53:1 dark, month on
the strip 7.98:1 / 6.47:1, numeral on the paper 7.05:1 / 6.2:1.

## 2. Typography

Fonts: **Baloo 2** (display) and **Be Vietnam Pro** (everything else). Both ship a Vietnamese subset;
line heights leave room for stacked marks (ể, ỗ).

| Style | Font | Size / line | Tracking | Use |
|---|---|---|---|---|
| Display/Day | Baloo 2 ExtraBold | 44/48 | −1 % | Large dates |
| Display/Stat | Baloo 2 ExtraBold | 34/38 | −1 % | Big numbers in Report and detail |
| Heading/Screen | Baloo 2 ExtraBold | 30/36 | −0.5 % | Screen titles, Today headline |
| Heading/Section | Be Vietnam Pro Bold | 18/26 | 0 | Section headers |
| Body/Large | Be Vietnam Pro Medium | 16/24 | 0 | Row titles |
| Body/Large done | as Body/Large + strikethrough | 16/24 | 0 | Completed todo titles |
| Body/Default | Be Vietnam Pro Regular | 16/24 | 0 | Body, field values |
| Body/Small | Be Vietnam Pro Regular | 14/20 | 0 | Supporting text |
| Label/Large | Be Vietnam Pro SemiBold | 16/24 | 0 | Buttons |
| Label/Default | Be Vietnam Pro SemiBold | 14/20 | 0 | Chips, field labels, tags |
| Label/Small | Be Vietnam Pro Medium | 12/16 | 0 | Captions, legends (minimum size) |

The date sticker numeral is Baloo 2 ExtraBold 60/60 inside the component. Sizes are in sp and must
scale with the system font size; layouts were checked to wrap, not clip.

## 3. Spacing, radius, elevation

- Spacing (collection `Spacing`): 4, 8, 12, 16, 20, 24, 32, 40, 48. Screen margin 16; between cards
  8; between sections 24.
- Radius (collection `Radius`): cell 7 (checkbox), control 14 (buttons, fields, chips), page 20
  (cards, rows), sheet 28 (sheets, dialogs, header bottom corners 30). Stickers 16 (habit), 10 (day
  cell), 7 (week mark).
- Elevation (effect styles): Elevation/Raised, Elevation/Sheet, Elevation/Dialog. Stickers carry
  their own small drop shadow (0, 2–5, blur 3–10, ink-navy 20–28 %). In dark mode elevation is mostly
  bg/elevated, not shadow.

## 4. Layout and breakpoints

| Window class | Width | Navigation | Content |
|---|---|---|---|
| Compact | < 600 dp | Bottom bar, 5 items, 80 dp | One column, 16 margin; reference 412 × 917 |
| Medium | 600–839 dp | Navigation rail 96 dp | One column, max 640 |
| Expanded | 840–1199 dp | Rail | List + detail pane |
| Large | ≥ 1200 dp | Sidebar 256 dp | Habits and Todos side by side; detail pane 440 |

Top bar 64 dp. Touch targets ≥ 48 × 48 dp. Tablet and desktop layouts are a **proposal**: no such
client exists yet.

## 5. Motion

| Token | Duration | Use |
|---|---|---|
| motion/quick | 100 ms | Press, hover, toggle states |
| motion/stamp | 200 ms | Sticker lands: scale 1.15 → 1, rotate to −6°, shadow grows (the one signature moment) |
| motion/move | 250 ms | Screen transitions, a row moving to Done |
| motion/exit | 150 ms | Dismissals (exit faster than enter) |

Snackbar stays 4 s, or 10 s when TalkBack is on. Honour "remove animations": state changes instantly,
the sticker appears in place.

While the AI planner drafts (S16, up to a minute), blank slots become draft cards one by one: each line
is written in one motion/move, and the pauses between cards grow. It does not claim real progress.

Tết style (G12): on Today, about 10 hoa mai and hoa đào petals fall behind all text and cards,
16 s from top to bottom with a slight sway. They stop when Today is not on screen, and with "remove
animations" there are none. On "All done" fireworks take their place: one short burst when the last habit
or todo of the day is done, then still, never looping; with "remove animations" they are simply there.
The burst takes 900 ms (motion/celebrate), the second firework starting a little after the first.

Sen style (G13): the same falling petals, in two pinks. On "All done" the lotus opens once, then
stays still; with "remove animations" it is already open. Opening takes
900 ms too. With text larger than 1.15 times, the corner artwork of both styles makes room for the text.

## 6. Icons

Lucide 0.469.0 (ISC), 24 px, 2 px stroke, as `icon/<name>` components (40). Icon-only buttons always
have a content description; decorative icons have none.

## 7. Components

All in 03 Components with variants. "State" lists the variants built.

Variant properties exactly as built in Figma (component-property text, booleans and instance swaps
are not listed).

| Component | Variants |
|---|---|
| Button | Style Primary / Secondary / Text / Danger × State Default / Hover / Pressed / Focus / Disabled / Loading |
| Icon button | State Default / Hover / Pressed / Focus / Disabled |
| Add button | State Default / Pressed / Focus |
| Todo checkbox | State Open / Pressed / Focus / Overdue / Done / Disabled |
| Habit stamp (the sticker) | State Due / Pressed / Focus / Partial / Done / Skipped / Not today |
| Date sticker | Single component; text properties Day, Month, Weekday. Placed rotated −4° |
| Week frame | State Stuck / Missed / Today / Future; text properties Label, Count ("3/4"). Sticker = last habit stuck that day |
| Habit sticker tile | State Done / Due / Partial / Skipped / Loading; text properties Name, Detail. Today's habit row, scrolls sideways |
| Day cell | State Done / Skipped / Missed / Today / Scheduled / Off / Selected |
| Week mark | State Done / Skipped / Missed / Today / Scheduled / Off |
| Progress cell | State Empty / Filled |
| Filter chip | Selected No / Yes × State Default / Pressed / Focus / Disabled |
| Priority tag | Level High / Medium / Low |
| Deadline tag | Tone Scheduled / Today / Overdue / Done / None |
| Switch | Value On / Off × State Default / Focus / Disabled |
| Segment | Selected No / Yes × State Default / Focus / Disabled |
| Weekday toggle | State Off / On / Focus / Disabled |
| Nav item | Active No / Yes × State Default / Pressed / Focus |
| Sidebar item | State Default / Hover / Focus / Active |
| Todo row | State Open / Pressed / Focus / Selected / Overdue / Done / Loading |
| Habit row | State Due / Pressed / Focus / Partial / Done / Skipped / Loading |
| Habit card | State Due / Partial / Done / Not today |
| Text field | State Empty / Focus / Filled / Error / Disabled |
| Picker field | State Default / Pressed / Focus / Error / Disabled |
| Settings row | Trailing Chevron / Switch / Value / Danger |
| Top bar | Type Root / Back / Close |
| Bottom bar | Active Today / Habits / Todos / Report / Settings |
| Dialog | Type Confirm / Danger / Info |
| Banner | Tone Overdue / Warning / Info |
| Status bar, Snackbar, Section header, Empty state | Single component with text properties |

Rows and habit cards are separate rounded cards (no outer section box, no dividers); the v1 margin
line is hidden in the Todo row component. Hover states exist only where a pointer is likely (buttons, sidebar); on phones, pressed and focus
states are what matter.

## 8. UX principles

- **Create**: one Add button per screen (bottom right on Today/Todos, "New habit" on Habits). Only the
  title is required; everything else is optional and collapsed into rows. Save is always visible at
  the bottom.
- **Edit**: same form as create, pre-filled; title "Edit todo"/"Edit habit". Closing with unsaved
  changes asks "Discard changes?".
- **Delete**: from the detail ⋮ menu, always confirmed by a dialog (P01) because deletion cannot be
  undone; the dialog names the item and uses a red Danger button. "Delete all data" (P10) also says
  what is lost and suggests exporting first. Archiving a habit is the reversible alternative.
- **Status**: todo box on the left (ticked → green, strikethrough, "Done 09:12"); habit sticker on
  the right (lands tilted −6° in the habit's colour with a white edge and an ink tick). Due = dashed
  empty slot. Skipped shows a skip icon and grey, not red.
- **Overdue**: red tag with clock icon "Overdue · Wed 16 Dec"; red checkbox outline; on Today the
  Todos section header says "1 overdue · 4 left" (the v1 banner was dropped so two todos fit above
  the add button; tapping the red todo replaces "Review"). Never red for anything else on a screen.
- **Add button**: icon-only (content description "Add todo") on Today; extended "+ Todo" elsewhere,
  collapsing on scroll. Lists end with 88 dp bottom padding so nothing stays under it.
- **Navigation**: five tabs; detail screens use Back; forms use Close. Back from a form with changes
  confirms.
- **Filter and sort**: chips (All, Today, Overdue, Done) above the list with counts; sort in a bottom
  sheet (Deadline, Priority). Search on the Todos screen; no-result state offers "Clear search".
- **Empty states**: say what the screen is for and offer the one action ("No habits yet — Add your
  first habit"; "Load demo data" in Settings for exploration).
- **Errors**: inline, under the field, red with icon, in plain words: "Write what needs doing", "Pick
  a time before the deadline, 17:00", "Choose at least one day". Data errors: banner with Retry.
- **Confirmations**: success is shown by the change itself plus a snackbar with Undo; no success
  dialogs.
- **Keyboard and accessibility**: all actions reachable by TalkBack and a hardware keyboard; focus
  ring 2 dp ink (or blue-300 in dark); logical focus order; each heatmap and calendar cell has a
  spoken label ("16 December, 4 of 4 done"). Proposed desktop shortcuts: N new todo, / search.
- **Contrast**: 4.5:1 text, 3:1 controls and focus, in both modes; state never by colour alone.

## 9. Mapping to Compose / Material 3

| Design token | M3 `ColorScheme` slot |
|---|---|
| action/primary, text/inverse | primary, onPrimary |
| schedule/fg, schedule/container | secondary (or tertiary), secondaryContainer |
| bg/page | background |
| bg/surface / elevated / sunken | surface, surfaceContainerHigh, surfaceContainerLow |
| text/primary, text/secondary | onSurface, onSurfaceVariant |
| border/control, border/rule | outline, outlineVariant |
| overdue/fg, overdue/container | error, errorContainer |
| bg/inverse | inverseSurface |

Tokens with no M3 slot (brand, sticker, fab, done, attention, highlight, sticker colours) go in a small
`ExtendedColors` object exposed through a `CompositionLocal` in `TodoTheme`. Type styles map to an
M3 `Typography` plus two display extras. The brand field could also feed `primaryContainer`;
keep it in `ExtendedColors` so `primary` stays the ink action colour.
