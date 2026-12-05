# Tempo for Android

Tempo is a native, offline Android tracker for habits, fitness, reading, hydration and focus. The home screen greets you with a week strip, a cheerful mascot with a daily nudge and a checklist of today’s activities. A floating dock holds New habit, the Habit library, Calendar, Insights and Settings, and every tab, day and card animates in. The app supports Android 7.0 and later.

## Habits

Create a habit with an identity, an existing routine as its cue, a two-minute starting step, and a reward. Open **Habit details** to see the current streak, best streak and number of practice days. A practice day counts once when the daily goal is reached. A missed day breaks the streak and preserves earned practice days. At 66 practice days, the average time a new habit takes to become automatic, you can graduate the habit to retire its daily goal and direct reminders. Change that number with **Edit** on the Graduated page (Settings → Graduated habits). Its history stays in Calendar and Insights, and a graduated habit can be tracked again.

Hold any card on Today for options: start it, set or change its reminder, edit it, adjust its timer, see its progress or delete it. Swipe a card left to reveal **Delete**, or swipe all the way to delete it at once. An **Undo** bar appears for a few seconds, and logged history is always kept.

## Your buddy

Opening Tempo shows a short welcome instead of the app icon: the buddy waves, greets you for the time of day and shares an encouraging line, then fades into Today. Tap to skip.

A flat green buddy lives on Today. It waves when nothing is done yet, hops as you make progress, cheers with confetti when every goal is complete, sparkles when a program reaches a new stage and gets sleepy on quiet days. Tap it for a new pep talk built from your streaks, your next habit and its two-minute starting step. It also pops up to celebrate each logged activity.

On the timer screen the dial sits at the top and the buddy lives in a small garden under it: a tent it sleeps or rests in, dumbbells it lifts, grass, and a flower that blooms for each slice of the timer. It is made of three pieces that spring apart when it jumps, with the face on the top piece, and it looks at the dial's progress dot. The dial has tick marks, a glowing head, stars at 25, 50 and 75 % (with a tap of haptics) and digits that pop each second.

## Sound

Around the app, Tempo plays soft nature sounds (birds, a very faint wind that fades at the loop point, distant crickets, made with `tools/generate_ambient.py`) that you can turn off with **Nature sounds**. While a timer runs it switches to one of two bundled tracks: **Challenges** (upbeat, default) or **Sunrise Over the Valley** (calm). Pick one under **Music** in Settings. The music plays only while a timer is running (it pauses when the timer is paused or finished) and loops, and sound effects for taps, sheets, the buddy's jumps and giggles, logged activities, perfect days, unlocks and the last three seconds of each timer set are synthesized on the device. The music pauses when Tempo leaves the screen and does not start while another app is playing audio. During timers the buddy talks: it says its encouragement out loud and the music dips while it speaks. Tap the buddy to hear the line again, or tap it on Today for a spoken pep talk. The voice is a set of human recordings bundled with the app (script in `tools/voice-script.md`), so nothing is synthesized on the phone and it works offline. Most lines have several takes and the buddy shuffles between them so it sounds fresh every time. When every goal of the day is done, a 15-second victory-dance song plays. Turn off **Sound effects**, **Background music** or **Buddy voice** in Settings.

## Habit library

The **Habit library** tab holds 18 research-backed, 90-day programs across fitness, mindfulness, sleep, health, learning, focus and connection, from home strength and the 7-minute workout to mindfulness, sleep reset, reading, active-recall study, deep work and daily scripture. Each program page explains why it works and cites its source.

A program runs as one daily routine on Today. It has four stages that get a little harder. Once a stage is complete on enough days, the buddy celebrates and the next stage unlocks automatically the following morning. Program steps stay inside their routine card, and the card shows the day out of 90. Your own routines live under **My routines**.

## Timers and time tracking

Every timer starts with a short get-ready countdown, 10 seconds for exercises and 5 seconds for everything else, while the buddy counts you in. Tap the dial or **Start now** to skip it. Countdown timers fill the screen with a ring that closes as time runs out, while the background shifts from mint to coral. The remaining time shows in hours with one decimal, then minutes, then seconds. Choose **Track time (count up)** for activities such as cooking or reading, where you want to measure the time without the pressure of a countdown. Pause, resume, or stop and save from the app or from the notification. Insights shows a **Time spent** breakdown for each day, week or month.

While a timer runs, an ongoing notification shows a live clock in the status bar and on the lock screen. On Android 16 and One UI 8 and newer, Tempo asks the system to promote it to a Live Update, which can appear as a status-bar chip and in Samsung's Now Bar.

## Activities and reminders

Tap an activity to start it with its saved timer settings. Hold it to edit the goal, sets, duration and rest. Timed exercises record elapsed seconds. Rep-based sets prompt for counts and support overtime. The full-screen timer keeps the screen awake, supports configurable work/rest intervals and optional gyroscope pickup. Plans combine activities in order. Insights compares daily, weekly and monthly totals and best entries. Water notifications can log one glass or snooze for ten minutes. Android battery management can delay notifications.

## Upgrading

Install through Obtainium using the GitHub repository URL or install the APK from Releases. Updating in place preserves the application ID and signing certificate. Keep Tempo installed during the update. On upgrades from the HTML-based app, a one-time, noninteractive importer reads the former localStorage and transfers activities, logs, plans, timer state and preferences to native SQLite. Reminders retain their Android storage. All interactive screens use Android Views.

## Build

Set ANDROID_HOME to a local SDK with platform 34 and Build Tools 34.0.0. With JDK 17 run `./gradlew assembleDebug`. The APK is under app/build/outputs/apk/debug. Distributed builds use the project's existing sideload signing identity.

Confetti falls whenever you complete or log something (a bigger burst for milestones and perfect days). A 🔥 appears beside each habit that is on a streak of two or more days, on the calendar days that sit in a run of activity, and in a streak banner above the calendar.

The buddy's speech bubbles are lettered in Comic Neue Bold (SIL Open Font License, bundled in `assets/fonts`) in sentence case, inside a comic-book balloon with a bold outline and a hard shadow.

The buddy is a stack of soft green blobs animated with Lottie (`assets/mascot`, one animation per mood: calm, happy, cheering, proud, sleepy and talking). The animations are generated from a single source character by `tools/make_mascot.py`, which recolours it to the app's green and gives it a new face, bounce and sparkles for each mood.
