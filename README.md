# Daymark

A dark, frosted-glass Android calendar with a three-day timeline and one-way Google Calendar import.

## Initial direction

- Kotlin + Jetpack Compose + Material 3
- Local-first event storage (Room planned)
- Google Calendar import only; Daymark edits will remain local
- Three-day timeline: today and the next two days
- Live current-time indicator in today's column
- Future Android home-screen widgets

## Project status

The first commit establishes the Android application shell and an interactive three-day timeline prototype. Events are currently sample data; persistence and Google Calendar import are subsequent milestones.

## Build

Open the project in a recent Android Studio version with Android SDK installed, allow Gradle sync, then run the `app` configuration on an Android device or emulator.
