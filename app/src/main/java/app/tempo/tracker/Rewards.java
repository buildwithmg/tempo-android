package app.tempo.tracker;

import android.graphics.*;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

final class Rewards {
  private static final String[] START = {
    "Make room for a small win.",
    "Begin with the easiest version.",
    "Let a familiar routine be your cue.",
    "A short practice counts.",
    "Keep the first step within reach.",
    "Try starting in the same place.",
    "Give this moment your attention.",
    "Make the next repeat easy.",
    "Return at your own pace.",
    "Set out what you need.",
    "Choose one action you can finish.",
    "Look for a cue you already notice.",
    "Give yourself a clear starting point.",
    "Pair practice with something you enjoy.",
    "Show up even for a minute.",
    "Notice the effort you put in.",
    "Leave a reminder where you start.",
    "Make a little time for yourself.",
    "A fresh start is available today."
  };
  private static final String[] END = {
    "Put your tools where you will see them.",
    "Pick your next cue before you finish.",
    "Notice how you feel afterward.",
    "Try one steady repetition.",
    "Take a breath when you finish.",
    "Mark the moment you kept your promise.",
    "Give tomorrow a simpler starting point.",
    "Say your reason for doing this aloud.",
    "Choose a time that fits your day.",
    "Let the smallest step be enough.",
    "Enjoy the part you like best.",
    "Write down what made it easier.",
    "Take a moment to celebrate.",
    "Think of one person who supports you.",
    "Leave your space ready for next time.",
    "Try the two-minute version on busy days.",
    "Name one thing that went well.",
    "Connect this practice to the person you want to be.",
    "Let yesterday inform your next step.",
    "Close the loop with a little reward.",
    "Decide where you will start tomorrow.",
    "Thank yourself for making the time.",
    "Carry this feeling into your next routine."
  };

  static int dayIndex(String day) {
    Calendar c = TempoData.date(day);
    return (int)
        Math.floorDiv(
            c.getTimeInMillis() + c.getTimeZone().getOffset(c.getTimeInMillis()), 86400000L);
  }

  static String daily(String day) {
    int n = dayIndex(day);
    return START[Math.floorMod(n, START.length)] + " " + END[Math.floorMod(n, END.length)];
  }

  static void show(MainActivity a, String title, String message, boolean milestone) {
    if (a.reward != null && a.reward.getParent() instanceof ViewGroup)
      ((ViewGroup) a.reward.getParent()).removeView(a.reward);
    LinearLayout box = new LinearLayout(a);
    a.reward = box;
    box.setGravity(Gravity.CENTER_VERTICAL);
    a.pad(box, 12, 8);
    box.setBackground(a.surface(0xfffdfdf1, 26));
    box.setElevation(a.dp(8));
    boolean motion =
        a.data.state.optBoolean("motion", true)
            && Settings.Global.getFloat(a.getContentResolver(), "animator_duration_scale", 1) > 0;
    Mascot buddy = new Mascot(a, milestone ? Mascot.Mood.CHEER : Mascot.Mood.HAPPY, motion);
    box.addView(buddy, a.dp(64), a.dp(70));
    if (motion) buddy.postDelayed(buddy::react, 200);
    LinearLayout copy = a.column();
    a.flex(box, copy);
    copy.setPadding(a.dp(10), 0, 0, 0);
    copy.addView(a.scribble(milestone ? "Good job!" : title, 18, NativeScreen.TEXT));
    a.label(copy, milestone ? title + "\n" + message : message, 14, NativeScreen.MUTED);
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    lp.setMargins(a.dp(18), 0, a.dp(18), a.dp(92));
    a.stage.addView(box, lp);
    box.announceForAccessibility(title + ". " + message);
    if (motion) {
      box.setTranslationY(a.dp(18));
      box.setAlpha(.15f);
      box.animate().alpha(1).translationY(0).setDuration(230).start();
    }
    // The screen may have just been rebuilt and not measured yet, so wait for its size.
    if (motion) a.stage.post(() -> Confetti.burst(a.stage, milestone));
    box.postDelayed(
        () -> {
          if (box.getParent() instanceof ViewGroup) ((ViewGroup) box.getParent()).removeView(box);
        },
        3300);
  }
}
