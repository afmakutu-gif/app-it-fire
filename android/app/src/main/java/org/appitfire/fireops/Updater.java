package org.appitfire.fireops;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Checks the GitHub release page for a newer app build. The web part of the app updates itself silently.
 * Android only lets the user install a new app file, so this asks first and then opens the installer.
 */
final class Updater {
    private Updater() {}

    static void maybeCheck(Activity a) {
        long last = Store.lastUpdateCheck(a);
        if (System.currentTimeMillis() - last < 12L * 3600 * 1000) return;
        check(a, false);
    }

    static void check(final Activity a, final boolean manual) {
        Store.setLastUpdateCheck(a, System.currentTimeMillis());
        new Thread(() -> {
            try {
                URL u = new URL("https://api.github.com/repos/" + BuildConfig.REPO + "/releases/latest");
                HttpURLConnection c = (HttpURLConnection) u.openConnection();
                c.setRequestProperty("Accept", "application/vnd.github+json");
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                if (c.getResponseCode() != 200) {
                    if (manual) toast(a, "No update information found yet");
                    return;
                }
                StringBuilder sb = new StringBuilder();
                try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()))) {
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line);
                }
                JSONObject j = new JSONObject(sb.toString());
                String tag = j.getString("tag_name");
                int remote = Integer.parseInt(tag.replaceAll("[^0-9]", ""));
                if (remote <= BuildConfig.VERSION_CODE) {
                    if (manual) toast(a, "You have the latest version");
                    return;
                }
                String url = null;
                JSONArray assets = j.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject as = assets.getJSONObject(i);
                        if (as.optString("name").endsWith(".apk")) url = as.optString("browser_download_url");
                    }
                }
                if (url == null) return;
                final String fu = url, ft = tag;
                a.runOnUiThread(() -> prompt(a, ft, fu));
            } catch (Exception e) {
                if (manual) toast(a, "Could not check for updates");
            }
        }).start();
    }

    private static void toast(Activity a, String m) {
        a.runOnUiThread(() -> Toast.makeText(a, m, Toast.LENGTH_LONG).show());
    }

    private static void prompt(Activity a, String tag, String url) {
        if (a.isFinishing()) return;
        new AlertDialog.Builder(a)
                .setTitle("Update available")
                .setMessage("A new version of APP IT FIRE is ready (" + tag + "). Download and install it now? Your data stays on this phone.")
                .setPositiveButton("Update", (d, w) -> download(a, url))
                .setNegativeButton("Later", null)
                .show();
    }

    private static void download(Activity a, String url) {
        if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(a, "Allow installing from this app, then tap Update again", Toast.LENGTH_LONG).show();
            a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.getPackageName())));
            return;
        }
        File f = new File(a.getExternalFilesDir(null), "update.apk");
        if (f.exists()) //noinspection ResultOfMethodCallIgnored
            f.delete();
        DownloadManager dm = (DownloadManager) a.getSystemService(Context.DOWNLOAD_SERVICE);
        DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
        r.setTitle("APP IT FIRE update");
        r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        r.setDestinationInExternalFilesDir(a, null, "update.apk");
        final long id = dm.enqueue(r);
        Toast.makeText(a, "Downloading the update", Toast.LENGTH_SHORT).show();
        BroadcastReceiver rec = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                if (i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1) != id) return;
                try { c.unregisterReceiver(this); } catch (Exception ignored) {}
                try {
                    Uri uri = FileProvider.getUriForFile(c, c.getPackageName() + ".files", new File(c.getExternalFilesDir(null), "update.apk"));
                    Intent in = new Intent(Intent.ACTION_VIEW);
                    in.setDataAndType(uri, "application/vnd.android.package-archive");
                    in.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(in);
                } catch (Exception e) {
                    Toast.makeText(c, "Could not open the installer", Toast.LENGTH_LONG).show();
                }
            }
        };
        IntentFilter fil = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        if (Build.VERSION.SDK_INT >= 33) a.getApplicationContext().registerReceiver(rec, fil, Context.RECEIVER_EXPORTED);
        else a.getApplicationContext().registerReceiver(rec, fil);
    }
}
