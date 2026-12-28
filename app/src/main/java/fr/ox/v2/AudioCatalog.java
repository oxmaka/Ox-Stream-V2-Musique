package fr.ox.v2;

import android.content.Context;
import android.net.Uri;
import android.util.AtomicFile;
import android.util.JsonReader;
import android.util.JsonToken;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
import okhttp3.Response;

/** Métadonnées publiques, sans exécution des pages ni des lecteurs des fournisseurs. */
final class AudioCatalog {
    static final String ZE="https://www.zeffyrmusic.com";
    static final String[] SERVERS={"de1","fi1","at1"};
    static final String RADIO="radio",LOCAL="local",SONG="titre",ALBUM="album",ARTIST="artiste";
    static final class Entry {
        final String type,id,name,note,art,match;
        final ArrayList<String> links=new ArrayList<>();
        Entry(String k,String ref,String label,String info,String logo){
            type=k;id=ref;name=label;note=info;art=logo;match=LiveGuide.key(label+" "+info);
        }
        String key(){return type+"/"+id;}
        boolean nativeAudio(){return type.equals(LOCAL)||type.equals(RADIO)||type.equals(SONG)&&MusicShelf.belongs(this)&&!links.isEmpty()&&MusicShelf.stream(this,links.get(0));}
        JSONArray json(){return new JSONArray().put(type).put(id).put(name).put(note).put(art).put(new JSONArray(links));}
        static Entry from(JSONArray r)throws JSONException{
            Entry x=new Entry(r.getString(0),r.getString(1),r.getString(2),r.getString(3),r.getString(4));
            JSONArray links=r.getJSONArray(5);
            for(int i=0;i<links.length()&&i<6;i++)if(LiveGuide.safe(links.getString(i)))x.links.add(links.getString(i));
            return x;
        }
    }
    static String encode(Collection<Entry> rows){
        JSONArray a=new JSONArray();for(Entry e:rows)a.put(e.json());return a.toString();
    }
    static List<Entry> decode(String data){
        List<Entry> list=new ArrayList<>();
        try{
            JSONArray a=new JSONArray(data);
            for(int i=0;i<a.length();i++)list.add(Entry.from(a.getJSONArray(i)));
        }catch(JSONException bad){list.clear();}
        return list;
    }
    static AtomicFile cache(Context c,String key){return new AtomicFile(new File(c.getCacheDir(),"ox-audio-"+key+".json"));}
    static List<Entry> cached(Context c,String key){
        try{return decode(new String(cache(c,key).readFully(),StandardCharsets.UTF_8));}
        catch(IOException e){return Collections.emptyList();}
    }
    static synchronized void remember(Context c,String key,List<Entry> items){
        if(items.isEmpty())return;
        AtomicFile f=cache(c,key);FileOutputStream stream=null;
        try{
            stream=f.startWrite();stream.write(encode(items).getBytes(StandardCharsets.UTF_8));f.finishWrite(stream);
        }catch(IOException e){if(stream!=null)f.failWrite(stream);}
    }
    static String text(JSONObject obj,String key){
        if(obj==null||obj.isNull(key))return "";
        String value=obj.optString(key,"").trim();
        return value.length()>220?"":value;
    }
    static String art(JSONObject row){
        for(String k:new String[]{"url_image","img_big","favicon"}){
            String url=row.optString(k,"");
            if(url.length()<510&&LiveGuide.safe(url))return url;
        }
        return "";
    }
    static final List<String> FRENCH=Arrays.asList("franceinter","franceinfo","rtl","europe1","rmc","nrj","nostalgie",
        "skyrock","funradio","cheriefm","rtl2","rfm","franceculture","francemusique","fip","mouv","radioclassique","rfimonde","tsfjazz","ouifm");
    static String stationKey(String name){
        String k=LiveGuide.key(name.replaceAll("(?i)\\s*[-–·(\\[]?\\s*(?:hd|hq|flac|mp3|aac\\+?|hifi|[1-9][0-9]{1,2}\\s*k(?:b(?:ps|/s)?)?)\\s*[)\\]]?\\s*$",""));
        if(k.equals("rmcinfotalksport")||k.equals("rmcinfo"))return "rmc";
        if(k.equals("nrjfrance"))return "nrj";
        return k;
    }
    static int rank(Entry e){
        int i=FRENCH.indexOf(e.id.substring(3));
        return e.id.startsWith("FR/")&&i>=0?i:100;
    }
    static List<Entry> radio(Reader source)throws IOException{
        LinkedHashMap<String,Entry> rows=new LinkedHashMap<>();
        Map<String,Integer> rates=new HashMap<>();
        try(JsonReader in=new JsonReader(source)){
            in.beginArray();
            int n=0;
            while(in.hasNext()){
                if(++n>5000)throw new IOException("Annuaire trop grand");
                in.beginObject();
                String name="",cc="",url="",resolved="",img="",codec="";
                int bits=0;boolean ok=true;
                while(in.hasNext()){
                    String key=in.nextName();
                    if(in.peek()==JsonToken.NULL){in.skipValue();continue;}
                    switch(key){
                        case "name":name=in.nextString().replaceAll("\\s+"," ").trim();break;
                        case "countrycode":cc=LiveGuide.cc(in.nextString());break;
                        case "url_resolved":resolved=in.nextString();break;
                        case "url":url=in.nextString();break;
                        case "codec":codec=in.nextString().toUpperCase(Locale.ROOT);break;
                        case "favicon":img=in.nextString();break;
                        case "bitrate":bits=in.nextInt();break;
                        case "lastcheckok":ok=in.nextInt()==1;break;
                        default:in.skipValue();
                    }
                }
                in.endObject();
                if(!ok||name.length()>120||name.isEmpty()||!codec.matches("MP3|AAC\\+?|FLAC|OGG|OPUS|VORBIS|MPEG|ALAC"))continue;
                if(cc.isEmpty())cc="ZZ";
                String k=stationKey(name);if(k.isEmpty())continue;
                String id=cc+"/"+k;
                Entry entry=rows.get(id);
                int rating=(codec.equals("FLAC")?100000:0)+Math.min(4096,Math.max(0,bits));
                for(String path:new String[]{resolved,url}){
                    if(!LiveGuide.safe(path)||path.length()>950||path.matches("(?i).*\\.(?:pls|m3u|asx|html?)(?:\\?.*)?$"))continue;
                    if(entry==null||rates.get(id)<rating){
                        String meta=LiveGuide.countryName(cc)+"  ·  "+codec+(bits>0&&bits<5000?"  ·  "+bits+" kb/s":"");
                        Entry next=new Entry(RADIO,id,name,meta,img.length()<510&&LiveGuide.safe(img)?img:entry==null?"":entry.art);
                        if(entry!=null)next.links.addAll(entry.links);
                        rows.put(id,next);entry=next;rates.put(id,rating);
                    }
                    if(!entry.links.contains(path)&&entry.links.size()<12){
                        entry.links.add(path);rates.put("url:"+path,rating);
                    }
                }
            }
            in.endArray();
        }
        List<Entry> output=new ArrayList<>(rows.values());
        for(Entry e:output){
            e.links.sort((a,b)->Integer.compare(rates.get("url:"+b),rates.get("url:"+a)));
            if(e.links.size()>6)e.links.subList(6,e.links.size()).clear();
        }
        output.sort(Comparator.comparingInt(AudioCatalog::rank));
        return output;
    }
    static List<Entry> combined(List<Entry> primary,List<Entry> additional){
        LinkedHashMap<String,Entry> unique=new LinkedHashMap<>();
        for(Entry item:primary)unique.put(item.key(),item);
        for(Entry item:additional){
            Entry existing=unique.get(item.key());
            if(existing==null){unique.put(item.key(),item);continue;}
            for(String url:item.links)if(existing.links.size()<6&&!existing.links.contains(url))existing.links.add(url);
        }
        List<Entry> result=new ArrayList<>(unique.values());
        result.sort(Comparator.comparingInt(AudioCatalog::rank));return result;
    }
    static List<Entry> stations(String zone,String query,java.util.function.Consumer<List<Entry>> preview)throws IOException{
        if(!"fr".equals(zone)||!query.isEmpty())return request(zone,query);
        // Les deux tris de Radio Browser ne renvoient pas les mêmes radios locales.
        List<Entry> ranked;
        try{ranked=request("votes","");}catch(IOException ex){return request("fr","");}
        preview.accept(ranked);
        try{
            List<Entry> copy=new ArrayList<>(ranked.size());
            for(Entry item:ranked){
                Entry entry=new Entry(RADIO,item.id,item.name,item.note,item.art);
                entry.links.addAll(item.links);copy.add(entry);
            }
            return combined(copy,request("fr",""));
        }catch(IOException ex){return ranked;}
    }
    private static List<Entry> request(String zone,String query)throws IOException{
        String path="/json/stations/search?hidebroken=true&order=clickcount&reverse=true&limit="+(query.isEmpty()?"3000":"500");
        if(zone.equals("votes"))path="/json/stations/search?countrycode=FR&hidebroken=true&order=votes&reverse=true&limit=2000";
        if(zone.equals("fr"))path+="&countrycode=FR";
        if(zone.equals("flac"))path+="&codec=FLAC";
        if(!query.isEmpty())path+="&name="+Uri.encode(query);
        for(String server:SERVERS){
            try(Response r=LiveHttp.request("https://"+server+".api.radio-browser.info"+path,null,null)){
                if(r.body()==null)continue;
                List<Entry> rows=radio(new InputStreamReader(new ByteArrayInputStream(LiveHttp.bytes(r,7200000)),StandardCharsets.UTF_8));
                if(!rows.isEmpty()||!query.isEmpty())return rows;
            }catch(IOException|RuntimeException ignored){}
        }
        throw new IOException("Radio Browser indisponible");
    }
    static List<Entry> music(String kind,String term)throws Exception{
        String path;
        if(kind.equals("search")&&term.length()<=100&&!term.trim().isEmpty())path="/search/"+Uri.encode(term);
        else if(kind.equals("top"))path="/albums";
        else if(term.matches("[1-9][0-9]{0,10}")&&(kind.equals(ARTIST)||kind.equals(ALBUM)))
            path=(kind.equals(ARTIST)?"/artist/":"/api/json/playlist/")+term;
        else throw new IOException("Fiche musicale invalide");
        try(Response r=LiveHttp.request(ZE+path,null,null)){
            if(!r.request().url().host().equals("www.zeffyrmusic.com"))throw new IOException();
            return parseMusic(new String(LiveHttp.bytes(r,4000000),StandardCharsets.UTF_8),kind,term);
        }
    }
    static List<Entry> parseMusic(String raw,String kind,String term)throws Exception{
        LinkedHashMap<String,Entry> out=new LinkedHashMap<>();
        if(kind.equals(ALBUM)){
            JSONObject data=new JSONObject(raw);
            if(!term.equals(text(data,"id_playlist")))throw new IOException("Autre album");
            addRows(out,data.optJSONArray("tab_video"),SONG);
        }else{
            int from=raw.indexOf("<script id=\"ng-state\" type=\"application/json\">");
            if(from<0)throw new IOException("Catalogue indisponible");
            from=raw.indexOf('>',from)+1;int end=raw.indexOf("</script>",from);
            if(end<from)throw new IOException();
            JSONObject page=new JSONObject(raw.substring(from,end));
            if(kind.equals(ARTIST)){
                JSONObject artist=page.getJSONObject("artist-"+term);
                if(!term.equals(text(artist,"id_artiste")))throw new IOException();
                addRows(out,artist.optJSONArray("list_albums"),ALBUM);
            }else if(kind.equals("top"))addRows(out,page.getJSONObject("homeData").optJSONArray("top_albums"),ALBUM);
            else{
                JSONObject group=page.optJSONObject("search-"+term);
                if(group==null)for(Iterator<String> it=page.keys();it.hasNext();){
                    String k=it.next();if(k.startsWith("search-")){group=page.optJSONObject(k);break;}
                }
                if(group==null)throw new IOException("Recherche indisponible");
                addRows(out,group.optJSONArray("artistes"),ARTIST);
                addRows(out,group.optJSONArray("morceaux"),SONG);
                JSONArray more=group.optJSONArray("reponses");
                if(more!=null)for(int i=0;i<more.length();i++){
                    JSONObject r=more.optJSONObject(i);if(r==null)continue;
                    if("playlist".equals(text(r,"type"))){
                        JSONObject p=r.optJSONObject("playlist");
                        if(p!=null&&p.optJSONObject("titre")!=null){
                            JSONObject item=new JSONObject().put("id_playlist",text(r,"id_playlist")).put("titre",text(p.optJSONObject("titre"),"fr")).put("artiste","Playlist");
                            addRows(out,new JSONArray().put(item),ALBUM);
                        }
                    }
                    addRows(out,r.optJSONArray("morceaux"),SONG);
                }
                addRows(out,group.optJSONArray("albums"),ALBUM);
            }
        }
        return new ArrayList<>(out.values());
    }
    static void addRows(Map<String,Entry> out,JSONArray array,String type){
        if(array==null)return;
        for(int i=0;i<array.length()&&i<1500;i++){
            JSONObject row=array.optJSONObject(i);if(row==null)continue;
            String id=text(row,type.equals(SONG)?"key":type.equals(ARTIST)?"id_artiste":"id_playlist");
            if(!id.matches(type.equals(SONG)?"[a-zA-Z0-9_-]{11}":"[1-9][0-9]{0,10}"))continue;
            String performer=text(row,"artiste");
            String name=type.equals(ARTIST)?performer:text(row,"titre");
            if(name.isEmpty())continue;
            String note=type.equals(ARTIST)?"Artiste  ·  Voir les albums":performer+"  ·  Album";
            if(SONG.equals(type)){
                int seconds=row.optInt("duree",0);
                note=performer+(seconds>0?"  ·  "+MusicShelf.duration(seconds):"");
            }
            Entry e=new Entry(type,id,name,note,art(row));out.putIfAbsent(e.key(),e);
        }
    }
}
