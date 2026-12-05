package app.tempo.tracker;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.*;
import android.os.Handler;
import android.os.Looper;
import android.view.animation.AccelerateDecelerateInterpolator;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Tempo's audio: two bundled background tracks (assets/music) that loop while the app is open, and
 * playful sound effects for the buddy and every action, which are synthesised on the device the
 * first time and cached as WAV files.
 */
final class Sound {
  enum Fx {
    TAP, POP, WHOOSH, BOING, GIGGLE, SUCCESS, FANFARE, SPARKLE, TICK, GO, BWOMP
  }

  private static final int RATE = 22050;
  private static final String VERSION = "v1";
  private final Context context;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final Random random = new Random();
  private final int[] ids = new int[Fx.values().length];
  private SoundPool pool;
  private MediaPlayer player;
  private String musicAsset;
  private String style = "challenges";
  private MediaPlayer victory;
  private int lastVictory;
  private boolean ready, effects = true, music = true, visible, switching, ducked, timerOn, nature = true;
  private MediaPlayer ambient;

  Sound(Context c) {
    context = c.getApplicationContext();
    AudioAttributes attrs =
        new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build();
    pool = new SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attrs).build();
    new Thread(this::prepare, "tempo-sound").start();
  }

  void setEffects(boolean on) {
    effects = on;
  }

  /** "challenges" (upbeat, default) or "sunrise" (calm). Older values are mapped. */
  void setStyle(String next) {
    if ("lofi".equals(next)) next = "sunrise";
    if ("playful".equals(next) || "".equals(next)) next = "challenges";
    if (next == null || next.equals(style)) return;
    style = next;
    main.post(
        () -> {
          if (player != null) player.release();
          player = null;
          musicTarget = 0;
          musicAsset = track();
          // Our own track was just playing, so don't mistake it for someone else's audio.
          switching = true;
          sync();
        });
  }

  private String track() {
    return "music/" + (style.equals("challenges") ? "challenges" : "sunrise") + ".m4a";
  }

  private static final float AMBIENT = .5f;
  // Smooth volume control: each track has its own fade (gain) and they all share a duck factor.
  private float duck = 1, musicGain = 1, ambGain = 1;
  private int musicTarget = 1, ambTarget = 1;
  private ValueAnimator duckAnim, musicAnim, ambAnim;

  private float level() {
    return style.equals("challenges") ? .5f : .55f;
  }

  private void apply() {
    if (player != null) {
      float v = level() * musicGain * duck;
      player.setVolume(v, v);
    }
    if (ambient != null) {
      float v = AMBIENT * ambGain * duck;
      ambient.setVolume(v, v);
    }
  }

  /** Eases a value from one level to another along a smooth S-curve, then runs {@code done}. */
  private ValueAnimator glide(
      ValueAnimator old, float from, float to, long ms, Consumer<Float> set, Runnable done) {
    if (old != null) old.cancel();
    ValueAnimator a = ValueAnimator.ofFloat(from, to);
    a.setDuration(ms);
    a.setInterpolator(new AccelerateDecelerateInterpolator());
    a.addUpdateListener(
        x -> {
          set.accept((Float) x.getAnimatedValue());
          apply();
        });
    if (done != null)
      a.addListener(
          new AnimatorListenerAdapter() {
            boolean cancelled;

            @Override
            public void onAnimationCancel(Animator an) {
              cancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator an) {
              if (!cancelled) done.run();
            }
          });
    a.start();
    return a;
  }

  /** Lowers the music and nature sounds while the buddy talks, easing down and back up. */
  void duck(boolean on) {
    main.post(
        () -> {
          boolean was = ducked;
          ducked = on;
          duckAnim = glide(duckAnim, duck, on ? .28f : 1f, on ? 450 : 1400, v -> duck = v, null);
          // Once the buddy stops talking, start the music if it was waiting.
          if (player == null && was && !on) sync();
        });
  }

  /** Plays a 15-second victory-dance song when every goal is done, pausing the background music. */
  void victory() {
    main.post(
        () -> {
          if (!effects || victory != null) return;
          int pick = 1 + random.nextInt(2);
          if (pick == lastVictory) pick = 3 - pick;
          lastVictory = pick;
          try (AssetFileDescriptor fd = context.getAssets().openFd("music/victory" + pick + ".m4a")) {
            MediaPlayer p = new MediaPlayer();
            p.setAudioAttributes(
                new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
            p.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            p.setVolume(.9f, .9f);
            p.setOnCompletionListener(
                done -> {
                  done.release();
                  if (victory == done) victory = null;
                  sync();
                  syncAmbient();
                });
            p.prepare();
            if (player != null && player.isPlaying()) player.pause();
            if (ambient != null && ambient.isPlaying()) ambient.pause();
            musicTarget = 0;
            ambTarget = 0;
            victory = p;
            p.start();
          } catch (IOException | RuntimeException e) {
            victory = null;
          }
        });
  }

  private void stopVictory() {
    if (victory != null) {
      victory.release();
      victory = null;
    }
  }

  /** The background music plays only while a timer is running (not paused, not in the menus). */
  void setTimer(boolean on) {
    if (timerOn == on) return;
    timerOn = on;
    syncAmbient();
    sync();
  }

  /** Soft nature sounds (birds and a faint wind) while the app is open and no timer is running. */
  void setNature(boolean on) {
    nature = on;
    syncAmbient();
  }

  private void syncAmbient() {
    main.post(
        () -> {
          boolean want = nature && visible && !timerOn && victory == null;
          try {
            if (!want) {
              if (ambient != null && ambient.isPlaying() && ambTarget != 0) {
                ambTarget = 0;
                ambAnim =
                    glide(ambAnim, ambGain, 0, 1000, v -> ambGain = v,
                        () -> {
                          if (ambient != null && ambTarget == 0) ambient.pause();
                        });
              }
              return;
            }
            if (ambient == null) {
              AudioManager am = context.getSystemService(AudioManager.class);
              if (!ducked && player == null && am != null && am.isMusicActive()) return;
              ambient = new MediaPlayer();
              ambient.setAudioAttributes(
                  new AudioAttributes.Builder()
                      .setUsage(AudioAttributes.USAGE_GAME)
                      .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                      .build());
              try (AssetFileDescriptor fd = context.getAssets().openFd("music/nature.m4a")) {
                ambient.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
              }
              ambient.setLooping(true);
              ambGain = 0;
              ambTarget = 0;
              apply();
              ambient.prepare();
            }
            if (!ambient.isPlaying()) {
              ambGain = 0;
              ambient.start();
            }
            if (ambTarget != 1) {
              ambTarget = 1;
              ambAnim = glide(ambAnim, ambGain, 1, 1800, v -> ambGain = v, null);
            }
          } catch (IOException | RuntimeException e) {
            if (ambient != null) ambient.release();
            ambient = null;
          }
        });
  }

  void setMusic(boolean on) {
    music = on;
    sync();
  }

  /** Call from onResume/onPause so music only plays while Tempo is on screen. */
  void setVisible(boolean on) {
    visible = on;
    if (!on) stopVictory();
    sync();
    syncAmbient();
  }

  void play(Fx fx) {
    play(fx, 1);
  }

  void play(Fx fx, float volume) {
    if (!ready || !effects || pool == null) return;
    float rate = 1;
    if (fx == Fx.TAP || fx == Fx.BOING || fx == Fx.POP) rate = .94f + random.nextFloat() * .12f;
    float v = Math.min(1, volume * (fx == Fx.TAP ? .55f : .9f));
    pool.play(ids[fx.ordinal()], v, v, fx == Fx.FANFARE ? 2 : 1, 0, rate);
  }

  void release() {
    visible = false;
    stopVictory();
    for (ValueAnimator a : new ValueAnimator[] {duckAnim, musicAnim, ambAnim}) if (a != null) a.cancel();
    if (ambient != null) ambient.release();
    ambient = null;
    if (player != null) player.release();
    player = null;
    if (pool != null) pool.release();
    pool = null;
  }

  private void sync() {
    main.post(
        () -> {
          boolean want = music && visible && timerOn && musicAsset != null && victory == null;
          if (!want) {
            if (player != null && player.isPlaying() && musicTarget != 0) {
              musicTarget = 0;
              musicAnim =
                  glide(musicAnim, musicGain, 0, 800, v -> musicGain = v,
                      () -> {
                        if (player != null && musicTarget == 0) player.pause();
                      });
            }
            return;
          }
          AudioManager am = context.getSystemService(AudioManager.class);
          // Never talk over the person's own audio (our own voice clips don't count).
          if (player == null && ambient == null && !switching && !ducked && am != null && am.isMusicActive())
            return;
          switching = false;
          try {
            if (player == null) {
              player = new MediaPlayer();
              player.setAudioAttributes(
                  new AudioAttributes.Builder()
                      .setUsage(AudioAttributes.USAGE_GAME)
                      .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                      .build());
              try (AssetFileDescriptor fd = context.getAssets().openFd(musicAsset)) {
                player.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
              }
              player.setLooping(true);
              musicGain = 0;
              musicTarget = 0;
              apply();
              player.prepare();
            }
            if (!player.isPlaying()) {
              musicGain = 0;
              player.start();
            }
            if (musicTarget != 1) {
              musicTarget = 1;
              musicAnim = glide(musicAnim, musicGain, 1, 1400, v -> musicGain = v, null);
            }
          } catch (IOException | RuntimeException e) {
            if (player != null) player.release();
            player = null;
          }
        });
  }

  // ---------------------------------------------------------------- synthesis

  private void prepare() {
    File folder = new File(context.getCacheDir(), "sound-" + VERSION);
    if (!folder.isDirectory() && !folder.mkdirs()) return;
    try {
      for (Fx fx : Fx.values()) {
        File f = new File(folder, fx.name().toLowerCase() + ".wav");
        if (!f.isFile()) write(f, effect(fx));
      }
      main.post(
          () -> {
            if (pool == null) return;
            for (Fx fx : Fx.values())
              ids[fx.ordinal()] =
                  pool.load(new File(folder, fx.name().toLowerCase() + ".wav").getPath(), 1);
            ready = true;
          });
      main.post(this::ready);
    } catch (IOException ignored) {
    }
  }

  /** Starts the bundled track once the app is ready. */
  private void ready() {
    if (musicAsset == null) {
      musicAsset = track();
      sync();
    }
  }

  private static float midi(int note) {
    return (float) (440 * Math.pow(2, (note - 69) / 12.0));
  }

  private static float[] buffer(double seconds) {
    return new float[(int) (seconds * RATE)];
  }

  /** Plucked/marimba/bell style note with exponential decay; wraps around for seamless loops. */
  private static void note(
      float[] b, double start, float freq, double decay, float amp, int kind, boolean wrap) {
    int s0 = (int) (start * RATE), n = (int) (decay * 5 * RATE);
    for (int i = 0; i < n; i++) {
      int at = s0 + i;
      if (at >= b.length) {
        if (!wrap) break;
        at %= b.length;
      }
      double t = i / (double) RATE;
      double env = Math.exp(-t / decay) * Math.min(1, t / .004);
      double ph = 2 * Math.PI * freq * t, v;
      switch (kind) {
        case 1: // marimba: fundamental plus a quickly fading 4th harmonic
          v = Math.sin(ph) + .35 * Math.sin(4 * ph) * Math.exp(-t / .04);
          break;
        case 2: // bell: inharmonic partial for shimmer
          v = Math.sin(ph) + .4 * Math.sin(2.76 * ph) * Math.exp(-t / (decay * .5))
              + .2 * Math.sin(5.4 * ph) * Math.exp(-t / (decay * .25));
          break;
        case 3: // soft bass with a touch of warmth
          v = Math.sin(ph) + .25 * Math.sin(2 * ph);
          break;
        default: // pluck
          v = Math.sin(ph) + .3 * Math.sin(2 * ph) * Math.exp(-t / .08)
              + .15 * Math.sin(3 * ph) * Math.exp(-t / .05);
      }
      b[at] += (float) (v * env * amp);
    }
  }

  /** Pitch sweep with optional vibrato (cartoon boings, pops and bwomps). */
  private static void sweep(
      float[] b, double start, float f0, float f1, double dur, float amp, float wobble,
      boolean square) {
    int s0 = (int) (start * RATE), n = (int) (dur * RATE);
    double phase = 0;
    for (int i = 0; i < n && s0 + i < b.length; i++) {
      double p = i / (double) n, t = i / (double) RATE;
      double f = f0 * Math.pow(f1 / (double) f0, p) * (1 + wobble * p * Math.sin(2 * Math.PI * 16 * t));
      phase += 2 * Math.PI * f / RATE;
      double v = Math.sin(phase);
      if (square) v = Math.tanh(3 * v) * .8;
      double env = Math.min(1, t / .006) * Math.pow(1 - p, 1.6);
      b[s0 + i] += (float) (v * env * amp);
    }
  }

  /** Filtered noise burst: hats, claps, whooshes. */
  private static void noise(
      float[] b, double start, double dur, float amp, double bright, boolean swell, long seed,
      boolean wrap) {
    Random r = new Random(seed);
    int s0 = (int) (start * RATE), n = (int) (dur * RATE);
    double lp = 0, prev = 0;
    for (int i = 0; i < n; i++) {
      int at = s0 + i;
      if (at >= b.length) {
        if (!wrap) break;
        at %= b.length;
      }
      double p = i / (double) n;
      double white = r.nextDouble() * 2 - 1;
      lp += (white - lp) * bright;
      double hp = lp - prev;
      prev = lp;
      double env = swell ? Math.sin(Math.PI * p) : Math.exp(-p * 6);
      b[at] += (float) ((bright > .5 ? hp * 2 : lp) * env * amp);
    }
  }

  private static float[] effect(Fx fx) {
    float[] b;
    switch (fx) {
      case TAP:
        b = buffer(.06);
        sweep(b, 0, 1500, 900, .045, .5f, 0, false);
        return b;
      case POP:
        b = buffer(.12);
        sweep(b, 0, 420, 1500, .08, .55f, 0, false);
        noise(b, 0, .02, .15f, .9, false, 3, false);
        return b;
      case WHOOSH:
        b = buffer(.24);
        noise(b, 0, .22, .35f, .25, true, 7, false);
        return b;
      case BOING:
        b = buffer(.32);
        sweep(b, 0, 170, 560, .3, .6f, .22f, false);
        return b;
      case GIGGLE:
        b = buffer(.42);
        int[] g = {81, 84, 88, 84};
        for (int i = 0; i < g.length; i++)
          sweep(b, i * .085, midi(g[i]) * 1.06f, midi(g[i]), .08, .38f, .05f, false);
        return b;
      case SUCCESS:
        b = buffer(.9);
        note(b, 0, midi(84), .12, .35f, 1, false);
        note(b, .08, midi(88), .12, .35f, 1, false);
        note(b, .16, midi(91), .14, .35f, 1, false);
        note(b, .24, midi(96), .35, .3f, 2, false);
        return b;
      case FANFARE:
        b = buffer(1.9);
        int[] arp = {72, 76, 79, 84, 88, 91};
        for (int i = 0; i < arp.length; i++) note(b, i * .07, midi(arp[i]), .12, .3f, 1, false);
        for (int n : new int[] {72, 76, 79, 84}) note(b, .45, midi(n), .5, .2f, 2, false);
        note(b, .45, midi(48), .4, .3f, 3, false);
        for (int i = 0; i < 6; i++) note(b, .6 + i * .06, midi(96 + (i % 3) * 3), .1, .12f, 2, false);
        return b;
      case SPARKLE:
        b = buffer(.9);
        int[] up = {79, 81, 84, 86, 88, 91, 93, 96};
        for (int i = 0; i < up.length; i++)
          note(b, i * .045, midi(up[i]), .18, .26f - i * .02f, 2, false);
        return b;
      case TICK:
        b = buffer(.08);
        note(b, 0, 1250, .018, .5f, 0, false);
        noise(b, 0, .01, .2f, .9, false, 11, false);
        return b;
      case GO:
        b = buffer(.8);
        note(b, 0, midi(81), .25, .35f, 2, false);
        note(b, 0, midi(88), .25, .25f, 2, false);
        return b;
      default: // BWOMP
        b = buffer(.32);
        sweep(b, 0, 320, 150, .28, .45f, .08f, true);
        return b;
    }
  }
  private static void write(File file, float[] samples) throws IOException {
    float peak = 0;
    for (float s : samples) peak = Math.max(peak, Math.abs(s));
    float gain = peak > 0 ? .9f / Math.max(1, peak) : 1;
    ByteBuffer out = ByteBuffer.allocate(44 + samples.length * 2).order(ByteOrder.LITTLE_ENDIAN);
    out.put("RIFF".getBytes()).putInt(36 + samples.length * 2).put("WAVE".getBytes());
    out.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1);
    out.putInt(RATE).putInt(RATE * 2).putShort((short) 2).putShort((short) 16);
    out.put("data".getBytes()).putInt(samples.length * 2);
    for (float s : samples) out.putShort((short) (Math.tanh(s * gain * 1.1) * 32000));
    File tmp = new File(file.getPath() + ".tmp");
    try (FileOutputStream f = new FileOutputStream(tmp)) {
      f.write(out.array());
    }
    if (!tmp.renameTo(file)) throw new IOException("rename failed");
  }
}
