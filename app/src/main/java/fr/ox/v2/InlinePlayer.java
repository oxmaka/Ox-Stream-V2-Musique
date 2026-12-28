package fr.ox.v2;

import android.graphics.Color;
import android.view.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.*;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;

/** Lecture VOD exclusivement native. Aucun document du fournisseur n'est affiché. */
final class InlinePlayer extends FrameLayout implements Player.Listener {
    final Catalog owner;
    final int id;
    final PlayerView screen;
    final ExoPlayer engine;
    final int resumeAt;
    private volatile String movieUrl;
    private volatile ArteDirectory.Plan arte;
    boolean expanded,hidden,released,failed,suspended,ready,ended;
    float x,y,w,h;
    private boolean extended,heldForLanguage;
    final Runnable timeout=this::loadingDeadline;
    void armDeadline(){
        removeCallbacks(timeout);
        postDelayed(timeout,25000);
    }
    void loadingDeadline(){
        if(!alive()||suspended)return;
        // Une reprise entre deux images clés peut demander un décodage initial coûteux.
        if(!extended&&!ready&&engine.getPlaybackState()==Player.STATE_BUFFERING
            &&(engine.getVideoFormat()!=null||engine.getBufferedPosition()>engine.getCurrentPosition()+500||
            arte!=null&&arte.lastFragment!=0&&System.nanoTime()-arte.lastFragment<20000000000L)){
            extended=true;
            postDelayed(timeout,45000);
            return;
        }
        fail();
    }
    final Runnable tick=new Runnable(){
        public void run(){
            if(!alive()||suspended)return;
            if(ready&&!ended)publish("video");
            postDelayed(this,900);
        }
    };
    InlinePlayer(Catalog a,int serial,int resume){
        super(a);AudioPlayback.stopAudio(a);owner=a;id=serial;resumeAt=resume;
        setBackgroundColor(Color.BLACK);
        setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
        screen=new PlayerView(a);screen.setUseController(false);
        screen.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);
        screen.setFocusable(false);
        addView(screen,new LayoutParams(-1,-1));
        DefaultHttpDataSource.Factory http=new DefaultHttpDataSource.Factory().setUserAgent("OxStreamAndroid/2.11")
            .setConnectTimeoutMs(6000).setReadTimeoutMs(9500).setAllowCrossProtocolRedirects(false);
        androidx.media3.datasource.DataSource.Factory video=()->{
            String source=movieUrl;
            if(arte!=null)return new ArteDataSource(arte,maxWidth,maxHeight);
            if(DirectNetwork.DOCUMENTARY.equals(source))return http.createDataSource();
            return new MovieDataSource(http.createDataSource(),source);
        };
        engine=new ExoPlayer.Builder(a).setLoadControl(new DefaultLoadControl.Builder()
            .setBufferDurationsMs(12000,30000,600,2400).setPrioritizeTimeOverSizeThresholds(true).build())
            .setMediaSourceFactory(new DefaultMediaSourceFactory(a).setDataSourceFactory(video)).build();
        engine.setAudioAttributes(AudioAttributes.DEFAULT,true);
        engine.setTrackSelectionParameters(engine.getTrackSelectionParameters().buildUpon()
            .clearViewportSizeConstraints().setForceHighestSupportedBitrate(true)
            .setPreferredAudioLanguages("fr","fra","fre").setPreferredTextLanguage("fr").setTrackTypeDisabled(C.TRACK_TYPE_TEXT,true).build());
        screen.setPlayer(engine);engine.addListener(this);
        setOnClickListener(v->command("toggle"));
        screen.setOnClickListener(v->command("toggle"));
    }
    private int maxWidth=Integer.MAX_VALUE,maxHeight=Integer.MAX_VALUE;
    void load(String url){load(url,0,0);}
    void load(String url,int width,int height){load(url,width,height,resumeAt*1000L,true);}
    void load(String url,int width,int height,long position,boolean start){
        if(width>0&&height>0){
            maxWidth=width;maxHeight=height;
            engine.setTrackSelectionParameters(engine.getTrackSelectionParameters().buildUpon()
                .setMaxVideoSize(width,height).build());
        }
        arte=ArteDirectory.lookup(url);
        if(arte==null&&!DirectNetwork.playable(url)){fail();return;}
        if(arte!=null&&arte.warning!=null)Toast.makeText(owner,arte.warning,Toast.LENGTH_LONG).show();
        movieUrl=url;
        MediaItem item=new MediaItem.Builder().setUri(url).setMimeType(url.equals(DirectNetwork.DOCUMENTARY)?MimeTypes.VIDEO_WEBM:android.net.Uri.parse(url).getPath().endsWith(".mp4")?MimeTypes.VIDEO_MP4:MimeTypes.APPLICATION_M3U8).build();
        engine.setMediaItem(item,position);engine.prepare();engine.setPlayWhenReady(start);
        armDeadline();postDelayed(tick,600);
    }
    boolean alive(){return !released&&!failed&&owner.player==this&&!owner.isFinishing()&&!owner.isDestroyed();}
    void position(float left,float top,float width,float height){
        if(!(left>=0&&top>=0&&width>0&&height>0&&left+width<=1.01f&&top+height<=1.01f))return;
        x=left;y=top;w=width;h=height;resize();
    }
    void resize(){
        if(released||owner.page==null)return;
        LayoutParams p=new LayoutParams(-1,-1,Gravity.TOP|Gravity.LEFT);
        if(!expanded){
            int width=owner.page.getWidth(),height=owner.page.getHeight();
            p.width=Math.max(1,Math.round(width*w));p.height=Math.max(1,Math.round(height*h));
            p.leftMargin=Math.round(width*x);p.topMargin=Math.round(height*y);
        }
        setLayoutParams(p);
    }
    // Pour les listes à pistes audio séparées, un débit élevé n'implique pas
    // toujours une résolution élevée. Ne modifier que le groupe vidéo.
    @Override public void onTracksChanged(Tracks tracks){
        if(!alive())return;
        Tracks.Group best=null;
        Format top=null;
        int choice=-1;
        for(Tracks.Group g:tracks.getGroups()){
            if(g.getType()!=C.TRACK_TYPE_VIDEO)continue;
            for(int i=0;i<g.length;i++){
                if(!g.isTrackSupported(i))continue;
                Format f=g.getTrackFormat(i);
                if(f.height>maxHeight||f.width>maxWidth||f.height<=0||f.width<=0||
                   (f.roleFlags&C.ROLE_FLAG_TRICK_PLAY)!=0)continue;
                if(top==null||f.height>top.height||f.height==top.height&&
                   (f.width>top.width||f.width==top.width&&f.bitrate>top.bitrate)){
                    best=g;choice=i;top=f;
                }
            }
        }
        if(best!=null&&!best.isTrackSelected(choice)){
            TrackSelectionOverride override=new TrackSelectionOverride(best.getMediaTrackGroup(),choice);
            if(!override.equals(engine.getTrackSelectionParameters().overrides.get(best.getMediaTrackGroup())))
                engine.setTrackSelectionParameters(engine.getTrackSelectionParameters().buildUpon()
                    .setOverrideForType(override).build());
        }
    }
    void publish(String state){
        int pos=Math.max(0,(int)(engine.getCurrentPosition()/1000));
        int dur=Math.max(0,(int)(Math.max(0L,engine.getDuration())/1000));
        owner.notifyMovie(id,state,pos,dur,!engine.getPlayWhenReady()||ended);
    }
    void fail(){stopWithError("error");}
    void stopWithError(String state){
        if(!alive())return;
        failed=true;removeCallbacks(tick);removeCallbacks(timeout);
        setKeepScreenOn(false);engine.stop();
        if(expanded)expand(false);
        owner.notifyMovie(id,state,0,0,false);
    }
    @Override public void onPlayerError(PlaybackException ex){
        int code=ex.errorCode;
        if(code==PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED||code==PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED)
            post(()->stopWithError("audioerror"));
        else if(code==PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED||code==PlaybackException.ERROR_CODE_DECODER_INIT_FAILED)
            post(()->stopWithError("codecerror"));
        else post(this::fail);
    }
    @Override public void onIsPlayingChanged(boolean value){
        setKeepScreenOn(value);
        if(alive()&&ready&&!ended)publish("video");
    }
    @Override public void onPlaybackStateChanged(int state){
        if(!alive())return;
        removeCallbacks(timeout);
        if(state==Player.STATE_READY){
            ready=true;ended=false;publish("video");
        }else if(state==Player.STATE_ENDED&&!ended){
            ended=true;publish("ended");
        }else if(state==Player.STATE_BUFFERING&&!suspended)armDeadline();
    }
    void expand(boolean value){
        expanded=value;resize();
        owner.getWindow().getDecorView().setSystemUiVisibility(value?5894:0);
        screen.setUseController(value);
        if(value)screen.showController();
        else{screen.hideController();owner.page.requestFocus();owner.notifyMovie(id,"small",0,0,false);}
    }
    boolean back(){
        if(!expanded)return false;
        expand(false);return true;
    }
    void captions(){
        boolean disabled=engine.getTrackSelectionParameters().disabledTrackTypes.contains(C.TRACK_TYPE_TEXT);
        boolean supported=engine.getCurrentTracks().isTypeSupported(C.TRACK_TYPE_TEXT);
        if(supported)engine.setTrackSelectionParameters(engine.getTrackSelectionParameters().buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT,!disabled).build());
        Toast.makeText(owner,!supported?"Aucun sous-titre disponible":disabled?"Sous-titres activés":"Sous-titres désactivés",Toast.LENGTH_SHORT).show();
    }
    void command(String cmd){
        if(released)return;
        switch(cmd){
            case "holdLanguage":
                if(!suspended&&!ended&&engine.getPlayWhenReady()){
                    heldForLanguage=true;
                    engine.pause();
                }
                return;
            case "restoreLanguage":
                if(heldForLanguage&&!suspended&&!ended&&alive())engine.play();
                heldForLanguage=false;
                return;
            case "hide":hidden=true;setVisibility(INVISIBLE);return;
            case "show":hidden=false;setVisibility(VISIBLE);resize();return;
            case "full":if(!failed)expand(true);return;
            case "toggle":
                heldForLanguage=false;
                if(ended){engine.seekTo(0);engine.play();}
                else if(engine.getPlayWhenReady())engine.pause();else engine.play();break;
            case "restart":engine.seekTo(0);engine.play();break;
            case "forward":case "rewind":
                long to=engine.getCurrentPosition()+(cmd.equals("forward")?10000:-10000);
                long limit=engine.getDuration();if(limit>0)to=Math.min(to,limit-1);
                engine.seekTo(Math.max(to,0));break;
            case "captions":captions();return;
            default:return;
        }
        if(expanded)screen.showController();
        if(ready&&!ended)publish("video");
    }
    boolean handle(KeyEvent e){
        if(hidden||released)return false;
        int k=e.getKeyCode();
        boolean down=e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0;
        if(k==KeyEvent.KEYCODE_MENU){
            if(down){if(expanded)expand(false);owner.notifyMovie(id,"menu",0,0,false);}
            return true;
        }
        if(failed)return false;
        if(k==KeyEvent.KEYCODE_MEDIA_FAST_FORWARD||k==KeyEvent.KEYCODE_MEDIA_REWIND){
            if(down)command(k==KeyEvent.KEYCODE_MEDIA_REWIND?"rewind":"forward");return true;
        }
        if(k==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE||k==KeyEvent.KEYCODE_MEDIA_PLAY||k==KeyEvent.KEYCODE_MEDIA_PAUSE||
            expanded&&RemotePointer.selectKey(k)){
            if(down){
                if(k==KeyEvent.KEYCODE_MEDIA_PAUSE)engine.pause();
                else if(k==KeyEvent.KEYCODE_MEDIA_PLAY)engine.play();
                else command("toggle");
            }
            return true;
        }
        if(expanded&&RemotePointer.direction(k)){
            if(down){
                if(k==KeyEvent.KEYCODE_DPAD_LEFT||k==KeyEvent.KEYCODE_DPAD_RIGHT)command(k==KeyEvent.KEYCODE_DPAD_LEFT?"rewind":"forward");
                else if(k==KeyEvent.KEYCODE_DPAD_DOWN)expand(false);else screen.showController();
            }
            return true;
        }
        return false;
    }
    void suspendPlayback(){
        heldForLanguage=false;
        if(!released)engine.pause();
        suspended=true;removeCallbacks(tick);removeCallbacks(timeout);setKeepScreenOn(false);
    }
    void resumeView(){
        if(!suspended||!alive())return;
        suspended=false;post(tick);
        if(engine.getPlaybackState()==Player.STATE_BUFFERING)armDeadline();
    }
    void release(){
        if(released)return;
        released=true;removeCallbacks(tick);removeCallbacks(timeout);
        if(expanded)owner.getWindow().getDecorView().setSystemUiVisibility(0);
        engine.removeListener(this);screen.setPlayer(null);engine.release();
    }
}
