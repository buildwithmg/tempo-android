package app.tempo.tracker;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.FrameLayout;
import android.widget.ImageView;
import com.airbnb.lottie.LottieAnimationView;

/**
 * Tempo's buddy: a stack of soft green blobs with a face, played from Lottie animations in
 * assets/mascot (one per mood, made by tools/make_mascot.py). It tilts and bounces to match the
 * mood, hops with a big smile when tapped, and moves its mouth while it talks.
 */
final class Mascot extends FrameLayout {
  enum Mood {
    /** Nothing done yet: calm, friendly smile. */
    WAVE,
    /** Some progress: little hops and a big smile. */
    HAPPY,
    /** Everything done: jumping with sparkles. */
    CHEER,
    /** A new workout unlocked: proud bounce with sparkles. */
    PROUD,
    /** Looking ahead or back at a quiet day: closed eyes and floating z's. */
    SLEEPY
  }

  private final LottieAnimationView view;
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final boolean motion;
  private Mood mood;
  private String playing = "";
  private long busyUntil;
  private final Runnable revert = this::showMood;

  Mascot(Context c, Mood mood, boolean motion) {
    super(c);
    this.mood = mood;
    this.motion = motion;
    view = new LottieAnimationView(new android.view.ContextThemeWrapper(c, androidx.appcompat.R.style.Theme_AppCompat_Light));
    view.setScaleType(ImageView.ScaleType.FIT_CENTER);
    view.setRepeatCount(-1);
    view.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    addView(view, new LayoutParams(-1, -1));
    showMood();
  }

  private static String file(Mood m) {
    switch (m) {
      case HAPPY:
        return "happy";
      case CHEER:
        return "cheer";
      case PROUD:
        return "proud";
      case SLEEPY:
        return "sleepy";
      default:
        return "wave";
    }
  }

  private void play(String name) {
    if (name.equals(playing)) return;
    playing = name;
    view.setAnimation("mascot/" + name + ".json");
    if (motion) view.playAnimation();
    else {
      view.pauseAnimation();
      view.setProgress(.15f);
    }
  }

  private void showMood() {
    busyUntil = 0;
    play(file(mood));
  }

  private void show(String name, long ms) {
    handler.removeCallbacks(revert);
    play(name);
    busyUntil = System.currentTimeMillis() + ms;
    handler.postDelayed(revert, ms);
  }

  void setMood(Mood m) {
    if (m == mood) return;
    mood = m;
    if (System.currentTimeMillis() >= busyUntil) showMood();
  }

  /** A happy jump, used when the buddy is tapped or something is logged. */
  void react() {
    if (motion) show("cheer", 1500);
  }

  /** Moves the mouth as if speaking for {@code ms}. */
  void talk(long ms) {
    if (!motion || System.currentTimeMillis() < busyUntil && "cheer".equals(playing)) return;
    show("talk", ms);
  }

  @Override
  protected void onDetachedFromWindow() {
    handler.removeCallbacks(revert);
    super.onDetachedFromWindow();
  }
}
