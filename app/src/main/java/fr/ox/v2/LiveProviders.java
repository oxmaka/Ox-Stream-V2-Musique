package fr.ox.v2;

import android.util.JsonReader;
import android.util.JsonToken;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import java.util.zip.GZIPInputStream;
import okhttp3.Response;
import static fr.ox.v2.LiveGuide.*;

/** Répertoires TV. En mémoire seulement. Les portails et les données de compte sont ignorés. */
final class LiveProviders {
    static final String VEGETA="https://data.velkara.net/rel/vegeta-full/vegeta-fr-full.json.gz";
    static final String OLA="https://data.velkara.net/rel/ola-full/registre-fr.json.gz";
    static final String PUBLIC="https://data.velkara.net/data.m3u";
    static final String FR="https://raw.githubusercontent.com/ZeroxarZ/iptv-fr/main/playlist_fr.m3u8";
    static final String WORLD="https://iptv-org.github.io/iptv/index.m3u";
    static final String[] FEEDS={VEGETA,OLA,PUBLIC,FR,WORLD,VavooIndex.PRIMARY,VavooIndex.SECONDARY};
    static final Pattern BEIN=Pattern.compile("https://ranapkz[.]site/RANAPKX73/MAXCDN9/play[.]php[?]id=[0-9]{6}");
    private static final Pattern PORTAL=Pattern.compile("(?i)/(?:live/|stream/|series/|movie/)?[^/]+/[^/]+/[0-9]+(?:[./]|$)|(?:auth|token|key|password|/pass/|/user/|secret|session|bearer|signature|/eyJ)|[a-zA-Z0-9_-]{80,}");
    private static final Pattern DECORATION=Pattern.compile("(?iu)(?:\\[[^\\]]{1,80}\\]|\\((?:HD|SD|FHD|[0-9]{3,4}[ip]|France)\\)| (?:HD|FHD|SD|UHD|4K)|[ |┃])+$");
    private static final Pattern PREFIX=Pattern.compile("(?iu)^(?:FR\\s*[:|┃]|\\[FR\\])\\s*");
    private static final Pattern BRAND=Pattern.compile("^(?:canal\\+|cine\\+|ocs|beinsports).*");
    private static final ExecutorService io=Executors.newFixedThreadPool(3);
    static volatile android.content.SharedPreferences publicBackup;
    static volatile Snapshot latest=new Snapshot();
    static final class Listing {
        final String id,title,feed,url,group;
        int quality;
        Listing(String id,String title,String feed,String url,String group){
            this.id=LiveTerritories.id(id);this.title=title;this.feed=feed;this.url=url;this.group=group;
        }
    }
    static String clean(String s){
        String n=PREFIX.matcher(s.replace("\ufeff","").trim()).replaceFirst("");
        return DECORATION.matcher(n).replaceFirst("").trim();
    }
    static String identity(String name){
        String k=key(clean(name));
        return canonical(k);
    }
    static String canonical(String k){
        if(k.startsWith("canalplus"))k="canal+"+k.substring(9);
        if(k.startsWith("cineplus"))k="cine+"+k.substring(8);
        if(k.startsWith("beinsport")&&!k.startsWith("beinsports"))k="beinsports"+k.substring(9);
        if(k.matches("beinsports(?:max)?[0-9]{1,2}france"))k=k.substring(0,k.length()-6);
        switch(k){
            case "hitsaction":return "sonyonehitsaction";
            case "hitscomedie":return "sonyonehitscomedie";
            case "favoris":return "sonyonefavoris";
            case "france24fastenglish":return "france24english";
            case "cineclassic":return "cine+classic";
            default:return k;
        }
    }
    static boolean isPublicHls(String u){
        return u!=null&&u.endsWith(".m3u8")&&!u.contains("?")&&!u.contains("%")&&hls(u)&&!PORTAL.matcher(u).find();
    }
    static boolean sports(String feed,String u){return "olapublic".equals(feed)&&BEIN.matcher(u).matches();}
    // Les deux anciens liens de ce serveur étaient temporaires. Ne pas les restaurer au lancement.
    static boolean stale(String feed,String url){
        return "velkara".equals(feed)&&url.startsWith("https://ysahwcw3awufuoc.fu8oefd4v2dvlmaarur6crfp.com/")
            &&PORTAL.matcher(url).find();
    }
    static boolean online(Source s){
        return VavooIndex.source(s)||"olapublic".equals(s.feed)||"vegeta".equals(s.feed)||LiveExtras.relay(s.feed,s.url);
    }
    static final class Part {
        final Set<String> names=new HashSet<>();
        final Map<String,String> logos=new HashMap<>();
        final Map<String,Listing> links=new LinkedHashMap<>();
        boolean valid;
        void offer(String raw,String feed,String u,String category,String code){
            if(raw==null||raw.length()>180||raw.contains("://")||raw.contains("\n")||raw.contains("\r")||raw.contains("\"")||raw.contains(","))return;
            String name=clean(raw),k=canonical(key(name));
            if(k.isEmpty()||k.length()>100||links.size()>1500)return;
            if(k.matches("carac[1-5]|rtsinfo"))code="CH";
            if(k.equals("polsatgames"))code="PL";
            if(!code.equals("FR")&&feed.equals("olapublic"))return;
            if(feed.equals("vegeta")){
                if(!isPublicHls(u)&&!LiveExtras.tvZap(feed,u))return;
                switch(k){
                    case "sonyonehitsaction":name="Sony One Hits Action";break;
                    case "sonyonehitscomedie":name="Sony One Hits Comédie";break;
                    case "sonyonefavoris":name="Sony One Favoris";break;
                    case "france24english":name="France 24 English";break;
                }
            }else if(feed.equals("extra")){
                if(!LiveExtras.relay(feed,u))return;
                if(k.equals("cine+classic"))name="Ciné+ Classic";
                if(k.equals("comedie+"))name="Comédie+";
                if(k.equals("canal+"))name="Canal+";
                if(k.equals("canalj"))name="Canal J";
            }else if(feed.equals("olapublic")){
                if(k.equals("beinsports2")&&sports(feed,u)){name="beIN Sports 2";category="Sport";}
                else if(!isPublicHls(u))return;
            }else return;
            if(!key(name).equals(k)||LiveExtras.excluded(u))return;
            links.putIfAbsent(u,new Listing(code+"/"+k,name,feed,u,category));
        }
    }
    static Part playlist(InputStream input,String base)throws IOException{
        Part part=new Part();
        try(BufferedReader r=new BufferedReader(new InputStreamReader(input,"UTF-8"),32768)){
            String meta=null;
            for(String line;(line=r.readLine())!=null;){
                if(line.length()>8192){meta=null;continue;}
                line=line.trim();
                if(line.startsWith("#EXTM3U")||line.startsWith("\ufeff#EXTM3U"))part.valid=true;
                else if(line.startsWith("#EXTINF:"))meta=line;
                else if(line.startsWith("#KODIPROP")||line.startsWith("#EXTHTTP")||line.startsWith("#EXT-X-KEY"))meta=null;
                else if(!line.isEmpty()&&!line.startsWith("#")){
                    if(meta!=null&&line.startsWith("https://")){
                        String name=meta.substring(meta.lastIndexOf(',')+1).trim();
                        if(line.startsWith("https://vuvuu-geil-m3u8.")&&LiveExtras.RELAY.matcher(line).matches()){
                            String code=WORLD.equals(base)?"ZZ":"FR",category="";
                            Matcher attrs=ATTR.matcher(meta);
                            while(attrs.find()){
                                String value=attrs.group(2)!=null?attrs.group(2):attrs.group(3)!=null?attrs.group(3):attrs.group(4);
                                if(attrs.group(1).equalsIgnoreCase("tvg-id")){
                                    Matcher suffix=SUFFIX.matcher(value);
                                    if(suffix.find()&&!cc(suffix.group(1)).isEmpty())code=cc(suffix.group(1));
                                }else if(attrs.group(1).equalsIgnoreCase("group-title"))category=value;
                            }
                            part.offer(name,"extra",line,category,code);
                        }else if(PUBLIC.equals(base)&&name.length()<=180&&(isPublicHls(line)||sports("olapublic",line))){
                            part.offer(name,"olapublic",line,"","FR");
                        }
                    }
                    meta=null;
                }
            }
        }
        if(!part.valid)throw new IOException("Liste invalide");
        return part;
    }
    static Part registry(InputStream input,boolean vegeta)throws IOException{
        Part part=new Part();
        try(JsonReader r=new JsonReader(new InputStreamReader(input,"UTF-8"))){
            r.beginObject();
            while(r.hasNext()){
                if(!r.nextName().equals(vegeta?"channels":"chaines")){r.skipValue();continue;}
                r.beginObject();
                int total=0;
                while(r.hasNext()){
                    if(++total>20000)throw new IOException("Registre trop long");
                    r.nextName();
                    if(r.peek()!=JsonToken.BEGIN_OBJECT){r.skipValue();continue;}
                    r.beginObject();
                    String name="";
                    List<String> urls=new ArrayList<>(2);
                    while(r.hasNext()){
                        String field=r.nextName();
                        if(field.equals(vegeta?"displayName":"d")&&r.peek()==JsonToken.STRING)name=r.nextString();
                        else if(vegeta&&field.equals("streams")&&r.peek()==JsonToken.BEGIN_ARRAY){
                            r.beginArray();
                            while(r.hasNext()){
                                if(r.peek()!=JsonToken.BEGIN_OBJECT){r.skipValue();continue;}
                                r.beginObject();
                                while(r.hasNext()){
                                    if(r.nextName().equals("url")&&r.peek()==JsonToken.STRING){
                                        String url=r.nextString();
                                        if(urls.size()<24&&url.startsWith("https://")&&(LiveExtras.tvZap("vegeta",url)||isPublicHls(url)))urls.add(url);
                                    }else r.skipValue();
                                }
                                r.endObject();
                            }
                            r.endArray();
                        }else r.skipValue();
                    }
                    r.endObject();
                    if(name.length()>180||name.isEmpty())continue;
                    if(!name.contains("://")){
                        String key=identity(name);
                        if(!key.isEmpty()&&key.length()<=100)part.names.add(LiveTerritories.id("FR/"+key));
                    }
                    for(String u:urls)part.offer(name,"vegeta",u,"","FR");
                }
                r.endObject();
                part.valid=total>0;
            }
            r.endObject();
            if(!part.valid||r.peek()!=JsonToken.END_DOCUMENT)throw new IOException("Registre incomplet");
        }
        return part;
    }
    static final class Snapshot {
        final Part[] parts=new Part[FEEDS.length];
        final String[] states=new String[FEEDS.length];
        final Map<String,List<Listing>> stations=new LinkedHashMap<>();
        long updated;
        int fresh,retained;
        Snapshot(){Arrays.fill(states,"en attente");for(int i=0;i<parts.length;i++)parts[i]=new Part();}
        void assemble(){
            stations.clear();
            Set<String> seen=new HashSet<>();
            for(Part part:parts)for(Listing x:part.links.values()){
                // OLA publie des noms et des références de portails. Seul un direct
                // public indépendant portant exactement le même nom peut servir de secours.
                if(x.feed.equals("olapublic")&&!parts[1].names.contains(x.id))continue;
                if(!seen.add(x.feed.equals(VavooIndex.FEED)?VavooIndex.path(x.url):x.url))continue;
                stations.computeIfAbsent(x.id,k->new ArrayList<>()).add(x);
            }
            for(List<Listing> list:stations.values()){
                list.sort((a,b)->{
                    if(!a.feed.equals(b.feed))return Boolean.compare(VavooIndex.FEED.equals(b.feed),VavooIndex.FEED.equals(a.feed));
                    return Integer.compare(b.quality,a.quality);
                });
            }
        }
        List<Listing> find(String id){return stations.getOrDefault(id,Collections.emptyList());}
        void apply(Index ix){
            for(List<Listing> list:stations.values())for(Listing x:list){
                Station same=ix.byUrl.get(x.url);
                if(same!=null&&!same.id.equals(x.id))continue;
                String code=x.id.substring(0,2);
                String meta="#EXTINF:-1 tvg-country=\""+code+"\","+x.title;
                ix.add(x.feed,code,meta,x.url,x.group);
                if(VavooIndex.FEED.equals(x.feed)){
                    Station station=ix.byUrl.get(x.url);
                    if(station!=null)for(Part part:parts){
                        String logo=part.logos.get(x.id);
                        if(logo!=null)station.logo(logo);
                    }
                }
            }
        }
        String report(){
            int v=0,g=0,o=0;
            for(List<Listing> list:stations.values())for(Listing item:list){
                if("extra".equals(item.feed)||VavooIndex.FEED.equals(item.feed))v++;
                else if("vegeta".equals(item.feed))g++;
                else o++;
            }
            return "Répertoires TV   •   "+fresh+"/"+FEEDS.length+" actualisés\nRelais Vavoo   •   "+v+" liens publics"+(retained>0?" dont "+retained+" chaîne(s) françaises en cache (24 h)":"")+"\nVegeta TV   •   "+g+" liens directs\nOLA TV   •   "+o+" correspondance"+(o==1?"":"s")+" avec les directs publics de Velkara\n\n";
        }
    }
    static Part fetch(String base)throws IOException{
        boolean compressed=base.endsWith(".gz");
        try(Response r=LiveHttp.request(base,null,null)){
            if(r.body()==null)throw new IOException("Répertoire absent");
            InputStream raw=compressed?new ByteArrayInputStream(LiveHttp.bytes(r,2097152)):r.body().byteStream();
            try(InputStream limited=new FilterInputStream(compressed?new GZIPInputStream(raw):raw){
                int left=compressed?12582912:8388608;
                @Override public int read(byte[] b,int off,int len)throws IOException{
                    int n=super.read(b,off,len);
                    if(n>0&&(left-=n)<0)throw new IOException("Limite de lecture");
                    return n;
                }
            }){
                if(base.equals(VavooIndex.PRIMARY)||base.equals(VavooIndex.SECONDARY))return VavooIndex.parse(limited,base);
                return compressed?registry(limited,base.equals(VEGETA)):playlist(limited,base);
            }
        }
    }
    // Un seul téléchargement par catalogue, même quand deux zappings se chevauchent.
    static Snapshot update(boolean force){return update(force,false);}
    static synchronized Snapshot update(boolean force,boolean launch){
        Snapshot before=latest;
        long age=System.nanoTime()-before.updated;
        if(!launch&&before.updated!=0&&age<TimeUnit.SECONDS.toNanos(force?10:120))return before;
        List<Future<Part>> pending=new ArrayList<>();
        for(String url:FEEDS)pending.add(io.submit(()->fetch(url)));
        Snapshot next=new Snapshot();
        long stop=System.nanoTime()+TimeUnit.SECONDS.toNanos(launch?75:12);
        for(int i=0;i<pending.size();i++){
            Future<Part> future=pending.get(i);
            next.parts[i]=before.parts[i];
            try{
                Part p=future.get(Math.max(0,stop-System.nanoTime()),TimeUnit.NANOSECONDS);
                if(p.valid){next.parts[i]=p;next.fresh++;next.states[i]="OK";}
            }catch(InterruptedException e){Thread.currentThread().interrupt();return before;}
            catch(ExecutionException|TimeoutException e){
                next.states[i]=e instanceof TimeoutException?"délai":e.getCause().getClass().getSimpleName();
                future.cancel(true);
            }
        }
        next.assemble();next.retained=VavooIndex.retain(publicBackup,next,System.currentTimeMillis());next.updated=System.nanoTime();
        latest=next;return next;
    }
    static String kind(Source s){return LiveExtras.relay(s.feed,s.url)?"extra":s.feed;}
    static boolean relevant(Station s){
        if(!latest.find(s.id).isEmpty())return true;
        for(Source source:s.sources)if(online(source))return true;
        return s.code.equals("FR")&&BRAND.matcher(s.search).matches();
    }
    static List<Source> selection(Station s,Snapshot current){
        List<Source> out=new ArrayList<>();
        Set<String> seen=new HashSet<>();
        List<Listing> found=current.find(s.id);
        for(Source orig:s.sources){
            if(online(orig)){
                for(Listing x:found)if(x.feed.equals(kind(orig))&&seen.add(x.url))
                    out.add(Source.restore(x.url,x.feed,orig.score));
            }
            // Le même identifiant de lecture peut être annoncé sur les deux miroirs.
            if(VavooIndex.source(orig)&&seen.contains(VavooIndex.alternate(orig.url)))continue;
            if(seen.add(orig.url))out.add(orig);
        }
        for(Listing x:found)if(seen.add(x.url))out.add(Source.restore(x.url,x.feed,-10000));
        return out;
    }
    static int choose(List<Source> list,String folder,String preferred){
        int saved=0;
        for(int i=0;i<list.size();i++){
            Source s=list.get(i);
            if((LiveFolders.VAVOO.equals(folder)||LiveFolders.VEGETA.equals(folder))&&folder.equals(LiveExtras.label(s)))return i;
            if(s.url.equals(preferred))saved=i;
        }
        return saved;
    }
}
