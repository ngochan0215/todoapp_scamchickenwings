# CLAUDE.md

Todo + habit tracker. `android/` is phase 1 (local-first, no server). `backend/` is phase 2 (sync, accounts) and is only a skeleton for now.

Design doc (DB schema + architecture, Vietnamese): https://docs.google.com/document/d/1iRgiNEcJtpfM0IxcTRX_Ihyk5BkHD7-5LY3fGRr58uQ/edit (tab "Kiến trúc" for architecture). Read it before adding tables or packages.

Progress: `docs/PLAN.md`. Check it before starting a feature, and tick items in the same change that finishes them.

## Build

Both projects need JDK 17. On this machine: `export JAVA_HOME="/c/Program Files/Java/jdk-17"`.

```bash
# android/
./gradlew :app:assembleDebug :app:testDebugUnitTest

# backend/
docker compose up -d   # Postgres 17
./gradlew build        # or bootRun
```

Run the relevant build after every change; don't report work as done without it passing.

## Android rules

- Single module, package `com.scamchickenwings.todoapp`. Packages: `core`, `data` (`local`, `prefs`, `repository`, `export`), `domain` (`model`, `stats`), `reminder`, `di`, `ui/<feature>`.
- Data flow: Screen → ViewModel → Repository → Room / DataStore / ReminderScheduler. ViewModels never touch DAOs.
- Business rules live in Repositories (cancel alarm before delete, write `habit_schedules` in the same transaction, validate `log_date`).
- `domain/stats` (ScheduleResolver, StreakCalculator, WeeklyStats) is pure Kotlin with no Android imports, unit-tested in `app/src/test`.
- Room schema changes: bump the DB version and add a Migration; exported schemas go in `app/schemas/` and are committed.
- Room has no CHECK support, so the doc's CHECK constraints are BEFORE INSERT/UPDATE triggers in `data/local/CheckConstraints.kt`. A migration that recreates a table must re-run `CheckConstraints.statementsFor(table)`; a new CHECK goes in its `rules` map.
- No use-case layer until an action needs several Repositories.

## UI rules

- MUST read the design proposal before any UI work (a screen, component, theme, icon or UI string),
  so every screen looks and behaves the same:
  - `DESIGN.md`: tokens and the named rules (what may tilt, where red and blue may appear).
  - `PRODUCT.md`: users, principles and accessibility targets.
  - `docs/design/`: `README.md` (screen inventory, notes for developers) and `design-system.md`
    (§9 maps the tokens to Material 3).
  - The screen's frames and states in Figma, the source of truth for layout:
    https://www.figma.com/design/usbuKYOIalGInGnye3AzYh
- MUST take colours, type, spacing and shapes from the theme (`ui/theme`), never as values typed into
  a screen. A missing token is added to the theme first, matching `DESIGN.md`.
- MUST reuse the shared components in `ui/components` (`HabitSticker`, `TodoCheckbox`, ...) instead of
  restyling a copy inside a screen.
- MUST build every state the design shows for that screen (empty, error, loading, dark), and put UI
  text in `strings.xml`.
- When the design is missing something or conflicts with the plan or the code, MUST NOT invent a new
  style: follow the closest existing pattern, and name the gap in the report.

## Versions — don't upgrade blindly

- Only Android SDK 36 is installed. Compose BOM 2026.06.01, core-ktx 1.18.0, lifecycle 2.10.0, navigation 2.9.8 and androidx.hilt 1.3.0 are the newest that compile against SDK 36. Newer ones need compileSdk 37+; install that platform first, then raise them in `gradle/libs.versions.toml`.
- `app/build.gradle.kts` forces `kotlin-metadata-jvm` to the Kotlin version because Hilt 2.61 can't read Kotlin 2.5 metadata. Remove it once a Hilt release supports Kotlin 2.5.

## Backend rules

- Spring Boot 4.2 + Kotlin, package-by-feature under `com.scamchickenwings.todoapp.server`.
- Schema changes only through Flyway migrations in `src/main/resources/db/migration`; `ddl-auto` stays `validate`.
- DB credentials come from `DB_URL` / `DB_USER` / `DB_PASSWORD`; never commit real ones.

## Conventions

- Code comments are in English; keep that style.
- `local.properties`, `build/`, `.gradle/`, `.idea/`, `.kotlin/` are machine-specific and git-ignored.

MUST = always. SHOULD = unless you state why not. MAY = optional.

## Commits

- MUST NOT commit on your own. When the work is finished and checked, leave it uncommitted, report it
  and wait until the user allows the commit. Permission covers that work only, not later changes.
- MUST end the report of finished work that changed tracked files with a suggested commit message,
  in a code block, ready to copy. It follows the message rule below.

Once the user allows a commit:

- MUST make one commit per user request, even when it touches the backend, the app, tests and docs.
  A follow-up request gets its own commit.
- MUST write the message as one short line with a conventional prefix, roughly under 60 characters,
  with no body and no ";". Example: `fix: clipped language label in profile`.
- MUST NOT push, amend or force-push unless the user confirms it at that moment. Pushing a `v*` tag
  also builds the release images.
- Other agents may be working here. MUST commit by path (`git commit -m "..." -- <files>`), never
  `git add -A` or a bare `git commit`, then check `git show --stat HEAD`. Leave others' changes alone.
- MUST NOT add AI attribution to commits or pull requests: no `Co-Authored-By: Claude`, no
  "Generated with Claude Code".

## Before calling a code change finished

- MUST follow the `check-before-commit` skill. It includes the full backend suite, however small
  the change, and the app's typecheck, lint and tests.
- MUST try every app change on the emulator after the build passes: install it, go through what
  changed (each state the change touches, light and dark), and look at the screenshots. Start the
  `Pixel_9` AVD if it is not running. Leave the user's own data as it was: undo test check-ins and
  delete test items. Skip this only when the emulator cannot run (for example, out of memory), and
  then stop and say so in the report.
- MUST report the real pass and fail counts, and name any check you skipped.