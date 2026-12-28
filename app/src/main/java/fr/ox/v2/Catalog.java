package fr.ox.v2;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.nio.charset.*;
import javax.net.ssl.HttpsURLConnection;
import java.net.URL;

/** WebView réservé à l'interface locale. Les sites de lecture ne reçoivent aucun pont Java. */
public final class Catalog extends Activity {
    static final String BASE="https://ox.invalid/";
    WebView page;
    FrameLayout root;
    boolean ready;
    android.widget.ProgressBar loading;
    String section;
    InlinePlayer player;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        section=getIntent().getStringExtra("tab");
        if("tv".equals(section)&&!getIntent().getBooleanExtra("legacy",false)){
            startActivity(new Intent(this,LiveTV.class));finish();return;
        }
        if(section==null||!section.matches("home|tv|films|series|anime|search|saved|recent"))section="home";
        root=new FrameLayout(this);root.setBackgroundColor(OxPage.INK);root.setFitsSystemWindows(true);
        setContentView(root);
        try{
            page=new WebView(this);
            page.setBackgroundColor(OxPage.INK);
            WebSettings cfg=page.getSettings();
            cfg.setAllowFileAccess(false);cfg.setAllowContentAccess(false);cfg.setJavaScriptEnabled(true);
            cfg.setDomStorageEnabled(true);cfg.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            page.setWebViewClient(new WebViewClient(){
                @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return true;}
                @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
                    String url=r.getUrl().toString();
                    if(r.isForMainFrame()&&!url.equals(BASE+"index.html"))return reject();
                    if(!r.isForMainFrame()&&url.matches("https://image[.]tmdb[.]org/t/p/(?:w342|w1280)/[-a-zA-Z0-9_]{1,90}[.](?:jpg|png|webp)"))return null;
                    if(!r.isForMainFrame()&&"GET".equals(r.getMethod())&&url.matches("https://media[.]kitsu[.]app/anime/(?:poster_images/[0-9]+|[0-9]+/poster_image)/?[-a-zA-Z0-9_./]{1,140}[.](?:jpg|jpeg|png|webp)")&&!url.contains(".."))return null;
                    if(!r.isForMainFrame()&&"GET".equals(r.getMethod())&&url.matches("https://api-cdn[.]arte[.]tv/img/v2/image/[a-zA-Z0-9_-]{8,70}/(?:340x192|940x530)"))return null;
                    if(!url.startsWith(BASE)||!"GET".equals(r.getMethod()))return reject();
                    String f=url.substring(BASE.length());
                    try{
                        if(f.matches("index[.]html|franime[.]js|maxstream[.]js|direct[.]js|coflix[.]js|vod[.]js|providers[.]js|remote[.]js|availability[.]js|ui[.]js|style[.]css|snapshot[.]json")){
                            String mime=f.endsWith(".js")?"application/javascript":f.endsWith(".css")?"text/css":f.endsWith(".json")?"application/json":"text/html";
                            return new WebResourceResponse(mime,"UTF-8",getAssets().open(f));
                        }
                        if(f.startsWith("indices/"))return CatalogIndex.read(getApplicationContext(),f.substring(8));
                        if(f.startsWith("public/"))return metadata(f.substring(7));
                        if(f.startsWith("franime/"))return AnimeFeed.read(getCacheDir(),f.substring(8));
                        if(f.startsWith("native/arte/"))return ArteDirectory.read(Uri.decode(f.substring("native/arte/".length())));
                        if(f.startsWith("native/vod/"))return VodDirectory.read(f.substring("native/vod/".length()));
                        if(f.startsWith("native/coflix/"))return CoflixDirectory.read(Uri.decode(f.substring(14)));
                        if(f.startsWith("native/"))return DirectNetwork.read(f.substring(7));
                    }catch(Exception ignored){}
                    return reject();
                }
                @Override public boolean onRenderProcessGone(WebView view,RenderProcessGoneDetail detail){
                    root.removeView(view);page=null;view.destroy();failure();return true;
                }
            });
            page.addJavascriptInterface(new Controls(),"Ox");
            root.addView(page,new FrameLayout.LayoutParams(-1,-1));
            loading=new android.widget.ProgressBar(this);
            root.addView(loading,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
            page.requestFocus();page.loadUrl(BASE+"index.html");
            root.postDelayed(()->{if(!ready&&!isFinishing()&&!isDestroyed())failure();},30000);
        }catch(RuntimeException | LinkageError unavailable){failure();}
    }
    void failure(){
        if(isFinishing()||isDestroyed())return;
        Toast.makeText(this,"Catalogue indisponible. Vérifie le composant Android WebView.",Toast.LENGTH_LONG).show();
        finish();
    }
    static WebResourceResponse reject(){
        return new WebResourceResponse("text/plain","UTF-8",503,"Unavailable",Collections.singletonMap("Cache-Control","no-store"),new ByteArrayInputStream(new byte[0]));
    }
    static WebResourceResponse metadata(String route)throws IOException{
        boolean tv=route.startsWith("tv/");
        if(!tv&&!route.startsWith("vod/"))return reject();
        String path=route.substring(route.indexOf('/'));
        if(route.length()>680||path.contains("..")||path.contains("\\")||path.contains("#"))return reject();
        if(tv){
            if(!path.matches("/tv/mobile-live-stream/[?]id=[a-z_]{1,30}"))return reject();
        }else if(!route.startsWith("vod/")||!path.matches("/|/(?:movies|tv-show|animes)[?](?:(?:q|genre)=[^&]{1,630}&)?page=[0-9]{1,4}|/(?:movies|tv-show|animes/movie|animes/tv)/[a-zA-Z0-9_%.-]{1,200}/[0-9]{1,9}|/api/public/v1/(?:anime|tv|movies)/[0-9]{1,9}"))return reject();
        URL url=new URL((tv?"https://www.elahmad.ru":"https://frembed.blog")+path);
        HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
        c.setConnectTimeout(6000);c.setReadTimeout(9500);c.setUseCaches(false);
        c.setInstanceFollowRedirects(false);c.setRequestProperty("User-Agent","OxStreamAndroid/2.1");
        c.setRequestProperty("Accept-Encoding","identity");
        c.setRequestProperty("Accept",path.startsWith("/api/")?"application/json":"text/html");
        try{
            if(c.getResponseCode()!=200)return reject();
            try(InputStream in=c.getInputStream(); ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[16384];
                for(int n;(n=in.read(buf))!=-1;){
                    if(out.size()+n>4000000)return reject();out.write(buf,0,n);
                }
                byte[] data=out.toByteArray();
                if(tv&&String.valueOf(c.getContentType()).contains("1256"))
                    data=new String(data,Charset.forName("windows-1256")).getBytes(StandardCharsets.UTF_8);
                return new WebResourceResponse("text/plain","UTF-8",200,"OK",Collections.singletonMap("Cache-Control","no-store"),new ByteArrayInputStream(data));
            }
        }finally{c.disconnect();}
    }
    final class Controls {
        @JavascriptInterface public void trailer(String id){
            if(id==null||!id.matches("[A-Za-z0-9_-]{11}"))return;
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                Intent intent=new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.youtube.com/watch?v="+id));
                try{startActivity(intent);}
                catch(ActivityNotFoundException|SecurityException ex){
                    Toast.makeText(Catalog.this,"Aucune application pour ouvrir la bande-annonce",Toast.LENGTH_SHORT).show();
                }
            });
        }
        @JavascriptInterface public void watch(String url,int id,int seconds){
            watchQuality(url,id,seconds,0,0);
        }
        @JavascriptInterface public void watchQuality(String url,int id,int seconds,int width,int height){
            switchQuality(0,url,id,seconds,width,height);
        }
        @JavascriptInterface public void switchQuality(int previous,String url,int id,int seconds,int width,int height){
            if(id<=0||(!DirectNetwork.playable(url)&&ArteDirectory.lookup(url)==null)||width<0||height<0||width>65535||height>65535)return;
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing()||page==null)return;
                boolean keep=previous>0&&player!=null&&player.id==previous&&player.alive();
                if(previous>0&&!keep){notifyMovie(id,"error",0,0,false);return;}
                long at=keep?player.engine.getCurrentPosition():Math.min(86400,Math.max(0,seconds))*1000L;
                boolean running=!keep||player.engine.getPlayWhenReady();
                // Un changement de piste conserve toujours la position précise et la pause.
                if(!keep&&at>0&&getSharedPreferences("ox_v2_window",MODE_PRIVATE).getBoolean(PlaybackLists.FAST_RESUME,PlaybackLists.DEFAULT_FAST)){
                    long adjusted=PlaybackLists.start(url,at,System.nanoTime());
                    if(adjusted<at){
                        long secondsBack=(at-adjusted+999)/1000;
                        Toast.makeText(Catalog.this,"Reprise rapide · "+secondsBack+" s plus tôt",Toast.LENGTH_SHORT).show();
                        at=adjusted;
                    }
                }
                closeMovie();
                try{
                    player=new InlinePlayer(Catalog.this,id,Math.min(86400,Math.max(0,seconds)));
                    root.addView(player,new FrameLayout.LayoutParams(1,1));
                    player.load(url,width,height,Math.max(0,at),running);
                }catch(Exception|LinkageError e){
                    closeMovie();notifyMovie(id,"error",0,0,false);
                }
            });
        }
        @JavascriptInterface public void position(int id,float x,float y,float width,float height){
            runOnUiThread(()->{if(player!=null&&player.id==id)player.position(x,y,width,height);});
        }
        @JavascriptInterface public void command(int id,String action){
            runOnUiThread(()->{
                if(player==null||player.id!=id||action==null)return;
                if("close".equals(action))closeMovie();else player.command(action);
            });
        }
        @JavascriptInterface public String section(){return section;}
        @JavascriptInterface public void loaded(){runOnUiThread(()->{ready=true;if(loading!=null)loading.setVisibility(View.GONE);});}
        @JavascriptInterface public void exit(){runOnUiThread(()->finish());}
        @JavascriptInterface public void live(boolean sport){runOnUiThread(()->{
            if(!isFinishing()&&!isDestroyed())startActivity(new Intent(Catalog.this,LiveTV.class).putExtra("sport",sport));
        });}
        @JavascriptInterface public void youtube(){runOnUiThread(()->{
            if(!isFinishing()&&!isDestroyed()&&player==null)TvPortal.launch(Catalog.this);
        });}
        @JavascriptInterface public void audio(){runOnUiThread(()->{
            if(!isFinishing()&&!isDestroyed()&&player==null)startActivity(new Intent(Catalog.this,AudioDesk.class));
        });}
        @JavascriptInterface public void musicOpen(){
            runOnUiThread(()->{
                if(!isFinishing()&&!isDestroyed()&&player==null)startActivity(new Intent(Catalog.this,AudioDesk.class));
            });
        }
        @JavascriptInterface public String musicState(){
            try{return AudioDesk.stateJson();}catch(RuntimeException e){return "{}";}
        }
        @JavascriptInterface public void musicControl(String action){
            if(action==null||!action.matches("[a-z]{3,8}"))return;
            runOnUiThread(()->{
                try{AudioDesk.control(action);}catch(RuntimeException ignored){}
            });
        }
        @JavascriptInterface public void library(){runOnUiThread(()->{
            if(!isFinishing()&&!isDestroyed())startActivity(new Intent(Catalog.this,Library.class));
        });}
        @JavascriptInterface public void play(String url,String label){
            if(!WebPlayer.allowed(url)||!url.startsWith("https://www.elahmad.ru/"))return;
            runOnUiThread(()->{
                if(!isFinishing()&&!isDestroyed())startActivity(new Intent(Catalog.this,WebPlayer.class)
                    .putExtra("url",url).putExtra("title",label));
            });
        }
    }
    void notifyMovie(int id,String state,int pos,int total,boolean paused){
        int width=0,height=0;
        if(player!=null&&player.id==id&&!player.released&&("video".equals(state)||"ended".equals(state))){
            androidx.media3.common.Format video=player.engine.getVideoFormat();
            if(video!=null){width=video.width;height=video.height;}
        }
        if(page!=null&&!isFinishing()&&!isDestroyed()&&state.matches("[a-z]+"))
            page.evaluateJavascript("window.movieEvent&&movieEvent("+id+",'"+state+"',"+pos+","+total+","+paused+","+width+","+height+")",null);
    }
    void closeMovie(){if(player!=null){InlinePlayer old=player;player=null;old.release();root.removeView(old);}}
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        if(player!=null&&player.handle(event))return true;
        return super.dispatchKeyEvent(event);
    }
    @Override protected void onPause(){
        if(player!=null)player.suspendPlayback();
        super.onPause();
    }
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused)Updates.deliver(this);}
    @Override protected void onResume(){
        super.onResume();if(player!=null)player.resumeView();
        boolean check=getIntent().getBooleanExtra("check_updates",false);
        getIntent().removeExtra("check_updates");
        Updates.resume(this,check);
    }
    @Override public void onBackPressed(){
        if(player!=null&&player.back())return;
        if(!ready||page==null)finish();else page.evaluateJavascript("goBack()",null);
    }
    @Override protected void onDestroy(){
        closeMovie();
        PlaybackLists.clear();
        if(page!=null){root.removeView(page);page.removeJavascriptInterface("Ox");page.destroy();page=null;}
        super.onDestroy();
    }
}
