package fr.ox.v2;

import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.regex.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/** Les opérations locales n'acceptent ni URL libre, ni en-têtes du catalogue.
 * Les paramètres temporaires du lecteur restent en mémoire, sur la même origine. */
final class VodDirectory {
    static final String MOVIEZ="https://api.moviez.ac", META="https://metaflix.app",
        LAND="https://www.moovieland.cc", ANI="https://anicloud.top";
    private static final Pattern CONFIG=Pattern.compile("window[.]P2\\s*=\\s*(\\{[^{}]{1,2048}\\})\\s*;");
    private static final Pattern TITLE=Pattern.compile("(movie|tv)/([1-9][0-9]{0,8})/([1-9][0-9]{0,2})/([1-9][0-9]{0,3})/(vf|vostfr)");
    static String exchange(String url,String form,String page,boolean redirect,int limit)throws Exception {
        HttpsURLConnection c=(HttpsURLConnection)new URI(url).toURL().openConnection();
        try {
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setConnectTimeout(3500);
            c.setReadTimeout(4900);
            c.setRequestProperty("User-Agent","OxStream/2.21 Android");
            c.setRequestProperty("Accept","application/json, text/html, */*");
            if(form!=null){
                c.setRequestMethod("POST");c.setDoOutput(true);
                c.setRequestProperty("Referer",page);
                c.setRequestProperty("Content-Type","application/json");
                byte[] bytes=form.getBytes(StandardCharsets.UTF_8);
                c.setFixedLengthStreamingMode(bytes.length);
                try(OutputStream out=c.getOutputStream()){out.write(bytes);}
            }
            int status=c.getResponseCode();
            if(redirect&&(status==302||status==301||status==307)){
                String location=c.getHeaderField("Location");
                if(location!=null&&location.length()<2048)return location;
            }
            if(redirect||status!=200||c.getContentLength()>limit)throw new IOException("Réponse VOD indisponible");
            try(InputStream in=c.getInputStream();ByteArrayOutputStream body=new ByteArrayOutputStream()){
                byte[] chunk=new byte[8192];
                for(int n;(n=in.read(chunk))!=-1;){
                    if(body.size()+n>limit)throw new IOException("Réponse VOD trop longue");
                    body.write(chunk,0,n);
                }
                return body.toString("UTF-8");
            }
        }finally{c.disconnect();}
    }
    static String get(String url)throws Exception{return exchange(url,null,null,false,360000);}
    static JSONObject settings(String page,String language)throws Exception {
        Matcher m=CONFIG.matcher(page);
        if(!m.find())throw new IOException("Aucune piste");
        JSONObject cfg=new JSONObject(m.group(1));
        String actual=cfg.getString("lang");
        if(m.find()||!actual.matches("vf|vostfr")||("vostfr".equals(language)&&!"vostfr".equals(actual))
            ||!(cfg.get("t") instanceof String)||!cfg.getString("t").matches("[A-Za-z0-9_.=~-]{8,1024}"))
            throw new IOException("Langue ou paramètres de lecture indisponibles");
        return cfg;
    }
    static boolean sameVideo(String target,String expected){
        try{
            URI u=new URI(target);
            return DirectNetwork.clean(u)&&u.getHost().equals("api.moviez.ac")&&u.getRawPath().equals(expected);
        }catch(Exception e){return false;}
    }
    static boolean landLink(String locator){
        return locator!=null&&locator.matches("/api/v/[a-z]/[a-zA-Z0-9._~-]{6,640}");
    }
    static String resolve(String command)throws Exception{
        if(command.length()>940)throw new IOException();
        if(command.matches("search/(?:[A-Za-z0-9_.~-]|%[0-9A-Fa-f]{2}){2,240}"))
            return get(META+"/api/search?q="+command.substring(7));
        if(command.matches("info/(?:tv|movie)/[1-9][0-9]{0,8}"))
            return get(META+"/api/title/"+command.substring(5)+"?v=3");
        if(command.matches("check/[1-9][0-9]{0,8}"))return get(MOVIEZ+"/api/"+command);
        int cut=command.indexOf('/');
        if(cut<1)throw new IOException();
        String action=command.substring(0,cut);
        Matcher m=TITLE.matcher(command.substring(cut+1));
        if(!m.matches())throw new IOException();
        boolean series="tv".equals(m.group(1));
        String id=m.group(2),s=m.group(3),e=m.group(4),lang=m.group(5);
        if(!series&&!("1".equals(s)&&"1".equals(e)))throw new IOException();
        String path=series?"/serie/"+id+"/"+s+"/"+e:"/"+id;
        if("land".equals(action)){
            if(!lang.equals("vf"))throw new IOException();
            String episode=series?"&season="+s+"&episode="+e:"";
            JSONObject state=new JSONObject(get(LAND+"/api/player/availability?tmdb="+id+"&type="+m.group(1)+episode));
            if(!state.optBoolean("ok")||!state.optBoolean("vf"))throw new IOException();
            JSONObject list=new JSONObject(get(ANI+"/api/embed-players?type="+(series?"serie":"movie")+"&tmdbId="+id+"&lang=vf&player=1"+episode));
            if(!id.equals(list.getString("tmdbId"))||!"vf".equals(list.getString("lang"))||
               !(series?"serie":"movie").equals(list.getString("type")))throw new IOException();
            if(series&&(!s.equals(list.getJSONObject("meta").getString("season"))||
                !e.equals(list.getJSONObject("meta").getString("episode"))))throw new IOException();
            org.json.JSONArray rows=list.getJSONArray("players");
            for(int i=0;i<Math.min(3,rows.length());i++){
                String locator=rows.getJSONObject(i).optString("url");
                if(!landLink(locator))continue;
                try{
                    String next=exchange(ANI+locator,null,null,true,0);
                    if(sameVideo(next,path))return "Moviez";
                }catch(IOException ignored){}
            }
            throw new IOException("Aucun lecteur natif MovieLand");
        }
        if(!"play".equals(action))throw new IOException();
        String page=MOVIEZ+path+"?lang="+lang;
        JSONObject cfg=settings(get(page),lang);
        String payload=new JSONObject().put("t",cfg.getString("t")).toString();
        JSONObject stream=new JSONObject(exchange(MOVIEZ+"/api/v2/stream",payload,page,false,32000));
        String media=stream.getString("hls");
        if(!DirectNetwork.playable(media)||!new URI(media).getHost().matches("strm[0-9]{1,3}[.]uqload[.]vc")||
            !new URI(media).getRawPath().endsWith(".m3u8")||stream.optInt("duration")<20)throw new IOException();
        return new JSONObject().put("language",cfg.getString("lang")).put("hls",media).toString();
    }
    static android.webkit.WebResourceResponse read(String path)throws Exception{
        byte[] response=resolve(android.net.Uri.decode(path)).getBytes(StandardCharsets.UTF_8);
        return new android.webkit.WebResourceResponse("text/plain","UTF-8",200,"OK",
            java.util.Collections.singletonMap("Cache-Control","no-store"),new ByteArrayInputStream(response));
    }
}
