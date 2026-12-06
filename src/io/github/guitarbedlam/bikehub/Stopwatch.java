package io.github.guitarbedlam.bikehub;

import java.util.Locale;

/** Immutable ride stopwatch state. Pure logic so it can be unit tested off-device. */
final class Stopwatch {
  final long accumulated;
  final long startedAt;
  final boolean running;

  Stopwatch(long accumulated, long startedAt, boolean running) {
    this.accumulated = Math.max(0, accumulated);
    this.startedAt = running ? startedAt : 0;
    this.running = running;
  }

  static Stopwatch idle() {
    return new Stopwatch(0, 0, false);
  }

  /** Restores saved state; a start time in the future (clock moved back) pauses safely. */
  static Stopwatch restore(long accumulated, long startedAt, boolean running, long now) {
    if (running && startedAt > now) return new Stopwatch(accumulated, 0, false);
    return new Stopwatch(accumulated, startedAt, running);
  }

  long elapsed(long now) {
    if (!running) return accumulated;
    return accumulated + Math.max(0, now - startedAt);
  }

  Stopwatch toggle(long now) {
    return running ? new Stopwatch(elapsed(now), 0, false) : new Stopwatch(accumulated, now, true);
  }

  Stopwatch reset() {
    return idle();
  }

  /** 00:00 under an hour, then 1:00:00. */
  static String format(long ms) {
    long s = Math.max(0, ms) / 1000;
    long h = s / 3600, m = (s / 60) % 60, sec = s % 60;
    return h > 0
        ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec)
        : String.format(Locale.ROOT, "%02d:%02d", m, sec);
  }
}
