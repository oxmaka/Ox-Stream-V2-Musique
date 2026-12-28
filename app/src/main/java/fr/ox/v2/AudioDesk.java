package fr.ox.v2;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.text.TextUtils;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import static fr.ox.v2.AudioCatalog.*;

public class AudioDesk extends OxPage {
    static final ExecutorService io=Executors.newFixedThreadPool(3);
    static final int PANEL=0xff162236;
    final LinkedHashMap<String,Entry> stars=new LinkedHashMap<>();
    final Set<String> roots=new LinkedHashSet<>();
    final List<Entry> shown=new ArrayList<>();
    final ArrayDeque<Screen> trail=new ArrayDeque<>();
    final Runnable tick=this::now;
    MusicShelf shelf;
    GridView grid;
    LinearLayout controls,options;
    TextView title,detail,status,play,nowName,nowNote,radioTab,musicTab,nowStar;
    boolean wide,music,shuffle;
    static final int ASSOCIATE=355,EXPORT_LIST=356;
    MusicLists pendingExport;
    Entry pendingSong;
    Screen pendingScreen;
    int serial;
    Screen screen;
    SharedPreferences store;
    static final class Screen {
        String kind,heading,filter="",query="";
        volatile String origin="Vidéos du catalogue";
        List<Entry> rows=Collections.emptyList();
        int index,initial=-1;
        MusicLists playlist;
        boolean saving,unique;
        Entry parent;
        Screen(String k,String h){kind=k;heading=h;}
    }
    boolean zeAlbum(){return is("ze-album");}
    boolean catalog(){return is("ze-home")||is("ze-artist")||zeAlbum()||is("search");}
    boolean is(String value){return screen!=null&&value.equals(screen.kind);}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        store=getSharedPreferences("ox.audio",MODE_PRIVATE);
        for(Entry x:decode(store.getString("stars","[]")))stars.put(x.key(),x);
        roots.addAll(store.getStringSet("roots",Collections.emptySet()));
        shuffle=store.getBoolean("shuffle",false);
        music=store.getBoolean("music",false);
        render(0);
        if(music)musicHome();else radio("fr","");
    }
    @Override public void onStart(){super.onStart();AudioPlayback.listener=tick;now();}
    @Override public void onStop(){if(AudioPlayback.listener==tick)AudioPlayback.listener=null;super.onStop();}
    @Override protected void onDestroy(){if(room!=null)room.dismiss();serial++;super.onDestroy();}
    @Override public void onConfigurationChanged(android.content.res.Configuration c){
        super.onConfigurationChanged(c);render(Math.max(0,grid.getSelectedItemPosition()));
    }
    @Override public void onBackPressed(){
        if(trail.isEmpty()){super.onBackPressed();return;}
        serial++;screen=trail.pop();buttons();if(is("stars"))favoriteRows(screen.index);
        else if(is("my-lists"))savedRows();
        else paint(screen.rows,"",screen.index);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        int key=event.getKeyCode();AudioPlayback p=AudioPlayback.current;
        if(p!=null&&p.item()!=null&&(key==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE||key==KeyEvent.KEYCODE_MEDIA_STOP||
            key==KeyEvent.KEYCODE_MEDIA_NEXT||key==KeyEvent.KEYCODE_MEDIA_PREVIOUS||
            key==KeyEvent.KEYCODE_MEDIA_PLAY||key==KeyEvent.KEYCODE_MEDIA_PAUSE)){
            if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getRepeatCount()==0){
                switch(key){
                    case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:p.toggle();break;case KeyEvent.KEYCODE_MEDIA_STOP:p.end();break;
                    case KeyEvent.KEYCODE_MEDIA_NEXT:p.skip(1);break;case KeyEvent.KEYCODE_MEDIA_PREVIOUS:p.skip(-1);break;
                    case KeyEvent.KEYCODE_MEDIA_PLAY:p.resumeAudio();break;case KeyEvent.KEYCODE_MEDIA_PAUSE:p.pauseAudio();break;
                }
            }
            return true;
        }
        if(p!=null&&p.seekingAllowed()&&p.player!=null&&
                (key==KeyEvent.KEYCODE_MEDIA_FAST_FORWARD||key==KeyEvent.KEYCODE_MEDIA_REWIND)){
            if(event.getAction()==KeyEvent.ACTION_DOWN){
                long step=key==KeyEvent.KEYCODE_MEDIA_FAST_FORWARD?10000:-10000;
                p.seek(p.player.getCurrentPosition()+step);
            }
            return true;
        }
        if(key==KeyEvent.KEYCODE_SEARCH||key==KeyEvent.KEYCODE_MENU){
            if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getRepeatCount()==0){
                if(key==KeyEvent.KEYCODE_SEARCH)search();else menu();
            }
            return true;
        }
        return super.dispatchKeyEvent(event);
    }
    LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);return r;}
    LinearLayout col(){LinearLayout c=row();c.setOrientation(LinearLayout.VERTICAL);return c;}
    TextView text(String value,int sp,int color,boolean bold){
        TextView t=label(value,sp,color,bold);t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);return t;
    }
    StateListDrawable shapeFor(boolean selected,boolean cell){
        StateListDrawable d=new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_pressed},shape(0xff267163,PAPER));
        d.addState(new int[]{cell?android.R.attr.state_selected:android.R.attr.state_focused},shape(0xff214452,accent));
        d.addState(new int[]{},shape(selected?0xff183c40:PANEL,0));return d;
    }
    void addWeighted(LinearLayout r,View v,float factor,int height){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,height,factor);
        if(r.getChildCount()>0)lp.setMarginStart(dp(6));
        r.addView(v,lp);
    }
    TextView key(LinearLayout r,String caption,float weight,Runnable run){
        TextView b=text(caption,wide?14:12,PAPER,true);
        b.setGravity(Gravity.CENTER);b.setFocusable(true);b.setClickable(true);b.setOnClickListener(v->run.run());
        b.setBackground(shapeFor(false,false));addWeighted(r,b,weight,dp(42));return b;
    }
    @Override void render(int focus){
        int width=getResources().getConfiguration().screenWidthDp;
        wide=width>=680;
        FrameLayout frame=new FrameLayout(this);frame.setFitsSystemWindows(true);frame.setBackgroundColor(INK);
        LinearLayout root=col();frame.addView(root,-1,-1);
        int outer=dp(wide?22:10);root.setPadding(outer,dp(10),outer,dp(9));
        LinearLayout top=row();root.addView(top,-1,dp(49));
        if(wide)addWeighted(top,text("OX  /  Audio",20,PAPER,true),1.4f,-1);
        radioTab=key(top,"Radios",1,()->switchTo(false));musicTab=key(top,"Musique",1,()->switchTo(true));
        key(top,wide?"Rechercher":"Chercher",1.17f,this::search);
        key(top,"★ Favoris",1,this::favorites);
        key(top,wide?"Lecteur":"Son",wide?.96f:.76f,this::room);
        key(top,"•••",.53f,this::menu).setContentDescription("Options audio");
        options=row();root.addView(options,-1,dp(51));
        LinearLayout heading=row();root.addView(heading,-1,dp(40));
        title=text("",wide?19:15,PAPER,true);addWeighted(heading,title,1.8f,-1);
        status=text("",12,accent,false);status.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);addWeighted(heading,status,1,-1);
        FrameLayout body=new FrameLayout(this);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        grid=new GridView(this);grid.setNumColumns(wide?Math.min(4,Math.max(2,width/285)):width>=530?2:1);
        grid.setHorizontalSpacing(dp(8));grid.setVerticalSpacing(dp(7));grid.setSelector(android.R.color.transparent);
        grid.setVerticalScrollBarEnabled(false);grid.setCacheColorHint(Color.TRANSPARENT);grid.setAdapter(new Cards());body.addView(grid,-1,-1);
        detail=label("",15,MUTED,false);detail.setGravity(Gravity.CENTER);body.addView(detail,-1,-1);grid.setEmptyView(detail);
        grid.setOnItemClickListener((v,cell,i,id)->{if(i<shown.size())open(shown.get(i));});
        grid.setOnItemLongClickListener((v,cell,i,id)->{
            if(i>=shown.size())return true;
            Entry x=shown.get(i);
            if(music&&x.nativeAudio()&&AudioPlayback.current!=null&&AudioPlayback.current.seekingAllowed())editQueue(x,i);
            else star(x);
            return true;
        });
        LinearLayout bar=wide?row():col();root.addView(bar,-1,dp(wide?72:107));
        LinearLayout info=col();info.setGravity(Gravity.CENTER_VERTICAL);
        nowName=text("",15,PAPER,true);nowNote=text("",12,MUTED,false);
        info.addView(nowName,-1,-2);info.addView(nowNote,-1,-2);
        if(wide)addWeighted(bar,info,1.6f,-1);else bar.addView(info,-1,dp(55));
        controls=row();if(wide)addWeighted(bar,controls,1,-1);else bar.addView(controls,-1,dp(49));
        key(controls,"|◀",1,()->command(-1)).setContentDescription("Précédent");
        play=key(controls,"Lecture",1.6f,()->command(0));
        key(controls,"▶|",1,()->command(1)).setContentDescription("Suivant");
        key(controls,"Stop",1.2f,()->AudioPlayback.stopAudio(this));
        nowStar=key(controls,"☆",1,()->{Entry x=active();if(x!=null)star(x);});nowStar.setContentDescription("Favori en lecture");
        setContentView(frame);now();
        if(screen!=null){buttons();paint(screen.rows,"",focus);}
    }
    Entry active(){return AudioPlayback.current==null?null:AudioPlayback.current.item();}
    void command(int dir){
        AudioPlayback p=AudioPlayback.current;
        if(p==null||p.item()==null)return;
        if(dir==0)p.toggle();else p.skip(dir);
    }
    String searchNote(){return screen.origin+"  ·  ▶ Lecture dans Ox  ·  Fiche seule sans lecture";}
    void now(){
        Entry x=active();AudioPlayback p=AudioPlayback.current;
        nowName.setText(x==null?is("queue")?"OK long pour déplacer ou retirer un titre":is("playlist")?"OK pour lire ou associer un fichier  ·  Menu pour les options":"OK pour ouvrir  ·  OK long pour ajouter aux favoris":x.name);
        nowNote.setText(x==null?(music?(is("disc-artists")||is("disc-albums")?"Discographies  ·  Sélectionne un artiste puis un album":is("playlist")?"Lecture des fichiers associés et des titres disponibles dans Ox":is("search")?searchNote():catalog()?"ZeffyrMusic  ·  Les clips disponibles portent le symbole ▶":is("clips")?"YouTube  ·  Lecture dans Ox":"Albums CC0  ·  Lecture dans Ox"):"Radio Browser  ·  France et monde"):p.status+"  ·  "+p.info(x));
        play.setText(x!=null&&p.playing()?"Pause":"Lecture");
        nowStar.setText(x!=null&&stars.containsKey(x.key())?"★":"☆");
        controls.setVisibility(x==null?View.GONE:View.VISIBLE);
        if(music&&grid!=null)grid.invalidateViews();
        if(is("queue")&&x==null&&!shown.isEmpty())paint(Collections.emptyList(),"La file est vide.",0);
        else if(is("queue")&&p!=null&&p.seekingAllowed()&&!p.queue.equals(shown))paint(new ArrayList<>(p.queue),"",p.pos);
    }
    void switchTo(boolean value){
        music=value;store.edit().putBoolean("music",value).apply();
        if(music)musicHome();else radio("fr","");
    }
    void buttons(){
        radioTab.setBackground(shapeFor(!music,false));radioTab.setTextColor(!music?accent:PAPER);
        musicTab.setBackground(shapeFor(music,false));musicTab.setTextColor(music?accent:PAPER);
        options.removeAllViews();
        if(!music){
            key(options,"France",1,()->radio("fr",""));
            key(options,"Monde",1,()->radio("world",""));
            key(options,"FLAC",.83f,()->radio("flac",""));
            key(options,"Historique",1.25f,this::history);
        }else if(is("disc-artists")||is("disc-albums")){
            key(options,"Autre artiste",1.3f,this::discSearch);
            key(options,"Changer de catalogue",1.9f,()->provider(screen.query));
            key(options,"Retour",1,this::onBackPressed);
        }else if(is("queue")){
            key(options,"Plein écran",1.12f,this::room);
            key(options,"Réorganiser",1.24f,()->{
                int i=grid.getSelectedItemPosition();
                AudioPlayback p=AudioPlayback.current;
                if(i<0&&p!=null)i=p.pos;
                if(i>=0&&i<shown.size())editQueue(shown.get(i),i);
            });
            key(options,"Répétition",1.1f,this::repeatMode);
            key(options,"Son",.8f,this::sound);
            key(options,"Retour",.9f,this::onBackPressed);
        }else if(is("playlist")){
            filterKey("Tout","",.72f);filterKey("Lisibles",VideoSearch.READY,.95f);
            filterKey("Manquants",MusicLists.MISSING,1.22f);
            key(options,"Lire",.72f,this::playlistPlay);
            key(options,screen.parent!=null&&stars.containsKey(screen.parent.key())?"★ Retirer":"Enregistrer",1.24f,this::saveList);
            key(options,"Retour",.92f,this::onBackPressed);
        }else if(is("search")){
            filterKey("Tout","",.8f);filterKey("YouTube",MusicVideo.VIDEO,1.15f);
            filterKey("Lisibles",VideoSearch.READY,1);filterKey("Artistes",ARTIST,1);filterKey("Albums",ALBUM,1);key(options,"Catalogues",1.29f,this::discSearch);
        }else{
            if(is("ze-home"))key(options,"Artistes",1.05f,this::discSearch);
            else key(options,"Catalogue",1.24f,this::musicHome);
            if(is("artists"))key(options,"Albums",1,this::albums);
            else if(is(ALBUM))key(options,"Clips",.92f,this::albumVideos);
            else key(options,is("top")||is(ARTIST)?"Artistes":"Audio CC0",1.19f,this::artists);
            boolean list=is(ALBUM)||is("recap")||is(LOCAL)||is("stars")||is("filtered")||is("queue");
            if(list){
                key(options,"Tout lire",1.14f,this::playAll);
                TextView mix=key(options,shuffle?"Aléa ✓":"Aléa",.9f,()->{});
                mix.setOnClickListener(v->{
                    shuffle=!shuffle;store.edit().putBoolean("shuffle",shuffle).apply();
                    mix.setText(shuffle?"Aléa ✓":"Aléa");
                });
                if(is(ALBUM)||is("queue")||is("recap")||is("filtered"))key(options,"Retour",1,this::onBackPressed);
                else key(options,"File",.8f,this::queue);
            }else{
                if(zeAlbum())key(options,"Favori",1,()->{if(screen.parent!=null)star(screen.parent);});
                else key(options,"Local",.8f,this::local);
                key(options,"File",.83f,this::queue);
                if(is("clips")||zeAlbum()||is("ze-artist")||is("search"))key(options,"Retour",.92f,this::onBackPressed);
                else key(options,"Listes",.94f,this::lists);
            }
        }
        now();
    }
    void filterKey(String label,String type,float width){
        TextView b=key(options,label,width,()->filterResults(type));
        if(type.equals(screen.filter)){b.setTextColor(accent);b.setBackground(shapeFor(true,false));}
    }
    void filterResults(String type){
        screen.filter=type;buttons();
        paint(screen.rows,"",0);
        if(shown.isEmpty()){
            if(!is("playlist"))detail.setText(VideoSearch.READY.equals(type)?"Aucun titre lisible dans Ox pour cette recherche.":"Aucun résultat dans ce filtre.");
            options.getChildAt(0).requestFocus();
        }
    }
    void begin(String kind,String label,boolean push){
        if(!push)trail.clear();
        else if(screen!=null){
            screen.index=Math.max(0,grid.getSelectedItemPosition());
            if(trail.size()>5)trail.removeLast();trail.push(screen);
        }
        serial++;screen=new Screen(kind,label);buttons();paint(Collections.emptyList(),"Chargement…",0);
    }
    void paint(List<Entry> rows,String hint,int index){
        screen.rows=rows;shown.clear();
        if(!music&&!is("stars")){
            boolean changed=false;
            for(Entry e:rows)if(stars.containsKey(e.key())&&stars.get(e.key())!=e){
                stars.put(e.key(),e);changed=true;
            }
            if(changed)store.edit().putString("stars",encode(stars.values())).apply();
        }
        Set<String> seen=screen.unique?new HashSet<>():null;
        int available=0,total=0;
        for(Entry x:rows){
            if(seen!=null&&!seen.add(x.key()))continue;
            total++;
            if(is("playlist")&&VideoSearch.ready(x))available++;
            if(VideoSearch.includes(x,screen.filter))shown.add(x);
        }
        title.setText(screen.heading);status.setText(shown.isEmpty()?"":LiveTV.count(shown.size())+(hint.isEmpty()?"":"  ·  "+hint));
        if(music&&!shown.isEmpty()&&(is("artists")||is("top")||is(ARTIST)||is(ALBUM)||is("queue"))){
            String unit=is("artists")?"artiste":(is("top")||is(ARTIST))?"album":"titre";
            status.setText(MusicShelf.count(shown.size(),unit)+(is("artists")||is("top")?"  ·  CC0":""));
        }
        if(is("playlist")&&screen.playlist!=null){
            if(screen.initial>=0){index=screen.initial;screen.initial=-1;}
            status.setText(MusicShelf.count(total,"titre")+"  ·  "+available+" lisible"+(available>1?"s":"")+(screen.playlist.partial?"  ·  Extrait":""));
            if(shown.isEmpty()&&!rows.isEmpty())hint=MusicLists.MISSING.equals(screen.filter)?"Tous les titres sont lisibles.":"Aucun titre lisible dans cette playlist.";
        }
        if(catalog()&&!shown.isEmpty()){
            String count=MusicShelf.count(shown.size(),zeAlbum()?"titre":is("search")?"résultat":"album");
            if(is("search")){
                int n=0;
                for(Entry x:shown)if(VideoSearch.ready(x))n++;
                count+="  ·  "+MusicShelf.count(n,"lisible");
            }
            if(zeAlbum()){
                int playable=0;
                for(Entry x:shown)if(MusicVideo.match(x)>=0)playable++;
                count+="  ·  "+(playable>0?MusicShelf.count(playable,"clip"):"Fiches uniquement");
            }
            status.setText(count+(hint.isEmpty()?"":"  ·  "+hint));
        }
        if(is("search")&&active()==null)nowNote.setText(searchNote());
        if((is("disc-artists")||is("disc-albums"))&&active()==null)nowNote.setText("Discographies  ·  Lecture des fichiers associés et des titres disponibles dans Ox");
        detail.setText(hint.isEmpty()?"Aucun résultat":hint);
        if(is("search")&&shown.isEmpty()&&!rows.isEmpty())
            detail.setText(VideoSearch.READY.equals(screen.filter)?"Aucun titre lisible dans Ox pour cette recherche.":"Aucun résultat dans ce filtre.");
        ((BaseAdapter)grid.getAdapter()).notifyDataSetChanged();
        if(is("playlist")&&!shown.isEmpty())grid.requestFocusFromTouch();
        grid.setSelection(Math.max(0,Math.min(index,shown.size()-1)));
        if(!shown.isEmpty())grid.requestFocus();else if(!options.hasFocus())(music?musicTab:radioTab).requestFocus();
    }
    void load(String cache,Callable<List<Entry>> task){
        int id=serial;Context app=getApplicationContext();
        io.execute(()->{
            if(!cache.isEmpty()){
                List<Entry> prev=cached(app,cache);
                if(!prev.isEmpty())runOnUiThread(()->{if(id==serial)paint(prev,"Actualisation…",0);});
            }
            try{
                List<Entry> result=task.call();
                if(!cache.isEmpty())remember(app,cache,result);
                runOnUiThread(()->{
                    if(id!=serial)return;
                    Entry selected=(Entry)grid.getSelectedItem();
                    int index=0;
                    if(selected!=null)for(int i=0;i<result.size();i++)if(result.get(i).key().equals(selected.key())){index=i;break;}
                    boolean keep=grid.hasFocus()||screen.rows.isEmpty();
                    View previous=getCurrentFocus();
                    paint(result,result.isEmpty()?(is(LOCAL)?"Aucune musique trouvée. Ajoute des fichiers via Options.":"Aucun résultat pour cette recherche"):"",index);
                    if(!keep&&previous!=null)previous.requestFocus();
                });
            }catch(Exception e){
                runOnUiThread(()->{if(id==serial)paint(screen.rows,screen.rows.isEmpty()?is("playlist")?"Playlist indisponible. Vérifie le lien public ou le format du fichier.":"Service indisponible. Réessaie dans quelques instants.":"En cache",0);});
            }
        });
    }
    void radio(String zone,String q){
        begin(zone,q.isEmpty()?"Radios  /  "+(zone.equals("fr")?"France":zone.equals("flac")?"Haute fidélité":"Monde"):"Radios  /  "+q,!q.isEmpty());
        int id=serial;
        load(q.isEmpty()?zone:"",()->stations(zone,q,preview->runOnUiThread(()->{
            if(id==serial&&screen.rows.isEmpty())paint(preview,"Actualisation…",0);
        })));
    }
    void browse(String kind,String label,String term,boolean push){
        begin(kind,label,push);
        if(shelf!=null){
            List<Entry> result=shelf.view(kind,term);
            paint(result,result.isEmpty()?"Aucun résultat dans les albums CC0. Choisis Artistes pour voir la sélection.":"",0);
            return;
        }
        int id=serial;Context app=getApplicationContext();
        load("",()->{
            MusicShelf library=MusicShelf.get(app);
            runOnUiThread(()->{if(id==serial)shelf=library;});
            return library.view(kind,term);
        });
    }
    void videos(String filter,boolean push){
        begin("clips",filter.isEmpty()?"YouTube  /  Vidéos musicales":"YouTube  /  "+filter,push);
        List<Entry> result=MusicVideo.clips(filter);
        paint(result,result.isEmpty()?"Aucune vidéo dans cette sélection.":"",0);
    }
    void artists(){browse("artists","Audio CC0  /  Artistes","",true);}
    AudioRoom room;
    String wordKey;
    void message(String text){Toast.makeText(this,text,Toast.LENGTH_SHORT).show();}
    void room(){
        if(active()==null){sound();return;}
        if(room!=null&&room.isShowing())return;
        room=new AudioRoom(this);room.show();
    }
    void importWords(){
        Entry current=active();
        if(current==null||current.type.equals(RADIO)){message("Choisis un morceau pour ajouter ton fichier LRC.");return;}
        wordKey=current.key();
        Intent open=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
        try{startActivityForResult(open,AudioRoom.CAPTION);}
        catch(ActivityNotFoundException|SecurityException e){wordKey=null;message("Sélecteur de fichiers indisponible.");}
    }
    void readWords(Uri file,String key){
        if(key==null||file==null||!"content".equals(file.getScheme()))return;
        io.execute(()->{
            try(InputStream input=getContentResolver().openInputStream(file)){
                String raw=AudioRoom.read(input);
                if(AudioRoom.lyrics(raw).isEmpty())throw new IOException();
                try(OutputStream output=openFileOutput(AudioRoom.captionFile(key),MODE_PRIVATE)){output.write(raw.getBytes("UTF-8"));}
                runOnUiThread(()->{
                    if(room!=null&&room.isShowing()&&active()!=null&&active().key().equals(key))room.shown=null;
                    message("Paroles synchronisées ajoutées.");
                });
            }catch(Exception e){runOnUiThread(()->message("Choisis un fichier LRC horodaté de moins de 256 Ko."));}
        });
    }
    void retune(){AudioPlayback p=AudioPlayback.current;if(p!=null)p.tune();}
    void repeatMode(){
        AudioPlayback p=AudioPlayback.current;
        int pos=p==null?store.getInt("repeat",0):p.repeat;
        new AlertDialog.Builder(this).setTitle("Répétition").setSingleChoiceItems(AudioPlayback.MODES,pos,(d,i)->{
            AudioPlayback service=AudioPlayback.current;
            if(service!=null&&service.seekingAllowed())service.repeat(i);
            else if(i!=3)store.edit().putInt("repeat",i).apply();
            else message("Lance d’abord un titre.");
            d.dismiss();
        }).show();
    }
    void precision(int band){
        int[] gains=AudioTone.read(store);String[] levels=new String[21];
        for(int i=0;i<levels.length;i++)levels[i]=(i>10?"+":"")+(i-10)+" dB";
        new AlertDialog.Builder(this).setTitle(AudioTone.HZ[band]+" Hz").setSingleChoiceItems(levels,gains[band]+10,(d,i)->{
            gains[band]=i-10;AudioTone.save(store,gains);retune();d.dismiss();equalizer();
        }).show();
    }
    void equalizer(){
        int[] gains=AudioTone.read(store);
        String[] items=new String[12];items[0]="Préréglages";items[11]="Réinitialiser";
        for(int i=0;i<10;i++)items[i+1]=AudioTone.HZ[i]+" Hz     "+(gains[i]>0?"+":"")+gains[i]+" dB";
        new AlertDialog.Builder(this).setTitle("Égaliseur  ·  10 bandes").setItems(items,(d,i)->{
            if(i==0)new AlertDialog.Builder(this).setTitle("Préréglages").setItems(AudioTone.NAMES,(v,index)->{
                AudioTone.save(store,AudioTone.PRESETS[index]);retune();message(AudioTone.NAMES[index]);
            }).show();
            else if(i==11){AudioTone.save(store,AudioTone.PRESETS[0]);retune();message("Égaliseur neutre");}
            else precision(i-1);
        }).show();
    }
    void levels(String key,String title,int[] values,int defaultValue,String unit){
        String[] items=new String[values.length];int at=0;
        for(int i=0;i<values.length;i++){
            if(values[i]==store.getInt(key,defaultValue))at=i;
            items[i]=values[i]==0?"Désactivé":values[i]+unit;
        }
        new AlertDialog.Builder(this).setTitle(title).setSingleChoiceItems(items,at,(d,i)->{
            store.edit().putInt(key,values[i]).apply();retune();d.dismiss();
        }).show();
    }
    void sound(){
        boolean skip=store.getBoolean("silence",false);
        new AlertDialog.Builder(this).setTitle("Lecteur et son").setItems(new String[]{
                active()==null?"Aucune lecture en cours":"Plein écran  ·  "+active().name,
                "File de lecture","Égaliseur à 10 bandes","Vitesse  ·  "+store.getInt("speed",100)+" %",
                "Saut des silences  ·  "+(skip?"oui":"non"),"Fondu enchaîné  ·  "+store.getInt("fade",0)+" s",
                "Répétition","Arrêt automatique","Écoutes récentes","Titres les plus écoutés","Effacer mes écoutes"},(d,i)->{
            switch(i){
                case 0:if(active()!=null)room();else message("Sélectionne un titre ou une radio.");break;
                case 1:if(room!=null)room.dismiss();queue();break;
                case 2:equalizer();break;
                case 3:levels("speed","Vitesse de lecture",AudioPlayback.SPEEDS,100," %");break;
                case 4:store.edit().putBoolean("silence",!skip).apply();retune();message(skip?"Silences conservés":"Saut des silences activé");break;
                case 5:levels("fade","Fondu entre deux titres",new int[]{0,2,4,6,8,10,12},0," s");break;
                case 6:repeatMode();break;
                case 7:sleep();break;
                case 8:case 9:if(room!=null)room.dismiss();recap(i==9);break;
                case 10:new AlertDialog.Builder(this).setMessage("Effacer l’historique musical et les compteurs sur cet appareil ?")
                    .setPositiveButton("Effacer",(v,k)->{
                        SharedPreferences.Editor edit=store.edit().remove("recentAudio");
                        for(String key:store.getAll().keySet())if(key.startsWith("plays/"))edit.remove(key);
                        edit.apply();if(is("recap"))paint(Collections.emptyList(),"Historique vide",0);
                    }).setNegativeButton("Retour",null).show();break;
            }
        }).show();
    }
    void recap(boolean top){
        if(!music){music=true;store.edit().putBoolean("music",true).apply();trail.clear();screen=null;}
        List<Entry> rows=decode(store.getString("recentAudio","[]"));
        if(top)rows.sort((x,y)->Integer.compare(store.getInt("plays/"+y.key(),0),store.getInt("plays/"+x.key(),0)));
        begin("recap",top?"Les plus écoutés  /  100 derniers titres":"Écoutes récentes",true);
        paint(rows,rows.isEmpty()?"Les titres écoutés sur cet appareil apparaîtront ici.":"",0);
    }
    void editQueue(Entry item,int at){
        AudioPlayback p=AudioPlayback.current;
        if(p==null||!p.seekingAllowed()){message("File indisponible.");return;}
        if(!is("queue")){
            new AlertDialog.Builder(this).setTitle(item.name).setItems(new String[]{"Lire ensuite","Ajouter en fin de file",
                stars.containsKey(item.key())?"Retirer des favoris":"Ajouter aux favoris"},(v,n)->{
                if(n==2){star(item);return;}
                if(p!=AudioPlayback.current||!p.seekingAllowed())return;
                p.add(item,n==0);message("Ajouté à la file de lecture.");
            }).show();return;
        }
        new AlertDialog.Builder(this).setTitle(item.name).setItems(new String[]{"Lire maintenant","Déplacer avant","Déplacer après",
                "Lire ensuite","Placer à la fin","Retirer de la file","Mélanger la file"},(v,n)->{
            if(p!=AudioPlayback.current||p.queue==null||at<0||at>=p.queue.size()||p.queue.get(at)!=item){message("La file a changé.");return;}
            int next=at;
            switch(n){
                case 0:p.jump(at);break;
                case 1:next=Math.max(0,at-1);p.move(at,next);break;
                case 2:next=Math.min(p.queue.size()-1,at+1);p.move(at,next);break;
                case 3:if(at!=p.pos){next=Math.min(p.queue.size()-1,at<p.pos?p.pos:p.pos+1);p.move(at,next);}break;
                case 4:next=p.queue.size()-1;p.move(at,next);break;
                case 5:p.remove(at);break;
                case 6:p.shuffle();next=p.pos;break;
            }
            if(p.queue==null)onBackPressed();else paint(new ArrayList<>(p.queue),"",next);
        }).show();
    }
    void discSearch(){
        EditText box=new EditText(this);box.setHint("Artiste");box.setSingleLine();
        if(is("search")||is("disc-artists")){box.setText(screen.query);box.selectAll();}
        int n=store.getInt("preferredDisc",0);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Rechercher un artiste")
            .setView(box).setPositiveButton("Chercher",(d,i)->discFind(box.getText().toString()))
            .setNeutralButton(Discography.SOURCE[n],(d,i)->provider(box.getText().toString())).setNegativeButton("Retour",null).create();
        box.setOnEditorActionListener((v,a,e)->{dialog.dismiss();discFind(box.getText().toString());return true;});
        dialog.show();box.requestFocus();
    }
    void provider(String q){
        new AlertDialog.Builder(this).setTitle("Catalogue prioritaire").setSingleChoiceItems(Discography.SOURCE,store.getInt("preferredDisc",0),(d,i)->{
            store.edit().putInt("preferredDisc",i).apply();d.dismiss();if(q.trim().isEmpty())discSearch();else discFind(q);
        }).show();
    }
    void discFind(String value){
        String q=value.trim();
        if(q.length()==0||q.length()>100){message("Indique un nom d’artiste.");return;}
        begin("disc-artists","Artistes  /  "+q,true);screen.query=q;
        int first=store.getInt("preferredDisc",0);
        load("",()->Discography.artists(q,first));
    }
    void discDetails(Entry x){
        if(ALBUM.equals(x.type)){playlist(()->Discography.tracks(x));return;}
        begin("disc-albums","Albums  /  "+x.name,true);screen.query=x.name;
        load("disc-"+x.id.replace('/','-'),()->Discography.albums(x));
    }
    void musicHome(){
        begin("ze-home","ZeffyrMusic  /  Albums",false);
        load("top",()->catalogRows("top",""));
    }
    List<Entry> catalogRows(String kind,String term)throws Exception{return AudioCatalog.music(kind,term);}
    void zeDetails(Entry x){
        if(!x.id.matches("[1-9][0-9]{0,10}")){Toast.makeText(this,"Fiche inconnue",Toast.LENGTH_SHORT).show();return;}
        boolean album=ALBUM.equals(x.type);
        String artist=x.note.split("  ·  ",2)[0].trim();
        begin(album?"ze-album":"ze-artist",album&&!artist.isEmpty()?x.name+"  /  "+artist:x.name,true);
        screen.parent=x;
        load("ze-"+x.type+"-"+x.id,()->catalogRows(x.type,x.id));
    }
    static List<Entry> results(List<Entry> ze,List<Entry> audio,String q){
        List<Entry> all=new ArrayList<>();
        Set<String> used=new HashSet<>();
        List<Entry> clips=MusicVideo.clips(q);
        for(String type:new String[]{ARTIST,ALBUM,MusicVideo.VIDEO,SONG}){
            for(List<Entry> group:Arrays.asList(ze,clips,audio)){
                for(Entry e:group)if(e.type.equals(type)&&used.add(e.key()))all.add(e);
            }
        }
        return all;
    }
    List<Entry> youtubeRows(String q,String key)throws Exception{return VideoSearch.search(q,key);}
    void findMusic(String q){findMusic(q,false);}
    void findMusic(String q,boolean videoOnly){
        begin("search","Musique  /  "+q,true);
        Screen target=screen;
        target.query=q;
        if(videoOnly){target.filter=MusicVideo.VIDEO;buttons();}
        Set<String> copy=new LinkedHashSet<>(roots);
        boolean device=store.getBoolean("device",false)&&checkSelfPermission(AudioFiles.permission())==0;
        String api=VideoSearch.sessionKey;
        Context app=getApplicationContext();
        load("",()->{
            List<Entry> audio=Collections.emptyList(),ze=Collections.emptyList(),yt=Collections.emptyList();
            Future<List<Entry>> direct=null;
            if(!api.isEmpty())try{
                direct=VideoSearch.pool.submit(()->youtubeRows(q,api));
            }catch(RejectedExecutionException busy){target.origin="Catalogue · YouTube occupé";}
            try{audio=MusicShelf.get(app).view("search",q);}catch(Exception ignored){}
            Exception error=null;
            try{ze=catalogRows("search",q);}catch(Exception ex){error=ex;}
            if(direct!=null){
                try{
                    yt=direct.get(8,TimeUnit.SECONDS);
                    target.origin=yt.isEmpty()?"Résultats du catalogue":"YouTube et catalogue";
                }catch(Exception ex){
                    direct.cancel(true);
                    target.origin="API YouTube indisponible · Catalogue";
                }
            }
            List<Entry> merged=VideoSearch.merge(results(ze,audio,q),yt);
            if(!videoOnly&&(device||!copy.isEmpty())){
                List<Entry> local=new ArrayList<>();
                String term=LiveGuide.key(q);
                for(Entry item:AudioFiles.load(app,copy,device)){
                    if(!term.isEmpty()&&item.match.contains(term))local.add(item);
                }
                if(!local.isEmpty()){merged.addAll(0,local);target.origin="Appareil et catalogue";}
            }
            if(merged.isEmpty()&&error!=null)throw error;
            return merged;
        });
    }
    void albumVideos(){
        List<Entry> videos=new ArrayList<>();
        for(Entry x:screen.rows){
            int id=MusicVideo.match(x);
            if(id>=0)videos.add(MusicVideo.clip(id));
        }
        if(videos.isEmpty()){
            Toast.makeText(this,"Aucun clip associé à cet album.",Toast.LENGTH_SHORT).show();return;
        }
        begin("clips","Clips  /  "+screen.heading,true);paint(videos,"",0);
    }
    void albums(){browse("top","Audio CC0  /  Albums","",true);}
    void queue(){
        AudioPlayback p=AudioPlayback.current;
        if(p==null||p.item()==null||p.item().type.equals(RADIO)){
            Toast.makeText(this,"Lance un titre pour voir la file de lecture.",Toast.LENGTH_SHORT).show();return;
        }
        if(!is("queue"))begin("queue","File de lecture",true);
        paint(new ArrayList<>(p.queue),"",p.pos);
    }
    void favorites(){
        begin("stars",music?"Ma playlist":"Radios favorites",true);favoriteRows(0);
    }
    void favoriteRows(int i){
        List<Entry> rows=new ArrayList<>();
        for(Entry e:stars.values())if(music!=e.type.equals(RADIO)){
            Entry item=shelf!=null&&MusicShelf.belongs(e)?shelf.index.get(e.key()):e;
            if(item!=null)rows.add(item);
        }
        paint(rows,rows.isEmpty()?"Maintiens OK sur un élément pour le retrouver ici.":"",i);
    }
    void star(Entry x){
        if(stars.remove(x.key())==null)stars.put(x.key(),x);
        store.edit().putString("stars",encode(stars.values())).apply();
        if(is("stars"))favoriteRows(grid.getSelectedItemPosition());
        else if(is("my-lists"))savedRows();
        else ((BaseAdapter)grid.getAdapter()).notifyDataSetChanged();
        now();Toast.makeText(this,stars.containsKey(x.key())?"Ajouté aux favoris":"Retiré des favoris",Toast.LENGTH_SHORT).show();
    }
    void sleep(){
        AudioPlayback service=AudioPlayback.current;
        if(service==null||service.item()==null){Toast.makeText(this,"Lance la lecture audio pour régler la minuterie.",1).show();return;}
        int remaining=service.remaining();
        new AlertDialog.Builder(this).setTitle(remaining>0?"Arrêt dans "+remaining+" min":"Arrêt automatique")
            .setItems(new String[]{"15 minutes","30 minutes","45 minutes","60 minutes","90 minutes","Désactiver"},(dialog,i)->{
                if(service!=AudioPlayback.current)return;
                int minutes=new int[]{15,30,45,60,90,0}[i];
                service.sleep(minutes);
                Toast.makeText(this,minutes>0?"Arrêt dans "+minutes+" min":"Minuterie désactivée",0).show();
            }).show();
    }
    void createMix(boolean fromQueue){
        List<Entry> songs=new ArrayList<>();
        if(fromQueue){
            AudioPlayback p=AudioPlayback.current;
            if(p!=null&&p.seekingAllowed())songs.addAll(p.queue);
        }else for(Entry x:stars.values()){
            if(!x.type.equals(RADIO)&&(x.nativeAudio()||VideoSearch.video(x)||MusicLists.ITEM.equals(x.type)))songs.add(x);
        }
        if(songs.isEmpty()){message(fromQueue?"Lance un titre pour créer une file.":"Maintiens OK sur un morceau pour l’ajouter aux favoris.");return;}
        if(songs.size()>MusicLists.MAX){message("La liste dépasse 500 titres. Réduis la sélection.");return;}
        EditText text=new EditText(this);text.setSingleLine(true);text.setHint("Nom de la playlist");
        new AlertDialog.Builder(this).setTitle("Créer une playlist  ·  "+MusicShelf.count(songs.size(),"titre"))
            .setView(text).setPositiveButton("Enregistrer",(v,i)->{
                String name=MusicLists.label(text.getText().toString());
                saveMix(songs,name.isEmpty()?"Ma playlist":name);
            }).setNegativeButton("Retour",null).show();
    }
    void saveMix(List<Entry> songs,String name){
        MusicLists list=new MusicLists();list.id=UUID.randomUUID().toString();list.title=name;list.tracks.addAll(songs);
        Context c=getApplicationContext();
        io.execute(()->{
            try{
                list.save(c);
                runOnUiThread(()->{
                    if(isDestroyed())return;
                    Entry saved=list.reference();
                    stars.put(saved.key(),saved);
                    store.edit().putString("stars",encode(stars.values())).apply();
                    message("Playlist enregistrée  ·  "+name);
                    if(is("my-lists"))savedRows();
                });
            }catch(IOException e){runOnUiThread(()->message("Enregistrement impossible."));}
        });
    }
    void lists(){
        new AlertDialog.Builder(this).setTitle("Playlists").setItems(new String[]{
                "Coller un lien de playlist YouTube","Importer un fichier CSV, M3U, M3U8, JSON ou JSPF",
                "Playlists enregistrées","File de lecture","Créer avec la file en cours","Créer avec mes favoris",
                "Ajouter mes fichiers audio","Ajouter un dossier"},(d,i)->{
            if(i==4||i==5){createMix(i==4);return;}
            if(i==6||i==7){pick(i==7);return;}
            if(i==0){search();return;}
            if(i==1){
                Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
                try{startActivityForResult(pick,MusicLists.PICK);}
                catch(ActivityNotFoundException|SecurityException e){Toast.makeText(this,"Sélecteur de fichiers indisponible.",1).show();}
                return;
            }
            if(i==2){
                begin("my-lists","Playlists enregistrées",true);savedRows();return;
            }
            queue();
        }).show();
    }
    void savedRows(){
        List<Entry> items=new ArrayList<>();
        for(Entry item:stars.values())if(MusicLists.LIST.equals(item.type))items.add(item);
        paint(items,items.isEmpty()?"Utilise le bouton Enregistrer dans une playlist pour la retrouver ici.":"",0);
    }
    MusicLists playlistRows(MusicLists.Link link)throws Exception{return MusicLists.fetch(link);}
    void playlist(Callable<MusicLists> request){
        begin("playlist","Musique  /  Playlist",true);
        Screen target=screen;
        Context app=getApplicationContext();
        Set<String> copy=new LinkedHashSet<>(roots);
        boolean device=store.getBoolean("device",false)&&checkSelfPermission(AudioFiles.permission())==0;
        load("",()->{
            MusicLists list=request.call();
            Entry saved=list.reference();
            int focus=0;
            for(int i=0;i<list.tracks.size();i++)if(list.tracks.get(i).id.equals(list.start)){focus=i;break;}
            List<Entry> metadata=new ArrayList<>(list.tracks);
            if(device||!copy.isEmpty())list.matchLocal(AudioFiles.load(app,copy,device));
            try{list.matchLibrary(MusicShelf.get(app));}catch(Exception ignored){}
            List<Entry> playable=new ArrayList<>(list.tracks);
            Set<String> granted=new HashSet<>();
            for(UriPermission permission:app.getContentResolver().getPersistedUriPermissions())
                if(permission.isReadPermission())granted.add(permission.getUri().toString());
            for(int i=0;i<metadata.size();i++){
                Entry x=metadata.get(i);
                String savedUri=store.getString("associated/"+x.key(),"");
                if(savedUri.startsWith("content://")&&granted.contains(savedUri))playable.set(i,associated(x,savedUri));
            }
            list.tracks.clear();list.tracks.addAll(metadata);
            int select=focus;
            runOnUiThread(()->{
                if(screen!=target)return;
                target.heading=list.title;target.parent=saved;target.playlist=list;target.initial=select;
                buttons();
            });
            return playable;
        });
    }
    void exportList(){
        if(screen.playlist==null)return;
        String name=screen.heading.replaceAll("[^\\p{L}\\p{N} _.()-]","_").trim();
        if(name.isEmpty())name="Playlist";
        Intent export=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/csv").addCategory(Intent.CATEGORY_OPENABLE);
        export.putExtra(Intent.EXTRA_TITLE,name.substring(0,Math.min(96,name.length()))+".csv");
        pendingExport=screen.playlist;
        try{startActivityForResult(export,EXPORT_LIST);}
        catch(ActivityNotFoundException|SecurityException ex){
            pendingExport=null;Toast.makeText(this,"Sélecteur de fichiers indisponible.",1).show();
        }
    }
    void saveList(){
        Screen target=screen;
        if(target.playlist==null||target.saving)return;
        if(stars.containsKey(target.parent.key())){star(target.parent);buttons();return;}
        target.saving=true;
        Context app=getApplicationContext();
        io.execute(()->{
            try{
                target.playlist.save(app);
                runOnUiThread(()->{
                    target.saving=false;
                    if(isDestroyed())return;
                    if(!stars.containsKey(target.parent.key()))star(target.parent);
                    if(screen==target)buttons();
                });
            }catch(IOException e){
                runOnUiThread(()->{target.saving=false;Toast.makeText(this,"Enregistrement impossible.",1).show();});
            }
        });
    }
    void playlistPlay(){
        Entry audio=null,clip=null;
        for(Entry x:shown){
            if(x.nativeAudio()){if(audio==null)audio=x;}
            else if(clip==null&&MusicVideo.match(x)>=0)clip=x;
        }
        if(audio==null&&clip==null){Toast.makeText(this,"Aucun titre lisible dans cette sélection.",1).show();return;}
        if(clip==null||audio==null){open(audio!=null?audio:clip);return;}
        Entry a=audio,v=clip;
        new AlertDialog.Builder(this).setTitle("Lire à la suite").setItems(
            new String[]{"Titres audio","Clips vidéo"},(d,i)->open(i==0?a:v)).show();
    }
    void open(Entry x){
        if(x.id.startsWith(Discography.PREFIX)&&(x.type.equals(ARTIST)||x.type.equals(ALBUM))){discDetails(x);return;}
        if(is("queue")&&AudioPlayback.current!=null){
            AudioPlayback p=AudioPlayback.current;
            int at=grid.getSelectedItemPosition();
            if(p.queue!=null&&at>=0&&at<p.queue.size()&&p.queue.get(at)==x){p.jump(at);return;}
        }
        if(MusicLists.LIST.equals(x.type)){playlist(()->MusicLists.reopen(getApplicationContext(),x));return;}
        if(x.nativeAudio()){AudioPlayback.play(this,shown,x,shuffle&&music&&!is("queue")&&!is("playlist"));return;}
        int clip=MusicVideo.match(x);
        if(clip>=0){
            Intent request=new Intent(this,MusicVideo.class).putExtra("clip",MusicVideo.VIDEOS[clip][0]);
            if(is("playlist")){
                int[] order=new int[shown.size()];int size=0;
                for(Entry item:shown){
                    int id=MusicVideo.match(item);
                    if(!item.nativeAudio()&&id>=0){if(item==x)request.putExtra("slot",size);order[size++]=id;}
                }
                request.putExtra("order",Arrays.copyOf(order,size));
            }
            startActivity(request);return;
        }
        if(x.type.equals(ARTIST)||x.type.equals(ALBUM)){
            if(MusicShelf.belongs(x))browse(x.type,x.name,x.id,true);
            else zeDetails(x);
            return;
        }
        Entry display=VideoSearch.display(x);
        String info=VideoSearch.video(x)?"YouTube  ·  "+display.note:x.note.replace("  ·  YouTube","");
        AlertDialog.Builder message=new AlertDialog.Builder(this).setTitle(display.name).setMessage(info+"\nFiche uniquement. Ce titre ne se lit pas dans Ox.")
            .setPositiveButton("Retour",null).setNeutralButton(stars.containsKey(x.key())?"Retirer des favoris":"Ajouter aux favoris",(d,i)->star(x));
        if(is("playlist"))message.setMessage(info+"\nTu peux associer ton fichier audio à ce titre.").setNegativeButton("Associer un fichier",(d,i)->associate(x));
        message.show();
    }
    static Entry associated(Entry x,String uri){
        return new Entry(LOCAL,uri,x.name,x.note.isEmpty()?"Fichier associé":x.note+"  ·  Fichier associé","");
    }
    void associate(Entry x){
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        pendingScreen=screen;pendingSong=x;
        try{startActivityForResult(intent,ASSOCIATE);}
        catch(ActivityNotFoundException|SecurityException ex){
            pendingScreen=null;pendingSong=null;Toast.makeText(this,"Sélecteur de fichiers indisponible.",1).show();
        }
    }
    void playAll(){
        List<Entry> items=new ArrayList<>();
        for(Entry e:shown)if(!e.type.equals(RADIO)&&e.nativeAudio())items.add(e);
        if(!items.isEmpty()){
            AudioPlayback.play(this,items,items.get(shuffle?new Random().nextInt(items.size()):0),shuffle);return;
        }
        Toast.makeText(this,"Sélectionne un album ou ajoute des titres à tes favoris.",Toast.LENGTH_LONG).show();
    }
    List<String> queries(){
        List<String> q=new ArrayList<>(Arrays.asList(store.getString("history"+music,"").split("\n")));
        q.removeAll(Collections.singleton(""));return q;
    }
    void history(){
        List<String> items=queries();items.add("Effacer les recherches");
        new AlertDialog.Builder(this).setTitle("Recherches récentes").setItems(items.toArray(new String[0]),(d,i)->{
            if(i==items.size()-1)store.edit().remove("history"+music).apply();else submit(items.get(i));
        }).show();
    }
    void search(){
        EditText box=new EditText(this);box.setSingleLine();
        box.setHint(music?(is(LOCAL)?"Titre ou artiste local":is("clips")?"Artiste ou titre à rechercher":"Artiste, album, titre ou lien de playlist"):"Nom de la radio");
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(music?"Rechercher de la musique":"Rechercher une station")
            .setView(box).setPositiveButton("Chercher",(d,i)->submit(box.getText().toString()))
            .setNeutralButton("Historique",(d,i)->history()).setNegativeButton("Retour",null).create();
        box.setOnEditorActionListener((v,a,e)->{dialog.dismiss();submit(box.getText().toString());return true;});
        dialog.show();box.requestFocus();
    }
    void submit(String value){
        if(music){
            MusicLists.Link link=MusicLists.Link.parse(value);
            if(!link.list.isEmpty()){playlist(()->playlistRows(link));return;}
            if(value.trim().matches("(?i)https?://.*")){
                Toast.makeText(this,"Utilise un lien de playlist YouTube avec le paramètre list.",1).show();return;
            }
        }
        String q=value.trim().replaceAll("\\s+"," ");if(q.isEmpty()||q.length()>100)return;
        List<String> list=queries();list.remove(q);list.add(0,q);
        store.edit().putString("history"+music,TextUtils.join("\n",list.subList(0,Math.min(list.size(),16)))).apply();
        if(!music){radio("world",q);return;}
        if(is("clips")||(is("search")&&MusicVideo.VIDEO.equals(screen.filter))){findMusic(q,true);return;}
        if(is(LOCAL)||is("filtered")){
            List<Entry> result=new ArrayList<>();
            String phrase=LiveGuide.key(q);
            Screen collection=screen;
            if(is("filtered"))for(Screen saved:trail)if(saved.kind.equals(LOCAL)){collection=saved;break;}
            for(Entry x:collection.rows)if(x.match.contains(phrase))result.add(x);
            begin("filtered","Local  /  "+q,true);paint(result,"",0);return;
        }
        findMusic(q);
    }
    void youtubeSettings(){
        EditText key=new EditText(this);
        key.setSingleLine(true);key.setHint("Clé YouTube Data API v3");
        key.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setSaveEnabled(false);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Recherche YouTube")
            .setMessage((VideoSearch.sessionKey.isEmpty()?"Vidéos référencées par ZeffyrMusic.":"Recherche YouTube activée pour cette session.")+
                "\nUne clé facultative permet de rechercher directement sur YouTube. Elle reste en mémoire jusqu’à la fermeture du processus. Elle ne modifie pas les droits de lecture.")
            .setView(key).setPositiveButton("Activer",null).setNeutralButton("Désactiver",(d,i)->setYoutubeKey(""))
            .setNegativeButton("Retour",null).create();
        dialog.show();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String value=key.getText().toString().trim();
            if(!VideoSearch.validKey(value)){key.setError("Format de clé incorrect");return;}
            key.setText("");dialog.dismiss();setYoutubeKey(value);
        });
    }
    void setYoutubeKey(String value){
        VideoSearch.sessionKey=value;
        if(is("search"))findMusic(screen.query,MusicVideo.VIDEO.equals(screen.filter));
    }
    void menu(){
        if(is("queue")&&grid.getSelectedItemPosition()>=0&&grid.getSelectedItemPosition()<shown.size()){
            int at=grid.getSelectedItemPosition();editQueue(shown.get(at),at);return;
        }
        if(is("playlist")&&screen.playlist!=null){
            new AlertDialog.Builder(this).setTitle("Options de la playlist").setItems(
                new String[]{screen.unique?"Afficher les doublons":"Masquer les doublons","Exporter la playlist en CSV","Toutes les playlists","Arrêt automatique","Arrêter la lecture"},(d,i)->{
                    if(i==0){screen.unique=!screen.unique;paint(screen.rows,"",0);}
                    else if(i==1)exportList();else if(i==2)lists();else if(i==3)sleep();else AudioPlayback.stopAudio(this);
                }).show();
            return;
        }
        String[] items=music?new String[]{"Tous les résultats","Titres","Artistes","Albums et playlists","Clips YouTube","Recherches récentes","Ajouter des fichiers","Ajouter un dossier","Musique de l’appareil","Recherche YouTube · clé facultative","Arrêt automatique","Arrêter la lecture"}:
            new String[]{"Recherches récentes","Radios françaises","Radios du monde","Haute fidélité","Arrêt automatique","Arrêter la lecture"};
        new AlertDialog.Builder(this).setTitle("Options audio").setItems(items,(d,i)->{
            if(i==items.length-2){sleep();return;}
            if(i==items.length-1){AudioPlayback.stopAudio(this);return;}
            if(!music){if(i==0)history();else radio(new String[]{"","fr","world","flac"}[i],"");return;}
            if(i==9){youtubeSettings();return;}
            if(i<=4){
                if(is("search")){filterResults(new String[]{"",SONG,ARTIST,ALBUM,MusicVideo.VIDEO}[i]);return;}
                if(i==4&&!is("search")){videos("",true);return;}
                if(is("clips")){videos("",true);return;}
                screen.filter=new String[]{"",SONG,ARTIST,ALBUM,MusicVideo.VIDEO}[i];paint(screen.rows,"",0);
                if(shown.isEmpty())detail.setText("Rien dans ce filtre. Choisis Tous les résultats dans Options.");
            }
            else if(i==5)history();else if(i==8)device();else pick(i==7);
        }).show();
    }
    void device(){
        if(checkSelfPermission(AudioFiles.permission())!=0)requestPermissions(new String[]{AudioFiles.permission()},AudioFiles.READ);
        else{store.edit().putBoolean("device",true).apply();local();}
    }
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] grants){
        super.onRequestPermissionsResult(code,names,grants);
        if(code!=AudioFiles.READ)return;
        if(grants.length>0&&grants[0]==0){store.edit().putBoolean("device",true).apply();local();}
        else Toast.makeText(this,"Accès refusé. Tu peux choisir des fichiers dans Options.",1).show();
    }
    void local(){
        boolean allowed=store.getBoolean("device",false)&&checkSelfPermission(AudioFiles.permission())==0;
        if(!allowed&&roots.isEmpty()){
            new AlertDialog.Builder(this).setTitle("Ma musique").setItems(new String[]{"Musique de l’appareil","Choisir des fichiers","Choisir un dossier"},(d,i)->{
                if(i==0)device();else pick(i==2);
            }).show();return;
        }
        Set<String> copy=new LinkedHashSet<>(roots);
        Context app=getApplicationContext();
        begin(LOCAL,"Ma musique  /  Appareil",false);
        load("",()->AudioFiles.load(app,copy,allowed));
    }
    void pick(boolean folder){
        Intent i=new Intent(folder?Intent.ACTION_OPEN_DOCUMENT_TREE:Intent.ACTION_OPEN_DOCUMENT);
        if(!folder)i.setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try{startActivityForResult(i,folder?AudioFiles.FOLDER:AudioFiles.PICK);}
        catch(ActivityNotFoundException|SecurityException ex){Toast.makeText(this,"Sélecteur indisponible. Essaie Musique de l’appareil.",1).show();}
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code==AudioRoom.CAPTION){
            String key=wordKey;wordKey=null;
            if(result==RESULT_OK&&data!=null)readWords(data.getData(),key);
            return;
        }
        if(code==EXPORT_LIST){
            MusicLists list=pendingExport;pendingExport=null;
            Uri file=data==null?null:data.getData();
            if(result!=RESULT_OK||list==null||file==null||!"content".equals(file.getScheme()))return;
            Context app=getApplicationContext();
            io.execute(()->{
                try(OutputStream out=app.getContentResolver().openOutputStream(file,"wt")){
                    if(out==null)throw new IOException();
                    out.write(list.csv().getBytes("UTF-8"));
                }catch(IOException|RuntimeException e){
                    runOnUiThread(()->Toast.makeText(app,"Export impossible.",1).show());return;
                }
                runOnUiThread(()->Toast.makeText(app,"Playlist exportée en CSV.",0).show());
            });
            return;
        }
        if(code==ASSOCIATE){
            Entry x=pendingSong;Screen target=pendingScreen;
            pendingSong=null;pendingScreen=null;
            Uri file=data==null?null:data.getData();
            if(result!=RESULT_OK||target!=screen||x==null||file==null||!"content".equals(file.getScheme()))return;
            int at=screen.rows.indexOf(x);if(at<0)return;
            try{
                getContentResolver().takePersistableUriPermission(file,Intent.FLAG_GRANT_READ_URI_PERMISSION);
                store.edit().putString("associated/"+x.key(),file.toString()).apply();
            }catch(SecurityException ex){Toast.makeText(this,"Fichier associé pour cette session.",1).show();}
            for(int i=0;i<screen.rows.size();i++)if(screen.rows.get(i).key().equals(x.key()))
                screen.rows.set(i,associated(x,file.toString()));
            screen.filter="";buttons();paint(screen.rows,"",at);
            return;
        }
        if(code==MusicLists.PICK){
            if(result==RESULT_OK&&data!=null&&data.getData()!=null){
                Uri file=data.getData();
                playlist(()->MusicLists.readFile(getApplicationContext(),file));
            }
            return;
        }
        if(result!=RESULT_OK||data==null||!(code==AudioFiles.FOLDER||code==AudioFiles.PICK))return;
        ClipData clip=data.getClipData();
        for(int i=0;i<(clip==null?1:Math.min(500,clip.getItemCount()));i++){
            Uri path=clip==null?data.getData():clip.getItemAt(i).getUri();
            if(path==null||!"content".equals(path.getScheme()))continue;
            try{getContentResolver().takePersistableUriPermission(path,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(SecurityException ignored){}
            roots.add((code==AudioFiles.FOLDER?"d":"f")+path.toString());
        }
        store.edit().putStringSet("roots",new HashSet<>(roots)).apply();local();
    }
    final class Cards extends BaseAdapter {
        public int getCount(){return shown.size();}
        public Entry getItem(int i){return shown.get(i);}
        public long getItemId(int i){return i;}
        public View getView(int i,View old,ViewGroup parent){
            Card v=old==null?new Card():(Card)old;v.bind(getItem(i),i);return v;
        }
    }
    void requestVideoInfo(Entry x,Runnable update){
        VideoSearch.requestDetails(x,update);
    }
    final class Card extends LinearLayout {
        final TextView label,sub,star,source;
        String bound="";
        final FrameLayout logo=new FrameLayout(AudioDesk.this);
        final ImageView img=new ImageView(AudioDesk.this);
        final TextView badge=text("",13,PAPER,true);
        Card(){
            super(AudioDesk.this);setGravity(Gravity.CENTER_VERTICAL);setBackground(shapeFor(false,true));
            setPadding(dp(9),dp(6),dp(9),dp(6));setLayoutParams(new AbsListView.LayoutParams(-1,dp(72+scale*2)));
            addView(logo,dp(46),dp(46));logo.setClipToOutline(true);
            badge.setGravity(Gravity.CENTER);logo.addView(badge,-1,-1);img.setScaleType(ImageView.ScaleType.FIT_CENTER);logo.addView(img,-1,-1);
            LinearLayout lines=col();lines.setGravity(Gravity.CENTER_VERTICAL);addWeighted(this,lines,1,-1);
            label=text("",15,PAPER,true);label.setMarqueeRepeatLimit(-1);
            sub=text("",12,MUTED,false);
            source=text("",11,MUTED,true);
            lines.addView(label,-1,-2);lines.addView(sub,-1,-2);lines.addView(source,-1,-2);
            star=text("",17,0xffffcf76,true);star.setGravity(Gravity.CENTER);addView(star,dp(22),-1);
        }
        @Override public void setSelected(boolean selected){
            super.setSelected(selected);
            if(label!=null)label.setEllipsize(selected?TextUtils.TruncateAt.MARQUEE:TextUtils.TruncateAt.END);
        }
        void videoText(Entry x){
            if(!bound.equals(x.key()))return;
            Entry display=VideoSearch.display(x);
            label.setText(display.name);sub.setText(display.note.replace("  ·  YouTube",""));
            boolean ok=MusicVideo.index(x.id)>=0;
            source.setText(ok?"▶  YouTube  ·  Lire dans Ox":"YouTube  ·  Fiche seule");
            source.setTextColor(ok?accent:0xffced7e5);
            setContentDescription(display.name+", "+sub.getText()+", "+source.getText()+(stars.containsKey(x.key())?", favori":""));
        }
        void bind(Entry x,int position){
            bound=x.key();
            boolean video=VideoSearch.video(x);
            source.setVisibility(video?VISIBLE:GONE);
            logo.getLayoutParams().width=dp(video?78:46);
            boolean direct=MusicShelf.belongs(x)||video,song=x.type.equals(SONG)&&direct;
            boolean selected=music&&active()!=null&&active().key().equals(x.key());
            label.setText((selected?"▶  ":"")+x.name);label.setTextColor(selected?accent:PAPER);
            boolean zeSong=x.type.equals(SONG)&&!direct;
            boolean hasClip=music&&(zeSong||MusicVideo.VIDEO.equals(x.type))&&MusicVideo.match(x)>=0;
            String line=zeSong?x.note.replace("  ·  YouTube",""):x.note;
            if(is("recap"))line=MusicShelf.count(store.getInt("plays/"+x.key(),1),"écoute")+"  ·  "+line;
            if(MusicLists.ITEM.equals(x.type))line="Fiche seule  ·  "+line;
            if(is("playlist")&&x.nativeAudio())line="▶  "+line;
            if(zeSong)line=(hasClip?"▶ YouTube":"Fiche")+"  ·  "+line;
            if(hasClip&&!zeSong)line="▶  "+line;
            sub.setText(line);sub.setTextColor(hasClip?accent:MUTED);
            boolean fav=stars.containsKey(x.key());
            star.setText(fav?"★":"");star.setVisibility(fav?VISIBLE:GONE);
            logo.setBackground(shape(x.type.equals(RADIO)?0xff23505e:x.type.equals(LOCAL)?0xff24544b:0xff504079,0));
            img.setImageDrawable(null);img.setTag(x.key());
            if(is("playlist")||(song&&is(ALBUM))||(zeSong&&zeAlbum())){
                badge.setText(Integer.toString(position+1));logo.setBackground(shape(selected?0xff267163:0xff263c55,0));
            }else if(!x.art.isEmpty()){
                LiveGuide.Station s=new LiveGuide.Station("ZZ",x.name,"audio/"+(direct?x.art:x.key()),0,"Musique");
                s.logo(x.art);LiveLogos.bind(img,badge,s);
            }else if(x.type.equals(RADIO)){
                String mark=LiveLogos.initials(new LiveGuide.Station("ZZ",x.name,"audio/"+(direct?x.art:x.key()),0,"Musique"));
                badge.setText(mark);int[] colors={0xff23505e,0xff664462,0xff32447a,0xff605041,0xff543e74,0xff205c51};
                logo.setBackground(shape(colors[Math.floorMod(x.key().hashCode(),colors.length)],0));
            }else badge.setText(x.type.equals(ARTIST)?"A":x.type.equals(ALBUM)?"♫":"♪");
            setContentDescription(x.name+", "+line+(fav?", favori":""));
            if(video){
                videoText(x);
                if(is("playlist"))return;
                requestVideoInfo(x,()->videoText(x));
            }
        }
    }

    // ---- Ox Music : état de lecture partagé avec la webview (barre persistante) ----
    static String stateJson(){
        AudioPlayback p=AudioPlayback.current;
        if(p==null||p.item()==null)return "{}";
        Entry x=p.item();
        long pos=0,dur=0;
        try{
            if(p.player!=null){pos=p.player.getCurrentPosition();dur=p.player.getDuration();}
        }catch(RuntimeException ignored){}
        boolean radio=RADIO.equals(x.type);
        String title=jsonText(x.name),note=jsonText(x.note),key=jsonText(x.key());
        return "{\"title\":\""+title+"\",\"note\":\""+note+"\",\"key\":\""+key+"\","+
            "\"playing\":"+p.playing()+",\"radio\":"+radio+",\"pos\":"+Math.max(0,pos)+
            ",\"dur\":"+(dur>0?dur:0)+",\"index\":"+(p.pos+1)+",\"total\":"+(p.queue==null?0:p.queue.size())+"}";
    }
    static String jsonText(String value){
        if(value==null)return "";
        StringBuilder out=new StringBuilder(value.length()+8);
        for(int i=0;i<value.length()&&out.length()<400;i++){
            char c=value.charAt(i);
            if(c=='"'||c=='\\')out.append('\\').append(c);
            else if(c=='\n'||c=='\r'||c=='\t')out.append(' ');
            else if(c<32)continue;
            else out.append(c);
        }
        return out.toString();
    }
    static void control(String action){
        AudioPlayback p=AudioPlayback.current;
        if(p==null||p.item()==null)return;
        if("toggle".equals(action))p.toggle();
        else if("next".equals(action))p.skip(1);
        else if("prev".equals(action))p.skip(-1);
        else if("stop".equals(action))p.end();
    }
}
