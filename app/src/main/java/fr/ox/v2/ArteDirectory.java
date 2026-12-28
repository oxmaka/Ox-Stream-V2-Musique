package fr.ox.v2;

import android.webkit.WebResourceResponse;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.*;
import okhttp3.*;
import org.json.*;

/** ARTE France. Seuls les identifiants des fiches traversent le pont Android.
 * Les références temporaires et les listes préparées restent en mémoire. */
final class ArteDirectory {
    static final String API="https://api.arte.tv/api/player/v2/";
    static final String VIDEO="\\d{6}-\\d{3}-[A-Z]";
    static final String SERIES="RC-\\d{6}";
    static final String MANIFEST="https://manifest-arte.akamaized.net/";
    static final String CDN="https://arte-cmafhls.akamaized.net/";
    static final OkHttpClient HTTP=new OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .connectTimeout(5,TimeUnit.SECONDS).readTimeout(10,TimeUnit.SECONDS).build();
    static Request.Builder request(String url){
        return new Request.Builder().url(url).header("User-Agent","OxStream/2.21 Android");
    }
    static void check(boolean valid)throws IOException{
        if(!valid)throw new IOException("Format ARTE indisponible");
    }
    static String text(String url,int limit)throws IOException{
        try(Response r=HTTP.newCall(request(url).build()).execute()){
            check(r.code()==200&&r.body()!=null&&r.body().contentLength()<=limit);
            InputStream in=r.body().byteStream();
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            byte[] buf=new byte[16384];
            for(int n;(n=in.read(buf))!=-1;){
                check(out.size()+n<=limit);
                out.write(buf,0,n);
            }
            return out.toString("UTF-8");
        }
    }

