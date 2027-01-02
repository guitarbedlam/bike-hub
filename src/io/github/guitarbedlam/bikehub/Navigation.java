package io.github.guitarbedlam.bikehub;

import android.accessibilityservice.AccessibilityService;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.*;

public class Navigation extends AccessibilityService {
  static Navigation live;
  WindowManager wm;
  View overlay;
  WindowManager.LayoutParams layout;
  boolean tray = false, homeVisible = false;
  Handler handler = new Handler(Looper.getMainLooper());
  Runnable timeout = () -> dismissTray();
  TextView elapsed, toggle;
  final RideClock.Listener rideListener = state -> updateRide(state);
  final Runnable tick =
      new Runnable() {
        public void run() {
          if (overlay == null || elapsed == null) return;
          updateRide(RideClock.get(Navigation.this).state());
          handler.postDelayed(this, 500);
        }
      };

  int dp(float n) {
    return Ui.dp(this, n);
  }

  SharedPreferences prefs() {
    return getSharedPreferences("home", 0);
  }

  static void home(boolean visible) {
    if (live != null) {
      live.homeVisible = visible;
      if (visible) {
        live.removeOverlay();
      } else if (!live.tray) live.showTab();
    }
  }

  static void refresh() {
    if (live != null) {
      live.removeOverlay();
      if (!live.homeVisible) live.showTab();
    }
  }

  @Override
  protected void onServiceConnected() {
    live = this;
    wm = (WindowManager) getSystemService(WINDOW_SERVICE);
    homeVisible = Home.visible;
    PowerMeter.get(this).start();
    if (!homeVisible) showTab();
    sendBroadcast(new Intent("io.github.guitarbedlam.bikehub.NAVIGATION_STATE").setPackage(getPackageName()));
  }

  Point screen() {
    Point p = new Point();
    wm.getDefaultDisplay().getRealSize(p);
    return p;
  }

  void removeOverlay() {
    handler.removeCallbacks(timeout);
    handler.removeCallbacks(tick);
    RideClock.get(this).remove(rideListener);
    elapsed = null;
    toggle = null;
    if (overlay != null) {
      wm.removeView(overlay);
      overlay = null;
    }
    tray = false;
  }

  WindowManager.LayoutParams params(int w, int h) {
    WindowManager.LayoutParams p =
        new WindowManager.LayoutParams(
            w,
            h,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT);
    p.gravity = Gravity.TOP | Gravity.LEFT;
    return p;
  }

  void goHome() {
    removeOverlay();
    startActivity(
        new Intent(this, Home.class)
            .putExtra("favorites", true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
  }

  void showTab() {
    removeOverlay();
    if (homeVisible) return;
    Point bounds = screen();
    LinearLayout bar = buildBar();
    View grip = bar.getChildAt(0);
    placeBar(bar, bounds);
    grip.setOnTouchListener(
        new View.OnTouchListener() {
          float downX, downY;
          int startX, startY;
          boolean moved, held;
          Runnable hold =
              () -> {
                if (overlay != bar) return;
                held = true;
                showTray();
              };

          public boolean onTouch(View v, MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
              downX = e.getRawX();
              downY = e.getRawY();
              startX = layout.x;
              startY = layout.y;
              moved = false;
              held = false;
              handler.postDelayed(hold, ViewConfiguration.getLongPressTimeout());
              return true;
            }
            if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
              if (held || overlay != bar) return true;
              float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
              if (Math.hypot(dx, dy)
                  > ViewConfiguration.get(Navigation.this).getScaledTouchSlop()) {
                moved = true;
                handler.removeCallbacks(hold);
              }
              if (moved) {
                layout.x = clamp(startX + Math.round(dx), 0, bounds.x - layout.width);
                layout.y =
                    clamp(startY + Math.round(dy), dp(16), bounds.y - layout.height - dp(16));
                wm.updateViewLayout(overlay, layout);
              }
              return true;
            }
            if (e.getActionMasked() == MotionEvent.ACTION_UP
                || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
              handler.removeCallbacks(hold);
              if (held || overlay != bar) return true;
              if (moved) {
                boolean right = NavGeometry.edgeX(bounds.x, layout.width, layout.x) > 0;
                layout.x =
                    clamp(right ? bounds.x - layout.width - dp(16) : dp(16), 0, bounds.x - layout.width);
                wm.updateViewLayout(overlay, layout);
                prefs()
                    .edit()
                    .putBoolean("tab_right", right)
                    .putFloat("tab_y", (float) layout.y / bounds.y)
                    .apply();
              } else if (e.getActionMasked() == MotionEvent.ACTION_UP) v.performClick();
              return true;
            }
            return true;
          }
        });
    overlay = bar;
    wm.addView(bar, layout);
    startTicking();
    bar.setAlpha(0);
    bar.animate().alpha(1).setDuration(160).start();
  }

