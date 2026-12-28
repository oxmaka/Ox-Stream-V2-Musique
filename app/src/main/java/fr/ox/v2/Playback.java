package fr.ox.v2;

import android.app.*;
import android.content.*;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import static fr.ox.v2.OxPage.*;

final class Playback {
    final Library host;
    final ArrayList<Streams.Entry> queue;
    final SharedPreferences bookmarks;
    final FrameLayout frame;
    final LinearLayout bar,buttons;
    final TextView title,toggle;
    final SeekBar timeline;
    final int oldRotation,oldUI;
    int index,step,mode,revision,ticks;
    boolean muted,ready,closed,dragging;
    float speed;
    VideoView screen;
    MediaPlayer engine;
    String key;
    final Runnable hide=this::hideBar;
    void hideBar(){
        if(!closed&&!dragging&&screen!=null&&screen.isPlaying()){
            bar.setVisibility(View.GONE);frame.requestFocus();
        }
    }
    final Runnable update=new Runnable(){
        public void run(){
            if(closed)return;
            if(ready){
                int pos=screen.getCurrentPosition(),total=screen.getDuration();
                title.setText(queue.get(index).title+"    "+(total>0?Streams.time(pos)+" / "+Streams.time(total):"Direct"));
                timeline.setVisibility(total>0?View.VISIBLE:View.GONE);
                if(!dragging&&total>0){timeline.setMax(total);timeline.setProgress(pos);}
                toggle.setText(screen.isPlaying()?"Pause":"Lire");
                if(++ticks%10==0)save();
            }
            frame.postDelayed(this,500);
        }
    };
    Playback(Library activity,ArrayList<Streams.Entry> items){
        AudioPlayback.stopAudio(activity);
        host=activity;queue=items;
        bookmarks=host.getSharedPreferences("ox_v2_bookmarks",0);
        muted=host.data.getBoolean("mute",false);
        speed=host.data.getFloat("speed",1);
        step=host.data.getInt("step",10);mode=host.data.getInt("mode",0);
        oldRotation=host.getRequestedOrientation();
        oldUI=host.getWindow().getDecorView().getSystemUiVisibility();
        frame=new FrameLayout(host);frame.setBackgroundColor(Color.BLACK);
        frame.setFocusableInTouchMode(true);
        bar=new LinearLayout(host);bar.setOrientation(LinearLayout.VERTICAL);
        frame.setOnClickListener(v->{if(bar.getVisibility()==View.VISIBLE)hide.run();else reveal();});
        bar.setBackgroundColor(0xe7090e18);
        int p=host.dp(10);bar.setPadding(p,p,p,p);
        title=host.label("",14,PAPER,true);title.setSingleLine(true);bar.addView(title);
        timeline=new SeekBar(host);
        timeline.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){dragging=true;}
            public void onStopTrackingTouch(SeekBar s){dragging=false;seek(s.getProgress());}
            public void onProgressChanged(SeekBar s,int pos,boolean user){if(user&&!dragging)seek(pos);}
        });
        timeline.setVisibility(View.GONE);bar.addView(timeline);
        HorizontalScrollView strip=new HorizontalScrollView(host);
        buttons=new LinearLayout(host);strip.addView(buttons);bar.addView(strip);
        toggle=button("Pause",this::toggle);
        button("−",()->skip(-step));button("+",()->skip(step));
        button("Options",this::menu);
        button("Fermer",host::closePlayer);
        if(items.size()>1){
            button("Précédent",()->load(index-1));button("Suivant",()->load(index+1));
        }
        frame.addView(bar,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
    }
    TextView button(String s,Runnable action){
        TextView t=host.label(s,15,PAPER,true);int p=host.dp(12);
        t.setGravity(Gravity.CENTER);t.setPadding(p,0,p,0);t.setMinimumWidth(host.dp(48));t.setMinimumHeight(host.dp(48));
        t.setFocusable(true);t.setBackground(host.shape(0xff243045,0));
        t.setOnFocusChangeListener((v,f)->{t.setBackground(host.shape(f?host.accent:0xff243045,0));t.setTextColor(f?INK:PAPER);if(f)reveal();});
        t.setOnClickListener(v->{reveal();action.run();});
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.setMarginEnd(host.dp(5));
        buttons.addView(t,lp);return t;
    }
    void start(int at){
        host.scroll.setVisibility(View.GONE);
        ViewGroup content=host.findViewById(android.R.id.content);
        content.addView(frame,Math.min(1,content.getChildCount()),new FrameLayout.LayoutParams(-1,-1));
        host.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_FULLSCREEN);
        if(host.data.getBoolean("landscape",false))host.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        frame.post(update);load(at);
    }
    static String bookmarkKey(String url){
        try{
            byte[] sum=MessageDigest.getInstance("SHA-256").digest(url.getBytes(StandardCharsets.UTF_8));
            return android.util.Base64.encodeToString(sum,android.util.Base64.NO_WRAP);
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    void load(int at){
        if(closed)return;
        stopVideo();int ticket=++revision;
        index=(at+queue.size())%queue.size();
        Streams.Entry x=queue.get(index);key=bookmarkKey(x.url);
        title.setText("Ouverture   /   "+x.title);
        timeline.setVisibility(View.GONE);
        screen=new VideoView(host){
            @Override protected void onMeasure(int width,int height){
                super.onMeasure(width,height);
                int w=MeasureSpec.getSize(width),h=MeasureSpec.getSize(height);
                if(mode==2)setMeasuredDimension(w,h);
                else if(mode==1&&getMeasuredWidth()>0&&getMeasuredHeight()>0){
                    float ratio=Math.max((float)w/getMeasuredWidth(),(float)h/getMeasuredHeight());
                    setMeasuredDimension(Math.round(getMeasuredWidth()*ratio),Math.round(getMeasuredHeight()*ratio));
                }
            }
        };
        screen.setFocusable(false);screen.setFocusableInTouchMode(false);screen.setClickable(false);
        frame.addView(screen,0,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        screen.setOnPreparedListener(mp->{
            if(closed||ticket!=revision)return;
            engine=mp;ready=true;
            mp.setLooping(host.data.getBoolean("loop",false));
            volume();
            int resume=host.data.getBoolean("resume",true)?bookmarks.getInt(key,0):0;
            if(resume>0&&resume<mp.getDuration()-4000)screen.seekTo(resume);
            if(host.foreground){
                screen.start();applySpeed();
            }
            reveal();
        });
        screen.setOnErrorListener((mp,a,b)->{
            if(!closed&&ticket==revision)failed();
            return true;
        });
        screen.setOnCompletionListener(mp->{
            if(closed||ticket!=revision||!ready)return;
            bookmarks.edit().remove(key).apply();ready=false;
            if(index+1<queue.size()&&host.data.getBoolean("auto",false)&&host.foreground)load(index+1);
            else{title.setText("Lecture terminée");toggle.setText("Relire");reveal();}
        });
        toggle.setText("Ouvrir");
        try{screen.setVideoURI(Uri.parse(x.url));}
        catch(RuntimeException e){failed();}
        reveal();toggle.requestFocus();
        frame.postDelayed(()->{if(!closed&&revision==ticket&&!ready&&engine==null)failed();},30000);
    }
    void failed(){
        ++revision;stopVideo();
        title.setText("Lecture impossible • Vérifie le lien ou le format");
        toggle.setText("Réessayer");reveal();
    }
    void reveal(){
        if(closed)return;
        bar.setVisibility(View.VISIBLE);frame.removeCallbacks(hide);frame.postDelayed(hide,5200);
    }
    void toggle(){
        if(!ready){if(engine!=null||screen==null)load(index);else host.message("Chargement en cours");return;}
        if(screen.isPlaying())pause();
        else{screen.start();applySpeed();}
        reveal();
    }
    void pause(){
        if(ready){save();screen.pause();reveal();}
    }
    void seek(int ms){
        if(ready&&screen.getDuration()>0)screen.seekTo(Math.max(0,Math.min(ms,screen.getDuration())));
        reveal();
    }
    void skip(int sec){
        if(ready&&screen.getDuration()>0)seek(screen.getCurrentPosition()+sec*1000);
        else host.message("Déplacement indisponible sur ce flux");
    }
    void volume(){
        if(engine!=null)engine.setVolume(muted?0f:1f,muted?0f:1f);
    }
    void applySpeed(){
        if(engine==null||!screen.isPlaying()||screen.getDuration()<=0)return;
        try{engine.setPlaybackParams(engine.getPlaybackParams().setSpeed(speed));}
        catch(RuntimeException e){host.message("Vitesse non prise en charge");}
    }
    interface Selection {void select(int index);}
    void choose(String caption,String[] names,Selection action){
        if(closed)return;
        new AlertDialog.Builder(host).setTitle(caption)
            .setItems(names,(d,i)->{if(!closed)action.select(i);})
            .setNegativeButton("Retour",null).show();
    }
    void tracks(){
        if(!ready)return;
        try{
            MediaPlayer source=engine;
            MediaPlayer.TrackInfo[] all=engine.getTrackInfo();
            ArrayList<String> names=new ArrayList<>();ArrayList<Integer> ids=new ArrayList<>();
            for(int i=0;i<all.length;i++){
                int k=all[i].getTrackType();
                if(k!=2&&k!=3&&k!=4)continue;
                names.add((k==2?"Audio":"Sous-titres")+"   /   "+all[i].getLanguage()+"  •  "+(i+1));ids.add(i);
            }
            names.add("Désactiver les sous-titres");
            choose("Pistes intégrées",names.toArray(new String[0]),j->{
                if(!ready||engine!=source)return;
                try{
                    if(j<ids.size())engine.selectTrack(ids.get(j));
                    else for(int type:new int[]{3,4}){
                        int idx=engine.getSelectedTrack(type);if(idx>=0)engine.deselectTrack(idx);
                    }
                }catch(RuntimeException e){host.message("Piste indisponible");}
            });
        }catch(RuntimeException e){host.message("Pistes indisponibles");}
    }
    void menu(){
        String[] ratios={"Adapter","Zoom","Étirer"};
        choose("Lecture",new String[]{muted?"Rétablir le son":"Couper le son","Vitesse   /   "+speed+"×",
            "Image   /   "+ratios[mode],"Saut   /   "+step+" s","Audio et sous-titres","Recommencer",
            "Arrêt du lecteur","Ajouter aux favoris","Fermer le lecteur"},i->{
            switch(i){
                case 0:muted=!muted;volume();break;
                case 1:choose("Vitesse des vidéos",new String[]{"0,5×","0,75×","1×","1,25×","1,5×","1,75×","2×"},j->{
                    speed=.5f+j*.25f;host.data.edit().putFloat("speed",speed).apply();applySpeed();
                });break;
                case 2:choose("Format de l’image",ratios,j->{
                    mode=j;host.data.edit().putInt("mode",j).apply();if(screen!=null)screen.requestLayout();
                });break;
                case 3:choose("Saut",new String[]{"5 s","10 s","15 s","30 s","60 s"},j->{
                    step=new int[]{5,10,15,30,60}[j];host.data.edit().putInt("step",step).apply();
                });break;
                case 4:tracks();break;
                case 5:seek(0);break;
                case 6:choose("Arrêt du lecteur",new String[]{"Annuler le minuteur","15 min","30 min","45 min","1 h","1 h 30"},j->{
                    frame.removeCallbacks(stop);
                    if(j>0)frame.postDelayed(stop,Hub.MINUTES[j]*60000L);
                    host.message(j>0?"Arrêt dans "+Hub.MINUTES[j]+" min":"Minuteur du lecteur désactivé");
                });break;
                case 7:host.saveFavorite(queue.get(index),false);break;
                case 8:host.closePlayer();break;
            }
        });
    }
    final Runnable stop=()->{if(!closed)endSession();};
    void endSession(){host.closePlayer();}
    boolean key(KeyEvent event){
        int k=event.getKeyCode();
        boolean down=event.getAction()==KeyEvent.ACTION_DOWN;
        boolean press=down&&event.getRepeatCount()==0;
        switch(k){
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:case KeyEvent.KEYCODE_SPACE:if(press)toggle();return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY:if(press&&(!ready||!screen.isPlaying()))toggle();return true;
            case KeyEvent.KEYCODE_MEDIA_PAUSE:if(press)pause();return true;
            case KeyEvent.KEYCODE_MENU:if(press)menu();return true;
            case KeyEvent.KEYCODE_CHANNEL_UP:case KeyEvent.KEYCODE_MEDIA_NEXT:if(press&&queue.size()>1)load(index+1);return true;
            case KeyEvent.KEYCODE_CHANNEL_DOWN:case KeyEvent.KEYCODE_MEDIA_PREVIOUS:if(press&&queue.size()>1)load(index-1);return true;
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:if(press)skip(step);return true;
            case KeyEvent.KEYCODE_MEDIA_REWIND:if(press)skip(-step);return true;
        }
        if(k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER||(k>=19&&k<=22)){
            boolean hidden=bar.getVisibility()!=View.VISIBLE;
            if(down)reveal();
            if(hidden&&press){
                if(k==21||k==22)skip(k==21?-step:step);
                if(k==23||k==66)toggle();
                toggle.requestFocus();return true;
            }
        }
        return false;
    }
    void save(){
        if(!ready||!host.data.getBoolean("resume",true))return;
        int ms=screen.getCurrentPosition(),len=screen.getDuration();
        if(len<=0)return;
        if(ms>3000&&ms<len-4000)bookmarks.edit().putInt(key,ms).apply();
        else bookmarks.edit().remove(key).apply();
    }
    void stopVideo(){
        save();ready=false;engine=null;
        if(screen!=null){
            screen.setOnPreparedListener(null);screen.setOnErrorListener(null);screen.setOnCompletionListener(null);
            screen.stopPlayback();frame.removeView(screen);screen=null;
        }
    }
    void release(){
        closed=true;++revision;stopVideo();
        frame.removeCallbacks(update);frame.removeCallbacks(hide);frame.removeCallbacks(stop);
        if(frame.getParent()!=null)((ViewGroup)frame.getParent()).removeView(frame);
        host.getWindow().getDecorView().setSystemUiVisibility(oldUI);
        if(host.getRequestedOrientation()!=oldRotation)host.setRequestedOrientation(oldRotation);
    }
}
