package com.local.bravialauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

final class Weather {
  static final class Hour {
    String label;
    int temp, code, pop;
    boolean day = true;
  }

  static final class Data {
    String temp = "--\u00B0", cond = "", city = "", hilo = "";
    int code = -1;
    boolean day = true;
    final List<Hour> hours = new ArrayList<>();
  }

  interface Callback { void show(Data d); }

  static final String TAG = "BraviaLauncher";
  static final long LOCATION_TTL = 24L * 3600 * 1000;
  static final int HOURS_SHOWN = 8;

  static void showCached(Context c, Callback cb) {
    SharedPreferences sp = c.getSharedPreferences("weather", 0);
    if (!sp.contains("temp")) return;
    Data d = new Data();
    d.temp = sp.getString("temp", "--\u00B0");
    d.city = sp.getString("city", "");
    d.code = sp.getInt("code", -1);
    d.day = sp.getBoolean("isDay", true);
    if (sp.contains("cond")) {
      d.cond = sp.getString("cond", "");
      d.hilo = sp.getString("hilo", "");
    } else {
      // v1.5 cache stored "Overcast  \u00B7  H 47\u00B0  L 40\u00B0" in desc
      String desc = sp.getString("desc", "");
      int i = desc.indexOf("\u00B7");
      if (i >= 0) { d.cond = desc.substring(0, i).trim(); d.hilo = desc.substring(i + 1).trim(); }
      else d.cond = desc;
    }
    try {
      JSONArray a = new JSONArray(sp.getString("hourly", "[]"));
      for (int i = 0; i < a.length(); i++) {
        JSONObject o = a.getJSONObject(i);
        Hour hr = new Hour();
        hr.label = o.optString("l");
        hr.temp = o.optInt("t");
        hr.code = o.optInt("c", -1);
        hr.pop = o.optInt("p", 0);
        hr.day = o.optBoolean("d", true);
        d.hours.add(hr);
      }
    } catch (Exception e) {
      Log.w(TAG, "cached hourly unreadable: " + e);
    }
    cb.show(d);
  }

  static boolean hasHourlyCache(Context c) {
    return c.getSharedPreferences("weather", 0).contains("hourly");
  }

