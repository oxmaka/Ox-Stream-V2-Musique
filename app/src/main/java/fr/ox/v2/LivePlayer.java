package fr.ox.v2;

import android.graphics.Color;
import android.view.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.exoplayer.*;
import androidx.media3.exoplayer.hls.HlsMediaSource;
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy;
import androidx.media3.ui.PlayerView;
import java.util.*;
import static fr.ox.v2.LiveGuide.*;
import static fr.ox.v2.OxPage.*;

final class LivePlayer {
    /** Chaque URL a droit à une tentative par cycle, même après un changement manuel de source. */
    static final class Cycle {
        int count,at,tried;
        boolean retried;
        void start(int size,int first){count=size;at=Math.floorMod(first,size);tried=1;retried=false;}
        boolean retryRelay(Source source,boolean started,String reason){
            boolean eligible=VavooIndex.source(source)||LiveExtras.relay(source.feed,source.url)||LiveProviders.sports(source.feed,source.url);
            if(started||retried||tried<count||!eligible||reason.startsWith("HTTP 4")||reason.startsWith("format")
                ||reason.startsWith("vidéo")||reason.equals("lien refusé"))return false;
            retried=true;return true;
        }
        boolean next(){
            if(tried>=count)return false;
            at=(at+1)%count;tried++;return true;
        }
    }
    final LiveTV host;
    final List<Station> stations;
    final FrameLayout frame;
    final PlayerView screen;
    final LinearLayout bar;
    final TextView label,state,toggle;
    final LiveTV.Badge badge;
    final Cycle cycle=new Cycle();
    final M6Live m6=new M6Live();
    final TextView compat,official,diagnosis,bowd;
    final int oldUi;
    ExoPlayer engine;
    int index,generation;
    boolean closed,paused,failed,ready;
    List<Source> selection=Collections.emptyList();
    boolean checking,refreshed;
    int audioChecks;
    static boolean silentBackup(int frames,int buffers,int checks,boolean backup){
        return backup&&checks>=2&&frames>=12&&buffers==0;
    }
    final Runnable remember=new Runnable(){
        @Override public void run(){
            if(closed||paused||!ready||engine==null||!engine.isPlaying())return;
            Source current=selection.get(cycle.at);
            if(!VavooIndex.source(current))return;
            androidx.media3.exoplayer.DecoderCounters v=engine.getVideoDecoderCounters(),a=engine.getAudioDecoderCounters();
            int frames=v==null?0:v.renderedOutputBufferCount;
            int samples=a==null?0:a.renderedOutputBufferCount;
            if(silentBackup(frames,samples,++audioChecks,cycle.tried<cycle.count)){
                fallback("audio indisponible");return;
            }
            if(frames<12||samples<12){
                if(audioChecks==4&&frames>=12&&samples==0){
                    info("Image seule · aucun son reçu");
                    if(!BowdGuide.filterFor(station()).isEmpty())bowd.setVisibility(View.VISIBLE);
                    reveal();
                }
                if(audioChecks>=8)return;
                frame.postDelayed(this,2500);return;
            }
            host.favouritesStore.edit().putString("relay."+station().id,VavooIndex.path(current.url))
                .putLong("relayTime."+station().id,System.currentTimeMillis()).apply();
        }
    };
    final Runnable deadline=()->{if(!closed&&!paused&&!failed)fallback("délai");};
    final Runnable hide=()->hideBar();
    LivePlayer(LiveTV h,List<Station> stations){
        AudioPlayback.stopAudio(h);
        this.stations=stations;host=h;
        oldUi=h.getWindow().getDecorView().getSystemUiVisibility();
        frame=new FrameLayout(h);frame.setBackgroundColor(Color.BLACK);frame.setFocusableInTouchMode(true);
        screen=new PlayerView(h);screen.setUseController(false);screen.setFocusable(false);
        frame.addView(screen,-1,-1);
        bar=new LinearLayout(h);bar.setOrientation(LinearLayout.VERTICAL);bar.setBackgroundColor(0xe909101d);
        int p=h.dp(12);bar.setPadding(p,p,p,p);
        LinearLayout row=h.line();
        badge=h.new Badge();row.addView(badge,h.dp(75),h.dp(45));
        LinearLayout copy=new LinearLayout(h);copy.setOrientation(LinearLayout.VERTICAL);copy.setPadding(p,0,0,0);
        label=h.single("",17,PAPER,true);state=h.single("",13,h.accent,false);copy.addView(label);copy.addView(state);
        row.addView(copy,new LinearLayout.LayoutParams(0,-2,1));bar.addView(row,-1,h.dp(58));
        LinearLayout buttons=h.line();bar.addView(buttons,-1,h.dp(48));
        h.button(buttons,"CH −",()->tune(index-1),.85f);
        toggle=h.button(buttons,"Pause",this::toggle,1.15f);
        h.button(buttons,"CH +",()->tune(index+1),.85f);
        h.button(buttons,"Source",()->manual(1),1.1f);
        h.button(buttons,"Fermer",host::closePlayer,1.1f);
        compat=h.button(buttons,"SD",()->{
            m6.reset();m6.reduced=true;
            cycle.start(selection.size(),station().lastPlayed);load();
        },.64f);
        compat.setContentDescription("Réessayer M6 en qualité réduite");
        official=h.button(buttons,"M6+",()->M6Live.official(host),.75f);
        official.setContentDescription("Ouvrir le direct officiel M6+");
        bowd=h.button(buttons,"BowdTV",()->BowdGuide.open(host,BowdGuide.filterFor(station())),1f);
        bowd.setContentDescription("Chercher dans le guide en ligne BowdTV");
        bowd.setVisibility(View.GONE);
        diagnosis=h.single("",13,PAPER,false);
        diagnosis.setSingleLine(false);
        diagnosis.setMaxLines(3);
        bar.addView(diagnosis,-1,-2);
        frame.addView(bar,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        frame.setOnClickListener(v->{if(bar.getVisibility()==View.VISIBLE)hideBar();else reveal();});
        h.shell.addView(frame,-1,-1);h.shell.getChildAt(0).setVisibility(View.INVISIBLE);
        h.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_FULLSCREEN);
        frame.setKeepScreenOn(true);
    }
    Station station(){return stations.get(index);}
    void tune(int i){
        index=Math.floorMod(i,stations.size());
        Station s=station();
        label.setText((s.number==0?"":s.number+"    ")+s.title+"   ·   "+countryName(s.code));
        m6.reset();
        boolean show=M6Live.matches(s);
        compat.setVisibility(show?View.VISIBLE:View.GONE);
        official.setVisibility(show?View.VISIBLE:View.GONE);
        badge.bind(s);refreshed=false;
        select(s);
    }
    void select(Station s){
        selection=LiveProviders.selection(s,LiveProviders.latest);
        int last=Math.min(s.lastPlayed,s.sources.size()-1);
        Source previous=s.sources.get(last);
        String old=previous.url;
        if(LiveProviders.online(previous)&&!VavooIndex.source(previous)){
            for(LiveProviders.Listing entry:LiveProviders.latest.find(s.id)){
                if(entry.feed.equals(LiveProviders.kind(previous))){old=entry.url;break;}
            }
        }
        int chosen=LiveProviders.choose(selection,host.folder,old);
        if(!LiveFolders.VEGETA.equals(host.folder)&&!selection.isEmpty()&&VavooIndex.source(selection.get(0))){
            long age=System.currentTimeMillis()-host.favouritesStore.getLong("relayTime."+s.id,0L);
            String saved=host.favouritesStore.getString("relay."+s.id,"");
            chosen=remembered(selection,saved,age,chosen);
        }
        cycle.start(selection.size(),chosen);load();
        if(LiveProviders.relevant(s)&&System.nanoTime()-LiveProviders.latest.updated>120000000000L){
            LiveStore.downloads.execute(()->LiveProviders.update(false));
        }
    }
    static int remembered(List<Source> selection,String saved,long age,int fallback){
        if(age<0||age>=6*60*60*1000L||saved.isEmpty())return fallback;
        for(int i=0;i<selection.size();i++){
            Source source=selection.get(i);
            if(VavooIndex.source(source)&&VavooIndex.path(source.url).equals(saved))return i;
        }
        return fallback;
    }
    void renew(){
        dispose();int ticket=generation;
        checking=true;refreshed=true;failed=false;ready=false;
        state.setText("Actualisation des sources…");reveal();
        Station current=station();
        LiveStore.downloads.execute(()->{
            LiveProviders.Snapshot fresh=LiveProviders.update(true);
            List<Source> revised=LiveProviders.selection(current,fresh);
            frame.post(()->{
                if(closed||ticket!=generation||current!=station())return;
                checking=false;
                Set<String> old=new HashSet<>();
                for(Source src:selection)old.add(src.url);
                ArrayList<Source> added=new ArrayList<>();
                for(Source src:revised)if(!old.contains(src.url))added.add(src);
                if(added.isEmpty()){unavailable();return;}
                selection=added;
                cycle.start(selection.size(),0);load();
            });
        });
    }
    void manual(int delta){
        if(checking)return;
        if(cycle.count==1&&!failed){Toast.makeText(host,"Une seule source",Toast.LENGTH_SHORT).show();return;}
        m6.reset();cycle.start(cycle.count,cycle.at+delta);load();
    }
    void info(String message){
        Source current=selection.get(cycle.at);
        state.setText(message+(m6.reduced?" · SD":"")+"  ·  "+LiveExtras.label(current)+"  "+(cycle.at+1)+"/"+cycle.count);
    }
    static int deadlineMs(Source source){
        return VavooIndex.source(source)||LiveExtras.relay(source.feed,source.url)||LiveProviders.sports(source.feed,source.url)?45000:15000;
    }
    void arm(){frame.removeCallbacks(deadline);if(!paused)frame.postDelayed(deadline,deadlineMs(selection.get(cycle.at)));}
    void load(){
        dispose();int ticket=generation;
        failed=false;paused=false;ready=false;audioChecks=0;
        diagnosis.setVisibility(View.GONE);bowd.setVisibility(View.GONE);
        info(cycle.retried?"Nouvel essai…":cycle.tried>1?"Essai du secours…":"Connexion…");toggle.setText("Pause");reveal();
        Source source=selection.get(cycle.at);
        try{
            boolean isM6=M6Live.matches(station());
            engine=(isM6||VavooIndex.source(source))?new ExoPlayer.Builder(host,new DefaultRenderersFactory(host)
                .setEnableDecoderFallback(true)).build():new ExoPlayer.Builder(host).build();
            if(isM6&&m6.reduced){
                engine.setTrackSelectionParameters(engine.getTrackSelectionParameters().buildUpon()
                    .setMaxVideoSize(960,540).setMaxVideoBitrate(1500000).setForceLowestBitrate(true).build());
            }
            screen.setPlayer(engine);
            engine.addListener(new Player.Listener(){
                @Override public void onPlayerError(PlaybackException ex){
                    if(ticket==generation&&!closed&&!paused)fallback(M6Live.error(ex));
                }
                @Override public void onPlaybackStateChanged(int st){
                    if(ticket!=generation||closed||paused)return;
                    if(st==Player.STATE_ENDED){fallback("fin du flux");return;}
                    if(st==Player.STATE_BUFFERING&&ready){info("Reconnexion…");arm();reveal();}
                    if(st==Player.STATE_READY&&ready)playing();
                }
                @Override public void onRenderedFirstFrame(){
                    if(ticket==generation&&!closed&&!paused){
                        // La liste des sources est immuable tant que ce guide reste chargé.
                        for(int i=0;i<station().sources.size();i++)
                            if(station().sources.get(i).url.equals(source.url)){station().lastPlayed=i;break;}
                        ready=true;playing();
                    }
                }
            });
            MediaItem item=new MediaItem.Builder().setUri(source.url).setMimeType(MimeTypes.APPLICATION_M3U8).build();
            boolean sports=LiveProviders.sports(source.feed,source.url);
            LiveHttp.Relay relay=VavooIndex.source(source)||sports||LiveExtras.relay(source.feed,source.url)?new LiveHttp.Relay(source.url,sports):null;
            HlsMediaSource stream=new HlsMediaSource.Factory(()->new LiveHttp(relay))
                .setLoadErrorHandlingPolicy(new DefaultLoadErrorHandlingPolicy(1)).createMediaSource(item);
            engine.setMediaSource(stream);engine.prepare();engine.play();arm();
        }catch(RuntimeException e){fallback(M6Live.error(e));}
    }
    void playing(){
        frame.removeCallbacks(deadline);info("En direct");reveal();
        frame.removeCallbacks(remember);
        if(VavooIndex.source(selection.get(cycle.at)))frame.postDelayed(remember,5000);
    }
    void fallback(String reason){
        boolean isM6=M6Live.matches(station());
        if(isM6)m6.record(cycle.at,reason);
        Source current=selection.get(cycle.at);
        if(VavooIndex.source(current)&&VavooIndex.path(current.url).equals(host.favouritesStore.getString("relay."+station().id,"")))
            host.favouritesStore.edit().remove("relay."+station().id).remove("relayTime."+station().id).apply();
        // Une autre résolution peut corriger un échec de décodage. Une erreur
        // d'accès, elle, doit passer directement à la prochaine adresse.
        boolean retry=isM6&&!m6.reduced&&(reason.startsWith("vidéo")||reason.startsWith("format")
            ||reason.equals("délai")||cycle.count==1&&!reason.startsWith("HTTP"));
        if(isM6)m6.reduced=true;
        else retry=cycle.retryRelay(selection.get(cycle.at),ready,reason);
        dispose();
        if(retry||cycle.next()){
            int ticket=generation;
            frame.post(()->{if(!closed&&ticket==generation)load();});
        }else if(!refreshed&&!isM6&&LiveProviders.relevant(station()))renew();
        else unavailable();
    }
    void unavailable(){
        failed=true;
        if(M6Live.matches(station())){
            state.setText("M6 indisponible · Réessayer ou ouvrir M6+");
            diagnosis.setText(m6.summary());diagnosis.setVisibility(View.VISIBLE);
        }else{
            info("Direct indisponible");
            if(!BowdGuide.filterFor(station()).isEmpty()||station().search.startsWith("cine+"))bowd.setVisibility(View.VISIBLE);
        }
        toggle.setText("Réessayer");reveal();
    }
    void reveal(){
        frame.removeCallbacks(hide);bar.setVisibility(View.VISIBLE);
        if(!bar.hasFocus())toggle.requestFocus();
        frame.postDelayed(hide,4800);
    }
    void hideBar(){
        if(!ready||failed||paused||closed||engine==null||!engine.isPlaying())return;
        bar.setVisibility(View.GONE);frame.requestFocus();
    }
    void pause(){
        if(engine==null||paused||closed)return;
        paused=true;frame.removeCallbacks(deadline);engine.pause();info("En pause");toggle.setText("Lire");reveal();
    }
    void toggle(){
        if(checking)return;
        if(failed){m6.reset();refreshed=false;select(station());return;}
        if(engine==null)return;
        if(!paused){pause();return;}
        paused=false;toggle.setText("Pause");
        if(engine.getPlayerError()!=null||engine.getPlaybackState()==Player.STATE_ENDED){load();return;}
        engine.play();
        if(ready&&engine.getPlaybackState()==Player.STATE_READY)playing();
        else {info("Connexion…");arm();reveal();}
    }
    boolean key(KeyEvent e){
        boolean press=e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0;
        int k=e.getKeyCode();
        switch(k){
            case KeyEvent.KEYCODE_BACK:if(e.getAction()==KeyEvent.ACTION_UP)host.closePlayer();return true;
            case KeyEvent.KEYCODE_CHANNEL_UP:case KeyEvent.KEYCODE_MEDIA_NEXT:case KeyEvent.KEYCODE_DPAD_UP:if(press)tune(index+1);return true;
            case KeyEvent.KEYCODE_CHANNEL_DOWN:case KeyEvent.KEYCODE_MEDIA_PREVIOUS:case KeyEvent.KEYCODE_DPAD_DOWN:if(press)tune(index-1);return true;
            case KeyEvent.KEYCODE_MENU:if(press)manual(1);return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:case KeyEvent.KEYCODE_SPACE:if(press)toggle();return true;
            case KeyEvent.KEYCODE_MEDIA_PAUSE:if(press)pause();return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY:if(press&&(failed||paused))toggle();return true;
        }
        if(k==KeyEvent.KEYCODE_DPAD_LEFT||k==KeyEvent.KEYCODE_DPAD_RIGHT||k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER){
            if(bar.getVisibility()!=View.VISIBLE){
                if(press)reveal();
                return true;
            }
            if(press)reveal();
        }
        return false;
    }
    void dispose(){
        ++generation;checking=false;frame.removeCallbacks(deadline);frame.removeCallbacks(remember);
        if(engine!=null){screen.setPlayer(null);engine.release();engine=null;}
    }
    void release(){
        closed=true;dispose();frame.removeCallbacks(hide);
        host.shell.removeView(frame);host.shell.getChildAt(0).setVisibility(View.VISIBLE);
        host.getWindow().getDecorView().setSystemUiVisibility(oldUi);
    }
}
