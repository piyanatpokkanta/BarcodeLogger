package com.example.barcodelogger;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {

    private static final int REQ_EXPORT = 1001;
    private WebView webView;
    private String pendingCsv;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        webView = new WebView(this);
        setContentView(webView);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);          // localStorage: data stays on the device
        s.setAllowFileAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);

        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient()); // enables alert()/confirm()
        webView.addJavascriptInterface(new Bridge(), "Android");
        webView.loadUrl("file:///android_asset/index.html");
    }

    /** Called from JavaScript: window.Android.exportCsv(fileName, csvText) */
    private class Bridge {
        @JavascriptInterface
        public void exportCsv(final String fileName, final String csv) {
            runOnUiThread(() -> {
                pendingCsv = csv;
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("text/csv");
                i.putExtra(Intent.EXTRA_TITLE, fileName);
                try {
                    startActivityForResult(i, REQ_EXPORT);
                } catch (Exception e) {
                    notifyJs(false, "เครื่องนี้ไม่รองรับการเลือกที่บันทึกไฟล์");
                }
            });
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_EXPORT) return;
        if (resultCode != RESULT_OK || data == null || data.getData() == null || pendingCsv == null) {
            pendingCsv = null;
            return; // user cancelled
        }
        Uri uri = data.getData();
        try (OutputStream os = getContentResolver().openOutputStream(uri)) {
            if (os == null) throw new Exception("openOutputStream returned null");
            os.write(pendingCsv.getBytes(StandardCharsets.UTF_8));
            notifyJs(true, "");
        } catch (Exception e) {
            notifyJs(false, e.getMessage());
        } finally {
            pendingCsv = null;
        }
    }

    private void notifyJs(boolean ok, String msg) {
        String safe = msg == null ? "" : msg.replace("\\", "\\\\").replace("'", "\\'").replace("\n", " ");
        webView.evaluateJavascript("window.onExportResult && window.onExportResult(" + ok + ",'" + safe + "')", null);
    }

    @Override
    public void onBackPressed() {
        new android.app.AlertDialog.Builder(this)
                .setMessage("ออกจากแอป? (ข้อมูลยังอยู่ในเครื่อง)")
                .setPositiveButton("ออก", (d, w) -> finish())
                .setNegativeButton("ยกเลิก", null)
                .show();
    }
}
