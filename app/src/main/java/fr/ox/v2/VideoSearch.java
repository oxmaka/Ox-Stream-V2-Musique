package fr.ox.v2;

import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
import android.util.LruCache;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import okhttp3.*;
import org.json.*;
import static fr.ox.v2.AudioCatalog.*;

/** Métadonnées uniquement. Les résultats d'une recherche ne donnent aucun droit de lecture. */
final class VideoSearch {
    static final String REF="yt-catalog",HIT="yt-result",READY="ready";
    static volatile String sessionKey="";
    static final LruCache<String,Entry> details=new LruCache<>(160);
    static final LruCache<String,Long> failures=new LruCache<>(96);
    static final ThreadPoolExecutor pool=new ThreadPoolExecutor(3,3,18,TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(20),new ThreadPoolExecutor.AbortPolicy());
    static {pool.allowCoreThreadTimeOut(true);}
    static final Set<String> pending=ConcurrentHashMap.newKeySet();
    static final Handler ui=new Handler(Looper.getMainLooper());
    static final OkHttpClient client=LiveHttp.client.newBuilder().callTimeout(7,TimeUnit.SECONDS)
        .connectTimeout(4,TimeUnit.SECONDS).readTimeout(5,TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).build();
    static boolean validId(String id){return id!=null&&id.matches("[A-Za-z0-9_-]{11}");}
    static boolean validKey(String key){return key!=null&&key.matches("[A-Za-z0-9_-]{30,100}");}
    static boolean video(Entry e){return REF.equals(e.type)||HIT.equals(e.type)||MusicVideo.VIDEO.equals(e.type);}
    static boolean ready(Entry e){
        if(video(e))return MusicVideo.index(e.id)>=0;
        return e.nativeAudio()||MusicVideo.match(e)>=0;
    }
    static boolean includes(Entry e,String filter){
        if(filter.isEmpty())return true;
        if(READY.equals(filter))return ready(e);
        if(MusicLists.MISSING.equals(filter))return !ready(e);
        if(MusicVideo.VIDEO.equals(filter))return video(e)||(!e.nativeAudio()&&MusicVideo.match(e)>=0);
        return e.type.equals(filter)||SONG.equals(filter)&&(REF.equals(e.type)||LOCAL.equals(e.type));
    }
    static String image(String id){return "https://i.ytimg.com/vi/"+id+"/mqdefault.jpg";}
    static String clean(String s){
        String v=s.replaceAll("[\\p{Cc}\\s]+"," ").trim();
        return v.length()>240?v.substring(0,240):v;
    }
    static Entry display(Entry x){
        if(REF.equals(x.type)||MusicVideo.VIDEO.equals(x.type)){
            Entry fetched=details.get(x.id);
            if(fetched!=null)return fetched;
        }
        return x;
    }
    static Entry reference(Entry x){
        return new Entry(REF,x.id,x.name,x.note.split("  ·  ",2)[0],image(x.id));
    }
    static List<Entry> merge(List<Entry> fallback,List<Entry> search){
        List<Entry> artists=new ArrayList<>(),rest=new ArrayList<>();
        LinkedHashMap<String,Entry> videos=new LinkedHashMap<>();
        for(Entry x:search)if(HIT.equals(x.type)&&validId(x.id))videos.putIfAbsent(x.id,x);
        for(Entry x:fallback){
            if(ARTIST.equals(x.type))artists.add(x);
            else if(MusicVideo.VIDEO.equals(x.type))videos.putIfAbsent(x.id,x);
            else if(SONG.equals(x.type)&&!MusicShelf.belongs(x)&&validId(x.id)){
                int i=MusicVideo.match(x);
                if(i>=0){
                    Entry known=MusicVideo.clip(i);
                    videos.putIfAbsent(known.id,known);
                }else videos.putIfAbsent(x.id,reference(x));
            }else rest.add(x);
        }
        List<Entry> all=new ArrayList<>(artists);
        all.addAll(videos.values());all.addAll(rest);return all;
    }
    static JSONObject fetch(Request request,int limit)throws Exception{
        try(Response r=client.newCall(request).execute()){
            if(!r.isSuccessful())throw new IOException("Service indisponible");
            return new JSONObject(new String(LiveHttp.bytes(r,limit),StandardCharsets.UTF_8));
        }
    }
    static Entry metadata(String id,JSONObject json)throws JSONException{
        if(!validId(id)||!"YouTube".equalsIgnoreCase(json.optString("provider_name"))||!"video".equals(json.optString("type")))
            throw new JSONException("Fiche YouTube invalide");
        String title=clean(json.getString("title")),channel=clean(json.getString("author_name"));
        if(title.isEmpty()||channel.isEmpty())throw new JSONException("Fiche incomplète");
        return new Entry(REF,id,title,channel,image(id));
    }
    static void requestDetails(Entry x,Runnable updated){
        if(!(REF.equals(x.type)||MusicVideo.VIDEO.equals(x.type))||!validId(x.id)||details.get(x.id)!=null)return;
        Long failed=failures.get(x.id);
        if(failed!=null&&android.os.SystemClock.elapsedRealtime()-failed<60000)return;
        if(!pending.add(x.id))return;
        try{
            pool.execute(()->{
                try{
                    String url="https://www.youtube.com/oembed?format=json&url="+Uri.encode("https://www.youtube.com/watch?v="+x.id);
                    JSONObject json=fetch(new Request.Builder().url(url).build(),16384);
                    details.put(x.id,metadata(x.id,json));
                    ui.post(updated);
                }catch(Exception e){failures.put(x.id,android.os.SystemClock.elapsedRealtime());}
                finally{pending.remove(x.id);}
            });
        }catch(RejectedExecutionException full){pending.remove(x.id);}
    }
    static Request request(String query,String key){
        if(!validKey(key)||query.trim().isEmpty()||query.length()>100)throw new IllegalArgumentException();
        HttpUrl url=new HttpUrl.Builder().scheme("https").host("youtube.googleapis.com")
            .addPathSegments("youtube/v3/search").addQueryParameter("part","snippet").addQueryParameter("type","video")
            .addQueryParameter("q",query).addQueryParameter("maxResults","25").addQueryParameter("relevanceLanguage","fr")
            .addQueryParameter("regionCode","FR").addQueryParameter("videoCategoryId","10")
            .addQueryParameter("videoEmbeddable","true").addQueryParameter("videoSyndicated","true")
            .addQueryParameter("fields","items(id/videoId,snippet(title,channelTitle))").build();
        return new Request.Builder().url(url).header("X-Goog-Api-Key",key).build();
    }
    static List<Entry> parse(JSONObject json)throws JSONException{
        JSONArray list=json.getJSONArray("items");
        Map<String,Entry> out=new LinkedHashMap<>();
        for(int i=0;i<list.length()&&i<25;i++){
            JSONObject row=list.optJSONObject(i);
            if(row==null||row.optJSONObject("id")==null||row.optJSONObject("snippet")==null)continue;
            String id=row.getJSONObject("id").optString("videoId","");
            if(!validId(id))continue;
            JSONObject s=row.getJSONObject("snippet");
            String title=plain(s.optString("title","")),channel=plain(s.optString("channelTitle",""));
            if(!title.isEmpty()&&!channel.isEmpty())out.putIfAbsent(id,new Entry(HIT,id,title,channel,image(id)));
        }
        return new ArrayList<>(out.values());
    }
    private static String plain(String value){
        return clean(Html.fromHtml(value,Html.FROM_HTML_MODE_LEGACY).toString());
    }
    static List<Entry> search(String q,String key)throws Exception{return parse(fetch(request(q,key),384000));}
}
