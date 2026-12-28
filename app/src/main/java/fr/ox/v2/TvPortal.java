package fr.ox.v2;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.util.Collections;

/** Interface TV en mode invité. Les vidéos compatibles utilisent MusicVideo. */
public final class TvPortal extends Activity {
    WebView web;
    FrameLayout root;
    TextView loading;
    AlertDialog dialog;
    final java.util.concurrent.ExecutorService lists=java.util.concurrent.Executors.newSingleThreadExecutor();
    boolean resumed,failed,ready;
    long backTime=-10000;
    String lastWatch="";
    final Handler timer=new Handler(Looper.getMainLooper());
    final Runnable timeout=()->{if(!ready&&!failed)problem("La page YouTube pour TV ne répond pas.");};
    static void launch(Activity host){host.startActivity(new Intent(host,TvPortal.class));}
    int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
    void fullscreen(){
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
    }
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);if(focus)fullscreen();
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        AudioPlayback.stopAudio(this);
        fullscreen();
        root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);
        loading=new TextView(this);loading.setGravity(Gravity.CENTER);loading.setTextColor(0xffeff8ff);
        loading.setPadding(dp(24),dp(12),dp(24),dp(12));loading.setTextSize(17);
        root.addView(loading,-1,-1);setContentView(root);touchMenu();
        startPage();
    }
    void startPage(){
        dispose();
        failed=false;ready=false;lastWatch="";
        loading.setVisibility(View.VISIBLE);
        loading.setText("YouTube\n\nAutres options → Regarder en tant qu’invité\n\nMenu pour la recherche, les playlists et les vidéos compatibles");
        try{
            web=new WebView(this);
            web.setBackgroundColor(Color.BLACK);web.setFocusable(true);web.setFocusableInTouchMode(true);
            WebSettings prefs=web.getSettings();
            prefs.setJavaScriptEnabled(true);prefs.setDomStorageEnabled(true);
            prefs.setAllowFileAccess(false);prefs.setAllowContentAccess(false);
            prefs.setGeolocationEnabled(false);prefs.setSupportMultipleWindows(false);
            prefs.setJavaScriptCanOpenWindowsAutomatically(false);
            prefs.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            prefs.setMediaPlaybackRequiresUserGesture(true);
            prefs.setUseWideViewPort(true);prefs.setLoadWithOverviewMode(true);
            prefs.setSaveFormData(false);
            CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
            web.setWebViewClient(new Client());
            web.setWebChromeClient(new WebChromeClient(){
                @Override public void onPermissionRequest(PermissionRequest r){r.deny();}
                @Override public boolean onCreateWindow(WebView w,boolean d,boolean gesture,Message m){return false;}
                @Override public boolean onShowFileChooser(WebView w,ValueCallback<Uri[]> cb,FileChooserParams p){cb.onReceiveValue(null);return true;}
            });
            web.setDownloadListener((url,ua,content,mime,size)->notice("Téléchargements indisponibles."));
            root.addView(web,0,new FrameLayout.LayoutParams(-1,-1));
            web.requestFocus();
            timer.postDelayed(timeout,25000);
            web.loadUrl(TvNavigation.HOME);
        }catch(RuntimeException e){problem("WebView indisponible sur cet appareil.");}
    }
    static WebResourceResponse denied(){
        return new WebResourceResponse("text/plain","utf-8",403,"Unavailable",Collections.singletonMap("Cache-Control","no-store"),new ByteArrayInputStream(new byte[0]));
    }
    final class Client extends WebViewClient {
        @Override public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest r){
            if(TvNavigation.allows(r.getUrl(),r.getMethod(),r.isForMainFrame()))return null;
            return denied();
        }
        @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){
            if(!r.isForMainFrame())return true;
            Uri u=r.getUrl();
            if(!TvNavigation.page(u)){
                notice("Reste dans Ox avec le mode invité.");return true;
            }
            if(TvNavigation.watch(u)){openSelection(u,false);return true;}
            return false;
        }
        @Override public void doUpdateVisitedHistory(WebView w,String url,boolean reload){
            if(w!=web||url==null)return;
            Uri u=Uri.parse(url);
            if(TvNavigation.watch(u))openSelection(u,true);
            else lastWatch="";
        }
        @Override public void onPageFinished(WebView w,String url){
            if(w!=web||failed||url==null||!TvNavigation.page(Uri.parse(url)))return;
            ready=true;timer.removeCallbacks(timeout);loading.setVisibility(View.GONE);
            w.requestFocus();installFilter(w);
        }
        @Override public void onReceivedError(WebView w,WebResourceRequest r,WebResourceError e){
            if(w==web&&r.isForMainFrame())problem("Connexion à YouTube impossible.");
        }
        @Override public void onReceivedHttpError(WebView w,WebResourceRequest r,WebResourceResponse e){
            if(w==web&&r.isForMainFrame())problem("YouTube est indisponible (HTTP "+e.getStatusCode()+").");
        }
        @Override public boolean onRenderProcessGone(WebView w,RenderProcessGoneDetail detail){
            if(web==w){dispose();problem("Le moteur WebView s’est arrêté.");}
            return true;
        }
    }
    void installFilter(WebView w){
        try(BufferedReader r=new BufferedReader(new InputStreamReader(getAssets().open("tv-browse.js"),"UTF-8"))){
            StringBuilder js=new StringBuilder();String line;
            while((line=r.readLine())!=null)js.append(line).append('\n');
            w.evaluateJavascript(js.toString(),null);
        }catch(IOException ignored){}
    }
    void openSelection(Uri url,boolean changed){
        if(!resumed||web==null)return;
        if(changed){
            if(url.toString().equals(lastWatch))return;
            lastWatch=url.toString();
            if(web.canGoBack())web.goBack();else web.loadUrl(TvNavigation.HOME);
        }
        playVerified(TvNavigation.clip(url));
    }
    void notice(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    void problem(String msg){
        if(isFinishing()||isDestroyed()||failed)return;
        timer.removeCallbacks(timeout);failed=true;ready=false;
        loading.setText(msg+"\n\nOK pour réessayer   ·   Retour pour quitter");
        loading.setVisibility(View.VISIBLE);if(web!=null)web.setVisibility(View.INVISIBLE);
    }
    void playVerified(int index){
        if(index<0||index>=MusicVideo.VIDEOS.length){
            Toast.makeText(this,"Ox limite la lecture à sa sélection. Voir Menu › Vidéos compatibles.",Toast.LENGTH_LONG).show();
            return;
        }
        startActivity(new Intent(this,MusicVideo.class).putExtra("clip",MusicVideo.VIDEOS[index][0]));
    }
    void touchMenu(){
        android.content.res.Configuration c=getResources().getConfiguration();
        if(c.touchscreen!=android.content.res.Configuration.TOUCHSCREEN_FINGER||
           (c.uiMode&android.content.res.Configuration.UI_MODE_TYPE_MASK)==android.content.res.Configuration.UI_MODE_TYPE_TELEVISION)return;
        TextView button=new TextView(this);
        button.setText("Menu");button.setTextSize(13);button.setTextColor(Color.WHITE);
        button.setGravity(Gravity.CENTER);button.setContentDescription("Menu YouTube dans Ox");
        button.setFocusable(false);button.setOnClickListener(v->menu());
        android.graphics.drawable.GradientDrawable shape=new android.graphics.drawable.GradientDrawable();
        shape.setColor(0xe5202833);shape.setCornerRadius(dp(20));shape.setStroke(dp(1),0x66ffffff);
        button.setBackground(shape);
        FrameLayout.LayoutParams params=new FrameLayout.LayoutParams(dp(64),dp(40),Gravity.END|Gravity.BOTTOM);
        params.setMargins(dp(8),dp(8),dp(8),dp(8));root.addView(button,params);
    }
    void menu(){
        if(dialog!=null&&dialog.isShowing())return;
        String[] actions={"Rechercher","Vidéos compatibles","Ouvrir une playlist publique","Accueil YouTube","Actualiser","Revenir à Ox"};
        dialog=new AlertDialog.Builder(this).setTitle("YouTube  ·  Mode invité")
            .setItems(actions,(d,i)->{
                if(i==1){compatible();return;}
                if(i==2){askPlaylist("");return;}
                if(i==5){finish();return;}
                if(i==4){startPage();return;}
                if(web==null||failed){startPage();if(web==null||failed)return;}
                web.loadUrl(i==0?TvNavigation.SEARCH:TvNavigation.HOME+"#/");
                web.requestFocus();
            }).setNegativeButton("Fermer",null).show();
    }
    void compatible(){
        String[] labels=new String[MusicVideo.VIDEOS.length];
        for(int i=0;i<labels.length;i++){
            String[] v=MusicVideo.VIDEOS[i];
            labels[i]=v[1]+"  ·  "+v[2];
        }
        dialog=new AlertDialog.Builder(this).setTitle("Vidéos compatibles dans Ox")
            .setItems(labels,(d,i)->playVerified(i)).setNegativeButton("Fermer",null).show();
    }
    void askPlaylist(String previous){
        EditText field=new EditText(this);
        field.setSingleLine(true);
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
        field.setHint("https://www.youtube.com/playlist?list=…");
        field.setText(previous);field.setSelection(previous.length());
        FrameLayout box=new FrameLayout(this);
        box.setPadding(dp(18),0,dp(18),0);box.addView(field,-1,-2);
        AlertDialog form=new AlertDialog.Builder(this).setTitle("Playlist publique YouTube")
            .setMessage("Colle le lien pour parcourir les titres et repérer les vidéos compatibles avec Ox.")
            .setView(box).setPositiveButton("Afficher",null).setNegativeButton("Annuler",null).create();
        dialog=form;form.show();
        form.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String value=field.getText().toString().trim();
            MusicLists.Link link=MusicLists.Link.parse(value);
            if(link.list.isEmpty()){field.setError("Le lien YouTube doit contenir list=…");field.requestFocus();return;}
            form.dismiss();loadPlaylist(link,value);
        });
    }
    void loadPlaylist(MusicLists.Link link,String value){
        AlertDialog progress=new AlertDialog.Builder(this).setMessage("Chargement de la playlist…")
            .setNegativeButton("Annuler",null).show();
        dialog=progress;
        java.util.concurrent.Future<?> request=lists.submit(()->{
            MusicLists result;
            try{result=MusicLists.fetch(link);}catch(Exception unavailable){result=null;}
            final MusicLists list=result;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed()||dialog!=progress||!progress.isShowing())return;
                progress.dismiss();
                if(list!=null&&!list.tracks.isEmpty()){showPlaylist(list);return;}
                dialog=new AlertDialog.Builder(this).setTitle("Playlist indisponible")
                    .setMessage("Vérifie la connexion et le lien de la playlist publique.")
                    .setPositiveButton("Réessayer",(d,i)->askPlaylist(value))
                    .setNegativeButton("Fermer",null).show();
            });
        });
        progress.setOnDismissListener(d->request.cancel(true));
    }
    void showPlaylist(MusicLists list){
        String[] labels=new String[list.tracks.size()];
        int start=0,available=0;
        for(int i=0;i<labels.length;i++){
            AudioCatalog.Entry entry=list.tracks.get(i);
            boolean ok=MusicVideo.index(entry.id)>=0;
            if(ok)available++;
            if(entry.id.equals(list.start))start=i;
            labels[i]=(i+1)+".  "+(ok?"▶  ":"")+entry.name;
        }
        String count=(list.partial?"Extrait  ·  ":"")+"Lecture dans Ox  "+available+" / "+labels.length;
        AlertDialog view=new AlertDialog.Builder(this).setTitle(list.title+"\n"+count)
            .setSingleChoiceItems(labels,start,(d,i)->playVerified(MusicVideo.index(list.tracks.get(i).id)))
            .setNegativeButton("Fermer",null).create();
        dialog=view;view.show();
        view.getListView().setSelection(start);
    }
    boolean send(KeyEvent event,int code){
        if(web==null)return false;
        return web.dispatchKeyEvent(new KeyEvent(event.getDownTime(),event.getEventTime(),event.getAction(),code,
            event.getRepeatCount(),event.getMetaState(),event.getDeviceId(),0,event.getFlags(),event.getSource()));
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        int key=e.getKeyCode();
        boolean down=e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0;
        if(key==KeyEvent.KEYCODE_BACK){if(down)onBackPressed();return true;}
        if(key==KeyEvent.KEYCODE_MENU){if(down)menu();return true;}
        if(key==KeyEvent.KEYCODE_SEARCH){if(down&&web!=null&&!failed)web.loadUrl(TvNavigation.SEARCH);return true;}
        if(key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_ENTER||key==KeyEvent.KEYCODE_BUTTON_A){
            if(failed){if(down)startPage();return true;}
            if(ready)send(e,KeyEvent.KEYCODE_ENTER);return true;
        }
        if(key==KeyEvent.KEYCODE_DPAD_DOWN||key==KeyEvent.KEYCODE_DPAD_UP||key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT){
            if(ready)send(e,key);return true;
        }
        return super.dispatchKeyEvent(e);
    }
    @Override public void onBackPressed(){
        long ts=SystemClock.elapsedRealtime();
        if(web==null||!ready||ts-backTime<1500){finish();return;}
        backTime=ts;
        web.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_ESCAPE));
        web.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_ESCAPE));
        notice("Retour une deuxième fois pour quitter YouTube");
    }
    @Override protected void onResume(){
        super.onResume();resumed=true;
        if(web!=null){web.onResume();web.requestFocus();}
    }
    @Override protected void onPause(){
        resumed=false;if(web!=null)web.onPause();super.onPause();
    }
    void dispose(){
        timer.removeCallbacks(timeout);
        WebView old=web;web=null;
        if(old!=null){root.removeView(old);old.stopLoading();old.destroy();}
    }
    @Override protected void onDestroy(){
        if(dialog!=null)dialog.dismiss();lists.shutdownNow();dispose();super.onDestroy();
    }
}