  /** The Home grip, clock and stopwatch. The grip is the first child. */
  LinearLayout buildBar() {
    LinearLayout bar = new LinearLayout(this);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setPadding(dp(8), dp(8), dp(8), dp(8));
    bar.setBackground(Ui.glass(this, Ui.BAR_GLASS, dp(34)));
    // The grip drags the bar, taps go Home, and a hold opens the controls tray.
    TextView grip = Ui.text(this, "Home", 16, Ui.WHITE);
    grip.setTypeface(Typeface.create("sans-serif-medium", 0));
    grip.setGravity(Gravity.CENTER);
    grip.setPadding(dp(14), 0, dp(18), 0);
    Drawable house = Ui.icon(this, "ic_home");
    house.setBounds(0, 0, dp(24), dp(24));
    grip.setCompoundDrawables(house, null, null, null);
    grip.setCompoundDrawablePadding(dp(8));
    Ui.key(grip, Ui.KEY);
    grip.setContentDescription("Home. Hold for controls. Drag to move.");
    grip.setFocusable(true);
    grip.setClickable(true);
    grip.setLongClickable(true);
    grip.setOnClickListener(v -> goHome());
    bar.addView(grip, new LinearLayout.LayoutParams(-2, dp(48)));
    TextClock clock = new TextClock(this);
    clock.setFormat12Hour("h:mm");
    clock.setFormat24Hour("HH:mm");
    clock.setTextSize(23);
    clock.setTextColor(Ui.WHITE);
    clock.setTypeface(Typeface.create("sans-serif-medium", 0));
    clock.setPadding(dp(16), 0, dp(14), 0);
    clock.setGravity(Gravity.CENTER);
    clock.setText("00:00"); // Room for the widest time, so 9:59 turning 10:00 still fits.
    clock.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
    clock.setMinWidth(clock.getMeasuredWidth());
    bar.addView(clock);
    Ui.showTime(clock);
    View divider = new View(this);
    divider.setBackgroundColor(0x47FFFFFF);
    bar.addView(divider, new LinearLayout.LayoutParams(Math.max(1, dp(1)), dp(28)));
    elapsed = Ui.text(this, "0:00:00", 23, Ui.WHITE);
    elapsed.setFontFeatureSettings("tnum");
    elapsed.setTypeface(Typeface.create("sans-serif-medium", 0));
    elapsed.setGravity(Gravity.CENTER);
    elapsed.setPadding(dp(14), 0, dp(10), 0);
    elapsed.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
    elapsed.setMinWidth(elapsed.getMeasuredWidth());
    bar.addView(elapsed);
    if (PowerMeter.get(this).paired()) bar.addView(new MeterView(this));
    toggle = pillButton("Pause", () -> RideClock.get(this).toggle());
    toggle.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
    toggle.setMinWidth(toggle.getMeasuredWidth());
    bar.addView(toggle, pillParams());
    bar.addView(pillButton("Reset", () -> RideClock.get(this).reset()), pillParams());
    updateRide(RideClock.get(this).state());
    return bar;
  }

