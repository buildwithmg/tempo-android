package app.tempo.tracker;

import android.app.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;

abstract class NativeScreen extends Activity {
  static final int BG = 0xfff6f7ea,
      CARD = 0xffeceedd,
      GREEN = 0xff3f9a4e,
      TEXT = 0xff1e211c,
      MUTED = 0xff70766a,
      DEEP = 0xffffffff,
      INK = 0xff262626,
      PINK = 0xffd63f9c,
      BLUE = 0xff3a78d0;
  FrameLayout stage;
  ScrollView scroller;
  Sound sound;

  void fx(Sound.Fx f) {
    if (sound != null) sound.play(f);
  }
  LinearLayout shell, body, nav;

  GradientDrawable glass(int radius) {
    GradientDrawable pane = new GradientDrawable();
    pane.setColor(CARD);
    pane.setCornerRadius(dp(radius));
    return pane;
  }

  int dp(float v) {
    return Math.round(getResources().getDisplayMetrics().density * v);
  }

  GradientDrawable surface(int c, int radius) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(c);
    g.setCornerRadius(dp(radius));
    return g;
  }

  static int blend(int a, int b, float t) {
    return Color.rgb(
        (int) (Color.red(a) * (1 - t) + Color.red(b) * t),
        (int) (Color.green(a) * (1 - t) + Color.green(b) * t),
        (int) (Color.blue(a) * (1 - t) + Color.blue(b) * t));
  }

  void pad(View v, int h, int t) {
    v.setPadding(dp(h), dp(t), dp(h), dp(t));
  }

  LinearLayout column() {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(LinearLayout.VERTICAL);
    return l;
  }

  LinearLayout row(LinearLayout p) {
    LinearLayout r = new LinearLayout(this);
    r.setGravity(Gravity.CENTER_VERTICAL);
    p.addView(r);
    return r;
  }

  void flex(LinearLayout p, View v) {
    p.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
  }

  TextView text(String s, int sp, int color, boolean bold) {
    TextView v = new TextView(this);
    v.setText(s);
    v.setTextSize(sp);
    v.setTextColor(color);
    v.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", 0));
    v.setTextIsSelectable(false);
    return v;
  }

  private static Typeface comicFace;

  /** Comic Neue Bold, the comic-book lettering used for the mascot's speech bubbles. */
  Typeface comic() {
    if (comicFace == null) {
      try {
        comicFace = Typeface.createFromAsset(getAssets(), "fonts/ComicNeue-Bold.ttf");
      } catch (RuntimeException e) {
        comicFace = Typeface.create("casual", Typeface.BOLD);
      }
    }
    return comicFace;
  }

  /** Sentence case for the bubbles: the first letter of each sentence is capitalised. */
  static String comic(String s) {
    StringBuilder out = new StringBuilder(s.length());
    boolean start = true;
    for (int i = 0; i < s.length(); i++) {
      char ch = s.charAt(i);
      if (start && Character.isLetter(ch)) {
        out.append(Character.toUpperCase(ch));
        start = false;
      } else {
        out.append(ch);
        if (ch == '.' || ch == '!' || ch == '?' || ch == '\n') start = true;
        else if (Character.isLetterOrDigit(ch)) start = false;
      }
    }
    return out.toString();
  }

  /** Comic-book lettering used for the mascot's speech bubbles. */
  TextView scribble(String s, int sp, int color) {
    TextView v = text(comic(s), sp + 1, color, false);
    v.setTypeface(comic());
    v.setLineSpacing(0, 1.0f);
    return v;
  }

  TextView label(LinearLayout p, String s, int sp, int color) {
    TextView v = text(s, sp, color, sp >= 18);
    p.addView(v);
    return v;
  }

  void space(LinearLayout p, int height) {
    p.addView(new Space(this), 1, dp(height));
  }

  void section(String name) {
    space(body, 20);
    label(body, name, 22, TEXT).setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
    space(body, 8);
  }

  Button action(String title, boolean bright, Runnable click) {
    Button b = new Button(this);
    b.setText(title);
    b.setTextSize(14);
    b.setAllCaps(false);
    b.setTextColor(bright ? DEEP : TEXT);
    b.setMinimumWidth(dp(48));
    b.setMinWidth(dp(48));
    b.setMinHeight(dp(44));
    b.setMinimumHeight(dp(44));
    pad(b, 10, 6);
    b.setStateListAnimator(null);
    b.setBackground(
        new RippleDrawable(
            ColorStateList.valueOf(bright ? 0x44ffffff : 0x223f9a4e),
            bright ? surface(GREEN, 24) : glass(24),
            null));
    b.setOnClickListener(
        v -> {
          fx(Sound.Fx.TAP);
          click.run();
        });
    return b;
  }

  void btn(LinearLayout p, String s, boolean bright, Runnable f) {
    Button b = action(s, bright, f);
    if (p.getOrientation() == LinearLayout.VERTICAL) {
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(50));
      lp.setMargins(0, 0, 0, dp(10));
      p.addView(b, lp);
    } else {
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
      if (p.getChildCount() > 0) lp.setMarginStart(dp(8));
      p.addView(b, lp);
    }
  }

  /** Thin rounded progress track. */
  View meter(LinearLayout p, int value, int max, int color) {
    float fraction = max <= 0 ? 0 : Math.max(0, Math.min(1, value / (float) max));
    View v =
        new View(this) {
          final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

          @Override
          protected void onDraw(Canvas c) {
            float h = getHeight(), w = getWidth();
            paint.setColor(0x1a1e211c);
            c.drawRoundRect(0, 0, w, h, h / 2, h / 2, paint);
            if (fraction > 0) {
              paint.setColor(color);
              c.drawRoundRect(0, 0, Math.max(h, w * fraction), h, h / 2, h / 2, paint);
            }
          }
        };
    v.setContentDescription(value + " of " + max);
    p.addView(v, new LinearLayout.LayoutParams(-1, dp(6)));
    return v;
  }

  /** Small uppercase heading above a group. */
  TextView caps(LinearLayout p, String s) {
    TextView v = text(s.toUpperCase(Locale.getDefault()), 12, MUTED, true);
    v.setLetterSpacing(.1f);
    v.setPadding(dp(4), 0, 0, dp(8));
    p.addView(v);
    return v;
  }

  /** Rounded filter chip; dark when selected. */
  TextView chip(LinearLayout line, String s, boolean selected) {
    TextView chip = text(s, 14, selected ? 0xffffffff : TEXT, true);
    chip.setGravity(Gravity.CENTER);
    pad(chip, 16, 0);
    chip.setMinHeight(dp(38));
    chip.setBackground(
        new RippleDrawable(
            ColorStateList.valueOf(0x223f9a4e), surface(selected ? INK : CARD, 20), null));
    chip.setContentDescription(s + (selected ? ", selected" : ""));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(38));
    lp.setMarginEnd(dp(8));
    line.addView(chip, lp);
    return chip;
  }

  /** Squishes a view slightly while it is pressed, then springs back. */
  void press(View v) {
    android.animation.StateListAnimator s = new android.animation.StateListAnimator();
    android.animation.AnimatorSet down = new android.animation.AnimatorSet();
    down.playTogether(
        android.animation.ObjectAnimator.ofFloat(v, "scaleX", .965f),
        android.animation.ObjectAnimator.ofFloat(v, "scaleY", .965f));
    down.setDuration(90);
    android.animation.AnimatorSet up = new android.animation.AnimatorSet();
    up.playTogether(
        android.animation.ObjectAnimator.ofFloat(v, "scaleX", 1f),
        android.animation.ObjectAnimator.ofFloat(v, "scaleY", 1f));
    up.setDuration(260);
    up.setInterpolator(new android.view.animation.OvershootInterpolator(2.4f));
    s.addState(new int[] {android.R.attr.state_pressed}, down);
    s.addState(new int[] {}, up);
    v.setStateListAnimator(s);
  }

  /** A dark bar above the dock with an Undo action; it hides itself after a few seconds. */
  void undo(String message, Runnable action) {
    LinearLayout bar = new LinearLayout(this);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setPadding(dp(20), dp(6), dp(8), dp(6));
    bar.setBackground(surface(INK, 26));
    bar.setElevation(dp(10));
    TextView t = text(message, 15, 0xffffffff, false);
    t.setSingleLine();
    t.setEllipsize(android.text.TextUtils.TruncateAt.END);
    flex(bar, t);
    TextView u = text("Undo", 15, 0xffb5e48c, true);
    u.setGravity(Gravity.CENTER);
    pad(u, 16, 0);
    u.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff), null, surface(0xffffffff, 20)));
    bar.addView(u, new LinearLayout.LayoutParams(-2, dp(44)));
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    lp.setMargins(dp(18), 0, dp(18), dp(84));
    FrameLayout host = stage;
    host.addView(bar, lp);
    bar.setTranslationY(dp(30));
    bar.setAlpha(0);
    bar.animate().translationY(0).alpha(1).setDuration(240)
        .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    Runnable hide =
        () ->
            bar.animate().alpha(0).translationY(dp(20)).setDuration(200)
                .withEndAction(() -> host.removeView(bar)).start();
    bar.postDelayed(hide, 5000);
    u.setOnClickListener(
        v -> {
          bar.removeCallbacks(hide);
          host.removeView(bar);
          action.run();
        });
  }

  LinearLayout card(LinearLayout p) {
    LinearLayout c = column();
    pad(c, 16, 14);
    c.setBackground(glass(20));
    p.addView(c);
    space(p, 12);
    return c;
  }

  TextView fieldLabel(LinearLayout p, String name) {
    space(p, 10);
    TextView v = label(p, name, 13, MUTED);
    v.setPadding(dp(4), 0, 0, dp(6));
    return v;
  }

  EditText input(LinearLayout p, String name, String value, boolean number) {
    fieldLabel(p, name);
    EditText e = new EditText(this);
    e.setSingleLine();
    e.setTextSize(16);
    e.setTextColor(TEXT);
    e.setHintTextColor(0xffa3a89c);
    e.setBackground(glass(16));
    e.setPadding(dp(16), dp(13), dp(16), dp(13));
    e.setInputType(
        number
            ? InputType.TYPE_CLASS_NUMBER
            : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
    e.setText(value);
    p.addView(e, -1, -2);
    return e;
  }

  Spinner choices(LinearLayout p, String name, List<String> options, int selection) {
    fieldLabel(p, name);
    Spinner s = new Spinner(this);
    s.setBackground(glass(16));
    s.setPadding(dp(4), 0, dp(4), 0);
    ArrayAdapter<String> adapter =
        new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, options);
    s.setAdapter(adapter);
    s.setSelection(Math.max(0, selection));
    p.addView(s, -1, dp(50));
    return s;
  }

  interface Save {
    boolean run();
  }

  /** In-app bottom sheet that replaces stock Android dialogs. */
  final class Sheet {
    final FrameLayout scrim = new FrameLayout(NativeScreen.this);
    final LinearLayout panel = column(), content = column(), actions = new LinearLayout(NativeScreen.this);
    final FrameLayout host;

    Sheet(String title) {
      host = stage;
      scrim.setBackgroundColor(0x66161a14);
      scrim.setClickable(true);
      scrim.setElevation(dp(24));
      scrim.setOnClickListener(v -> close());
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(BG);
      float r = dp(30);
      bg.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
      panel.setBackground(bg);
      panel.setClickable(true);
      panel.setElevation(dp(16));
      panel.setPadding(dp(22), dp(10), dp(22), dp(18));
      View grip = new View(NativeScreen.this);
      grip.setBackground(surface(0xffd9dccb, 3));
      LinearLayout.LayoutParams g = new LinearLayout.LayoutParams(dp(40), dp(5));
      g.gravity = Gravity.CENTER_HORIZONTAL;
      g.setMargins(0, 0, 0, dp(14));
      panel.addView(grip, g);
      if (title != null && !title.isEmpty()) {
        TextView t = text(title, 22, TEXT, true);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        panel.addView(t);
      }
      ScrollView scroll =
          new ScrollView(NativeScreen.this) {
            @Override
            protected void onMeasure(int w, int h) {
              int max = (int) (host.getHeight() * .68f);
              super.onMeasure(
                  w, max > 0 ? MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST) : h);
            }
          };
      scroll.addView(content);
      panel.addView(scroll, -1, -2);
      actions.setGravity(Gravity.CENTER_VERTICAL);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.setMargins(0, dp(16), 0, 0);
      panel.addView(actions, lp);
      scrim.addView(panel, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
    }

    Sheet message(String m) {
      space(content, 6);
      label(content, m, 16, MUTED);
      return this;
    }

    Button button(String title, boolean bright, Runnable click) {
      Button b = action(title, bright, click);
      b.setTextSize(15);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(52), 1);
      if (actions.getChildCount() > 0) lp.setMarginStart(dp(10));
      actions.addView(b, lp);
      return b;
    }

    Sheet show() {
      if (sheet != null) sheet.close();
      sheet = this;
      fx(Sound.Fx.WHOOSH);
      host.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
      scrim.setAlpha(0);
      scrim.animate().alpha(1).setDuration(160).start();
      panel.setTranslationY(dp(260));
      panel
          .animate()
          .translationY(0)
          .setDuration(300)
          .setInterpolator(new android.view.animation.OvershootInterpolator(.7f))
          .start();
      return this;
    }

    void close() {
      if (sheet == this) sheet = null;
      View focus = getCurrentFocus();
      if (focus != null)
        ((android.view.inputmethod.InputMethodManager)
                getSystemService(INPUT_METHOD_SERVICE))
            .hideSoftInputFromWindow(focus.getWindowToken(), 0);
      if (!(scrim.getParent() instanceof ViewGroup) || closing) return;
      closing = true;
      scrim.setClickable(false);
      scrim.animate().alpha(0).setDuration(180).start();
      panel
          .animate()
          .translationY(panel.getHeight() > 0 ? panel.getHeight() : dp(200))
          .setDuration(200)
          .setInterpolator(new android.view.animation.AccelerateInterpolator())
          .withEndAction(
              () -> {
                if (scrim.getParent() instanceof ViewGroup)
                  ((ViewGroup) scrim.getParent()).removeView(scrim);
              })
          .start();
    }

    boolean closing;
  }

  Sheet sheet;

  boolean closeSheet() {
    if (sheet == null || !sheet.scrim.isAttachedToWindow()) {
      sheet = null;
      return false;
    }
    sheet.close();
    return true;
  }

  void form(String title, LinearLayout fields, String positive, Save save) {
    Sheet s = new Sheet(title);
    s.content.addView(fields);
    s.button("Cancel", false, s::close);
    s.button(
        positive,
        true,
        () -> {
          try {
            if (save.run()) s.close();
          } catch (IllegalArgumentException e) {
            say(e.getMessage());
          }
        });
    s.show();
  }

  void confirm(String title, String message, String yes, Runnable f) {
    Sheet s = new Sheet(title).message(message);
    s.button("Cancel", false, s::close);
    s.button(
        yes,
        true,
        () -> {
          s.close();
          f.run();
        });
    s.show();
  }

  /** A list of choices shown as tappable rows inside a sheet. */
  void pick(String title, List<String> options, Index chosen) {
    Sheet s = new Sheet(title);
    for (int i = 0; i < options.size(); i++) {
      int at = i;
      TextView row = text(options.get(i), 17, TEXT, false);
      row.setPadding(dp(16), dp(15), dp(16), dp(15));
      row.setBackground(
          new RippleDrawable(ColorStateList.valueOf(0x223f9a4e), glass(16), null));
      row.setOnClickListener(
          v -> {
            fx(Sound.Fx.TAP);
            s.close();
            chosen.pick(at);
          });
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.setMargins(0, dp(8), 0, 0);
      s.content.addView(row, lp);
    }
    s.button("Cancel", false, s::close);
    s.show();
  }

  interface Index {
    void pick(int i);
  }

  int value(EditText e, int min, int max) {
    try {
      int n = Integer.parseInt(e.getText().toString());
      if (n >= min && n <= max) return n;
    } catch (NumberFormatException ignored) {
    }
    e.requestFocus();
    throw new IllegalArgumentException("Enter a number between " + min + " and " + max);
  }

  String val(EditText e) {
    return e.getText().toString().trim();
  }

  void say(String s) {
    Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
  }

  /** Lets the window extend into the camera cut-out, so the full-screen timer has no black bar. */
  void cutout() {
    if (android.os.Build.VERSION.SDK_INT >= 28) {
      WindowManager.LayoutParams lp = getWindow().getAttributes();
      lp.layoutInDisplayCutoutMode =
          android.os.Build.VERSION.SDK_INT >= 30
              ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
              : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
      getWindow().setAttributes(lp);
    }
  }

  void lightBars() {
    cutout();
    getWindow().setStatusBarColor(BG);
    getWindow().setNavigationBarColor(BG);
    int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
    if (android.os.Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
    getWindow().getDecorView().setSystemUiVisibility(flags);
  }

  void layout() {
    sheet = null;
    lightBars();
    stage = new FrameLayout(this);
    shell = column();
    stage.addView(shell);
    stage.setBackgroundColor(BG);
    setContentView(stage);
    body = column();
    pad(body, 20, 14);
    body.setPadding(dp(20), dp(14), dp(20), dp(110));
    ScrollView scroll = new ScrollView(this);
    scroller = scroll;
    scroll.setFillViewport(true);
    scroll.setClipToPadding(false);
    shell.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
    scroll.addView(body);
    nav = new LinearLayout(this);
    pad(nav, 7, 7);
    nav.setGravity(Gravity.CENTER_VERTICAL);
    nav.setBackground(surface(INK, 40));
    nav.setElevation(dp(6));
    FrameLayout.LayoutParams dock = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    dock.setMargins(dp(18), 0, dp(18), dp(14));
    stage.addView(nav, dock);
  }
}
