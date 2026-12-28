package fr.ox.v2;

import android.app.*;
import android.content.*;
import android.media.MediaMetadata;
import android.media.session.*;
import android.os.*;
import androidx.media3.common.*;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.exoplayer.*;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import static fr.ox.v2.AudioCatalog.*;
import java.util.*;

/** Une session pour les radios, les albums CC0 et les fichiers de l’appareil. */
public final class AudioPlayback extends Service {
    static AudioPlayback current;
    static List<Entry> pending;
    static int start;
    static Runnable listener;
    static final String CHANNEL="ox_audio";
    final Handler timer=new Handler(Looper.getMainLooper());
    final Handler sleepTimer=new Handler(Looper.getMainLooper());
    long sleepAt;
    void sleep(int minutes){
        sleepTimer.removeCallbacksAndMessages(null);sleepAt=0;
        if(minutes>0){
            sleepAt=SystemClock.uptimeMillis()+minutes*60000L;
            sleepTimer.postAtTime(this::end,sleepAt);
        }
    }
    int remaining(){return (int)Math.max(0,(sleepAt-SystemClock.uptimeMillis()+59999)/60000);}
    android.media.session.MediaSession session;
    ExoPlayer player;
    List<Entry> queue;
    int pos,attempt;
    boolean seekingAllowed(){return item()!=null&&!item().type.equals(RADIO);}
    boolean hasBackup(){return item()!=null&&attempt+1<item().links.size();}
    String status="";
    Entry item(){return queue==null||queue.isEmpty()?null:queue.get(pos);}
    static void update(){if(listener!=null)listener.run();}
    static void play(Context c,List<Entry> items,Entry selected,boolean mix){
        ArrayList<Entry> list=new ArrayList<>();
        for(Entry x:items)if(x.nativeAudio()&&(x.type.equals(RADIO)==selected.type.equals(RADIO)))list.add(x);
        if(list.isEmpty()||!list.contains(selected))return;
        if(mix){list.remove(selected);Collections.shuffle(list);list.add(0,selected);}
        pending=list;start=list.indexOf(selected);
        try{c.startService(new Intent(c,AudioPlayback.class).setAction("start"));}
        catch(RuntimeException e){pending=null;android.widget.Toast.makeText(c,"Lecture audio indisponible",1).show();}
    }
    static void stopAudio(Context c){
        pending=null;
        if(current!=null)current.end();
    }
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public void onCreate(){
        super.onCreate();current=this;
        settings=getSharedPreferences("ox.audio",MODE_PRIVATE);
        repeat=settings.getInt("repeat",0);fade=settings.getInt("fade",0);
        session=new android.media.session.MediaSession(this,"Ox audio");
        session.setCallback(new android.media.session.MediaSession.Callback(){
            @Override public void onPlay(){resumeAudio();}
            @Override public void onPause(){pauseAudio();}
            @Override public void onStop(){end();}
            @Override public void onSkipToNext(){skip(1);}
            @Override public void onSkipToPrevious(){skip(-1);}
            @Override public void onSeekTo(long ms){seek(ms);}
        });
        if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager.class).createNotificationChannel(
            new NotificationChannel(CHANNEL,"Radio et musique",NotificationManager.IMPORTANCE_LOW));
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        String action=intent==null?"":intent.getAction();
        if("start".equals(action)&&pending!=null){
            queue=new ArrayList<>(pending);pos=start;pending=null;attempt=0;counted=false;if(repeat==3)repeat=0;open();
        }else if(item()==null)stopSelf();
        else if("stop".equals(action))end();
        else if("toggle".equals(action))toggle();
        else if("next".equals(action))skip(1);
        else if("prev".equals(action))skip(-1);
        return START_NOT_STICKY;
    }
    PendingIntent button(String name){
        return PendingIntent.getService(this,0,new Intent(this,AudioPlayback.class).setAction(name),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    boolean playing(){return player!=null&&player.getPlayWhenReady();}
    void publish(String message){
        status=message;
        Entry x=item();if(x==null)return;
        boolean active=playing();
        session.setActive(true);
        long now=player==null?0:player.getCurrentPosition();
        MediaMetadata.Builder tags=new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,x.name)
            .putString(MediaMetadata.METADATA_KEY_ARTIST,info(x));
        if(seekingAllowed()&&player!=null&&player.getDuration()>0)tags.putLong(MediaMetadata.METADATA_KEY_DURATION,player.getDuration());
        session.setMetadata(tags.build());
        session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|
            PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_STOP|PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS|(seekingAllowed()?PlaybackState.ACTION_SEEK_TO:0))
            .setState(active?PlaybackState.STATE_PLAYING:PlaybackState.STATE_PAUSED,now,active?1f:0f).build());
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        PendingIntent show=PendingIntent.getActivity(this,0,new Intent(this,AudioDesk.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),PendingIntent.FLAG_IMMUTABLE);
        Notification n=b.setContentTitle(x.name).setContentText(status+"  ·  "+info(x)).setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(active).setShowWhen(false).setOnlyAlertOnce(true).setContentIntent(show).setDeleteIntent(button("stop"))
            .addAction(android.R.drawable.ic_media_previous,"Précédent",button("prev"))
            .addAction(active?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,active?"Pause":"Lecture",button("toggle"))
            .addAction(android.R.drawable.ic_media_next,"Suivant",button("next"))
            .addAction(android.R.drawable.ic_delete,"Arrêter",button("stop"))
            .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0,1,2)).build();
        startForeground(425,n);update();
    }
    void clear(){
        cancelMix();
        timer.removeCallbacksAndMessages(null);
        if(player!=null){ExoPlayer p=player;player=null;p.release();}
    }
    String info(Entry x){
        if(x.type.equals(RADIO))return x.note;
        return (pos+1)+"/"+queue.size()+"  ·  "+(attempt>0?x.note.replaceFirst("^FLAC","MP3"):x.note);
    }
    static final String[] MODES={"Désactivée","Toute la file","Ce titre en boucle","Ce titre encore une fois"};
    static final int[] SPEEDS={50,75,90,100,110,125,150,175,200};
    final Handler mixing=new Handler(Looper.getMainLooper());
    int repeat,fade;
    boolean failedMix,counted;
    SharedPreferences settings;
    ExoPlayer incoming;
    AudioTone tone,secondTone;
    int successor=-1;
    final Runnable monitor=this::mix;
    final androidx.media3.common.AudioAttributes attributes=new androidx.media3.common.AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build();
    static int next(int current,int size,int mode){
        if(size<1||current<0||current>=size)return -1;
        if(mode==2||mode==3)return current;
        if(current+1<size)return current+1;
        return mode==1?0:-1;
    }
    void repeat(int value){
        repeat=value;
        settings.edit().putInt("repeat",value==3?0:value).apply();
        cancelMix();schedule();
    }
    void apply(ExoPlayer p,AudioTone eq){
        if(p==null)return;
        eq.desired=AudioTone.read(settings);
        if(seekingAllowed()){
            p.setPlaybackSpeed(Math.max(.5f,Math.min(2f,settings.getInt("speed",100)/100f)));
            p.setSkipSilenceEnabled(settings.getBoolean("silence",false));
        }
    }
    void tune(){
        int value=settings.getInt("fade",0);
        if(fade!=value){fade=value;cancelMix();}
        apply(player,tone);apply(incoming,secondTone);schedule();
    }
    void cancelMix(){
        mixing.removeCallbacksAndMessages(null);successor=-1;failedMix=false;
        if(incoming!=null){ExoPlayer p=incoming;incoming=null;p.release();}
        if(player!=null&&player.getVolume()!=1f)player.setVolume(1f);
    }
    void schedule(){
        mixing.removeCallbacks(monitor);
        if(player!=null&&player.isPlaying()&&fade>0&&seekingAllowed()&&!failedMix)mixing.postDelayed(monitor,160);
    }
    void completion(){
        int index=next(pos,queue.size(),repeat);
        if(repeat==3)repeat=0;
        if(index<0){end();return;}
        if(incoming!=null&&index==successor&&incoming.getPlaybackState()==Player.STATE_READY){
            ExoPlayer a=incoming;AudioTone eq=secondTone;incoming=null;
            clear();pos=index;attempt=0;counted=false;
            player=a;tone=eq;
            a.setAudioAttributes(attributes,true);a.setVolume(1);listen(a,false);a.play();
            publish("Lecture");record();schedule();return;
        }
        jump(index);
    }
    void mix(){
        if(player==null||!player.isPlaying()||item()==null||!seekingAllowed()||fade<1)return;
        long duration=player.getDuration(),left=duration-player.getCurrentPosition();
        int index=next(pos,queue.size(),repeat);
        if(index<0||index==pos||failedMix)return;
        if(duration<=0){mixing.postDelayed(monitor,1000);return;}
        long ms=Math.min(fade*1000L,duration/3);
        if(left>ms+2500L){mixing.postDelayed(monitor,Math.min(1000,(left-ms-2000)/2));return;}
        try{
            if(incoming==null){
                successor=index;
                secondTone=new AudioTone();
                incoming=create(queue.get(index),0,secondTone,false);
                ExoPlayer b=incoming;
                b.addListener(new Player.Listener(){
                    @Override public void onPlayerError(PlaybackException err){
                        if(b==incoming)mixing.post(()->{if(b==incoming){cancelMix();failedMix=true;}});
                    }
                });
                b.setVolume(0);b.prepare();
            }
            if(incoming.getPlaybackState()==Player.STATE_ENDED){cancelMix();failedMix=true;return;}
            if(left<=ms&&incoming.getPlaybackState()==Player.STATE_READY){
                if(!incoming.getPlayWhenReady())incoming.play();
                double progress=Math.min(1,Math.max(0,1.0-left/(double)Math.max(1,ms)));
                if(incoming.isPlaying()){
                    player.setVolume((float)Math.cos(progress*Math.PI/2));
                    incoming.setVolume((float)Math.sin(progress*Math.PI/2));
                }
            }
            mixing.postDelayed(monitor,left<=ms?45:155);
        }catch(RuntimeException ex){cancelMix();failedMix=true;}
    }
    void seek(long value){
        if(player==null||!seekingAllowed())return;
        cancelMix();long max=player.getDuration();
        player.seekTo(Math.max(0,max>0?Math.min(value,max):value));schedule();
    }
    void jump(int target){
        if(queue==null||target<0||target>=queue.size())return;
        cancelMix();pos=target;attempt=0;counted=false;open();
    }
    void changedQueue(){cancelMix();schedule();update();}
    void add(Entry x,boolean first){
        if(!seekingAllowed()||!x.nativeAudio()||x.type.equals(RADIO))return;
        queue.add(first?pos+1:queue.size(),x);changedQueue();
    }
    void move(int at,int to){
        if(queue==null||at==to||at<0||at>=queue.size()||to<0||to>=queue.size())return;
        queue.add(to,queue.remove(at));
        if(at==pos)pos=to;
        else if(at<pos&&to>=pos)pos--;
        else if(at>pos&&to<=pos)pos++;
        changedQueue();
    }
    void remove(int at){
        if(queue==null||at<0||at>=queue.size())return;
        if(queue.size()==1){end();return;}
        queue.remove(at);
        if(at==pos){jump(Math.min(at,queue.size()-1));return;}
        if(at<pos)pos--;
        changedQueue();
    }
    void shuffle(){
        if(!seekingAllowed())return;
        Entry keep=queue.remove(pos);Collections.shuffle(queue);queue.add(0,keep);pos=0;
        changedQueue();
    }
    void record(){
        if(counted||player==null||!player.isPlaying()||!seekingAllowed())return;
        counted=true;
        List<Entry> history=decode(settings.getString("recentAudio","[]"));
        Entry playing=item();history.removeIf(x->x.key().equals(playing.key()));
        history.add(0,playing);
        String key="plays/"+playing.key();
        settings.edit().putString("recentAudio",encode(history.subList(0,Math.min(100,history.size()))))
            .putInt(key,settings.getInt(key,0)+1).apply();
    }
    ExoPlayer create(Entry x,int source,AudioTone eq,boolean primary){
        boolean radio=x.type.equals(RADIO),song=x.type.equals(SONG);
        if(!x.nativeAudio()||((radio||song)&&source>=x.links.size()))throw new IllegalArgumentException();
        String link=(radio||song)?x.links.get(source):x.id;
        if(!(song?MusicShelf.stream(x,link):radio?LiveGuide.safe(link):x.type.equals(LOCAL)&&link.startsWith("content://")))
            throw new IllegalArgumentException();
        androidx.media3.datasource.DataSource.Factory audio=(radio||song)?()->new LiveHttp(null,true):new DefaultDataSource.Factory(this);
        ExoPlayer p=new ExoPlayer.Builder(this,AudioTone.renderer(this,eq)).setMediaSourceFactory(new DefaultMediaSourceFactory(audio)).build();
        try{
            p.setAudioAttributes(attributes,primary);p.setHandleAudioBecomingNoisy(true);
            apply(p,eq);
            MediaItem.Builder media=new MediaItem.Builder().setUri(link);
            if(radio&&link.toLowerCase(Locale.ROOT).contains(".m3u8"))media.setMimeType(MimeTypes.APPLICATION_M3U8);
            if(song)media.setMimeType(link.toLowerCase(Locale.ROOT).endsWith(".flac")?MimeTypes.AUDIO_FLAC:MimeTypes.AUDIO_MPEG);
            p.setMediaItem(media.build());return p;
        }catch(RuntimeException e){p.release();throw e;}
    }
    void listen(ExoPlayer p,boolean radio){
        p.addListener(new Player.Listener(){
            @Override public void onPlayerError(PlaybackException error){if(player==p)fail(p);}
            @Override public void onPlaybackStateChanged(int state){
                if(player!=p)return;
                if(state==Player.STATE_READY){
                    timer.removeCallbacksAndMessages(null);
                    publish(playing()?(radio?"En direct":"Lecture"):"Pause");record();schedule();
                }else if(state==Player.STATE_ENDED){
                    if(radio)fail(p);else completion();
                }
            }
            @Override public void onIsPlayingChanged(boolean active){
                if(player!=p)return;
                if(!active&&incoming!=null&&p.getPlaybackState()!=Player.STATE_ENDED)incoming.pause();
                if(active){record();schedule();}
            }
            @Override public void onPlayWhenReadyChanged(boolean enabled,int reason){
                if(p==player&&p.getPlaybackState()==Player.STATE_READY)publish(enabled?(radio?"En direct":"Lecture"):"Pause");
            }
        });
    }
    void open(){
        clear();Entry x=item();if(x==null)return;
        if((x.type.equals(RADIO)||x.type.equals(SONG))&&attempt>=x.links.size()){
            publish(x.type.equals(RADIO)?"Station indisponible":"Titre indisponible");return;
        }
        try{
            tone=new AudioTone();
            ExoPlayer p=create(x,attempt,tone,true);
            player=p;listen(p,x.type.equals(RADIO));p.setPlayWhenReady(true);
            publish(attempt==0?"Chargement…":x.type.equals(SONG)?"Secours MP3…":"Source "+(attempt+1)+"…");
            timer.postDelayed(()->{if(player==p&&p.getPlaybackState()!=Player.STATE_READY)fail(p);},16000);
            p.prepare();
        }catch(RuntimeException e){
            clear();
            if(hasBackup()){attempt++;open();}
            else publish("Lecture impossible");
        }
    }
    void fail(ExoPlayer p){
        timer.post(()->{
            if(p!=player)return;
            clear();
            if(hasBackup()){attempt++;open();}
            else publish(item().type.equals(RADIO)?"Station indisponible":item().type.equals(SONG)?"Titre indisponible":"Fichier inaccessible");
        });
    }
    void skip(int direction){
        if(item()==null)return;
        if(repeat==3)repeat=0;
        jump(Math.floorMod(pos+direction,queue.size()));
    }
    void pauseAudio(){if(player!=null){if(incoming!=null)incoming.pause();player.pause();publish("Pause");}}
    void resumeAudio(){if(item()==null)return;if(player==null||item().type.equals(RADIO)){attempt=0;open();}else player.play();}
    void toggle(){if(playing())pauseAudio();else resumeAudio();}
    void end(){
        sleep(0);clear();queue=null;session.setActive(false);stopForeground(true);stopSelf();update();
    }
    @Override public void onDestroy(){
        sleep(0);clear();session.release();if(current==this)current=null;update();super.onDestroy();
    }
}
