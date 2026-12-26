package org.appitfire.fireops;

import android.Manifest;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;

import org.json.JSONArray;
import org.json.JSONObject;

/** What the web app can ask the phone to do. Exposed to the page as window.AIF. */
public class Bridge {
    private final MainActivity a;

    Bridge(MainActivity a) { this.a = a; }

    private boolean listenerOn() {
        String s = Settings.Secure.getString(a.getContentResolver(), "enabled_notification_listeners");
        return s != null && s.contains(a.getPackageName());
    }

    @JavascriptInterface
    public String info() {
        try {
            JSONObject o = new JSONObject();
            o.put("name", BuildConfig.VERSION_NAME);
            o.put("code", BuildConfig.VERSION_CODE);
            o.put("listener", listenerOn());
            NotificationManager nm = (NotificationManager) a.getSystemService(Context.NOTIFICATION_SERVICE);
            o.put("notif", nm != null && nm.areNotificationsEnabled());
            return o.toString();
        } catch (Exception e) { return "{}"; }
    }

    @JavascriptInterface
    public String inbox() { return Store.inbox(a).toString(); }

    @JavascriptInterface
    public void ack(String json) {
        try { Store.ack(a, new JSONArray(json)); } catch (Exception ignored) {}
    }

    @JavascriptInterface
    public String groups() { return Store.groups(a).toString(); }

    @JavascriptInterface
    public void setWatched(String json) {
        try { Store.setWatched(a, new JSONArray(json)); } catch (Exception ignored) {}
    }

    @JavascriptInterface
    public void openListenerSettings() {
        a.runOnUiThread(() -> {
            try { a.startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")); }
            catch (Exception e) { a.startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        });
    }

    @JavascriptInterface
    public void requestNotifPermission() {
        a.runOnUiThread(() -> {
            if (Build.VERSION.SDK_INT >= 33) {
                a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2);
            } else {
                Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                i.putExtra(Settings.EXTRA_APP_PACKAGE, a.getPackageName());
                a.startActivity(i);
            }
        });
    }

    /** s is "title|text". */
    @JavascriptInterface
    public void notify(String s) {
        String t = "APP IT FIRE", x = s == null ? "" : s;
        int k = x.indexOf('|');
        if (k >= 0) { t = x.substring(0, k); x = x.substring(k + 1); }
        Notifier.post(a, (int) (System.currentTimeMillis() % 100000) + 300000, t, x);
    }

    @JavascriptInterface
    public void schedule(String json) {
        try { Sched.apply(a, new JSONArray(json)); } catch (Exception ignored) {}
    }

    @JavascriptInterface
    public void share(String text) {
        a.runOnUiThread(() -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, text);
            a.startActivity(Intent.createChooser(i, "Share APP IT FIRE"));
        });
    }

    @JavascriptInterface
    public void shareFile(String b64, String name, String mime, String caption) {
        try {
            java.io.File dir = new java.io.File(a.getCacheDir(), "shared");
            dir.mkdirs();
            String safe = name.replaceAll("[^A-Za-z0-9._-]", "_");
            java.io.File f = new java.io.File(dir, safe);
            byte[] bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT);
            try (java.io.FileOutputStream o = new java.io.FileOutputStream(f)) { o.write(bytes); }
            final Uri u = androidx.core.content.FileProvider.getUriForFile(a, a.getPackageName() + ".files", f);
            a.runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType(mime);
                i.putExtra(Intent.EXTRA_STREAM, u);
                if (caption != null && caption.length() > 0) i.putExtra(Intent.EXTRA_TEXT, caption);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                a.startActivity(Intent.createChooser(i, "Share APP IT FIRE"));
            });
        } catch (Exception ignored) {}
    }

    @JavascriptInterface
    public void shareImage(String b64, String name, String caption) { shareFile(b64, name, "image/png", caption); }

    /** Tells the web app that this shell can open a file picker. */
    @JavascriptInterface
    public boolean canPickFiles() { return true; }

    /** Hides or shows the phone's status and navigation bars, for the simulator's full screen. */
    @JavascriptInterface
    @SuppressWarnings("deprecation")
    public void immersive(final boolean on) {
        a.runOnUiThread(() -> {
            Window w = a.getWindow();
            if (Build.VERSION.SDK_INT >= 28) {
                WindowManager.LayoutParams lp = w.getAttributes();
                lp.layoutInDisplayCutoutMode = on
                        ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                        : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT;
                w.setAttributes(lp);
            }
            w.getDecorView().setSystemUiVisibility(on
                    ? View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    : View.SYSTEM_UI_FLAG_VISIBLE);
        });
    }

    @JavascriptInterface
    public void checkUpdate() { Updater.check(a, true); }

    @JavascriptInterface
    public void openUrl(String u) {
        a.runOnUiThread(() -> {
            try { a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } catch (Exception ignored) {}
        });
    }
}
