# Tempo for Android

Tempo is a native, offline Android tracker for habits, fitness, reading, hydration and focus. The home screen greets you with a week strip, a cheerful mascot with a daily nudge and a checklist of today’s activities. A floating dock holds New habit, Calendar, Insights and Settings. The app supports Android 7.0 and later.

## Habits

Create a habit with an identity, an existing routine as its cue, a two-minute starting step, and a reward. Open **Habit details** to see the current streak, best streak and number of practice days. A practice day counts once when the daily goal is reached. A missed day breaks the streak and preserves earned practice days. At 90 practice days, you can graduate the habit to retire its daily goal and direct reminders. Its history stays in Calendar and Insights. Settings lets you track a graduated habit again.

## Activities and reminders

Timed exercises record elapsed seconds. Rep-based sets prompt for counts and support overtime. The full-screen timer keeps the screen awake, supports configurable work/rest intervals and optional gyroscope pickup. Plans combine activities in order. Insights compares daily, weekly and monthly totals and best entries. Water notifications can log one glass or snooze for ten minutes. Android battery management can delay notifications.

## Upgrading

Install through Obtainium using the GitHub repository URL or install the APK from Releases. Updating in place preserves the application ID and signing certificate. Keep Tempo installed during the update. On upgrades from the HTML-based app, a one-time, noninteractive importer reads the former localStorage and transfers activities, logs, plans, timer state and preferences to native SQLite. Reminders retain their Android storage. All interactive screens use Android Views.

## Build

Set ANDROID_HOME to a local SDK with platform 34 and Build Tools 34.0.0. With JDK 17 run `./gradlew assembleDebug`. The APK is under app/build/outputs/apk/debug. Distributed builds use the project's existing sideload signing identity.

The twelve offline celebration animations are resized Animated Noto Emoji by Google, licensed under CC BY 4.0. Details are in app/src/main/assets/motion/CREDITS.txt.
