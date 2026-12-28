package fr.ox.v2;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;

/** Passage unique des listes VOD du contrôle réseau au lecteur de la même application.
 * Aucune donnée vidéo, aucun stockage sur disque. Un changement d’URL impose une nouvelle lecture. */
final class PlaybackLists {
    private static final long TTL_NS=20_000_000_000L;
    private static final int CAPACITY=8, MAX_BYTES=256*1024;
    private static final LinkedHashMap<String,PlaybackLists> lists=new LinkedHashMap<>();
    private final long saved;
    private final byte[] body;
    private final long[] times;
    private PlaybackLists(long now,byte[] value,long[] points){saved=now;body=value;times=points;}
    static final String FAST_RESUME="fast_resume";
    static final boolean DEFAULT_FAST=true;
    private static final java.util.regex.Pattern DURATION=java.util.regex.Pattern.compile("[0-9]{1,3}([.][0-9]{1,9})?");
    // Analyse effectuée par le transport en arrière-plan, jamais pendant la navigation.
    static long[] boundaries(String text){
        if(!text.startsWith("#EXTM3U")||!text.contains("#EXT-X-ENDLIST")||text.contains("#EXT-X-DISCONTINUITY")
                ||text.contains("#EXT-X-STREAM-INF")||text.contains("#EXT-X-GAP")||text.contains("#EXT-X-START:"))return null;
        long cursor=0,step=0;
        long[] times=new long[128];
        int n=1;
        for(String raw:text.split("\n")){
            String line=raw.trim();
            if(line.startsWith("#EXTINF:")){
                int comma=line.indexOf(',');
                if(comma<9||comma>27||step!=0)return null;
                String value=line.substring(8,comma);
                if(!DURATION.matcher(value).matches())return null;
                int dot=value.indexOf('.');
                String integer=dot<0?value:value.substring(0,dot);
                String frac=(dot<0?"":value.substring(dot+1))+"000000";
                step=Long.parseLong(integer)*1000000+Long.parseLong(frac.substring(0,6));
                if(step<=0||step>120000000L)return null;
            }else if(!line.isEmpty()&&!line.startsWith("#")){
                if(step<=0||n>8192)return null;
                if(n==times.length)times=java.util.Arrays.copyOf(times,n*2);
                cursor+=step;step=0;
                times[n++]=(cursor+999)/1000;
            }
        }
        return step==0&&n>1?java.util.Arrays.copyOf(times,n):null;
    }
    static synchronized long start(String url,long position,long now) {
        PlaybackLists entry=lists.get(url);
        if(entry==null||now-entry.saved<0||now-entry.saved>=TTL_NS||entry.times==null)return position;
        int idx=java.util.Arrays.binarySearch(entry.times,position);
        if(idx>=0)return position;
        idx=-idx-2;
        if(idx<0||idx>=entry.times.length-1)return position;
        long back=position-entry.times[idx];
        return back>=3000&&back<=20000?entry.times[idx]:position;
    }


    static void remember(String url,byte[] bytes,long now){
        synchronized(PlaybackLists.class){lists.remove(url);}
        if(bytes.length<10||bytes.length>MAX_BYTES||!DirectNetwork.playable(url))return;
        if(!java.net.URI.create(url).getPath().endsWith(".m3u8"))return;
        String s=new String(bytes,StandardCharsets.UTF_8);
        if(!s.startsWith("#EXTM3U")||s.contains("#EXT-X-KEY:")||s.contains("#EXT-X-SESSION-KEY:"))return;
        if(!s.contains("#EXT-X-ENDLIST")&&!s.contains("#EXT-X-STREAM-INF:"))return;
        PlaybackLists entry=new PlaybackLists(now,bytes,boundaries(s));
        synchronized(PlaybackLists.class){
            if(lists.size()>=CAPACITY)lists.remove(lists.keySet().iterator().next());
            lists.put(url,entry);
        }
    }
    static synchronized byte[] take(String url,long now){
        PlaybackLists entry=lists.remove(url);
        if(entry==null||now-entry.saved<0||now-entry.saved>=TTL_NS)return null;
        return entry.body;
    }
    static synchronized void clear(){lists.clear();}
}
