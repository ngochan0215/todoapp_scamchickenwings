# Visual direction

**Current direction (v2, Dec 2026): "Calendar sticker book".** It replaces v1 "The Day Page", which
the team found too serious and strict. Screens, flows, box vs stamp and colour = meaning were kept;
palette, type, shape and layout were replaced. Figma: https://www.figma.com/design/usbuKYOIalGInGnye3AzYh

## v2. Calendar sticker book (chosen)

- **Idea**: your day as a sticker book. Today's date is a page torn from a *lịch bloc* (the Vietnamese
  tear-off wall calendar) and stuck on a bright blue field. Every habit you keep earns a die-cut
  sticker in that habit's colour, and the week fills up like a strip of sticker frames.
- **Why it fits**: the tear-off calendar is in most Vietnamese homes; stickers are how students and
  young people decorate notebooks, phone cases and laptops. It is playful through colour, shape and
  a little tilt, not through a mascot, so work todos still feel at home.
- **Refuses**: the white list with one accent colour that most todo apps ship, and v1's grey planner
  page.
- **First screen (Today)**: blue header with the date sticker tilted −4° on the left, a Baloo 2 headline
  ("2 stickers so far") and a one-line status; under it a 7-frame week strip (each past day holds the
  last sticker earned and a count like "3/4"; today has a dashed blue edge). Below on cool paper: a
  sideways row of habit sticker tiles, then todo cards with square boxes on the left. Icon-only ink
  add button with a lime plus.
- **Palette**: brand blue #2D5BFF field, calendar red #E0303F (month strip only), sticker colours
  pink #FF5C93, orange #FF8A3D, lime #C8F03C, teal #2EC4B6, sky #4DA8FF, violet #7B6CFF,
  orchid #C86BFA, pebble #8A93A8; ink #16161D; paper #F4F5FB. Dark mode keeps the field
  electric (#2346E0) and the date sticker on light paper. Status colours keep their meaning: blue
  scheduled, green done, red overdue/destructive, amber priority/streak.
- **Type**: Baloo 2 ExtraBold for dates, titles and big numbers; Be Vietnam Pro for everything else.
  Both include Vietnamese (checked in Google Fonts subsets). Lilita One, used in the first sketch, was
  dropped because it has no Vietnamese subset.
- **Shape**: rounder (controls 14, cards 20, sheets 28). Stickers have a white die-cut edge and a soft
  drop shadow. Only stickers tilt; nothing else does.
- **Risks and how they are handled**: childish → stickers only for habits, everything else stays flat
  and calm, no mascot; hard to read → every sticker carries ink text or an ink tick (≥ 4.5:1 on every
  sticker colour); too much motion → one moment only, the sticker landing.

### How it was chosen

Impeccable's direction round (seed `seed:3352ea39c222afca`, Operate mode) dealt "Tear-off calendar"
and Impeccable's pick "Sticker booth"; six catalogue challengers (type specimen, streaming wall,
Metro tiles, coded sleeve, grid poster, boarding pass) were declined as unfit for a quick daily glance.
The user asked to combine the two shown ideas; of two blends ("Sticker calendar", calendar-led, and
"Calendar sticker book", sticker-led) the user chose the sticker-led one.

## v1. Digital Stationery — "The Day Page" (superseded)

Today's page in a planner: large date block, ink, a red margin rule beside todos, one yellow
highlighter, Bricolage Grotesque + Be Vietnam Pro, round habit stamp rotated 5°. Rejected in Dec
2026 as too serious and strict. Two other v1 options were rejected earlier: B "Modern Productivity
Workspace" (generic Linear/Notion look) and C "Playful Digital Companion" (mascot, too childish and
costly). v1 research stays on Figma page 01 Moodboard.
