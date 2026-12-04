package app.tempo.tracker;

import android.graphics.*;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

final class Rewards {
  private static final String[] GIF = {
    "1f331", "2728", "1f49a", "1f44f", "1f31f", "1f64c", "1f4aa", "1f604", "1f525", "1f3af",
    "1f38a", "1f389"
  };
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

  static Sprite dailySprite(MainActivity a) {
    int day = dayIndex(TempoData.today());
    boolean motion =
        a.data.state.optBoolean("motion", true)
            && Settings.Global.getFloat(a.getContentResolver(), "animator_duration_scale", 1) > 0;
    return new Sprite(a, GIF[Math.floorMod(day, GIF.length)], motion);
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
    int seed = dayIndex(TempoData.today());
    boolean motion =
        a.data.state.optBoolean("motion", true)
            && Settings.Global.getFloat(a.getContentResolver(), "animator_duration_scale", 1) > 0;
    String file = GIF[milestone ? 11 : Math.floorMod(seed + a.rewardCount++, GIF.length)];
    box.addView(new Sprite(a, file, motion), a.dp(56), a.dp(56));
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
    box.postDelayed(
        () -> {
          if (box.getParent() instanceof ViewGroup) ((ViewGroup) box.getParent()).removeView(box);
        },
        3300);
  }

  static class Sprite extends View {
    Movie movie;
    long start = SystemClock.uptimeMillis();
    boolean animate;

    Sprite(MainActivity a, String file, boolean animate) {
      super(a);
      this.animate = animate;
      setLayerType(LAYER_TYPE_SOFTWARE, null);
      try (InputStream in = a.getAssets().open("motion/" + file + ".gif")) {
        movie = Movie.decodeStream(in);
      } catch (IOException ignored) {
      }
    }

    protected void onDraw(Canvas c) {
      if (movie == null) return;
      int duration = Math.max(1, movie.duration());
      movie.setTime(animate ? (int) ((SystemClock.uptimeMillis() - start) % duration) : 0);
      float scale =
          Math.min((float) getWidth() / movie.width(), (float) getHeight() / movie.height());
      c.save();
      c.scale(scale, scale);
      movie.draw(c, 0, 0);
      c.restore();
      if (animate && SystemClock.uptimeMillis() - start < duration) postInvalidateDelayed(50);
    }
  }
}
