package ru.airlampa.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.net.Uri;
import android.os.Build;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import java.util.Map;
import android.widget.ScrollView;
import android.widget.TextView;
import java.net.URL;
import java.net.UnknownHostException;
import java.net.SocketTimeoutException;
import java.net.ConnectException;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLException;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

final class Diagnostics {
    private final Activity activity;
    private final ArrayDeque<String> events = new ArrayDeque<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private AlertDialog dialog;
    private TextView report;
    private boolean testing;
    private boolean closed;
    private String last;
    private boolean bridgeReady;
    private boolean jsBridgeReady;
    private static final String APP_ORIGIN = "https://appassets.androidplatform.net";
    private static final String[] HOSTS = {
        "nb557.github.io", "cors.nb557.workers.dev", "cors.fx666.workers.dev", "cors.nb557.deno.net", "jac.black", "ru.jac.black"
    };
    private static final String[] LABELS = {"PLUGIN", "PROXY1", "PROXY2", "PROXY3", "JACKETT", "JACKETT_ALT"};
    private static final Pattern SAFE = Pattern.compile("AIRLAMPA_DIAG\\|(XHR|FETCH|MEDIA|SCRIPT)\\|(HTTPS|HTTP|OTHER)\\|(PLUGIN|PROXY1|PROXY2|PROXY3|LOCAL|OTHER)\\|[A-Za-z0-9.:-]{1,253}\\|(HTTP_[0-9]{1,3}|ERROR|TIMEOUT|ABORT|CODE_[0-9]{1,2})");

    Diagnostics(Activity a) { activity = a; }

    private static String target(Uri uri) {
        if (uri == null) return "OTHER OTHER";
        String scheme = "https".equalsIgnoreCase(uri.getScheme()) ? "HTTPS" :
                "http".equalsIgnoreCase(uri.getScheme()) ? "HTTP" : "OTHER";
        String host = uri.getHost();
        for (int i=0;i<HOSTS.length;i++) if (HOSTS[i].equalsIgnoreCase(host)) return scheme+" "+LABELS[i]+" ["+HOSTS[i]+"]";
        if ("appassets.androidplatform.net".equalsIgnoreCase(host)) return scheme+" LOCAL [appassets.androidplatform.net]";
        return scheme+" OTHER ["+safeHost(host)+"]";
    }

