package fr.ox.v2;

import android.content.Context;
import android.net.Uri;
import android.util.AtomicFile;
import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import java.io.*;
import java.util.*;
import org.json.*;
import okhttp3.*;
import static fr.ox.v2.AudioCatalog.*;

/** Listes de métadonnées. Une URL importée ne devient jamais une adresse de flux. */
final class MusicLists {
    static final int PICK=354,MAX=500;
    static final String MISSING="music-missing";
    static final String LIST="music-list",ITEM="music-ref";
    final List<Entry> tracks=new ArrayList<>();
    String title="Playlist",id="",start="";
    boolean partial;
    static final class Link {
        String list="",video="";
        static Link parse(String raw){
            Link result=new Link();
            if(raw==null||raw.length()>2048)return result;
            String value=raw.trim().replace("\\&","&").replace("\\_","_").replace("&amp;","&");
            if(value.matches("(?:www\\.|m\\.|music\\.)?youtube\\.com/.*|youtu\\.be/.*"))value="https://"+value;
            Uri u=Uri.parse(value);
            if(!"https".equals(u.getScheme())||u.getHost()==null||!u.getHost().equals(u.getEncodedAuthority()))return result;
            boolean shortUrl="youtu.be".equals(u.getHost());
            if(!shortUrl&&!Arrays.asList("www.youtube.com","m.youtube.com","music.youtube.com","youtube.com").contains(u.getHost()))return result;
            if(!shortUrl&&!"/watch".equals(u.getPath())&&!"/playlist".equals(u.getPath()))return result;
            String v=shortUrl?u.getLastPathSegment():u.getQueryParameter("v"),list=u.getQueryParameter("list");
            if(list!=null&&list.matches("[a-zA-Z0-9_-]{10,100}"))result.list=list;
            if(VideoSearch.validId(v))result.video=v;
            return result;
        }
    }
    static String label(String s){return VideoSearch.clean(s==null?"":s);}
    void add(String song,String artist,String video){
        if(tracks.size()>=MAX){partial=true;return;}
        song=label(song);artist=label(artist);
        if(song.isEmpty())return;
        if(VideoSearch.validId(video))tracks.add(new Entry(VideoSearch.HIT,video,song,artist,VideoSearch.image(video)));
        else tracks.add(new Entry(ITEM,UUID.nameUUIDFromBytes((song+"\n"+artist).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString(),song,artist,""));
    }
    // La page mobile peut contenir du JSON dans une chaîne JS. Ne jamais exécuter le script distant.
    static String initialData(String raw)throws IOException{
        String value=raw.trim();
        if(!value.startsWith("'"))return value;
        StringBuilder json=new StringBuilder(value.length()/2);
        for(int p=1;p<value.length();p++){
            char ch=value.charAt(p);
            if(ch=='\'')return json.toString();
            if(ch=='\\'){
                if(++p>=value.length())throw new IOException();
                ch=value.charAt(p);
                if(ch=='x'||ch=='u'){
                    int count=ch=='x'?2:4,code=0;
                    while(count-->0){
                        if(++p>=value.length())throw new IOException();
                        int digit=Character.digit(value.charAt(p),16);
                        if(digit<0)throw new IOException();
                        code=code*16+digit;
                    }
                    ch=(char)code;
                }else if(ch=='n')ch='\n';
                else if(ch=='t')ch='\t';
                else if(ch=='r')ch='\r';
                else if(ch!='\\'&&ch!='/'&&ch!='"'&&ch!='\'')throw new IOException();
            }
            json.append(ch);
        }
        throw new IOException("Données incomplètes");
    }
    static MusicLists fromHtml(String html,Link source)throws Exception{
        String tag="var ytInitialData = ";int at=html.indexOf(tag);
        if(at<0)throw new IOException("Catalogue indisponible");
        int end=html.indexOf("</script>",at);
        if(end<=at)throw new IOException();
        JSONObject page=new JSONObject(initialData(html.substring(at+tag.length(),end)));
        MusicLists out=new MusicLists();out.id=source.list;out.start=source.video;
        JSONObject metadata=page.optJSONObject("metadata"),header=page.optJSONObject("header");
        JSONObject info=metadata==null?null:metadata.optJSONObject("playlistMetadataRenderer");
        JSONObject top=header==null?null:header.optJSONObject("pageHeaderRenderer");
        if(info!=null)out.title=label(info.optString("title","Playlist"));
        else if(top!=null)out.title=label(top.optString("pageTitle","Playlist"));
        out.extract(page.getJSONObject("contents"),0);
        if(out.tracks.isEmpty())throw new IOException("Playlist indisponible");
        return out;
    }
    private void extract(Object node,int depth){
        if(node==null||depth>21)return;
        if(node instanceof JSONArray){
            JSONArray arr=(JSONArray)node;
            for(int i=0;i<arr.length()&&i<MAX+2;i++)extract(arr.opt(i),depth+1);
            if(arr.length()>MAX)partial=true;
        }else if(node instanceof JSONObject){
            JSONObject o=(JSONObject)node;
            if(o.has("continuationItemRenderer")){partial=true;return;}
            JSONObject card=o.optJSONObject("lockupViewModel");
            if(card!=null){
                if(!"LOCKUP_CONTENT_TYPE_VIDEO".equals(card.optString("contentType")))return;
                try{
                    String v=card.getString("contentId");
                    if(!VideoSearch.validId(v))return;
                    JSONObject details=card.getJSONObject("metadata").getJSONObject("lockupMetadataViewModel");
                    String artist="";
                    try{artist=details.getJSONObject("metadata").getJSONObject("contentMetadataViewModel").getJSONArray("metadataRows")
                        .getJSONObject(0).getJSONArray("metadataParts").getJSONObject(0).getJSONObject("text").optString("content");}catch(JSONException ignored){}
                    add(details.getJSONObject("title").getString("content"),artist,v);
                }catch(JSONException ignored){}
                return;
            }
            JSONObject legacy=o.optJSONObject("playlistVideoRenderer");
            if(legacy!=null){
                try{
                    String video=legacy.getString("videoId");
                    if(VideoSearch.validId(video))add(legacy.getJSONObject("title").getJSONArray("runs").getJSONObject(0).getString("text"),"",video);
                }catch(JSONException ignored){}
                return;
            }
            for(String key:CONTAINERS)if(o.has(key))extract(o.opt(key),depth+1);
        }
    }
    static final String[] CONTAINERS={"contents","twoColumnBrowseResultsRenderer","singleColumnBrowseResultsRenderer",
        "tabs","tabRenderer","content","sectionListRenderer","itemSectionRenderer","richGridRenderer","richItemRenderer","playlistVideoListRenderer"};
    static MusicLists fromFeed(String text,Link source)throws Exception{
        if(text.toUpperCase(Locale.ROOT).contains("<!DOCTYPE"))throw new IOException();
        MusicLists out=new MusicLists();out.id=source.list;out.start=source.video;out.partial=true;
        XmlPullParser xml=Xml.newPullParser();xml.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES,true);
        xml.setInput(new StringReader(text));
        boolean within=false;String song="",artist="",video="";
        for(int e=xml.next();e!=XmlPullParser.END_DOCUMENT;e=xml.next()){
            String name=xml.getName();
            if(e==XmlPullParser.START_TAG){
                if("entry".equals(name)){within=true;song=artist=video="";}
                else if("title".equals(name)){
                    if(within)song=xml.nextText();else out.title=label(xml.nextText());
                }else if(within&&"name".equals(name))artist=xml.nextText();
                else if(within&&"videoId".equals(name))video=xml.nextText();
            }else if(e==XmlPullParser.END_TAG&&"entry".equals(name)){
                if(VideoSearch.validId(video))out.add(song,artist,video);
                within=false;
            }
        }
        if(out.tracks.isEmpty())throw new IOException("Playlist non publique ou vide");
        return out;
    }
    static MusicLists fetch(Link link)throws Exception{
        if(!link.list.matches("[a-zA-Z0-9_-]{10,100}"))throw new IOException();
        try(Response r=LiveHttp.request("https://www.youtube.com/playlist?list="+link.list,null,null)){
            if(!Arrays.asList("www.youtube.com","m.youtube.com").contains(r.request().url().host()))throw new IOException();
            return fromHtml(new String(LiveHttp.bytes(r,4250000),"UTF-8"),link);
        }catch(Exception unavailable){
            try(Response r=LiveHttp.request("https://www.youtube.com/feeds/videos.xml?playlist_id="+link.list,null,null)){
                if(!"www.youtube.com".equals(r.request().url().host()))throw new IOException();
                return fromFeed(new String(LiveHttp.bytes(r,500000),"UTF-8"),link);
            }
        }
    }
    static List<String> fields(String line){
        List<String> list=new ArrayList<>();StringBuilder part=new StringBuilder();boolean quoted=false;
        for(int i=0;i<line.length();i++){
            char ch=line.charAt(i);
            if(ch=='"'){
                if(quoted&&i+1<line.length()&&line.charAt(i+1)=='"'){part.append('"');i++;}
                else quoted=!quoted;
            }else if(ch==','&&!quoted){list.add(part.toString().trim());part.setLength(0);}
            else part.append(ch);
        }
        if(quoted)return Collections.emptyList();
        list.add(part.toString().trim());return list;
    }
    static MusicLists file(String raw,String name)throws IOException{
        if(raw.length()>2000000||raw.indexOf(0)>=0)throw new IOException("Fichier incompatible");
        MusicLists out=new MusicLists();
        out.title=label(name.replaceFirst("(?i)\\.(?:m3u8?|csv|jspf|json)$",""));if(out.title.isEmpty())out.title="Playlist importée";
        out.id=UUID.nameUUIDFromBytes(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        if(raw.replaceFirst("^\\ufeff","").trim().startsWith("{")){
            try{
                JSONObject p=new JSONObject(raw.replaceFirst("^\\ufeff","").trim()).getJSONObject("playlist");
                boolean nuclear=p.has("items");
                String title=label(p.optString(nuclear?"name":"title",""));
                if(!title.isEmpty())out.title=title;
                JSONArray tracks=p.getJSONArray(nuclear?"items":"track");
                out.partial=tracks.length()>MAX;
                for(int i=0;i<Math.min(MAX,tracks.length());i++){
                    JSONObject song=tracks.optJSONObject(i);
                    if(nuclear&&song!=null)song=song.optJSONObject("track");
                    if(song==null||song.isNull("title")){out.partial=true;continue;}
                    String artist=song.optString("creator","");
                    if(nuclear){
                        List<String> names=new ArrayList<>();
                        JSONArray namesJson=song.optJSONArray("artists");
                        if(namesJson!=null)for(int n=0;n<Math.min(namesJson.length(),24);n++){
                            JSONObject value=namesJson.optJSONObject(n);
                            if(value!=null&&!value.isNull("name"))names.add(label(value.optString("name")));
                        }
                        artist=android.text.TextUtils.join(", ",names);
                    }
                    out.add(song.optString("title"),artist,"");
                }
            }catch(JSONException|StackOverflowError bad){throw new IOException("Format de playlist inconnu");}
            if(out.tracks.isEmpty())throw new IOException("Liste vide");
            return out;
        }
        BufferedReader reader=new BufferedReader(new StringReader(raw.replaceFirst("^\\ufeff","").trim()));
        String first=reader.readLine();if(first==null)throw new IOException();
        List<String> header=fields(first);
        boolean m3u=first.startsWith("#EXTM3U")||first.startsWith("#EXTINF:");
        if(!m3u&&name.matches("(?i).*\\.m3u8?")&&!first.contains(","))m3u=true;
        int url=header.indexOf("URL"),youtube=header.indexOf("YouTube Video ID");
        if(url<0)url=header.indexOf("Track URI");
        int title=header.indexOf("Title"),artist=header.indexOf("Artist");
        int playlist=header.indexOf("playlist_name");
        if(header.contains("song_id")&&header.contains("name")){
            title=header.indexOf("name");artist=header.indexOf("artists");youtube=header.indexOf("song_id");
        }else if(header.contains("MediaId")&&header.contains("Artists")){
            artist=header.indexOf("Artists");youtube=header.indexOf("MediaId");playlist=header.indexOf("PlaylistName");
        }
        if(header.contains("Track name")&&header.contains("Artist name")){
            title=header.indexOf("Track name");artist=header.indexOf("Artist name");playlist=header.indexOf("Playlist name");
        }
        if(title<0){title=header.indexOf("Track Name");artist=header.indexOf("Artist Name(s)");}
        if(!m3u&&(title<0||artist<0))throw new IOException("Format CSV inconnu");
        String pending="";
        for(String line=m3u?first:reader.readLine();line!=null;line=reader.readLine()){
            if(out.tracks.size()==MAX){out.partial=true;break;}
            line=line.trim();if(line.isEmpty()||line.length()>8192)continue;
            if(m3u){
                if(line.startsWith("#EXT-X-"))throw new IOException("Format HLS incompatible");
                if(line.startsWith("#PLAYLIST:")){out.title=label(line.substring(10));continue;}
                if(line.startsWith("#EXTINF:")&&line.indexOf(',')>=0){pending=line.substring(line.indexOf(',')+1);continue;}
                if(line.startsWith("#"))continue;
                String[] parts=pending.split(" - ",2);
                if(!pending.isEmpty())out.add(parts[parts.length-1],parts.length==2?parts[0]:"",Link.parse(line).video);
                else if(!line.contains("://")&&line.matches("(?i).*\\.(?:mp3|wav|flac|m4a|aac|ogg|opus)$")){
                    String base=line.replace('\\','/');
                    out.add(base.substring(base.lastIndexOf('/')+1),"","");
                }
                pending="";
            }else{
                List<String> cells=fields(line);
                while(cells.isEmpty()&&line.length()<8192){
                    String extra=reader.readLine();if(extra==null)break;
                    line+=" "+extra;cells=fields(line);
                }
                if(cells.size()<=Math.max(artist,title)){out.partial=true;continue;}
                if(out.tracks.isEmpty()&&playlist>=0&&playlist<cells.size()&&!cells.get(playlist).isEmpty())out.title=label(cells.get(playlist));
                String video=youtube>=0&&youtube<cells.size()?cells.get(youtube):
                    url>=0&&url<cells.size()?Link.parse(cells.get(url)).video:"";
                if(video.startsWith("'-")&&VideoSearch.validId(video.substring(1)))video=video.substring(1);
                out.add(cells.get(title),cells.get(artist),video);
            }
        }
        if(out.tracks.isEmpty())throw new IOException("Fichier vide ou format non pris en charge");
        return out;
    }
    static String cell(String raw){
        String text=label(raw);
        if(!text.isEmpty()&&"=+-@".indexOf(text.charAt(0))>=0)text="'"+text;
        return "\""+text.replace("\"","\"\"")+"\"";
    }
    String csv(){
        StringBuilder text=new StringBuilder("Title,Artist,Album,YouTube Video ID\r\n");
        for(Entry item:tracks){
            String artist=item.note;
            if(LOCAL.equals(item.type)){
                if(artist.startsWith("Dossier  ·  ")||artist.equals("Mes fichiers")||artist.equals("Sur cet appareil"))artist="";
                else artist=artist.split("  ·  ",2)[0];
            }else if(SONG.equals(item.type)&&MusicShelf.belongs(item)){
                String[] parts=item.note.split("  ·  ",3);
                if(parts.length==3)artist=parts[2];
            }
            text.append(cell(item.name)).append(',').append(cell(artist)).append(",,");
            if(VideoSearch.video(item)&&VideoSearch.validId(item.id))text.append(cell(item.id));
            text.append("\r\n");
        }
        return text.toString();
    }
    static MusicLists readFile(Context context,Uri uri)throws IOException{
        if(uri==null||!"content".equals(uri.getScheme()))throw new IOException();
        String name="Playlist importée";
        try(android.database.Cursor cursor=context.getContentResolver().query(uri,
                new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(cursor!=null&&cursor.moveToFirst()&&!cursor.isNull(0))name=cursor.getString(0);
        }catch(RuntimeException ignored){}
        try(InputStream in=context.getContentResolver().openInputStream(uri);
                ByteArrayOutputStream data=new ByteArrayOutputStream()){
            if(in==null)throw new IOException();
            byte[] buf=new byte[8192];
            for(int n;(n=in.read(buf))!=-1;){
                if(data.size()+n>2000000)throw new IOException("Liste trop grande");
                data.write(buf,0,n);
            }
            return file(data.toString("UTF-8"),name);
        }
    }
    static String key(String artist,String song){
        String who=LiveGuide.key(artist.replaceFirst("(?i) +Officiel$","").replaceFirst("(?i)\\s+-\\s+Topic$",""));
        String what=LiveGuide.key(song);
        return who.isEmpty()||what.isEmpty()?"":who+"/"+what;
    }
    void matchLocal(List<Entry> local){
        Map<String,Entry> candidates=new HashMap<>();
        Set<String> duplicates=new HashSet<>();
        for(Entry x:local){
            if(!LOCAL.equals(x.type)||!x.id.startsWith("content://"))continue;
            String k;
            if(x.note.equals("Mes fichiers")||x.note.startsWith("Dossier  ·  ")){
                String filename="file/"+x.name.toLowerCase(Locale.ROOT);
                if(candidates.put(filename,x)!=null)duplicates.add(filename);
                String[] file=x.name.replaceFirst("(?i)\\.(?:mp3|wav|flac|m4a|aac|ogg|opus)$","")
                    .replaceFirst("^\\d{1,3}[ ._-]+","").split(" - ",2);
                if(file.length!=2)continue;
                k=key(file[0],file[1]);
            }else k=key(x.note.split("  ·  ",2)[0],x.name);
            if(!k.isEmpty()&&candidates.put(k,x)!=null)duplicates.add(k);
        }
        for(int i=0;i<tracks.size();i++){
            Entry x=tracks.get(i);
            if(x.nativeAudio())continue;
            String k=x.note.isEmpty()?"file/"+x.name.toLowerCase(Locale.ROOT):key(x.note,x.name);
            if(!duplicates.contains(k)&&candidates.containsKey(k)){
                Entry localFile=candidates.get(k);
                tracks.set(i,new Entry(LOCAL,localFile.id,x.name,x.note.isEmpty()?"Sur l’appareil":x.note+"  ·  Sur l’appareil",""));
            }
        }
    }
    void matchLibrary(MusicShelf library){
        Map<String,Entry> candidates=new HashMap<>();
        Set<String> duplicates=new HashSet<>();
        for(Entry x:library.tracks){
            String[] parts=x.note.split("  ·  ",3);
            if(parts.length<3)continue;
            String key=key(parts[2],x.name);if(key.isEmpty())continue;
            if(candidates.put(key,x)!=null)duplicates.add(key);
        }
        for(int i=0;i<tracks.size();i++){
            Entry x=tracks.get(i);
            if(VideoSearch.ready(x)||x.note.isEmpty())continue;
            String key=key(x.note,x.name);
            if(!duplicates.contains(key)&&candidates.containsKey(key))tracks.set(i,candidates.get(key));
        }
    }
    static AtomicFile path(Context c,String key)throws IOException{
        if(!key.matches("[A-Za-z0-9_-]{10,100}"))throw new IOException();
        return new AtomicFile(new File(c.getFilesDir(),"playlist-"+key+".json"));
    }
    Entry reference(){
        return new Entry(LIST,id,title,"Playlist  ·  "+MusicShelf.count(tracks.size(),"titre")+(partial?"  ·  Extrait":""),"");
    }
    void save(Context c)throws IOException{
        AtomicFile file=path(c,id);FileOutputStream stream=file.startWrite();
        try{
            stream.write(encode(tracks).getBytes("UTF-8"));file.finishWrite(stream);
        }catch(IOException err){file.failWrite(stream);throw err;}
    }
    static MusicLists reopen(Context c,Entry e)throws IOException{
        MusicLists list=new MusicLists();list.id=e.id;list.title=e.name;list.partial=e.note.endsWith("Extrait");
        list.tracks.addAll(decode(new String(path(c,e.id).readFully(),"UTF-8")));
        if(list.tracks.isEmpty())throw new IOException();
        return list;
    }
}
