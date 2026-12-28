package fr.ox.v2;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import static fr.ox.v2.LiveGuide.*;

/** Guide TV. Les pays, les catégories et les chaînes ont chacun leur propre navigation. */
public final class LiveTV extends OxPage {
    final List<Station> shown=new ArrayList<>();
    final List<String> codes=new ArrayList<>(),navigation=new ArrayList<>();
    final Map<String,Integer> counts=new HashMap<>();
    final Set<String> stars=new HashSet<>();
    Map<String,Integer> folders=Collections.emptyMap();
    String code="FR",folder="",query="",returnCode="FR",returnFolder="",returnStation;
    boolean saved,wide,shortScreen;
    int group=LiveGroups.MAIN,columns,sideWidth;
    List<Station> data;
    FrameLayout shell;
    GridView channels;
    ListView sidebar;
    TextView title,status,category,country,find,favourites,total,position,detail;
    LivePlayer player;
    SharedPreferences favouritesStore;
    static final int PANEL=0xff151f30,EDGE=0xff29374b;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        favouritesStore=getSharedPreferences("ox.live",MODE_PRIVATE);
        for(String id:favouritesStore.getStringSet("saved",Collections.emptySet()))stars.add(LiveBackups.id(id));
        if(getIntent().getBooleanExtra("sport",false)){folder="Sport";code="";}
        if(b!=null){
            code=b.getString("code","FR");folder=b.getString("folder","");query=b.getString("query","");
            saved=b.getBoolean("saved");group=b.getInt("tv_group",LiveGroups.MAIN);
            returnCode=b.getString("returnCode","FR");returnFolder=b.getString("returnFolder","");
            returnStation=b.getString("returnStation");
        }
        render(b==null?0:b.getInt("focus",0));
    }
    @Override protected void onStart(){
        super.onStart();LiveStore.current=new java.lang.ref.WeakReference<>(this);changed();
    }
    @Override protected void onStop(){
        if(LiveStore.current.get()==this)LiveStore.current.clear();
        closePlayer();super.onStop();
    }
    @Override protected void onPause(){if(player!=null)player.pause();super.onPause();}
    @Override protected void onDestroy(){closePlayer();super.onDestroy();}
    @Override public void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);b.putString("folder",folder);b.putString("code",code);
        b.putString("query",query);b.putBoolean("saved",saved);b.putInt("tv_group",group);
        b.putString("returnCode",returnCode);b.putString("returnFolder",returnFolder);b.putString("returnStation",returnStation);
        b.putInt("focus",channels.getSelectedItemPosition());
    }
    @Override public void onConfigurationChanged(Configuration c){
        super.onConfigurationChanged(c);
        if(player==null)render(channels.getSelectedItemPosition());
    }
    boolean overlay(){return saved||!query.isEmpty();}
    @Override public void onBackPressed(){
        if(player!=null){closePlayer();return;}
        if(overlay()){restoreSelection();return;}
        if(!folder.isEmpty()||group!=LiveGroups.MAIN){
            int previous=navigation.indexOf(folder);
            setFolder("");filter(null);
            if(sidebar!=null){sidebar.requestFocus();sidebar.setSelection(Math.max(0,previous));}
            else category.requestFocus();
            return;
        }
        super.onBackPressed();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(player!=null&&player.key(e))return true;
        if(player==null){
            int key=e.getKeyCode();
            if(key==KeyEvent.KEYCODE_MENU||key==KeyEvent.KEYCODE_SEARCH){
                if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0){
                    if(key==KeyEvent.KEYCODE_SEARCH)search();else options();
                }
                return true;
            }
            boolean next=key==KeyEvent.KEYCODE_MEDIA_FAST_FORWARD||key==KeyEvent.KEYCODE_PAGE_DOWN||key==KeyEvent.KEYCODE_CHANNEL_DOWN;
            boolean prev=key==KeyEvent.KEYCODE_MEDIA_REWIND||key==KeyEvent.KEYCODE_PAGE_UP||key==KeyEvent.KEYCODE_CHANNEL_UP;
            if((next||prev)&&!shown.isEmpty()){
                if(e.getAction()==KeyEvent.ACTION_DOWN){
                    int rows=Math.max(1,channels.getHeight()/Math.max(1,tileHeight()+dp(10)));
                    int index=Math.max(0,channels.getSelectedItemPosition());
                    channels.requestFocus();
                    channels.setSelection(Math.max(0,Math.min(shown.size()-1,index+(next?1:-1)*rows*columns)));
                }
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }
    TextView single(String text,int size,int color,boolean bold){
        TextView t=label(text,size,color,bold);
        t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);return t;
    }
    GradientDrawable panel(int color,int border,int radius){
        GradientDrawable g=shape(color,border);g.setCornerRadius(dp(radius));return g;
    }
    StateListDrawable card(boolean bright){
        StateListDrawable s=new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed},panel(0xff28605d,PAPER,10));
        s.addState(new int[]{android.R.attr.state_focused},panel(0xff273b4d,accent,10));
        s.addState(new int[]{android.R.attr.state_selected},panel(0xff243d47,accent,10));
        s.addState(new int[]{},panel(bright?0xff1a363c:PANEL,0,10));
        return s;
    }
    TextView button(LinearLayout parent,String text,Runnable run,float weight){
        TextView t=single(text,wide?14:13,PAPER,true);
        t.setId(View.generateViewId());t.setFocusable(true);t.setGravity(Gravity.CENTER);t.setBackground(card(false));
        t.setOnClickListener(v->run.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(44),weight);
        lp.setMarginEnd(dp(5));parent.addView(t,lp);return t;
    }
    TextView action(LinearLayout parent,String text,int glyph,Runnable run,float weight){
        TextView t=button(parent,text,run,weight);
        t.setPadding(dp(7),0,dp(7),0);t.setTextSize((wide?14:12)+Math.min(scale,2));
        if(glyph>=0){
            t.setCompoundDrawablePadding(dp(6));
            t.setCompoundDrawables(new GuideIcon(glyph,PAPER,dp(17)),null,
                glyph==GuideIcon.WORLD?new GuideIcon(GuideIcon.DOWN,MUTED,dp(14)):null,null);
        }
        return t;
    }
    LinearLayout line(){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);return row;
    }
    LinearLayout column(){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);return box;
    }
    TextView caption(String text){
        TextView t=single(text,11,MUTED,true);t.setLetterSpacing(.10f);return t;
    }
    static String count(int n){return String.format(Locale.FRANCE,"%,d",n);}
    int tileHeight(){return dp((shortScreen?101:wide?119:114)+scale*2);}
    @Override void render(int focus){
        Configuration conf=getResources().getConfiguration();
        wide=conf.screenWidthDp>=670;shortScreen=conf.screenHeightDp<480;
        int pad=wide?22:10;
        sideWidth=wide?Math.min(226,Math.max(174,conf.screenWidthDp/5+scale*4)):0;
        int room=conf.screenWidthDp-2*pad-(wide?sideWidth+16:0);
        columns=Math.max(1,Math.min(6,(room+10)/((wide?(shortScreen?154:168):145)+scale*3)));
        shell=new FrameLayout(this);shell.setFitsSystemWindows(true);
        shell.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff111e30,INK,0xff0c1726}));
        LinearLayout pane=column();pane.setPadding(dp(pad),dp(wide?12:6),dp(pad),dp(6));shell.addView(pane,-1,-1);
        LinearLayout header=line();pane.addView(header,-1,dp(wide?52:46));
        ImageView mark=new ImageView(this);mark.setImageResource(fr.oxstream.R.drawable.icon);
        header.addView(mark,dp(wide?54:39),dp(wide?54:39));
        TextView brand=single("Direct",wide?21:16,PAPER,true);
        brand.setPadding(dp(3),0,0,0);
        header.addView(brand,new LinearLayout.LayoutParams(0,-1,wide?1.12f:1.04f));
        country=action(header,"France",wide?GuideIcon.WORLD:-1,this::pickCountry,wide?1.75f:1.15f);
        country.setContentDescription("Choisir le pays");
        LinearLayout tools=wide?header:line();
        if(!wide)pane.addView(tools,-1,dp(48));
        category=wide?null:action(tools,"Catégories",-1,this::pickGenre,1.3f);
        find=action(tools,wide?"Rechercher":"Recherche",wide?GuideIcon.SEARCH:-1,this::search,1.32f);
        favourites=action(tools,"Favoris",wide?GuideIcon.STAR:-1,this::toggleSaved,1.06f);
        TextView bowd=action(header,"BowdTV",-1,()->BowdGuide.choose(this),.92f);
        bowd.setContentDescription("Guide BowdTV");
        TextView menu=action(header,"",GuideIcon.MENU,this::options,.44f);
        menu.setContentDescription("Options");
        menu.setGravity(Gravity.CENTER_HORIZONTAL);
        menu.setCompoundDrawables(null,new GuideIcon(GuideIcon.MENU,PAPER,dp(22)),null,null);
        menu.setPadding(0,dp(11),0,0);
        LinearLayout body=line();pane.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        sidebar=null;
        if(wide){
            LinearLayout side=column();LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(dp(sideWidth),-1);
            left.setMarginEnd(dp(16));body.addView(side,left);
            TextView t=caption("PARCOURIR");t.setPadding(dp(11),0,0,0);side.addView(t,-1,dp(shortScreen?39:52));
            sidebar=new ListView(this);sidebar.setId(View.generateViewId());
            sidebar.setDivider(null);sidebar.setDividerHeight(dp(3));sidebar.setSelector(android.R.color.transparent);
            sidebar.setVerticalScrollBarEnabled(false);sidebar.setCacheColorHint(Color.TRANSPARENT);sidebar.setAdapter(new Sections());sidebar.setFocusable(true);
            sidebar.setOnItemClickListener((v,row,i,id)->openSection(i));
            sidebar.setOnKeyListener((v,key,e)->{
                if(key!=KeyEvent.KEYCODE_DPAD_RIGHT)return false;
                if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0)openSection(sidebar.getSelectedItemPosition());
                return true;
            });
            sidebar.setNextFocusUpId(country.getId());
            side.addView(sidebar,new LinearLayout.LayoutParams(-1,0,1));
        }
        LinearLayout main=column();body.addView(main,new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout heading=line();main.addView(heading,-1,dp(shortScreen?39:wide?52:43));
        title=single("",wide?21:17,PAPER,true);heading.addView(title,new LinearLayout.LayoutParams(0,-1,1));
        total=single("",wide?13:11,accent,true);heading.addView(total);
        position=single("",12,MUTED,false);position.setPadding(dp(12),0,dp(3),0);if(wide)heading.addView(position);
        FrameLayout content=new FrameLayout(this);main.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        channels=new GridView(this);channels.setNumColumns(columns);channels.setId(View.generateViewId());
        channels.setVerticalSpacing(dp(10));channels.setHorizontalSpacing(dp(10));
        channels.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);channels.setSelector(android.R.color.transparent);
        channels.setCacheColorHint(Color.TRANSPARENT);channels.setVerticalScrollBarEnabled(false);
        channels.setAdapter(new Channels());content.addView(channels,-1,-1);
        channels.setNextFocusUpId(find.getId());
        if(wide){
            sidebar.setNextFocusRightId(channels.getId());channels.setNextFocusLeftId(sidebar.getId());
            country.setNextFocusDownId(sidebar.getId());
        }
        for(TextView t:new TextView[]{find,favourites,bowd,menu})if(wide||t==find||t==favourites)t.setNextFocusDownId(channels.getId());
        channels.setOnKeyListener((v,key,e)->{
            if(key==KeyEvent.KEYCODE_DPAD_LEFT&&wide&&channels.getSelectedItemPosition()%columns==0){
                if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0){
                    sidebar.requestFocus();showSection(folder);
                }
                return true;
            }
            return false;
        });
        TextView empty=label("",16,MUTED,false);empty.setGravity(Gravity.CENTER);
        content.addView(empty,-1,-1);channels.setEmptyView(empty);
        channels.setOnItemClickListener((parent,row,i,id)->play(i));
        channels.setOnItemLongClickListener((parent,row,i,id)->{if(i<shown.size())star(shown.get(i));return true;});
        channels.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> v,View child,int i,long id){updatePosition(i);}
            public void onNothingSelected(AdapterView<?> v){updatePosition(-1);}
        });
        LinearLayout foot=line();pane.addView(foot,-1,dp(wide?35:25));
        detail=single("",12,PAPER,true);
        if(wide&&!shortScreen)foot.addView(detail,new LinearLayout.LayoutParams(0,-1,1));
        TextView hint=single("OK  Regarder     OK long  Favori     ◀◀  ▶▶  Page",11,MUTED,false);
        if(wide){hint.setPadding(dp(10),0,dp(16),0);foot.addView(hint);}
        status=single("",11,MUTED,false);status.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        foot.addView(status,new LinearLayout.LayoutParams(0,-1,wide?.9f:1f));
        setContentView(shell);data=null;changed();channels.setSelection(Math.max(0,focus));
        if(!shown.isEmpty())channels.requestFocus();else country.requestFocus();
    }
    String selected(){
        int p=channels.getSelectedItemPosition();
        return p>=0&&p<shown.size()?shown.get(p).id:null;
    }
    void changed(){
        if(data!=LiveStore.rows){
            String old=selected();
            boolean first=data==null||data.isEmpty();
            data=LiveStore.rows;counts.clear();codes.clear();
            for(Station c:data)counts.put(c.code,counts.getOrDefault(c.code,0)+1);
            codes.addAll(counts.keySet());codes.sort(COUNTRY);
            codes.add(codes.contains("FR")?1:0,"");counts.put("",data.size());
            if(!data.isEmpty()&&!counts.containsKey(code)&&LiveStore.status.contains("playlists à jour"))code="";
            refreshSections();filter(old);
            if(first&&!shown.isEmpty()&&player==null)channels.requestFocus();
        }
        drawStatus();
    }
    void refreshSections(){
        folders=LiveFolders.counts(data,code);
        navigation.clear();navigation.add("");navigation.addAll(folders.keySet());
        int n=0;
        for(Station s:data)if(inCountry(s)&&LiveGroups.accepts(s,LiveGroups.MAIN))n++;
        mainCount=n;
        if(!folder.isEmpty()&&!folders.containsKey(folder)&&LiveStore.status.contains("playlists à jour"))setFolder("");
    }
    int mainCount;
    void updatePosition(int index){
        boolean valid=index>=0&&index<shown.size();
        position.setText(valid?"N° "+count(index+1):"");
        if(valid){
            Station c=shown.get(index);
            detail.setText(c.title+"   ·   "+(c.sources.size()==1?"1 source":c.sources.size()+" sources"));
        }else detail.setText("");
    }
    void drawStatus(){
        status.setText(LiveStore.status);
        TextView empty=(TextView)channels.getEmptyView();
        empty.setText(!data.isEmpty()?(saved?"Aucun favori\nMaintiens OK sur une chaîne pour l’ajouter.":
            !query.isEmpty()?"Aucune chaîne trouvée\nEssaie une autre recherche.":"Aucune chaîne pour cette sélection"):
            LiveStore.busy?"Chargement des chaînes…":"Listes indisponibles\nOptions → Actualiser");
    }
    String name(String c){return c.isEmpty()?"Tous les pays":countryName(c);}
    boolean inCountry(Station c){return code.isEmpty()||code.equals(c.code);}
    void setFolder(String value){
        folder=value;group=value.equals(LiveFolders.NEWS)?LiveGroups.NEWS:value.equals(LiveFolders.LOCAL)?LiveGroups.LOCAL:LiveGroups.MAIN;
    }
    void chooseGroup(int value){
        openFolder(value==LiveGroups.NEWS?LiveFolders.NEWS:value==LiveGroups.LOCAL?LiveFolders.LOCAL:"");
    }
    int activeGroup(){return overlay()?LiveGroups.ALL:group;}
    void showSection(String target){
        int i=Math.max(0,navigation.indexOf(target));
        if(i>=sidebar.getFirstVisiblePosition()&&i<=sidebar.getLastVisiblePosition()){
            View child=sidebar.getChildAt(i-sidebar.getFirstVisiblePosition());
            if(child!=null){sidebar.setSelectionFromTop(i,child.getTop());return;}
        }
        sidebar.setSelectionFromTop(i,dp(50)*Math.min(2,i));
    }
    void openSection(int i){
        if(i<0||i>=navigation.size())return;
        if(!overlay()&&folder.equals(navigation.get(i))&&!shown.isEmpty()){channels.requestFocus();return;}
        openFolder(navigation.get(i));
    }
    void openFolder(String value){
        query="";saved=false;setFolder(value);filter(null);focusResults();
    }
    void focusResults(){
        if(!shown.isEmpty())channels.requestFocus();
        else if(saved)favourites.requestFocus();
        else if(!query.isEmpty())find.requestFocus();
        else country.requestFocus();
    }
    void filter(String selected){
        int active=activeGroup(),index=0;
        shown.clear();
        String needle=key(query);
        for(Station c:data){
            if(!inCountry(c)||!LiveGroups.accepts(c,active)||!folder.isEmpty()&&!LiveFolders.accepts(c,folder)
                ||saved&&!stars.contains(c.id)||!needle.isEmpty()&&!c.matches(needle))continue;
            if(c.id.equals(selected))index=shown.size();
            shown.add(c);
        }
        String label=saved?"Mes favoris":!query.isEmpty()?"« "+query+" »":folder.isEmpty()?"Liste principale":folder;
        title.setText(label);
        total.setText(count(shown.size())+(shown.size()>1?" chaînes":" chaîne"));
        country.setText(name(code));country.setContentDescription("Pays, "+name(code));
        if(category!=null)category.setText(folder.isEmpty()?"Catégories":folder);
        find.setText(query.isEmpty()?(wide?"Rechercher":"Recherche"):"Effacer");
        find.setBackground(card(!query.isEmpty()));
        favourites.setBackground(card(saved));favourites.setTextColor(saved?accent:PAPER);
        if(sidebar!=null){
            ((BaseAdapter)sidebar.getAdapter()).notifyDataSetChanged();
            showSection(folder);
        }
        ((BaseAdapter)channels.getAdapter()).notifyDataSetChanged();
        channels.setSelection(index);updatePosition(index);drawStatus();
    }
    void remember(){
        if(overlay())return;
        returnCode=code;returnFolder=folder;returnStation=selected();
    }
    void restoreSelection(){
        code=returnCode;query="";saved=false;setFolder(returnFolder);
        refreshSections();filter(returnStation);focusResults();
    }
    void toggleSaved(){
        if(saved){restoreSelection();return;}
        remember();code="";setFolder("");query="";saved=true;refreshSections();filter(null);focusResults();
    }
    void selectCountry(String c){
        saved=false;query="";code=c;setFolder("");refreshSections();filter(null);focusResults();
    }
    void pickCountry(){
        final ArrayList<String> all=new ArrayList<>(codes);
        if(all.contains("ZZ")){all.remove("ZZ");all.add(Math.min(2,all.size()),"ZZ");}
        final ArrayList<String> visible=new ArrayList<>();
        LinearLayout box=column();box.setBackgroundColor(INK);box.setPadding(dp(16),dp(10),dp(16),dp(14));
        TextView h=single("Choisir un pays",19,PAPER,true);box.addView(h,-1,dp(38));
        EditText search=new EditText(this);search.setId(View.generateViewId());
        search.setSingleLine();search.setTextSize(15);search.setHint("Rechercher un pays ou un code");
        search.setHintTextColor(MUTED);search.setTextColor(PAPER);
        search.setPadding(dp(12),0,dp(12),0);search.setBackground(card(false));box.addView(search,-1,dp(44));
        ListView list=new ListView(this);list.setId(View.generateViewId());list.setDividerHeight(dp(2));
        search.setNextFocusDownId(list.getId());list.setNextFocusUpId(search.getId());
        list.setSelector(android.R.color.transparent);box.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        TextView none=single("Aucun pays trouvé",14,MUTED,false);box.addView(none,-1,dp(45));list.setEmptyView(none);
        BaseAdapter adapter=new BaseAdapter(){
            public int getCount(){return visible.size();}
            public String getItem(int i){return visible.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View view,ViewGroup parent){
                String cc=getItem(i);
                LinearLayout r=view==null?line():(LinearLayout)view;
                if(view==null){
                    r.setPadding(dp(12),0,dp(14),0);r.setMinimumHeight(dp(45));
                    r.addView(single("",12,accent,true),dp(40),-2);
                    r.addView(single("",15,PAPER,true),new LinearLayout.LayoutParams(0,-2,1));
                    r.addView(single("",13,MUTED,false));
                }
                ((TextView)r.getChildAt(0)).setText(cc.isEmpty()?"◎":cc.equals("ZZ")?"•":cc);
                ((TextView)r.getChildAt(1)).setText(name(cc));
                ((TextView)r.getChildAt(2)).setText(count(counts.getOrDefault(cc,0)));
                r.setBackground(card(cc.equals(code)));return r;
            }
        };
        visible.addAll(all);list.setAdapter(adapter);
        Dialog dialog=new Dialog(this);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);dialog.setContentView(box);
        Window w=dialog.getWindow();w.setBackgroundDrawable(new ColorDrawable(INK));
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        list.setOnItemClickListener((v,row,i,id)->{
            if(i<visible.size()){dialog.dismiss();selectCountry(visible.get(i));}
        });
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(Editable s){
                String q=key(s.toString());visible.clear();
                for(String cc:all)if(key(name(cc)).contains(q)||cc.equalsIgnoreCase(q))visible.add(cc);
                adapter.notifyDataSetChanged();list.setSelection(0);
            }
        });
        search.setOnEditorActionListener((v,action,event)->{
            if(visible.isEmpty())return false;
            if(visible.size()==1){dialog.dismiss();selectCountry(visible.get(0));}
            else{list.requestFocus();list.setSelection(0);}
            return true;
        });
        dialog.show();w.setLayout(Math.min(dp(445),getResources().getDisplayMetrics().widthPixels-dp(20)),
            (int)(getResources().getDisplayMetrics().heightPixels*.86f));
        list.requestFocus();list.setSelection(Math.max(0,visible.indexOf(code)));
    }
    void pickGenre(){
        final List<String> entries=new ArrayList<>(navigation);
        String[] names=new String[entries.size()];
        for(int i=0;i<names.length;i++)names[i]=sectionName(entries.get(i))+"    ·    "+sectionCount(entries.get(i));
        new AlertDialog.Builder(this).setTitle(name(code)).setSingleChoiceItems(names,
            Math.max(0,entries.indexOf(folder)),(d,i)->{d.dismiss();openFolder(entries.get(i));}).show();
    }
    void search(){
        if(!query.isEmpty()){restoreSelection();return;}
        EditText text=new EditText(this);text.setSingleLine();text.setHint("Nom de chaîne ou numéro TNT");
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle("Rechercher une chaîne").setView(text)
            .setPositiveButton("Tous les pays",(d,i)->search(text,"")).setNegativeButton("Retour",null);
        if(!code.isEmpty())b.setNeutralButton(name(code),(d,i)->search(text,code));
        b.show();text.requestFocus();
    }
    void search(EditText text,String scope){
        String value=text.getText().toString().trim();if(key(value).isEmpty())return;
        remember();query=value;code=scope;saved=false;setFolder("");refreshSections();filter(null);focusResults();
    }
    void star(Station c){
        int old=channels.getSelectedItemPosition();
        if(!stars.remove(c.id))stars.add(c.id);
        favouritesStore.edit().putStringSet("saved",new HashSet<>(stars)).apply();
        Toast.makeText(this,stars.contains(c.id)?"Ajout aux favoris":"Favori retiré",Toast.LENGTH_SHORT).show();
        if(saved){
            filter(null);channels.setSelection(Math.max(0,Math.min(shown.size()-1,old)));focusResults();
        }else ((BaseAdapter)channels.getAdapter()).notifyDataSetChanged();
    }
    void options(){
        new AlertDialog.Builder(this).setTitle("TV en direct").setItems(
            new String[]{"Actualiser les playlists","Sources et logos","Mes listes M3U","Ancien catalogue TV et ses favoris","Retour à l’accueil"},(d,i)->{
                if(i==0)LiveStore.launch(getApplicationContext());
                if(i==1)new AlertDialog.Builder(this).setTitle("Playlists GitHub").setMessage(LiveStore.details.isEmpty()?LiveStore.status:LiveStore.details).setPositiveButton("Fermer",null).show();
                if(i==2)startActivity(new Intent(this,Library.class));
                if(i==3)startActivity(new Intent(this,Catalog.class).putExtra("tab","tv").putExtra("legacy",true));
                if(i==4)finish();
            }).show();
    }
    @Override protected void onActivityResult(int request,int result,Intent intent){
        super.onActivityResult(request,result,intent);
        if(request!=BowdGuide.REQUEST||result!=RESULT_OK||intent==null)return;
        String id=intent.getStringExtra("station");
        if(id==null)return;
        changed();
        for(Station row:data)if(row.id.equals(id)){
            code=row.code;folder="";query="";saved=false;refreshSections();
            group=LiveGroups.accepts(row,LiveGroups.MAIN)?LiveGroups.MAIN:
                LiveGroups.accepts(row,LiveGroups.NEWS)?LiveGroups.NEWS:LiveGroups.LOCAL;
            if(group!=LiveGroups.MAIN)setFolder(group==LiveGroups.NEWS?LiveFolders.NEWS:LiveFolders.LOCAL);
            filter(row.id);break;
        }
        for(int i=0;i<shown.size();i++)if(shown.get(i).id.equals(id)){
            channels.setSelection(i);play(i);return;
        }
        Toast.makeText(this,"Chaîne absente du guide Ox",Toast.LENGTH_LONG).show();
    }
    void play(int i){
        if(player!=null||i<0||i>=shown.size())return;
        player=new LivePlayer(this,new ArrayList<>(shown));player.tune(i);
    }
    void closePlayer(){
        if(player==null)return;
        String old=player.station().id;player.release();player=null;
        if(wide!=(getResources().getConfiguration().screenWidthDp>=670))render(0);
        filter(old);channels.requestFocus();
    }
    String sectionName(String item){return item.isEmpty()?"Liste principale":item;}
    int sectionCount(String item){return item.isEmpty()?mainCount:folders.getOrDefault(item,0);}
    final class Sections extends BaseAdapter {
        public int getCount(){return navigation.size();}
        public String getItem(int i){return navigation.get(i);}
        public long getItemId(int i){return i;}
        public View getView(int i,View view,ViewGroup parent){
            LinearLayout box=(LinearLayout)view;
            if(box==null){
                box=column();TextView caption=caption("");caption.setPadding(dp(10),dp(6),0,0);
                box.addView(caption,-1,dp(35));
                LinearLayout r=line();r.setDuplicateParentStateEnabled(true);
                r.setPadding(dp(11),0,dp(10),0);
                r.addView(single("",14,PAPER,true),new LinearLayout.LayoutParams(0,-2,1));
                r.addView(single("",12,MUTED,false));box.addView(r,-1,dp((shortScreen?36:41)+scale));
            }
            String item=getItem(i);boolean active=!overlay()&&item.equals(folder);
            String head=item.equals(LiveFolders.CANAL)?"BOUQUETS":item.equals(LiveFolders.VAVOO)?"SOURCES":"";
            TextView subtitle=(TextView)box.getChildAt(0);subtitle.setText(head);subtitle.setVisibility(head.isEmpty()?View.GONE:View.VISIBLE);
            LinearLayout r=(LinearLayout)box.getChildAt(1);
            TextView label=(TextView)r.getChildAt(0);label.setText(sectionName(item));label.setTextColor(active?accent:PAPER);
            label.setTextSize((item.length()>16?12:14)+Math.min(scale,2));
            TextView n=(TextView)r.getChildAt(1);n.setText(count(sectionCount(item)));n.setTextColor(active?accent:MUTED);
            n.setPadding(dp(4),0,0,0);
            StateListDrawable bg=new StateListDrawable();
            bg.addState(new int[]{android.R.attr.state_selected},panel(0xff263e52,accent,10));
            bg.addState(new int[]{android.R.attr.state_pressed},panel(0xff263e52,accent,10));
            bg.addState(new int[]{},panel(active?0xff19383e:Color.TRANSPARENT,0,10));r.setBackground(bg);
            box.setContentDescription(sectionName(item)+", "+sectionCount(item)+" chaînes"+(active?", sélectionné":""));
            return box;
        }
    }
    final class Badge extends FrameLayout {
        final TextView fallback=single("",15,0xff293c57,true);
        final ImageView img=new ImageView(LiveTV.this);
        Badge(){
            super(LiveTV.this);fallback.setGravity(Gravity.CENTER);addView(fallback,-1,-1);
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);int p=dp(5);img.setPadding(p,p,p,p);
            addView(img,-1,-1);setClipToOutline(true);
        }
        void bind(Station c){
            boolean light=c.number>=2&&c.number<=6||c.number==8||c.number==13||c.number==16||c.search.startsWith("france3");
            if(c.logos.isEmpty()&&LiveLogos.images.get(c.id)==null){
                int[] tones={0xff244264,0xff463967,0xff185355,0xff584039,0xff3d4169,0xff55344c};
                setBackground(panel(tones[Math.floorMod(c.id.hashCode(),tones.length)],0,10));fallback.setTextColor(PAPER);
            }else{
                setBackground(panel(light?0xff304464:0xfff0f4fb,0,10));fallback.setTextColor(light?PAPER:0xff293c57);
            }
            LiveLogos.bind(img,fallback,c);
        }
    }
    final class Tile extends FrameLayout {
        final TextView number=single("",12,accent,true),name=single("",wide?15:14,PAPER,true),
            subtitle=single("",11,MUTED,false),fav=single("★",16,0xffffd071,true);
        final Badge badge=new Badge();
        final View play=new View(LiveTV.this);
        Tile(){
            super(LiveTV.this);
            setLayoutParams(new AbsListView.LayoutParams(-1,tileHeight()));
            StateListDrawable layers=new StateListDrawable();
            layers.addState(new int[]{android.R.attr.state_pressed},panel(0xff31505b,PAPER,14));
            layers.addState(new int[]{android.R.attr.state_selected},panel(0xff1a3844,accent,14));
            GradientDrawable rest=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff1d2b3f,0xff141e2e});
            rest.setCornerRadius(dp(14));rest.setStroke(Math.max(1,dp(1)),EDGE);layers.addState(new int[]{},rest);setBackground(layers);
            LinearLayout copy=column();copy.setGravity(Gravity.CENTER);copy.setPadding(dp(8),0,dp(8),0);
            addView(copy,-1,-1);
            copy.addView(badge,dp(shortScreen?72:84),dp(shortScreen?40:48));
            name.setGravity(Gravity.CENTER);name.setEllipsize(TextUtils.TruncateAt.MARQUEE);name.setMarqueeRepeatLimit(-1);
            name.setPadding(0,dp(4),0,0);copy.addView(name,-1,dp(27+scale));
            subtitle.setGravity(Gravity.CENTER);copy.addView(subtitle,-1,dp(17+scale));
            number.setGravity(Gravity.CENTER);number.setPadding(dp(9),dp(6),0,0);
            addView(number,new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START));
            fav.setPadding(0,dp(4),dp(9),0);addView(fav,new FrameLayout.LayoutParams(-2,-2,Gravity.END|Gravity.TOP));
            play.setBackground(new GuideIcon(GuideIcon.PLAY,accent,dp(16)));
            FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(dp(15),dp(15),Gravity.BOTTOM|Gravity.END);
            cp.bottomMargin=dp(8);cp.setMarginEnd(dp(8));addView(play,cp);play.setVisibility(INVISIBLE);
        }
        @Override public void setSelected(boolean value){
            super.setSelected(value);
            if(play!=null)play.setVisibility(value?VISIBLE:INVISIBLE);
        }
        void bind(Station c){
            number.setText(c.number==0?"":c.number<10?"0"+c.number:String.valueOf(c.number));
            name.setText(c.title);badge.bind(c);
            boolean starred=stars.contains(c.id);fav.setVisibility(starred?VISIBLE:GONE);
            String theme=c.number>0?c.category:(c.groups&LiveGroups.LOCAL)!=0?LiveFolders.LOCAL:
                    (c.groups&LiveGroups.NEWS)!=0?LiveFolders.NEWS:LiveFolders.genre(c);
            String region=countryName(c.code);
            String context=code.isEmpty()?region:theme;
            String detail=c.sources.size()>1?c.sources.size()+" sources":"1 source";
            subtitle.setPadding(dp(9),0,dp(9),0);
            subtitle.setText(code.isEmpty()?region:folder.equals(theme)||c.number>0?detail:context);
            setContentDescription((c.number>0?c.number+", ":"")+c.title+", "+region+", "+theme+", "+detail+(starred?", favori":""));
        }
    }
    final class Channels extends BaseAdapter {
        public int getCount(){return shown.size();}
        public Station getItem(int i){return shown.get(i);}
        public long getItemId(int i){return i;}
        public View getView(int i,View v,ViewGroup parent){
            Tile tile=v==null?new Tile():(Tile)v;tile.bind(getItem(i));return tile;
        }
    }
}
