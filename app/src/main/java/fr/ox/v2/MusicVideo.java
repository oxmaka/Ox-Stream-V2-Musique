package fr.ox.v2;

import android.content.*;
import android.graphics.Color;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.util.*;
import static fr.ox.v2.AudioCatalog.*;

/** Lecteur vidéo visible. Aucun pont JavaScript exposé aux pages distantes. */
public final class MusicVideo extends OxPage {
    static final String VIDEO="video-cc0";
    // Identifiants des éditions dont l'enregistrement musical est publié sous CC0.
    static final String[][] VIDEOS={
        {"g8LOPattxxE","Roller Fever","Loyalty Freak Music"},
        {"XjOpxtWUFik","Coexistenz","Loyalty Freak Music"},
        {"IwaF4oeMd4Y","Battle Theme","Komiku"},
        {"fzbrubmOmZ8","Balance","Komiku"},
        {"hKRr_2tVxPg","Level 2","Monplaisir"},
        {"sSQyQwGUgEE","Stage 1 Level 24","Monplaisir"},
        {"xUvLAWRaBwQ","Aria · Variations Goldberg","Kimiko Ishizaka"},
        {"FLKr9fgGdqY","Prélude en do majeur · BWV 846","Kimiko Ishizaka"},
        {"csr5EyjIKB4","Fugue en mi bémol majeur · BWV 852","Kimiko Ishizaka"}
    };
    static int index(String id){
        for(int i=0;i<VIDEOS.length;i++)if(VIDEOS[i][0].equals(id))return i;
        return -1;
    }
    static Entry clip(int i){
        String[] v=VIDEOS[i];
        return new Entry(VIDEO,v[0],v[1],v[2]+"  ·  YouTube","https://i.ytimg.com/vi/"+v[0]+"/mqdefault.jpg");
    }
    // Une correspondance par titre renvoie exclusivement le clip vérifié de l’interprète.
    static int match(Entry e){
        if(VideoSearch.video(e))return index(e.id);
        if(!SONG.equals(e.type))return -1;
        if(!MusicShelf.belongs(e)){
            int exact=index(e.id);
            if(exact>=0)return exact;
            String artist=e.note.split("  ·  ",2)[0];
            for(int i=0;i<VIDEOS.length;i++){
                if(VIDEOS[i][2].equalsIgnoreCase(artist.trim())&&VIDEOS[i][1].equalsIgnoreCase(e.name.trim()))return i;
            }
            return -1;
        }
        String[] albums={"LoyaltyFreakMusic-ROLLERDISCODANCEDANCE","LoyaltyFreakMusicTOCHILLANDSTAYAWAKE20170923132621469",
            "Komiku-ItsTimeForAdventureVol2","Komiku-ItsTimeForAdventureVol2","Monplaisir-rideoutOST",
            "Monplaisir-HeatOfTheSummer","The_Open_Goldberg_Variations-11823"};
        for(int i=0;i<albums.length;i++){
            String title=i==6?"Aria":VIDEOS[i][1];
            if(e.id.startsWith(MusicShelf.PREFIX+albums[i]+"/")&&title.equals(e.name))return i;
        }
        return -1;
    }
    static List<Entry> clips(String filter){
        List<Entry> result=new ArrayList<>();
        String term=LiveGuide.key(filter);
        for(int i=0;i<VIDEOS.length;i++){
            Entry e=clip(i);
            if(e.match.contains(term))result.add(e);
        }
        return result;
    }
    static String html(int at,String app){
        if(at<0||at>=VIDEOS.length||!VIDEOS[at][0].matches("[a-zA-Z0-9_-]{11}")||!app.matches("[a-zA-Z0-9_.]+"))throw new IllegalArgumentException();
        return "<!doctype html><html lang='fr'><head><meta name='viewport' content='width=device-width,initial-scale=1'>"+
            "<style>html,body,#video,iframe{margin:0;border:0;width:100%;height:100%;background:#000;display:block}</style></head>"+
            "<body><div id='video'></div><script>var p,ready=false,want=true,state='wait';"+
            "function press(op){if(op==='pause')want=false;else if(op==='play')want=true;else want=!(ready&&p.getPlayerState()===1);"+
            "if(ready){if(want)p.playVideo();else p.pauseVideo();}}"+
            "function onYouTubeIframeAPIReady(){p=new YT.Player('video',{width:'100%',height:'100%',videoId:'"+VIDEOS[at][0]+"',"+
            "playerVars:{origin:'https://"+app+"',playsinline:1,controls:1,hl:'fr',rel:0,fs:0},"+
            "events:{onReady:function(e){ready=true;state='ready';if(want)e.target.playVideo()},"+
            "onAutoplayBlocked:function(){state='blocked'},"+
            "onError:function(e){state='error'+e.data},onStateChange:function(e){state='s'+e.data}}})}"+
            "</script><script src='https://www.youtube.com/iframe_api'></script></body></html>";
    }
    WebView web;
    LinearLayout buttons;
    TextView status,toggle;
    int position,attempts,slot;
    int[] order;
    boolean visible;
    final Runnable tick=new Runnable(){
        public void run(){
            WebView current=web;if(current==null||!visible)return;
            current.evaluateJavascript("typeof state==='string'?state:'wait'",value->{
                if(web!=current||!visible)return;
                String code=value==null?"":value.replace("\"","");
                toggle.setText("s1".equals(code)?"Pause":"Lecture");
                if(code.startsWith("error")){
                    status.setText("Vidéo indisponible dans le lecteur YouTube ("+code.substring(5)+"). Essaie Suivant.");
                    return;
                }
                if("s1".equals(code))status.setText(VIDEOS[position][2]+"   /   "+VIDEOS[position][1]);
                else if("s0".equals(code)){
                    if(order!=null&&slot+1<order.length){move(1);return;}
                    status.setText("Vidéo terminée");
                }
                else if("s2".equals(code))status.setText("En pause");
                else if("s3".equals(code))status.setText("Mise en mémoire…");
                else if("blocked".equals(code)||++attempts>14)status.setText("Appuie sur Lecture ou utilise le lecteur YouTube.");
                current.postDelayed(this,850);
            });
        }
    };
    TextView button(String title,Runnable run){
        TextView t=label(title,14,PAPER,true);t.setGravity(Gravity.CENTER);t.setFocusable(true);
        StateListDrawable d=new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_focused},shape(0xff204554,accent));
        d.addState(new int[]{},shape(0xff162236,0));t.setBackground(d);
        t.setOnClickListener(v->run.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);
        lp.setMargins(dp(3),0,dp(3),0);buttons.addView(t,lp);return t;
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        position=index(getIntent().getStringExtra("clip"));
        if(position<0){finish();return;}
        int[] requested=getIntent().getIntArrayExtra("order");
        int selected=getIntent().getIntExtra("slot",0);
        if(requested!=null&&requested.length<=MusicLists.MAX&&selected>=0&&selected<requested.length&&requested[selected]==position){
            boolean valid=true;
            for(int item:requested)if(item<0||item>=VIDEOS.length)valid=false;
            if(valid){order=requested;slot=selected;}
        }
        AudioPlayback.stopAudio(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        render(0);
    }
    WebView createPlayer(){return new WebView(this);}
    @Override void render(int focus){
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);root.setFitsSystemWindows(true);root.setBackgroundColor(INK);
        setContentView(root);
        status=label("Ouverture du lecteur YouTube…",14,PAPER,true);
        status.setSingleLine();status.setPadding(dp(13),0,dp(13),0);root.addView(status,-1,dp(34));
        buttons=new LinearLayout(this);
        button("Retour",this::finish);button("Préc.",()->move(-1));
        toggle=button("Lecture",()->command("toggle"));button("Suivant",()->move(1));
        try{
            web=createPlayer();web.setBackgroundColor(Color.BLACK);
            WebSettings s=web.getSettings();
            s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
            s.setAllowContentAccess(false);s.setAllowFileAccess(false);
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            s.setMediaPlaybackRequiresUserGesture(false);
            web.setWebChromeClient(new WebChromeClient());
            web.setWebViewClient(new WebViewClient(){
                @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){
                    if(!r.isForMainFrame())return false;
                    Uri url=r.getUrl();
                    if(r.hasGesture()&&"https".equals(url.getScheme())){
                        try{startActivity(new Intent(Intent.ACTION_VIEW,url));}catch(RuntimeException ignored){}
                    }
                    return true;
                }
                @Override public void onReceivedError(WebView w,WebResourceRequest req,WebResourceError e){
                    if(req.isForMainFrame())status.setText("YouTube inaccessible. Vérifie la connexion.");
                }
            });
            root.addView(web,new LinearLayout.LayoutParams(-1,0,1));
            load();
        }catch(RuntimeException ex){status.setText("Lecteur WebView indisponible sur cet appareil.");}
        buttons.setPadding(dp(7),dp(4),dp(7),dp(6));root.addView(buttons,-1,dp(52));
        toggle.requestFocus();
    }
    void load(){
        if(web==null)return;
        web.removeCallbacks(tick);attempts=0;
        status.setText("YouTube  ·  "+VIDEOS[position][1]);
        web.loadDataWithBaseURL("https://"+getPackageName()+"/",html(position,getPackageName()),"text/html","UTF-8",null);
        if(visible)web.postDelayed(tick,800);
    }
    void command(String op){
        if(web!=null)web.evaluateJavascript("if(typeof press==='function')press('"+op+"')",null);
    }
    void move(int delta){
        if(order==null)position=Math.floorMod(position+delta,VIDEOS.length);
        else{slot=Math.floorMod(slot+delta,order.length);position=order[slot];}
        load();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        int key=e.getKeyCode();
        if(key==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE||key==KeyEvent.KEYCODE_MEDIA_PLAY||key==KeyEvent.KEYCODE_MEDIA_PAUSE||
            key==KeyEvent.KEYCODE_MEDIA_STOP||key==KeyEvent.KEYCODE_MEDIA_NEXT||key==KeyEvent.KEYCODE_MEDIA_PREVIOUS){
            if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0){
                if(key==KeyEvent.KEYCODE_MEDIA_NEXT)move(1);
                else if(key==KeyEvent.KEYCODE_MEDIA_PREVIOUS)move(-1);
                else if(key==KeyEvent.KEYCODE_MEDIA_STOP)finish();
                else command(key==KeyEvent.KEYCODE_MEDIA_PLAY?"play":key==KeyEvent.KEYCODE_MEDIA_PAUSE?"pause":"toggle");
            }
            return true;
        }
        return super.dispatchKeyEvent(e);
    }
    @Override protected void onResume(){
        super.onResume();visible=true;
        if(web!=null){web.onResume();web.removeCallbacks(tick);web.postDelayed(tick,850);}
    }
    @Override protected void onPause(){
        visible=false;
        if(web!=null){web.removeCallbacks(tick);command("pause");web.onPause();}
        super.onPause();
    }
    @Override protected void onDestroy(){
        if(web!=null){
            web.removeCallbacks(tick);web.stopLoading();
            if(web.getParent() instanceof ViewGroup)((ViewGroup)web.getParent()).removeView(web);
            web.destroy();web=null;
        }
        super.onDestroy();
    }
}
