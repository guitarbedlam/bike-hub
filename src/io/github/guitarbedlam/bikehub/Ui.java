package io.github.guitarbedlam.bikehub;

import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

final class Ui {
  static final int WHITE = 0xFFFFFFFF,
      MUTED = 0xFFE6DDD8,
      INK = 0xFF2A1E18,
      // Dark glass over the photo or a video, a key on top of it, and the one solid key.
      GLASS = 0xA32C1E18,
      BAR_GLASS = 0xB81C1614,
      KEY = 0x33FFFFFF,
      SOLID = 0xF0FFFFFF;

  static int dp(Context c, float n) {
    return Math.round(n * c.getResources().getDisplayMetrics().density);
  }

  /**
   * A pane of glass: a see-through fill, light falling from above and a bright rim. It is drawn
   * plainly rather than blurred, because Android 9 can't blur what is behind a window.
   */
  static class Glass extends Drawable {
    final int fill, rim;
    final float radius, line;
    final RectF box = new RectF();
    final Paint body = new Paint(3), sheen = new Paint(3), edge = new Paint(3);

    Glass(Context c, int fill, float radius, int rim) {
      this.fill = fill;
      this.rim = rim;
      this.radius = radius;
      line = Math.max(2, dp(c, 1.25f));
      body.setColor(fill);
      edge.setStyle(Paint.Style.STROKE);
      edge.setStrokeWidth(line);
    }

    @Override
    protected void onBoundsChange(Rect b) {
      box.set(b);
      box.inset(line / 2, line / 2);
      sheen.setShader(
          new LinearGradient(
              0,
              b.top,
              0,
              b.bottom,
              new int[] {0x38FFFFFF, 0x05FFFFFF, 0x18FFFFFF},
              new float[] {0, .5f, 1},
              Shader.TileMode.CLAMP));
      edge.setShader(
          rim != 0
              ? null
              : new LinearGradient(
                  b.left,
                  b.top,
                  b.right,
                  b.bottom,
                  new int[] {0xF2FFFFFF, 0x4DFFFFFF, 0x4DFFFFFF, 0xB3FFFFFF},
                  new float[] {0, .35f, .65f, 1},
                  Shader.TileMode.CLAMP));
      if (rim != 0) edge.setColor(rim);
    }

    @Override
    public void draw(Canvas c) {
      float r = Math.min(radius, box.height() / 2);
      c.drawRoundRect(box, r, r, body);
      c.drawRoundRect(box, r, r, sheen);
      c.drawRoundRect(box, r, r, edge);
    }

    @Override
    public void getOutline(Outline o) {
      o.setRoundRect(getBounds(), Math.min(radius, getBounds().height() / 2f));
      o.setAlpha(0); // A shadow would show through the glass.
    }

    @Override
    public void setAlpha(int a) {}

    @Override
    public void setColorFilter(ColorFilter f) {}

    @Override
    public int getOpacity() {
      return PixelFormat.TRANSLUCENT;
    }
  }

  static Drawable glass(Context c, int fill, float radius) {
    return new Glass(c, fill, radius, 0);
  }

