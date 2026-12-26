package org.appitfire.fireops;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.ViewGroup;
import android.webkit.GeolocationPermissions;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.lang.ref.WeakReference;
import java.util.ArrayList;

/** A thin shell around the web app. The web app lives on GitHub Pages and updates itself. */
public class MainActivity extends Activity {
    private static WeakReference<MainActivity> cur = new WeakReference<>(null);
    private WebView web;
    private GeolocationPermissions.Callback geoCb;
    private String geoOrigin;
    private static final int PICK = 7;
    private ValueCallback<Uri[]> fileCb;

    static void ping() {
        final MainActivity m = cur.get();
        if (m == null || m.web == null) return;
        m.runOnUiThread(() -> m.web.evaluateJavascript("window.aifRefresh&&window.aifRefresh()", null));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        cur = new WeakReference<>(this);
        getWindow().setStatusBarColor(Color.parseColor("#14120F"));
        getWindow().setNavigationBarColor(Color.parseColor("#14120F"));
        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#14120F"));
        setContentView(web, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setGeolocationEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setUserAgentString(s.getUserAgentString() + " AppItFireAndroid/" + BuildConfig.VERSION_NAME);

        web.addJavascriptInterface(new Bridge(this), "AIF");
        final String host = Uri.parse(BuildConfig.START_URL).getHost();
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("file".equals(u.getScheme()) || host.equals(u.getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) {}
                return true;
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) v.loadUrl("file:///android_asset/offline.html");
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                ArrayList<String> types = new ArrayList<>();
                if (p.getAcceptTypes() != null) for (String t : p.getAcceptTypes())
                    if (t != null) for (String x : t.split(",")) if (x.trim().contains("/")) types.add(x.trim());
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType(types.size() == 1 ? types.get(0) : "*/*");
                if (types.size() > 1) i.putExtra(Intent.EXTRA_MIME_TYPES, types.toArray(new String[0]));
                i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, p.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE);
                try {
                    startActivityForResult(Intent.createChooser(i, "Choose a file"), PICK);
                } catch (Exception e) {
                    fileCb = null;
                    return false;
                }
                return true;
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    cb.invoke(origin, true, false);
                } else {
                    geoCb = cb;
                    geoOrigin = origin;
                    requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
                }
            }
        });

        if (b != null) web.restoreState(b);
        else web.loadUrl(BuildConfig.START_URL);
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code != PICK || fileCb == null) return;
        Uri[] out = null;
        if (result == RESULT_OK && data != null) {
            if (data.getClipData() != null && data.getClipData().getItemCount() > 0) {
                out = new Uri[data.getClipData().getItemCount()];
                for (int k = 0; k < out.length; k++) out[k] = data.getClipData().getItemAt(k).getUri();
            } else if (data.getData() != null) {
                out = new Uri[]{data.getData()};
            }
        }
        fileCb.onReceiveValue(out);
        fileCb = null;
    }

    @Override
    protected void onSaveInstanceState(Bundle o) {
        super.onSaveInstanceState(o);
        if (web != null) web.saveState(o);
    }

    @Override
    protected void onResume() {
        super.onResume();
        cur = new WeakReference<>(this);
        ping();
        Updater.maybeCheck(this);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        ping();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        if (code == 1 && geoCb != null) {
            geoCb.invoke(geoOrigin, r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED, false);
            geoCb = null;
        }
        ping();
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else moveTaskToBack(true);
    }
}
