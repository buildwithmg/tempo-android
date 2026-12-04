package app.tempo.tracker;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import java.io.IOException;
import java.util.*;

/**
 * The buddy's voice: pre-recorded clips bundled in assets/voice, one per line the buddy can say.
 * Nothing is synthesised on the phone. A clip's file name is the line's Java hash code, so the
 * text and the recording stay matched (see tools/generate_voice.py). Lines that include a habit
 * name or number have no recording, so the buddy says a short recorded cheer instead.
 */
final class Voice {
  private static final String[] CHEERS = {
    "You've got this!", "Let's go! I'm right here with you!", "I believe in you!",
    "Woohoo! Keep it rolling!", "Yes! You're on fire!"
  };
  private final Context context;
  private final Sound sound;
  private final Set<String> clips = new HashSet<>();
  private final Random random = new Random();
  private MediaPlayer player;
  private boolean enabled = true;

  Voice(Context c, Sound sound) {
    context = c.getApplicationContext();
    this.sound = sound;
    try {
      String[] files = context.getAssets().list("voice");
      if (files != null) clips.addAll(Arrays.asList(files));
    } catch (IOException ignored) {
    }
  }

  static String file(String line) {
    return String.format(Locale.US, "v%08x.m4a", line.hashCode());
  }

  void setEnabled(boolean on) {
    enabled = on;
    if (!on) stop();
  }

  /** True when the buddy speaks its lines, so the screen can skip writing them out. */
  boolean speaks() {
    return enabled && !clips.isEmpty();
  }

  boolean has(String line) {
    return clips.contains(file(line));
  }

  /** Plays the recording of this line, or a short cheer when the line has none. */
  void say(String line) {
    if (!enabled) return;
    String name = file(line);
    if (!clips.contains(name)) name = file(CHEERS[random.nextInt(CHEERS.length)]);
    if (!clips.contains(name)) return;
    stop();
    try (AssetFileDescriptor fd = context.getAssets().openFd("voice/" + name)) {
      MediaPlayer p = new MediaPlayer();
      p.setAudioAttributes(
          new AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_GAME)
              .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
              .build());
      p.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
      p.setVolume(1f, 1f);
      p.setOnCompletionListener(
          done -> {
            sound.duck(false);
            done.release();
            if (player == done) player = null;
          });
      p.prepare();
      player = p;
      sound.duck(true);
      p.start();
    } catch (IOException | RuntimeException e) {
      sound.duck(false);
    }
  }

  void stop() {
    if (player != null) {
      try {
        player.stop();
      } catch (IllegalStateException ignored) {
      }
      player.release();
      player = null;
    }
    sound.duck(false);
  }

  void release() {
    stop();
  }
}
