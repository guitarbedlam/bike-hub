package io.github.guitarbedlam.bikehub;

/**
 * Turns Bluetooth Cycling Power Measurement packets (characteristic 0x2A63) into watts and
 * cadence. Cadence is not sent directly: it comes from how far apart two crank turns were.
 */
final class CyclingPower {
  static final int UNKNOWN = -1;

  /** No new crank turn, or no packet at all, for this long means the rider has stopped. */
  static final long STOPPED_MS = 3000;

  private static final int MAX_RPM = 250;
  int watts = UNKNOWN, cadence = UNKNOWN;
  private boolean hasCrank;
  private int revs, time;
  private long packetAt, turnAt;

  /** Reads one packet. Returns false, changing nothing, when it is cut short. */
  boolean update(byte[] d, long now) {
    if (d == null || d.length < 4) return false;
    int flags = u16(d, 0);
    int at = 4;
    if ((flags & 0x01) != 0) at += 1; // Pedal power balance
    if ((flags & 0x04) != 0) at += 2; // Accumulated torque
    if ((flags & 0x10) != 0) at += 6; // Wheel revolutions and time
    boolean crank = (flags & 0x20) != 0;
    if (d.length < at + (crank ? 4 : 0)) return false;
    watts = Math.max(0, (short) u16(d, 2));
    packetAt = now;
    if (crank) crank(u16(d, at), u16(d, at + 2), now);
    return true;
  }

  private void crank(int newRevs, int newTime, long now) {
    // Both counters are 16 bits and wrap around; time counts 1/1024ths of a second.
    int turns = (newRevs - revs) & 0xFFFF, ticks = (newTime - time) & 0xFFFF;
    boolean first = !hasCrank;
    if (first || turns != 0) {
      // After a pause the time counter may have wrapped, so the gap can't be trusted.
      boolean resumed = first || now - turnAt > STOPPED_MS;
      int rpm = ticks == 0 ? MAX_RPM + 1 : Math.round(turns * 61440f / ticks);
      if (!resumed && rpm <= MAX_RPM) cadence = rpm;
      turnAt = now;
    }
    hasCrank = true;
    revs = newRevs;
    time = newTime;
    expire(now);
  }

  /** Drops to zero once the rider has stopped. Returns true if a reading changed. */
  boolean expire(long now) {
    int w = watts, c = cadence;
    if (watts > 0 && now - packetAt > STOPPED_MS) watts = 0;
    if (hasCrank && cadence != 0 && now - turnAt > STOPPED_MS) cadence = 0;
    return w != watts || c != cadence;
  }

  static String show(int value) {
    return value == UNKNOWN ? "--" : String.valueOf(value);
  }

  private static int u16(byte[] d, int i) {
    return (d[i] & 0xFF) | (d[i + 1] & 0xFF) << 8;
  }
}
