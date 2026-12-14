package com.local.bravialauncher;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class Ui {
  static final int TEXT = 0xFFF2F5FA, MUTED = 0xFF98A2B3, DIM = 0xFF6B7585, ACCENT = 0xFF4FC3F7;

  static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

  static GradientDrawable rounded(Context c, int color, float r, float strokeDp, int strokeColor) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(color);
    g.setCornerRadius(dp(c, r));
    if (strokeDp > 0) g.setStroke(Math.max(1, dp(c, strokeDp)), strokeColor);
    return g;
  }

  static Drawable focusRing(Context c) {
    GradientDrawable glow = new GradientDrawable();
    glow.setColor(0x00000000);
    glow.setCornerRadius(dp(c, 15));
    glow.setStroke(dp(c, 5), 0x804FC3F7);
    GradientDrawable inner = rounded(c, 0xFF2A3446, 12, 2, 0xFFFFFFFF);
    LayerDrawable ld = new LayerDrawable(new Drawable[]{glow, inner});
    int i = dp(c, 3);
    ld.setLayerInset(1, i, i, i, i);
    return ld;
  }

  static Drawable background() {
    int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
    return background(hour, -1);
  }

  static Drawable background(int hour, int code) {
    // Classify weather: 0=clear, 1=cloudy/fog, 2=rain, 3=snow, 4=storm
    int w;
    if (code == 0 || code == 1) w = 0;
    else if (code >= 95) w = 4;
    else if ((code >= 71 && code <= 77) || code == 85 || code == 86) w = 3;
    else if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) w = 2;
    else w = 1; // cloudy/overcast/fog or unknown

    // Classify time of day: 0=morning(5-10), 1=day(11-16), 2=evening(17-20), 3=night(21-4)
    int t;
    if (hour >= 5 && hour <= 10) t = 0;
    else if (hour >= 11 && hour <= 16) t = 1;
    else if (hour >= 17 && hour <= 20) t = 2;
    else t = 3;

    int[][][] palettes = new int[][][]{
      // Morning
      {
        {0xFF0E1320, 0xFF1B2338, 0xFF332830}, // clear: indigo to warm dawn
        {0xFF10161F, 0xFF1C2532, 0xFF283342}, // cloudy: misty slate
        {0xFF0B121B, 0xFF132232, 0xFF1C3042}, // rain: cool rain blue
        {0xFF111824, 0xFF1D293B, 0xFF2C3B50}, // snow: frost slate
        {0xFF0B0C14, 0xFF171828, 0xFF241F36}, // storm: deep storm
      },
      // Day
      {
        {0xFF0B1526, 0xFF132844, 0xFF1E3D61}, // clear: crisp deep sky
        {0xFF111720, 0xFF1C2634, 0xFF283445}, // cloudy: cool overcast
        {0xFF0B131C, 0xFF132230, 0xFF1B3040}, // rain: moody steel blue
        {0xFF131B26, 0xFF202D3E, 0xFF2F3F54}, // snow: winter slate
        {0xFF0B0D16, 0xFF161A2B, 0xFF23223A}, // storm: thunder indigo
      },
      // Evening
      {
        {0xFF0D101D, 0xFF1F1B30, 0xFF362430}, // clear: sunset dusk plum-amber
        {0xFF0F121B, 0xFF1C1E2D, 0xFF2A2738}, // cloudy: twilight slate
        {0xFF0A1019, 0xFF131E2C, 0xFF1D2A3A}, // rain: rainy twilight
        {0xFF0E1420, 0xFF1A2334, 0xFF263348}, // snow: evening frost
        {0xFF090A12, 0xFF151524, 0xFF221C33}, // storm: dark violet
      },
      // Night
      {
        {0xFF070A12, 0xFF0E1526, 0xFF152038}, // clear: midnight navy
        {0xFF0A0D13, 0xFF121721, 0xFF1B2230}, // cloudy: quiet charcoal
        {0xFF070C14, 0xFF0E1824, 0xFF162433}, // rain: midnight rain
        {0xFF0B101A, 0xFF141E2E, 0xFF1F2C40}, // snow: moonlit frost
        {0xFF06070D, 0xFF101120, 0xFF1A182D}, // storm: near-black indigo
      },
    };
    return new GradientDrawable(GradientDrawable.Orientation.TL_BR, palettes[t][w]);
  }

  static TextView text(Context c, String s, float sp, int color, boolean light) {
    TextView t = new TextView(c);
    t.setText(s);
    t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
    t.setTextColor(color);
    t.setTypeface(Typeface.create(light ? "sans-serif-light" : "sans-serif", Typeface.NORMAL));
    t.setSingleLine(true);
    t.setEllipsize(TextUtils.TruncateAt.END);
    return t;
  }

  static TextView sectionTitle(Context c, String s) {
    TextView t = text(c, s, 15, MUTED, false);
    t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    t.setLetterSpacing(0.06f);
    return t;
  }

  /** Focusable chip (All Apps / Settings). */
  static TextView chip(final Context c, String s, final Runnable onClick) {
    final TextView t = text(c, s, 15, TEXT, false);
    t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    int ph = dp(c, 18), pv = dp(c, 9);
    t.setPadding(ph, pv, ph, pv);
    t.setGravity(Gravity.CENTER);
    t.setFocusable(true);
    t.setFocusableInTouchMode(true);
    t.setClickable(true);
    final Drawable normal = rounded(c, 0x22FFFFFF, 22, 1, 0x33FFFFFF);
    final Drawable focused = rounded(c, 0xFFFFFFFF, 22, 0, 0);
    t.setBackground(normal);
    t.setOnFocusChangeListener((v, has) -> {
      t.setBackground(has ? focused : normal);
      t.setTextColor(has ? 0xFF0B0E14 : TEXT);
      v.animate().scaleX(has ? 1.06f : 1f).scaleY(has ? 1.06f : 1f).setDuration(110).start();
    });
    t.setOnClickListener(v -> onClick.run());
    return t;
  }

  /** Card: banner (or icon) on a rounded tile, label + optional subtitle below. Sizes in px. */
  static View card(final Context c, Drawable banner, Drawable icon, String label, String sub,
                   int w, int h, final Runnable onClick) {
    final LinearLayout item = new LinearLayout(c);
    item.setOrientation(LinearLayout.VERTICAL);
    item.setFocusable(true);
    item.setFocusableInTouchMode(true);
    item.setClickable(true);
    item.setClipChildren(false);
    item.setClipToPadding(false);

    final FrameLayout box = new FrameLayout(c);
    int pad = dp(c, 5);
    box.setPadding(pad, pad, pad, pad);
    final Drawable normal = rounded(c, 0xFF1A212D, 12, 1, 0x1FFFFFFF);
    final Drawable focused = focusRing(c);
    box.setBackground(normal);

    ImageView iv = new ImageView(c);
    iv.setBackground(rounded(c, 0xFF232B3A, 9, 0, 0));
    iv.setClipToOutline(true);
    if (banner != null) {
      iv.setImageDrawable(banner);
      iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
    } else if (icon != null) {
      iv.setImageDrawable(icon);
      iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
      int ip = h / 5;
      iv.setPadding(ip, ip, ip, ip);
    }
    box.addView(iv, new FrameLayout.LayoutParams(-1, -1));
    item.addView(box, new LinearLayout.LayoutParams(w, h));

    final TextView tv = text(c, label, 14, MUTED, false);
    tv.setGravity(Gravity.CENTER_HORIZONTAL);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, -2);
    lp.topMargin = dp(c, 7);
    item.addView(tv, lp);
    if (sub != null) {
      TextView st = text(c, sub, 11, DIM, false);
      st.setGravity(Gravity.CENTER_HORIZONTAL);
      item.addView(st, new LinearLayout.LayoutParams(w, -2));
    }
    item.setOnFocusChangeListener((v, has) -> {
      box.setBackground(has ? focused : normal);
      tv.setTextColor(has ? TEXT : MUTED);
      v.setElevation(has ? dp(c, 10) : 0);
      v.animate().scaleX(has ? 1.09f : 1f).scaleY(has ? 1.09f : 1f).setDuration(120).start();
    });
    item.setOnClickListener(v -> onClick.run());
    return item;
  }

  static final class App {
    String pkg;
    String label;
    Drawable banner, icon;
    Intent launch;
  }

  static App load(Context c, String pkg) {
    PackageManager pm = c.getPackageManager();
    Intent li = pm.getLeanbackLaunchIntentForPackage(pkg);
    if (li == null) li = pm.getLaunchIntentForPackage(pkg);
    if (li == null) return null;
    App a = new App();
    a.pkg = pkg;
    a.launch = li;
    try {
      ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
      if (!ai.enabled) return null;
      a.label = String.valueOf(pm.getApplicationLabel(ai));
      a.icon = pm.getApplicationIcon(ai);
    } catch (Exception e) {
      return null;
    }
    try { a.banner = pm.getApplicationBanner(pkg); } catch (Exception ignored) { }
    if (a.banner == null && li.getComponent() != null) {
      try {
        ActivityInfo ac = pm.getActivityInfo(li.getComponent(), 0);
        a.banner = ac.loadBanner(pm);
      } catch (Exception ignored) { }
    }
    return a;
  }

  static List<App> allApps(Context c) {
    PackageManager pm = c.getPackageManager();
    Set<String> seen = new HashSet<>();
    seen.add(c.getPackageName());
    List<App> out = new ArrayList<>();
    for (String cat : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
      Intent q = new Intent(Intent.ACTION_MAIN);
      q.addCategory(cat);
      for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
        String p = ri.activityInfo.packageName;
        if (seen.contains(p)) continue;
        seen.add(p);
        App a = load(c, p);
        if (a != null) out.add(a);
      }
    }
    Collections.sort(out, (x, y) -> x.label.compareToIgnoreCase(y.label));
    return out;
  }

  static void launch(Activity act, App app) {
    try {
      Intent i = new Intent(app.launch);
      i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
      act.startActivity(i);
      act.getSharedPreferences("launches", 0).edit().putLong(app.pkg, System.currentTimeMillis()).apply();
    } catch (Exception e) {
      Toast.makeText(act, "Can't open " + app.label, Toast.LENGTH_SHORT).show();
    }
  }

  /** Minimal weather glyph drawn with Canvas: sun/moon, cloud, partly cloudy, rain, snow, fog, storm. */
  static final class WeatherIcon extends View {
    int code = -1;
    boolean day = true;
    final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

    WeatherIcon(Context c) { super(c); }

    void set(int code, boolean day) { this.code = code; this.day = day; invalidate(); }

    static final int SUN = 0xFFFFD166, MOON = 0xFFE3E8F2, CLOUD = 0xFFD3DAE5, CLOUD_DARK = 0xFFA9B4C4,
        RAIN = 0xFF7CC4F5, SNOW = 0xFFF4F8FF, BOLT = 0xFFFFD166, FOG = 0xFFB8C2D0;

    @Override protected void onDraw(android.graphics.Canvas cv) {
      float w = getWidth(), h = getHeight();
      float s = Math.min(w, h);
      cv.save();
      cv.translate((w - s) / 2f, (h - s) / 2f);
      p.setStyle(android.graphics.Paint.Style.FILL);
      p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
      if (code < 0) { cv.restore(); return; }
      if (code <= 1) {
        luminary(cv, s, 0.5f, 0.5f, 0.24f, day);
      } else if (code == 2) {
        luminary(cv, s, 0.36f, 0.34f, 0.17f, day);
        cloud(cv, s, 0.56f, 0.62f, 0.86f, CLOUD);
      } else if (code == 3) {
        cloud(cv, s, 0.5f, 0.42f, 0.72f, CLOUD_DARK);
        cloud(cv, s, 0.5f, 0.58f, 0.9f, CLOUD);
      } else if (code == 45 || code == 48) {
        cloud(cv, s, 0.5f, 0.42f, 0.82f, CLOUD);
        p.setColor(FOG);
        p.setStyle(android.graphics.Paint.Style.STROKE);
        p.setStrokeWidth(s * 0.07f);
        cv.drawLine(s * 0.2f, s * 0.76f, s * 0.8f, s * 0.76f, p);
        cv.drawLine(s * 0.3f, s * 0.9f, s * 0.7f, s * 0.9f, p);
        p.setStyle(android.graphics.Paint.Style.FILL);
      } else if ((code >= 71 && code <= 77) || code == 85 || code == 86) {
        cloud(cv, s, 0.5f, 0.42f, 0.86f, CLOUD);
        p.setColor(SNOW);
        for (float x : new float[]{0.3f, 0.5f, 0.7f}) cv.drawCircle(s * x, s * (x == 0.5f ? 0.88f : 0.8f), s * 0.055f, p);
      } else if (code >= 95) {
        cloud(cv, s, 0.5f, 0.4f, 0.86f, CLOUD_DARK);
        android.graphics.Path b = new android.graphics.Path();
        b.moveTo(s * 0.54f, s * 0.6f);
        b.lineTo(s * 0.38f, s * 0.82f);
        b.lineTo(s * 0.5f, s * 0.82f);
        b.lineTo(s * 0.44f, s * 0.98f);
        b.lineTo(s * 0.64f, s * 0.74f);
        b.lineTo(s * 0.52f, s * 0.74f);
        b.close();
        p.setColor(BOLT);
        cv.drawPath(b, p);
      } else {
        // drizzle, rain, showers
        cloud(cv, s, 0.5f, 0.4f, 0.86f, CLOUD);
        p.setColor(RAIN);
        p.setStyle(android.graphics.Paint.Style.STROKE);
        p.setStrokeWidth(s * 0.065f);
        boolean light = code >= 51 && code <= 57;
        float[] xs = light ? new float[]{0.4f, 0.6f} : new float[]{0.3f, 0.5f, 0.7f};
        for (float x : xs) cv.drawLine(s * (x + 0.03f), s * 0.72f, s * (x - 0.03f), s * 0.9f, p);
        p.setStyle(android.graphics.Paint.Style.FILL);
      }
      cv.restore();
    }

    void luminary(android.graphics.Canvas cv, float s, float cx, float cy, float r, boolean day) {
      if (day) {
        p.setColor(SUN);
        p.setStyle(android.graphics.Paint.Style.STROKE);
        p.setStrokeWidth(s * 0.06f);
        for (int i = 0; i < 8; i++) {
          double a = Math.PI * i / 4;
          float x1 = s * cx + (float) Math.cos(a) * s * (r + 0.08f), y1 = s * cy + (float) Math.sin(a) * s * (r + 0.08f);
          float x2 = s * cx + (float) Math.cos(a) * s * (r + 0.17f), y2 = s * cy + (float) Math.sin(a) * s * (r + 0.17f);
          cv.drawLine(x1, y1, x2, y2, p);
        }
        p.setStyle(android.graphics.Paint.Style.FILL);
        cv.drawCircle(s * cx, s * cy, s * r, p);
      } else {
        p.setColor(MOON);
        android.graphics.Path m = new android.graphics.Path();
        m.addCircle(s * cx, s * cy, s * (r + 0.06f), android.graphics.Path.Direction.CW);
        android.graphics.Path cut = new android.graphics.Path();
        cut.addCircle(s * (cx + 0.12f), s * (cy - 0.08f), s * (r + 0.02f), android.graphics.Path.Direction.CW);
        m.op(cut, android.graphics.Path.Op.DIFFERENCE);
        cv.drawPath(m, p);
      }
    }

    /** Cloud centered at (cx, cy) with width fw (fractions of s). */
    void cloud(android.graphics.Canvas cv, float s, float cx, float cy, float fw, int color) {
      p.setColor(color);
      float w = s * fw, left = s * cx - w / 2f, base = s * cy + w * 0.2f;
      cv.drawRoundRect(left, base - w * 0.24f, left + w, base, w * 0.12f, w * 0.12f, p);
      cv.drawCircle(left + w * 0.32f, base - w * 0.26f, w * 0.22f, p);
      cv.drawCircle(left + w * 0.62f, base - w * 0.32f, w * 0.28f, p);
    }
  }
}
