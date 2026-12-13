# Design system — "The Day Page"

Phase 4. The Figma file is the source of truth:
https://www.figma.com/design/usbuKYOIalGInGnye3AzYh — page 02 Foundations (tokens), 03 Components.
Everything below exists in Figma as variables, styles and components with the same names.

## 1. Colour

### 1.1 Primitives (collection `Primitives`)

| Group | Steps |
|---|---|
| paper | 0 #FFFFFF · 100 #EDF1F4 · 200 #E1E8ED · 300 #D3DDE4 |
| graphite | 300 #AAB8C5 · 400 #93A0AB · 500 #7A8A99 · 550 #74838F · 600 #5E6D7B · 700 #4A5968 |
| ink | 50 #EEF3F6 · 600 #2D3A48 · 700 #222D39 · 800 #18212B · 850 #15202E · 900 #10171F · 950 #0B1117 |
| blue | 100 #DDE6FB · 300 #9DB8FF · 600 #2450C7 · 900 #23376B |
| green | 100 #D3EEE0 · 300 #79D2A5 · 600 #17724C · 900 #15452F |
| red | 100 #FBE0DB · 200 #EFB4AB · 300 #FF9E8D · 600 #BF301E · 800 #7A3F38 · 900 #5A231B |
| amber | 100 #FBE6C2 · 300 #F2BF62 · 700 #8A4B00 · 900 #4D3508 |
| highlighter | 400 #FFDD43 |
| habit | rose #B83A6B · orange #B85400 · moss #4F7A28 · teal #0E7C7B · sky #1F6FB2 · indigo #4B57C4 · plum #94408F · slate #566573 |

Habit colours are the user's choice for a habit's icon tile and calendar; white icons on them pass
4.5:1. They never carry state.

### 1.2 Semantic tokens (collection `Color`, modes Light / Dark)

Components use only these.

| Token | Light | Dark | Use |
|---|---|---|---|
| bg/page | #EDF1F4 | #10171F | The desk behind everything |
| bg/surface | #FFFFFF | #18212B | Sheets: rows, cards, bars |
| bg/elevated | #FFFFFF | #222D39 | Menus, dialogs, sheets |
| bg/sunken | #E1E8ED | #0B1117 | Segments, empty progress cells, tracks |
| bg/inverse | #15202E | #EEF3F6 | Snackbar, scrim (40 %) |
| text/primary | #15202E | #EEF3F6 | Titles, body |
| text/secondary | #4A5968 | #AAB8C5 | Supporting text |
| text/disabled | #93A0AB | #5E6D7B | Disabled labels (exempt from contrast) |
| text/inverse | #FFFFFF | #10171F | On bg/inverse and action/primary |
| border/rule | #D3DDE4 | #2D3A48 | Dividers, card outlines |
| border/control | #74838F | #7A8A99 | Checkbox, field and chip outlines (≥3:1) |
| border/margin | #EFB4AB | #7A3F38 | The red margin rule beside todo rows (decorative) |
| action/primary | #15202E | #EEF3F6 | Primary button, selected chip |
| highlight/fill | #FFDD43 | #FFDD43 | Today marker, highlighted text background |
| highlight/on | #15202E | #15202E | Text on the highlighter |
| schedule/fg · /container | #2450C7 · #DDE6FB | #9DB8FF · #23376B | Dates, reminders, info |
| done/fg · /container | #17724C · #D3EEE0 | #79D2A5 · #15452F | Done, check-in, success |
| overdue/fg · /container | #BF301E · #FBE0DB | #FF9E8D · #5A231B | Overdue, errors, delete |
| attention/fg · /container | #8A4B00 · #FBE6C2 | #F2BF62 · #4D3508 | High priority, streaks, warnings |

Rules:
- The highlighter is a **fill only**, always with ink text on top. Never yellow text.
- Each pen colour means one thing. Blue is never decoration, red is never a brand colour.
- Every state uses colour plus an icon, word or shape.
- Contrast (checked with a script): all text pairs ≥ 4.5:1, control borders ≥ 3:1 in both modes.

## 2. Typography

Fonts: **Bricolage Grotesque** (display) and **Be Vietnam Pro** (everything else). Be Vietnam Pro was
designed for Vietnamese diacritics; line heights leave room for stacked marks (ể, ỗ).

| Style | Font | Size / line | Tracking | Use |
|---|---|---|---|---|
| Display/Day | Bricolage Grotesque Bold | 40/44 | −1 | Date block on Today |
| Display/Stat | Bricolage Grotesque Bold | 32/36 | −0.5 | Big numbers in Report and detail |
| Heading/Screen | Bricolage Grotesque Bold | 28/34 | −0.5 | Screen titles |
| Heading/Section | Be Vietnam Pro SemiBold | 18/26 | 0 | Section headers |
| Body/Large | Be Vietnam Pro Medium | 16/24 | 0 | Row titles |
| Body/Large done | as Body/Large + strikethrough | 16/24 | 0 | Completed todo titles |
| Body/Default | Be Vietnam Pro Regular | 16/24 | 0 | Body, field values |
| Body/Small | Be Vietnam Pro Regular | 14/20 | 0 | Supporting text |
| Label/Large | Be Vietnam Pro SemiBold | 16/24 | 0 | Buttons |
| Label/Default | Be Vietnam Pro SemiBold | 14/20 | 0 | Chips, field labels, tags |
| Label/Small | Be Vietnam Pro Medium | 12/16 | 0 | Captions, legends (minimum size) |

Sizes are in sp and must scale with the system font size; layouts were checked to wrap, not clip.

## 3. Spacing, radius, elevation

- Spacing (collection `Spacing`): 4, 8, 12, 16, 20, 24, 32, 40, 48. Screen margin 16; between rows
  8; between sections 24.
- Radius (collection `Radius`): cell 4 (day cells, checkbox), control 8 (buttons, fields, chips),
  page 12 (cards, rows), sheet 20 (bottom sheet top corners, dialogs). Habit stamp is a circle.
- Elevation (effect styles): Elevation/Raised (cards on hover/drag), Elevation/Sheet (bottom sheets,
  menus), Elevation/Dialog. In dark mode elevation is mostly shown by bg/elevated, not shadow.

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
| motion/stamp | 200 ms | Habit stamp lands (scale 1.15 → 1, rotate to 5°) |
| motion/move | 250 ms | Screen transitions, a row moving to Done |
| motion/exit | 150 ms | Dismissals (exit faster than enter) |

Snackbar stays 4 s, or 10 s when TalkBack is on. Honour "remove animations": state changes instantly,
no stamp bounce.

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
| Habit stamp | State Due / Pressed / Focus / Partial / Done / Skipped / Not today |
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

Hover states exist only where a pointer is likely (buttons, sidebar); on phones, pressed and focus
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
- **Status**: todo box on the left (ticked → green, strikethrough, "Done 09:12"); habit stamp on the
  right (lands rotated, green). Skipped shows a skip icon and grey, not red.
- **Overdue**: red tag with clock icon "Overdue · Wed 16 Dec"; red checkbox outline; banner on Today
  "1 todo is overdue · Review". Never red for anything else on the same screen.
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

Tokens with no M3 slot (done, attention, highlight, margin, habit colours) go in a small
`ExtendedColors` object exposed through a `CompositionLocal` in `TodoTheme`. Type styles map to an
M3 `Typography` plus two display extras.
