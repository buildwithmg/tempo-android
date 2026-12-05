package app.tempo.tracker;

/** Anything on screen that can mouth the words of a voice clip. */
interface Voiced {
  void speak(long ms);

  void hush();
}
