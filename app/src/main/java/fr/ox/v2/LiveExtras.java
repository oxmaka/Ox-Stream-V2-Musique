package fr.ox.v2;

import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.security.*;
import java.nio.charset.StandardCharsets;

/** Formats propres aux catalogues complémentaires. Les favoris existants gardent leurs identifiants. */
final class LiveExtras {
    static final Pattern LG=Pattern.compile("^(\\d{2,4})\\s+(.+)$");
    static final Pattern FLAGS=Pattern.compile("[\\x{1F1E6}-\\x{1F1FF}]{2}");
    static final Pattern NOTES=Pattern.compile("(?i)\\s*(?:\\((?:vpn|💬)[^)]*\\)|ᴸᴼᵂ|ᴴᴰ|⚽️?|_+$)");
    static final Set<String> feeds=new HashSet<>(Arrays.asList("lgfr","plutofr","parahd","parafull","inspire","velkara","extra","samsfr","vegeta","plutogl","samsgl","rokugl"));
    static boolean tvZap(String feed,String url){
        return "vegeta".equals(feed)&&("https://tvradiozap.eu/974".equals(url)||"https://tvradiozap.eu/956".equals(url));
    }
    static final Pattern SAMSUNG=Pattern.compile("https://jmp2\\.uk/stvp-FR[A-Z0-9]{4,30}");
    static final Pattern RELAY=Pattern.compile("https://vuvuu-geil-m3u8[.]yaskar661[.]workers[.]dev/[?]url=https%3A%2F%2F(?:geil[.]to%2Flive%2Fplay%2F[0-9]{8,12}|vavoo[.]to%2Fvavoo-iptv%2Fplay%2F[A-Za-z0-9._-]{8,48})");
    static boolean relay(String feed,String url){
        return "extra".equals(feed)&&RELAY.matcher(url).matches();
    }
    static String label(LiveGuide.Source source){
        if(relay(source.feed,source.url))return "Relais Vavoo";
        if(source.url.startsWith("https://jmp2.uk/plu-"))return "Pluto TV";
        if(LiveRegions.SAMSUNG.matcher(source.url).matches())return "Samsung TV Plus";
        switch(source.feed){
            case "rokugl":return "The Roku Channel";
            case "vavoo":return LiveFolders.VAVOO;
            case "velkara":return "Velkara";
            case "vegeta":return LiveFolders.VEGETA;
            case "olapublic":return "Liste publique · Velkara";
            case "orgraw":case "world":case "uk":return "IPTV-org";
            case "para":case "parahd":case "parafull":return "ParaTV";
            case "fr":return "IPTV France";
            case "lgfr":return "LG Channels";
            case "sch":return "Schumijo";
            case "inspire":return "Inspiration TV";
            case "nex":return "Nexonic";
            case "free":return "Free-TV";
            case "streamline":return "Doubo";
            default:return "Source";
        }
    }
    static String samsungCategory(String group){
        switch(LiveGuide.key(group)){
            case "seriestv":return "Séries";
            case "musiqueetambiance":return "Musique";
            case "crime":return "Documentaires";
            case "voyagesetgastronomie":return "Voyages";
            case "telerealite":return "Divertissement";
            default:return group;
        }
    }
    private static volatile Set<String> excluded=Collections.emptySet();
    static void load(InputStream input)throws IOException{
        Set<String> names=new HashSet<>();
        try(BufferedReader r=new BufferedReader(new InputStreamReader(input,StandardCharsets.UTF_8))){
            for(String s;(s=r.readLine())!=null;)if(s.length()==64)names.add(s);
        }
        excluded=names;
    }
    // Ne pas importer les adresses en échec au contrôle HLS. Une nouvelle adresse reste éligible.
    static boolean excluded(String url){
        if(excluded.isEmpty())return false;
        try{
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(url.getBytes(StandardCharsets.UTF_8));
            StringBuilder hash=new StringBuilder(64);
            for(byte b:digest)hash.append(Character.forDigit((b&255)>>>4,16)).append(Character.forDigit(b&15,16));
            return excluded.contains(hash.toString());
        }catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    static String flagIn(String text){
        Matcher flags=FLAGS.matcher(text);
        String code="";
        while(flags.find())code=LiveGuide.flag(flags.group());
        return code;
    }
    static String title(String code,String name,String key){
        if(code.equals("EE")&&key.matches("vantage(music|rock|classic|dance)tv"))
            return name.substring(0,name.length()-2).trim();
        if(!code.equals("FR"))return name;
        switch(key){
            case "europe1":case "europe1radio":case "europe1radiobackup":return "Europe 1 TV";
            case "lefigaro":return "Le Figaro TV";
            case "journaldugolf":return "Journal du Golf TV";
            case "lcpan":return "LCP-AN 24H";
            case "publicsenat":return "Public Sénat 24H";
            case "euronews":return "Euronews FR";
            case "unvillagesfrancais":return "Un village français";
            case "rivermonster":return "River Monsters";
            case "justepourrirelesgags":return "Juste pour rire Gags";
            case "greatestholidayhits":return "Stingray Greatest Holiday Hits";
            case "soulstorm":return "Stingray Soul Storm";
            case "france3centrevaldeloire":return "France 3 Centre";
            case "france3champagneardenne":return "France 3 Champagne";
            case "france3corseviastella":return "France 3 Corse";
            case "france3languedocroussillon":return "France 3 Languedoc";
            case "france3parisiledefrance":return "France 3 Paris IDF";
            case "france3paysdelaloire":return "France 3 Pays de Loire";
            case "france3poitoucharentes":return "France 3 Poitou-Charente";
            case "favoris":return "Sony One | Favoris";
            case "hitsaction":return "Sony One | Hits Action";
            case "hitscomedie":return "Sony One | Hits Comédie";
            default:return name;
        }
    }
    static String group(int n){
        if(n>=200&&n<300)return "Films";
        if(n>=300&&n<=405)return "Séries";
        if(n>=406&&n<500)return "Divertissement";
        if(n>=500&&n<530||n>=660&&n<700)return "Documentaires";
        if(n>=610&&n<=632)return "Voyages";
        if(n>=700&&n<800)return "Sports";
        if(n>=850&&n<=944)return "Jeunesse";
        if(n>=948&&n<=980)return "Musique";
        if(n>=985&&n<1000)return "Info";
        return "";
    }
}
