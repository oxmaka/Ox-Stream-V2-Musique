package fr.ox.v2;

import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.util.*;
import org.json.*;
import static fr.ox.v2.AudioCatalog.*;

/** Index des éditions CC0 vérifiées. La recherche ne transmet rien au catalogue. */
final class MusicShelf {
    static final String PREFIX="cc0/";
    private static volatile MusicShelf instance;
    final List<Entry> artists=new ArrayList<>(),albums=new ArrayList<>(),tracks=new ArrayList<>();
    final Map<String,List<Entry>> discography=new LinkedHashMap<>(),contents=new LinkedHashMap<>();
    final Map<String,Entry> index=new LinkedHashMap<>();

    static synchronized MusicShelf get(Context c)throws IOException,JSONException{
        if(instance==null){
            try(InputStream in=c.getAssets().open("music-cc0.json");
                ByteArrayOutputStream data=new ByteArrayOutputStream()){
                byte[] buf=new byte[16384];
                for(int n;(n=in.read(buf))!=-1;)data.write(buf,0,n);
                instance=new MusicShelf(new JSONArray(data.toString("UTF-8")));
            }
        }
        return instance;
    }
    static String duration(int sec){return String.format(Locale.ROOT,"%d:%02d",sec/60,sec%60);}
    static String count(int n,String what){return n+" "+what+(n==1?"":"s");}
    static boolean belongs(Entry e){return e.id.startsWith(PREFIX)&&(e.type.equals(SONG)||e.type.equals(ARTIST)||e.type.equals(ALBUM));}
    static boolean stream(Entry e,String link){
        if(!SONG.equals(e.type)||!belongs(e)||!LiveGuide.safe(link))return false;
        int split=e.id.lastIndexOf('/');
        if(split<=PREFIX.length())return false;
        String id=e.id.substring(PREFIX.length(),split);
        if(!id.matches("[A-Za-z0-9_][A-Za-z0-9_.-]*")||!link.startsWith("https://archive.org/download/"+id+"/"))return false;
        Uri uri=Uri.parse(link);
        if(uri.getEncodedQuery()!=null||uri.getPath()==null||uri.getPath().contains("\\")||uri.getPath().contains("/../"))return false;
        String path=uri.getPath().toLowerCase(Locale.ROOT);
        return path.endsWith(".mp3")||path.endsWith(".flac");
    }
    private void register(Entry e)throws JSONException{
        if(index.put(e.key(),e)!=null)throw new JSONException("Doublon musical");
    }
    MusicShelf(JSONArray catalog)throws JSONException{
        Map<String,String> labels=new LinkedHashMap<>();
        for(int i=0;i<catalog.length();i++){
            JSONArray row=catalog.getJSONArray(i);
            String slug=row.getString(0),title=row.getString(1),artist=row.getString(2),genre=row.getString(3);
            String id=PREFIX+slug,by=PREFIX+LiveGuide.key(artist);
            String cover="https://archive.org/services/img/"+slug;
            JSONArray list=row.getJSONArray(4);
            List<Entry> songs=new ArrayList<>();
            for(int n=0;n<list.length();n++){
                JSONArray item=list.getJSONArray(n);
                String name=item.getString(0),performer=item.getString(4);
                String flac=item.getString(2),mp3=item.getString(3);
                String subtitle=(flac.isEmpty()?"MP3":"FLAC")+"  ·  "+duration(item.getInt(1))+"  ·  "+(performer.isEmpty()?artist:performer);
                String ref=id+"/"+Uri.encode(!mp3.isEmpty()?mp3:flac);
                Entry song=new Entry(SONG,ref,name,subtitle,cover);
                for(String path:new String[]{flac,mp3}){
                    if(path.isEmpty())continue;
                    String address="https://archive.org/download/"+slug+"/"+Uri.encode(path,"/");
                    if(!stream(song,address))throw new JSONException("Adresse musicale invalide");
                    song.links.add(address);
                }
                if(song.links.isEmpty())throw new JSONException("Aucune piste");
                register(song);songs.add(song);
            }
            if(songs.isEmpty())continue;
            Entry record=new Entry(ALBUM,id,title,artist+"  ·  "+count(songs.size(),"titre")+"  ·  "+genre,cover);
            register(record);albums.add(record);contents.put(id,songs);tracks.addAll(songs);
            labels.put(by,artist);discography.computeIfAbsent(by,k->new ArrayList<>()).add(record);
        }
        for(Map.Entry<String,String> row:labels.entrySet()){
            List<Entry> records=discography.get(row.getKey());
            int n=0;for(Entry record:records)n+=contents.get(record.id).size();
            Entry artist=new Entry(ARTIST,row.getKey(),row.getValue(),count(records.size(),"album")+"  ·  "+count(n,"titre"),records.get(0).art);
            register(artist);artists.add(artist);
        }
    }
    List<Entry> view(String type,String id){
        if("artists".equals(type))return artists;
        if("top".equals(type))return albums;
        if(ARTIST.equals(type))return discography.getOrDefault(id,Collections.emptyList());
        if(ALBUM.equals(type))return contents.getOrDefault(id,Collections.emptyList());
        List<Entry> result=new ArrayList<>();
        if(!"search".equals(type))return result;
        String query=LiveGuide.key(id);
        if(query.isEmpty())return result;
        for(List<Entry> part:Arrays.asList(artists,albums,tracks)){
            List<Entry> titles=new ArrayList<>(),other=new ArrayList<>();
            for(Entry item:part){
                String name=LiveGuide.key(item.name);
                if(name.equals(query))result.add(item);
                else if(name.contains(query))titles.add(item);
                else if(item.match.contains(query))other.add(item);
            }
            result.addAll(titles);result.addAll(other);
        }
        return result;
    }
}
