package fr.ox.v2;

import java.util.*;
import java.util.regex.*;

/** Le pays d'une playlist peut être celui du distributeur. Privilégier l'édition diffusée.
 * Les règles portant sur un nom seul s'appliquent aussi aux anciens caches et aux favoris. */
final class LiveTerritories {
    private static final Map<String,String> corrections=new HashMap<>();
    private static final Map<String,String> aliases=new HashMap<>();
    private static final Map<String,String> editions=new HashMap<>();
    private static final Pattern EUROSPORT=Pattern.compile("^(eurosport[12])([a-z]+?)(?:hd|sd)?$");
    private static final Pattern PERSIAN=Pattern.compile("(?i)(?:^|[,;/ |])(?:fas|per|fa|pes|persian|farsi|persan)(?:$|[,;/ |])");
    private static final Pattern FRENCH=Pattern.compile("(?i)(?:^|[,;/ |])(?:fr|fra|fre|french|français|francais)(?:$|[,;/ |])");
    static void move(String country,String names){
        for(String name:names.split(" "))corrections.put(name,country+"/"+name);
    }
    static void join(String cc,String name,String original){
        for(String s:original.split(" ")){
            corrections.put(s,cc+"/"+name);
            aliases.put(cc+"/"+s,cc+"/"+name);
        }
    }
    static void edition(String country,String names){
        for(String name:names.split(" "))editions.put(name,country);
    }
    static {
        // Éditions internationales documentées dans les répertoires et les listes par pays.
        move("IR","4kurd 4sports 4turk irannama");
        join("IR","persianamusic","4music");
        move("AF","4afghanistan");
        move("BE","ab3 laune latrois tipik notele rtlplay ln24 ebs+");move("CI","a12tv");
        join("ZZ","africanewsfrench","africanewsfrancais");
        // Variantes orthographiques relevées dans plusieurs listes françaises.
        join("FR","vosgestelevision","vosgestv");
        join("FR","bfmgrandsreportages","bfmtvgrandsreportages");
        join("FR","motus","motustv motuslachaine");
        join("FR","quiveutgagnerdesmillions","quiveutgagnerdesmillionslachaine");
        join("FR","yaquelaveritequicompte","yaquelaveritequicomptelachaine");
        join("FR","filmriseznation","filmriseznationfrance");
        join("FR","vevohiphopetrnb","vevohiphoprb");
        join("FR","mytimemovienetwork","mytimemovienetworkfrance");
        join("FR","travelxp","travelxpfrance");
        join("FR","rmcafterfoottv","afterfoottv");
        join("FR","tv5mondechefs","tv5monde+chefs");
        join("BE","ln24","ln24belgica");
        move("CH","rtsune rtsdeux canalalpha canalalphajura canalalphaneuchatel rougetv tvm3");
        move("MC","monacoinfo tvmonaco montecarlodigitaltelevision");
        move("CA","lcn gustotv");
        join("CA","icirdi","rdicanada");join("CA","rds","rdsca");
        move("DE","dw tagesschau24");
        join("DE","daserste","daserstealemania");join("DE","dw","dwalemania");
        join("DE","ndrniedersachsen","ndrniedersachsenalemania");join("DE","wdr","wdralemania");
        move("IT","sportitalia inter247");join("IT","la7","la7italia la7ditalia");
        join("PT","rtpacores","rtpacoresportugal");join("PT","rtpmadeira","rtpmadeiraportugal");
        join("PT","rtpinternacional","rtpinternacionalportugal");join("PT","portocanal","portocanalportugal");
        join("RO","digi24","digi24rumania");join("AL","vizionplus","vizionplusalbania");
        join("IS","ruv","ruvislandia");join("ME","tvcgmne","rtcgsatmontenegro");
        join("TR","trtworld","trtworldturquia");join("UA","uatv","uatvucrania");
        move("SM","sanmarinortv");join("SM","sanmarinortv","sanmarinortv1");
        move("CZ","currenttimetv");move("ES","barca24h topbarca");
        join("ES","tveinternacionaleuropeasia","tveeuropa");
        move("GB","skynewsuk skynewsinternational skynewsinternationalamericas mancity247 manchestercity thats60s thats80s thats90s00s thatschristmas thatsrock");
        join("GB","gbnews","gbnewsuk");
        move("US","bloombergoriginals bloombergtv+ cnbc cnnheadlinesinternational nbcnewsnow cbsnews247 sportsgrid daystartv thisoldhouse food52");
        move("KR","ytn cjenmkpop sbsinkigayo newkpop");
        move("CN","cgtn mandarintv cgtnfrancais");join("CN","cgtnfrancais","cgtnfrench");
        move("ZZ","bblackclassik africa24 africa24sport africanews africanewsfrench m6international tv5mondeasia tv5mondemaghreborient tv5mondepacifique stingrayexitosdelmomento revryeuropefrequencybackend");
        join("DE","daznrise","daznrisewomensportonly");
        move("QA","aljazeera");move("IL","i24news");
        move("BR","tracebrasil tracebrazuca");move("HT","traceayiti");move("NG","tracenaija");
        move("CI","traceivoire");move("CM","tracemboa");move("CD","tracekitoko");
        move("DE","euronewsgerman");move("GR","euronewsgreek");move("HU","euronewshungarian");
        move("RU","euronewsrussian");move("PT","euronewsportuguese");move("IT","euronewsitalian");
        move("ES","euronewsespanol");
        join("DE","euronewsgerman","euronewsdeutsch");join("IT","euronewsitalian","euronewsitaliano euronewsindiretta");
        join("PT","euronewsportuguese","euronewsportugues");join("GR","euronewsgreek","euronewsελληνικα");
        join("HU","euronewshungarian","euronewsmagyar");join("ES","euronewsespanol","euronewsspanish");
        join("RU","euronewsrussian","euronewsрусскии euronewsрусский");
        move("ZZ","tracetoca tracechristmas qwesttv");
        // Programmes panrégionaux ou sans pays de destination unique.
        move("ZZ","euronewsenglish africanewsenglish africa24english reuters tracegospelnigeriaandeastafrica tracegospelsouthernafrica traceurbanafricafranco traceurbancaribbeanandindianocean traceurbaninternational traceurbansouthernafrica tracengoma tracelatina traceafrikora tracecaribbean traceafrica tracemuzika tracemziki tracevanillaislands bblackafrica bblackcaribbean nollyafrica nollywoodtv breakingnews breakingsportsnews newsworld eclutchaccess eclutchlive1 eclutchlive2");
        edition("IT","italy italia");edition("DE","germany deutschland");edition("RU","russia");
        edition("GB","uk unitedkingdom");edition("TR","turkey turkiye");edition("PT","portugal");
        edition("ES","spain");edition("PL","poland");edition("HU","hungary");edition("RO","romania");
        edition("NL","netherlands");edition("BG","bulgaria");edition("FI","finland");edition("GR","greece");
        edition("CZ","czechia czechrepublic");edition("SE","sweden");edition("NO","norway");
        edition("RS","serbia");edition("UA","ukraine");edition("DK","denmark");edition("SI","slovenia");edition("CH","switzerland");
        for(String n:new String[]{"eurosport1","eurosport2"})
            for(Map.Entry<String,String> e:editions.entrySet())join(e.getValue(),n,n+e.getKey()+" "+n+e.getKey()+"hd "+n+e.getKey()+"sd");
    }
    static String id(String source){
        if(!source.startsWith("FR/"))return aliases.getOrDefault(source,source);
        String k=source.substring(3);
        if(k.startsWith("persiana"))return "IR/"+k;
        if(k.startsWith("frpersiana"))return "IR/"+k.substring(2);
        return corrections.getOrDefault(k,source);
    }
    static String playlist(String code,String k,String edition,String lang){
        String original=code+"/"+k;
        String placed=id(original);
        if(!"FR".equals(code)||!placed.equals(original))return placed;
        if(k.equals("m6")&&(edition.equals("suisse")||edition.equals("switzerland")))return "CH/m6";
        if(LiveGuide.numbers.containsKey(k))return placed;
        if(k.equals("traceurban")||k.equals("tracegospel")||k.equals("tracesportstars")){
            if(k.equals("tracesportstars")&&edition.equals("russia"))return "RU/tracesportstars";
            String regional=corrections.get(k+edition.replaceFirst("(?:hd|sd)$",""));
            if(regional!=null)return regional;
        }
        if(k.startsWith("eurosport")){
            Matcher match=EUROSPORT.matcher(k+((k.equals("eurosport1")||k.equals("eurosport2"))?edition:""));
            if(match.matches()){
                String destination=editions.get(match.group(2));
                if(destination!=null)return destination+"/"+match.group(1);
            }
        }
        if(!lang.isEmpty()&&!FRENCH.matcher(lang).find()&&PERSIAN.matcher(lang).find())return "IR/"+k;
        return original;
    }
}
