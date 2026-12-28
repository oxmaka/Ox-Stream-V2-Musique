package fr.ox.v2;

import android.util.JsonReader;
import android.util.JsonToken;
import java.io.*;
import java.util.*;
import java.util.regex.*;

/** L'index public fournit l'adresse d'entrée stable. La redirection reste propre à chaque lecture. */
final class VavooIndex {
    static final String PRIMARY="https://vavoo.net/live2/index", SECONDARY="https://voltop.net/live2/index";
    static final String FEED="vavoo";
    static final Pattern ENTRY=Pattern.compile("https://(?:vavoo[.](?:to|net)|voltop[.]net)/live2/play3/[0-9]{1,12}[.]m3u8");
    static final Pattern SUFFIX=Pattern.compile("(?i)(?:\\s+(?:HD|SD|FHD|UHD|4K(?: ULTRA)?|\\((?:[0-9]+|BACKUP|EVENT ONLY)\\)|\\[LIVE DURING EVENTS ONLY\\]))+$");
    static final Pattern NAMES=Pattern.compile("(?iu)^(?:CANAL\\s*(?:\\+|PLUS\\b|$| (?:SPORT|SERIES|DECALE|EMOTION|FAMILY)\\b)|OCS\\b|CIN[EÉ]\\s*\\+|BEIN SPORTS?\\b)[A-ZÀ-Ÿ0-9 +.-]*$");
    static boolean source(LiveGuide.Source s){return FEED.equals(s.feed)&&ENTRY.matcher(s.url).matches();}
    static String title(String raw){
        if(raw==null||raw.length()>96)return "";
        String s=SUFFIX.matcher(raw.trim().toUpperCase(Locale.ROOT)).replaceFirst("").trim();
        if(s.matches("CIN[EÉ] (?:CLASSIC|CLUB|EMOTION|FAMIZ|FRISSON|PREMIER)"))s="CINE+"+s.substring(4);
        if(!NAMES.matcher(s).matches())return "";
        s=s.replaceFirst("^CANAL(?:\\s*\\+| PLUS\\b)?\\s*","Canal+ ").replaceFirst("^CIN[EÉ]\\s*\\+\\s*","Ciné+ ")
           .replaceFirst("^BEIN SPORTS?\\b","beIN Sports").trim().replaceAll(" +"," ");
        return s.replaceFirst("^(Canal[+]) 360$","$1 SPORT 360")
            .replaceFirst("^Ciné[+] FAMIZ$","Ciné+ FAMILY")
            .replaceFirst("^Ciné[+] CLUB$","Ciné+ FESTIVAL")
            .replaceFirst("^Canal[+] SPORTS ([1-5])$","Canal+ SPORT $1")
            .replaceFirst("^Canal[+] PL$","Canal+ PREMIER LEAGUE")
            .replaceFirst("^Canal[+] (?:C NEMA|CIN[EÉ]MAS?)$","Canal+ CINÉMA")
            .replaceFirst("^Ciné[+] (?:ISSON|FRISSION)$","Ciné+ FRISSON")
            .replace("SERIES","SÉRIES").replace("DECALE","DÉCALÉ").replace("GEANTS","GÉANTS")
            .replace("GRAND ECRAN","GRAND ÉCRAN").replace("EMOTION","ÉMOTION");
    }
    private static final Pattern BAD=Pattern.compile("(?iu)://|[<>\"\\p{Cc}\\p{Cf}]|\\bVOD\\b|(?:^|\\s)(?:https?|www)[.:]");
    private static final Pattern EDITION=Pattern.compile("^(BE|CA|CH|GB|UK|DE|IT|FR|ES|US):\\s*(.+)$");
    private static final Pattern VARIANT=Pattern.compile("(?i)(?:\\s+(?:HD[+]|(?:FULL |ULTRA )HD|1080[IP]|720P|2160P|\\(MATCH TIME\\)|\\(LIVE DURING EVENTS ONLY\\)))+$");
    static String channel(String raw,String code){
        if(raw==null||raw.length()>96||BAD.matcher(raw).find())return "";
        String name=SUFFIX.matcher(raw.trim()).replaceFirst("").trim();
        name=VARIANT.matcher(name).replaceFirst("").trim();
        name=LiveGuide.DECOR.matcher(name).replaceFirst("").trim();
        if(name.isEmpty()||LiveGuide.key(name).isEmpty())return "";
        if(!"FR".equals(code))return name;
        String brand=title(name);
        if(!brand.isEmpty())return brand;
        String k=LiveGuide.key(name);
        switch(k){
            case "13emerue":return "13ème Rue";
            case "bfm":return "BFMTV";
            case "bfmlilletv":return "BFM Grand Lille";
            case "equipe":return "L’Équipe";
            case "tf1ultra":case "tfi":return "TF1";
            case "cheri25":return "RMC Life";
            case "canaljunior":case "canalj":return "Canal J";
            case "automoto":case "automotolachaine":return "Automoto La Chaîne";
            case "chassepeche":case "chasseetpeche":return "Chasse & Pêche";
            case "berberetelevision":return "Berbère TV";
            case "nickelodeontoons":return "Nicktoons";
            case "comedie":return "Comédie+";
            case "maisontravauxtv":return "Maison & Travaux";
            case "justepourrire":return "Juste pour rire Gags";
            case "rakutentvalertecobra":return "Alerte Cobra";
            case "rakutentvbbcdrama":return "BBC Drama";
            case "museum":return "Museum TV";
            case "rouge":return "Rouge TV";
            case "rts1":return "RTS Une";
            case "rts2":return "RTS Deux";
            case "tv8montblanc":return "8 Mont Blanc";
            case "telegrenobleisere":return "TéléGrenoble";
            case "matele":return "ViàMatélé";
            case "cina+classic":return "Ciné+ CLASSIC";
            case "cina+premier":return "Ciné+ PREMIER";
            case "discovery":return "Discovery Channel";
            case "discoveryinvestigation":return "Investigation Discovery";
            case "golf+channel":return "Golf+";
            case "histoire":return "Histoire TV";
            case "infosport":return "Infosport+";
            case "lachainemeteo":return "La Chaîne Météo";
            case "lcpassembleenationale":return "LCP-AN 24H";
            case "mezzotv":return "Mezzo";
            case "mtvfrance":return "MTV";
            case "nationalgeographicfr":case "natgeo":return "National Geographic";
            case "nationalgeowild":return "Nat Geo Wild";
            case "nickjunior":case "nickelodeonjr":case "nickelodeonjuniorfr":return "Nickelodeon Junior";
            case "novelas":return "Novelas TV";
            case "paramountdecalefr":return "Paramount Décalé";
            case "planet":case "planete":return "Planète+";
            case "planeteae":return "Planète+ A&E";
            case "planeteci":return "Planète+ CI";
            case "rfmtvmusic":return "RFM TV";
            case "sciencevie":return "Science & Vie TV";
            case "season":return "Seasons";
            case "thelearningchannel":return "TLC";
            case "toutehistoire":return "Toute l’Histoire";
            case "ushuaia":return "Ushuaïa TV";
            case "warner":return "Warner TV";
            case "multisport2":case "multisport4":return "Multisports "+k.charAt(k.length()-1);
        }
        int n=LiveGuide.numbers.getOrDefault(k,0);
        return n>0&&n<LiveGuide.TNT.length?LiveGuide.TNT[n]:LiveExtras.title(code,name,k);
    }
    static int rank(String raw){
        int score=raw.contains("4K")||raw.contains("UHD")?2160:raw.contains("FHD")?1080:
            raw.contains(" HD")?720:raw.contains(" SD")?360:540;
        if(raw.contains("CINE+ CLUB")||raw.contains("CINE CLUB"))score-=2500;
        if(raw.contains("BACKUP"))score-=50;
        if(raw.contains("EVENT")&&!raw.contains(" MAX "))score-=3000;
        return score;
    }
    static String path(String entry){return entry.substring(entry.indexOf("/live2/"));}
    static String alternate(String url){
        if(!ENTRY.matcher(url).matches())return null;
        return (url.startsWith("https://voltop.net/")?"https://vavoo.net":"https://voltop.net")+path(url);
    }
    /** Les index varient entre deux actualisations. Conserver uniquement les références publiques,
     * jamais les redirections, et uniquement comme recours pour une chaîne absente des deux listes. */
    static int retain(android.content.SharedPreferences store,LiveProviders.Snapshot snapshot,long now){
        if(store==null)return 0;
        Map<String,?> history=store.getAll();
        android.content.SharedPreferences.Editor edit=store.edit();
        Set<String> ids=new HashSet<>(),present=new HashSet<>();
        for(int i=0;i<snapshot.parts.length;i++){
            boolean fresh="OK".equals(snapshot.states[i]);
            for(LiveProviders.Listing entry:snapshot.parts[i].links.values()){
                if(!FEED.equals(entry.feed)||!ENTRY.matcher(entry.url).matches())continue;
                // La sauvegarde historique est française. Ne jamais restaurer une autre
                // édition sous FR, ni écrire des milliers de lignes dans les préférences.
                if(!entry.id.startsWith("FR/")){
                    String foreign=path(entry.url);
                    if(history.containsKey(foreign)){edit.remove(foreign);ids.add(foreign);}
                    continue;
                }
                present.add(entry.id);
                if(!fresh)continue;
                String key=path(entry.url);
                if(ids.size()<1600&&ids.add(key))
                    edit.putString(key,now+"\t"+entry.quality+"\t"+entry.title);
            }
        }
        Map<String,List<LiveProviders.Listing>> missing=new TreeMap<>();
        for(Map.Entry<String,?> item:history.entrySet()){
            String path=item.getKey();
            if(ids.contains(path))continue;
            String address="https://vavoo.net"+path;
            if(!(item.getValue() instanceof String)||!ENTRY.matcher(address).matches()){
                edit.remove(path);continue;
            }
            String[] fields=((String)item.getValue()).split("\t",-1);
            if(fields.length!=3||!fields[0].matches("[0-9]{1,15}")||!fields[1].matches("-?[0-9]{1,5}")){
                edit.remove(path);continue;
            }
            long age=now-Long.parseLong(fields[0]);
            String label=channel(fields[2],"FR");
            if(age<0||age>=86400000L||label.isEmpty()){edit.remove(path);continue;}
            String key=LiveTerritories.id("FR/"+LiveGuide.key(label));
            if(!key.startsWith("FR/")){edit.remove(path);continue;}
            if(present.contains(key))continue;
            LiveProviders.Listing cached=new LiveProviders.Listing(key,label,FEED,address,"");
            cached.quality=Integer.parseInt(fields[1]);
            missing.computeIfAbsent(key,x->new ArrayList<>()).add(cached);
        }
        edit.apply();
        for(Map.Entry<String,List<LiveProviders.Listing>> item:missing.entrySet()){
            List<LiveProviders.Listing> cached=item.getValue();
            cached.sort((a,b)->Integer.compare(b.quality,a.quality));
            snapshot.stations.computeIfAbsent(item.getKey(),x->new ArrayList<>())
                .addAll(cached.subList(0,Math.min(3,cached.size())));
        }
        return missing.size();
    }
    static LiveProviders.Part parse(InputStream input,String base)throws IOException{
        LiveProviders.Part part=new LiveProviders.Part();
        String root=base.equals(SECONDARY)?"https://voltop.net":"https://vavoo.net";

        try(JsonReader r=new JsonReader(new InputStreamReader(input,"UTF-8"))){
            r.beginArray();
            int rows=0;
            while(r.hasNext()){
                if(++rows>40000)throw new IOException("Index trop long");
                String name="",url="",group="",logo="";
                r.beginObject();
                while(r.hasNext()){
                    String field=r.nextName();
                    if(r.peek()!=JsonToken.STRING){r.skipValue();continue;}
                    switch(field){
                        case "name":name=r.nextString();break;
                        case "logo":logo=r.nextString();break;
                        case "url":url=r.nextString();break;
                        case "group":group=r.nextString();break;
                        default:r.skipValue();
                    }
                }
                r.endObject();
                if(!ENTRY.matcher(url).matches()||group.length()>80||name.length()>96)continue;
                String code=LiveRegions.code(group);
                Matcher edition=EDITION.matcher(name);
                if(edition.matches()){code=LiveGuide.cc(edition.group(1));name=edition.group(2);}
                String label=channel(name,code);
                if(label.isEmpty())continue;
                String id=LiveTerritories.id(code+"/"+LiveGuide.key(label));
                String link=root+url.substring(url.indexOf("/live2/"));
                part.names.add(id);
                if(logo.matches("/live2/logo/[0-9]{1,14}[.]png"))part.logos.putIfAbsent(id,root+logo);
                LiveProviders.Listing listing=new LiveProviders.Listing(id,label,FEED,link,group.equals("France Sport")?"Sport":"");
                listing.quality=rank(name);
                part.links.putIfAbsent(link,listing);
            }
            r.endArray();
            if(r.peek()!=JsonToken.END_DOCUMENT||part.links.isEmpty())throw new IOException("Index indisponible");
        }
        part.valid=true;
        return part;
    }
}
