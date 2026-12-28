package fr.ox.v2;

import android.net.Uri;
import android.webkit.WebResourceResponse;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

/** Accès borné aux fiches, références de lecture et en-têtes de conteneur publics. */
final class DirectNetwork {
    static final String DOCUMENTARY="https://upload.wikimedia.org/wikipedia/commons/transcoded/f/fb/E._et_M._van_Rouveroy_van_Nieuwaal_-_J%27y_crois._La_route_de_la_d%C3%A9centralisation_au_Mali%2C_2003.webm/E._et_M._van_Rouveroy_van_Nieuwaal_-_J%27y_crois._La_route_de_la_d%C3%A9centralisation_au_Mali%2C_2003.webm.240p.vp9.webm";
    static final String HOSTS="(?:sharecloudy[.]com|miwav[.]net|vromov[.]com|tapirov[.]com|ofbax[.]com|vrodaz[.]com|dotrab[.]com)";
    static final String VIDEO_HOST="(?:[a-z]{2,20}[0-9]{2,10}[.]"+HOSTS+"|u[0-9]{1,4}[.]vidzy[.]org|strm[0-9]{1,3}[.]uqload[.]vc|box-[0-9]{2,5}-[a-z]{1,6}[.](?:vmpx[.]online|vmeas[.]cloud|vmbox[.]space)|prx-[a-z0-9-]{1,28}[.](?:vmptp|vmpx)[.]online|"+OpenHosts.VIDEO+"|"+OpenHosts.VIDARA+")";
    static boolean clean(URI u){
        String path=u.getRawPath();
        return "https".equals(u.getScheme())&&u.getHost()!=null&&u.getUserInfo()==null&&u.getPort()==-1
            &&u.getRawFragment()==null&&path!=null&&path.equals(u.normalize().getRawPath())
            &&!path.contains("..")&&!path.matches("(?i).*%(2e|2f|5c|00).*")&&u.toString().length()<=4096;
    }

