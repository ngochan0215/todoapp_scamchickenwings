# CLAUDE.md

Todo + habit tracker. `android/` is phase 1 (local-first, no server). `backend/` is phase 2 (sync, accounts) and is only a skeleton for now.

Design doc (DB schema + architecture, Vietnamese): https://docs.google.com/document/d/1iRgiNEcJtpfM0IxcTRX_Ihyk5BkHD7-5LY3fGRr58uQ/edit (tab "Kiến trúc" for architecture). Read it before adding tables or packages.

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
- No use-case layer until an action needs several Repositories.

## Versions — don't upgrade blindly

- Only Android SDK 36 is installed. Compose BOM 2026.06.01, core-ktx 1.18.0, lifecycle 2.10.0, navigation 2.9.8 and androidx.hilt 1.3.0 are the newest that compile against SDK 36. Newer ones need compileSdk 37+; install that platform first, then raise them in `gradle/libs.versions.toml`.
- `app/build.gradle.kts` forces `kotlin-metadata-jvm` to the Kotlin version because Hilt 2.61 can't read Kotlin 2.5 metadata. Remove it once a Hilt release supports Kotlin 2.5.

## Backend rules

- Spring Boot 4.2 + Kotlin, package-by-feature under `com.scamchickenwings.todoapp.server`.
- Schema changes only through Flyway migrations in `src/main/resources/db/migration`; `ddl-auto` stays `validate`.
- DB credentials come from `DB_URL` / `DB_USER` / `DB_PASSWORD`; never commit real ones.

## Conventions

- Code comments are in Vietnamese; keep that style.
- `local.properties`, `build/`, `.gradle/`, `.idea/`, `.kotlin/` are machine-specific and git-ignored.
