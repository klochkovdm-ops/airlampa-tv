package ru.airlampa.tv;

import android.app.Activity;
import android.view.KeyEvent;
import android.net.http.SslError;
import android.webkit.SslErrorHandler;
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
    private Diagnostics diagnostics;
    private NativeClient nativeClient;
    private UpdateManager updates;
    private View fullVideo;
    private AlertDialog syncSettings;
    private WebChromeClient.CustomViewCallback fullCallback;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        diagnostics = new Diagnostics(this);
        updates = new UpdateManager(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(7,21,40));
        web.setFocusable(true);
        web.setFocusableInTouchMode(true);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        // HTTP endpoints are permitted. TLS verification and WebView CORS remain enabled.
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setUserAgentString(s.getUserAgentString() + " Android TV AirLampa/" + updates.version());
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this)).build();
        nativeClient = new NativeClient(this, web, diagnostics);
        nativeClient.install();
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                Uri target = r.getUrl();
                WebResourceResponse response = loader.shouldInterceptRequest(target);
                if (HOST.equals(r.getUrl().getHost()) && response == null) {
                    diagnostics.localMiss(r.getUrl());
                    return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found",
                        java.util.Collections.emptyMap(), new java.io.ByteArrayInputStream(new byte[0]));
                }
                return response;
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if (!r.isForMainFrame()) return false;
                Uri u = r.getUrl();
                if ("airlampa".equals(u.getScheme())) {
                    if ("vlc".equals(u.getHost())) openVlc(u.getQueryParameter("url"));
                    return true;
                }
                if ("https".equals(u.getScheme()) && HOST.equals(u.getHost())) return false;
                if (("https".equalsIgnoreCase(u.getScheme()) || "http".equalsIgnoreCase(u.getScheme()))
                        && u.getHost() != null && u.getUserInfo() == null) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, u)); }
                    catch (Exception e) { Log.w("AirLampa", "No external browser"); }
                }
                return true;
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                diagnostics.webError(r.getUrl(), e.getErrorCode());
                if (r.isForMainFrame()) new AlertDialog.Builder(MainActivity.this)
                    .setMessage("Не удалось открыть Lampa. Код: " + e.getErrorCode())
                    .setPositiveButton("Повторить", (d,w) -> web.loadUrl(START))
                    .setNegativeButton("Выход", (d,w) -> finish()).show();
            }
            @Override public void onReceivedSslError(WebView v, SslErrorHandler handler, SslError error) {
                diagnostics.sslError(error.getPrimaryError());
                handler.cancel();
            }
            @Override public void onReceivedHttpError(WebView v, WebResourceRequest r, WebResourceResponse e) {
                diagnostics.httpError(r, e);
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onConsoleMessage(ConsoleMessage m) {
                if ("AIRLAMPA_UPDATE_OPEN".equals(m.message()) && m.sourceId()!=null
                    && m.sourceId().startsWith("https://" + HOST + "/assets/lampa/")) {
                    runOnUiThread(() -> updates.menu());
                } else if ("AIRLAMPA_SYNC_OPEN".equals(m.message()) && m.sourceId()!=null
                    && m.sourceId().startsWith("https://" + HOST + "/assets/lampa/")) {
                    runOnUiThread(() -> {
                        if(isFinishing() || (syncSettings!=null && syncSettings.isShowing()))return;
                        syncSettings=SyncPlaybackActivity.settings(MainActivity.this,false,null);
                    });
                } else if ("AIRLAMPA_JS_BRIDGE_READY".equals(m.message()) && m.sourceId()!=null
                    && m.sourceId().startsWith("https://" + HOST + "/assets/lampa/")) {
                    diagnostics.jsReady();
                } else diagnostics.console(m.message());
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
        web.postDelayed(() -> { if (updates != null) updates.startup(); }, 2500);
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU && event.getRepeatCount() == 0) {
            diagnostics.show();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private static boolean isLocalTorrServer(Uri u) {
        return ("127.0.0.1".equals(u.getHost()) || "localhost".equalsIgnoreCase(u.getHost()))
            && u.getPort() == 8090 && u.getUserInfo() == null;
    }

    private static final int VLC_REQUEST=4302;

    private static final class LocalSelection {
        final String hash;
        final int index;
        LocalSelection(String hash,int index){this.hash=hash;this.index=index;}
    }
    private static LocalSelection localSelection(Uri media) {
        if (!"http".equalsIgnoreCase(media.getScheme()) || !isLocalTorrServer(media)
            || media.getPath()==null || !media.getPath().startsWith("/stream/")) return null;
        try {
            String hash=media.getQueryParameter("link");
            String index=media.getQueryParameter("index");
            if(hash==null||!hash.matches("(?i)[0-9a-f]{40}|[0-9a-f]{64}")||
               index==null||!index.matches("[0-9]{1,9}")) return null;
            return new LocalSelection(hash,Integer.parseInt(index));
        } catch(RuntimeException e){return null;}
    }

    void openVlc(String raw) {
        diagnostics.vlcEvent("NATIVE REQUEST");
        if (raw == null || raw.length() > 32768 || raw.isEmpty()) {
            diagnostics.vlcEvent("INVALID URL");
            new AlertDialog.Builder(this).setMessage("VLC: отсутствует адрес видео.").setPositiveButton("OK",null).show();
            return;
        }
        final Uri media;
        try {
            java.net.URI parsed = new java.net.URI(raw);
            String scheme = parsed.getScheme();
            if (!("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))
                    || parsed.getHost() == null || parsed.getUserInfo() != null) throw new IllegalArgumentException();
            media = Uri.parse(raw);
        } catch (Exception e) {
            diagnostics.vlcEvent("INVALID URL");
            new AlertDialog.Builder(this).setMessage("VLC: неподдерживаемый адрес видео.")
                .setPositiveButton("OK",null).show();
            return;
        }
        LocalSelection selected=localSelection(media);
        if(selected!=null){
            diagnostics.vlcEvent("LOCAL DIRECT");
            launchVlc(media);
        }else{
            new AlertDialog.Builder(this).setTitle(SyncPlaybackActivity.enabled(this)?"Открыть во встроенном VLC?":"Открыть в VLC?")
                .setMessage("Источник: "+media.getHost())
                .setPositiveButton("Открыть",(d,w)->launchVlc(media))
                .setNegativeButton("Отмена",null).show();
        }
    }

    private void launchVlc(Uri media){
        boolean local="http".equalsIgnoreCase(media.getScheme())&&isLocalTorrServer(media);
        Uri target=local?media.buildUpon().encodedAuthority("127.0.0.1:8090").build():media;
        if(SyncPlaybackActivity.enabled(this)){
            try {
                startActivity(new Intent(this,SyncPlaybackActivity.class).setData(target));
                diagnostics.vlcEvent("BUILT IN START");
            } catch(RuntimeException e) {
                diagnostics.vlcEvent("BUILT IN LAUNCH ERROR");
                new AlertDialog.Builder(this).setMessage("Не удалось открыть встроенный VLC. Отключите его в настройках.").setPositiveButton("OK",null).show();
            }
            return;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(target, "video/*");
        intent.setPackage("org.videolan.vlc");
        if(local)intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            if(local)startActivity(intent);else startActivityForResult(intent,VLC_REQUEST);
            diagnostics.console("AIRLAMPA_VLC_STARTED");
            if(local)diagnostics.vlcEvent("LOCAL NEW TASK");
        } catch (android.content.ActivityNotFoundException e) {
            try {
                Intent fallback=new Intent(Intent.ACTION_VIEW,target);
                fallback.setPackage("org.videolan.vlc");
                if(local){fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(fallback);}
                else startActivityForResult(fallback,VLC_REQUEST);
                diagnostics.vlcEvent("HANDOFF URI ONLY");
            } catch (RuntimeException failed) {
                diagnostics.vlcEvent("ACTIVITY UNAVAILABLE");
                new AlertDialog.Builder(this).setMessage("VLC не принимает ссылку. Проверьте установленное приложение.")
                    .setPositiveButton("OK",null).show();
            }
        } catch (RuntimeException e) {
            diagnostics.vlcEvent("LAUNCH ERROR");
            new AlertDialog.Builder(this).setMessage("Android не смог запустить VLC.").setPositiveButton("OK",null).show();
        }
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
            if (!"true".equals(result)) new AlertDialog.Builder(this).setMessage("Закрыть Lampa?")
                .setPositiveButton("Да", (d,w)->finish()).setNegativeButton("Нет",null).show();
        });
    }
    @Override protected void onPause() { super.onPause(); if(updates!=null) updates.pause(); if(web!=null) web.onPause(); }
    @Override protected void onResume() { super.onResume(); if(updates!=null) updates.resume(); if(web!=null) web.onResume(); }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request,result,data);
        if(request==VLC_REQUEST && diagnostics!=null) diagnostics.vlcEvent("RETURN "+result);
        if(nativeClient!=null) nativeClient.activityResult(request,result,data);
    }
    @Override protected void onDestroy() {
        if(syncSettings!=null)syncSettings.dismiss();
        if(nativeClient!=null) nativeClient.close();
        if (diagnostics != null) diagnostics.close();
        if (updates != null) { updates.close(); updates=null; }
        if (web != null) { web.stopLoading(); web.destroy(); web=null; }
        super.onDestroy();
    }
}
