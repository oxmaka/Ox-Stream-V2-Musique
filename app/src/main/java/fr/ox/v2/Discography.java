package fr.ox.v2;

import android.net.Uri;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
import okhttp3.*;
import static fr.ox.v2.AudioCatalog.*;

/** Discographies publiques. Les URL de préécoute et de flux ne sont jamais utilisées. */
final class Discography {
    static final String[] SOURCE={"Deezer","iTunes","MusicBrainz"};
    static final String DZ="https://api.deezer.com/",IT="https://itunes.apple.com/",MB="https://musicbrainz.org/ws/2/";
    static final String PREFIX="disc/";
    static long last;
    static synchronized void limit()throws InterruptedException{
        long delay=1100+last-android.os.SystemClock.elapsedRealtime();
        if(delay>0)Thread.sleep(delay);
        last=android.os.SystemClock.elapsedRealtime();
    }
    static JSONObject fetch(String url)throws Exception{
        if(url.startsWith(MB))limit();
        else if(!url.startsWith(DZ)&&!url.startsWith(IT))throw new IOException();
        Request request=new Request.Builder().url(url)
            .header("User-Agent","OxStream/2.26.4 ( https://github.com/oxmaka/Ox-Stream )")
            .header("Accept","application/json").build();
        try(Response r=LiveHttp.client.newCall(request).execute()){
            if(!r.isSuccessful())throw new IOException("Catalogue indisponible");
            return new JSONObject(new String(LiveHttp.bytes(r,2700000),StandardCharsets.UTF_8));
        }
    }
    static String id(Entry x)throws IOException{
        if(!x.id.matches("disc/(?:[01]/[0-9]{1,14}|2/[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12})"))throw new IOException();
        return x.id.substring(7);
    }
    static String str(JSONObject x,String k){return x==null||x.isNull(k)?"":VideoSearch.clean(x.optString(k,""));}
    static String artistUrl(int n,String q){
        String term=Uri.encode(q);
        if(n==0)return DZ+"search/artist?q="+term+"&limit=25";
        if(n==1)return IT+"search?term="+term+"&country=fr&entity=musicArtist&limit=25";
        return MB+"artist/?query="+Uri.encode("artist:\""+q.replace("\"","").replace("\\","")+"\"")+"&fmt=json&limit=25";
    }
    static String albumUrl(Entry artist)throws IOException{
        String ref=id(artist);
        switch(artist.id.charAt(5)){
            case '0':return DZ+"artist/"+ref+"/albums?limit=100";
            case '1':return IT+"lookup?id="+ref+"&entity=album&country=fr&limit=100";
            default:return MB+"release?artist="+ref+"&fmt=json&limit=100&status=official&type=album";
        }
    }
    static String tracksUrl(Entry album)throws IOException{
        String ref=id(album);
        switch(album.id.charAt(5)){
            case '0':return DZ+"album/"+ref+"/tracks?limit=500";
            case '1':return IT+"lookup?id="+ref+"&entity=song&country=fr&limit=500";
            default:return MB+"release/"+ref+"?fmt=json&inc=recordings+artist-credits";
        }
    }
    static List<Entry> cards(int n,JSONObject obj,Entry owner)throws Exception{
        List<Entry> out=new ArrayList<>();
        boolean album=owner!=null;
        JSONArray array=obj.getJSONArray(n==0?"data":n==1?"results":album?"releases":"artists");
        Set<String> seen=new HashSet<>();
        for(int i=0;i<array.length()&&i<110;i++){
            JSONObject row=array.optJSONObject(i);if(row==null)continue;
            String name=str(row,n==1?(album?"collectionName":"artistName"):(album?"title":"name"));
            String ref=str(row,n==1?(album?"collectionId":"artistId"):"id");
            if(name.isEmpty()||ref.isEmpty()||!seen.add(ref))continue;
            String art=n==0?str(row,album?"cover_medium":"picture_medium"):n==1?str(row,"artworkUrl100"):"";
            if(!art.matches("https://(?:[a-z0-9-]+\\.dzcdn\\.net|[a-z0-9-]+\\.mzstatic\\.com)/[^\\s]+"))art="";
            String date=str(row,n==0?"release_date":n==1?"releaseDate":"date");
            String more=str(row,n==1?"primaryGenreName":"disambiguation");
            String note=album?owner.name:"";
            if(album&&date.length()>=4)note+="  ·  "+date.substring(0,4);
            if(!album&&!more.isEmpty())note=more;
            if(!note.isEmpty())note+="  ·  ";
            Entry card=new Entry(album?ALBUM:ARTIST,PREFIX+n+"/"+ref,name,note+SOURCE[n],art);
            try{id(card);out.add(card);}catch(IOException ignored){}
        }
        return out;
    }
    static List<Entry> artists(String q,int first)throws Exception{
        for(int offset=0;offset<3;offset++){
            int n=(first+offset)%3;
            try{
                List<Entry> rows=cards(n,fetch(artistUrl(n,q)),null);
                if(!rows.isEmpty())return rows;
            }catch(InterruptedException stopped){throw stopped;}catch(Exception ignored){}
        }
        throw new IOException("Artiste introuvable");
    }
    static List<Entry> albums(Entry x)throws Exception{return cards(x.id.charAt(5)-'0',fetch(albumUrl(x)),x);}
    static MusicLists tracks(Entry x)throws Exception{return parseTracks(x,fetch(tracksUrl(x)));}
    static MusicLists parseTracks(Entry album,JSONObject obj)throws Exception{
        int n=album.id.charAt(5)-'0';
        MusicLists list=new MusicLists();
        String owner=album.note.split("  ·  ",2)[0];
        list.title=album.name+"  /  "+owner;
        list.id=UUID.nameUUIDFromBytes(album.id.getBytes(StandardCharsets.UTF_8)).toString();
        JSONArray media=obj.optJSONArray("media");
        int discs=n==2?media.length():1;
        for(int d=0;d<discs;d++){
            JSONArray tracks=n==2?media.getJSONObject(d).getJSONArray("tracks"):obj.getJSONArray(n==0?"data":"results");
            for(int i=0;i<tracks.length();i++){
                JSONObject row=tracks.getJSONObject(i);
                String title=str(row,n==1?"trackName":"title");
                if(title.isEmpty())continue;
                String artist=n==0?str(row.optJSONObject("artist"),"name"):n==1?str(row,"artistName"):"";
                JSONArray credits=row.optJSONArray("artist-credit");
                if(credits!=null&&credits.length()>0)artist=str(credits.optJSONObject(0),"name");
                list.add(title,artist.isEmpty()?owner:artist,"");
            }
        }
        if(list.tracks.isEmpty())throw new IOException("Aucune piste");
        return list;
    }
}
