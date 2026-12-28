package fr.ox.v2;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Les adresses de listes et les liens ne sont mémorisés que sur action explicite. */
public final class Library extends OxPage {
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    Future<?> task;
    int request,limit;
    EditText address,search;
    TextView status,count;
    LinearLayout results;
    ArrayList<Streams.Entry> entries=new ArrayList<>(),matches=new ArrayList<>();
    String category="";
    Playback playback;
    SharedPreferences data;
    boolean foreground;
    static final int PICK_VIDEO=101,PICK_LIST=102;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        data=getSharedPreferences("ox_v2_library",MODE_PRIVATE);
        render(-1);
    }
    void message(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    EditText field(String hint){
        EditText t=new EditText(this);
        t.setSingleLine(true);t.setHint(hint);t.setTextColor(PAPER);t.setHintTextColor(MUTED);
        t.setTextSize(15+scale);t.setPadding(dp(16),dp(15),dp(16),dp(15));
        t.setBackground(shape(0xff111a28,0xff29384c));
        t.setOnFocusChangeListener((v,f)->v.setBackground(shape(0xff111a28,f?accent:0xff29384c)));
        t.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4096)});
        t.setSaveEnabled(false);
        if(Build.VERSION.SDK_INT>=26)t.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        add(t,12);return t;
    }
    @Override void render(int focus){
        page.removeAllViews();updateStyle();
        row("‹  Accueil","OX  /  V2",false,v->finish());
        add(label("Mon lecteur",28,PAPER,true),20);
        add(label("Choisis un fichier ou colle une adresse HTTPS. Les formats disponibles dépendent de ton appareil.",14,MUTED,false),5);
        row("Ouvrir une vidéo","Appareil  ›",true,v->pick(PICK_VIDEO));
        row("Importer une liste M3U","Fichier  ›",false,v->pick(PICK_LIST));
        heading("FLUX ET LISTES");
        address=field("https://…");
        address.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        address.setOnEditorActionListener((v,j,e)->{openLink(false);return true;});
        row("Lire le flux","MP4 • HLS  ›",false,v->openLink(false));
        row("Charger la liste","M3U  ›",false,v->openLink(true));
        row("Enregistrer ce lien","☆",false,v->{
            String url=address.getText().toString().trim();
            if(!Streams.allowed(url)){status.setText("Adresse HTTPS invalide.");return;}
            new AlertDialog.Builder(this).setTitle("Type de favori")
                .setItems(new String[]{"Vidéo ou direct","Liste M3U"},(d,j)->saveFavorite(new Streams.Entry(Streams.name(url),url,""),j==1)).show();
        });
        row("Mes favoris",favorites().length()+" lien(s)  ›",false,v->listFavorites()).getChildAt(1).setTag("favorites");
        row("Options de lecture","Réglages  ›",false,v->settings());
        status=label("Les liens enregistrés peuvent contenir des identifiants. Ils restent dans le stockage de cette application.",13,MUTED,false);
        add(status,14);
        search=field("Nom ou catégorie");
        search.setVisibility(View.GONE);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){filter();}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
        });
        count=label("",15,accent,true);add(count,8);
        results=new LinearLayout(this);results.setOrientation(LinearLayout.VERTICAL);add(results,0);
        if(!entries.isEmpty()){search.setVisibility(View.VISIBLE);filter();}
    }
    void settings(){
        String[] options={"Reprendre les vidéos","Enchaîner la liste","Répéter la vidéo","Démarrer en sourdine","Paysage pendant la lecture"};
        String[] keys={"resume","auto","loop","mute","landscape"};
        boolean[] current=new boolean[keys.length];
        for(int i=0;i<keys.length;i++)current[i]=data.getBoolean(keys[i],i==0);
        new AlertDialog.Builder(this).setTitle("Options de lecture").setMultiChoiceItems(options,current,(d,i,on)->{
            current[i]=on;
            if(on&&(i==1||i==2)){
                current[3-i]=false;((AlertDialog)d).getListView().setItemChecked(3-i,false);
            }
        }).setPositiveButton("Enregistrer",(d,i)->{
            SharedPreferences.Editor e=data.edit();
            for(int j=0;j<keys.length;j++)e.putBoolean(keys[j],current[j]);
            e.apply();
        }).setNegativeButton("Annuler",null).setNeutralButton("Effacer les reprises",(d,i)->
            new AlertDialog.Builder(this).setTitle("Effacer les positions du lecteur ?")
              .setPositiveButton("Effacer",(a,b)->getSharedPreferences("ox_v2_bookmarks",MODE_PRIVATE).edit().clear().apply())
              .setNegativeButton("Annuler",null).show()).show();
    }
    JSONArray favorites(){
        try{return new JSONArray(data.getString("stars","[]"));}catch(Exception e){return new JSONArray();}
    }
    void store(JSONArray list){
        data.edit().putString("stars",list.toString()).apply();
        View old=page.findViewWithTag("favorites");
        if(old instanceof TextView)((TextView)old).setText(list.length()+" lien(s)  ›");
    }
    void saveFavorite(Streams.Entry entry,boolean playlist){
        if(!Streams.allowed(entry.url)){message("Seuls les liens HTTPS peuvent être enregistrés.");return;}
        EditText name=new EditText(this);name.setSingleLine();name.setText(entry.title);name.selectAll();
        new AlertDialog.Builder(this).setTitle("Nom du favori")
            .setMessage("L’adresse complète sera enregistrée sur cet appareil.").setView(name)
            .setNegativeButton("Annuler",null).setPositiveButton("Ajouter",(d,i)->{
                try{
                    JSONArray list=favorites();
                    for(int j=list.length()-1;j>=0;j--)
                        if(entry.url.equals(list.getJSONObject(j).getString("url")))list.remove(j);
                    if(list.length()>=250){message("Limite de 250 favoris atteinte.");return;}
                    String value=Streams.shorten(name.getText().toString(),80);
                    list.put(new JSONObject().put("url",entry.url).put("list",playlist).put("title",value.isEmpty()?entry.title:value));
                    store(list);message("Favori enregistré");
                }catch(JSONException bad){message("Ajout impossible");}
            }).show();
    }
    void listFavorites(){
        JSONArray list=favorites();
        if(list.length()==0){message("Aucun favori enregistré");return;}
        String[] names=new String[list.length()];
        for(int i=0;i<names.length;i++){
            JSONObject item=list.optJSONObject(i);
            names[i]=(item.optBoolean("list")?"Liste   /   ":"")+item.optString("title");
        }
        new AlertDialog.Builder(this).setTitle("Mes favoris").setItems(names,(d,i)->{
            JSONObject item=list.optJSONObject(i);
            boolean playlist=item.optBoolean("list");
            Streams.Entry entry=new Streams.Entry(item.optString("title"),item.optString("url"),"");
            new AlertDialog.Builder(this).setTitle(entry.title)
            .setItems(new String[]{playlist?"Charger":"Lire","Renommer","Retirer des favoris"},(box,k)->{
                if(k==0){
                    if(playlist)load(entry.url,null);
                    else begin(Collections.singletonList(entry),0);
                }else if(k==1)saveFavorite(entry,playlist);
                else{list.remove(i);store(list);message("Favori retiré");}
            }).show();
        }).show();
    }
    void openLink(boolean playlist){
        String url=address.getText().toString().trim();
        if(!Streams.allowed(url)){status.setText("Saisis une adresse HTTPS valide.");return;}
        if(playlist)load(url,null);
        else begin(Collections.singletonList(new Streams.Entry(Streams.name(url),url,"")),0);
    }
    void pick(int code){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(code==PICK_VIDEO?"video/*":"*/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{startActivityForResult(i,code);}
        catch(ActivityNotFoundException e){message("Sélecteur de fichiers indisponible sur cet appareil.");}
    }
    @Override protected void onActivityResult(int code,int result,Intent intent){
        super.onActivityResult(code,result,intent);
        if(result!=RESULT_OK||intent==null||intent.getData()==null)return;
        Uri uri=intent.getData();
        if(!"content".equals(uri.getScheme())){message("Fichier inaccessible");return;}
        if(code==PICK_VIDEO)begin(Collections.singletonList(new Streams.Entry("Vidéo locale",uri.toString(),"")),0);
        else if(code==PICK_LIST)load("",uri);
    }
    void load(String url,Uri file){
        int ticket=++request;
        if(task!=null)task.cancel(true);
        status.setText("Chargement de la liste…");
        task=worker.submit(()->{
            try{
                ArrayList<Streams.Entry> list;
                if(file==null)list=Streams.load(url);
                else try(InputStream in=getContentResolver().openInputStream(file)){list=Streams.parse(in,"");}
                if(list.isEmpty())throw new IOException();
                runOnUiThread(()->{
                    if(ticket!=request||isDestroyed())return;
                    entries=list;category="";
                    status.setText(list.size()+" flux HTTPS chargés"+(list.size()==Streams.LIMIT?" • limite atteinte":""));
                    search.setVisibility(View.VISIBLE);search.setText("");filter();
                    if(playback==null)search.requestFocus();
                });
            }catch(Exception e){
                runOnUiThread(()->{
                    if(ticket==request&&!isDestroyed())status.setText("Liste inaccessible, trop volumineuse (4 Mo) ou sans flux HTTPS.");
                });
            }
        });
    }
    void filter(){
        matches.clear();
        String q=search.getText().toString().trim();
        for(Streams.Entry e:entries)
            if((category.isEmpty()||category.equals(e.group))&&e.matches(q))matches.add(e);
        results.removeAllViews();limit=0;
        count.setText(matches.size()+" résultat(s)"+(category.isEmpty()?"":"   /   "+category));
        LinearLayout root=page;
        try{
            page=results;
            row("Catégories","Filtrer  ›",false,v->{
                TreeSet<String> groups=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                for(Streams.Entry e:entries)if(!e.group.isEmpty())groups.add(e.group);
                ArrayList<String> names=new ArrayList<>(groups);names.add(0,"Toutes");
                new AlertDialog.Builder(this).setTitle("Catégorie").setItems(names.toArray(new String[0]),(d,j)->{
                    category=j==0?"":names.get(j);filter();
                }).show();
            });
        }finally{page=root;}
        more();
    }
    void more(){
        LinearLayout root=page;
        try{
            page=results;
            int stop=Math.min(limit+40,matches.size());
            for(;limit<stop;limit++){
                int index=limit;Streams.Entry e=matches.get(index);
                LinearLayout r=row((index+1)+"   "+e.title,"",false,v->begin(matches,index));
                r.removeViewAt(1);
                TextView star=label("☆",24,accent,true);
                star.setContentDescription("Ajouter aux favoris "+e.title);star.setPadding(dp(12),0,dp(8),0);
                star.setMinimumHeight(dp(44));star.setFocusable(true);
                star.setOnFocusChangeListener((v,f)->v.setBackgroundColor(f?0xff455875:Color.TRANSPARENT));
                star.setOnClickListener(v->saveFavorite(e,false));r.addView(star);
                r.setOnLongClickListener(v->{saveFavorite(e,false);return true;});
            }
            if(limit<matches.size())row("Voir la suite","›",false,v->{results.removeView(v);more();});
        }finally{page=root;}
    }
    void begin(List<Streams.Entry> queue,int offset){
        if(playback!=null||queue.isEmpty())return;
        playback=new Playback(this,new ArrayList<>(queue));
        playback.start(offset);
    }
    void closePlayer(){
        if(playback==null)return;
        Playback old=playback;playback=null;old.release();
        scroll.setVisibility(View.VISIBLE);scroll.requestFocus();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        return (playback!=null&&playback.key(e))||super.dispatchKeyEvent(e);
    }
    @Override public void onBackPressed(){if(playback!=null)closePlayer();else super.onBackPressed();}
    @Override protected void onPause(){foreground=false;if(playback!=null)playback.pause();super.onPause();}
    @Override protected void onResume(){super.onResume();foreground=true;}
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);updateStyle();}
    @Override protected void onDestroy(){
        ++request;
        if(playback!=null)playback.release();
        worker.shutdownNow();super.onDestroy();
    }
}
