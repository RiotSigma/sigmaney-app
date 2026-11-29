package app.sigmaney.finance;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;

public final class SigmaneyEventQueue {
    private static final String PREFS_NAME = "sigmaney_auto_capture_prefs";
    private static final String KEY_QUEUE = "pending_events_json";
    private static final int MAX_EVENTS = 100;

    private SigmaneyEventQueue() {}

    public static synchronized void enqueue(Context ctx, JSONObject eventObj) {
        if (ctx == null || eventObj == null) return;
        SharedPreferences prefs = ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        JSONArray arr;
        try {
            arr = new JSONArray(prefs.getString(KEY_QUEUE, "[]"));
        } catch (Exception e) {
            arr = new JSONArray();
        }
        arr.put(eventObj);
        if (arr.length() > MAX_EVENTS) {
            JSONArray trimmed = new JSONArray();
            for (int i = arr.length() - MAX_EVENTS; i < arr.length(); i++) {
                trimmed.put(arr.opt(i));
            }
            arr = trimmed;
        }
        prefs.edit().putString(KEY_QUEUE, arr.toString()).apply();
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
        prefs.edit().putString(KEY_QUEUE, "[]").apply();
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
