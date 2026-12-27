package com.local.bravialauncher;

import android.app.Activity;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.tv.TvContract;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.format.DateUtils;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MainActivity extends Activity implements BingWallpaper.Listener {
  static final String TAG = "BraviaLauncher";
  static final String[] PINNED = {
      "com.amazon.amazonvideo.livingroom", "com.netflix.ninja", "com.peacocktv.peacockandroid",
      "com.plexapp.android", "com.wbd.stream", "com.google.android.youtube.tv",
      "com.pandora.android.atv", "com.google.android.youtube.tvmusic"};
  static final Set<String> EXCLUDE_RECENT = new HashSet<>(Arrays.asList(
      "com.local.bravialauncher", "com.google.android.apps.tv.launcherx", "com.spocky.projengmenu",
      "com.android.tv.settings", "com.google.android.tungsten.setupwraith", "com.android.systemui",
      "android", "com.google.android.katniss", "com.google.android.apps.tv.dreamx",
      "com.google.android.youtube.tv", "com.google.android.youtube.tvmusic", "com.pandora.android.atv"));
  static final long WEATHER_EVERY = 30L * 60 * 1000;

  final Handler h = new Handler(Looper.getMainLooper());
  FrameLayout rootView;
  ImageView bingView;
  View bingScrim;
  static final long BING_CHECK_EVERY = 60L * 60 * 1000;
  final Runnable bingTick = new Runnable() {
    @Override public void run() {
      BingWallpaper.refreshIfNeeded(MainActivity.this);
      h.postDelayed(this, BING_CHECK_EVERY);
    }
  };
  LinearLayout pinnedGrid, row2;
  int lastWeatherCode = -1;
  TextView wTemp, wCond, wHilo;
  LinearLayout hourlyBox;
  Weather.Data lastWeather;
  static final String YT_MUSIC = "com.google.android.youtube.tvmusic";
  final List<View> pinnedCards = new ArrayList<>();
  View recentCard, ytCard;
  static final int ID_ROW1_FIRST = 0x7f0b0101, ID_RECENT = 0x7f0b0201, ID_YTMUSIC = 0x7f0b0202;
  View firstPinned;
  int cardW, cardH;
  int recentGen = 0;

  static final class Prog { String title, sub, poster, intentUri, pkg; long t; }

  final Runnable weatherTick = new Runnable() {
    @Override public void run() {
      Weather.refresh(MainActivity.this, MainActivity.this::showWeather);
      h.postDelayed(this, WEATHER_EVERY);
    }
  };

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    int sw = getResources().getDisplayMetrics().widthPixels;
    int margin = Ui.dp(this, 48), gap = Ui.dp(this, 16);
    cardW = (sw - 2 * margin - 6 * gap) / 7;
    cardH = cardW * 9 / 16;

    FrameLayout root = new FrameLayout(this);
    rootView = root;
    root.setBackground(Ui.background());
    root.setClipChildren(false);

    // Bing Picture of the Day behind everything (falls back to the weather gradient on root).
    bingView = new ImageView(this);
    bingView.setScaleType(ImageView.ScaleType.CENTER_CROP);
    root.addView(bingView, new FrameLayout.LayoutParams(-1, -1));
    bingScrim = new View(this);
    bingScrim.setBackground(new android.graphics.drawable.GradientDrawable(
        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
        new int[]{0x99000000, 0x70000000, 0xB3000000}));
    root.addView(bingScrim, new FrameLayout.LayoutParams(-1, -1));
    bingView.setVisibility(View.GONE);
    bingScrim.setVisibility(View.GONE);

    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setClipChildren(false);
    col.setClipToPadding(false);
    col.setPadding(margin, Ui.dp(this, 20), margin, Ui.dp(this, 14));
    root.addView(col, new FrameLayout.LayoutParams(-1, -1));

    // ---- top bar ----
    LinearLayout top = new LinearLayout(this);
    top.setOrientation(LinearLayout.HORIZONTAL);
    top.setGravity(Gravity.CENTER_VERTICAL);
    top.setClipChildren(false);
    col.addView(top, new LinearLayout.LayoutParams(-1, -2));

    LinearLayout clockCol = new LinearLayout(this);
    clockCol.setOrientation(LinearLayout.VERTICAL);
    TextClock clock = new TextClock(this);
    clock.setFormat12Hour("h:mm");
    clock.setFormat24Hour("H:mm");
    clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 46);
    clock.setTextColor(Ui.TEXT);
    clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
    clock.setIncludeFontPadding(false);
    clockCol.addView(clock);
    TextClock date = new TextClock(this);
    date.setFormat12Hour("EEEE, MMMM d");
    date.setFormat24Hour("EEEE, MMMM d");
    date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
    date.setTextColor(Ui.MUTED);
    clockCol.addView(date);
    top.addView(clockCol, new LinearLayout.LayoutParams(0, -2, 1f));

    TextView allApps = Ui.chip(this, "All Apps",
        () -> startActivity(new Intent(this, AllAppsActivity.class)));
    TextView settings = Ui.chip(this, "Settings", () -> {
      try {
        startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
      } catch (Exception e) {
        Toast.makeText(this, "Settings unavailable", Toast.LENGTH_SHORT).show();
      }
    });
    top.addView(allApps);
    LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, -2);
    slp.leftMargin = Ui.dp(this, 12);
    top.addView(settings, slp);

    // ---- pinned apps (7 per row) ----
    TextView appsTitle = Ui.sectionTitle(this, "YOUR APPS");
    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
    tlp.topMargin = Ui.dp(this, 16);
    col.addView(appsTitle, tlp);
    pinnedGrid = new LinearLayout(this);
    pinnedGrid.setOrientation(LinearLayout.VERTICAL);
    pinnedGrid.setClipChildren(false);
    pinnedGrid.setClipToPadding(false);
    int gp = Ui.dp(this, 6);
    pinnedGrid.setPadding(0, gp, 0, gp);
    col.addView(pinnedGrid, new LinearLayout.LayoutParams(-1, -2));

    // ---- bottom hourly forecast strip (non-focusable) ----
    root.addView(buildForecastStrip(), forecastStripParams(margin));

    setContentView(root);
    buildPinned();
    Weather.showCached(this, this::showWeather);
    showBing();
    if (firstPinned != null) firstPinned.requestFocus();
  }

  void showBing() {
    if (bingView == null) return;
    android.graphics.Bitmap bm = BingWallpaper.loadCached(this);
    if (bm != null) {
      bingView.setImageBitmap(bm);
      bingView.setVisibility(View.VISIBLE);
      bingScrim.setVisibility(View.VISIBLE);
    } else {
      bingView.setVisibility(View.GONE);
      bingScrim.setVisibility(View.GONE);
    }
  }

  @Override public void onBingUpdated() { showBing(); }

  LinearLayout row() {
    LinearLayout r = new LinearLayout(this);
    r.setOrientation(LinearLayout.HORIZONTAL);
    r.setClipChildren(false);
    r.setClipToPadding(false);
    int p = Ui.dp(this, 4);
    r.setPadding(p, 0, p, 0);
    return r;
  }

  void addToRow(LinearLayout row, View v) {
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
    if (row.getChildCount() > 0) lp.leftMargin = Ui.dp(this, 16);
    row.addView(v, lp);
  }

  void buildPinned() {
    pinnedGrid.removeAllViews();
    firstPinned = null;
    pinnedCards.clear();
    recentCard = null;
    ytCard = null;
    // Row 1: the first 7 pinned apps
    LinearLayout curRow = row();
    pinnedGrid.addView(curRow, new LinearLayout.LayoutParams(-1, -2));
    for (String pkg : PINNED) {
      if (pkg.equals(YT_MUSIC)) continue;
      final Ui.App a = Ui.load(this, pkg);
      if (a == null) { Log.w(TAG, "pinned app missing: " + pkg); continue; }
      if (pinnedCards.size() >= 7) break;
      View v = Ui.card(this, a.banner, a.icon, a.label, null, cardW, cardH, () -> Ui.launch(this, a));
      v.setId(ID_ROW1_FIRST + pinnedCards.size());
      addToRow(curRow, v);
      pinnedCards.add(v);
      if (firstPinned == null) firstPinned = v;
    }
    // Row 2: [most recently used] [YouTube Music], same 7-column card size and gap
    row2 = row();
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.topMargin = Ui.dp(this, 10);
    pinnedGrid.addView(row2, lp);
    buildRow2(null);
  }

  /** Fills row 2. recent == null means no recent app yet: YouTube Music takes slot 1. */
  void buildRow2(View recent) {
    View focused = getCurrentFocus();
    boolean hadFocus = focused != null && focused.getParent() == row2;
    int focusedId = hadFocus ? focused.getId() : 0;
    row2.removeAllViews();
    recentCard = recent;
    if (recent != null) addToRow(row2, recent);
    final Ui.App m = Ui.load(this, YT_MUSIC);
    ytCard = null;
    if (m != null) {
      ytCard = Ui.card(this, m.banner, m.icon, m.label, null, cardW, cardH, () -> Ui.launch(this, m));
      ytCard.setId(ID_YTMUSIC);
      addToRow(row2, ytCard);
    } else {
      Log.w(TAG, "pinned app missing: " + YT_MUSIC);
    }
    wireFocus();
    if (hadFocus) {
      View target = null;
      if (focusedId == ID_RECENT && recentCard != null) target = recentCard;
      else if (ytCard != null) target = ytCard;
      else if (recentCard != null) target = recentCard;
      if (target != null) target.requestFocus();
      else if (firstPinned != null) firstPinned.requestFocus();
    }
  }

  void wireFocus() {
    View slot1 = recentCard != null ? recentCard : ytCard;
    View slot2 = recentCard != null ? ytCard : null;
    int n = pinnedCards.size();
    for (int i = 0; i < n; i++) {
      View c = pinnedCards.get(i);
      View down;
      if (i == 0 || slot2 == null) down = slot1;
      else down = slot2;
      c.setNextFocusDownId(down != null ? down.getId() : View.NO_ID);
    }
    if (slot1 != null) {
      slot1.setNextFocusUpId(!pinnedCards.isEmpty() ? pinnedCards.get(0).getId() : View.NO_ID);
      slot1.setNextFocusDownId(slot1.getId());
      slot1.setNextFocusLeftId(slot1.getId());
      slot1.setNextFocusRightId(slot2 != null ? slot2.getId() : slot1.getId());
    }
    if (slot2 != null) {
      slot2.setNextFocusUpId(pinnedCards.size() > 1 ? pinnedCards.get(1).getId() : slot2.getId());
      slot2.setNextFocusDownId(slot2.getId());
      slot2.setNextFocusLeftId(slot1.getId());
      slot2.setNextFocusRightId(slot2.getId());
    }
  }

  FrameLayout.LayoutParams forecastStripParams(int margin) {
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    lp.leftMargin = margin;
    lp.rightMargin = margin;
    lp.bottomMargin = Ui.dp(this, 24);
    return lp;
  }

  View buildForecastStrip() {
    LinearLayout strip = new LinearLayout(this);
    strip.setOrientation(LinearLayout.HORIZONTAL);
    strip.setGravity(Gravity.CENTER_VERTICAL);
    strip.setFocusable(false);
    strip.setDescendantFocusability(android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS);
    strip.setBackground(Ui.rounded(this, 0x59000000, 22, 1, 0x1FFFFFFF));
    int ph = Ui.dp(this, 26), pv = Ui.dp(this, 12);
    strip.setPadding(ph, pv, Ui.dp(this, 14), pv);

    // Left: current conditions
    LinearLayout left = new LinearLayout(this);
    left.setOrientation(LinearLayout.HORIZONTAL);
    left.setGravity(Gravity.CENTER_VERTICAL);
    wTemp = Ui.text(this, "--°", 40, Ui.TEXT, true);
    left.addView(wTemp);
    LinearLayout info = new LinearLayout(this);
    info.setOrientation(LinearLayout.VERTICAL);
    info.setPadding(Ui.dp(this, 14), 0, 0, 0);
    wCond = Ui.text(this, "Weather loading…", 16, Ui.TEXT, false);
    wHilo = Ui.text(this, "", 13, Ui.MUTED, false);
    info.addView(wCond);
    info.addView(wHilo);
    left.addView(info);
    strip.addView(left, new LinearLayout.LayoutParams(-2, -2));

    View divider = new View(this);
    divider.setBackgroundColor(0x33FFFFFF);
    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Math.max(1, Ui.dp(this, 1)), Ui.dp(this, 64));
    dlp.leftMargin = Ui.dp(this, 26);
    dlp.rightMargin = Ui.dp(this, 10);
    strip.addView(divider, dlp);

    // Right: hourly columns, evenly spaced
    hourlyBox = new LinearLayout(this);
    hourlyBox.setOrientation(LinearLayout.HORIZONTAL);
    strip.addView(hourlyBox, new LinearLayout.LayoutParams(0, -2, 1f));
    return strip;
  }

  View hourColumn(Weather.Hour hr) {
    LinearLayout c = new LinearLayout(this);
    c.setOrientation(LinearLayout.VERTICAL);
    c.setGravity(Gravity.CENTER_HORIZONTAL);
    TextView t = Ui.text(this, hr.label, 13, Ui.MUTED, false);
    t.setGravity(Gravity.CENTER);
    c.addView(t, new LinearLayout.LayoutParams(-1, -2));
    Ui.WeatherIcon ic = new Ui.WeatherIcon(this);
    ic.set(hr.code, hr.day);
    LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dp(this, 32), Ui.dp(this, 32));
    ilp.topMargin = Ui.dp(this, 4);
    ilp.bottomMargin = Ui.dp(this, 3);
    ilp.gravity = Gravity.CENTER_HORIZONTAL;
    c.addView(ic, ilp);
    TextView temp = Ui.text(this, hr.temp + "°", 17, Ui.TEXT, false);
    temp.setGravity(Gravity.CENTER);
    c.addView(temp, new LinearLayout.LayoutParams(-1, -2));
    TextView pop = Ui.text(this, hr.pop >= 10 ? hr.pop + "%" : " ", 12, 0xFF8FCBF0, false);
    pop.setGravity(Gravity.CENTER);
    c.addView(pop, new LinearLayout.LayoutParams(-1, -2));
    return c;
  }

  void showWeather(Weather.Data d) {
    lastWeather = d;
    wTemp.setText(d.temp);
    String cond = d.cond;
    if (d.city != null && !d.city.isEmpty()) cond = cond.isEmpty() ? d.city : cond + " · " + d.city;
    wCond.setText(cond);
    wHilo.setText(d.hilo);
    hourlyBox.removeAllViews();
    for (Weather.Hour hr : d.hours) {
      hourlyBox.addView(hourColumn(hr), new LinearLayout.LayoutParams(0, -2, 1f));
    }
    lastWeatherCode = d.code;
    updateBg();
  }

  void updateBg() {
    if (rootView == null) return;
    int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
    rootView.setBackground(Ui.background(hour, lastWeatherCode));
  }

  @Override protected void onResume() {
    super.onResume();
    pauseBackgroundMusicIfPlaying();
    BingWallpaper.addListener(this);
    showBing();
    BingWallpaper.refreshIfNeeded(this);
    h.removeCallbacks(bingTick);
    h.postDelayed(bingTick, BING_CHECK_EVERY);
    Weather.showCached(this, this::showWeather);
    if (lastWeather != null) {
      // Drop cached hours that have already passed, then refresh if the forecast is stale.
      long ts = getSharedPreferences("weather", 0).getLong("ts", 0);
      if (System.currentTimeMillis() - ts > WEATHER_EVERY) Weather.refresh(this, this::showWeather);
    }
    if (!Weather.hasHourlyCache(this)) Weather.refresh(this, this::showWeather);
    updateBg();
    loadRecents();
    h.removeCallbacks(weatherTick);
    {
      long ts = getSharedPreferences("weather", 0).getLong("ts", 0);
      long wait = Math.max(0, WEATHER_EVERY - (System.currentTimeMillis() - ts));
      h.postDelayed(weatherTick, wait);
    }
  }

  @Override protected void onPause() {
    super.onPause();
    BingWallpaper.removeListener(this);
    h.removeCallbacks(bingTick);
    h.removeCallbacks(weatherTick);
  }

  @Override protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    pauseBackgroundMusicIfPlaying();
    if (firstPinned != null) firstPinned.requestFocus();
  }

  @Override public void onBackPressed() {
    // Home screen: Back does nothing.
  }

  @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
    if (keyCode == KeyEvent.KEYCODE_MENU) {
      startActivity(new Intent(this, AllAppsActivity.class));
      return true;
    }
    return super.onKeyDown(keyCode, event);
  }

  // ---------- Recently watched / used ----------

  void loadRecents() {
    final int gen = ++recentGen;
    new Thread(() -> {
      final List<Prog> progs = queryWatchNext();
      final List<Ui.App> apps = new ArrayList<>();
      final List<Long> times = new ArrayList<>();
      if (progs.isEmpty()) recentApps(apps, times);
      final List<Drawable> posters = new ArrayList<>();
      for (Prog p : progs) posters.add(loadPoster(p.poster));
      h.post(() -> { if (gen == recentGen) renderRecents(progs, posters, apps, times); });
    }, "recents").start();
  }

  List<Prog> queryWatchNext() {
    List<Prog> out = new ArrayList<>();
    Cursor cur = null;
    try {
      cur = getContentResolver().query(TvContract.WatchNextPrograms.CONTENT_URI, new String[]{
          TvContract.WatchNextPrograms.COLUMN_TITLE,
          TvContract.WatchNextPrograms.COLUMN_EPISODE_TITLE,
          TvContract.WatchNextPrograms.COLUMN_POSTER_ART_URI,
          TvContract.WatchNextPrograms.COLUMN_INTENT_URI,
          TvContract.WatchNextPrograms.COLUMN_PACKAGE_NAME,
          TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS},
          null, null, TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS + " DESC");
      Log.i(TAG, "watch_next query rows=" + (cur == null ? -1 : cur.getCount()));
      while (cur != null && cur.moveToNext() && out.size() < 12) {
        Prog p = new Prog();
        p.title = cur.getString(0);
        p.sub = cur.getString(1);
        p.poster = cur.getString(2);
        p.intentUri = cur.getString(3);
        p.pkg = cur.getString(4);
        p.t = cur.getLong(5);
        if (p.pkg != null && EXCLUDE_RECENT.contains(p.pkg)) continue;
        if (p.title != null && p.intentUri != null) out.add(p);
      }
    } catch (Exception e) {
      Log.w(TAG, "watch_next not readable: " + e);
    } finally {
      if (cur != null) cur.close();
    }
    return out;
  }

  Drawable loadPoster(String uri) {
    if (uri == null) return null;
    try {
      InputStream in = uri.startsWith("http") ? new URL(uri).openStream()
          : getContentResolver().openInputStream(Uri.parse(uri));
      try {
        Bitmap bm = BitmapFactory.decodeStream(in);
        if (bm == null) return null;
        if (bm.getWidth() > 640) bm = Bitmap.createScaledBitmap(bm, 640, 640 * bm.getHeight() / bm.getWidth(), true);
        return new BitmapDrawable(getResources(), bm);
      } finally {
        in.close();
      }
    } catch (Exception e) {
      return null;
    }
  }

  void recentApps(List<Ui.App> apps, List<Long> times) {
    Map<String, Long> last = new HashMap<>();
    try {
      UsageStatsManager um = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
      long now = System.currentTimeMillis();
      List<UsageStats> st = um.queryUsageStats(UsageStatsManager.INTERVAL_BEST, now - 30L * 86400000L, now);
      if (st != null) for (UsageStats u : st) {
        if (u.getTotalTimeInForeground() <= 0) continue;
        Long p = last.get(u.getPackageName());
        if (p == null || u.getLastTimeUsed() > p) last.put(u.getPackageName(), u.getLastTimeUsed());
      }
      Log.i(TAG, "usage stats packages=" + last.size());
    } catch (Exception e) {
      Log.w(TAG, "usage stats unavailable: " + e);
    }
    for (Map.Entry<String, ?> e : getSharedPreferences("launches", 0).getAll().entrySet()) {
      if (!(e.getValue() instanceof Long)) continue;
      long t = (Long) e.getValue();
      Long p = last.get(e.getKey());
      if (p == null || t > p) last.put(e.getKey(), t);
    }
    List<Map.Entry<String, Long>> sorted = new ArrayList<>(last.entrySet());
    sorted.sort((x, y) -> Long.compare(y.getValue(), x.getValue()));
    for (Map.Entry<String, Long> e : sorted) {
      if (apps.size() >= 10) break;
      if (EXCLUDE_RECENT.contains(e.getKey())) continue;
      Ui.App a = Ui.load(this, e.getKey());
      if (a == null) continue;
      apps.add(a);
      times.add(e.getValue());
    }
  }

  void renderRecents(List<Prog> progs, List<Drawable> posters, List<Ui.App> apps, List<Long> times) {
    long now = System.currentTimeMillis();
    View recent = null;
    if (!progs.isEmpty()) {
      final Prog p = progs.get(0);
      Drawable icon = null;
      try { icon = getPackageManager().getApplicationIcon(p.pkg); } catch (Exception ignored) { }
      Drawable art = posters.isEmpty() || posters.get(0) == null ? null : posters.get(0);
      if (art == null && p.pkg != null) {
        Ui.App pa = Ui.load(this, p.pkg);
        if (pa != null) { art = pa.banner; if (icon == null) icon = pa.icon; }
      }
      recent = Ui.card(this, art, icon, p.title, recentSub(p.t, now), cardW, cardH, () -> {
        try {
          Intent in = Intent.parseUri(p.intentUri, Intent.URI_INTENT_SCHEME);
          in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
          startActivity(in);
        } catch (Exception e) {
          Toast.makeText(this, "Can't open " + p.title, Toast.LENGTH_SHORT).show();
        }
      });
    } else if (!apps.isEmpty()) {
      final Ui.App a = apps.get(0);
      recent = Ui.card(this, a.banner, a.icon, a.label, recentSub(times.get(0), now), cardW, cardH,
          () -> Ui.launch(this, a));
    }
    if (recent != null) recent.setId(ID_RECENT);
    if (row2 != null) buildRow2(recent);
  }

  String recentSub(long t, long now) {
    if (t <= 0) return "Recent";
    String when = DateUtils.getRelativeTimeSpanString(t, now, DateUtils.MINUTE_IN_MILLIS,
        DateUtils.FORMAT_ABBREV_RELATIVE).toString();
    return "Recent \u00B7 " + when;
  }

  // ---------- Pause background music (e.g. Pandora) when returning Home ----------
  static final long PAUSE_DEBOUNCE_MS = 1000;
  static final long FOCUS_HOLD_MS = 300;
  long lastPauseAt = 0;
  AudioFocusRequest pauseFocusRequest;
  final AudioManager.OnAudioFocusChangeListener pauseFocusListener =
      new AudioManager.OnAudioFocusChangeListener() {
        @Override public void onAudioFocusChange(int change) { }
      };

  /**
   * If music is playing in the background (Pandora, YouTube Music, etc.), pause it.
   * Sends KEYCODE_MEDIA_PAUSE (never PLAY_PAUSE, which could start playback) and briefly
   * takes AUDIOFOCUS_GAIN so apps that only react to focus loss also pause, then releases
   * focus after FOCUS_HOLD_MS so later playback is not affected.
   */
  void pauseBackgroundMusicIfPlaying() {
    try {
      final AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
      if (am == null) return;
      boolean active;
      try { active = am.isMusicActive(); } catch (Exception e) { return; }
      if (!active) return;
      long now = SystemClock.uptimeMillis();
      // onNewIntent and onResume can both fire for one Home press; act only once.
      if (lastPauseAt != 0 && now - lastPauseAt < PAUSE_DEBOUNCE_MS) return;
      lastPauseAt = now;
      Log.i(TAG, "Background music active on return to Home; pausing");
      try {
        long t = SystemClock.uptimeMillis();
        am.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE, 0));
        am.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE, 0));
      } catch (Exception e) {
        Log.w(TAG, "MEDIA_PAUSE dispatch failed: " + e);
      }
      try {
        if (Build.VERSION.SDK_INT >= 26) {
          AudioAttributes attrs = new AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
              .build();
          pauseFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
              .setAudioAttributes(attrs)
              .setOnAudioFocusChangeListener(pauseFocusListener, h)
              .build();
          am.requestAudioFocus(pauseFocusRequest);
        } else {
          am.requestAudioFocus(pauseFocusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        }
      } catch (Exception e) {
        Log.w(TAG, "Audio focus request failed: " + e);
      }
      h.postDelayed(new Runnable() {
        @Override public void run() { abandonPauseFocus(am); }
      }, FOCUS_HOLD_MS);
    } catch (Throwable e) {
      Log.w(TAG, "pauseBackgroundMusicIfPlaying failed: " + e);
    }
  }

  void abandonPauseFocus(AudioManager am) {
    try {
      if (am == null) return;
      if (Build.VERSION.SDK_INT >= 26) {
        if (pauseFocusRequest != null) {
          am.abandonAudioFocusRequest(pauseFocusRequest);
          pauseFocusRequest = null;
        }
      } else {
        am.abandonAudioFocus(pauseFocusListener);
      }
    } catch (Exception e) {
      Log.w(TAG, "Abandon audio focus failed: " + e);
    }
  }
}
