package fr.ox.v2;

import java.io.*;
import java.net.URI;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

/** Index de télévision. Aucun code, option de lecteur ou en-tête des fichiers M3U n'est exécuté. */
final class LiveGuide {
    static final String[] TNT={"","TF1","France 2","France 3","France 4","France 5","M6","Arte","LCP – Public Sénat",
        "W9","TMC","TFX","Gulli","BFMTV","CNEWS","LCI","franceinfo","CStar","T18","NOVO19","TF1 Séries Films",
        "L’Équipe","6ter","RMC Story","RMC Découverte","RMC Life","Paris Première"};
    static final String[] LOGO={"","tf1","france-2","france-3","france-4","france-5","m6","arte","lcp","w9","tmc",
        "tfx","gulli","bfm-tv","c-news","lci","franceinfo","c-star","t18","novo19","tf1-series-films","lequipe",
        "6ter","rmc-story","rmc-decouverte","rmc-life","paris-premiere"};
    static final Pattern MARKS=Pattern.compile("\\p{M}+"), PUNCT=Pattern.compile("[^\\p{L}\\p{N}+]+"),
        ATTR=Pattern.compile("(?i)\\b(tvg-id|tvg-logo|tvg-country|tvg-language|tvg-name|group-title)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s,]+))"),
        SUFFIX=Pattern.compile("(?i)\\.(\\p{Alpha}{2})(?:@([^@]*))?$"),
        SQUARE=Pattern.compile("\\[[^\\]]{0,95}\\]|[Ⓐ-ⓩ\\p{Cf}\\p{Cc}]"),
        DECOR=Pattern.compile("(?i)(?:\\s*\\((?:[0-9]{3,4}[pi]?|[0-9]|france|geo.blocked|hd|sd|fhd|uhd|not 24/7)\\)|\\s+(?:hd|sd|fhd|u?hd|4k|[0-9]{3,4}p))+$"),
        NUMBER=Pattern.compile("^\\d{1,4}\\.\\s+"), ISO_END=Pattern.compile("\\[([A-Z]{2})\\]\\s*$"),
        QUALITY=Pattern.compile("(?i)(2160|1440|1080|720|576|540|480|360|240)[pi]"),
        INVALID=Pattern.compile("(?i)^(?:\\d+\\.)+\\d+$|(?:^|\\.)(?:localhost|local|internal|onion|lan|home|invalid|test)$"),
        SECRET=Pattern.compile("(?i)(?:[?&](?:username|password|passwd|authorization|cookie|api_key)=|/(?:live|movie|series)/[^/?]+/[^/?]+/\\d+\\.(?:m3u8|ts))"),
        SPACES=Pattern.compile("\\s+");
    static final Map<String,Integer> numbers=new HashMap<>();
    static final Map<String,String> countries=new HashMap<>();
    static final Set<String> iso=new HashSet<>(Arrays.asList(Locale.getISOCountries()));
    static final Map<String,String> genres=new HashMap<>();
    static void aliases(int n,String... names){for(String name:names)numbers.put(key(name),n);}
    static void genre(String g,String tags){for(String t:tags.split("\\|"))genres.put(key(t),g);}
    static {
        iso.add("XK");
        for(int i=1;i<TNT.length;i++)aliases(i,TNT[i]);
        aliases(7,"ARTE (Français)","ARTE HD (FR)","Arte FR");aliases(8,"LCP","La Chaîne Parlementaire","LCP Assemblée nationale Public Sénat");
        aliases(16,"France Info TV");aliases(20,"TF1 Séries Film");aliases(21,"L’Équipe TV","La chaîne L’Équipe","L’Équipe 21");
        aliases(25,"Chérie 25");
        aliases(30,"BFM Alsace","BFM Paris","BFM Paris Île-de-France","BFM Marseille","Vià Télé Paese","BFM Lyon","BFM Lyon Métropole","TVPI","BFM Var","Vià Angers","Wéo Nord-Pas-de-Calais");
        aliases(31,"8 Mont Blanc","Mont Blanc Live TV","BFM Côte d’Azur","BFM DICI","BFM DICI Alpes du Sud","BFM DICI Haute-Provence","BFM Grand Lille","Tébéo","Télé Bocal","Télénantes","TL7","Télévision Loire 7","Vià Occitanie Montpellier","Vià Vosges");
        aliases(30,"Wéo TV");aliases(31,"Tébéo TV","Vosges Télévision","Vosges TV");
        aliases(32,"20 Minutes TV","20 Minutes TV Île-de-France","BFM Grand Littoral","Canal 32");
        aliases(33,"BFM Normandie","LDVTV","Moselle TV","TébéSud","Télévision locale du Choletais","TV7 Bordeaux","Vià Occitanie Pays Catalan","Vià Occitanie Pays Gardois","ViàLMtv Sarthe");
        aliases(34,"TV Vendée","Le Figaro TV","Le Figaro TV Île-de-France","ViàMATELE");aliases(35,"TVR","Wéo Picardie");
        aliases(36,"Bip TV");aliases(37,"TV Tours Val-de-Loire");aliases(38,"TéléGrenoble");
        genre("Musique","music|musique|musica|musicaux|musical|musicales|musik|tematicos musicales");
        genre("Cinéma","cinema|movies|movie|films|cine|peliculas|film");
        genre("Séries","series|shows|fiction");genre("Documentaires","documentary|documentaries|documentaire|documentaires|nature|science|history|discovery|documentales");
        genre("Sport","sport|sports|deportes|sport multiplex|outdoor");genre("Information","news|info|information|actualites|noticias|nachrichten|politics|weather|business|legislative");
        genre("Jeunesse","kids|children|enfants|jeunesse|infantil|animation|cartoons|family|anime");
        genre("Culture et savoir","education|educational|culture|classic|cultural|knowledge|public|arts|science et vie");
        genre("Divertissement","entertainment|divertissement|comedy|entretenimiento|lifestyle|reality|humour|game|games|gaming|fun");
        genre("Découverte et voyages","travel|voyages|cooking|food|cuisine|tourism|tourisme|auto|lifestyle and travel");
        genre("Locales et régionales","local|regionale|regional|regionales|locales|lokal");
        genre("Généralistes","general|generaliste|generalistes|vollprogramm|tnt|generalistas");
        genre("Religion","religious|religion|faith|religion et spiritualite|tematicos religiosos");
        genre("Achats","shop|shopping|teleshopping");genre("Webcams","camera|cameras|webcam|webcams");genre("Adultes","adult|xxx|adultes");
    }
    static String key(String s){
        return PUNCT.matcher(MARKS.matcher(Normalizer.normalize(s,Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT)).replaceAll("");
    }
    static synchronized String countryName(String code){
        if(!countries.containsKey(code)){
            String name=code.equals("XA")?"Monde arabe":code.equals("XB")?"Balkans":code.equals("ZZ")?"International":code.equals("XK")?"Kosovo":new Locale("",code).getDisplayCountry(Locale.FRENCH);
            countries.put(code,name);
        }
        return countries.get(code);
    }
    static String cc(String s){
        s=s.trim().toUpperCase(Locale.ROOT);
        if(s.equals("UK"))return "GB";
        return iso.contains(s)?s:"";
    }
    static String flag(String group){
        if(group.length()<4)return "";
        int a=group.codePointAt(0)-0x1f1e6,b=group.codePointAt(2)-0x1f1e6;
        return a>=0&&a<26&&b>=0&&b<26?cc(""+(char)(65+a)+(char)(65+b)):"";
    }
    static String genreOf(String group,String k){
        for(String t:group.split("[;,/]")){
            String g=genres.get(key(t));
            if(g!=null&&!g.equals("Généralistes"))return g;
        }
        if(k.contains("news")||k.startsWith("bfm")||k.startsWith("france24")||k.contains("euronews")||k.contains("info"))return "Information";
        if(k.contains("sport")||k.startsWith("lequipe")||k.startsWith("dazn")||k.contains("football"))return "Sport";
        if(k.contains("music")||k.startsWith("mtv")||k.startsWith("trace")||k.startsWith("vevo"))return "Musique";
        if(k.contains("cinema")||k.contains("movie")||k.contains("films"))return "Cinéma";
        if(k.contains("document")||k.contains("discovery")||k.startsWith("natgeo"))return "Documentaires";
        if(k.contains("kids")||k.contains("cartoon")||k.startsWith("disney"))return "Jeunesse";
        if(k.startsWith("france3")&&k.length()>7)return "Locales et régionales";
        if(k.contains("series"))return "Séries";
        return "Généralistes".equals(genres.get(key(group)))?"Généralistes":"Autres";
    }
    static boolean safe(String url){
        if(url==null||url.length()>4096||!url.startsWith("https://")||url.indexOf('\\')>=0||url.contains("/eyJ")||SECRET.matcher(url).find())return false;
        try{
            URI u=new URI(url);String h=u.getHost();
            return h!=null&&h.indexOf('.')>0&&h.indexOf(':')<0&&!h.endsWith(".")&&!INVALID.matcher(h).find()
                &&u.getRawUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&u.getRawFragment()==null;
        }catch(Exception e){return false;}
    }
    static boolean hls(String link){
        if(!safe(link))return false;
        String p=URI.create(link).getPath().toLowerCase(Locale.ROOT);
        return p.endsWith(".m3u8")||p.endsWith(".m3u")||p.endsWith(".m3u8/")||p.endsWith("/playlist.m3u8.php");
    }
    static final class Source {
        final String url,feed;
        final int score;
        static Source restore(String url,String feed,int score){return new Source(score,url,feed);}
        private Source(int score,String url,String feed){this.url=url;this.feed=feed;this.score=score;}
        Source(String url,String feed,int quality){
            this.url=url;this.feed=feed;
            String h=URI.create(url).getHost();
            int priority=h.endsWith(".tf1.fr")||h.endsWith(".sfr.net")||h.equals("live.france24.com")||h.endsWith(".6cloud.fr")?3:
                h.equals("raw.githubusercontent.com")?1:h.equals("jmp2.uk")?0:2;
            score=priority*3000+quality;
        }
    }
    static final class Station {
        final String id,code,title,search;
        final int number;
        String category;
        int hints,groups,lastPlayed;
        final ArrayList<Source> sources=new ArrayList<>(1);
        final ArrayList<String> logos=new ArrayList<>(2);
        Station(String code,String title,String id,int number,String category){
            this.code=code;this.title=title;this.id=id;this.number=number;this.category=category;
            search=key(title);groups=LiveGroups.classify(this);
            if(number>0&&number<LOGO.length)logos.add("https://raw.githubusercontent.com/tv-logo/tv-logos/main/countries/france/"+LOGO[number]+"-fr.png");
        }
        void logo(String logo){
            if(logos.size()<4&&!logo.isEmpty()&&!logos.contains(logo)&&safe(logo)&&!logo.endsWith(".svg"))logos.add(logo);
        }
        boolean matches(String query){return search.contains(query)||
            id.equals("FR/cine+family")&&"cine+famiz".contains(query)||
            id.equals("FR/cine+festival")&&"cine+club".contains(query)||number>0&&Integer.toString(number).equals(query);}
    }
    static int region(String code){return code.equals("FR")?0:code.equals("ZZ")?2:1;}
    static final Comparator<String> COUNTRY=(a,b)->{
        int d=region(a)-region(b);
        return d!=0?d:countryName(a).compareToIgnoreCase(countryName(b));
    };
    static int rank(Station c){return c.number!=0?c.number:c.category.equals("Autres")?101:100;}
    // Comparaison numérique sans conversion en int, même pour les longues séries de chiffres.
    static int natural(String a,String b){
        int i=0,j=0;
        while(i<a.length()&&j<b.length()){
            char x=a.charAt(i),y=b.charAt(j);
            if(x>='0'&&x<='9'&&y>='0'&&y<='9'){
                int p=i,q=j;
                while(i<a.length()&&a.charAt(i)>='0'&&a.charAt(i)<='9')i++;
                while(j<b.length()&&b.charAt(j)>='0'&&b.charAt(j)<='9')j++;
                while(p<i-1&&a.charAt(p)=='0')p++;
                while(q<j-1&&b.charAt(q)=='0')q++;
                int d=(i-p)-(j-q);if(d!=0)return d;
                while(p<i){d=a.charAt(p++)-b.charAt(q++);if(d!=0)return d;}
            }else{
                if(x!=y)return x-y;
                i++;j++;
            }
        }
        return i==a.length()&&j==b.length()?a.compareTo(b):i==a.length()?-1:1;
    }
    static final Comparator<Station> ORDER=(a,b)->{
        int d=COUNTRY.compare(a.code,b.code);
        if(d==0)d=rank(a)-rank(b);
        if(d==0)d=a.category.compareToIgnoreCase(b.category);
        if(d==0)d=natural(a.search,b.search);
        return d;
    };
    static final class Index {
        final Map<String,Station> byKey=new LinkedHashMap<>(),byUrl=new HashMap<>();
        int accepted;
        void add(String feed,String fallback,String meta,String line,String group){
            boolean extra=LiveExtras.feeds.contains(feed);
            if(extra){
                if(LiveProviders.stale(feed,line)||LiveExtras.excluded(line))return;
                line=line.replace(" ","%20");
            }
            boolean samsung=feed.equals("samsfr"),worldSamsung=feed.equals("samsgl");
            if(worldSamsung&&!LiveRegions.SAMSUNG.matcher(line).matches())return;
            if(feed.equals("plutogl")&&!LiveRegions.PLUTO.matcher(line).matches())return;
            if(feed.equals("rokugl")&&!LiveRegions.ROKU.matcher(line).matches())return;
            if(!worldSamsung&&!hls(line)&&!(samsung&&LiveExtras.SAMSUNG.matcher(line).matches())&&!LiveExtras.relay(feed,line)&&!LiveExtras.tvZap(feed,line)&&!LiveProviders.sports(feed,line))return;
            int comma=-1;boolean quotes=false;
            for(int i=8;i<meta.length();i++){
                char c=meta.charAt(i);
                if(c=='"')quotes=!quotes;
                if(c==','&&!quotes){comma=i;break;}
            }
            if(comma<0)return;
            String name=meta.substring(comma+1).trim(),id="",logo="",code="",alt="",language="";
            Matcher attr=ATTR.matcher(meta.substring(0,comma));
            while(attr.find()){
                String val=attr.group(2)!=null?attr.group(2):attr.group(3)!=null?attr.group(3):attr.group(4);
                switch(attr.group(1).toLowerCase(Locale.ROOT)){
                    case "tvg-country":code=cc(val);break;
                    case "tvg-language":if(val.length()<90)language=val;break;
                    case "tvg-id":id=val;break;
                    case "tvg-logo":logo=val;break;
                    case "tvg-name":alt=val;break;
                    case "group-title":group=val;break;
                }
            }
            if(name.isEmpty())name=alt;
            if(name.contains("group-title=")&&name.contains("\","))name=name.substring(name.lastIndexOf("\",")+2);
            if(name.length()>200||group.length()>160||id.length()>180)return;
            if(key(group).equals("radio")){
                if(!(feed.equals("parahd")||feed.equals("parafull"))||!QUALITY.matcher(name).find())return;
                group="Radios filmées";
            }
            if(worldSamsung||feed.equals("plutogl")){
                code=LiveRegions.code(group);
                if(worldSamsung){
                    Matcher endpoint=LiveRegions.SAMSUNG.matcher(line);
                    if(!endpoint.matches()||!endpoint.group(1).equals(code))return;
                }
                // Les listes françaises détaillées passent avant les listes mondiales.
                group="";
                if(code.equals("FR"))samsung=worldSamsung;
            }else if(samsung){
                group=LiveExtras.samsungCategory(group);
                code="FR";
            }else if(feed.equals("inspire")){
                String g=key(group);
                if(g.equals("informacao")||g.equals("radios")||name.contains("://"))return;
                name=LiveExtras.NOTES.matcher(name).replaceAll("").trim();
                if(code.isEmpty())code=LiveExtras.flagIn(name);
                if(code.isEmpty())code=LiveExtras.flagIn(group);
                name=LiveExtras.FLAGS.matcher(name).replaceAll("").trim();
                group=g.equals("allsports")?"Sport":g.equals("worldnews")?"Information":g.equals("erotic")?"Adultes":group;
            }else if(feed.equals("lgfr")){
                Matcher num=LiveExtras.LG.matcher(name);
                if(num.matches()){
                    if(group.isEmpty())group=LiveExtras.group(Integer.parseInt(num.group(1)));
                    name=num.group(2);
                }
            }else if(feed.equals("velkara")){
                if(group.startsWith("NetPlus")||group.startsWith("Suisse"))fallback="CH";
                group=group.replace(" - ",";");
            }
            String edition="";
            Matcher suffix=SUFFIX.matcher(id);
            if(suffix.find()){
                if(code.isEmpty())code=cc(suffix.group(1));
                if(suffix.group(2)!=null)edition=key(suffix.group(2));
            }
            Matcher end=ISO_END.matcher(name);
            if(code.isEmpty()&&end.find())code=cc(end.group(1));
            if(code.isEmpty())code=flag(group);
            if(code.isEmpty()&&group.startsWith("IPTV-"))code=cc(group.substring(5));
            if(code.isEmpty())code=fallback;
            Matcher q=QUALITY.matcher(name);
            int quality=q.find()?Integer.parseInt(q.group(1)):name.contains(" HD")?720:0;
            name=DECOR.matcher(NUMBER.matcher(SQUARE.matcher(name).replaceAll("").trim()).replaceFirst("")).replaceFirst("").trim();
            name=SPACES.matcher(name).replaceAll(" ");
            String k=key(name);
            if(k.isEmpty()||k.length()>105)return;
            if(extra){
                if(k.matches("carac[1-5]|rtsinfo"))code="CH";
                if(samsung){
                    switch(k){
                        case "750g":name="750g TV";break;
                        case "100noelrakutentv":name="Noël - Rakuten TV";break;
                        case "afterfoottv":name="RMC After Foot TV";break;
                        case "moviesphere":name="Moviesphere By Lionsgate";break;
                        case "iraidormirchezvous":case "jiraidormirchezvous":name="RMC J’irai dormir chez vous";break;
                        case "nostagietubes":name="Nostalgie Tubes TV";break;
                        case "icarly":name="iCarly TV";break;
                        case "rex":name="Rex chien flic";break;
                        case "justepourrire":name="Juste pour rire Gags";break;
                        case "mtvcatfish":name="Catfish TV";break;
                        case "euronewsendirect":name="Euronews FR";break;
                    }
                    k=key(name);
                }
                name=LiveExtras.title(code,name,k);
                k=key(name);
            }
            if(code.equals("ZZ")&&(k.startsWith("france24")||k.equals("franceinfo")))code="FR";
            if(code.equals("FR")&&k.startsWith("france24")){
                if(edition.equals("english")||k.endsWith("english")||k.endsWith("en"))name="France 24 English";
                else if(edition.equals("arabic")||k.endsWith("arabic")||k.endsWith("ar"))name="France 24 Arabic";
                else if(edition.equals("spanish")||k.endsWith("espanol")||k.endsWith("es")||k.endsWith("spanish"))name="France 24 Español";
                else if(k.equals("france24")||k.equals("france24fr")||k.equals("france24french")||k.equals("france24francais"))name="France 24";
                k=key(name);
            }
            if(code.equals("FR")&&k.equals("france3")&&!edition.isEmpty()&&!edition.matches("sd|hd|uhd|national|france|fr")){
                name+=" "+id.substring(id.lastIndexOf('@')+1);k=key(name);
            }
            if(code.equals("FR")){
                switch(k){
                    case "bfmtv2":name="BFM2";break;
                    case "20minutestvidf":case "20minutestviledefrance":name="20 Minutes TV";break;
                    case "lefigaroidf":case "lefigarotviledefrance":name="Le Figaro TV";break;
                    case "tvrbretagne":name="TVR";break;
                    case "viamoselletv":name="Moselle TV";break;
                    case "tracesportstar":case "tracesportsstars":name="Trace Sport Stars";break;
                    case "bfmmarseilleprovence":name="BFM Marseille";break;
                    case "bfmnicecotedazur":name="BFM Côte d’Azur";break;
                    case "bfmtoulonvar":name="BFM Var";break;
                    case "tv5mondefrancebelgiumswitzerlandmonaco":name="TV5Monde France Belgique Suisse Monaco";break;
                }
                k=key(name);
            }
            int num=code.equals("FR")?numbers.getOrDefault(k,0):0;
            if(num>0&&num<TNT.length){name=TNT[num];k=key(name);}
            String canonical=LiveTerritories.playlist(code,k,edition,language);
            code=canonical.substring(0,2);
            if(!code.equals("FR"))num=0;
            if(canonical.equals("IR/persianamusic"))name="Persiana Music";
            String category=num==0?genreOf(group,k):num>=30?"TNT locale":"TNT";
            if(num==0&&group.equals("Radios filmées"))category=group;
            Station station=byKey.get(canonical);
            Station same=byUrl.get(line);
            // Une adresse identique déjà chargée d'une autre liste conserve son rang.
            if(same!=null&&"vegeta".equals(feed)){
                for(int i=0;i<same.sources.size();i++){
                    Source source=same.sources.get(i);
                    if(source.url.equals(line))same.sources.set(i,Source.restore(line,feed,source.score));
                }
                return;
            }
            if(station==null&&same!=null&&(same.code.equals(code)||code.equals("ZZ")))station=same;
            if(station==null){
                station=new Station(code,name,canonical,num,category);
                byKey.put(canonical,station);
            }
            if(station.number==0&&(station.category.equals("Autres")||station.category.equals("Généralistes")&&!category.equals("Autres")))station.category=category;
            station.hints|=LiveGroups.fromPlaylist(group);
            station.logo(logo);
            accepted++;
            if(same==station)return;
            for(Source s:station.sources)if(s.url.equals(line))return;
            if(station.sources.size()<32){
                // Conserver les liens directs en tête des chaînes existantes. Pour les
                // bouquets français déjà testés en HD, garder l’ordre de la V2.22.
                Source source=VavooIndex.FEED.equals(feed)
                    ?Source.restore(line,feed,code.equals("FR")&&!LiveFolders.bouquet(k).isEmpty()?8500:-1)
                    :new Source(line,feed,quality);
                station.sources.add(extra?Source.restore(line,feed,source.score-10000):source);
                byUrl.put(line,station);
            }
        }
        void parse(String feed,String code,InputStream input)throws IOException{
            try(BufferedReader r=new BufferedReader(new InputStreamReader(input,"UTF-8"),32768)){
                String line,meta="",group="";boolean first=true,skip=false;
                int lines=0;
                while((line=r.readLine())!=null){
                    if(++lines>120000)throw new IOException("Liste excessive");
                    line=line.trim();
                    if(line.isEmpty())continue;
                    if(first){first=false;if(!line.replace("\ufeff","").startsWith("#EXTM3U"))throw new IOException("En-tête");continue;}
                    if(line.length()>8192){meta="";continue;}
                    if(line.startsWith("#EXTINF:")){meta=line;group="";skip=false;}
                    else if(line.startsWith("#EXTGRP:"))group=line.substring(8);
                    else if(line.startsWith("#KODIPROP:")||line.startsWith("#EXT-X-KEY:")||line.startsWith("#EXTHTTP:"))skip=true;
                    else if(!line.startsWith("#")){
                        if(!skip&&!meta.isEmpty())add(feed,code,meta,line,group);
                        meta="";
                    }
                }
            }
        }
        List<Station> sorted(){
            ArrayList<Station> rows=new ArrayList<>(byKey.values());
            for(Station s:rows){
                s.category=LiveFolders.genre(s);
                s.groups=LiveGroups.classify(s);
                s.sources.sort((a,b)->b.score-a.score);
            }
            rows.sort(ORDER);return rows;
        }
    }
}
