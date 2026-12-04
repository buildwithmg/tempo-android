package app.tempo.tracker;

import android.content.Context;
import android.media.*;
import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;

/**
 * Tempo's audio: a cheerful looping background track and playful sound effects for the buddy and
 * every action. Everything is synthesised on the device the first time and cached as WAV files,
 * so the app stays offline with no third-party audio.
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
  private File musicFile;
  private boolean ready, effects = true, music = true, visible;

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

  void setMusic(boolean on) {
    music = on;
    sync();
  }

  /** Call from onResume/onPause so music only plays while Tempo is on screen. */
  void setVisible(boolean on) {
    visible = on;
    sync();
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
    if (player != null) player.release();
    player = null;
    if (pool != null) pool.release();
    pool = null;
  }

  private void sync() {
    main.post(
        () -> {
          boolean want = music && visible && musicFile != null;
          if (!want) {
            if (player != null && player.isPlaying()) player.pause();
            return;
          }
          AudioManager am = context.getSystemService(AudioManager.class);
          // Never talk over the person's own music or podcast.
          if (player == null && am != null && am.isMusicActive()) return;
          try {
            if (player == null) {
              player = new MediaPlayer();
              player.setAudioAttributes(
                  new AudioAttributes.Builder()
                      .setUsage(AudioAttributes.USAGE_GAME)
                      .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                      .build());
              player.setDataSource(musicFile.getPath());
              player.setLooping(true);
              player.setVolume(.32f, .32f);
              player.prepare();
            }
            if (!player.isPlaying()) player.start();
          } catch (IOException | RuntimeException e) {
            if (player != null) player.release();
            player = null;
          }
        });
  }

  // ---------------------------------------------------------------- synthesis

  private void prepare() {
    File dir = new File(context.getCacheDir(), "sound-" + VERSION);
    if (!dir.isDirectory() && !dir.mkdirs()) return;
    try {
      for (Fx fx : Fx.values()) {
        File f = new File(dir, fx.name().toLowerCase() + ".wav");
        if (!f.isFile()) write(f, effect(fx));
      }
      File m = new File(dir, "music.wav");
      if (!m.isFile()) write(m, music());
      main.post(
          () -> {
            if (pool == null) return;
            for (Fx fx : Fx.values())
              ids[fx.ordinal()] =
                  pool.load(new File(dir, fx.name().toLowerCase() + ".wav").getPath(), 1);
            ready = true;
            musicFile = m;
            sync();
          });
    } catch (IOException ignored) {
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

  /** A bouncy 8-bar loop at 100 BPM: bass, offbeat plucks, marimba melody, light drums. */
  private static float[] music() {
    double beat = .6;
    float[] b = buffer(beat * 32);
    int[] roots = {48, 45, 41, 43, 48, 45, 50, 43};
    int[][] chords = {
      {60, 64, 67}, {57, 60, 64}, {57, 60, 65}, {55, 59, 62},
      {60, 64, 67}, {57, 60, 64}, {57, 62, 65}, {55, 59, 62}
    };
    int[][] rhythm = {{1, 0, 1, 1, 0, 1, 0, 1}, {1, 0, 0, 1, 0, 1, 1, 0}};
    for (int bar = 0; bar < 8; bar++) {
      double t0 = bar * 4 * beat;
      int[] ch = chords[bar];
      // bass on 1 and 3, a pickup on the "and" of 4
      note(b, t0, midi(roots[bar] - 12), .32, .3f, 3, true);
      note(b, t0 + 2 * beat, midi(roots[bar] - 12), .32, .26f, 3, true);
      note(b, t0 + 3.5 * beat, midi(roots[bar] - 5), .14, .18f, 3, true);
      for (int k = 0; k < 4; k++) {
        double bt = t0 + k * beat;
        // offbeat plucked chord
        for (int n : ch) note(b, bt + beat / 2, midi(n), .1, .065f, 0, true);
        // drums: soft kick on 1 & 3, clap on 2 & 4, hats on every eighth
        if (k % 2 == 0) sweep(b, bt, 110, 45, .14, .42f, 0, false);
        else noise(b, bt, .12, .14f, .45, false, bar * 31 + k, true);
        noise(b, bt, .03, .05f, .95, false, bar * 7 + k * 3, true);
        noise(b, bt + beat / 2, .04, .07f, .95, false, bar * 13 + k * 5, true);
      }
      // melody: chord tones an octave up with pentatonic passing notes, resting in bars 4 and 8
      int[] mask = rhythm[bar % 2];
      int[] pool = {ch[0] + 12, ch[1] + 12, ch[2] + 12, ch[0] + 24};
      for (int e = 0; e < 8; e++) {
        if (mask[e] == 0 || (bar % 4 == 3 && e >= 4)) continue;
        int idx = bar % 2 == 0 ? e % 4 : 3 - e % 4;
        note(b, t0 + e * beat / 2, midi(pool[idx]), .22, .11f, 1, true);
      }
      // a sparkle at the end of each phrase
      if (bar % 4 == 3) note(b, t0 + 3 * beat, midi(ch[2] + 24), .3, .06f, 2, true);
    }
    return b;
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
