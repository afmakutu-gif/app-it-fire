package org.appitfire.fireops;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import org.json.JSONArray;
import org.json.JSONObject;

/** Sets phone alarms for reminders so they ring even when the app is closed. */
final class Sched {
    private Sched() {}

    static void apply(Context c, JSONArray list) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            JSONArray old = Store.schedIds(c);
            for (int i = 0; i < old.length(); i++) {
                int rc = old.optInt(i);
                PendingIntent pi = PendingIntent.getBroadcast(c, rc, new Intent(c, ReminderReceiver.class),
                        PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
                if (pi != null) { am.cancel(pi); pi.cancel(); }
            }
            JSONArray ids = new JSONArray();
            long now = System.currentTimeMillis();
            for (int i = 0; i < list.length(); i++) {
                JSONObject o = list.getJSONObject(i);
                long at = o.optLong("at", 0);
                if (at <= now) continue;
                int rc = Math.abs(o.optString("id", "x" + i).hashCode()) % 100000 + 100;
                Intent in = new Intent(c, ReminderReceiver.class);
                in.putExtra("t", o.optString("t", "APP IT FIRE"));
                in.putExtra("x", o.optString("x", ""));
                in.putExtra("rc", rc);
                PendingIntent pi = PendingIntent.getBroadcast(c, rc, in, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                ids.put(rc);
            }
            Store.setSchedIds(c, ids);
            Store.setSched(c, list);
        } catch (Exception ignored) {}
    }
}
