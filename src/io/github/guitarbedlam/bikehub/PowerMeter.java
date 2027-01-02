package io.github.guitarbedlam.bikehub;

import android.Manifest;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.os.*;
import android.provider.Settings;
import java.util.*;

/**
 * The paired Bluetooth power meter. Meters sleep until the pedals turn, so this keeps looking for
 * the saved one and connects when it wakes. Everything except GATT callbacks is on the main thread.
 */
final class PowerMeter {
  interface Listener {
    void onMeter();
  }

  interface Finder {
    void onFound(String address, String name);
  }

  static final UUID SERVICE = uuid(0x1818), MEASUREMENT = uuid(0x2A63), CONFIG = uuid(0x2902);
  // Android ignores an app that starts more than five scans in 30 seconds.
  private static final long CONNECT_TIMEOUT = 20000, RETRY = 8000;
  // Android quietly stops reporting to scans older than 30 minutes, so start a new one before.
  private static final long RESCAN = 25 * 60000;
  // Let go of a meter nobody is pedaling, in case the connection keeps it awake.
  private static final long IDLE = 10 * 60000, IDLE_PAUSE = 2 * 60000;

  private static PowerMeter instance;

  static synchronized PowerMeter get(Context c) {
    if (instance == null) instance = new PowerMeter(c.getApplicationContext());
    return instance;
  }

  private final Context context;
  private final SharedPreferences prefs;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final List<Listener> listeners = new ArrayList<>();
  private BluetoothLeScanner scanner;
  private BluetoothGatt gatt;
  private Finder finder;
  private CyclingPower reading = new CyclingPower();
  private boolean connected;
  private long activeAt;

  private final Runnable retry = this::start;
  private final Runnable rescan =
      () -> {
        stopScan();
        start();
      };
  private final Runnable timeout = () -> drop(RETRY);
  private final Runnable watch =
      new Runnable() {
        public void run() {
          if (!connected) return;
          long now = SystemClock.elapsedRealtime();
          if (reading.expire(now)) changed();
          if (now - activeAt > IDLE) drop(IDLE_PAUSE);
          else main.postDelayed(this, 1000);
        }
      };

  private final ScanCallback scan =
      new ScanCallback() {
        @Override
        public void onScanResult(int type, ScanResult r) {
          found(r);
        }

        @Override
        public void onScanFailed(int error) {
          scanner = null;
          later(RETRY * 6);
        }
      };

  private PowerMeter(Context c) {
    context = c;
    prefs = c.getSharedPreferences("meter", 0);
    IntentFilter f = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
    f.addAction(LocationManager.PROVIDERS_CHANGED_ACTION);
    c.registerReceiver(
        new BroadcastReceiver() {
          public void onReceive(Context x, Intent i) {
            // Only looking for a meter needs Location; a live connection carries on without it.
            BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
            if (a == null || !a.isEnabled()) close();
            if (problem() != null) stopScan();
            start();
            changed();
          }
        },
        f);
  }

  private static UUID uuid(int id) {
    return UUID.fromString(String.format("%08x-0000-1000-8000-00805f9b34fb", id));
  }

  boolean paired() {
    return prefs.contains("address");
  }

  String name() {
    return prefs.getString("name", "Power meter");
  }

  String state() {
    return !paired() ? "none" : connected ? "connected" : "searching";
  }

  int watts() {
    return connected ? reading.watts : CyclingPower.UNKNOWN;
  }

  int cadence() {
    return connected ? reading.cadence : CyclingPower.UNKNOWN;
  }

  /** What is stopping Bluetooth from finding a meter, or null. */
  String problem() {
    BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
    if (a == null) return "No Bluetooth on this tablet";
    if (!a.isEnabled()) return "Bluetooth is off";
    if (!permitted()) return "Location access is needed";
    if (!locationOn()) return "Location is off";
    return null;
  }

  // Android 9 only lets an app look for Bluetooth devices when it may also use location.
  boolean permitted() {
    return context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
        == PackageManager.PERMISSION_GRANTED;
  }

  boolean locationOn() {
    return Settings.Secure.getInt(
            context.getContentResolver(), Settings.Secure.LOCATION_MODE, 0)
        != Settings.Secure.LOCATION_MODE_OFF;
  }

  void add(Listener l) {
    if (!listeners.contains(l)) listeners.add(l);
  }

  void remove(Listener l) {
    listeners.remove(l);
  }

  private void changed() {
    for (Listener l : new ArrayList<>(listeners)) l.onMeter();
  }

  /** Reports every power meter nearby until called with null. */
  void find(Finder f) {
    if (f == null && finder == null) return;
    finder = f;
    stopScan();
    start();
  }

