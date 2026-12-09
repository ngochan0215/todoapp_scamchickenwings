# TodoApp

Habit and todo tracker for Android. Design docs: "Thiết kế CSDL - mobile" (Google Doc, tab **Kiến trúc**).

| Folder | What | Open with | Phase |
|---|---|---|---|
| `android/` | Android app: Kotlin, Jetpack Compose, Room, Hilt | Android Studio | 1 (local only) |
| `backend/` | Sync server: Spring Boot 4 (Kotlin), PostgreSQL, Flyway | IntelliJ IDEA | 2 (accounts and sync) |

The two folders are independent Gradle projects. Phase 1 needs only `android/`.

## Requirements

- JDK 17
- Android SDK 36 (set `sdk.dir` in `android/local.properties`, or open the project in Android Studio)
- Docker, only for running the backend's PostgreSQL

## Build

```sh
# Android: debug APK and unit tests
cd android
./gradlew :app:assembleDebug :app:testDebugUnitTest

# Backend: start PostgreSQL, then build and run
cd backend
docker compose up -d
./gradlew bootRun
```

Backend database settings come from `DB_URL`, `DB_USER` and `DB_PASSWORD` (defaults match `compose.yaml`).