    private static String safeHost(String host) {
        return host!=null && host.matches("[A-Za-z0-9.:-]{1,253}") ? host : "unknown";
    }
    void localMiss(Uri uri) {
        // Never retain query strings, fragments or arbitrary resource paths.
        String path=uri.getPath();
        String kind=path!=null && path.startsWith("/assets/") ? "ASSET" : "RELATIVE_REQUEST";
        add("WEB LOCAL MISSING "+kind);
    }
    private void add(String event) {
        activity.runOnUiThread(() -> {
            if (closed || event.equals(last)) return;
            last = event;
            if (events.size() == 60) events.removeFirst();
            events.addLast(event);
            refresh();
        });
    }
    void nativeStatus(int status) { add("NATIVE TORRSERVER HTTP " + status); }
    void nativeReady(boolean ready) { bridgeReady=ready; add(ready ? "ANDROID BRIDGE READY" : "ANDROID BRIDGE UNAVAILABLE"); }
    void jsReady() { jsBridgeReady=true; add("JS BRIDGE READY"); }
    private static String header(Map<String,String> headers,String key) {
        if(headers!=null) for(Map.Entry<String,String> e:headers.entrySet())
            if(key.equalsIgnoreCase(e.getKey())) return e.getValue()==null?"":e.getValue();
        return null;
    }
    private static String category(Uri u) {
        String p=u.getPath();
        if(p==null||p.isEmpty()||"/".equals(p))return "ROOT";
        if("/search".equals(p)||"/search/".equals(p))return "SEARCH";
        if(p.startsWith("/api/"))return "API";
        if("/settings".equals(p))return "SETTINGS";
        if("/echo".equals(p))return "ECHO";
        if(p.startsWith("/stream/"))return "STREAM";
        return "OTHER";
    }
    void httpError(WebResourceRequest request,WebResourceResponse response) {
        Uri uri=request.getUrl();
        String method=request.getMethod();
        if(method==null||!method.matches("GET|HEAD|POST|OPTIONS|PUT|DELETE|PATCH"))method="OTHER";
        Map<String,String> req=request.getRequestHeaders();
        Map<String,String> res=response.getResponseHeaders();
        String origin=header(req,"Origin"), allow=header(res,"Access-Control-Allow-Origin");
        String cors=allow==null?"ABSENT":"*".equals(allow.trim())?"STAR":APP_ORIGIN.equals(allow.trim())?"APP":"OTHER";
        String auth=header(res,"WWW-Authenticate")==null?"NO":"YES";
        String requestAuth=header(req,"Authorization")==null?"NOT_SEEN":"SEEN";
        // Only fixed categories; never log URLs, paths, query values, header values or bodies.
        add("WEB "+target(uri)+" "+method+" "+category(uri)+" HTTP "+response.getStatusCode()
            +" / ACAO "+cors+" / CHALLENGE "+auth
            +" / ORIGIN "+(origin==null?"NOT_SEEN":APP_ORIGIN.equals(origin)?"APP":"OTHER")
            +" / AUTH "+requestAuth);
    }
    void webError(Uri uri, int code) {
        String reason;
        switch(code) {
            case WebViewClient.ERROR_HOST_LOOKUP: reason="DNS"; break;
            case WebViewClient.ERROR_CONNECT: reason="CONNECT"; break;
            case WebViewClient.ERROR_TIMEOUT: reason="TIMEOUT"; break;
            case WebViewClient.ERROR_FAILED_SSL_HANDSHAKE: reason="TLS"; break;
            case WebViewClient.ERROR_UNSUPPORTED_SCHEME: reason="SCHEME"; break;
            default: reason="CODE_"+code;
        }
        add("WEB " + target(uri) + " " + reason);
    }
    void sslError(int code) { add("WEB TLS CERTIFICATE "+code); }
    void vlcEvent(String event) { add("VLC "+event); }
    void console(String msg) {
        if ("AIRLAMPA_VLC_REQUEST".equals(msg)) { vlcEvent("JS REQUEST"); return; }
        if ("AIRLAMPA_HTTP_BLOCKED".equals(msg)) { add("HTTP NONLOCAL BLOCKED"); return; }
        if ("AIRLAMPA_VLC_STARTED".equals(msg)) { add("VLC HANDOFF STARTED"); return; }
        if ("AIRLAMPA_DIAG_OPEN".equals(msg)) { activity.runOnUiThread(this::show); return; }
        if (msg == null) return;
        if (SAFE.matcher(msg).matches()) {
            add(msg.substring("AIRLAMPA_DIAG|".length()).replace('|',' '));
            return;
        }
        String m = msg.toLowerCase(Locale.ROOT);
        // Only fixed categories, never raw console messages.
        if (m.contains("blocked by cors policy") || m.contains("access-control-allow-origin")) add("CONSOLE CORS");
        else if (m.contains("mixed content")) add("CONSOLE MIXED_CONTENT");
        else if (m.contains("err_name_not_resolved")) add("CONSOLE DNS");
        else if (m.contains("err_cert_") || m.contains("err_ssl_")) add("CONSOLE TLS");
        else if (m.contains("err_timed_out")) add("CONSOLE TIMEOUT");
        else if (m.contains("err_connection_")) add("CONSOLE CONNECT");
    }

