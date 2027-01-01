---
name: Todo App
description: Today's todos and daily habits as a calendar sticker book.
colors:
  brand-field: "#2D5BFF"
  on-brand-field: "#FFFFFF"
  calendar-strip-red: "#E0303F"
  sticker-pink: "#FF5C93"
  sticker-orange: "#FF8A3D"
  sticker-lime: "#C8F03C"
  sticker-teal: "#2EC4B6"
  sticker-sky: "#4DA8FF"
  sticker-violet: "#7B6CFF"
  sticker-orchid: "#C86BFA"
  sticker-pebble: "#8A93A8"
  sticker-edge: "#FFFFFF"
  sticker-slot: "#767D99"
  ink: "#16161D"
  paper: "#F4F5FB"
  surface: "#FFFFFF"
  sunken: "#E9EBF7"
  text-secondary: "#454B63"
  text-disabled: "#9097B2"
  rule: "#D8DCEE"
  control-outline: "#6E7591"
  schedule-blue: "#2346E0"
  schedule-container: "#E1E8FF"
  done-green: "#2F7A12"
  done-container: "#DDF7C4"
  overdue-red: "#C42232"
  overdue-container: "#FFE3E6"
  attention-amber: "#8A4B00"
  attention-container: "#FFF0C2"
typography:
  display-day:
    fontFamily: "Baloo 2, sans-serif"
    fontSize: "44sp"
    fontWeight: 800
    lineHeight: "48sp"
    letterSpacing: "-0.01em"
  display-stat:
    fontFamily: "Baloo 2, sans-serif"
    fontSize: "34sp"
    fontWeight: 800
    lineHeight: "38sp"
    letterSpacing: "-0.01em"
  heading-screen:
    fontFamily: "Baloo 2, sans-serif"
    fontSize: "30sp"
    fontWeight: 800
    lineHeight: "36sp"
    letterSpacing: "-0.005em"
  heading-section:
    fontFamily: "Be Vietnam Pro, sans-serif"
    fontSize: "18sp"
    fontWeight: 700
    lineHeight: "26sp"
    letterSpacing: "0em"
  body-large:
    fontFamily: "Be Vietnam Pro, sans-serif"
    fontSize: "16sp"
    fontWeight: 500
    lineHeight: "24sp"
    letterSpacing: "0em"
  body-default:
    fontFamily: "Be Vietnam Pro, sans-serif"
    fontSize: "16sp"
    fontWeight: 400
    lineHeight: "24sp"
    letterSpacing: "0em"
  body-small:
    fontFamily: "Be Vietnam Pro, sans-serif"
    fontSize: "14sp"
    fontWeight: 400
    lineHeight: "20sp"
    letterSpacing: "0em"
  label-large:
    fontFamily: "Be Vietnam Pro, sans-serif"
    fontSize: "16sp"
    fontWeight: 600
    lineHeight: "24sp"
    letterSpacing: "0em"
  label-default:
    fontFamily: "Be Vietnam Pro, sans-serif"
    fontSize: "14sp"
    fontWeight: 600
    lineHeight: "20sp"
    letterSpacing: "0em"
  label-small:
    fontFamily: "Be Vietnam Pro, sans-serif"
    fontSize: "12sp"
    fontWeight: 500
    lineHeight: "16sp"
    letterSpacing: "0em"
rounded:
  small-sticker: "5dp"
  week-mark: "7dp"
  cell: "7dp"
  day-cell: "10dp"
  control: "14dp"
  sticker: "16dp"
  page: "20dp"
  sheet: "28dp"
  header: "30dp"
spacing:
  xxs: "4dp"
  xs: "8dp"
  sm: "12dp"
  md: "16dp"
  lg: "20dp"
  xl: "24dp"
  2xl: "32dp"
  3xl: "40dp"
  4xl: "48dp"
