package com.apex.ios27launcher.model;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Live weather state fetched via Open-Meteo (free HTTPS API, zero API key required)
 * with graceful offline fallback matching the iOS 27 Weather glass card.
 */
public final class WidgetWeatherData {
    public String city = "Hyderabad";
    public int currentTempC = 34;
    public int highTempC = 35;
    public int lowTempC = 26;
    public String condition = "Mostly Cloudy";
    public int wmoCode = 2;
    public boolean isLive = false;
    public long lastUpdatedMs = 0L;

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface Callback {
        void onWeatherUpdated(WidgetWeatherData data);
    }

    public static String conditionForCode(int code) {
        if (code == 0) return "Clear";
        if (code == 1) return "Mostly Clear";
        if (code == 2) return "Mostly Cloudy";
        if (code == 3) return "Overcast";
        if (code == 45 || code == 48) return "Foggy";
        if (code >= 51 && code <= 57) return "Drizzle";
        if (code >= 61 && code <= 67) return "Rain";
        if (code >= 71 && code <= 77) return "Snow";
        if (code >= 80 && code <= 82) return "Showers";
        if (code >= 95) return "Thunderstorm";
        return "Partly Cloudy";
    }

    public void fetchLive(final String targetCity, final float fallbackLat, final float fallbackLon, final Callback callback) {
        EXECUTOR.execute(() -> {
            HttpURLConnection conn = null;
            try {
                float lat = fallbackLat;
                float lon = fallbackLon;
                String resolvedCity = targetCity;

                if (targetCity != null && !targetCity.trim().isEmpty()) {
                    try {
                        String q = URLEncoder.encode(targetCity.trim(), "UTF-8");
                        URL geoUrl = new URL("https://geocoding-api.open-meteo.com/v1/search?name=" + q + "&count=1&language=en&format=json");
                        conn = (HttpURLConnection) geoUrl.openConnection();
                        conn.setConnectTimeout(6000);
                        conn.setReadTimeout(6000);
                        if (conn.getResponseCode() == 200) {
                            String body = readStream(conn);
                            JSONObject json = new JSONObject(body);
                            JSONArray results = json.optJSONArray("results");
                            if (results != null && results.length() > 0) {
                                JSONObject first = results.getJSONObject(0);
                                lat = (float) first.getDouble("latitude");
                                lon = (float) first.getDouble("longitude");
                                resolvedCity = first.optString("name", targetCity.trim());
                            }
                        }
                    } catch (Exception ignored) {
                        // Use provided coords if geocoding fails
                    } finally {
                        if (conn != null) conn.disconnect();
                        conn = null;
                    }
                }

                String weatherEndpoint = "https://api.open-meteo.com/v1/forecast?latitude=" + lat
                        + "&longitude=" + lon
                        + "&current=temperature_2m,weather_code"
                        + "&daily=temperature_2m_max,temperature_2m_min"
                        + "&timezone=auto&forecast_days=1";
                conn = (HttpURLConnection) new URL(weatherEndpoint).openConnection();
                conn.setConnectTimeout(7000);
                conn.setReadTimeout(7000);
                if (conn.getResponseCode() != 200) return;

                JSONObject json = new JSONObject(readStream(conn));
                JSONObject current = json.getJSONObject("current");
                JSONObject daily = json.getJSONObject("daily");
                int cur = (int) Math.round(current.getDouble("temperature_2m"));
                int code = current.optInt("weather_code", 2);
                int hi = (int) Math.round(daily.getJSONArray("temperature_2m_max").getDouble(0));
                int lo = (int) Math.round(daily.getJSONArray("temperature_2m_min").getDouble(0));

                final WidgetWeatherData updated = new WidgetWeatherData();
                updated.city = resolvedCity;
                updated.currentTempC = cur;
                updated.highTempC = hi;
                updated.lowTempC = lo;
                updated.wmoCode = code;
                updated.condition = conditionForCode(code);
                updated.isLive = true;
                updated.lastUpdatedMs = System.currentTimeMillis();

                MAIN.post(() -> {
                    city = updated.city;
                    currentTempC = updated.currentTempC;
                    highTempC = updated.highTempC;
                    lowTempC = updated.lowTempC;
                    wmoCode = updated.wmoCode;
                    condition = updated.condition;
                    isLive = true;
                    lastUpdatedMs = updated.lastUpdatedMs;
                    if (callback != null) callback.onWeatherUpdated(this);
                });
            } catch (Exception ignored) {
                // Keep offline fallback values gracefully
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    private static String readStream(HttpURLConnection conn) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }
}
