package app.tempo.tracker;

import java.util.Calendar;
import java.util.SortedSet;

final class ReminderClock {
    static Calendar next(Calendar now, SortedSet<Integer> times) {
        Calendar day = (Calendar) now.clone();
        for (;;) {
            for (int minute : times) {
                Calendar at = (Calendar) day.clone();
                at.set(Calendar.HOUR_OF_DAY, minute / 60);
                at.set(Calendar.MINUTE, minute % 60);
                at.set(Calendar.SECOND, 0);
                at.set(Calendar.MILLISECOND, 0);
                // Skip a local time that disappears when the clocks move forward.
                if (at.after(now) && at.get(Calendar.HOUR_OF_DAY) == minute / 60) return at;
            }
            day.add(Calendar.DATE, 1);
        }
    }
}
