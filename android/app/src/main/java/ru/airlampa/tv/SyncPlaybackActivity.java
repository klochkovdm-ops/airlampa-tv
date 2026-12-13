package ru.airlampa.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.util.VLCVideoLayout;
import java.util.ArrayList;
import java.util.Locale;

/** Opt-in native VLC route. Positive UI values request negative audio delay in VLC. */
public final class SyncPlaybackActivity extends Activity {
    private static final String[] PROFILES={"Телевизор","Bluetooth","AirPlay"};
    private static final int[] DEFAULTS={0,0,2000};
    private static final String PREFS="airlampa_avsync";
    private LibVLC lib;
    private MediaPlayer player;
    private LinearLayout controls;
    private Button play;
    private TextView status;
    private boolean attached, resumePlayback, delayWarning;
    private AlertDialog syncDialog;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable hide=()->{if(controls!=null&&syncDialog==null)controls.setVisibility(View.GONE);};
    private final Runnable tick=new Runnable(){
        @Override public void run(){
            if(player==null||isFinishing())return;
            long time=player.getTime(), length=player.getLength();
            status.setText(formatTime(time)+" / "+(length>0?formatTime(length):"—")+"   ·   "+PROFILES[profile(SyncPlaybackActivity.this)]+"   "+delay(SyncPlaybackActivity.this)+" мс");
            play.setText(player.isPlaying()?"Пауза":"Воспроизвести");
            handler.postDelayed(this,500);
        }
    };
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREFS,MODE_PRIVATE);}
    private static int clamp(int ms){return Math.max(0,Math.min(5000,ms));}
    private static int profile(Context c){return Math.max(0,Math.min(2,prefs(c).getInt("profile",0)));}
    private static int delay(Context c){int p=profile(c);return clamp(prefs(c).getInt("delay_"+p,DEFAULTS[p]));}
    static boolean enabled(Context c){return prefs(c).getBoolean("enabled",false);}
    private static int dp(Context c,int v){return Math.round(v*c.getResources().getDisplayMetrics().density);}
    private static String formatTime(long ms){long s=Math.max(0,ms/1000);return String.format(Locale.ROOT,"%02d:%02d:%02d",s/3600,(s/60)%60,s%60);}
    private static Button button(Context c,String label,Runnable action){
        Button b=new Button(c);b.setText(label);b.setAllCaps(false);b.setFocusable(true);
        b.setOnClickListener(v->action.run());return b;
    }
    static AlertDialog settings(Activity a, boolean inPlayer, Runnable changed){
        SharedPreferences p=prefs(a);
        LinearLayout box=new LinearLayout(a);box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(a,24),dp(a,10),dp(a,24),dp(a,10));
        CheckBox use=new CheckBox(a);
        use.setText("Использовать встроенный VLC");
        use.setChecked(enabled(a));
        if(!inPlayer){
            box.addView(use);
            use.setOnCheckedChangeListener((b,on)->p.edit().putBoolean("enabled",on).apply());
        }
        RadioGroup group=new RadioGroup(a);group.setOrientation(RadioGroup.HORIZONTAL);
        for(int i=0;i<PROFILES.length;i++){
            RadioButton radio=new RadioButton(a);radio.setId(i+1);radio.setText(PROFILES[i]);group.addView(radio);
        }
        group.check(profile(a)+1);box.addView(group);
        TextView value=new TextView(a);value.setTextSize(24);value.setGravity(Gravity.CENTER);
        box.addView(value);
        Runnable refresh=()->value.setText("Задержка изображения: "+delay(a)+" мс");
        Runnable apply=()->{refresh.run();if(changed!=null)changed.run();};
        group.setOnCheckedChangeListener((g,id)->{
            if(id<1||id>3)return;
            p.edit().putInt("profile",id-1).apply();
            if(!inPlayer&&id!=1)use.setChecked(true);
            apply.run();
        });
        LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER);
        for(int step:new int[]{-250,-50,50,250}){
            row.addView(button(a,(step>0?"+":"")+step+" мс",()->{
                p.edit().putInt("delay_"+profile(a),clamp(delay(a)+step)).apply();
                apply.run();
            }));
        }
        box.addView(row);
        box.addView(button(a,"Сбросить задержку до 0 мс",()->{
            p.edit().putInt("delay_"+profile(a),0).apply();apply.run();
        }));
        TextView info=new TextView(a);
        info.setText(inPlayer?"Изменения применяются во время просмотра.":"Выберите VLC (Android) в настройках плеера для онлайн-видео и/или торрентов. При отключении встроенного VLC используется внешний VLC.");
        box.addView(info);
        refresh.run();
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle("Синхронизация звука и видео")
            .setView(box).setPositiveButton("Готово",null).create();
        dialog.show();return dialog;
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        immersive();
        Uri uri=getIntent().getData();
        if(uri==null||!("http".equalsIgnoreCase(uri.getScheme())||"https".equalsIgnoreCase(uri.getScheme()))||uri.getHost()==null||uri.getUserInfo()!=null){finish();return;}
        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);
        VLCVideoLayout video=new VLCVideoLayout(this);
        root.addView(video,new FrameLayout.LayoutParams(-1,-1));
        controls=new LinearLayout(this);controls.setOrientation(LinearLayout.VERTICAL);
        controls.setBackgroundColor(0xe5101c2b);controls.setPadding(dp(this,16),dp(this,8),dp(this,16),dp(this,8));
        status=new TextView(this);status.setTextColor(Color.WHITE);status.setTextSize(18);controls.addView(status);
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
        row.addView(button(this,"−10 с",()->seek(-10000)));
        play=button(this,"Пауза",()->{if(player!=null){if(player.isPlaying())player.pause();else player.play();}showControls();});
        row.addView(play);
        row.addView(button(this,"+10 с",()->seek(10000)));
        row.addView(button(this,"Синхронизация",this::openSync));
        row.addView(button(this,"Закрыть",this::finish));
        controls.addView(row);FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);
        root.addView(controls,cp);setContentView(root);
        try{
            lib=new LibVLC(this,new ArrayList<String>());
            player=new MediaPlayer(lib);
            player.attachViews(video,null,false,false);attached=true;
            Media media=new Media(lib,uri);
            try{media.setHWDecoderEnabled(true,false);player.setMedia(media);}
            finally{media.release();}
            player.setEventListener(event->{
                final int type=event.type;
                runOnUiThread(()->{
                    if(player==null||isFinishing())return;
                    if(type==MediaPlayer.Event.Playing||type==MediaPlayer.Event.ESSelected)applyDelay(false);
                    else if(type==MediaPlayer.Event.EndReached)finish();
                    else if(type==MediaPlayer.Event.EncounteredError)fail("Встроенный VLC не смог воспроизвести видео. Можно отключить его в настройках Lampa.");
                });
            });
            player.play();showControls();handler.post(tick);
        }catch(RuntimeException|LinkageError e){fail("Не удалось запустить встроенный VLC. Отключите его в настройках, чтобы использовать внешний VLC.");}
    }
    private void fail(String message){
        if(isFinishing())return;
        release();
        new AlertDialog.Builder(this).setMessage(message).setPositiveButton("Закрыть",(d,w)->finish())
            .setOnCancelListener(d->finish()).show();
    }
    private void applyDelay(boolean interactive){
        if(player==null)return;
        long us=-1000L*delay(this);
        boolean accepted=player.setAudioDelay(us);
        if(accepted){delayWarning=false;}
        else if(interactive||(!delayWarning&&player.isPlaying())){
            delayWarning=true;
            Toast.makeText(this,"VLC пока не применил задержку. Проверьте настройку после начала воспроизведения.",Toast.LENGTH_SHORT).show();
        }
    }
    private void openSync(){
        if(player==null||syncDialog!=null)return;
        handler.removeCallbacks(hide);
        syncDialog=settings(this,true,()->applyDelay(true));
        syncDialog.setOnDismissListener(d->{syncDialog=null;immersive();showControls();});
    }
    private void seek(long delta){
        if(player!=null&&player.isSeekable()){
            long target=Math.max(0,player.getTime()+delta),length=player.getLength();
            player.setTime(length>0?Math.min(length,target):target);applyDelay(false);
        }
        showControls();
    }
    private void immersive(){getWindow().getDecorView().setSystemUiVisibility(
        View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);}
    private void showControls(){
        if(controls==null)return;
        boolean hidden=controls.getVisibility()!=View.VISIBLE;
        controls.setVisibility(View.VISIBLE);
        if(hidden||controls.findFocus()==null)play.requestFocus();
        handler.removeCallbacks(hide);handler.postDelayed(hide,7000);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(e.getAction()==KeyEvent.ACTION_DOWN&&player!=null&&syncDialog==null){
            int k=e.getKeyCode();
            if(k==KeyEvent.KEYCODE_MENU){openSync();return true;}
            if(k==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE){if(player.isPlaying())player.pause();else player.play();showControls();return true;}
            if(k==KeyEvent.KEYCODE_MEDIA_REWIND){seek(-10000);return true;}
            if(k==KeyEvent.KEYCODE_MEDIA_FAST_FORWARD){seek(10000);return true;}
            if(controls.getVisibility()!=View.VISIBLE&&(k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER||k==KeyEvent.KEYCODE_DPAD_UP||k==KeyEvent.KEYCODE_DPAD_DOWN||k==KeyEvent.KEYCODE_DPAD_LEFT||k==KeyEvent.KEYCODE_DPAD_RIGHT)){
                showControls();return true;
            }
            if(k!=KeyEvent.KEYCODE_BACK){handler.removeCallbacks(hide);handler.postDelayed(hide,7000);}
        }
        return super.dispatchKeyEvent(e);
    }
    @Override protected void onPause(){super.onPause();if(player!=null){resumePlayback=player.isPlaying();if(resumePlayback)player.pause();}}
    @Override protected void onResume(){super.onResume();immersive();if(player!=null&&resumePlayback){resumePlayback=false;player.play();}}
    @Override public void onBackPressed(){finish();}
    private void release(){
        handler.removeCallbacksAndMessages(null);
        MediaPlayer p=player;player=null;
        if(p!=null){
            p.setEventListener(null);
            p.stop();
            if(attached)p.detachViews();
            attached=false;p.release();
        }
        if(lib!=null){lib.release();lib=null;}
    }
    @Override protected void onDestroy(){if(syncDialog!=null){syncDialog.setOnDismissListener(null);syncDialog.dismiss();syncDialog=null;}release();super.onDestroy();}
}
