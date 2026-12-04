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
  static final int BG = 0xff151915,
      CARD = 0xff252e25,
      GREEN = 0xffd6f69a,
      TEXT = 0xfff1f5eb,
      MUTED = 0xffb4c0ad,
      DEEP = 0xff25361f;
  FrameLayout stage;
  LinearLayout shell, body, nav;

  GradientDrawable glass(int radius) {
    GradientDrawable pane =
        new GradientDrawable(
            GradientDrawable.Orientation.TL_BR, new int[] {0x23ffffff, 0x11ededeb, 0x1494a699});
    pane.setCornerRadius(dp(radius));
    pane.setStroke(dp(1), 0x1cffffff);
    return pane;
  }

  int dp(float v) {
    return Math.round(getResources().getDisplayMetrics().density * v);
  }

  GradientDrawable surface(int c, int radius) {
    GradientDrawable g =
        new GradientDrawable(
            GradientDrawable.Orientation.TL_BR, new int[] {blend(c, 0xffffffff, .045f), c});
    g.setCornerRadius(dp(radius));
    g.setStroke(dp(1), 0x1cffffff);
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
    label(body, name, 22, TEXT);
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
            ColorStateList.valueOf(0x4497bc68), bright ? surface(GREEN, 24) : glass(24), null));
    b.setOnClickListener(v -> click.run());
    return b;
  }

  void btn(LinearLayout p, String s, boolean bright, Runnable f) {
    p.addView(action(s, bright, f));
  }

  LinearLayout card(LinearLayout p) {
    LinearLayout c = column();
    pad(c, 15, 13);
    c.setBackground(glass(18));
    p.addView(c);
    space(p, 7);
    return c;
  }

  EditText input(LinearLayout p, String name, String value, boolean number) {
    label(p, name, 14, MUTED);
    EditText e = new EditText(this);
    e.setSingleLine();
    e.setInputType(
        number
            ? InputType.TYPE_CLASS_NUMBER
            : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
    e.setText(value);
    p.addView(e);
    return e;
  }

  Spinner choices(LinearLayout p, String name, List<String> options, int selection) {
    label(p, name, 14, MUTED);
    Spinner s = new Spinner(this);
    ArrayAdapter<String> adapter =
        new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, options);
    s.setAdapter(adapter);
    s.setSelection(Math.max(0, selection));
    p.addView(s, -1, dp(48));
    return s;
  }

  interface Save {
    boolean run();
  }

  void form(String title, LinearLayout fields, String positive, Save save) {
    ScrollView wrapper = new ScrollView(this);
    pad(fields, 20, 6);
    wrapper.addView(fields);
    AlertDialog dlg =
        new AlertDialog.Builder(this)
            .setTitle(title)
            .setView(wrapper)
            .setNegativeButton("Cancel", null)
            .setPositiveButton(positive, null)
            .create();
    dlg.show();
    dlg.getButton(-1)
        .setOnClickListener(
            v -> {
              try {
                if (save.run()) dlg.dismiss();
              } catch (IllegalArgumentException e) {
                say(e.getMessage());
              }
            });
  }

  void confirm(String title, String message, String yes, Runnable f) {
    new AlertDialog.Builder(this)
        .setTitle(title)
        .setMessage(message)
        .setNegativeButton("Cancel", null)
        .setPositiveButton(yes, (d, w) -> f.run())
        .show();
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

  void layout() {
    layout(false);
  }

  void layout(boolean fixedHome) {
    stage = new FrameLayout(this);
    shell = column();
    stage.addView(shell);
    stage.setBackground(new GlassBackdrop());
    setContentView(stage);
    body = column();
    pad(body, 17, fixedHome ? 4 : 14);
    LinearLayout.LayoutParams content = new LinearLayout.LayoutParams(-1, 0, 1);
    if (fixedHome) shell.addView(body, content);
    else {
      ScrollView scroll = new ScrollView(this);
      scroll.setFillViewport(true);
      shell.addView(scroll, content);
      scroll.addView(body);
    }
    nav = new LinearLayout(this);
    pad(nav, 8, 5);
    nav.setGravity(Gravity.CENTER_VERTICAL);
    nav.setBackground(glass(36));
    LinearLayout.LayoutParams dock = new LinearLayout.LayoutParams(-1, -2);
    dock.setMargins(dp(14), dp(3), dp(14), dp(8));
    shell.addView(nav, dock);
  }
}
