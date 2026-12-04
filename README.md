# Tempo for Android

Tempo is a native, offline Android tracker for habits, fitness, reading, hydration and focus. The home screen greets you with a week strip, a cheerful mascot with a daily nudge and a checklist of today’s activities. A floating dock holds New habit, Calendar, Insights and Settings. The app supports Android 7.0 and later.

## Habits

Create a habit with an identity, an existing routine as its cue, a two-minute starting step, and a reward. Open **Habit details** to see the current streak, best streak and number of practice days. A practice day counts once when the daily goal is reached. A missed day breaks the streak and preserves earned practice days. At 66 practice days, the average time a new habit takes to become automatic, you can graduate the habit to retire its daily goal and direct reminders. Its history stays in Calendar and Insights. Settings lets you track a graduated habit again.

## Your buddy

A flat green buddy lives on Today. It waves when nothing is done yet, hops as you make progress, cheers with confetti when every goal is complete, sparkles when a workout unlocks and gets sleepy on quiet days. Tap it for a new pep talk built from your streaks, your next habit and its two-minute starting step. It also pops up to celebrate each logged activity.

## Sound

Tempo plays a light, looping background track while it is open and sound effects for taps, sheets, the buddy's jumps and giggles, logged activities, perfect days, unlocks and the last three seconds of each timer set. All audio is synthesized on the device the first time Tempo runs. The music pauses when Tempo leaves the screen and does not start while another app is playing audio. Turn off **Sound effects** or **Background music** in Settings.

## Routines and the workout library

Group exercises into a routine and show it on Today as one daily habit. Tapping it starts the first unfinished exercise and carries on through the rest. The workout library unlocks tougher routines at 7, 21, 45 and 66 practice days. Every card shows its progress toward 66 practice days, the point where a habit becomes automatic.

## Timers and time tracking

Countdown timers fill the screen with a ring that closes as time runs out, while the background shifts from mint to coral. The remaining time shows in hours with one decimal, then minutes, then seconds. Choose **Track time (count up)** for activities such as cooking or reading, where you want to measure the time without the pressure of a countdown. Pause, resume, or stop and save from the app or from the notification. Insights shows a **Time spent** breakdown for each day, week or month.

While a timer runs, an ongoing notification shows a live clock in the status bar and on the lock screen. On Android 16 and One UI 8 and newer, Tempo asks the system to promote it to a Live Update, which can appear as a status-bar chip and in Samsung's Now Bar.

## Activities and reminders

Tap an activity to start it with its saved timer settings. Hold it to edit the goal, sets, duration and rest. Timed exercises record elapsed seconds. Rep-based sets prompt for counts and support overtime. The full-screen timer keeps the screen awake, supports configurable work/rest intervals and optional gyroscope pickup. Plans combine activities in order. Insights compares daily, weekly and monthly totals and best entries. Water notifications can log one glass or snooze for ten minutes. Android battery management can delay notifications.

## Upgrading

Install through Obtainium using the GitHub repository URL or install the APK from Releases. Updating in place preserves the application ID and signing certificate. Keep Tempo installed during the update. On upgrades from the HTML-based app, a one-time, noninteractive importer reads the former localStorage and transfers activities, logs, plans, timer state and preferences to native SQLite. Reminders retain their Android storage. All interactive screens use Android Views.

## Build

Set ANDROID_HOME to a local SDK with platform 34 and Build Tools 34.0.0. With JDK 17 run `./gradlew assembleDebug`. The APK is under app/build/outputs/apk/debug. Distributed builds use the project's existing sideload signing identity.

