# Reading Tracker (v0.1: core reading loop)

## Architecture
Compose UI -> MainViewModel -> ReadingDao -> Room, wired with Hilt. No separate domain/repository layer yet.

## Schema
- Book(id, title, author, totalPages, currentPage)
- Session(id, bookId FK, startedAt, startPage, endedAt, endPage, pausedAt, pausedMs)
Active time and pages read are derived, not stored.

## Get the APK (PowerShell, in this folder; needs Git and a new empty GitHub repo)
    git init -b main
    git add .
    git commit -m "Reading tracker v0.1"
    git remote add origin https://github.com/YOUR_NAME/reading-tracker.git
    git push -u origin main
On GitHub: Actions > Build APK > latest run > download the artifact and unzip it.

## Install
Copy app-debug.apk to the phone, open it, and allow installs from that app.
Debug builds from different CI runs can have different signing keys. If an update is refused,
uninstalling is required, which DELETES your data. Set up a fixed signing key before real use.

## Local build
Open in Android Studio (JDK 17, Gradle 8.9). APK: app/build/outputs/apk/debug/

## Not built yet
Library editing, session history/edit/manual entry, statistics, charts, calendar, goals, streaks,
achievements, insights, notification, reminders, notes, backup, export, navigation, covers.

## Limitations
- Sessions crossing midnight count on the day they end.
- Changing the phone clock during a session skews its duration.
- Play release still needs signing, icon, privacy policy and a check of the current target SDK rule.
