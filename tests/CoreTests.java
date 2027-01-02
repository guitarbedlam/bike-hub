package io.github.guitarbedlam.bikehub;

import java.util.*;

public final class CoreTests {
  static int checks;

  static void same(Object expected, Object actual) {
    checks++;
    if (!expected.equals(actual))
      throw new AssertionError("Expected " + expected + ", got " + actual);
  }

  static byte[] packet(int flags, int watts, int turns, int time) {
    byte[] d = new byte[8];
    int[] fields = {flags, watts, turns, time};
    for (int i = 0; i < 4; i++) {
      d[i * 2] = (byte) fields[i];
      d[i * 2 + 1] = (byte) (fields[i] >> 8);
    }
    return d;
  }

  public static void main(String[] args) {
    // A clean installation should not expose the author's own app selection.
    same(Collections.emptyList(), FavoriteOrder.read(null, null));
    same(Collections.emptyList(), FavoriteOrder.read("", null));
    same(Arrays.asList("app.b", "app.a"), FavoriteOrder.read("app.b|app.a|app.b||", null));
    same(
        Arrays.asList("app.a", "app.b"),
        FavoriteOrder.read(null, new HashSet<>(Arrays.asList("app.b", "app.a"))));
    same(
        Arrays.asList("app.b"), FavoriteOrder.read("app.b", new HashSet<>(Arrays.asList("app.a"))));
    // Full-screen drag, edge snapping, and persistence across resized displays.
    same(0, NavGeometry.edgeX(1920, 108, 0));
    same(1812, NavGeometry.edgeX(1920, 108, 1812));
    same(0, NavGeometry.edgeX(1920, 108, 500));
    same(1812, NavGeometry.edgeX(1920, 108, 1000));
    same(0, NavGeometry.edgeX(80, 108, 100));
    same(28, NavGeometry.restoreY(-1, 1080, 52, 28, 16));
    same(1012, NavGeometry.restoreY(2, 1080, 52, 28, 16));
    same(518, NavGeometry.restoreY(.48f, 1080, 52, 28, 16));
    same(259, NavGeometry.restoreY(.48f, 540, 52, 28, 16));
    same(518, NavGeometry.restoreY(Float.NaN, 1080, 52, 28, 16));
    same(518, NavGeometry.restoreY(Float.POSITIVE_INFINITY, 1080, 52, 28, 16));
    same(28, NavGeometry.restoreY(.5f, 40, 52, 28, 16));
    same(0, NavGeometry.clamp(-10, 0, 1812));
    same(1812, NavGeometry.clamp(99999, 0, 1812));
    // The controls panel goes below the ride bar, above it, or beside it, but never over it.
    same(92, NavGeometry.besideY(720, 16, 64, 300, 12, 16));
    same(288, NavGeometry.besideY(720, 600, 64, 300, 12, 16));
    same(224, NavGeometry.besideY(540, 238, 64, 300, 12, 16));
    same(false, NavGeometry.overlaps(92, 300, 16, 64));
    same(false, NavGeometry.overlaps(288, 300, 600, 64));
    same(true, NavGeometry.overlaps(224, 300, 238, 64));
    // Trust boundary: exact release identity, transport hosts, signer set, newer version.
    String hash = String.join("", Collections.nCopies(64, "a"));
    String url =
        "https://github.com/guitarbedlam/bike-hub/releases/download/v2.2.0/BikeHub-2.2.0.apk";
    same(true, UpdatePolicy.manifest(6, "2.2.0", url, hash, UpdatePolicy.PACKAGE));
    same(false, UpdatePolicy.manifest(0, "2.2.0", url, hash, UpdatePolicy.PACKAGE));
    same(false, UpdatePolicy.manifest(6, "../../bad", url, hash, UpdatePolicy.PACKAGE));
    same(
        false,
        UpdatePolicy.manifest(
            6, "2.2.0", url.replace("bike-hub", "other"), hash, UpdatePolicy.PACKAGE));
    same(false, UpdatePolicy.manifest(6, "2.2.0", url, "bad", UpdatePolicy.PACKAGE));
    same(false, UpdatePolicy.manifest(6, "2.2.0", url, hash, "other.package"));
    same(true, UpdatePolicy.secureTransport(UpdatePolicy.CHANNEL));
    same(
        true,
        UpdatePolicy.secureTransport(
            "https://release-assets.githubusercontent.com/signed?token=one"));
    for (String bad :
        Arrays.asList(
            "http://github.com/file",
            "https://evil.test/file",
            "https://github.com.evil.test/file",
            "https://user:pass@github.com/file",
            "https://github.com:8443/file",
            "file:///tmp/update.apk",
            "https://github.com/file#fragment",
            "garbage")) same(false, UpdatePolicy.secureTransport(bad));
    Set<String> signer = new HashSet<>(Arrays.asList("cert"));
    same(true, UpdatePolicy.apk("app", 5, signer, "app", 6, signer, 6));
    same(false, UpdatePolicy.apk("app", 5, signer, "other", 6, signer, 6));
    same(false, UpdatePolicy.apk("app", 5, signer, "app", 5, signer, 5));
    same(false, UpdatePolicy.apk("app", 5, signer, "app", 6, signer, 7));
    same(
        false,
        UpdatePolicy.apk("app", 5, signer, "app", 6, new HashSet<>(Arrays.asList("other")), 6));
    same(
        false,
        UpdatePolicy.apk("app", 5, Collections.emptySet(), "app", 6, Collections.emptySet(), 6));
    same(
        false,
        UpdatePolicy.apk(
            "app", 5, signer, "app", 6, new HashSet<>(Arrays.asList("cert", "extra")), 6));
    same(true, UpdatePolicy.due(100, 0));
    same(true, UpdatePolicy.due(100, 101));
    same(false, UpdatePolicy.due(1000, 100));
    same(true, UpdatePolicy.due(21600100, 100));
    // Shared ride stopwatch: start, pause, resume, reset, clock moved back, formatting.
    Stopwatch w = Stopwatch.idle();
    same(0L, w.elapsed(1000));
    w = w.toggle(1000);
    same(true, w.running);
    same(5000L, w.elapsed(6000));
    w = w.toggle(6000);
    same(false, w.running);
    same(5000L, w.elapsed(99999));
    w = w.toggle(10000);
    same(7000L, w.elapsed(12000));
    same(5000L, w.elapsed(9000));
    same(0L, w.reset().elapsed(50000));
    same(false, Stopwatch.restore(4000, 9000, true, 5000).running);
    same(4000L, Stopwatch.restore(4000, 9000, true, 5000).elapsed(6000));
    same(6000L, Stopwatch.restore(4000, 3000, true, 5000).elapsed(5000));
    same(0L, new Stopwatch(-50, 0, false).elapsed(10));
    same("00:00", Stopwatch.format(0));
    same("12:34", Stopwatch.format(754000));
    same("59:59", Stopwatch.format(3599999));
    same("1:00:00", Stopwatch.format(3600000));
    same("00:00", Stopwatch.format(-5));
    // Power meter packets: flags, signed watts, then crank turns and time in 1/1024 s.
    CyclingPower p = new CyclingPower();
    same("--", CyclingPower.show(p.watts));
    same(true, p.update(packet(0x20, 182, 10, 1000), 0));
    same(182, p.watts);
    same(CyclingPower.UNKNOWN, p.cadence); // One crank turn alone has no speed.
    same(true, p.update(packet(0x20, 200, 11, 1683), 667));
    same(90, p.cadence);
    same(true, p.update(packet(0x20, 200, 11, 1683), 1300)); // No new turn yet: hold.
    same(90, p.cadence);
    same(false, p.expire(2000));
    same(true, p.expire(3700));
    same(0, p.cadence);
    same(true, p.expire(4400));
    same(0, p.watts);
    p.update(packet(0x20, 150, 12, 1700), 90000); // Counter wrapped while stopped.
    same(0, p.cadence);
    p.update(packet(0x20, 150, 13, 2468), 90750);
    same(80, p.cadence);
    // Both counters wrap past 65535.
    p = new CyclingPower();
    p.update(packet(0x20, 100, 65535, 65024), 0);
    p.update(packet(0x20, 100, 1, 512), 1000);
    same(120, p.cadence);
    // A glitch is ignored, a negative reading shows as zero, a cut-short packet changes nothing.
    p.update(packet(0x20, 100, 60, 1024), 1500);
    same(120, p.cadence);
    p.update(packet(0x20, -4, 60, 1024), 1600);
    same(0, p.watts);
    same(false, p.update(new byte[] {0x20, 0, 50, 0, 1}, 1700));
    same(false, p.update(null, 1700));
    same(0, p.watts);
    // Balance, torque and wheel fields come before the crank fields.
    p = new CyclingPower();
    byte[] full = new byte[17];
    full[0] = 0x35;
    full[2] = 99;
    same(true, p.update(full, 0));
    full[13] = 1;
    full[16] = 4; // One turn in 1024 ticks.
    same(true, p.update(full, 1000));
    same(60, p.cadence);
    same(99, p.watts);
    p = new CyclingPower();
    p.update(packet(0x20, 0, 10, 1000), 0);
    p.update(packet(0x20, 0, 10, 1000), 4000); // Connected but not pedaling.
    same(0, p.cadence);
    // A meter that sends no crank data has power but no cadence.
    p = new CyclingPower();
    same(true, p.update(new byte[] {0, 0, 44, 1}, 0));
    same(300, p.watts);
    same("--", CyclingPower.show(p.cadence));
    System.out.println("Passed " + checks + " core regression checks.");
  }
}
