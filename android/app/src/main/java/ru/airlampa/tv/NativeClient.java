package ru.airlampa.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.speech.RecognizerIntent;
import android.webkit.WebView;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import androidx.webkit.JavaScriptReplyProxy;
import org.json.JSONObject;
import java.util.Collections;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.Proxy;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

final class NativeClient {
    private static final String ORIGIN="https://appassets.androidplatform.net";
    private static final int VOICE=4301;
    private final MainActivity activity;
    private final WebView web;
    private final Diagnostics diagnostics;
    private final ExecutorService io=new ThreadPoolExecutor(2,2,0L,TimeUnit.MILLISECONDS,
        new ArrayBlockingQueue<>(16),new ThreadPoolExecutor.AbortPolicy());
    private JavaScriptReplyProxy voiceReply;
    private boolean closed;

    NativeClient(MainActivity a,WebView w,Diagnostics d){activity=a;web=w;diagnostics=d;}
    void install(){
        boolean supported=WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER);
        diagnostics.nativeReady(supported);
        if(!supported)return;
        WebViewCompat.addWebMessageListener(web,"AirNativeTransport",Collections.singleton(ORIGIN),
            (view,message,origin,main,reply)->{
                if(closed || !main || !ORIGIN.equals(origin.toString()))return;
                String raw=message.getData();
                if(raw==null || raw.length()>262144)return;
                try{
                    JSONObject m=new JSONObject(raw);
                    switch(m.optString("action")){
                        case "player": activity.openVlc(m.optString("url")); break;
                        case "exit":
                            new AlertDialog.Builder(activity).setMessage("Закрыть AirLampa?")
                                .setPositiveButton("Да",(d,w)->activity.finish()).setNegativeButton("Нет",null).show();break;
                        case "browser": case "youtube": browser(m.optString("url")); break;
                        case "voice": voice(reply);break;
                        case "http":
                            try{io.execute(()->request(m,reply));}
                            catch(java.util.concurrent.RejectedExecutionException e){respond(reply,m.optInt("id"),0,"Очередь запросов заполнена");}
                            break;
                    }
                }catch(Exception ignored){}
            });
    }
    private void browser(String raw){
        try{
            URI u=new URI(raw);
            if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null)return;
            new AlertDialog.Builder(activity).setTitle("Открыть ссылку?")
                .setMessage(u.getHost()).setPositiveButton("Открыть",(d,w)->{
                    try{activity.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(raw)));}
                    catch(Exception ex){new AlertDialog.Builder(activity).setMessage("Приложение для ссылки не найдено").setPositiveButton("OK",null).show();}
                }).setNegativeButton("Отмена",null).show();
        }catch(Exception ignored){}
    }
    private void voice(JavaScriptReplyProxy reply){
        if(voiceReply!=null)return;
        try{
            Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1);
            voiceReply=reply;
            activity.startActivityForResult(i,VOICE);
        }catch(Exception e){
            voiceReply=null;
            new AlertDialog.Builder(activity).setMessage("Голосовой поиск недоступен на этой приставке").setPositiveButton("OK",null).show();
        }
    }
    void activityResult(int request,int result,Intent data){
        if(request!=VOICE)return;
        JavaScriptReplyProxy reply=voiceReply;voiceReply=null;
        if(reply==null||result!=Activity.RESULT_OK||data==null)return;
        ArrayList<String> results=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if(results==null||results.isEmpty())return;
        try{post(reply,new JSONObject().put("type","voice").put("text",results.get(0)));}catch(Exception ignored){}
    }
    private static boolean allowed(URI u,String method){
        String path=u.getPath();
        return "http".equalsIgnoreCase(u.getScheme()) && ("127.0.0.1".equals(u.getHost())||"localhost".equalsIgnoreCase(u.getHost()))
            && u.getPort()==8090 && u.getUserInfo()==null && u.getFragment()==null
            && ("GET".equals(method)||"POST".equals(method))
            && ("/echo".equals(path)||"/settings".equals(path)||"/torrents".equals(path)||"/cache".equals(path)||"/viewed".equals(path)||"/gst/echo".equals(path));
    }
    private void request(JSONObject m,JavaScriptReplyProxy reply){
        int id=m.optInt("id",-1); if(id<0||id>=5000)return;
        HttpURLConnection c=null;
        try{
            URI u=new URI(m.optString("url"));
            String method=m.optString("method","GET").toUpperCase(java.util.Locale.ROOT);
            if(!allowed(u,method)){respond(reply,id,0,"Native API: only local TorrServer is supported");return;}
            // Canonicalize localhost and never follow redirects or use system proxy.
            URL url=new URL("http://127.0.0.1:8090"+u.getRawPath()+(u.getRawQuery()==null?"":"?"+u.getRawQuery()));
            c=(HttpURLConnection)url.openConnection(Proxy.NO_PROXY);
            c.setInstanceFollowRedirects(false);
            int timeout=Math.max(1000,Math.min(60000,m.optInt("timeout",5000)));
            c.setConnectTimeout(timeout);c.setReadTimeout(timeout);c.setUseCaches(false);c.setRequestMethod(method);
            if("POST".equals(method)){
                byte[] body=m.optString("body").getBytes(StandardCharsets.UTF_8);
                c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
                c.setFixedLengthStreamingMode(body.length);
                try(java.io.OutputStream out=c.getOutputStream()){out.write(body);}
            }
            int code=c.getResponseCode();diagnostics.nativeStatus(code);
            if(code<200||code>=300){respond(reply,id,code,"HTTP "+code);return;}
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            try(InputStream in=c.getInputStream()){
                byte[] buf=new byte[8192];int n;
                while((n=in.read(buf))!=-1){
                    if(out.size()+n>2*1024*1024)throw new java.io.IOException("response limit");
                    out.write(buf,0,n);
                }
            }
            respond(reply,id,code,new String(out.toByteArray(),StandardCharsets.UTF_8));
        }catch(Exception e){diagnostics.nativeStatus(0);respond(reply,id,0,"Local API request failed");}
        finally{if(c!=null)c.disconnect();}
    }
    private void respond(JavaScriptReplyProxy reply,int id,int status,String body){
        try{
            boolean ok=status>=200&&status<300;
            String result=ok?body:new JSONObject().put("status",status).put("responseText",body).toString();
            post(reply,new JSONObject().put("type","http").put("id",id).put("ok",ok).put("body",result));
        }catch(Exception ignored){}
    }
    private void post(JavaScriptReplyProxy reply,JSONObject data){
        activity.runOnUiThread(()->{if(!closed)try{reply.postMessage(data.toString());}catch(Exception ignored){}});
    }
    void close(){closed=true;voiceReply=null;io.shutdownNow();}
}