    // Les fiches Next ne sont jamais exécutées. On ne lit que les objets des programmes.
    static JSONArray parseCatalog(String html,boolean series)throws Exception{
        String tag="self.__next_f.push([1,";
        StringBuilder json=new StringBuilder();
        for(int p=0;(p=html.indexOf(tag,p))>=0;){
            p+=tag.length();
            int end=html.indexOf("])</script>",p);
            if(end<0)break;
            try{
                Object value=new JSONTokener(html.substring(p,end)).nextValue();
                if(value instanceof String)json.append(value);
            }catch(JSONException ignore){}
            p=end;
        }
        String data=json.toString();
        String marker="{\"deeplink\":\"arte://"+(series?"collection/":"program/");
        JSONArray result=new JSONArray();
        Set<String> seen=new HashSet<>();
        for(int p=0;(p=data.indexOf(marker,p))>=0&&result.length()<48;p+=marker.length()){
            try{
                JSONObject o=(JSONObject)new JSONTokener(data.substring(p,Math.min(p+28000,data.length()))).nextValue();
                String id=o.getString("programId"),title=o.getString("title").trim();
                if(!id.matches(series?SERIES:VIDEO)||!o.getString("deeplink").endsWith("/"+id)
                    ||!o.getJSONObject("kind").optString("code").equals(series?"TV_SERIES":"SHOW")
                    ||title.isEmpty()||title.length()>190||seen.contains(id))continue;
                JSONObject pic=o.optJSONObject("mainImage");
                String image=pic==null?"":pic.optString("url","");
                Matcher img=Pattern.compile("https://api-cdn[.]arte[.]tv/img/v2/image/([a-zA-Z0-9_-]{8,70})/__SIZE__").matcher(image);
                String desc=o.isNull("shortDescription")?"":o.optString("shortDescription","");
                seen.add(id);
                result.put(new JSONObject().put("id","arte-"+id).put("title",title).put("series",series)
                    .put("quality","ARTE").put("arteImage",img.matches()?img.group(1):"")
                    .put("summary",desc.substring(0,Math.min(800,desc.length()))));
            }catch(JSONException|ClassCastException ignore){}
        }
        return result;
    }
    static JSONObject attributes(String route)throws Exception{
        JSONObject d=new JSONObject(text(API+route,900000)).getJSONObject("data").getJSONObject("attributes");
        check("arte".equalsIgnoreCase(d.optString("provider"))&&d.isNull("error"));
        return d;
    }
    static JSONArray episodes(String ref)throws Exception{
        check(ref.matches(SERIES));
        JSONArray items=attributes("playlist/fr/"+ref).getJSONArray("items"),out=new JSONArray();
        Set<String> seen=new HashSet<>();
        for(int i=0;i<items.length()&&out.length()<180;i++){
            JSONObject row=items.optJSONObject(i);
            if(row==null||row.optBoolean("live")||!"fr".equals(row.optString("language")))continue;
            String id=row.optString("providerId");
            if(!id.matches(VIDEO)||!seen.add(id)||!row.getJSONObject("config").optString("url").startsWith(API+"config/fr/"+id))continue;
            out.put(new JSONObject().put("ref",id).put("name",row.optString("title",""))
                .put("subtitle",row.isNull("subtitle")?"":row.optString("subtitle","")));
        }
        check(out.length()>0);
        return out;
    }
    static boolean manifest(String url,String ref){
        return ref!=null&&ref.matches(VIDEO)&&url.startsWith(MANIFEST)&&url.substring(MANIFEST.length())
            .matches("api/manifest/v1/Generate/[a-fA-F0-9-]{36}/fr/[A-Za-z0-9+_-]{1,60}/"+ref.substring(0,11)+"[A-Z][.]m3u8");
    }
    static boolean child(String url,String video){
        return video.matches(VIDEO)&&url.startsWith(CDN)&&url.substring(CDN.length()).matches(
            "am/cmaf/[0-9]{6}/[0-9]{6}/"+video+"/[A-Za-z0-9_-]{8,100}/medias/"+video+"_[A-Za-z0-9_-]{1,165}[.]m3u8");
    }
    static String field(String line,String name){
        Matcher m=Pattern.compile("(?:[:,])"+name+"=(?:\"([^\"]*)\"|([^,]+))").matcher(line);
        if(!m.find())return "";
        String value=m.group(1)!=null?m.group(1):m.group(2);
        return m.find()?"":value;
    }
    static void plain(String body)throws IOException{
        check(body.startsWith("#EXTM3U")&&!body.contains("#EXT-X-KEY")&&!body.contains("#EXT-X-SESSION-KEY"));
    }
    static final class Plan {
        final String url;
        final byte[] master;
        final Set<String> lists;
        final Set<String> media=Collections.synchronizedSet(new HashSet<>());
        final JSONArray offers;
        String warning;
        volatile long lastFragment;
        final long created=System.nanoTime();
        Plan(String url,String body,Set<String> lists,JSONArray offers){
            this.url=url;master=body.getBytes(StandardCharsets.UTF_8);this.lists=lists;this.offers=offers;
        }
        // La première variante du manifeste d'origine peut être la 432p.
        // Exposer au lecteur uniquement la piste contrôlée et sa piste audio.
        // Le choix manuel et le repli restent pilotés par la même liste d'offres.
        byte[] selectedMaster(int width,int height)throws IOException{
            String[] lines=new String(master,StandardCharsets.UTF_8).split("\n");
            StringBuilder selected=new StringBuilder();
            int bestWidth=0,bestHeight=0,bestRate=0,index=-1;
            for(int i=0;i<lines.length;i++){
                String line=lines[i];
                if(!line.startsWith("#EXT-X-STREAM-INF:")){
                    if(line.startsWith("#"))selected.append(line).append('\n');
                    continue;
                }
                String[] size=field(line,"RESOLUTION").split("x");
                int w=Integer.parseInt(size[0]),h=Integer.parseInt(size[1]),rate=Integer.parseInt(field(line,"BANDWIDTH"));
                if(w>width||h>height)continue;
                if(h>bestHeight||h==bestHeight&&(w>bestWidth||w==bestWidth&&rate>bestRate)){
                    index=i;bestWidth=w;bestHeight=h;bestRate=rate;
                }
            }
            check(index>=0&&index+1<lines.length);
            return selected.append(lines[index]).append('\n').append(lines[index+1]).append('\n').toString().getBytes(StandardCharsets.UTF_8);
        }
        byte[] playlist(String address)throws IOException{
            if(url.equals(address))return master;
            check(lists.contains(address));
            String body=text(address,1300000);
            String video=validateList(address,body);
            media.add(video);
            return body.getBytes(StandardCharsets.UTF_8);
        }
    }
    static String validateList(String address,String body)throws IOException{
        plain(body);
        check(body.contains("#EXT-X-ENDLIST")&&body.contains("#EXT-X-BYTERANGE:")&&body.contains("#EXTINF:"));
        String file=address.substring(address.lastIndexOf('/')+1).replace(".m3u8",".mp4");
        boolean map=false,segment=false;
        for(String row:body.split("\n")){
            String line=row.trim();
            if(line.isEmpty())continue;
            if(line.startsWith("#EXT-X-MAP:")){
                check(!map&&file.equals(field(line,"URI"))&&field(line,"BYTERANGE").matches("[0-9]{1,8}@0"));
                map=true;
            }else if(!line.startsWith("#")){
                check(map&&file.equals(line));segment=true;
            }else check(!line.contains("URI="));
        }
        check(map&&segment);
        return address.substring(0,address.lastIndexOf('/')+1)+file;
    }
    static Plan parseMaster(String url,String ref,String body)throws Exception{
        check(manifest(url,ref));plain(body);
        String video=url.substring(url.lastIndexOf('/')+1,url.length()-5);
        String[] lines=body.split("\n");
        String audio="",group="";
        for(String line:lines){
            if(!line.startsWith("#EXT-X-MEDIA:")||!"AUDIO".equals(field(line,"TYPE"))||!"fr".equals(field(line,"LANGUAGE")))continue;
            String path=field(line,"URI");
            if(!child(path,video)||!path.contains("_aud_")||line.contains("describes-video")||line.contains("enhances-speech"))continue;
            audio=path;group=field(line,"GROUP-ID");break;
        }
        check(!group.isEmpty()&&!audio.isEmpty());
        StringBuilder master=new StringBuilder("#EXTM3U\n#EXT-X-VERSION:7\n#EXT-X-INDEPENDENT-SEGMENTS\n");
        master.append("#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"fr\",LANGUAGE=\"fr\",NAME=\"Français\",DEFAULT=YES,AUTOSELECT=YES,URI=\"").append(audio).append("\"\n");
        Set<String> lists=new HashSet<>();lists.add(audio);
        JSONArray offers=new JSONArray();
        for(int i=0;i+1<lines.length&&offers.length()<12;i++){
            String line=lines[i].trim();
            if(!line.startsWith("#EXT-X-STREAM-INF:")||!group.equals(field(line,"AUDIO")))continue;
            String path=lines[i+1].trim(),size=field(line,"RESOLUTION"),rate=field(line,"BANDWIDTH"),codecs=field(line,"CODECS");
            if(!child(path,video)||!size.matches("[0-9]{2,4}x[0-9]{2,4}")||!rate.matches("[1-9][0-9]{2,8}")
               ||!codecs.matches("avc1[.][0-9A-Fa-f]{6},mp4a[.]40[.][0-9]")||!lists.add(path))continue;
            String[] wh=size.split("x");
            offers.put(new JSONObject().put("width",Integer.parseInt(wh[0])).put("height",Integer.parseInt(wh[1])).put("rate",Integer.parseInt(rate)));
            master.append("#EXT-X-STREAM-INF:BANDWIDTH=").append(rate).append(",CODECS=\"").append(codecs)
                .append("\",RESOLUTION=").append(size).append(",AUDIO=\"fr\"\n").append(path).append('\n');
        }
        check(offers.length()>0);
        return new Plan(url,master.toString(),lists,offers);
    }
    private static final Map<String,Plan> plans=new LinkedHashMap<>();
    static synchronized Plan lookup(String url){
        Plan p=plans.get(url);
        return p!=null&&System.nanoTime()-p.created<300000000000L?p:null;
    }
    static JSONObject play(String ref)throws Exception{
        check(ref.matches(VIDEO));
        JSONObject data=attributes("config/fr/"+ref);
        JSONObject restriction=data.getJSONObject("restriction");
        check(ref.equals(data.getJSONObject("metadata").getString("providerId"))&&!data.optBoolean("live")
            &&restriction.optBoolean("allowEmbed",false)
            &&!restriction.getJSONObject("geoblocking").optBoolean("restrictedArea",true)
            &&restriction.optString("ageRestriction").matches("NONE|WARNING")&&restriction.isNull("timeSlot"));
        JSONArray streams=data.getJSONArray("streams");
        for(int i=0;i<streams.length();i++){
            JSONObject stream=streams.getJSONObject(i);
            String url=stream.optString("url");
            if(!manifest(url,ref)||!"API_HLS_NG_MA".equals(stream.optString("protocol")))continue;
            Plan plan=lookup(url);
            if(plan==null||System.nanoTime()-plan.created>90000000000L){
                plan=parseMaster(url,ref,text(url,180000));
                if("WARNING".equals(restriction.optString("ageRestriction"))){
                    JSONArray warnings=data.optJSONArray("warnings");
                    plan.warning=warnings!=null&&warnings.length()>0?warnings.getJSONObject(0).optString("title"):"Programme déconseillé aux jeunes spectateurs.";
                }
                synchronized(ArteDirectory.class){
                    if(plans.size()>=96)plans.remove(plans.keySet().iterator().next());
                    plans.put(url,plan);
                }
            }
            return new JSONObject().put("url",url).put("offers",plan.offers);
        }
        throw new IOException("Aucune offre ARTE en français");
    }
    static WebResourceResponse read(String path)throws Exception{
        String value;
        if("films".equals(path)||"series".equals(path)){
            boolean series=path.equals("series");
            String url="https://www.arte.tv/fr/videos/"+(series?"series-et-fictions/series/":"cinema/films/");
            value=parseCatalog(text(url,3200000),series).toString();
        }else if(path.startsWith("episodes/"))value=episodes(path.substring(9)).toString();
        else if(path.startsWith("play/"))value=play(path.substring(5)).toString();
        else throw new IOException();
        return new WebResourceResponse("text/plain","UTF-8",200,"OK",Collections.singletonMap("Cache-Control","no-store"),
            new ByteArrayInputStream(value.getBytes(StandardCharsets.UTF_8)));
    }
}
