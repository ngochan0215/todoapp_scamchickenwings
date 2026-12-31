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

## AI planner

The planner needs the backend. By default the backend gives sample plans (mock), so no key is needed. For real
plans from [Groq](https://console.groq.com/keys), set the key on the server only:

```sh
AI_PROVIDER=groq GROQ_API_KEY=... ./gradlew bootRun
```

A debug build on the emulator finds a backend on the same computer by itself. For a phone or a release build,
give the address when building: `./gradlew :app:assembleDebug -PplannerUrl=http://<computer's address>:8080`.
A release build needs `https`, and hides the planner when it has no address.
