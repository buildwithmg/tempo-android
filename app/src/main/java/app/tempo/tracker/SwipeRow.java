package app.tempo.tracker;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * Wraps a card so it can be swiped left. A short swipe reveals a red Delete button; swiping past
 * half the width deletes straight away. Vertical scrolling, taps and long presses still work.
 */
final class SwipeRow extends FrameLayout {
  final View front;
  final TextView back;
  Runnable onDelete;
  private final int slop, reveal;
  private float x0, y0, start;
  private boolean dragging, armed;

  SwipeRow(NativeScreen a, View front, int radius) {
    super(a);
    this.front = front;
    slop = ViewConfiguration.get(a).getScaledTouchSlop();
    reveal = a.dp(104);
    back = a.text("🗑  Delete", 15, 0xffffffff, true);
    back.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
    back.setPadding(0, 0, a.dp(24), 0);
    GradientDrawable red = a.surface(0xffd64545, radius);
    back.setBackground(red);
    back.setAlpha(0);
    back.setOnClickListener(v -> delete());
    back.setContentDescription("Delete");
    addView(back, new LayoutParams(-1, -1));
    addView(front, new LayoutParams(-1, -2));
  }

  private boolean open() {
    return front.getTranslationX() < -1;
  }

  @Override
  public boolean onInterceptTouchEvent(MotionEvent e) {
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        x0 = e.getX();
        y0 = e.getY();
        start = front.getTranslationX();
        dragging = false;
        // When open, a tap on the card closes it instead of opening the card.
        return open() && x0 < getWidth() + start;
      case MotionEvent.ACTION_MOVE:
        float dx = e.getX() - x0, dy = e.getY() - y0;
        if (!dragging && Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.4f
            && (dx < 0 || open())) {
          dragging = true;
          getParent().requestDisallowInterceptTouchEvent(true);
          x0 = e.getX();
        }
        return dragging;
      default:
        return false;
    }
  }

  @Override
  public boolean onTouchEvent(MotionEvent e) {
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        return true;
      case MotionEvent.ACTION_MOVE:
        if (!dragging) {
          float dx = e.getX() - x0;
          if (Math.abs(dx) > slop) {
            dragging = true;
            getParent().requestDisallowInterceptTouchEvent(true);
            x0 = e.getX();
          }
          return true;
        }
        float tx = Math.max(-getWidth(), Math.min(0, start + e.getX() - x0));
        move(tx);
        return true;
      case MotionEvent.ACTION_UP:
      case MotionEvent.ACTION_CANCEL:
        if (!dragging) settle(0);
        else {
          float t = front.getTranslationX();
          if (t < -getWidth() * .5f) delete();
          else settle(t < -reveal * .5f ? -reveal : 0);
        }
        dragging = false;
        return true;
    }
    return false;
  }

  private void move(float tx) {
    front.setTranslationX(tx);
    back.setAlpha(Math.min(1, -tx / (reveal * .6f)));
    boolean now = tx < -getWidth() * .5f;
    if (now != armed) {
      armed = now;
      performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
      back.setText(now ? "Release to delete" : "🗑  Delete");
      back.animate().scaleX(now ? 1.03f : 1).scaleY(now ? 1.03f : 1).setDuration(120).start();
    }
  }

  private void settle(float to) {
    ValueAnimator v = ValueAnimator.ofFloat(front.getTranslationX(), to);
    v.setDuration(220);
    v.setInterpolator(new DecelerateInterpolator());
    v.addUpdateListener(an -> move((float) an.getAnimatedValue()));
    v.start();
  }

  /** Slides the card off, collapses the row, then runs the delete action. */
  void delete() {
    ValueAnimator v = ValueAnimator.ofFloat(front.getTranslationX(), -getWidth());
    v.setDuration(180);
    v.addUpdateListener(an -> front.setTranslationX((float) an.getAnimatedValue()));
    int h = getHeight();
    v.addListener(
        new android.animation.AnimatorListenerAdapter() {
          @Override
          public void onAnimationEnd(android.animation.Animator an) {
            ValueAnimator shrink = ValueAnimator.ofInt(h, 0);
            shrink.setDuration(180);
            shrink.addUpdateListener(
                s -> {
                  ViewGroup.LayoutParams lp = getLayoutParams();
                  lp.height = (int) s.getAnimatedValue();
                  setLayoutParams(lp);
                  setAlpha(lp.height / (float) Math.max(1, h));
                });
            shrink.addListener(
                new android.animation.AnimatorListenerAdapter() {
                  @Override
                  public void onAnimationEnd(android.animation.Animator an) {
                    if (onDelete != null) onDelete.run();
                  }
                });
            shrink.start();
          }
        });
    v.start();
  }
}
