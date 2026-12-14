package com.local.bravialauncher;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

/** Bravia Bing Screensaver: full-screen Bing Picture of the Day with a minimal clock and credit. */
public class BingDreamService extends DreamService implements BingWallpaper.Listener {
  final Handler h = new Handler(Looper.getMainLooper());
  FrameLayout root;
  ImageView photo;
  View fallback;
  TextView title, credit;
  int shiftStep = 0;

  static final float[][] SHIFTS = {{0, 0}, {6, 3}, {3, 6}, {-3, 4}, {-6, -2}, {2, -5}, {5, -3}, {-4, -6}};

  final Runnable shiftTick = new Runnable() {
    @Override public void run() {
      shiftStep = (shiftStep + 1) % SHIFTS.length;
      applyShift();
      h.postDelayed(this, 60_000);
    }
  };

  final Runnable refreshTick = new Runnable() {
    @Override public void run() {
      BingWallpaper.refreshIfNeeded(BingDreamService.this);
      h.postDelayed(this, 30L * 60 * 1000);
    }
  };

  @Override public void onAttachedToWindow() {
    super.onAttachedToWindow();
    setInteractive(false);
    setFullscreen(true);
    setScreenBright(true);

    root = new FrameLayout(this);
    root.setBackgroundColor(Color.BLACK);
    root.setClipChildren(false);

    fallback = new View(this);
    int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
    fallback.setBackground(Ui.background(hour, -1));
    root.addView(fallback, new FrameLayout.LayoutParams(-1, -1));

    photo = new ImageView(this);
    photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
    // Slightly oversized so the slow burn-in shift never reveals an edge.
    int over = Ui.dp(this, 12);
    FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(-1, -1);
    plp.setMargins(-over, -over, -over, -over);
    root.addView(photo, plp);

    // Gentle bottom vignette for the text only.
    View vignette = new View(this);
    vignette.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
        new int[]{0xB3000000, 0x66000000, 0x00000000}));
    root.addView(vignette, new FrameLayout.LayoutParams(-1, Ui.dp(this, 220), Gravity.BOTTOM));

    LinearLayout info = new LinearLayout(this);
    info.setOrientation(LinearLayout.HORIZONTAL);
    info.setGravity(Gravity.BOTTOM);
    int m = Ui.dp(this, 48);
    info.setPadding(m, 0, m, Ui.dp(this, 36));

    LinearLayout clockCol = new LinearLayout(this);
    clockCol.setOrientation(LinearLayout.VERTICAL);
    TextClock clock = new TextClock(this);
    clock.setFormat12Hour("h:mm a");
    clock.setFormat24Hour("H:mm");
    clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 44);
    clock.setTextColor(0xFFFFFFFF);
    clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
    clock.setIncludeFontPadding(false);
    clock.setShadowLayer(6, 0, 2, 0x99000000);
    clockCol.addView(clock);
    TextClock date = new TextClock(this);
    date.setFormat12Hour("EEEE, MMMM d");
    date.setFormat24Hour("EEEE, MMMM d");
    date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
    date.setTextColor(0xE6FFFFFF);
    date.setShadowLayer(4, 0, 1, 0x99000000);
    clockCol.addView(date);
    info.addView(clockCol, new LinearLayout.LayoutParams(0, -2, 1f));

    LinearLayout creditCol = new LinearLayout(this);
    creditCol.setOrientation(LinearLayout.VERTICAL);
    creditCol.setGravity(Gravity.END);
    title = text(20, 0xFFFFFFFF, "sans-serif-medium");
    credit = text(13, 0xCCFFFFFF, "sans-serif");
    creditCol.addView(title);
    creditCol.addView(credit);
    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -2, 1.4f);
    clp.leftMargin = Ui.dp(this, 24);
    info.addView(creditCol, clp);

    root.addView(info, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
    setContentView(root);
  }

  TextView text(float sp, int color, String face) {
    TextView t = new TextView(this);
    t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
    t.setTextColor(color);
    t.setTypeface(Typeface.create(face, Typeface.NORMAL));
    t.setSingleLine(true);
    t.setEllipsize(TextUtils.TruncateAt.END);
    t.setGravity(Gravity.END);
    t.setShadowLayer(5, 0, 1, 0x99000000);
    return t;
  }

  void applyShift() {
    if (root == null) return;
    float dx = Ui.dp(this, SHIFTS[shiftStep][0]), dy = Ui.dp(this, SHIFTS[shiftStep][1]);
    root.animate().translationX(dx).translationY(dy).setDuration(4000).start();
  }

  void showPhoto() {
    Bitmap bm = BingWallpaper.loadCached(this);
    if (bm != null) {
      photo.setImageBitmap(bm);
      photo.setVisibility(View.VISIBLE);
    } else {
      photo.setVisibility(View.GONE);
    }
    title.setText(BingWallpaper.title(this));
    credit.setText(shortCredit(BingWallpaper.copyright(this)));
  }

  /** "Icelandic horses at sunset (\u00A9 Jude Limage/Getty Images)" stays as-is; trims overly long credits. */
  static String shortCredit(String c) {
    if (c == null) return "";
    return c.length() > 110 ? c.substring(0, 107) + "\u2026" : c;
  }

  @Override public void onDreamingStarted() {
    super.onDreamingStarted();
    BingWallpaper.addListener(this);
    showPhoto();
    BingWallpaper.refreshIfNeeded(this);
    h.removeCallbacks(shiftTick);
    h.removeCallbacks(refreshTick);
    h.postDelayed(shiftTick, 60_000);
    h.postDelayed(refreshTick, 30L * 60 * 1000);
  }

  @Override public void onDreamingStopped() {
    super.onDreamingStopped();
    BingWallpaper.removeListener(this);
    h.removeCallbacks(shiftTick);
    h.removeCallbacks(refreshTick);
  }

  @Override public void onBingUpdated() { showPhoto(); }
}
