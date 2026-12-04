package app.tempo.tracker;

import android.content.Context;
import android.view.*;
import android.widget.LinearLayout;

final class SwipeTiles extends LinearLayout {
  interface Turn {
    void page(int delta);
  }

  float x, y;
  int slop;
  Turn turn;

  SwipeTiles(Context c, Turn t) {
    super(c);
    turn = t;
    setOrientation(VERTICAL);
    slop = ViewConfiguration.get(c).getScaledTouchSlop();
  }

  public boolean onInterceptTouchEvent(MotionEvent e) {
    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
      x = e.getX();
      y = e.getY();
    }
    float dx = e.getX() - x, dy = e.getY() - y;
    if (e.getActionMasked() == MotionEvent.ACTION_MOVE
        && Math.max(Math.abs(dx), Math.abs(dy)) > slop) {
      getParent().requestDisallowInterceptTouchEvent(true);
      return true;
    }
    return false;
  }

  public boolean onTouchEvent(MotionEvent e) {
    if (e.getActionMasked() == MotionEvent.ACTION_UP
        && Math.abs(e.getX() - x) > Math.max(slop * 2, Math.abs(e.getY() - y)))
      turn.page(e.getX() < x ? 1 : -1);
    return true;
  }
}
