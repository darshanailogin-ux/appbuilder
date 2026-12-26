package com.growthdesk.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import android.webkit.JsResult;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.InputStream;

public class MainActivity extends Activity {
    private static final int FILE_REQ = 1;
    private static final String LOCAL = "file:///android_asset/index.html";
    private WebView web;
    private ValueCallback<Uri[]> fileCb;
    private String appHost = "";
    private boolean fellBack = false;

    // Reads the hosted address from assets/url.txt. Blank or a line that does not start with http means: use the built-in copy.
    private String hostedUrl() {
        try {
            InputStream in = getAssets().open("url.txt");
            byte[] bb = new byte[in.available()];
            in.read(bb);
            in.close();
            for (String line : new String(bb, "UTF-8").split("\\r?\\n")) {
                line = line.trim();
                if (line.startsWith("http")) return line;
            }
        } catch (Exception e) {
        }
        return "";
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setSupportZoom(false);
        s.setUserAgentString(s.getUserAgentString() + " GrowthDeskApp/2.30");
        s.setMediaPlaybackRequiresUserGesture(false);
        web.addJavascriptInterface(new Bridge(), "GDApp");
        try { getWindow().setStatusBarColor(Color.parseColor("#0f766e")); } catch (Exception e) { }
        final String hosted = hostedUrl();
        if (!hosted.isEmpty()) appHost = Uri.parse(hosted).getHost();
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                String sc = u.getScheme();
                if (appHost != null && !appHost.isEmpty() && appHost.equals(u.getHost())) return false;
                if ("http".equals(sc) || "https".equals(sc) || "mailto".equals(sc)) {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));
                    return true;
                }
                return false;
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                // Offline or the hosted page is down: open the copy built into the app.
                if (r.isForMainFrame() && !fellBack && !hosted.isEmpty()) {
                    fellBack = true;
                    v.loadUrl(LOCAL);
                }
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                try {
                    startActivityForResult(p.createIntent(), FILE_REQ);
                } catch (Exception e) {
                    fileCb = null;
                    return false;
                }
                return true;
            }

            // The app uses confirm() before deleting. Without this, every Delete button does nothing in the Android app.
            @Override
            public boolean onJsConfirm(WebView w, String url, String msg, final JsResult res) {
                new AlertDialog.Builder(MainActivity.this)
                        .setMessage(msg)
                        .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int i) { res.confirm(); }
                        })
                        .setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int i) { res.cancel(); }
                        })
                        .setOnCancelListener(new DialogInterface.OnCancelListener() {
                            public void onCancel(DialogInterface d) { res.cancel(); }
                        })
                        .show();
                return true;
            }

            @Override
            public boolean onJsAlert(WebView w, String url, String msg, final JsResult res) {
                new AlertDialog.Builder(MainActivity.this)
                        .setMessage(msg)
                        .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int i) { res.confirm(); }
                        })
                        .setOnCancelListener(new DialogInterface.OnCancelListener() {
                            public void onCancel(DialogInterface d) { res.confirm(); }
                        })
                        .show();
                return true;
            }
        });
        if (b != null) {
            web.restoreState(b);
        } else if (!hosted.isEmpty()) {
            // time stamp so a fresh copy is fetched every time the app opens
            web.loadUrl(hosted + (hosted.contains("?") ? "&" : "?") + "t=" + System.currentTimeMillis());
        } else {
            web.loadUrl(LOCAL);
        }
    }

    // Lets the page save files (backups, exports) into the phone's Downloads folder.
    private class Bridge {
        @JavascriptInterface
        public void save(String name, String mime, String b64) {
            try {
                byte[] data = Base64.decode(b64, Base64.DEFAULT);
                String safe = name.replaceAll("[^A-Za-z0-9._ -]", "_");
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Downloads.DISPLAY_NAME, safe);
                    v.put(MediaStore.Downloads.MIME_TYPE, mime);
                    android.net.Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                    OutputStream o = getContentResolver().openOutputStream(u);
                    o.write(data);
                    o.close();
                } else {
                    File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                    dir.mkdirs();
                    FileOutputStream o = new FileOutputStream(new File(dir, safe));
                    o.write(data);
                    o.close();
                }
            } catch (Exception e) {
                final String m = String.valueOf(e.getMessage());
                runOnUiThread(new Runnable() {
                    public void run() { Toast.makeText(MainActivity.this, "Could not save: " + m, Toast.LENGTH_LONG).show(); }
                });
            }
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req == FILE_REQ && fileCb != null) {
            fileCb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
            fileCb = null;
        } else {
            super.onActivityResult(req, res, data);
        }
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("(function(){try{return window.gdBack?window.gdBack():false}catch(e){return false}})()", new ValueCallback<String>() {
            @Override
            public void onReceiveValue(String v) {
                if (!"true".equals(v)) moveTaskToBack(true);
            }
        });
    }
}
