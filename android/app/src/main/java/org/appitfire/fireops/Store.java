package org.appitfire.fireops;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

/** Small on-device store: captured group messages, groups seen, groups chosen, reminder schedule. */
final class Store {
    private Store() {}

    private static SharedPreferences p(Context c) {
        return c.getApplicationContext().getSharedPreferences("aif", Context.MODE_PRIVATE);
    }

    private static JSONArray arr(Context c, String k) {
        try { return new JSONArray(p(c).getString(k, "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    private static JSONObject obj(Context c, String k) {
        try { return new JSONObject(p(c).getString(k, "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    static synchronized JSONArray inbox(Context c) { return arr(c, "inbox"); }

    /** Returns true when the message is new. Duplicate notifications for the same message are dropped. */
    static synchronized boolean addMessage(Context c, String group, String sender, String text, long ts) {
        try {
            String key = group + "|" + sender + "|" + text + "|" + (ts / 1000);
            JSONArray seen = arr(c, "seen");
            for (int i = 0; i < seen.length(); i++) if (key.equals(seen.optString(i))) return false;
            seen.put(key);
            JSONArray trimmed = new JSONArray();
            int from = Math.max(0, seen.length() - 400);
            for (int i = from; i < seen.length(); i++) trimmed.put(seen.optString(i));
            JSONObject m = new JSONObject();
            m.put("id", Math.abs(key.hashCode()) + "-" + ts);
            m.put("group", group);
            m.put("sender", sender == null ? "" : sender);
            m.put("text", text);
            m.put("ts", ts);
            JSONArray in = arr(c, "inbox");
            in.put(m);
            JSONArray in2 = new JSONArray();
            int f2 = Math.max(0, in.length() - 200);
            for (int i = f2; i < in.length(); i++) in2.put(in.get(i));
            p(c).edit().putString("seen", trimmed.toString()).putString("inbox", in2.toString()).apply();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static synchronized void ack(Context c, JSONArray ids) {
        try {
            JSONArray in = arr(c, "inbox"), keep = new JSONArray();
            for (int i = 0; i < in.length(); i++) {
                JSONObject m = in.getJSONObject(i);
                boolean drop = false;
                for (int k = 0; k < ids.length(); k++) if (m.optString("id").equals(ids.optString(k))) drop = true;
                if (!drop) keep.put(m);
            }
            p(c).edit().putString("inbox", keep.toString()).apply();
        } catch (Exception ignored) {}
    }

    static synchronized void seeGroup(Context c, String name) {
        try {
            JSONObject g = obj(c, "groups");
            g.put(name, g.optInt(name, 0) + 1);
            p(c).edit().putString("groups", g.toString()).apply();
        } catch (Exception ignored) {}
    }

    static synchronized JSONArray groups(Context c) {
        JSONArray out = new JSONArray();
        try {
            JSONObject g = obj(c, "groups");
            JSONArray w = arr(c, "watched");
            java.util.Iterator<String> it = g.keys();
            while (it.hasNext()) {
                String n = it.next();
                boolean on = false;
                for (int i = 0; i < w.length(); i++) if (n.equals(w.optString(i))) on = true;
                JSONObject o = new JSONObject();
                o.put("name", n);
                o.put("n", g.optInt(n, 0));
                o.put("watched", on);
                out.put(o);
            }
        } catch (Exception ignored) {}
        return out;
    }

    static synchronized void setWatched(Context c, JSONArray names) {
        p(c).edit().putString("watched", names.toString()).apply();
    }

    static synchronized boolean isWatched(Context c, String name) {
        JSONArray w = arr(c, "watched");
        for (int i = 0; i < w.length(); i++) if (name.equals(w.optString(i))) return true;
        return false;
    }

    static synchronized void setSched(Context c, JSONArray a) { p(c).edit().putString("sched", a.toString()).apply(); }
    static synchronized JSONArray sched(Context c) { return arr(c, "sched"); }
    static synchronized void setSchedIds(Context c, JSONArray a) { p(c).edit().putString("schedIds", a.toString()).apply(); }
    static synchronized JSONArray schedIds(Context c) { return arr(c, "schedIds"); }
    static long lastUpdateCheck(Context c) { return p(c).getLong("lastUpd", 0); }
    static void setLastUpdateCheck(Context c, long t) { p(c).edit().putLong("lastUpd", t).apply(); }
}