    void show() {
        if (closed || activity.isFinishing() || (dialog!=null && dialog.isShowing())) return;
        report = new TextView(activity);
        report.setTextSize(17);
        report.setPadding(24,12,24,12);
        report.setTextIsSelectable(false);
        ScrollView scroll = new ScrollView(activity);
        scroll.setFocusable(true);
        scroll.addView(report, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog = new AlertDialog.Builder(activity).setTitle("AirLampa 0.2.3 — Диагностика")
            .setView(scroll).setPositiveButton("Закрыть",null)
            .setNeutralButton("Проверить сеть",null).setNegativeButton("Очистить",null).create();
        dialog.setOnDismissListener(d -> { report=null; dialog=null; });
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> probe());
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v -> { events.clear(); last=null; refresh(); });
        refresh();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).requestFocus();
    }
    private void refresh() {
        if (report==null) return;
        String version="unknown";
        if(Build.VERSION.SDK_INT>=26 && WebView.getCurrentWebViewPackage()!=null) version=WebView.getCurrentWebViewPackage().versionName;
        StringBuilder s = new StringBuilder("Android "+Build.VERSION.RELEASE+" / WebView "+version+"\n");
        s.append("Bridge: ").append(bridgeReady?"READY":"OFF").append(" / JS: ").append(jsBridgeReady?"READY":"NOT_SEEN").append('\n');
        s.append("PROBE = HEAD корня (не проверка API). ACAO = CORS; CHALLENGE = WWW-Authenticate.\n");
        s.append("NOT_SEEN — заголовок не виден в WebView, не доказательство отсутствия.\n");
        s.append("HTTP_0 / ERROR: причина не установлена. MEDIA CODE_4: источник/формат.\n");
        if (Build.VERSION.SDK_INT>=28) {
            android.net.ConnectivityManager cm=(android.net.ConnectivityManager)activity.getSystemService(android.content.Context.CONNECTIVITY_SERVICE);
            android.net.LinkProperties lp=cm==null?null:cm.getLinkProperties(cm.getActiveNetwork());
            if(lp!=null) s.append("Private DNS: ").append(lp.isPrivateDnsActive()?"ON":"OFF").append(" / DNS servers: ").append(lp.getDnsServers().size()).append('\n');
        }
        if(testing) s.append("Проверка сети выполняется…\n");
        if(events.isEmpty()) s.append("Пока нет событий. Повторите ошибку воспроизведения и откройте этот экран.\n");
        else {
            java.util.Iterator<String> it=events.descendingIterator();
            while(it.hasNext()) s.append(it.next()).append('\n');
        }
        report.setText(s);
    }
    private void probe() {
        if(testing || closed) return;
        testing=true; refresh();
        worker.execute(() -> {
            java.net.HttpURLConnection local=null;
            try {
                local=(java.net.HttpURLConnection)new URL("http://127.0.0.1:8090/echo").openConnection(java.net.Proxy.NO_PROXY);
                local.setConnectTimeout(3000);
                local.setReadTimeout(3000);
                local.setInstanceFollowRedirects(false);
                local.setUseCaches(false);
                add("TORRSERVER LOCAL /echo HTTP "+local.getResponseCode());
            } catch(SocketTimeoutException e) {add("TORRSERVER LOCAL TIMEOUT");}
              catch(ConnectException e) {add("TORRSERVER LOCAL CONNECT");}
              catch(Exception e) {add("TORRSERVER LOCAL ERROR");}
            finally {if(local!=null)local.disconnect();}
            for(int i=0;i<HOSTS.length;i++) {
                if(Thread.currentThread().isInterrupted()) break;
                HttpsURLConnection c=null;
                try {
                    String path=i==0?"/plugins/online_mod.js":"/";
                    c=(HttpsURLConnection)new URL("https://"+HOSTS[i]+path).openConnection();
                    c.setInstanceFollowRedirects(false);
                    c.setConnectTimeout(5000);
                    c.setReadTimeout(5000);
                    c.setUseCaches(false);
                    c.setRequestMethod("HEAD");
                    int status=c.getResponseCode();
                    add("PROBE "+LABELS[i]+" HEAD "+(i==0?"SCRIPT":"ROOT")+" HTTP "+status+" / CHALLENGE "+(c.getHeaderField("WWW-Authenticate")==null?"NO":"YES"));
                } catch(UnknownHostException e) {add("PROBE "+LABELS[i]+" DNS");}
                  catch(SSLException e) {add("PROBE "+LABELS[i]+" TLS");}
                  catch(SocketTimeoutException e) {add("PROBE "+LABELS[i]+" TIMEOUT");}
                  catch(ConnectException e) {add("PROBE "+LABELS[i]+" CONNECT");}
                  catch(Exception e) {add("PROBE "+LABELS[i]+" ERROR");}
                finally {if(c!=null)c.disconnect();}
            }
            activity.runOnUiThread(() -> { testing=false; refresh(); });
        });
    }
    void close() {closed=true; worker.shutdownNow(); if(dialog!=null)dialog.dismiss();}
}
