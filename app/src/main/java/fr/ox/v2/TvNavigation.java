package fr.ox.v2;

import android.net.Uri;
import java.util.*;

/** Sépare la navigation TV, les ressources de présentation et le lecteur des clips. */
final class TvNavigation {
    static final String HOME="https://www.youtube.com/tv";
    static final String SEARCH=HOME+"#/search?";
    static final Set<String> DATA=new HashSet<>(Arrays.asList(
        "/tv_config","/complete/search","/youtubei/v1/search","/youtubei/v1/browse",
        "/youtubei/v1/next","/youtubei/v1/guide","/youtubei/v1/navigation/resolve_url",
        "/youtubei/v1/config","/youtubei/v1/get_location"));
    static boolean secure(Uri u){
        return u!=null&&"https".equals(u.getScheme())&&u.getHost()!=null&&u.getUserInfo()==null&&
            u.getPort()==-1&&u.getHost().equals(u.getEncodedAuthority())&&u.getPath()!=null
            &&!u.getPath().contains("\\")&&!u.getPath().contains("/../");
    }
    static boolean page(Uri u){
        return secure(u)&&"www.youtube.com".equals(u.getHost())&&("/tv".equals(u.getPath())||"/tv/".equals(u.getPath()));
    }
    static boolean ads(String host){
        return under(host,"doubleclick.net")||under(host,"googlesyndication.com")||
            under(host,"googleadservices.com")||under(host,"googletagservices.com");
    }
    static boolean under(String h,String base){return base.equals(h)||h.endsWith("."+base);}
    static boolean allows(Uri u,String method,boolean frame){
        if(!secure(u))return false;
        String host=u.getHost(),p=u.getPath().toLowerCase(Locale.ROOT);
        if(ads(host)||under(host,"googlevideo.com")||p.contains("videoplayback"))return false;
        boolean get="GET".equals(method);
        if(frame)return get&&page(u);
        if(!get&&!"POST".equals(method))return false;
        if(p.matches(".*\\.(?:mp4|mp3|m4a|m4s|aac|ogg|opus|flac|m3u8|mpd|webm|wav)$"))return false;
        if("www.youtube.com".equals(host)){
            if(DATA.contains(p))return true;
            if(!get||p.contains("service_worker")||p.endsWith("/sw.js"))return false;
            if(p.startsWith("/s/_/kabuki/"))return true;
            return p.matches("/(?:s/|yts/|tv/|img/).+\\.(?:js|css|svg|png|jpg|webp|woff2?|ttf|ico|gif)");
        }
        if(!get)return false;
        if(under(host,"ytimg.com")||host.equals("yt3.ggpht.com")||host.equals("yt3.googleusercontent.com"))
            return p.startsWith("/vi/")||p.startsWith("/vi_webp/")||p.startsWith("/ytc/")||p.startsWith("/a/")||
                p.startsWith("/an_webp/")||p.startsWith("/generate_204")||p.startsWith("/yt/")||p.startsWith("/s/")||
                p.matches(".*\\.(jpg|jpeg|webp|png|gif|svg|js|css)$")||host.startsWith("yt3.");
        return host.equals("fonts.gstatic.com")||host.equals("fonts.googleapis.com")||
            host.equals("www.gstatic.com")&&(p.startsWith("/ytlr/")||p.startsWith("/youtube/"));
    }
    static boolean watch(Uri u){
        if(!page(u))return false;
        String part=u.getFragment();
        return part!=null&&(part.equals("/watch")||part.startsWith("/watch?")||part.startsWith("/shorts/"));
    }
    static int clip(Uri u){
        if(!watch(u))return -1;
        String route=u.getFragment();
        if(route.startsWith("/shorts/"))return MusicVideo.index(route.substring(8).split("[?&/]",2)[0]);
        return MusicVideo.index(Uri.parse("https://www.youtube.com"+route).getQueryParameter("v"));
    }
}
