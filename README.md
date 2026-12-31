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
Debug builds are signed with app/debug.keystore, so later builds update in place.
If v0.1 is already installed, uninstall it once (this deletes its data). Keep the repo private.

## Local build
Open in Android Studio (JDK 17, Gradle 8.9). APK: app/build/outputs/apk/debug/

## v0.2
Stats (today/week/month/year), 7-day chart, month calendar, daily minute goal, streaks (any finished
session counts), achievements, session edit/delete/manual entry, CSV export of sessions.

## Not built yet
Library edit/delete/status/covers, custom ranges, comparisons, yearly breakdowns, other goal types and
goal history, insights, reminders, active-session notification, notes, backup/restore, PDF export,
database and UI tests.

## Limitations
- Sessions crossing midnight count on the day they end.
- Changing the phone clock during a session skews its duration.

## Signed release for Play
In Android Studio: Build > Generate Signed App Bundle, create a new upload key, keep it and its
passwords out of Git. Before publishing, add an icon and privacy policy, complete Data safety,
enable R8 and check Play's current target SDK requirement.

## v0.3
Reader profiles (no passwords), book suggestions and covers from Open Library, fresh/already-started
choice, interactive statistics and history. Database version 2 migrates v1 data to a reader named "Me"
(the migration has no automated test). Book searches are sent to openlibrary.org; everything else stays
on the phone, and the Play privacy declarations must say so.
