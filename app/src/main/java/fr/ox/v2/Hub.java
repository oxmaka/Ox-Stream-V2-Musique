package fr.ox.v2;

import android.app.*;
import android.content.*;
import android.content.pm.ActivityInfo;

import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.InputStream;
import java.lang.ref.WeakReference;

/** Réglages d'affichage par fenêtre. Aucun service ni droit de superposition. */
public final class Hub extends OxPage {
    boolean settings;
    static final String[] KEYS={"light","rotate","tint","clock","sleep","bars","awake","private","text","accent"};
    static final String[] TITLES={"Luminosité","Orientation","Filtre du soir","Horloge","Arrêt de la session",
            "Plein écran","Garder l’écran allumé","Bloquer les captures","Texte de l’accueil","Couleur de l’accueil"};
    static final String[][] VALUES={
            {"Système","10 %","25 %","40 %","60 %","80 %","100 %"},
            {"Application","Paysage","Portrait","Capteur"},
            {"Désactivé","Doux","Ambré","Intense"},
            {"Masquée","En haut à droite","En haut à gauche","En bas à droite","En bas à gauche"},
            {"Jamais","15 min","30 min","45 min","1 h","1 h 30","2 h","3 h"},
            {"Selon la page","Forcé"},{"Selon la page","Toujours"},{"Selon la page","Toujours"},
            {"Normal","Grand","Très grand"},{"Menthe","Bleu ciel","Pêche","Lilas"}};
    static final int[] MINUTES={0,15,30,45,60,90,120,180};
    static Session session;
    int choice(int k){return prefs.getInt(KEYS[k],0);}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        // Retirer les anciens paquets temporaires du cache privé lors de la mise à jour.
        java.io.File[] packages=getCacheDir().listFiles((dir,name)->name.startsWith("ox-install-")&&name.endsWith(".apk"));
        if(packages!=null)for(java.io.File file:packages)if(file.isFile())file.delete();
        settings=b!=null && b.getBoolean("settings");
        render(-1);
        if(b==null && Intent.ACTION_MAIN.equals(getIntent().getAction())){
            open("home");
        }
    }
    @Override public void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putBoolean("settings",settings);}
    @Override public void onBackPressed(){if(settings){settings=false;render(-2);}else super.onBackPressed();}
    void open(String tab){
        session.start();
        startActivity(new Intent(this,Catalog.class).putExtra("tab",tab).putExtra("check_updates","home".equals(tab)));
    }
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused)Updates.deliver(this);}
    @Override protected void onResume(){super.onResume();Updates.resume(this,false);}
    void render(int focus){
        int y=scroll.getScrollY();
        page.removeAllViews();
        updateStyle();
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
        try(InputStream s=getAssets().open("ox-icon.png")){
            ImageView icon=new ImageView(this);icon.setImageBitmap(BitmapFactory.decodeStream(s));
            header.addView(icon,dp(64),dp(64));
        }catch(Exception ignored){}
        TextView title=label(" STREAM  V2",23,PAPER,true);
        title.setLetterSpacing(.05f);title.setSingleLine(true);header.addView(title);
        if(getResources().getConfiguration().screenWidthDp<430)title.setTextSize(17);
        header.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
        TextClock clock=new TextClock(this);clock.setFormat24Hour("HH:mm");clock.setFormat12Hour("HH:mm");
        clock.setTextSize(19);clock.setTextColor(MUTED);header.addView(clock);
        add(header,0);
        if(!settings){Home.draw(this,focus);return;}
        View go=row("‹  Accueil","Réglages",false,v->{settings=false;render(-2);});
        heading("MISES À JOUR");
        String version="";
        try{version="Version "+getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
        catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
        row("Vérifier maintenant",version+"  ›",false,v->Updates.check(this,true));
        View autoUpdate=row("Mise à jour automatique",Updates.enabled(this)?"Activée":"Désactivée",false,v->{
            prefs.edit().putBoolean(Updates.AUTO,!Updates.enabled(this)).apply();
            render(40);
        });
        heading("LECTURE VIDÉO");
        boolean fast=prefs.getBoolean(PlaybackLists.FAST_RESUME,PlaybackLists.DEFAULT_FAST);
        View resume=row("Reprise rapide",fast?"Activée · 20 s plus tôt au maximum":"Désactivée · position exacte",false,v->{
            prefs.edit().putBoolean(PlaybackLists.FAST_RESUME,!fast).apply();
            render(41);
        });
        heading("MODES RAPIDES");
        row("Choisir un profil", "4 modes  ›",false,v->preset());
        View target=focus==40?autoUpdate:focus==41?resume:go;
        for(int i=0;i<KEYS.length;i++){
            if(i==0)heading("IMAGE ET CONFORT");
            if(i==4)heading("SESSION");
            if(i==8)heading("ACCUEIL");
            final int idx=i;
            View option=row(TITLES[i],VALUES[i][choice(i)]+"  ›",false,v->choose(idx));
            if(i==focus)target=option;
        }
        add(label("Options appliquées à la prochaine ouverture. L’arrêt ferme les écrans de la session au premier plan. Certains lecteurs et téléviseurs imposent leurs propres réglages.",13,MUTED,false),16);
        row("Réinitialiser les réglages","Par défaut",false,v->
            new AlertDialog.Builder(this).setTitle("Rétablir les réglages Ox ?")
             .setMessage("Tes favoris et tes listes sont conservés.")
             .setNegativeButton("Annuler",null).setPositiveButton("Rétablir",(d,j)->{
                 prefs.edit().clear().apply();render(-1);
             }).show());
        target.requestFocus();
        scroll.post(()->scroll.scrollTo(0,focus<0?0:y));
    }
    void preset(){
        new AlertDialog.Builder(this).setTitle("Image et confort")
          .setItems(new String[]{"Standard","Cinéma • paysage, plein écran","Soir • 25 %, filtre ambré, 45 min","TV • paysage, horloge, écran allumé"},(d,j)->{
              int[][] modes={{0,0,0,0,0,0,0},{4,1,0,0,0,1,1},{2,0,2,0,3,0,0},{0,1,0,1,0,1,1}};
              SharedPreferences.Editor e=prefs.edit();
              for(int i=0;i<7;i++)e.putInt(KEYS[i],modes[j][i]);
              e.apply();render(-1);
          }).show();
    }
    void choose(int i){
        new AlertDialog.Builder(this).setTitle(TITLES[i])
          .setSingleChoiceItems(VALUES[i],choice(i),(d,j)->{
              prefs.edit().putInt(KEYS[i],j).apply();d.dismiss();render(i);
          }).setNegativeButton("Annuler",null).show();
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration c){
        super.onConfigurationChanged(c);render(-1);
    }
    static final class Session implements Application.ActivityLifecycleCallbacks {
        final SharedPreferences prefs;
        final Handler handler=new Handler(Looper.getMainLooper());
        WeakReference<Activity> current=new WeakReference<>(null);
        long end;
        Session(SharedPreferences p){prefs=p;}
        int val(String k){return prefs.getInt(k,0);}
        final Runnable expire=()->{
            Activity a=current.get();
            if(end==0||a==null||a.isFinishing())return;
            end=0;
            Toast.makeText(a,"Fin de la session Ox Stream",Toast.LENGTH_SHORT).show();
            AudioPlayback.stopAudio(a);
            try{a.finishAffinity();}catch(IllegalStateException e){a.finish();}
        };
        void start(){
            handler.removeCallbacks(expire);
            long delay=MINUTES[val("sleep")]*60000L;
            end=delay==0?0:SystemClock.elapsedRealtime()+delay;
        }
        public void onActivityResumed(Activity a){
            handler.removeCallbacks(expire);
            if(a instanceof Hub){end=0;return;}
            if(!(a instanceof AudioDesk || a instanceof TvPortal || a instanceof Library || a instanceof Catalog || a instanceof WebPlayer))return;
            current=new WeakReference<>(a);
            if(end!=0)handler.postDelayed(expire,Math.max(0,end-SystemClock.elapsedRealtime()));
            Window w=a.getWindow();
            if(val("private")>0)w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            if(val("awake")>0)w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            if(val("bars")>0)w.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
            if(val("light")>0){
                WindowManager.LayoutParams lp=w.getAttributes();
                lp.screenBrightness=new float[]{-1,.10f,.25f,.40f,.60f,.80f,1f}[val("light")];
                w.setAttributes(lp);
            }
            if(val("rotate")>0)try{
                int mode=new int[]{-1,ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT,ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR}[val("rotate")];
                if(a.getRequestedOrientation()!=mode)a.setRequestedOrientation(mode);
            }catch(IllegalStateException ignored){}
            if(val("clock")==0&&val("tint")==0)return;
            String tag="ox:window:v2";
            if(w.getDecorView().findViewWithTag(tag)!=null)return;
            FrameLayout panel=new FrameLayout(a);
            panel.setTag(tag);panel.setClickable(false);
            panel.setBackgroundColor(new int[]{0,0x14ff9400,0x24ff7900,0x37ff6700}[val("tint")]);
            int clock=val("clock");
            if(clock!=0){
                TextClock t=new TextClock(a);t.setFormat12Hour("HH:mm");t.setFormat24Hour("HH:mm");
                t.setTextColor(PAPER);t.setTextSize(15);t.setTypeface(Typeface.DEFAULT_BOLD);
                int p=Math.round(8*a.getResources().getDisplayMetrics().density);
                t.setPadding(p,p/2,p,p/2);t.setBackgroundColor(0xa3090e18);
                int gravity=(clock<=2?Gravity.TOP:Gravity.BOTTOM)|(clock%2==1?Gravity.END:Gravity.START);
                FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,gravity);
                lp.setMargins(p,p,p,p);panel.addView(t,lp);
            }
            a.addContentView(panel,new ViewGroup.LayoutParams(-1,-1));
        }
        public void onActivityPaused(Activity a){if(current.get()==a){current.clear();handler.removeCallbacks(expire);}}
        public void onActivityCreated(Activity a,Bundle b){}
        int visible;
        public void onActivityStarted(Activity a){
            if(visible++==0){
                LiveStore.launch(a.getApplicationContext());
                AnimeFeed.launch(a.getCacheDir());
                CatalogIndex.launch(a.getApplicationContext(),true);
                CoflixDirectory.launch(a.getApplicationContext());
                if(a instanceof Catalog){
                    Catalog view=(Catalog)a;
                    if(view.ready&&view.page!=null)view.page.evaluateJavascript("foregroundRefresh()",null);
                }
            }
        }
        public void onActivityStopped(Activity a){visible=Math.max(0,visible-1);}
        public void onActivitySaveInstanceState(Activity a,Bundle b){}
        public void onActivityDestroyed(Activity a){}
    }
}
