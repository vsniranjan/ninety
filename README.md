# Ninety

Ninety is an offline Android attendance tracker for college timetables with a **90% minimum per course**. Log attendance by period and see how many periods you can miss or need to attend to reach the minimum.

## Install on Android

Open the [latest GitHub release](https://github.com/vsniranjan/ninety/releases/latest), download the `Ninety-*.apk` file under **Assets**, and open it on your phone. Ninety requires Android 8.0 or later.

If you already use a development build, export your data from **Settings → Save backup** before switching. If Android reports a signing conflict, uninstall the development build only after confirming that you saved the backup. Install the release and choose **Restore backup** on the welcome screen.

## What you can do

- Set up a semester, courses, and a weekly timetable. The first timetable fills scheduled days from the semester start. Mark earlier classes individually or tap the double check next to the date to mark all remaining classes present. You can also use **Mark all present** in the calendar popup.
- Mark the whole day present, log individual periods, or expand a lab to mark its periods separately. Duty leave earns attendance credit when recorded.
- Catch up on unmarked days in the calendar, record holidays, copy a weekday's timetable to a special date, or add extra classes.
- Check each course's totals, set an optional reminder, undo a new mark from its confirmation, and export or restore a JSON backup.

## Finding your way around

Swipe between Today, Courses, Calendar, and Settings, or tap the bottom bar. Open **Calendar → Timetable** to assign a course to a period. Choose **Free** to clear it. To create a course, select **Edit timetable → Add a course** below the periods. The course is saved immediately. Save the timetable to apply period assignments. For older semesters, open **Settings → Semesters**, pick one, and tap **View records**.

## Screenshots

These screenshots show a synthetic semester from the app's automated UI tests.

<p>
  <img src="docs/screenshots/today.png" width="240" alt="Today screen with a weekday timetable and quick attendance controls" />
  <img src="docs/screenshots/courses.png" width="240" alt="Course attendance rings" />
  <img src="docs/screenshots/calendar.png" width="240" alt="Calendar with attendance rings and timetable shortcut" />
</p>
<p>
  <img src="docs/screenshots/setup.png" width="240" alt="Semester setup with backup restore" />
  <img src="docs/screenshots/timetable.png" width="240" alt="Weekly timetable editor with a list of course assignments by period" />
</p>

## Build and run

Ninety runs on Android 8.0 (API 26) and later. For a local build, install JDK 21 and the Android SDK packages `platforms;android-37.0` and `build-tools;36.0.0`. Install Android SDK Platform-Tools to use `adb`. Set `ANDROID_HOME` to your SDK directory or use `sdk.dir` in a local `local.properties` file. Open the project in Android Studio or use the checked-in Gradle wrapper (`gradlew.bat` on Windows).

```sh
./gradlew :app:assembleDebug
adb -e install -r app/build/outputs/apk/debug/app-debug.apk
```

Use an emulator for development builds. For a personal phone, install the signed APK from GitHub Releases. Android only accepts updates signed with the same key.

### Update your USB phone locally

With the original release keystore configured and one USB debugging device authorized, run `./phone` from the project root. It builds the release, signs and verifies a temporary APK, then installs it in place. This updates your real installation and uses its attendance data. Save a backup before testing database changes. The command leaves the version unchanged and publishes nothing.

### Publishing a release

Run `./gradlew :app:assembleRelease` to build the unsigned package. With the private release keystore configured locally, run `scripts/package_release.sh` to verify the signing identity and produce the APK and SHA-256 checksum. Publish those two files together. Use the same signed APK for phone installs and GitHub Releases.

## Verify changes

```sh
./gradlew :domain:test :app:testDebugUnitTest :app:lintDebug :app:lintRelease \
  :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest
```

GitHub Actions runs the same host checks and verifies the committed Room schemas. Test and lint reports are under each module's `build/reports/`. The app tests generate synthetic screenshots under `app/build/qa/v1/`. See [device testing](docs/device-testing.md) for instrumentation instructions.

The [attendance rules](docs/attendance.md) describe the timetable, eligibility, and calculation. The `:domain` module implements the calculation and schedule resolution. The `:app` module contains the Compose UI, Room storage, and AlarmManager reminders. When changing persistence, include the corresponding Room schema and migration coverage.

## Data and privacy

Ninety stores records on the device and uses no accounts or analytics. Internet access is used to check GitHub Releases for updates. After setup, Ninety checks on opening at most once every 24 hours. Disable automatic checks or check manually in Settings → App updates. GitHub receives standard request metadata such as your IP address. No attendance records are sent. App backup rules exclude attendance data from automatic backup and device transfer. The only export is the JSON backup you choose to save through Android's file picker. It contains your attendance records. Restore previews the file before replacing local data.

The app writes backup format 3. During migration from database schema 3 to 4, old duty leave marks become unrecorded, opening duty leave counts reset to zero, and previous undo history is cleared.

## Licensing

The app source has no open-source license. The bundled Nunito fonts use the [SIL Open Font License 1.1](app/src/main/res/raw/nunito_license.txt).