components:
  button-primary:
    backgroundColor: "{colors.ink}"
    textColor: "{colors.surface}"
    typography: "{typography.label-large}"
    rounded: "{rounded.control}"
    height: "48dp"
  button-secondary:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.ink}"
    typography: "{typography.label-large}"
    rounded: "{rounded.control}"
    height: "48dp"
  button-danger:
    backgroundColor: "{colors.overdue-red}"
    textColor: "{colors.surface}"
    typography: "{typography.label-large}"
    rounded: "{rounded.control}"
    height: "48dp"
  add-button:
    backgroundColor: "{colors.ink}"
    textColor: "{colors.sticker-lime}"
    typography: "{typography.label-large}"
    rounded: "{rounded.control}"
  filter-chip:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.ink}"
    typography: "{typography.label-default}"
    rounded: "{rounded.control}"
  filter-chip-selected:
    backgroundColor: "{colors.ink}"
    textColor: "{colors.surface}"
  todo-row:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.ink}"
    typography: "{typography.body-large}"
    rounded: "{rounded.page}"
  todo-checkbox:
    rounded: "{rounded.cell}"
    size: "24dp"
  habit-sticker-done:
    backgroundColor: "{colors.sticker-pink}"
    textColor: "{colors.ink}"
    rounded: "{rounded.sticker}"
  habit-sticker-due:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.ink}"
    rounded: "{rounded.sticker}"
  priority-tag-high:
    backgroundColor: "{colors.attention-container}"
    textColor: "{colors.attention-amber}"
    typography: "{typography.label-small}"
  deadline-tag-overdue:
    textColor: "{colors.overdue-red}"
    typography: "{typography.label-small}"
  nav-item-active:
    backgroundColor: "{colors.brand-field}"
    textColor: "{colors.on-brand-field}"
  today-header:
    backgroundColor: "{colors.brand-field}"
    textColor: "{colors.on-brand-field}"
    rounded: "{rounded.header}"
---

# Design System: Todo App

## Overview

**Creative North Star: "Calendar sticker book"**

Your day as a sticker book. Today's date is a page torn from a lịch bloc, the Vietnamese tear-off wall calendar, stuck tilted on an electric blue field. Every habit you keep earns a die-cut sticker in that habit's own colour, and the week fills up like a strip of sticker frames. The play lives in colour, a white die-cut edge and a little tilt, never in a mascot, so a work todo sits as comfortably here as a reading habit.

Everything that is not a sticker stays flat and calm: white rounded cards on cool paper, ink text, square tick boxes for todos. That contrast is the system. Stickers are the reward and the only objects that tilt, cast their own shadow and carry a habit colour; the rest of the screen is quiet enough to read at a glance between classes.

The world refuses the white list with one accent colour that most todo apps ship, and the grey planner page of the superseded v1 "The Day Page". It also refuses mascots and decorative motion: one moment moves, the sticker landing.

**Key Characteristics:**
- Electric blue field for the Today header and the "you are here" marker only.
- Die-cut stickers (white edge, soft drop shadow, slight tilt) in eight user-chosen habit colours.
- Empty habit slot = dashed outline; todo = square box on a flat white card.
- Baloo 2 ExtraBold for dates, titles and big numbers; Be Vietnam Pro for everything else, Vietnamese diacritics first-class.
- Colour states always paired with an icon, word or shape.

## Colors

A cool paper ground and ink text carry the screen; one electric blue field and eight bright sticker colours carry the joy; four muted-container status pairs carry meaning.

