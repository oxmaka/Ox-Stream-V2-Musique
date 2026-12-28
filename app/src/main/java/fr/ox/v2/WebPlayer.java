package fr.ox.v2;

import android.app.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import android.content.res.Configuration;

/** Télévision en fenêtre séparée, sans accès à l'interface Android du catalogue. */
public final class WebPlayer extends Activity {
    static boolean allowed(String u){
        if(u==null||u.length()>250||!u.startsWith("https://"))return false;
        if(BowdGuide.allowed(u))return true;
        String s=u.substring(8);
        return s.matches("www[.]elahmad[.]ru/tv/(?:(?:mobiletv|live)/)?[a-zA-Z0-9_-]{1,68}[.]php(?:[?]id=[a-zA-Z0-9_-]{1,70})?");
    }
    WebView video;
    FrameLayout root;
    String url;
    View full;
    WebChromeClient.CustomViewCallback callback;
    TextView message;
    boolean failed,bowd,returnToGuide;
    RemotePointer pointer;
    boolean pointerEnabled=true, remoteUsed, ready;
    private final Runnable hideHint=()->{if(!failed&&ready)message.setVisibility(View.GONE);};
    private boolean remoteDevice(){
        return remoteUsed || (getResources().getConfiguration().uiMode & Configuration.UI_MODE_TYPE_MASK)
            ==Configuration.UI_MODE_TYPE_TELEVISION || getPackageManager().hasSystemFeature("android.software.leanback")
            || getPackageManager().hasSystemFeature("amazon.hardware.fire_tv");
    }
    void hint(){
        message.removeCallbacks(hideHint);
        if(!pointerEnabled||!remoteDevice()){message.setVisibility(View.GONE);return;}
        message.setText(bowd?"Flèches et OK   •   ⏪ / ⏩ pour défiler   •   Menu pour le guide et la lecture dans Ox":"Flèches pour viser   •   OK pour cliquer   •   Lecture/Pause pour cliquer au centre");
        message.setVisibility(View.VISIBLE);message.postDelayed(hideHint,5200);
    }
    void playerReady(){
        if(failed||ready||isFinishing()||isDestroyed())return;
        ready=true;
        hint();
        if(pointerEnabled&&remoteDevice()&&!remoteUsed)pointer.reset(true);
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        AudioPlayback.stopAudio(this);
        url=getIntent().getStringExtra("url");
        if(!allowed(url)){finish();return;}
        bowd=BowdGuide.allowed(url);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(5894);
        root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);setContentView(root);
        try{
            video=new WebView(this);
            video.setBackgroundColor(Color.BLACK);
            WebSettings cfg=video.getSettings();
            cfg.setAllowFileAccess(false);cfg.setAllowContentAccess(false);cfg.setJavaScriptEnabled(true);
            cfg.setDomStorageEnabled(true);cfg.setJavaScriptCanOpenWindowsAutomatically(false);
            if(bowd){
                cfg.setUseWideViewPort(true);cfg.setLoadWithOverviewMode(true);
                if(Build.VERSION.SDK_INT>=26)video.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
            }
            cfg.setSupportMultipleWindows(true);cfg.setMediaPlaybackRequiresUserGesture(false);
            cfg.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            CookieManager.getInstance().setAcceptThirdPartyCookies(video,false);
            video.setWebViewClient(new WebViewClient(){
                @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest req){
                    Uri dest=req.getUrl();
                    return !"https".equals(dest.getScheme())||dest.getUserInfo()!=null||
                        req.isForMainFrame()&&!Uri.parse(url).getHost().equals(dest.getHost());
                }
                @Override public void onReceivedError(WebView w,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame())unavailable();}
                @Override public void onReceivedHttpError(WebView w,WebResourceRequest r,WebResourceResponse e){if(r.isForMainFrame())unavailable();}
                @Override public void doUpdateVisitedHistory(WebView w,String current,boolean reload){
                    if(!bowd||current==null)return;
                    Uri loc=Uri.parse(current);
                    if(!"https".equals(loc.getScheme())||!"bowdtv.com".equals(loc.getHost()))return;
                    String path=loc.getPath();
                    if("/login".equals(path)||"/select".equals(path))returnToGuide=true;
                    if("/live".equals(path))returnToGuide=false;
                    if(returnToGuide&&"/home".equals(path)){
                        returnToGuide=false;
                        w.post(()->{if(video==w&&!isFinishing()&&current.equals(w.getUrl()))w.loadUrl(url);});
                    }
                }
                @Override public void onPageFinished(WebView w,String path){playerReady();}
                @Override public boolean onRenderProcessGone(WebView view,RenderProcessGoneDetail detail){
                    root.removeView(view);video=null;view.destroy();unavailable();return true;
                }
            });
            video.setWebChromeClient(new WebChromeClient(){
                @Override public void onShowCustomView(View view,CustomViewCallback cb){
                    if(full!=null){cb.onCustomViewHidden();return;}
                    full=view;callback=cb;root.addView(view,new FrameLayout.LayoutParams(-1,-1));view.requestFocus();
                    pointer.bringToFront();pointer.reset(false);
                }
                @Override public void onHideCustomView(){hideFull();}
            });
            root.addView(video,new FrameLayout.LayoutParams(-1,-1));
            message=new TextView(this);message.setTextColor(Color.WHITE);message.setBackgroundColor(0xe5090e18);
            message.setPadding(24,16,24,16);message.setTextSize(17);message.setGravity(Gravity.CENTER);
            root.addView(message,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
            pointer=new RemotePointer(this);
            root.addView(pointer,new FrameLayout.LayoutParams(-1,-1));
            video.requestFocus();load();
        }catch(RuntimeException | LinkageError e){
            if(bowd)BowdGuide.browser(this,url);
            else Toast.makeText(this,"Lecteur indisponible sur cet appareil",Toast.LENGTH_LONG).show();
            finish();
        }
    }
    void load(){
        if(video==null){finish();return;}
        pointer.reset(false);message.removeCallbacks(hideHint);message.setOnClickListener(null);
        message.setClickable(false);
        failed=false;ready=false;message.setText("Ouverture de "+getIntent().getStringExtra("title")+"  ·  Menu pour les options");
        message.setVisibility(View.VISIBLE);video.loadUrl(url);
    }
    void unavailable(){
        if(isDestroyed()||isFinishing()||message==null)return;
        failed=true;ready=false;pointer.dismiss();message.removeCallbacks(hideHint);
        message.setText("Lecture indisponible. Retour pour changer de source ou OK pour réessayer.");
        message.setVisibility(View.VISIBLE);message.setOnClickListener(v->load());
    }
    void hideFull(){
        if(full==null)return;
        root.removeView(full);full=null;pointer.reset(false);
        if(video!=null)video.requestFocus();
        WebChromeClient.CustomViewCallback cb=callback;callback=null;
        if(cb!=null)cb.onCustomViewHidden();
    }
    void options(){
        pointer.dismiss();
        String mode=pointerEnabled?"Utiliser les touches du site":"Activer le pointeur";
        if(bowd){
            java.util.List<LiveGuide.Station> options=video==null?java.util.Collections.emptyList():
                BowdGuide.matches(video.getUrl(),video.getTitle(),LiveStore.rows);
            String[] actions={options.isEmpty()?"Toutes les chaînes":options.size()==1?
                "Lire "+options.get(0).title+" · "+LiveGuide.countryName(options.get(0).code)+" dans Ox":
                "Choisir l’édition dans Ox ("+options.size()+")",
                "Retour au guide BowdTV",mode,"Recentrer le pointeur","Ouvrir dans le navigateur","Fermer BowdTV"};
            new AlertDialog.Builder(this).setTitle("BowdTV  ·  Direct").setItems(actions,(d,i)->{
                if(i==0&&!options.isEmpty()){
                    BowdGuide.select(this,options);
                }else if(i==0||i==1){
                    if(i==0)url=BowdGuide.guide("__all");
                    hideFull();load();
                }else if(i==2){pointerEnabled=!pointerEnabled;pointer.reset(pointerEnabled);if(ready)hint();}
                else if(i==3){remoteUsed=true;pointerEnabled=true;pointer.reset(true);if(ready)hint();}
                else if(i==4){BowdGuide.browser(this,url);finish();}
                else finish();
            }).show();
            return;
        }
        new AlertDialog.Builder(this).setTitle("Commandes du lecteur")
            .setItems(new String[]{"Recentrer le pointeur",mode,"Recharger","Changer de source","Fermer le menu"},(d,i)->{
                if(i==0){remoteUsed=true;pointerEnabled=true;pointer.reset(true);if(ready)hint();}
                if(i==1){pointerEnabled=!pointerEnabled;pointer.reset(pointerEnabled);if(ready)hint();}
                if(i==2){hideFull();load();}
                if(i==3)finish();
            }).show();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        int key=event.getKeyCode();
        if(pointer!=null){
            if(key==KeyEvent.KEYCODE_MENU){
                if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getRepeatCount()==0)options();
                return true;
            }
            if(bowd&&video!=null&&full==null&&(key==KeyEvent.KEYCODE_MEDIA_FAST_FORWARD||
                key==KeyEvent.KEYCODE_MEDIA_REWIND||key==KeyEvent.KEYCODE_PAGE_DOWN||key==KeyEvent.KEYCODE_PAGE_UP)){
                if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getRepeatCount()%3==0)
                    pointer.scroll(video,key==KeyEvent.KEYCODE_MEDIA_FAST_FORWARD||key==KeyEvent.KEYCODE_PAGE_DOWN);
                return true;
            }
            if(failed&&RemotePointer.selectKey(key)){
                if(event.getAction()==KeyEvent.ACTION_UP&&!event.isCanceled())load();
                return true;
            }
            if(pointerEnabled&&!failed&&(RemotePointer.direction(key)||RemotePointer.selectKey(key))){
                remoteUsed=true;
                if(ready){message.removeCallbacks(hideHint);message.setVisibility(View.GONE);}
                return pointer.key(event,full!=null?full:video);
            }
        }
        return super.dispatchKeyEvent(event);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        if(pointer!=null&&event.getActionMasked()==MotionEvent.ACTION_DOWN)pointer.dismiss();
        return super.dispatchTouchEvent(event);
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(!focused&&pointer!=null)pointer.dismiss();
    }
    @Override public void onBackPressed(){
        if(full!=null){hideFull();return;}
        if(bowd&&video!=null&&video.getUrl()!=null&&video.getUrl().startsWith("https://bowdtv.com/player/")){
            if(video.canGoBack())video.goBack();else load();
            return;
        }
        finish();
    }
    @Override protected void onPause(){if(pointer!=null)pointer.dismiss();if(video!=null)video.onPause();super.onPause();}
    @Override protected void onResume(){super.onResume();if(video!=null)video.onResume();}
    @Override protected void onDestroy(){
        if(message!=null)message.removeCallbacks(hideHint);
        hideFull();
        if(video!=null){root.removeView(video);video.stopLoading();video.destroy();video=null;}
        super.onDestroy();
    }
}