  /** Sizes the bar's window and puts it back where the rider left it. */
  void placeBar(View bar, Point bounds) {
    bar.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
    layout = params(bar.getMeasuredWidth(), bar.getMeasuredHeight());
    layout.x = prefs().getBoolean("tab_right", true) ? bounds.x - layout.width - dp(16) : dp(16);
    layout.x = clamp(layout.x, 0, bounds.x - layout.width);
    layout.y =
        NavGeometry.restoreY(
            prefs().getFloat("tab_y", .03f), bounds.y, layout.height, dp(16), dp(16));
    layout.setTitle("Bike Hub ride bar");
  }

  void startTicking() {
    RideClock.get(this).add(rideListener);
    handler.removeCallbacks(tick);
    handler.post(tick);
  }

  TextView pillButton(String label, Runnable action) {
    TextView b = Ui.button(this, label, action);
    b.setTextSize(15);
    b.setTextColor(Ui.WHITE);
    Ui.key(b, Ui.KEY);
    b.setMinHeight(dp(48));
    b.setPadding(dp(16), 0, dp(16), 0);
    return b;
  }

  LinearLayout.LayoutParams pillParams() {
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(48));
    p.leftMargin = dp(6);
    return p;
  }

  void updateRide(Stopwatch state) {
    if (elapsed == null || toggle == null) return;
    elapsed.setText(Stopwatch.format(state.elapsed(RideClock.now())));
    Ui.startPause(toggle, state.running);
  }

  int clamp(int n, int low, int high) {
    return NavGeometry.clamp(n, low, high);
  }

  void showTray() {
    removeOverlay();
    tray = true;
    FrameLayout scrim = new FrameLayout(this);
    scrim.setBackgroundColor(0x59000000);
    scrim.setContentDescription("Controls. Tap outside to close.");
    scrim.setOnClickListener(v -> dismissTray());
    Point bounds = screen();
    LinearLayout panel = buildPanel();
    int width = Math.min(dp(400), bounds.x - dp(32));
    panel.measure(
        View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.UNSPECIFIED);
    int height = panel.getMeasuredHeight();
    boolean right = prefs().getBoolean("tab_right", true);
    int x = right ? bounds.x - width - dp(16) : dp(16), y = dp(16);
    if (!homeVisible) {
      // The clock and stopwatch stay in view while the controls are open.
      View bar = buildBar();
      placeBar(bar, bounds);
      FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(layout.width, layout.height);
      bp.leftMargin = layout.x;
      bp.topMargin = layout.y;
      bar.setOnClickListener(v -> scheduleDismiss());
      scrim.addView(bar, bp);
      y = NavGeometry.besideY(bounds.y, layout.y, layout.height, height, dp(12), dp(16));
      // No room above or below: sit next to the bar instead of over it.
      if (NavGeometry.overlaps(y, height, layout.y, layout.height))
        x = clamp(right ? layout.x - width - dp(12) : layout.x + layout.width + dp(12), 0, bounds.x - width);
    }
    FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(width, -2);
    pp.leftMargin = x;
    pp.topMargin = y;
    scrim.addView(panel, pp);
    scrim.setOnTouchListener(
        (v, e) -> {
          scheduleDismiss();
          return false;
        });
    layout = params(-1, -1);
    layout.setTitle("Bike Hub controls");
    overlay = scrim;
    wm.addView(scrim, layout);
    scrim.setAlpha(0);
    scrim.animate().alpha(1).setDuration(180).start();
    if (elapsed != null) startTicking();
    scheduleDismiss();
  }

  LinearLayout buildPanel() {
    LinearLayout panel = Ui.column(this);
    panel.setPadding(dp(16), dp(16), dp(16), dp(16));
    panel.setBackground(Ui.glass(this, Ui.BAR_GLASS, dp(44)));
    panel.setOnClickListener(v -> scheduleDismiss());
    LinearLayout first = new LinearLayout(this), second = new LinearLayout(this);
    panel.addView(first);
    panel.addView(second);
    control(first, "Back", "ic_back", 0x3DFFFFFF, () -> global(GLOBAL_ACTION_BACK));
    control(first, "Home", "ic_home", 0x3DFFFFFF, () -> goHome());
    control(second, "Apps", "ic_apps", 0x3DFFFFFF, () -> global(GLOBAL_ACTION_RECENTS));
    control(
        second,
        "Settings",
        "ic_settings",
        0x3DFFFFFF,
        () -> {
          dismissTray();
          startActivity(
              new Intent(android.provider.Settings.ACTION_SETTINGS)
                  .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        });
    LinearLayout sound = Ui.column(this);
    sound.setPadding(dp(16), dp(14), dp(16), dp(16));
    sound.setBackground(Ui.glass(this, 0x24FFFFFF, dp(30)));
    LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
    sp.setMargins(dp(5), dp(5), dp(5), dp(5));
    panel.addView(sound, sp);
    AudioManager audio = (AudioManager) getSystemService(AUDIO_SERVICE);
    TextView label = Ui.text(this, "Volume", 17, Ui.WHITE);
    label.setTypeface(Typeface.create("sans-serif-medium", 0));
    sound.addView(label);
    SeekBar slider = new Ui.Slider(this);
    slider.setContentDescription("Media volume");
    slider.setMax(audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
    slider.setProgress(audio.getStreamVolume(AudioManager.STREAM_MUSIC));
    LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, dp(48));
    vp.topMargin = dp(10);
    sound.addView(slider, vp);
    slider.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          boolean tracking = false;

          public void onProgressChanged(SeekBar b, int n, boolean user) {
            if (user) {
              audio.setStreamVolume(AudioManager.STREAM_MUSIC, n, 0);
              if (!tracking) scheduleDismiss();
            }
          }

          public void onStartTrackingTouch(SeekBar b) {
            tracking = true;
            handler.removeCallbacks(timeout);
          }

          public void onStopTrackingTouch(SeekBar b) {
            tracking = false;
            scheduleDismiss();
          }
        });
    return panel;
  }

  void control(LinearLayout row, String name, String icon, int color, Runnable action) {
    LinearLayout b = new LinearLayout(this);
    b.setGravity(Gravity.CENTER_VERTICAL);
    b.setPadding(dp(10), 0, dp(10), 0);
    b.setContentDescription(name);
    Ui.key(b, 0x24FFFFFF);
    Ui.feedback(b);
    b.setOnClickListener(v -> action.run());
    ImageView badge = new ImageView(this);
    GradientDrawable circle = new GradientDrawable();
    circle.setShape(GradientDrawable.OVAL);
    circle.setColor(color);
    badge.setBackground(circle);
    badge.setImageDrawable(Ui.icon(this, icon));
    badge.setPadding(dp(10), dp(10), dp(10), dp(10));
    b.addView(badge, new LinearLayout.LayoutParams(dp(48), dp(48)));
    TextView label = Ui.text(this, name, 18, Ui.WHITE);
    label.setTypeface(Typeface.create("sans-serif-medium", 0));
    label.setPadding(dp(12), 0, 0, 0);
    label.setMaxLines(1);
    b.addView(label);
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(68), 1);
    p.setMargins(dp(5), dp(5), dp(5), dp(5));
    row.addView(b, p);
  }

  void global(int action) {
    dismissTray();
    handler.postDelayed(
        () -> {
          if (!performGlobalAction(action))
            Toast.makeText(this, "This control is unavailable right now", Toast.LENGTH_SHORT)
                .show();
        },
        80);
  }

  void scheduleDismiss() {
    handler.removeCallbacks(timeout);
    handler.postDelayed(timeout, 8000);
  }

  void dismissTray() {
    removeOverlay();
    if (!homeVisible) showTab();
  }

  @Override
  public void onAccessibilityEvent(AccessibilityEvent event) {
    /* No screen content accessed. Home visibility uses our Activity lifecycle. */
  }

  @Override
  public void onInterrupt() {}

  @Override
  public void onConfigurationChanged(android.content.res.Configuration c) {
    super.onConfigurationChanged(c);
    refresh();
  }

  @Override
  public void onDestroy() {
    handler.removeCallbacksAndMessages(null);
    removeOverlay();
    live = null;
    super.onDestroy();
  }
}
