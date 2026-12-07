package io.github.guitarbedlam.bikehub;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.List;

/** The one shared ride stopwatch, used by the overlay, the start page and the fallback. */
final class RideClock {
  interface Listener {
    void onChanged(Stopwatch state);
  }

  private static RideClock instance;

  static synchronized RideClock get(Context context) {
    if (instance == null) instance = new RideClock(context.getApplicationContext());
    return instance;
  }

  private final SharedPreferences prefs;
  private final List<Listener> listeners = new ArrayList<>();
  private final Handler main = new Handler(Looper.getMainLooper());
  private Stopwatch state;

  private RideClock(Context c) {
    prefs = c.getSharedPreferences("ride", 0);
    state =
        Stopwatch.restore(
            prefs.getLong("accumulated", 0),
            prefs.getLong("started_at", 0),
            prefs.getBoolean("running", false),
            now());
  }

  static long now() {
    return System.currentTimeMillis();
  }

  Stopwatch state() {
    return state;
  }

  void toggle() {
    set(state.toggle(now()));
  }

  void reset() {
    set(state.reset());
  }

  void add(Listener l) {
    if (!listeners.contains(l)) listeners.add(l);
  }

  void remove(Listener l) {
    listeners.remove(l);
  }

  private void set(Stopwatch next) {
    state = next;
    prefs
        .edit()
        .putLong("accumulated", next.accumulated)
        .putLong("started_at", next.startedAt)
        .putBoolean("running", next.running)
        .apply();
    main.post(
        () -> {
          for (Listener l : new ArrayList<>(listeners)) l.onChanged(state);
        });
  }
}
