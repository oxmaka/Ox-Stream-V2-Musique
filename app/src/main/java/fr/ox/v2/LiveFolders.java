package fr.ox.v2;

import java.util.*;

/** Dossiers du guide français. Une seule fiche par chaîne, y compris dans les bouquets. */
final class LiveFolders {
    static final String NEWS="Info en continu", LOCAL="Régionales", CANAL="CANAL+", CINE="Ciné+ OCS", BEIN="beIN SPORTS";
    static final String VAVOO="Relais Vavoo", VEGETA="Vegeta TV";
    private static final String[] ORDER={"TNT","Sport","Cinéma","Séries","Jeunesse","Documentaires","Musique",
        NEWS,LOCAL,"Animation japonaise","Divertissement","Généralistes","Culture et savoir","Découverte et voyages",
        "Radios filmées","Information","Religion","Achats","Webcams","Adultes","Autres",CANAL,CINE,BEIN,VAVOO,VEGETA};
    private static final Map<String,String> labels=new HashMap<>();
    static void assign(String category,String list){
        for(String name:list.split(" "))labels.put(name,category);
    }
    static {
        assign("Découverte et voyages","rmcjiraidormirchezvous");
        assign("Séries","alertecobra cheers coeurocean cut dawson degrassi dianefemmeflic fierypriest filmrisebingewatch generationsitcoms generationsitcom gracefulfamily itvunvillagefrancais lamoderna lesroutesduparadis lesvacancesdelamour loversoftheredsky macgyver nina nosanneespensions pj plusbellelavie plusbellelavie2 rakutentvvikieurope rexchienflic serieclub sipresdechezvous soda sœurtheresecom soeurtheresecom televisatelenovelachannel theheirs thekingloves unsigrandsoleil wherestarsland whileyouweresleeping znation frequencenovelas");
        assign("Jeunesse","canal+kids tayo+ tivi5monde carcityadventures");
        assign("Sport","motorvisiontv nflchannel ufc wpt worldpokertour modussuperseriesdarts afterfoottv journaldugolftv");
        assign("Cinéma","cinecharmebyplutotv brefcinema popcorn");
        assign("Documentaires","enquetesdechoc faitesentrerlaccuse francetvdocs homicidelachainedufaitdivers lessecretsdenosregions mosthaunted rivermonsters rmcalertesecours rmcmystere topsante toutelhistoire ushuaiatv");
        assign("Musique","thats60s stingraygreatesthits stingrayhotcountry nostalgietubestv");
        assign("Divertissement","bbctopgearfrance catfishtv lachainedesmaternelles legranddirect lemeilleurdelatvrealite lesanges mieux plutotvgirlsclub plutotvreality plutotvstandup quiveutgagnerdesmillionslachaine revryeuropefrequencybackend ridiculousness rmcwow rtlplay teenmom teva tvbreizh");
        assign("Généralistes","daserstealemania la7ditalia la7italia tv5monde tv5mondeeurope tv5mondeasia tv5mondepacifique tv5mondefbsm tveeuropa rtsdeux polynesie1ere nouvellecaledonie1ere rtpinternacionalportugal rtcgsatmontenegro sanmarinortv ruvislandia");
        assign("Culture et savoir","ina ina70 museumtv");
        assign("Information","lcpan24h publicsenat24h outremerencontinu");
        assign("Découverte et voyages","maisontravaux mensuptv travelxpfrance tv5monde+chefs tv5mondevoyage voyages+");
        assign("Animation japonaise","adn inazumaeleven wasabilachaineanime onepiece beyblade plutotvanimeretro digimonadventure olivetom doraemon");
        assign("Religion","daystartv");
        assign("Séries","alicenevers campingparadis chante comediefiction demainnousappartient foudre icitoutcommence ledestindelisatv lesbraceletsrouges lesmysteresdelamour pasdesecretentrenous souslesoleil");
        assign("Divertissement","babyboom canal+decale canal+family danseaveclesstarstv famillesnombreuseslaviexxl francetvmaternelles lesplusbellesvacances lesrestosducœur lolywoodtv mamanscelebrestv masksinger mieuxtv motus supernanny staracademytv");
        assign("Documentaires","canal+docs rmcbrut bfmtvgrandsreportages bfmgrandsreportages");
        assign("Sport","afterfoottv rmcafterfoottv");
        assign("Information","bsmart cgtnfrancais lemediatv");
        assign("Généralistes","canal+ reunion1ere sud1ere");
        assign("Musique","lesenfoires");
        assign("Jeunesse","mightyexpress");
        assign("Culture et savoir","lespritsorciertv sqooltv");
        assign("Sport","canal+ligue1 racing1 racing2 racing3 racing4 racing5 racing6 racinggalop racingmag racingtrot");
        assign("Cinéma","canal+action canal+emotion canal+premiere");
        assign("Sport","abmoteurs luckyjacktv nauticalchannel psgligue1 rdsca");
        assign("Séries","instantsaga zylofrequencenovelas zylointocrime");
        assign("Jeunesse","nickelodeon+1 nicktoons");
        assign("Découverte et voyages","fashiontvfashionmagazines imearth");
        assign("Documentaires","lesnouveauxdetectives wildsidetv");
        assign("Cinéma","eurochannel rakutenspotlightfrance rakutentv zylocinefriki zylocinenanar zylocinewestern zyloscreamin");
        assign("Généralistes","a+ a12tv berberetv c8 canalalpha canalalphajura canalalphaneuchatel franceo latrois laune m6international mandarintv notele rtsune tahitinui tipik tmc+1 tv5mondemaghreborient tvmonaco uniontv");
        assign("Information","cgtn ebs+ lcn ln24");
        assign("Musique","bravafr classicc rougetv tvm3 zouktv");
        assign("Divertissement","cliquetv motustv nrj12");
        assign("Séries","13emerue ab1 bbcdrama syfy serieclub warner warnertv warnertvnext novelastv filmriseseriesfrance");
        assign("Jeunesse","babytv boing boomerang canalj nickjr nickelodeon nickelodeonjunior nickelodeonteen nickelodeontoons okootv piwi+ teletoon+ teletoon+1 tiji tvpitchoun");
        assign("Animation japonaise","gameone gong gongmax jone mangas toonami");
        assign("Cinéma","action alticestudio paramountchannel paramountdecale polar polar+ tcmcinema nollywoodtv cinepolar+ cinpolar");
        assign("Sport","automotolachaine equidia equidiapro es1 foot+ foot+2424 golf golf+ golfchannel oltv skweek canal+motogp canal+top14 canal+premierleague");
        assign("Documentaires","animaux canal+docs chasseetpeche histoiretv nationalgeographic natgeowild planete+ planete+ae planete+ci planete+crime planete+aventure sciencevietv seasons tlc trek");
        assign("Musique","cstarhit digitalblackmusicdbm mcm mcmpop mcmtop melody mezzo mezzolive nrjhits rfmtv");
        assign("Divertissement","ab3 bet comedie+ e eentertainment ellegirl fashiontv olympiatv rtl9");
        assign("Découverte et voyages","mycuisine myzentv travelxp voyage");
        assign("Information","lachainemeteo");
    }
    static String bouquet(String k){
        if(k.startsWith("canal+")||k.startsWith("canalplus"))return CANAL;
        if(k.startsWith("cine+")||k.startsWith("cineplus")||k.startsWith("ocs"))return CINE;
        if(k.startsWith("beinsport"))return BEIN;
        return "";
    }
    static String genre(LiveGuide.Station c){
        if(c.number>0)return c.category;
        if(!"FR".equals(c.code)){
            // Conserver les thèmes connus lorsque la chaîne change de pays.
            if("Autres".equals(c.category)||"Généralistes".equals(c.category)){
                if(c.id.equals("ZZ/africa24sport"))return "Sport";
                if(c.id.equals("ZZ/bblackclassik")||c.id.equals("ZZ/stingrayexitosdelmomento"))return "Musique";
                if(c.id.equals("CH/m6"))return "Généralistes";
                if(c.id.equals("ZZ/revryeuropefrequencybackend"))return "Divertissement";
                if(LiveTerritories.id("FR/"+c.search).equals(c.id))return labels.getOrDefault(c.search,c.category);
            }
            return c.category;
        }
        String k=c.search;
        String match=labels.get(k);
        if(match!=null)return match;
        if(k.startsWith("amazonprime")||k.startsWith("dazn")||k.startsWith("ligue")||k.startsWith("lequipelive")||k.startsWith("skweek")||k.startsWith("beinsport")||k.startsWith("canal+sport")||k.startsWith("canal+foot")||
           k.startsWith("canal+live")||k.startsWith("eurosport")||k.startsWith("rmcsport"))return "Sport";
        if(k.startsWith("orangefrancebox")||k.startsWith("boxoffice")||k.startsWith("alacarte")||k.startsWith("canalplay")||k.startsWith("cine+")||k.startsWith("ocs")||k.startsWith("canal+cinema")||k.equals("canal+boxoffice")||k.equals("canal+grandecran"))return "Cinéma";
        if(k.startsWith("journalde")&&k.contains("reunion"))return "Information";
        if(k.startsWith("filmrise")&&"Autres".equals(c.category))return "Séries";
        if(k.startsWith("stingray")&&"Autres".equals(c.category))return "Musique";
        return c.category;
    }
    static int providerIndex(LiveGuide.Station c,String folder){
        if(VAVOO.equals(folder)||VEGETA.equals(folder)){
            for(int i=0;i<c.sources.size();i++)if(folder.equals(LiveExtras.label(c.sources.get(i))))return i;
        }
        return -1;
    }
    static boolean accepts(LiveGuide.Station c,String folder){
        if(folder.isEmpty())return false;
        if(folder.equals(NEWS))return LiveGroups.accepts(c,LiveGroups.NEWS);
        if(folder.equals(LOCAL))return LiveGroups.accepts(c,LiveGroups.LOCAL);
        if(folder.equals("TNT"))return c.number>0&&c.number<LiveGuide.TNT.length;
        if(!"FR".equals(c.code))return LiveGroups.accepts(c,LiveGroups.MAIN)&&folder.equals(genre(c));
        return LiveGroups.accepts(c,LiveGroups.MAIN)&&(providerIndex(c,folder)>=0||folder.equals(bouquet(c.search))||
            c.number==0&&genre(c).equals(folder));
    }
    static Map<String,Integer> counts(List<LiveGuide.Station> data){
        return counts(data,"FR");
    }
    static Map<String,Integer> counts(List<LiveGuide.Station> data,String code){
        Map<String,Integer> counts=new TreeMap<>(),out=new LinkedHashMap<>();
        for(LiveGuide.Station c:data){
            if(!code.isEmpty()&&!code.equals(c.code))continue;
            if(accepts(c,NEWS))add(counts,NEWS);
            if(accepts(c,LOCAL))add(counts,LOCAL);
            if(!LiveGroups.accepts(c,LiveGroups.MAIN))continue;
            if(!"FR".equals(c.code)){add(counts,genre(c));continue;}
            if(providerIndex(c,VAVOO)>=0)add(counts,VAVOO);
            if(providerIndex(c,VEGETA)>=0)add(counts,VEGETA);
            if(c.number>0){
                if(c.number<LiveGuide.TNT.length)add(counts,"TNT");
                continue;
            }
            String main=genre(c),brand=bouquet(c.search);
            add(counts,main);
            if(!brand.isEmpty()&&!brand.equals(main))add(counts,brand);
        }
        for(String label:ORDER)if(counts.containsKey(label))out.put(label,counts.remove(label));
        out.putAll(counts);
        return out;
    }
    static void add(Map<String,Integer> counts,String key){counts.put(key,counts.getOrDefault(key,0)+1);}
}
