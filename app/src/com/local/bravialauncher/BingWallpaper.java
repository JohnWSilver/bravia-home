package com.local.bravialauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import org.json.JSONObject;

/** Bing Picture of the Day: fetch, cache to internal storage, and notify listeners. */
final class BingWallpaper {
  static final String TAG = "BraviaLauncher";
  static final String UA = "Mozilla/5.0 (Linux; Android 12; BRAVIA) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36";
  static final String META = "https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=1&mkt=en-US";
  static final long MAX_AGE = 6L * 3600 * 1000;
  static final long RETRY_AFTER_FAIL = 15L * 60 * 1000;

  interface Listener { void onBingUpdated(); }

  static final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();
  static final Handler main = new Handler(Looper.getMainLooper());
  static volatile boolean refreshing = false;
  static volatile long lastFail = 0;

  static void addListener(Listener l) { if (!listeners.contains(l)) listeners.add(l); }
  static void removeListener(Listener l) { listeners.remove(l); }

  static SharedPreferences prefs(Context c) { return c.getSharedPreferences("bing", 0); }
  static File imageFile(Context c) { return new File(c.getFilesDir(), "bing-today.jpg"); }

  static String title(Context c) { return prefs(c).getString("title", ""); }
  static String copyright(Context c) { return prefs(c).getString("copyright", ""); }
  static String startDate(Context c) { return prefs(c).getString("startdate", ""); }

  /** Decodes the cached JPEG, or returns null if there isn't one. */
  static Bitmap loadCached(Context c) {
    File f = imageFile(c);
    if (!f.exists() || f.length() == 0) return null;
    try {
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inPreferredConfig = Bitmap.Config.ARGB_8888;
      return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
    } catch (Throwable t) {
      Log.w(TAG, "bing cache decode failed: " + t);
      return null;
    }
  }

  static String today() { return new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date()); }

  static boolean needsRefresh(Context c) {
    SharedPreferences sp = prefs(c);
    if (!imageFile(c).exists()) return true;
    String sd = sp.getString("startdate", "");
    if (sd.isEmpty() || sd.compareTo(today()) < 0) return true;
    return System.currentTimeMillis() - sp.getLong("fetched_ms", 0) > MAX_AGE;
  }

  /** Refreshes in the background if the cache is missing, from a previous day, or older than 6 hours. */
  static void refreshIfNeeded(Context c) {
    if (needsRefresh(c)) refresh(c, false);
  }

  static void refresh(final Context ctx, final boolean force) {
    final Context c = ctx.getApplicationContext();
    if (refreshing) return;
    if (!force && System.currentTimeMillis() - lastFail < RETRY_AFTER_FAIL) return;
    refreshing = true;
    new Thread(() -> {
      boolean ok = false;
      try {
        JSONObject j = new JSONObject(new String(get(META), "UTF-8"));
        JSONObject img = j.getJSONArray("images").getJSONObject(0);
        String url = img.getString("url");
        if (url.startsWith("/")) url = "https://www.bing.com" + url;
        String title = img.optString("title", "");
        String copyright = img.optString("copyright", "");
        String startdate = img.optString("startdate", "");
        SharedPreferences sp = prefs(c);
        boolean sameImage = imageFile(c).exists() && url.equals(sp.getString("url", ""));
        if (!sameImage) {
          byte[] data = get(url);
          BitmapFactory.Options probe = new BitmapFactory.Options();
          probe.inJustDecodeBounds = true;
          BitmapFactory.decodeByteArray(data, 0, data.length, probe);
          if (probe.outWidth <= 0) throw new Exception("downloaded image not decodable");
          File tmp = new File(c.getFilesDir(), "bing-today.jpg.tmp");
          try (FileOutputStream fo = new FileOutputStream(tmp)) { fo.write(data); }
          if (!tmp.renameTo(imageFile(c))) throw new Exception("rename failed");
          Log.i(TAG, "bing image downloaded " + probe.outWidth + "x" + probe.outHeight + " " + startdate);
        }
        sp.edit().putString("url", url).putString("title", title).putString("copyright", copyright)
            .putString("startdate", startdate).putLong("fetched_ms", System.currentTimeMillis()).apply();
        Log.i(TAG, "bing ok: " + startdate + " " + title + " | " + copyright + (sameImage ? " (unchanged)" : ""));
        ok = true;
        if (!sameImage) main.post(() -> { for (Listener l : listeners) l.onBingUpdated(); });
      } catch (Exception e) {
        lastFail = System.currentTimeMillis();
        Log.w(TAG, "bing refresh failed: " + e);
      } finally {
        refreshing = false;
      }
    }, "bing").start();
  }

  static byte[] get(String u) throws Exception {
    HttpURLConnection con = (HttpURLConnection) new URL(u).openConnection();
    con.setConnectTimeout(10000);
    con.setReadTimeout(20000);
    con.setInstanceFollowRedirects(true);
    con.setRequestProperty("User-Agent", UA);
    try {
      int code = con.getResponseCode();
      if (code != 200) throw new Exception("HTTP " + code + " for " + u);
      try (InputStream in = con.getInputStream()) {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] b = new byte[16384];
        int n;
        while ((n = in.read(b)) > 0) bo.write(b, 0, n);
        return bo.toByteArray();
      }
    } finally {
      con.disconnect();
    }
  }
}
