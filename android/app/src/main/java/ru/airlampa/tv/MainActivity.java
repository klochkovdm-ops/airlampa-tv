package ru.airlampa.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.webkit.WebViewAssetLoader;

public class MainActivity extends Activity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final String START = "https://" + HOST + "/assets/lampa/index.html";
    private WebView web;
    private View fullVideo;
    private WebChromeClient.CustomViewCallback fullCallback;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(29,31,32));
        web.setFocusable(true);
        web.setFocusableInTouchMode(true);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setUserAgentString(s.getUserAgentString() + " Android TV AirLampa/0.1.0");
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this)).build();
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if (!r.isForMainFrame()) return false;
                Uri u = r.getUrl();
                if ("https".equals(u.getScheme()) && HOST.equals(u.getHost())) return false;
                if ("https".equals(u.getScheme())) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, u)); }
                    catch (Exception e) { Log.w("AirLampa", "No external browser"); }
                }
                return true;
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                Log.w("AirLampa", "Web request failed: " + e.getErrorCode());
                if (r.isForMainFrame()) new AlertDialog.Builder(MainActivity.this)
                    .setMessage("Не удалось открыть AirLampa. Код: " + e.getErrorCode())
                    .setPositiveButton("Повторить", (d,w) -> web.loadUrl(START))
                    .setNegativeButton("Выход", (d,w) -> finish()).show();
            }
            @Override public void onReceivedHttpError(WebView v, WebResourceRequest r, WebResourceResponse e) {
                Log.w("AirLampa", "HTTP status " + e.getStatusCode());
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onConsoleMessage(ConsoleMessage m) {
                if (m.messageLevel() == ConsoleMessage.MessageLevel.ERROR) Log.w("AirLampa", "Web script error");
                return true;
            }
            @Override public void onShowCustomView(View v, CustomViewCallback callback) {
                if (fullVideo != null) { callback.onCustomViewHidden(); return; }
                fullVideo = v; fullCallback = callback; setContentView(v);
            }
            @Override public void onHideCustomView() { closeVideo(); }
        });
        setContentView(web);
        web.requestFocus();
        web.loadUrl(START);
    }

    private void closeVideo() {
        if (fullVideo == null) return;
        fullVideo = null;
        setContentView(web);
        if (fullCallback != null) fullCallback.onCustomViewHidden();
        fullCallback = null;
        web.requestFocus();
    }

    @Override public void onBackPressed() {
        if (fullVideo != null) { closeVideo(); return; }
        web.evaluateJavascript("(function(){if(document.activeElement && /^(INPUT|TEXTAREA)$/.test(document.activeElement.tagName)){document.activeElement.blur();return true;} if(window.Lampa && Lampa.Controller){Lampa.Controller.back();return true;}return false;})()", result -> {
            if (!"true".equals(result)) new AlertDialog.Builder(this).setMessage("Закрыть AirLampa?")
                .setPositiveButton("Да", (d,w)->finish()).setNegativeButton("Нет",null).show();
        });
    }
    @Override protected void onPause() { super.onPause(); if(web!=null) web.onPause(); }
    @Override protected void onResume() { super.onResume(); if(web!=null) web.onResume(); }
    @Override protected void onDestroy() {
        if (web != null) { web.stopLoading(); web.destroy(); web=null; }
        super.onDestroy();
    }
}
