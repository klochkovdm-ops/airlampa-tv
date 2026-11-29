package ru.airlampa.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class UpdateManager {
    private static final String API = "https://api.github.com/repos/klochkovdm-ops/airlampa-tv/releases/latest";
    private static final String RELEASE = "https://github.com/klochkovdm-ops/airlampa-tv/releases/download/";
    private static final long MAX_APK = 150L * 1024 * 1024;
    private final Activity activity;
    private final SharedPreferences prefs;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private boolean busy, foreground, closed;
    private File pending;
    private AlertDialog updateDialog;

    UpdateManager(Activity a) {
        activity=a;
        prefs=a.getSharedPreferences("airlampa_updates",0);
    }
    private PackageInfo installed(int flags) throws PackageManager.NameNotFoundException {
        return activity.getPackageManager().getPackageInfo(activity.getPackageName(),flags);
    }
    String version() {
        try { return installed(0).versionName; } catch(Exception e) { return "0.0.0"; }
    }
    private boolean active() { return !closed && foreground && !activity.isFinishing() && !activity.isDestroyed(); }
    void startup() { if(prefs.getBoolean("auto",true)) check(false); }
    void pause() { foreground=false; }
    void resume() {
        foreground=true;
        if(pending!=null && canInstall()) {
            File f=pending; pending=null; install(f);
        }
    }
    void menu() {
        if(!active()) return;
        if(updateDialog!=null && updateDialog.isShowing()) return;
        boolean enabled=prefs.getBoolean("auto",true);
        updateDialog=new AlertDialog.Builder(activity).setTitle("Обновления AirLampa · "+version())
            .setMultiChoiceItems(new String[]{"Проверять при запуске"},new boolean[]{enabled},
                (d,w,on)->prefs.edit().putBoolean("auto",on).apply())
            .setPositiveButton("Проверить сейчас",(d,w)->check(true))
            .setNegativeButton("Закрыть",null).create();
        updateDialog.show();
    }
    private void message(String s) {
        if(active()) Toast.makeText(activity,s,Toast.LENGTH_LONG).show();
    }
    private void check(boolean manual) {
        if(!active()) return;
        if(busy) { if(manual) message("Проверка или загрузка уже выполняется"); return; }
        busy=true;
        if(manual) message("Проверяем обновления…");
        worker.execute(()->{
            try {
                JSONObject release=new JSONObject(readMetadata());
                String tag=release.getString("tag_name");
                if(release.optBoolean("draft") || release.optBoolean("prerelease") || !newer(tag,version())) {
                    activity.runOnUiThread(()->{busy=false;if(manual)message("Установлена актуальная версия");});return;
                }
                JSONArray assets=release.getJSONArray("assets");
                String expected=RELEASE+tag+"/AirLampa.apk";
                String digest=null;
                long size=0;
                for(int i=0;i<assets.length();i++) {
                    JSONObject asset=assets.getJSONObject(i);
                    if("AirLampa.apk".equals(asset.optString("name")) && expected.equals(asset.optString("browser_download_url"))) {
                        digest=asset.optString("digest"); size=asset.optLong("size"); break;
                    }
                }
                if(digest==null || !digest.matches("sha256:[0-9a-fA-F]{64}") || size<=0 || size>MAX_APK)
                    throw new java.io.IOException("release asset");
                final String hash=digest.substring(7);
                final long length=size;
                activity.runOnUiThread(()->{
                    busy=false;
                    if(!active() || (updateDialog!=null && updateDialog.isShowing())) return;
                    updateDialog=new AlertDialog.Builder(activity).setTitle("Доступна AirLampa "+tag.substring(1))
                        .setMessage("Текущая версия: "+version()+". Скачать и установить обновление? Настройки сохранятся.")
                        .setPositiveButton("Обновить",(d,w)->download(expected,hash,length))
                        .setNegativeButton("Позже",null).create();
                    updateDialog.show();
                });
            } catch(Exception e) {
                activity.runOnUiThread(()->{busy=false;if(manual)message("Не удалось проверить обновление. Проверьте интернет.");});
            }
        });
    }
    static boolean newer(String tag,String current) {
        if(!tag.matches("v[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}") ||
           !current.matches("[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}")) return false;
        String[] a=tag.substring(1).split("\\."),b=current.split("\\.");
        for(int i=0;i<3;i++) {
            int x=Integer.parseInt(a[i]),y=Integer.parseInt(b[i]);
            if(x!=y) return x>y;
        }
        return false;
    }
    private static HttpsURLConnection connect(String address, boolean apk) throws Exception {
        URL url=new URL(address);
        for(int i=0;i<6;i++) {
            String host=url.getHost();
            if(!"https".equals(url.getProtocol()) || url.getUserInfo()!=null ||
                (url.getPort()!=-1 && url.getPort()!=443) ||
                !(apk ? ("github.com".equals(host) || "release-assets.githubusercontent.com".equals(host)
                    || "objects.githubusercontent.com".equals(host) || "github-releases.githubusercontent.com".equals(host))
                    : "api.github.com".equals(host))) throw new java.io.IOException("unexpected update host");
            HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
            c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent","AirLampa-Updater");
            c.setRequestProperty("Accept",apk?"application/octet-stream":"application/vnd.github+json");
            try {
                int status=c.getResponseCode();
                if(status==200) return c;
                if(status>=300 && status<400) {
                    String next=c.getHeaderField("Location");
                    if(next==null) throw new java.io.IOException("redirect");
                    url=new URL(url,next);
                } else throw new java.io.IOException("HTTP "+status);
            } catch(Exception e) {c.disconnect();throw e;}
            c.disconnect();
        }
        throw new java.io.IOException("redirect limit");
    }
    private static String readMetadata() throws Exception {
        HttpsURLConnection c=connect(API,false);
        try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            byte[] b=new byte[8192];int n;
            while((n=in.read(b))!=-1){if(out.size()+n>1024*1024)throw new java.io.IOException("metadata too large");out.write(b,0,n);}
            return out.toString("UTF-8");
        } finally {c.disconnect();}
    }
    private void download(String address,String hash,long size) {
        if(!active() || busy) return;
        busy=true;message("Загрузка обновления…");
        worker.execute(()->{
            File file=null;
            try {
                File dir=new File(activity.getCacheDir(),"updates");
                if(!dir.isDirectory() && !dir.mkdirs())throw new java.io.IOException("cache");
                file=new File(dir,"AirLampa.apk");
                MessageDigest md=MessageDigest.getInstance("SHA-256");
                HttpsURLConnection c=connect(address,true);
                try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(file)) {
                    byte[] b=new byte[65536];int n;long total=0;
                    while((n=in.read(b))!=-1){
                        if(Thread.currentThread().isInterrupted() || (total+=n)>size)throw new java.io.IOException("size");
                        md.update(b,0,n);out.write(b,0,n);
                    }
                    if(total!=size)throw new java.io.IOException("size");
                } finally {c.disconnect();}
                StringBuilder hex=new StringBuilder();
                for(byte b:md.digest()) hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
                if(!hex.toString().equalsIgnoreCase(hash)) throw new java.io.IOException("checksum");
                verify(file);
                final File ready=file;
                activity.runOnUiThread(()->{busy=false;if(active()) install(ready);});
            } catch(Exception e) {
                if(file!=null)file.delete();
                activity.runOnUiThread(()->{busy=false;message("Обновление не установлено: загрузка или проверка APK не прошла.");});
            }
        });
    }
    @SuppressWarnings("deprecation")
    private void verify(File file) throws Exception {
        PackageInfo current=installed(PackageManager.GET_SIGNATURES);
        PackageInfo archive=activity.getPackageManager().getPackageArchiveInfo(file.getAbsolutePath(),PackageManager.GET_SIGNATURES);
        if(archive==null || !activity.getPackageName().equals(archive.packageName) ||
            archive.versionCode<=current.versionCode || archive.signatures==null || current.signatures==null ||
            archive.signatures.length==0 || !new HashSet<Signature>(Arrays.asList(archive.signatures))
            .equals(new HashSet<Signature>(Arrays.asList(current.signatures))))
            throw new java.io.IOException("package/signature/version");
    }
    private boolean canInstall() {
        return Build.VERSION.SDK_INT<26 || activity.getPackageManager().canRequestPackageInstalls();
    }
    private void install(File file) {
        if(!active()) return;
        try {
            verify(file);
            if(!canInstall()) {
                new AlertDialog.Builder(activity).setTitle("Разрешение на установку")
                    .setMessage("Разрешите установку приложений из AirLampa в настройках Android TV. После возврата откроется установщик.")
                    .setPositiveButton("Настройки",(d,w)->{
                        try {
                            pending=file;
                            activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:"+activity.getPackageName())));
                        } catch(Exception e) {pending=null;message("Откройте разрешение на установку вручную.");}
                    }).setNegativeButton("Отмена",null).show();
                return;
            }
            pending=null;
            Uri uri=FileProvider.getUriForFile(activity,activity.getPackageName()+".updates",file);
            Intent intent=new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri,"application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(intent);
        } catch(Exception e) {message("Не удалось открыть установщик Android.");}
    }
    void close() {
        closed=true;pending=null;worker.shutdownNow();
        if(updateDialog!=null)updateDialog.dismiss();
    }
}
