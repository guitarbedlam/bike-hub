package io.github.guitarbedlam.bikehub;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.TextView;

/** Live watts and cadence for the ride bar. Listens to the meter only while on screen. */
final class MeterView extends TextView {
  private final PowerMeter.Listener listener = this::draw;

  MeterView(Context c) {
    super(c);
    setTextSize(23);
    setTextColor(Ui.WHITE);
    setFontFeatureSettings("tnum");
    setTypeface(Typeface.create("sans-serif-medium", 0));
    setGravity(Gravity.CENTER);
    setMaxLines(1);
    setPadding(Ui.dp(c, 8), 0, Ui.dp(c, 10), 0);
    // Room for the widest reading, because the bar's window is sized only once.
    show("0000", "000");
    measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
    setMinWidth(getMeasuredWidth());
    draw();
  }

  private void show(String watts, String cadence) {
    setText(watts + " W   " + cadence + " rpm");
  }

  private void draw() {
    PowerMeter m = PowerMeter.get(getContext());
    show(CyclingPower.show(m.watts()), CyclingPower.show(m.cadence()));
  }

  @Override
  protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    PowerMeter.get(getContext()).add(listener);
    draw();
  }

  @Override
  protected void onDetachedFromWindow() {
    PowerMeter.get(getContext()).remove(listener);
    super.onDetachedFromWindow();
  }
}