    static boolean publicFilm(URI u){
        String q=u.getRawQuery();
        return u.getHost().matches("cdnst[0-9]{1,3}[.]tokyvideo[.]com")&&q!=null&&q.matches("secure=[a-zA-Z0-9%_-]{16,190}")&&
            u.getRawPath().matches("/videos/(?:174/17459[45]|174/174648|898/898885)/mp4/[a-f0-9]{64}[.]mp4");
    }
    static boolean playable(String url){
        if(DOCUMENTARY.equals(url))return true;
        try{
            URI u=new URI(url);
            if(clean(u)&&publicFilm(u))return true;
            return clean(u)&&u.getHost().matches(VIDEO_HOST)&&u.getRawPath().matches("/[a-zA-Z0-9_.,/-]{1,1100}[.](?:m3u8|mp4)");
        }catch(Exception e){return false;}
    }
    static boolean allowed(String kind,URI u,boolean redirected){
        if(!clean(u))return false;
        String host=u.getHost(),p=u.getRawPath(),q=u.getRawQuery();

        if("movix".equals(kind))return !redirected&&host.equals("api.movix.fun")&&(
            q==null&&p.matches("/api/fstream/(?:movie/[1-9][0-9]{0,8}|tv/[1-9][0-9]{0,8}/season/[1-9][0-9]{0,2})")||
            p.equals("/api/search")&&q!=null&&q.matches("title=(?:[a-zA-Z0-9!_~*'().-]|%[0-9A-Fa-f]{2}){1,320}"));
        if("frenchAnime".equals(kind))return !redirected&&host.equals("ww1.french-anime.com")&&q==null&&
            (p.equals("/sitemap.xml")||p.matches("/(?:exclue|animes-vf|animes-vostfr|films-vf-vostfr)/[0-9]{1,7}-[a-z0-9-]{1,160}[.]html"));
        if("voirAnime".equals(kind))return !redirected&&host.equals("voiranime.cx")&&q==null&&
            p.matches("/anime/[a-z0-9-]{2,112}/(?:[a-z0-9-]{2,135}-(?:vf|vostfr)/)?");
        if("toky".equals(kind))return !redirected&&q==null&&host.equals("www.tokyvideo.com")&&
            p.matches("/fr/video/(?:dragon-ball-z-episode-de-bardock-2011|dragon-ball-z-le-plan-d-eradication-des-super-saiyens-2010|dragonball-z-oav-special-40ans-jump-vostfr|parasite-2019-3)");
        if("probe".equals(kind)&&(DOCUMENTARY.equals(u.toString())||publicFilm(u)))return !redirected;
        // Fiches publiques et une seule référence d’épisode à la demande.
        if("alt".equals(kind))return !redirected&&host.equals("www.french-streaming.tv")&&q==null
            &&p.matches("/(?:film|serie)/[1-9][0-9]{0,11}-[a-z0-9-]{1,160}[.]html");
        if("nakios".equals(kind))return !redirected&&host.equals("nakios.live")&&q==null
            &&p.matches("/(?:movie/[a-z0-9][a-z0-9-]{0,135}|episode/[a-z0-9][a-z0-9-]{0,135}/[1-9][0-9]{0,2}-[1-9][0-9]{0,3})");
        if("webflix".equals(kind)){
            if(redirected||!host.equals("webflix.art")||q==null)return false;
            if(p.equals("/api/search"))return q.matches("q=(?:[A-Za-z0-9_.!~*'()-]|%[A-Fa-f0-9]{2}){2,210}&page=1&limit=10");
            return (p.equals("/api/series")||p.equals("/api/movies"))&&q.matches("slug=[a-z0-9][a-z0-9-]{0,159}");
        }
        if("zo".equals(kind)){
            if(redirected||!host.equals("streamzo.fr"))return false;
            if(p.equals("/api/web/suggest"))return q!=null&&q.matches("q=(?:[A-Za-z0-9_.!~*'()-]|%[A-Fa-f0-9]{2}){2,210}");
            return q==null&&p.matches("/series/[a-z0-9][a-z0-9-]{0,135}");
        }
        if("dbfr".equals(kind))return !redirected&&q==null&&host.equals("tv.dragonballfr.com")
            &&p.matches("/movies/[a-z0-9-]{1,100}");
        if("dbvideo".equals(kind))return !redirected&&q==null&&host.equals("vidmoly.biz")
            &&p.matches("/embed-[a-z0-9]{12}[.]html");
        if("animeindex".equals(kind)){
            if(redirected||!host.equals("animesama.at"))return false;
            if(p.equals("/wp-json/animesama/v1/episode-servers"))return q!=null&&q.matches("id=[1-9][0-9]{0,8}");
            return q==null&&p.matches("/catalogue/[a-z0-9][a-z0-9-]{0,114}/(?:saison[1-9][0-9]{0,2}|saison1hs|film)/(?:vf|vostfr)/");
        }
        if("sama".equals(kind)){
            if(redirected||!host.equals("anime-sama.tv"))return false;
            if(p.equals("/api/lien.php"))return q!=null&&q.matches("j=[a-zA-Z0-9._-]{8,180}&l=[1-9][0-9]{0,11}");
            if(p.equals("/catalogue/dragon-ball-super/saison1hs/vostfr/"))return q==null;
            if(p.equals("/catalogue/detective-conan/"))return q==null;
            return q==null&&p.matches("/catalogue/[a-z0-9][a-z0-9-]{0,114}/(?:saison[1-9][0-9]{0,2}|film|films)/(?:vf|vostfr)/");
        }
        if("probe".equals(kind))return host.matches(VIDEO_HOST)&&p.matches("/[a-zA-Z0-9_.,/-]{1,1100}[.](?:ts|mp4)")
            ||host.matches(OpenHosts.VIDARA)&&p.matches("/hls/[a-zA-Z0-9_/-]{1,1100}[.]js");
        if("vidara".equals(kind))return (host.equals("vidara.to")||host.equals("vidara.so"))
            &&p.matches("/e/[a-zA-Z0-9_-]{6,40}")&&q==null;
        if("moon".equals(kind))return (host.equals("uqload.vc")||host.equals("uqload.net")||host.equals("uqload.cx")||host.equals("uqload.is"))
            &&p.matches("/embed-[a-zA-Z0-9]{6,32}[.]html")&&(q==null||redirected&&q.length()<180);
        if("coframe".equals(kind))return !redirected&&(
            host.equals("voembed.net")&&q==null&&p.matches("/embed-[a-zA-Z0-9]{12}[.]html")||
            host.equals("mfw09.org")&&q==null&&p.matches("/e/[a-zA-Z0-9_-]{6,45}")||
            host.equals("lecteurvideo.com")&&"/embed.php".equals(p)&&q!=null&&q.matches("id=[1-9][0-9]{0,9}"));
        if("embed".equals(kind))return OpenHosts.accept(u);
        if("relay".equals(kind))return !redirected&&OpenHosts.relay(u);
        if("streamup".equals(kind))return q==null&&(host.equals("strmup.to")||host.equals("upstream.to"))
            &&p.matches("/(?:v|e)/[a-zA-Z0-9_-]{6,45}");
        if("dailymotion".equals(kind))return !redirected&&q==null&&host.equals("www.dailymotion.com")
            &&p.matches("/player/metadata/video/[a-zA-Z0-9]{5,30}");
        if("list".equals(kind))return playable(u.toString())&&p.endsWith(".m3u8");
        if(!"page".equals(kind))return false;
        if("www.ravpaz.com".equals(host)){
            if(q==null)return p.equals("/")||p.matches("/[a-z0-9]{6,24}/b/ravpaz/[1-9][0-9]{0,11}");
            String folder=p.split("/",-1).length>1?p.split("/",-1)[1]:"";
            return folder.matches("[a-z0-9]{6,24}")&&p.equals("/"+folder+"/api_search.php")
                &&q.matches("searchword=[^&]{1,650}&offset=0&limit=24&folder="+folder+"&pr=ravpaz");
        }
        if(host.equals("fs2.site"))return q!=null&&(p.matches("/(?:ep-data|engine/ajax/film_api)[.]php")&&q.matches("id=[1-9][0-9]{0,11}")||p.equals("/engine/ajax/sx.php")&&q.matches("p=[1-9][0-9]{0,11}"));
        if(host.equals("vidzy.org"))return q==null&&p.matches("/embed-[a-zA-Z0-9_-]{1,90}[.]html");
        return (host.equals("sharecloudy.com")||redirected&&host.matches(HOSTS))
            &&p.matches("/iframe/[a-zA-Z0-9]{6,32}")&&q==null;
    }
    static boolean validProbe(String path,byte[] out){
        if(out.length<376)return false;
        if(path.endsWith(".webm"))return out[0]==0x1a&&out[1]==0x45&&(out[2]&255)==0xdf&&(out[3]&255)==0xa3;
        if(path.endsWith(".mp4"))return out[4]=='f'&&out[5]=='t'&&out[6]=='y'&&out[7]=='p';
        return out[0]==0x47&&out[188]==0x47;
    }
    // Même catalogue et mêmes identifiants. Le lecteur ne voit qu'un fournisseur.
    private static final String[] FS={"fs2.site","fs27.lol","fs26.lol","fs16.lol"};
    private static final long[] unavailable=new long[FS.length];
    static synchronized int mirror(long now){
        for(int i=0;i<FS.length;i++)if(unavailable[i]==0||now-unavailable[i]>=0)return i;
        return -1;
    }
    static synchronized void pauseMirror(int index,long now){
        unavailable[index]=now+120_000_000_000L;
    }
    static final class Temporary extends IOException {}
    static byte[] read(String kind,String address)throws Exception{
        if(!"search".equals(kind)&&!("page".equals(kind)&&address.startsWith("https://fs2.site/")))
            return fetch(kind,address,null);
        for(int attempt=0;attempt<2;attempt++){
            int index=mirror(System.nanoTime());
            if(index<0)break;
            try{return fetch(kind,address,FS[index]);}
            catch(UnknownHostException|ConnectException|NoRouteToHostException|SocketTimeoutException|Temporary e){
                pauseMirror(index,System.nanoTime());
            }
        }
        throw new IOException("Catalogue indisponible");
    }
    private static byte[] fetch(String kind,String address,String mirror)throws Exception{
        boolean search=kind.equals("search"),vidara=kind.equals("vidara"),streamup=kind.equals("streamup"),relay=kind.equals("relay");
        if(search&&(address.length()<2||address.length()>70))throw new IOException();
        URI uri=new URI(search?"https://fs2.site/engine/ajax/search.php":address);
        for(int count=0;count<=3;count++){
            if(!search&&!allowed(kind,uri,count!=0))throw new IOException();
            URI endpoint=vidara?uri.resolve("/api/stream"):streamup?uri.resolve("/ajax/stream"):uri;
            if(mirror!=null)endpoint=new URI("https",mirror,uri.getPath(),uri.getQuery(),null);
            HttpsURLConnection c=(HttpsURLConnection)endpoint.toURL().openConnection();
            try{
                c.setConnectTimeout(mirror!=null?3200:4800);c.setReadTimeout(mirror!=null?4200:7000);c.setUseCaches(false);
                c.setRequestProperty("User-Agent","OxStreamAndroid/2.11");
                c.setRequestProperty("Accept-Encoding","identity");
                c.setInstanceFollowRedirects(false);
                boolean probe=kind.equals("probe");
                if(probe)c.setRequestProperty("Range","bytes=0-375");
                if(search||vidara||streamup){
                    c.setRequestMethod("POST");c.setDoOutput(true);
                    c.setRequestProperty("Content-Type",vidara?"application/json":"application/x-www-form-urlencoded");
                    String payload=streamup?"filecode="+uri.getPath().substring(3):vidara?"{\"filecode\":\""+uri.getPath().substring(3)+"\",\"device\":\"web\"}":"query="+URLEncoder.encode(address,"UTF-8")+"&page=1";
                    byte[] data=payload.getBytes(StandardCharsets.UTF_8);
                    c.setFixedLengthStreamingMode(data.length);
                    try(OutputStream o=c.getOutputStream()){o.write(data);}
                }
                int status=c.getResponseCode();
                if(mirror!=null&&(status==500||status==502||status==503||status==504))throw new Temporary();
                if(mirror!=null&&status!=200)throw new IOException("HTTP "+status);
                if(!search&&!streamup&&!vidara&&(status==301||status==302||status==303||status==307||status==308)){
                    String to=c.getHeaderField("Location");
                    if(to==null)throw new IOException();
                    URI next=uri.resolve(to);
                    if(relay){
                        if(!OpenHosts.accept(next))throw new IOException();
                        return next.toASCIIString().getBytes(StandardCharsets.UTF_8);
                    }
                    if(("list".equals(kind)||"probe".equals(kind))&&!uri.getHost().equals(next.getHost()))throw new IOException();
                    if("moon".equals(kind)&&!uri.getRawPath().equals(next.getRawPath()))throw new IOException();
                    uri=next;continue;
                }
                if(relay||status!=200&&!(probe&&status==206))throw new IOException("HTTP "+status);
                try(InputStream in=c.getInputStream();ByteArrayOutputStream body=new ByteArrayOutputStream()){
                    byte[] b=new byte[probe?376:16384];
                    int max=probe?376:"toky".equals(kind)?350000:("dbfr".equals(kind)||"dbvideo".equals(kind))?900000:"animeindex".equals(kind)?(uri.getPath().startsWith("/wp-json/")?24000:1200000):"sama".equals(kind)?(uri.getPath().equals("/api/lien.php")?4096:1200000):("moon".equals(kind)||"embed".equals(kind))?750000:3500000;
                    if("nakios".equals(kind)||"movix".equals(kind))max=600000;
                    if("frenchAnime".equals(kind)||"voirAnime".equals(kind))max=1250000;
                    while(body.size()<max){
                        int n=in.read(b,0,Math.min(max-body.size(),b.length));
                        if(n<0)break;
                        body.write(b,0,n);
                    }
                    byte[] out=body.toByteArray();
                    if(probe){
                        if(!validProbe(uri.getPath(),out))throw new IOException();
                        return new byte[]{'O','K'};
                    }
                    if(out.length==max)throw new IOException();
                    if("moon".equals(kind))return MoonBridge.extract(new String(out,StandardCharsets.UTF_8));
                    return out;
                }
            }finally{c.disconnect();}
        }
        throw new IOException();
    }
    static WebResourceResponse read(String path)throws Exception{
        int split=path.indexOf('/');
        if(split<1||path.length()>13000)return Catalog.reject();
        String kind=path.substring(0,split),address=Uri.decode(path.substring(split+1));
        byte[] body=read(kind,address);
        if("list".equals(kind))PlaybackLists.remember(address,body,System.nanoTime());
        return new WebResourceResponse("text/plain","UTF-8",200,"OK",Collections.singletonMap("Cache-Control","no-store"),new ByteArrayInputStream(body));
    }
}
