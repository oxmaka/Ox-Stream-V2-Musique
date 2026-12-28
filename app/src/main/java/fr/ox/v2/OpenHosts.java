package fr.ox.v2;

import java.net.URI;

/** Seules les références déclarées par une fiche et les adresses de médias HTTPS sont admises. */
final class OpenHosts {
    static final String DOMAINS="(?:vidlink[.]pro|viduki[.]net|vidspark[.]to|mov2day[.]xyz|vixsrc[.]to|vidsrc-embed[.]ru|vsembed[.]ru|vidsrc[.]ru|vidsrc[.]to|multiembed[.]mov|embed[.]su|videasy[.]to|videasy[.]net|videasy[.]xyz|vidfast[.]pro|vidfast[.]io|vidfast[.]xyz|voe[.]sx|johnbeyondnation[.]com|tracylocalschool[.]com|streamtape[.]com|streamta[.]site|2embed[.]cc|2vcdn[.]skin|videm[.]xyz|chillx[.]top|filemoon[.]sx|bysejikuar[.]com|bysezoxexe[.]com|bysebuho[.]com|streamwish[.]to|streamwish[.]com|streamwish[.]site|streamwish[.]club|streamwish[.]cc|streamwish[.]net|streamwish[.]org|streamwish[.]me|wishembed[.]pro|mwish[.]pro|strmwis[.]xyz|awish[.]pro|dood[.]la|doodstream[.]com|doply[.]net|playmogo[.]com|vide0[.]net|vidmoly[.]to|vidmoly[.]me|ansembed[.]net|luluvdo[.]com|luluvdoo[.]com|luluvid[.]com|mixdrop[.]co|supervideo[.]cc|rabbitstream[.]net|dokicloud[.]one|megacloud[.]tv|megacloud[.]blog|veev[.]to|vidplay[.]site|mcloud[.]bz|vidflix[.]club|vixcloud[.]co|streamruby[.]com|vidlove[.]cc|vidnest[.]fun|strmup[.]to|upstream[.]to|streamup[.]to|vidara[.]to|vidara[.]so|vidhideplus[.]com|dhtpre[.]com|peytonepre[.]com|filelions[.]to|moflix-stream[.]click|vidtube[.]site|anikototv[.]to|vidora[.]stream|vidsonic[.]net|vtbe[.]to|vtube[.]to|ok[.]ru|dailymotion[.]com|dai[.]ly)";
    static final String VIDARA="s[0-9]{1,4}-s[0-9]{3,10}[.](?:s1q2105[.]com|97bf1[.]com)";
    static final String VIDEO="(?:[a-z0-9-]{1,45}[.]){0,2}" + "(?:"+DOMAINS+"|dmcdn[.]net|mycdn[.]me|okcdn[.]ru)";
    static boolean relay(URI u){
        if(!DirectNetwork.clean(u)||!"trakx.lol".equals(u.getHost())||u.getRawQuery()==null)return false;
        return u.getRawPath().matches("/(?:voe1|sydney|tokyo|doodz)/newPlayer[.]php")
            && u.getRawQuery().matches("id=[a-fA-F0-9]{8}(?:-[a-fA-F0-9]{4}){3}-[a-fA-F0-9]{12}");
    }
    static boolean accept(URI u){
        String p=u.getRawPath();
        if(!DirectNetwork.clean(u))return false;
        String host=u.getHost(),q=u.getRawQuery();
        String id="(?:movie/[1-9][0-9]{0,8}|tv/[1-9][0-9]{0,8}/[1-9][0-9]{0,3}/[1-9][0-9]{0,4})";
        if(host.equals("multiembed.mov")&&p.equals("/"))return q!=null&&q.matches("video_id=[1-9][0-9]{0,8}&tmdb=1(?:&s=[1-9][0-9]{0,3}&e=[1-9][0-9]{0,4})?");
        if(host.equals("vixsrc.to")&&p.matches("/api/"+id))return "lang=fr".equals(q);
        if(q!=null)return false;
        if(host.equals("veev.to")||host.equals("www.veev.to"))return p.matches("/(?:e|d)/[a-zA-Z0-9]{3,100}");
        if(host.equals("www.2embed.cc")&&p.matches("/embedtv/[1-9][0-9]{0,8}&s=[1-9][0-9]{0,3}&e=[1-9][0-9]{0,4}"))return true;
        if(host.equals("www.viduki.net")&&p.matches("/[34]/"+id))return true;
        if(host.equals("vidflix.club")&&p.matches("/api/"+id))return true;
        return u.getHost().matches("(?:www[.])?"+DOMAINS)
            && p.matches("/(?:embed[-/]|e/|v/|d/|video/|embed/video/|videoembed/|embedtv/|watch/|movie/|tv/|f/|w/|player/|stream/|embed/movie/|embed/tv/)?[a-zA-Z0-9_-]{3,100}(?:/[0-9]{1,5}/[0-9]{1,5})?(?:[.]html)?")
            && u.getRawQuery()==null;
    }
}
