package fr.ox.v2;

import java.io.*;
import java.util.*;

/** La place TNT et les groupes sont deux propriétés indépendantes d'une chaîne. */
final class LiveGroups {
    static final int MAIN=0, NEWS=1, LOCAL=2, ALL=3;
    private static volatile Map<String,Integer> metadata=Collections.emptyMap();
    private static Set<String> names(String list){
        return new HashSet<>(Arrays.asList(list.split(" ")));
    }
    private static final Set<String> NEWS_FR=names(
        "bfmtv cnews lci franceinfo bfm2 bfmbusiness bfmbusinesslive franceinfotv afptv " +
        "i24news ln24 lcn cgtn africa24 africa24english africanewsenglish africanewsfrench africanews gbnewsuk rtfrance skynewsuk " +
        "tv5mondeinfo rmctalkinfo cgtnfrancais currenttimetv digi24rumania dwalemania " +
        "ln24belgica tagesschau24 trtworldturquia uatvucrania bsmart lemediatv euronewsfr france24fr");
    private static final Set<String> LOCAL_FR=names(
        "vosgestv angerstele bfmparis canneslerinstv canalalpha canalalphajura canalalphaneuchatel notele tahitinui alpedhueztv antennereunion brionnaistv puissancetv tebeotv telegohelle tv3v tv7colmar " +
        "tvalsace tvalsaceinternational tvmulhouse viaoccitanie iltv tv78 weotv vosgestelevision " +
        "ndrniedersachsenalemania portocanalportugal rtpmadeiraportugal rtpacoresportugal wdralemania " +
        "sud1ere tvrennes tl7 televillenantes telenantes viamatele viaoccitaniemontpellier " +
        "france3noa noa viastella telesud tlmtv bfmgrandlille bfmgrandlittoral bfmlocales " +
        "tvrbretagne icielsass teletoulouse tv7bordeaux");
    private static final Set<String> EXCLUDE_FR=names(
        "africa24sport bfmtvgrandsreportages bfmgrandsreportages bfmtechco techco cnewsprime " +
        "europe1tv lcpan24h publicsenat24h lcppublicsenat francetvdocs lequipe tv5mondeeurope");
    static void load(InputStream input)throws IOException{
        HashMap<String,Integer> found=new HashMap<>();
        try(BufferedReader r=new BufferedReader(new InputStreamReader(input,"UTF-8"))){
            for(String line;(line=r.readLine())!=null;){
                int sep=line.indexOf('\t');
                if(sep>0&&line.length()==sep+2)found.put(line.substring(0,sep),line.charAt(sep+1)-'0');
            }
        }
        metadata=found;
    }
    static int fromPlaylist(String group){
        String tag=LiveGuide.key(group);
        switch(tag){
            case "news":case "news24":case "24hnews":case "infoencontinu":case "infoscontinues":
            case "informationencontinu":case "noticias":case "nachrichten":return NEWS;
            case "locale":case "locales":case "local":case "regional":case "regionale":
            case "regionales":case "regions":case "lokal":case "regionaltv":return LOCAL;
            default:return 0;
        }
    }
    static int classify(LiveGuide.Station c){
        String k=c.search;
        int flags=metadata.getOrDefault(c.id,0)|c.hints;
        if("FR".equals(c.code)){
            if(EXCLUDE_FR.contains(k))return 0;
            if(LOCAL_FR.contains(k)||k.startsWith("france3")&&!k.equals("france3")||k.startsWith("viaoccitanie"))flags|=LOCAL;
            if(NEWS_FR.contains(k)||k.startsWith("france24")||k.startsWith("euronews"))flags|=NEWS;
            if(k.startsWith("bfm")&&(c.number>=30||k.startsWith("bfmdici")))flags|=LOCAL|NEWS;
        }
        if(k.equals("cgtnfrancais")||k.equals("cgtnfrench")||k.equals("africa24")||k.equals("africanewsfrench")||k.equals("africanewsfrancais")
            ||k.equals("ln24")||k.equals("tagesschau24")||k.equals("lcn")||k.equals("africa24english")
            ||k.equals("africanewsenglish")||k.equals("cgtn")||k.equals("i24news"))flags|=NEWS;
        if(c.number>=30||"Locales et régionales".equals(c.category))flags|=LOCAL;
        if(k.endsWith("news")||k.startsWith("euronews")||k.startsWith("france24")||k.startsWith("skynews"))flags|=NEWS;
        return flags;
    }
    static boolean accepts(LiveGuide.Station c,int view){
        switch(view){
            case MAIN:return c.number!=0||c.groups==0;
            case NEWS:case LOCAL:return (c.groups&view)!=0;
            case ALL:return true;
            default:return false;
        }
    }
}
