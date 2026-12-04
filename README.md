# Tempo for Android

Tempo is an offline daily tracker for Android 7.0 and later. Its dashboard combines habits, workouts, reading and health logs. Create an activity with its own unit and daily goal, then use Insights to compare daily totals and review past entries.

## Timers

- Timed sets save elapsed whole seconds. Stopping a 60-second plank after 45 seconds records 45 seconds.
- Rep sets keep counting elapsed time past the target and prompt for reps. Saving the count advances to rest or completes the workout.
- Enable pickup detection in Settings on a phone with a gyroscope. Place the phone down before starting a set. After a short arming delay, lifting and tilting it finishes the set. For rep sets, rest starts on pickup while the count is entered.
- Focus sessions support adjustable work intervals, breaks and interval counts. The screen stays awake while the timer is open. Timer state is saved locally and reconciled against wall-clock time when the app returns. Cues and pickup detection are intended for foreground use.

## Build and install

Use JDK 17 and the Android SDK with Platform 34 and Build Tools 34.0.0. Set ANDROID_HOME to your SDK folder or open the project in Android Studio. Run `./gradlew assembleDebug`, then install `app/build/outputs/apk/debug/app-debug.apk` on your Android phone. With USB debugging enabled, `./gradlew installDebug` installs to a connected device.

The supplied APK is debug-signed for sideloading. Android requires the same signing key for in-place updates. Keep a stable release keystore for future production releases and keep it outside Git. Uninstalling or clearing app data removes local records. Tempo requires no account or network access.
