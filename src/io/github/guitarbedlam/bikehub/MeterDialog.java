package io.github.guitarbedlam.bikehub;

import android.Manifest;
import android.app.Dialog;
import android.bluetooth.BluetoothAdapter;
import android.content.Intent;
import android.graphics.Typeface;
import android.provider.Settings;
import android.view.Window;
import android.widget.*;
import java.util.*;

/** Finds, pairs and forgets the power meter. */
final class MeterDialog {
  private final Home home;
  private final PowerMeter meter;
  private final Dialog dialog;
  private final TextView detail;
  private final LinearLayout list;
  private final Set<String> seen = new HashSet<>();
  private final PowerMeter.Listener listener = this::refresh;
  private String shown;

  static void show(Home home) {
    new MeterDialog(home).open();
  }

  private MeterDialog(Home home) {
    this.home = home;
    meter = PowerMeter.get(home);
    dialog = new Dialog(home);
    LinearLayout content = Ui.column(home);
    int pad = Ui.dp(home, 30);
    content.setPadding(pad, pad, pad, pad);
    content.setBackground(Ui.glass(home, 0xF53A2B24, Ui.dp(home, 32)));
    TextView heading = Ui.text(home, "Power meter", 28, Ui.WHITE);
    heading.setTypeface(Typeface.create("sans-serif-medium", 0));
    content.addView(heading);
    detail = Ui.text(home, "", 17, Ui.MUTED);
    detail.setPadding(0, Ui.dp(home, 10), 0, Ui.dp(home, 10));
    content.addView(detail);
    ScrollView scroll = new ScrollView(home);
    list = Ui.column(home);
    scroll.addView(list);
    content.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    content.addView(
        Ui.button(home, "Done", dialog::dismiss),
        new LinearLayout.LayoutParams(-1, Ui.dp(home, 54)));
    dialog.setContentView(content);
    dialog.setOnDismissListener(
        d -> {
          meter.remove(listener);
          meter.find(null);
        });
  }

  private void open() {
    Window w = dialog.getWindow();
    if (w != null) w.setBackgroundDrawableResource(android.R.color.transparent);
    dialog.show();
    if (w != null) w.setLayout(Ui.dp(home, 580), Ui.dp(home, 420));
    meter.add(listener);
    refresh();
  }

  private void button(String label, Runnable action) {
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Ui.dp(home, 58));
    p.topMargin = Ui.dp(home, 10);
    list.addView(Ui.button(home, label, action), p);
  }

  /** Redraws when the situation changes, and leaves the list alone when only readings do. */
  private void refresh() {
    String problem = meter.problem();
    if (meter.paired())
      detail.setText(
          "connected".equals(meter.state())
              ? "Connected. "
                  + CyclingPower.show(meter.watts())
                  + " W, "
                  + CyclingPower.show(meter.cadence())
                  + " rpm"
              : problem != null ? problem + "." : "Turn the pedals to wake it.");
    String now = meter.paired() + "|" + problem;
    if (now.equals(shown)) return;
    shown = now;
    list.removeAllViews();
    seen.clear();
    if (problem != null) {
      if (!meter.paired()) detail.setText(problem + ".");
      fix();
    }
    if (meter.paired()) {
      button("Forget " + meter.name(), meter::forget);
      return;
    }
    if (problem != null) return;
    detail.setText(
        "Turn the pedals, then tap your meter when it appears. Its name includes the ANT number on"
            + " its label. If it never appears, another app or phone may be using it.");
    meter.find(
        (address, name) -> {
          if (seen.add(address)) button(name, () -> meter.pair(address, name));
        });
  }

  private void fix() {
    BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
    if (a == null) return;
    if (!a.isEnabled()) button("Turn on Bluetooth", a::enable);
    else if (!meter.permitted()) {
      detail.setText(
          "Android only lets apps look for Bluetooth devices with location access. Bike Hub"
              + " doesn't read or store your location.");
      button(
          "Allow",
          () -> {
            dialog.dismiss();
            home.requestPermissions(
                new String[] {Manifest.permission.ACCESS_COARSE_LOCATION}, Home.METER_PERMISSION);
          });
    } else
      button(
          "Turn on Location",
          () -> home.open(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
  }
}
