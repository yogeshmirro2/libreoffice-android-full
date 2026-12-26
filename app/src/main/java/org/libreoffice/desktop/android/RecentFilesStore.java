package org.libreoffice.desktop.android;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public final class RecentFilesStore {
    private static final String PREFS = "lo_recent_files";
    private static final String KEY_ITEMS = "items";
    private static final int MAX_ITEMS = 25;

    public static final class Entry {
        public final String uri;
        public final String name;
        public final String ext;
        public final long lastOpened;

        public Entry(String uri, String name, String ext, long lastOpened) {
            this.uri = uri;
            this.name = name;
            this.ext = ext;
            this.lastOpened = lastOpened;
        }
    }

    private RecentFilesStore() {}

    public static List<Entry> list(Context context) {
        List<Entry> out = new ArrayList<>();
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_ITEMS, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                out.add(new Entry(
                        o.optString("uri"),
                        o.optString("name"),
                        o.optString("ext"),
                        o.optLong("ts")
                ));
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public static void add(Context context, String uri, String name, String ext) {
        List<Entry> items = list(context);
        List<Entry> next = new ArrayList<>();
        next.add(new Entry(uri, name, ext == null ? "" : ext.toLowerCase(), System.currentTimeMillis()));
        for (Entry e : items) {
            if (!e.uri.equals(uri) && next.size() < MAX_ITEMS) {
                next.add(e);
            }
        }
        save(context, next);
    }

    public static void remove(Context context, String uri) {
        List<Entry> items = list(context);
        List<Entry> next = new ArrayList<>();
        for (Entry e : items) {
            if (!e.uri.equals(uri)) next.add(e);
        }
        save(context, next);
    }

    private static void save(Context context, List<Entry> items) {
        JSONArray arr = new JSONArray();
        try {
            for (Entry e : items) {
                JSONObject o = new JSONObject();
                o.put("uri", e.uri);
                o.put("name", e.name);
                o.put("ext", e.ext);
                o.put("ts", e.lastOpened);
                arr.put(o);
            }
        } catch (Exception ignored) {
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_ITEMS, arr.toString()).apply();
    }
}