  void pair(String address, String name) {
    close();
    prefs.edit().putString("address", address).putString("name", name).apply();
    finder = null;
    stopScan();
    start();
    changed();
  }

  void forget() {
    prefs.edit().clear().apply();
    close();
    stopScan();
    main.removeCallbacks(retry);
    changed();
  }

  /** Starts looking, if there is something to look for. Safe to call at any time. */
  void start() {
    main.removeCallbacks(retry);
    boolean wanted = finder != null || (paired() && gatt == null);
    if (!wanted || scanner != null || problem() != null) return;
    BluetoothLeScanner s = BluetoothAdapter.getDefaultAdapter().getBluetoothLeScanner();
    if (s == null) {
      later(RETRY);
      return;
    }
    // Low power leaves the radio to Wi-Fi, which is busy streaming.
    int mode =
        finder != null ? ScanSettings.SCAN_MODE_LOW_LATENCY : ScanSettings.SCAN_MODE_LOW_POWER;
    try {
      scanner = s;
      s.startScan(null, new ScanSettings.Builder().setScanMode(mode).build(), scan);
      main.postDelayed(rescan, RESCAN);
    } catch (RuntimeException e) {
      scanner = null;
      later(RETRY * 6);
    }
  }

  private void later(long delay) {
    main.removeCallbacks(retry);
    main.postDelayed(retry, delay);
  }

  private void stopScan() {
    main.removeCallbacks(rescan);
    BluetoothLeScanner s = scanner;
    scanner = null;
    if (s == null) return;
    try {
      s.stopScan(scan);
    } catch (RuntimeException ignored) {
      // Bluetooth was switched off, which ends the scan anyway.
    }
  }

  private void found(ScanResult r) {
    if (scanner == null) return;
    ScanRecord record = r.getScanRecord();
    BluetoothDevice device = r.getDevice();
    String name = record == null ? null : record.getDeviceName();
    if (finder != null) {
      List<ParcelUuid> services = record == null ? null : record.getServiceUuids();
      if ((services != null && services.contains(new ParcelUuid(SERVICE)))
          || (name != null && name.toLowerCase(Locale.ROOT).startsWith("stages")))
        finder.onFound(device.getAddress(), name == null ? device.getAddress() : name);
      return;
    }
    if (!device.getAddress().equals(prefs.getString("address", null))) return;
    // Connecting right after a sighting matters: Android then knows the address type.
    stopScan();
    gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE);
    if (gatt == null) later(RETRY);
    else main.postDelayed(timeout, CONNECT_TIMEOUT);
  }

  private void close() {
    main.removeCallbacks(timeout);
    main.removeCallbacks(watch);
    connected = false;
    BluetoothGatt g = gatt;
    gatt = null;
    if (g == null) return;
    g.disconnect();
    g.close();
  }

  private void drop(long delay) {
    close();
    later(delay);
    changed();
  }

  private final BluetoothGattCallback callback =
      new BluetoothGattCallback() {
        /** Runs on the main thread, and only for the connection still in use. */
        private void on(BluetoothGatt g, Runnable r) {
          main.post(
              () -> {
                if (g == gatt) r.run();
              });
        }

        @Override
        public void onConnectionStateChange(BluetoothGatt g, int status, int state) {
          on(
              g,
              () -> {
                boolean up =
                    status == BluetoothGatt.GATT_SUCCESS && state == BluetoothProfile.STATE_CONNECTED;
                if (!up || !g.discoverServices()) drop(RETRY);
              });
        }

        @Override
        public void onServicesDiscovered(BluetoothGatt g, int status) {
          on(
              g,
              () -> {
                if (!subscribe(g)) drop(RETRY);
              });
        }

        @Override
        public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int status) {
          on(
              g,
              () -> {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                  drop(RETRY);
                  return;
                }
                main.removeCallbacks(timeout);
                reading = new CyclingPower();
                connected = true;
                activeAt = SystemClock.elapsedRealtime();
                main.post(watch);
                changed();
              });
        }

        @Override
        public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c) {
          byte[] data = c.getValue(); // Copy the reference now; the next packet replaces it.
          on(
              g,
              () -> {
                long now = SystemClock.elapsedRealtime();
                if (!connected || !reading.update(data, now)) return;
                if (reading.watts > 0 || reading.cadence > 0) activeAt = now;
                changed();
              });
        }
      };

  private static boolean subscribe(BluetoothGatt g) {
    BluetoothGattService s = g.getService(SERVICE);
    BluetoothGattCharacteristic c = s == null ? null : s.getCharacteristic(MEASUREMENT);
    BluetoothGattDescriptor d = c == null ? null : c.getDescriptor(CONFIG);
    return d != null
        && g.setCharacteristicNotification(c, true)
        && d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
        && g.writeDescriptor(d);
  }
}