  /** A pressable capsule of glass. */
  static void key(View v, int fill) {
    Context c = v.getContext();
    StateListDrawable states = new StateListDrawable();
    states.addState(
        new int[] {android.R.attr.state_focused}, new Glass(c, fill, dp(c, 200), 0xFFFFFFFF));
    states.addState(new int[] {}, glass(c, fill, dp(c, 200)));
    v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), states, null));
  }

  static void startPause(TextView v, boolean running) {
    String label = running ? "Pause" : "Start";
    if (label.contentEquals(v.getText()) && v.getTag() != null) return;
    v.setText(label);
    v.setTag(label);
    v.setTextColor(INK);
    key(v, SOLID);
  }

  static Drawable icon(Context c, String name) {
    return c.getDrawable(c.getResources().getIdentifier(name, "drawable", c.getPackageName()))
        .mutate();
  }

  static TextView text(Context c, String s, int size, int color) {
    TextView v = new TextView(c);
    v.setText(s);
    v.setTextSize(size);
    v.setTextColor(color);
    v.setFontFeatureSettings("kern");
    return v;
  }

  /**
   * Shows the time at once. A TextClock stays empty until it is on screen, so anything measured
   * before then, such as the ride bar's window, would leave no room for it.
   */
  static void showTime(TextClock clock) {
    boolean day = android.text.format.DateFormat.is24HourFormat(clock.getContext());
    clock.setText(
        android.text.format.DateFormat.format(
            day ? clock.getFormat24Hour() : clock.getFormat12Hour(), System.currentTimeMillis()));
  }

  static void feedback(View v) {
    v.setFocusable(true);
    v.setClickable(true);
    v.setOnFocusChangeListener(
        (w, f) ->
            w.animate().scaleX(f ? 1.035f : 1).scaleY(f ? 1.035f : 1).setDuration(160).start());
    v.setOnTouchListener(
        (w, e) -> {
          if (e.getActionMasked() == MotionEvent.ACTION_DOWN)
            w.animate().scaleX(.97f).scaleY(.97f).setDuration(90).start();
          if (e.getActionMasked() == MotionEvent.ACTION_UP
              || e.getActionMasked() == MotionEvent.ACTION_CANCEL)
            w.animate()
                .scaleX(w.hasFocus() ? 1.035f : 1)
                .scaleY(w.hasFocus() ? 1.035f : 1)
                .setDuration(160)
                .start();
          return false;
        });
  }

  static TextView button(Context c, String label, Runnable action) {
    TextView v = text(c, label, 17, WHITE);
    v.setTypeface(Typeface.create("sans-serif-medium", 0));
    v.setGravity(Gravity.CENTER);
    v.setPadding(dp(c, 22), 0, dp(c, 22), 0);
    v.setMinHeight(dp(c, 54));
    key(v, KEY);
    feedback(v);
    v.setOnClickListener(w -> action.run());
    return v;
  }

  static LinearLayout column(Context c) {
    LinearLayout l = new LinearLayout(c);
    l.setOrientation(LinearLayout.VERTICAL);
    return l;
  }

  /** The start page's photo, filling the screen and shaded so white text stays readable. */
  static class Backdrop extends ImageView {
    Backdrop(Context c) {
      super(c);
      setImageDrawable(icon(c, "background"));
      setScaleType(ScaleType.CENTER_CROP);
      setForeground(
          new GradientDrawable(
              GradientDrawable.Orientation.TOP_BOTTOM,
              new int[] {0x6B140C08, 0x14140C08, 0x4D140C08}));
      setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
  }

  /** A thick Control Center style slider. SeekBar still handles touch, keys and accessibility. */
  static class Slider extends SeekBar {
    final Paint p = new Paint(3);
    final Path clip = new Path();
    final Drawable speaker;

    Slider(Context c) {
      super(c);
      setThumb(null);
      setPadding(0, 0, 0, 0);
      setBackground(null);
      speaker = icon(c, "ic_volume");
      speaker.setTint(0xFF3A3F49);
    }

    @Override
    protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight(), r = h / 2;
      clip.reset();
      clip.addRoundRect(new RectF(0, 0, w, h), r, r, Path.Direction.CW);
      c.save();
      c.clipPath(clip);
      c.drawColor(0x2EFFFFFF);
      p.setColor(0xFFF5F5F7);
      // The fill never gets narrower than its round end, which holds the speaker.
      float end = h + (w - h) * getProgress() / Math.max(1, getMax());
      c.drawRoundRect(new RectF(0, 0, end, h), r, r, p);
      c.restore();
      int size = Math.round(h * .5f), pad = Math.round(h * .25f);
      speaker.setBounds(pad, pad, pad + size, pad + size);
      speaker.draw(c);
    }
  }

  static class Card extends View {
    final AppCatalog.App app;
    Drawable icon;

    Card(Context c, AppCatalog.App a) {
      super(c);
      app = a;
      icon = a.info.loadIcon(c.getPackageManager()).mutate();
      setContentDescription(a.name);
      setFocusable(true);
      setClickable(true);
      setFocusable(false);
      setOnTouchListener(
          (v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN)
              animate().scaleX(.975f).scaleY(.975f).setDuration(90).start();
            if (e.getActionMasked() == MotionEvent.ACTION_UP
                || e.getActionMasked() == MotionEvent.ACTION_CANCEL)
              animate().scaleX(1).scaleY(1).setDuration(160).start();
            return false;
          });
    }

    @Override
    protected void onDraw(Canvas c) {
      int w = getWidth(), h = getHeight();
      Drawable pane = glass(getContext(), isPressed() ? 0x66FFFFFF : KEY, h * .27f);
      pane.setBounds(0, 0, w, h);
      pane.draw(c);
      int size = (int) Math.min(h * .6f, w * .6f);
      int left = (w - size) / 2, top = (h - size) / 2;
      icon.setBounds(left, top, left + size, top + size);
      icon.draw(c);
    }
  }
}
