package fr.ox.v2;

import android.content.Context;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;
import java.lang.ref.WeakReference;
import okhttp3.Response;

/** Une synchronisation par lancement. Chaque dépôt conserve sa dernière version exploitable. */
final class LiveStore {
    static final ExecutorService queue=Executors.newSingleThreadExecutor();
    static final ExecutorService downloads=Executors.newFixedThreadPool(3);
    static final Handler ui=new Handler(Looper.getMainLooper());
    static volatile boolean busy;
    static volatile List<LiveGuide.Station> rows=Collections.emptyList();
    static volatile byte[] extraChannels=new byte[0];
    static volatile byte[] vegetaChannels=new byte[0];
    static byte[] readPlaylist(Context app,String name)throws IOException{
        try(InputStream input=app.getAssets().open(name)){
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            byte[] buf=new byte[4096];
            for(int n;(n=input.read(buf))!=-1;)data.write(buf,0,n);
            return data.toByteArray();
        }
    }
    static volatile String status="Préparation des chaînes…",details="";
    static WeakReference<LiveTV> current=new WeakReference<>(null);
    static final class Feed {
        final String id,cc,name,url;
        final File file;
        Feed(String line,File root){
            String[] fields=line.split("\t");
            id=fields[0];cc=fields[1];name=fields[2];url=fields[3];
            file=new File(root,id+".tv");
            File old=new File(root,id+".old");
            if(old.exists()){if(!file.exists())old.renameTo(file);else old.delete();}
        }
    }
    static synchronized void launch(Context app){
        if(busy)return;
        busy=true;
        update("Actualisation des playlists…",null);
        queue.execute(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            try{
                try{LiveGroups.load(app.getAssets().open("tv-groups.tsv"));}catch(IOException ignored){}
                try{LiveBackups.load(app.getAssets().open("live-backups.tsv"));}catch(IOException ignored){}
                try{LiveExtras.load(app.getAssets().open("live-excluded.txt"));}catch(IOException ignored){}
                try{extraChannels=readPlaylist(app,"live-extra.m3u");}catch(IOException ignored){}
                try{vegetaChannels=readPlaylist(app,"live-vegeta.m3u");}catch(IOException ignored){}
                LiveProviders.publicBackup=app.getSharedPreferences("ox.live.public",Context.MODE_PRIVATE);
                File root=new File(app.getFilesDir(),"guide-1");
                if(!root.isDirectory()&&!root.mkdirs())throw new IOException();
                ArrayList<Feed> feeds=new ArrayList<>();
                try(BufferedReader in=new BufferedReader(new InputStreamReader(app.getAssets().open("live.tsv"),"UTF-8"))){
                    for(String line;(line=in.readLine())!=null;)if(!line.isEmpty())feeds.add(new Feed(line,root));
                }
                sync(feeds);
            }catch(Exception e){update("Mise à jour interrompue • Réessayer dans Options",null);}
            finally{busy=false;}
        });
    }
    static void update(String label,List<LiveGuide.Station> data){
        if(data!=null&&!data.isEmpty())rows=data;
        status=label;
        ui.post(()->{LiveTV tv=current.get();if(tv!=null)tv.changed();});
    }
    static String tag(Feed f){
        try(DataInputStream d=new DataInputStream(new BufferedInputStream(new FileInputStream(f.file)))){
            return d.readUTF();
        }catch(IOException e){return null;}
    }
    static final class Change {
        final Feed feed; final boolean fresh,changed;
        Change(Feed f,boolean fresh,boolean changed){this.feed=f;this.fresh=fresh;this.changed=changed;}
    }
    static Change refresh(Feed f){
        try(Response r=LiveHttp.request(f.url,tag(f),null)){
            if(r.code()==304)return new Change(f,true,false);
            int max=f.id.equals("streamline")?8388608:f.id.equals("world")||f.id.equals("nex")?6291456:2097152;
            if(r.body()==null||r.body().contentLength()>max)throw new IOException();
            try(InputStream limited=new FilterInputStream(r.body().byteStream()){
                int remaining=max;
                @Override public int read(byte[] b,int off,int len)throws IOException{
                    int n=super.read(b,off,len);
                    if(n>0&&(remaining-=n)<0)throw new IOException("Limite de taille");
                    return n;
                }
            }){
                save(f,r.header("ETag",""),limited);
            }
            return new Change(f,true,true);
        }catch(Exception e){return new Change(f,false,false);}
    }
    // Ne jamais remplacer une liste valide par une erreur HTTP, une page HTML ou une liste sans chaîne.
    static void save(Feed f,String tag,InputStream input)throws IOException{
        LiveGuide.Index ix=new LiveGuide.Index();
        ix.parse(f.id,f.cc,input);
        if(ix.byKey.isEmpty()||ix.byKey.size()>18000)throw new IOException("Liste invalide");
        File temp=new File(f.file.getParent(),f.id+".tmp");
        try{
            try(DataOutputStream d=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(temp)))){
                d.writeUTF(tag.length()<=256?tag:"");d.writeInt(-ix.byKey.size()); // Nombre négatif pour les listes avec indications de groupe.
                for(LiveGuide.Station c:ix.byKey.values()){
                    d.writeUTF(c.id);d.writeUTF(c.code);d.writeUTF(c.title);d.writeInt(c.number);d.writeUTF(c.category);d.writeByte(c.hints);
                    d.writeInt(c.logos.size());for(String s:c.logos)d.writeUTF(s);
                    d.writeInt(c.sources.size());
                    for(LiveGuide.Source s:c.sources){d.writeUTF(s.url);d.writeInt(s.score);}
                }
            }
            if(!temp.renameTo(f.file)){
                // Windows refuse le renommage sur une destination existante. Sur Android le premier renommage est atomique.
                File old=new File(f.file.getParent(),f.id+".old");
                if(!f.file.renameTo(old))throw new IOException("Cache occupé");
                if(!temp.renameTo(f.file)){old.renameTo(f.file);throw new IOException("Cache non remplacé");}
                old.delete();
            }
        }finally{if(temp.exists())temp.delete();}
    }
    static void read(Feed f,LiveGuide.Index ix)throws IOException{
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(f.file),65536))){
            in.readUTF();int count=in.readInt();
            boolean groups=count<0;if(groups)count=-count;
            if(count<=0||count>18000)throw new IOException();
            for(int i=0;i<count;i++){
                String id=LiveBackups.id(in.readUTF());
                in.readUTF(); // L’ancien code pays en cache peut contredire l’édition corrigée.
                if(id.length()<4||id.charAt(2)!='/')throw new IOException("Identifiant TV invalide");
                String code=id.substring(0,2),title=in.readUTF();
                if(id.equals("IR/persianamusic"))title="Persiana Music";
                int num=in.readInt();String category=in.readUTF();
                int hints=groups?in.readUnsignedByte():0;
                if(num==0&&code.equals("FR")){
                    num=LiveGuide.numbers.getOrDefault(LiveGuide.key(title),0);
                    if(num>=30)category="TNT locale";
                }
                int n=in.readInt();if(n<0||n>4)throw new IOException();
                String[] logos=new String[n];for(int k=0;k<n;k++)logos[k]=in.readUTF();
                int sourceCount=in.readInt();
                if(sourceCount<1||sourceCount>32)throw new IOException();
                LiveGuide.Station c=ix.byKey.get(id);
                for(int k=0;k<sourceCount;k++){
                    String url=in.readUTF();int score=in.readInt();
                    if(LiveProviders.stale(f.id,url))continue;
                    // GitHub sert le même fichier sous ces deux écritures.
                    if(url.startsWith("https://raw.githubusercontent.com/")&&url.contains("/refs/heads/main/"))
                        url=url.replaceFirst("^(https://raw[.]githubusercontent[.]com/[^/]+/[^/]+)/refs/heads/main/","$1/main/");
                    if(url.startsWith("https://raw.githubusercontent.com/Paradise-91/ParaTV/"))
                        url=url.replace("/Paradise-91/ParaTV/","/paradise-91/paratv/");
                    if(url.startsWith("https://ncdn-live-bfm.pfd.sfr.net/")&&url.endsWith("?end=END&start=LIVE"))
                        url=url.replace("?end=END&start=LIVE","?start=LIVE&end=END");
                    LiveGuide.Station other=ix.byUrl.get(url);
                    if(other!=null&&other!=c&&LiveExtras.feeds.contains(f.id))continue;
                    if(c==null&&other!=null&&(other.code.equals(code)||code.equals("ZZ")))c=other;
                    if(c==null){c=new LiveGuide.Station(code,title,id,num,category);ix.byKey.put(id,c);}
                    if(other==c||c.sources.size()>=32)continue;
                    // Une autre édition internationale a pu réutiliser cette URL entre deux listes.
                    boolean duplicate=false;
                    for(LiveGuide.Source source:c.sources)if(source.url.equals(url)){duplicate=true;break;}
                    if(duplicate)continue;
                    c.sources.add(LiveGuide.Source.restore(url,f.id,score));ix.byUrl.put(url,c);
                }
                if(c==null)continue;
                c.hints|=hints;
                for(String logo:logos)if(c.logos.size()<4&&!c.logos.contains(logo))c.logos.add(logo);
                if(c.number==0&&(c.category.equals("Autres")||c.category.equals("Généralistes")&&!category.equals("Autres")))c.category=category;
            }
        }
    }
    static List<LiveGuide.Station> combine(List<Feed> feeds){
        LiveGuide.Index ix=new LiveGuide.Index();
        for(Feed f:feeds)if(f.file.isFile()){
            try{read(f,ix);}catch(IOException e){f.file.delete();}
        }
        if(feeds.size()>4&&extraChannels.length>0){
            try{ix.parse("extra","ZZ",new ByteArrayInputStream(extraChannels));}catch(IOException ignored){}
        }
        if(feeds.size()>4&&vegetaChannels.length>0){
            try{ix.parse("vegeta","ZZ",new ByteArrayInputStream(vegetaChannels));}catch(IOException ignored){}
        }
        if(feeds.size()>4)LiveProviders.latest.apply(ix);
        LiveBackups.apply(ix);
        return ix.sorted();
    }
    static void sync(List<Feed> feeds)throws Exception{
        Future<LiveProviders.Snapshot> catalog=downloads.submit(()->LiveProviders.update(true,true));
        List<Future<Change>> work=new ArrayList<>();
        boolean haveCache=false;
        for(Feed f:feeds){
            if(f.file.isFile())haveCache=true;
            work.add(downloads.submit(()->refresh(f)));
        }
        if(rows.isEmpty()&&haveCache)update("Listes enregistrées • Actualisation…",combine(feeds));
        int ok=0,stale=0,done=0;
        boolean modified=false;
        StringBuilder note=new StringBuilder();
        for(Future<Change> pending:work){
            Change result=pending.get();Feed f=result.feed;done++;
            if(result.fresh)ok++;
            else if(f.file.exists())stale++;
            modified|=result.changed;
            note.append(f.name).append("   •   ").append(result.fresh?"À jour":f.file.exists()?"En cache":"Indisponible")
                .append("\n").append(f.url).append("\n\n");
            if(done==4&&rows.isEmpty())update("France • Chargement du monde…",combine(feeds.subList(0,4)));
        }
        try{catalog.get();}catch(ExecutionException ignored){}
        details=LiveProviders.latest.report()+note+"Regroupement, filtres et classement par Ox Stream.\nDoubo Public Channel Directory • https://creativecommons.org/licenses/by/4.0/\nGroupes • github.com/iptv-org/database\nSecours • ParaTV, iptv-org et diffuseurs\nLogos TNT • github.com/tv-logo/tv-logos et diffuseurs.";
        String label=ok+"/"+done+" playlists à jour"+(stale>0?"  ·  "+stale+" en cache":"");
        update(label,modified||rows.isEmpty()||LiveProviders.latest.fresh>0?combine(feeds):null);
    }
}
