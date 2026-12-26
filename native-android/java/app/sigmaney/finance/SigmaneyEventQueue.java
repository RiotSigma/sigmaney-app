package app.sigmaney.finance;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;

public final class SigmaneyEventQueue {
    private static final String PREFS_NAME = "sigmaney_auto_capture_prefs";
    private static final String KEY_QUEUE = "pending_events_json";
    private static final String KEY_SEEN_KEYS = "seen_sbn_keys_json";
    private static final String KEY_DEBUG_RING = "debug_log_ring_json";
    private static final int MAX_EVENTS = 150;
    private static final int MAX_SEEN_KEYS = 120;
    private static final int MAX_DEBUG_LINES = 6;
    private static final long DEDUP_WINDOW_MS = 5000L;

    private SigmaneyEventQueue() {}

    public static synchronized boolean markSbnIfNew(Context ctx, String sbnFingerprint) {
        if (ctx == null || sbnFingerprint == null || sbnFingerprint.isEmpty()) return true;
        SharedPreferences prefs = ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        JSONArray arr;
        try {
            arr = new JSONArray(prefs.getString(KEY_SEEN_KEYS, "[]"));
        } catch (Exception e) {
            arr = new JSONArray();
        }
        for (int i = 0; i < arr.length(); i++) {
            if (sbnFingerprint.equals(arr.optString(i, ""))) {
                return false;
            }
        }
        arr.put(sbnFingerprint);
        if (arr.length() > MAX_SEEN_KEYS) {
            JSONArray trimmed = new JSONArray();
            for (int i = arr.length() - MAX_SEEN_KEYS; i < arr.length(); i++) {
                trimmed.put(arr.opt(i));
            }
            arr = trimmed;
        }
        prefs.edit().putString(KEY_SEEN_KEYS, arr.toString()).commit();
        return true;
    }

    public static synchronized void appendDebugLog(Context ctx, String msg) {
        if (ctx == null || msg == null || msg.isEmpty()) return;
        SharedPreferences prefs = ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        JSONArray arr;
        try {
            arr = new JSONArray(prefs.getString(KEY_DEBUG_RING, "[]"));
        } catch (Exception e) {
            arr = new JSONArray();
        }
        arr.put(msg);
        if (arr.length() > MAX_DEBUG_LINES) {
            JSONArray trimmed = new JSONArray();
            for (int i = arr.length() - MAX_DEBUG_LINES; i < arr.length(); i++) {
                trimmed.put(arr.opt(i));
            }
            arr = trimmed;
        }
        prefs.edit().putString(KEY_DEBUG_RING, arr.toString()).apply();
    }

    public static synchronized String getDebugLog(Context ctx) {
        if (ctx == null) return "";
        SharedPreferences prefs = ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_DEBUG_RING, "[]"));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < arr.length(); i++) {
                String s = arr.optString(i, "");
                if (!s.isEmpty()) {
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(s);
                }
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static synchronized void enqueue(Context ctx, JSONObject eventObj) {
        if (ctx == null || eventObj == null) return;
        SharedPreferences prefs = ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        JSONArray arr;
        try {
            arr = new JSONArray(prefs.getString(KEY_QUEUE, "[]"));
        } catch (Exception e) {
            arr = new JSONArray();
        }

        // Отсекаем мгновенные технические дубли одного и того же уведомления Android
        String newPkg = eventObj.optString("packageName", "");
        String newTitle = eventObj.optString("title", "");
        String newText = eventObj.optString("text", "");
        long newTs = eventObj.optLong("timestamp", System.currentTimeMillis());

        for (int i = Math.max(0, arr.length() - 10); i < arr.length(); i++) {
            JSONObject prev = arr.optJSONObject(i);
            if (prev == null) continue;
            long prevTs = prev.optLong("timestamp", 0L);
            if (Math.abs(newTs - prevTs) <= DEDUP_WINDOW_MS
                    && newPkg.equals(prev.optString("packageName", ""))
                    && newTitle.equals(prev.optString("title", ""))
                    && newText.equals(prev.optString("text", ""))) {
                return;
            }
        }

        arr.put(eventObj);
        if (arr.length() > MAX_EVENTS) {
            JSONArray trimmed = new JSONArray();
            for (int i = arr.length() - MAX_EVENTS; i < arr.length(); i++) {
                trimmed.put(arr.opt(i));
            }
            arr = trimmed;
        }
        prefs.edit().putString(KEY_QUEUE, arr.toString()).commit();
    }

    public static synchronized JSONArray drain(Context ctx) {
        if (ctx == null) return new JSONArray();
        SharedPreferences prefs = ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        JSONArray arr;
        try {
            arr = new JSONArray(prefs.getString(KEY_QUEUE, "[]"));
        } catch (Exception e) {
            arr = new JSONArray();
        }
        prefs.edit().putString(KEY_QUEUE, "[]").commit();
        return arr;
    }

    public static synchronized int count(Context ctx) {
        if (ctx == null) return 0;
        SharedPreferences prefs = ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        try {
            return new JSONArray(prefs.getString(KEY_QUEUE, "[]")).length();
        } catch (Exception e) {
            return 0;
        }
    }
}