  static void refresh(final Context ctx, final Callback cb) {
    final Context c = ctx.getApplicationContext();
    final Handler main = new Handler(Looper.getMainLooper());
    new Thread(() -> {
      try {
        SharedPreferences sp = c.getSharedPreferences("weather", 0);
        long now = System.currentTimeMillis();
        if (!sp.contains("lat") || now - sp.getLong("locTs", 0) > LOCATION_TTL) {
          try {
            JSONObject j = new JSONObject(get("https://ipwho.is/"));
            if (j.optBoolean("success", false)) {
              sp.edit().putString("lat", String.valueOf(j.getDouble("latitude")))
                  .putString("lon", String.valueOf(j.getDouble("longitude")))
                  .putString("city", j.optString("city", ""))
                  .putLong("locTs", now).apply();
            }
          } catch (Exception e) {
            Log.w(TAG, "location lookup failed: " + e);
          }
        }
        if (!sp.contains("lat")) return;
        double lat = Double.parseDouble(sp.getString("lat", "0"));
        double lon = Double.parseDouble(sp.getString("lon", "0"));
        String url = String.format(Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                + "&current=temperature_2m,weather_code,is_day&daily=temperature_2m_max,temperature_2m_min"
                + "&hourly=temperature_2m,weather_code,precipitation_probability,is_day&forecast_hours=9"
                + "&temperature_unit=fahrenheit&timezone=auto&forecast_days=1", lat, lon);
        JSONObject j = new JSONObject(get(url));
        JSONObject cur = j.getJSONObject("current");
        JSONObject daily = j.getJSONObject("daily");
        final Data d = new Data();
        d.temp = Math.round(cur.getDouble("temperature_2m")) + "\u00B0";
        d.code = cur.optInt("weather_code", -1);
        d.day = cur.optInt("is_day", 1) == 1;
        d.cond = describe(d.code);
        long hi = Math.round(daily.getJSONArray("temperature_2m_max").getDouble(0));
        long lo = Math.round(daily.getJSONArray("temperature_2m_min").getDouble(0));
        d.hilo = "H " + hi + "\u00B0  L " + lo + "\u00B0";
        d.city = sp.getString("city", "");

        JSONArray cache = new JSONArray();
        try {
          JSONObject hourly = j.getJSONObject("hourly");
          JSONArray times = hourly.getJSONArray("time");
          JSONArray temps = hourly.getJSONArray("temperature_2m");
          JSONArray codes = hourly.getJSONArray("weather_code");
          JSONArray pops = hourly.getJSONArray("precipitation_probability");
          JSONArray days = hourly.optJSONArray("is_day");
          // Slot 0 is the current hour; show the next 8 hours after it.
          int start = times.length() > HOURS_SHOWN ? 1 : 0;
          for (int i = start; i < times.length() && d.hours.size() < HOURS_SHOWN; i++) {
            Hour hr = new Hour();
            hr.label = hourLabel(times.getString(i));
            hr.temp = (int) Math.round(temps.getDouble(i));
            hr.code = codes.isNull(i) ? -1 : codes.getInt(i);
            hr.pop = pops.isNull(i) ? 0 : pops.getInt(i);
            hr.day = days == null || days.isNull(i) || days.getInt(i) == 1;
            d.hours.add(hr);
            cache.put(new JSONObject().put("l", hr.label).put("t", hr.temp).put("c", hr.code)
                .put("p", hr.pop).put("d", hr.day));
          }
        } catch (Exception e) {
          Log.w(TAG, "hourly parse failed: " + e);
        }
        SharedPreferences.Editor ed = sp.edit().putString("temp", d.temp).putString("cond", d.cond)
            .putString("hilo", d.hilo).putInt("code", d.code).putBoolean("isDay", d.day).putLong("ts", now);
        if (!d.hours.isEmpty()) ed.putString("hourly", cache.toString());
        ed.apply();
        Log.i(TAG, "weather ok: " + d.temp + " " + d.cond + " " + d.hilo + " (" + d.city + ") hours=" + d.hours.size());
        main.post(() -> cb.show(d));
      } catch (Exception e) {
        Log.w(TAG, "weather refresh failed: " + e);
      }
    }, "weather").start();
  }

  /** "2026-12-13T08:00" -> "8 AM" */
  static String hourLabel(String iso) {
    try {
      int h = Integer.parseInt(iso.substring(11, 13));
      int h12 = h % 12 == 0 ? 12 : h % 12;
      return h12 + (h < 12 ? " AM" : " PM");
    } catch (Exception e) {
      return iso;
    }
  }

  static String describe(int code) {
    if (code == 0) return "Clear";
    if (code == 1) return "Mostly clear";
    if (code == 2) return "Partly cloudy";
    if (code == 3) return "Overcast";
    if (code == 45 || code == 48) return "Fog";
    if (code >= 51 && code <= 57) return "Drizzle";
    if (code >= 61 && code <= 67) return "Rain";
    if (code >= 71 && code <= 77) return "Snow";
    if (code >= 80 && code <= 82) return "Showers";
    if (code == 85 || code == 86) return "Snow showers";
    if (code >= 95) return "Thunderstorms";
    return "\u2014";
  }

  static String get(String u) throws Exception {
    HttpURLConnection con = (HttpURLConnection) new URL(u).openConnection();
    con.setConnectTimeout(8000);
    con.setReadTimeout(8000);
    con.setRequestProperty("User-Agent", "BraviaHome/1.0");
    try (InputStream in = con.getInputStream()) {
      ByteArrayOutputStream bo = new ByteArrayOutputStream();
      byte[] b = new byte[8192];
      int n;
      while ((n = in.read(b)) > 0) bo.write(b, 0, n);
      return bo.toString("UTF-8");
    } finally {
      con.disconnect();
    }
  }
}