### Primary
- **Electric Field Blue** (#2D5BFF light, #2346E0 dark): the Today header, the active pill in the bottom bar and the sidebar active marker. A field, never a status colour. White on it (#FFFFFF).
- **Calendar Strip Red** (#E0303F light, #C42232 dark): the month strip of the date sticker, nothing else. White 12sp ExtraBold on it is the tightest pair in the system (4.5:1).

### Secondary
- **Sticker colours** (pink #FF5C93, orange #FF8A3D, lime #C8F03C, teal #2EC4B6, sky #4DA8FF, violet #7B6CFF, orchid #C86BFA, pebble #8A93A8): the user picks one per habit; it fills that habit's icon tile, done stickers, week marks and calendar days. Identical in light and dark. Text and ticks on them are always ink #16161D (lowest is violet, still at least 4.6:1).
- **Sticker Lime** (#C8F03C) doubles as the plus on the ink add button and, rarely, a highlight fill under ink text.

### Tertiary (status)
- **Schedule Blue** (#2346E0 on #E1E8FF; dark #9DB4FF on #1B2F80): dates, reminders, info banners, partial counts. Darker than the field on purpose.
- **Done Green** (#2F7A12 on #DDF7C4; dark #A6E86B on #23401A): ticked todos, report bars, success.
- **Overdue Red** (#C42232 on #FFE3E6; dark #FF8E99 on #5A1B22): overdue, errors, delete.
- **Attention Amber** (#8A4B00 on #FFF0C2; dark #FFCB4D on #4D3508): high priority, streak flames, warnings.

### Neutral
- **Ink** (#16161D; dark text #EEF0FA): titles, body, primary buttons, selected chips, the add button.
- **Cool Paper** (#F4F5FB; dark #111225): the ground behind everything.
- **Card White** (#FFFFFF; dark #1A1C2E): rows, cards, bars. Elevated surfaces are #FFFFFF / #22243A.
- **Sunken Lavender** (#E9EBF7; dark #0B0C18): segment tracks, "not today" slots.
- **Graphite Secondary** (#454B63; dark #A9AFC8): supporting text. Disabled #9097B2 / #565D78.
- **Rule** (#D8DCEE; dark #2C2F45) for dividers; **Control Outline** (#6E7591; dark #767D99) for checkbox, field and chip outlines.
- **Slot Grey** (#767D99 both modes): dashed outline of an empty sticker slot.

### Named Rules
**The Field Is Not a Status Rule.** Electric blue #2D5BFF marks where you are (header, active tab); anything that means "scheduled" uses Schedule Blue #2346E0 instead.

**The One Red Rule.** Red on a screen means overdue or destructive. Calendar red appears only in the date sticker's month strip, and missed days are a grey ×, never red.

**The Style Rule (G12 and G13).** A style is a choice in Settings; the basic look stays the default. It may change only the "you are here" colours: header, active tab and date sticker. Cards, buttons, status colours and habit stickers never change. Tết is the first: lacquer red #96262C (dark #6E1A20) field, gold #FFCB4D month strip. This red is a field, not a message, so the One Red Rule still holds for everything else on the screen. Sen (lotus) is the second and fits all year: pond teal #24625D (dark #184642) field, lotus pink #F4B3C8 month strip. The teal never means "done"; done stays green with a tick.

**The Colour Plus Shape Rule.** No state is carried by colour alone: done stickers carry an ink tick, empty slots are dashed, skipped shows a skip icon, overdue shows a clock or alert icon and the word.

## Typography

**Display Font:** Baloo 2 ExtraBold (SIL OFL 1.1), rounded and chunky, the voice of the date page and the sticker count.
**Body and Label Font:** Be Vietnam Pro, a clean grotesque drawn for Vietnamese; it keeps work todos sober next to the stickers.

Both fonts ship a Vietnamese subset, and line heights leave room for stacked marks (ể, ỗ). All sizes are sp and scale with the system font size; layouts wrap rather than clip.

### Hierarchy
- **Display/Day** (Baloo 2 800, 44/48sp, -1%): large dates. The date sticker's own numeral is 60/60sp inside the component.
- **Display/Stat** (Baloo 2 800, 34/38sp, -1%): big numbers in Report and habit detail (streaks, percentages).
- **Heading/Screen** (Baloo 2 800, 30/36sp, -0.5%): screen titles and the Today headline ("2 stickers so far").
- **Heading/Section** (Be Vietnam Pro 700, 18/26sp): section headers ("Habits", "Todos", "Overdue").
- **Body/Large** (Be Vietnam Pro 500, 16/24sp): row titles; with strikethrough for completed todos.
- **Body/Default** (Be Vietnam Pro 400, 16/24sp): body and field values.
- **Body/Small** (Be Vietnam Pro 400, 14/20sp): supporting text.
- **Label/Large** (Be Vietnam Pro 600, 16/24sp): buttons.
- **Label/Default** (Be Vietnam Pro 600, 14/20sp): chips, field labels, tags.
- **Label/Small** (Be Vietnam Pro 500, 12/16sp): captions, legends, deadline and priority tags. The minimum size.

### Named Rules
**The Baloo Is for Numbers and Names Rule.** Baloo 2 sets dates, screen titles and big numbers only; every row, label, button and paragraph is Be Vietnam Pro.

## Layout

Phone-first, one column on cool paper with a 16dp screen margin (reference frame 412 × 917dp). Cards are separated by 8dp, sections by 24dp; the spacing scale is 4, 8, 12, 16, 20, 24, 32, 40, 48dp.

Today opens with the blue header (about the top quarter of the screen, bottom corners 30dp): the date sticker tilted -4° on the left, the Baloo headline and one status line on the right, then a strip of seven week frames. Below on paper: a sideways-scrolling row of habit sticker tiles, then todo cards. The overdue count lives in the Todos section header ("1 overdue · 4 left"), not a banner.

Top bar 64dp; bottom bar 80dp with five tabs. Touch targets are at least 48 × 48dp. Lists end with 88dp bottom padding so nothing stays under the add button.

Window classes: Compact < 600dp (bottom bar, one column); Medium 600–839dp (96dp navigation rail, one column max 640dp); Expanded 840–1199dp (rail, list + detail pane); Large ≥ 1200dp (256dp sidebar, Habits and Todos side by side, 440dp detail pane). Medium and up are a proposal; no such client exists yet.

## Elevation & Depth

Light mode is mostly flat: white cards sit on cool paper with no shadow, and depth comes from tone. Three effect styles exist for things that genuinely float (Elevation/Raised, Elevation/Sheet, Elevation/Dialog). Stickers carry their own small soft drop shadow, which is what makes them read as stuck-on objects. In dark mode elevation is carried by surface tone (#1A1C2E cards, #22243A elevated) rather than shadow.

**Shadow Vocabulary**
- **Sticker shadow** (offset 0, 2–5dp; blur 3–10dp; ink-navy at 20–28%): stickers, the date sticker and done week marks. Soft, never a hard offset.
- **Elevation/Raised, /Sheet, /Dialog**: add button, bottom sheets, dialogs.

### Named Rules
**The Only Stickers Lift Rule.** Cards, rows and chips stay flat; a shadow on a list item means it is a sticker.

## Shapes

Round and friendly: controls 14dp (buttons, fields, chips, add button), cards and rows 20dp, sheets and dialogs 28dp, the Today header's bottom corners 30dp. Todo checkboxes are square with a 7dp corner. Stickers: habit sticker 16dp, calendar day cell 10dp, week mark 7dp, small sticker on the sticker page 5dp.

Stickers have a white die-cut edge (#FFFFFF; #EEF0FA in dark) around the colour fill. An empty sticker slot is the same shape drawn with a dashed Slot Grey outline (or dashed Schedule Blue when it is due today).

### Named Rules
**The Only Stickers Tilt Rule.** The date sticker sits at -4° and a landed habit sticker at about -6°; nothing else on screen rotates.

## Components

### Buttons
Solid, calm, rounded. Primary is ink #16161D with white Label/Large text, 14dp corners, 48dp tall; Secondary is white with an ink outline (the "Undo today's check-in" bar); Text has no container; Danger is Overdue Red with white text and appears only in delete dialogs. States: Default, Hover (pointer only), Pressed, Focus (2dp ink ring, blue-300 #9DB4FF in dark), Disabled, Loading.

### Add button
Ink square-ish block (14dp corners) with a lime #C8F03C plus; dark mode inverts to lime fill with an ink plus. Icon-only with the description "Add todo" on Today; extended "+ Todo" / "+ Habit" elsewhere, collapsing on scroll. One per screen, bottom right.

### Chips and tags
Filter chips (All, Today, Overdue, Done) are white with a Control Outline border and Label/Default text; selected is ink with white text and a tick. Priority tag High is an amber container pill with a flag icon; Medium and Low are a plain flag or word in secondary text. Deadline tags are icon plus text in the status colour (Scheduled blue clock, Overdue red alert, Done green tick).

### Todo row and checkbox
A flat white card (20dp corners, no divider, no outer section box) with a square checkbox on the left and title plus tags. Checkbox states: Open (Control Outline), Overdue (red outline), Done (green fill, white tick, title struck through, "Done 09:12"), Pressed, Focus, Disabled.

### Habit sticker (signature)
The reward object. Done: habit colour fill, white die-cut edge, ink tick or name, soft shadow, tilted. Due: dashed slot, "Tap to stick". Partial: white tile with a Schedule Blue outline and count ("5 of 8", "5/8"). Skipped: grey with a skip icon. Not today: sunken fill. Today's tiles scroll sideways; on Habits each card ends in a round-cornered stamp slot.

### Date sticker (signature)
A torn lịch bloc page: red month strip ("DEC 2026"), binding holes, a 60sp Baloo blue numeral, the weekday below, on light paper in both modes, rotated -4°.

### App icon
The date sticker on Electric Field Blue: a light page tilted -4° with the red month strip and two binding holes, and a lime habit sticker (-6°) with an ink tick on it. No letters or numbers, so it reads at 48dp. Android 13 themed icons use the same page and tick in one colour. Files: `mipmap-anydpi/ic_launcher.xml` and `drawable/ic_launcher_*.xml`; Figma "app-icon" on page 03 Components. Launchers show the app as **HabitTodo**.

### Week frame and week mark
Seven frames in the header: past days hold the last sticker earned that day and a count ("3/4"); today has a white body with a dashed edge; future frames are empty tinted blue. Week marks on Habits cards are small 7dp stickers per weekday: done in the habit colour with a tick, missed a grey ×, today dashed blue, off a dash.

### Day cell and progress cell
Calendar cells (10dp) in the habit detail month view: done in the habit colour with a tick, skipped sunken with a skip icon, missed white with a grey ×, scheduled dashed, off blank. Each cell has a spoken label ("16 December, 4 of 4 done").

### Sticker page day and milestone sticker
On the sticker page (S12) a day holds its date and up to four small stickers (17dp, habit colour, ink icon, white edge, slight tilt); with more, the last place says "+2". A day with nothing done is a grey ×, today is dashed blue, the picked day has a 2dp Schedule Blue outline. Milestone stickers (S07) show 7, 30 and 100 in Baloo 2: earned ones are stickers in the habit colour, the others empty dashed slots with the days to go.

### Navigation
Bottom bar with five tabs (Today, Habits, Todos, Report, Settings), Lucide 24dp icons with labels; the active tab sits in an Electric Field Blue pill with a white icon. Detail screens use Back, forms use Close.

### Inputs and the rest
Text and picker fields (Empty, Focus, Filled, Error, Disabled) with Control Outline borders and errors inline in red with an icon. Switch, Segment, Weekday toggle, Settings row, Dialog (Confirm, Danger, Info), Banner (Overdue, Warning, Info; container fill with icon), Snackbar (inverse ink, 4s or 10s with TalkBack, with Undo), Section header and Empty state.

## Do's and Don'ts

### Do:
- **Do** keep Electric Field Blue (#2D5BFF / #2346E0) for the Today header and the active navigation marker only.
- **Do** put ink #16161D text and ticks on every sticker colour, in both modes.
- **Do** pair every status colour with an icon, word or shape (tick, dashed outline, skip icon, ×, clock).
- **Do** keep todos as square checkboxes (7dp corner) on flat white 20dp cards, and habits as stickers.
- **Do** set dates, screen titles and big numbers in Baloo 2 ExtraBold and everything else in Be Vietnam Pro, checked with Vietnamese text.
- **Do** reserve motion for the sticker landing (200ms: scale 1.15 to 1, rotate to -6°, shadow grows) and make it appear in place when animations are removed. The one other effect is the AI planner's wait: blank slots turn into draft cards one by one, in Motion/Move steps with growing pauses, and all at once when animations are removed.
- **Do** keep text at 4.5:1 and outlines and focus rings at 3:1 in light and dark.

### Don't:
- **Don't** use red anywhere except overdue, errors, destructive actions and the date sticker's month strip; missed days are grey.
- **Don't** tilt, shadow or colour anything that is not a sticker; cards, rows, chips and buttons stay flat and straight.
- **Don't** use Electric Field Blue to mean "scheduled"; that is Schedule Blue #2346E0.
- **Don't** add a mascot, character illustrations or decorative animation; the play is colour, the die-cut edge and the tilt. A style (Tết, Sen) may add its own stickers, such as a blossom branch, bánh chưng or a lotus: one on the Today header, the rest only on "All done". It may also add one slow background effect on Today, such as falling petals, always behind text and cards and gone when animations are removed.
- **Don't** return to a white list with a single accent or a grey planner page.
- **Don't** set text below Label/Small (12sp) or let layouts clip at large font scale.
