package fr.ox.v2;

import java.util.*;
import java.util.regex.*;

/** Noms des pays des répertoires, et contrôles propres aux trois listes mondiales. */
final class LiveRegions {
    private static final Map<String,String> codes=new HashMap<>();
    static {
        for(String code:Locale.getISOCountries()){
            Locale locale=new Locale("",code);
            codes.put(locale.getDisplayCountry(Locale.ENGLISH),code);
            codes.put(locale.getDisplayCountry(Locale.FRENCH),code);
        }
        codes.put("France Sport","FR");
        codes.put("France","FR");
        codes.put("United States","US");
        codes.put("United Kingdom","GB");
        codes.put("South Korea","KR");
        codes.put("Turkey","TR");
        codes.put("Türkiye","TR");
        codes.put("Russia","RU");
        // Deux zones multilingues. Ne pas les attribuer à un pays arbitraire.
        codes.put("Arabia","XA");
        codes.put("Balkans","XB");
    }
    static String code(String group){
        return codes.getOrDefault(group.trim(),"ZZ");
    }
    static final Pattern SAMSUNG=Pattern.compile("https://jmp2[.]uk/stvp-([A-Z]{2})[A-Z0-9]{4,30}");
    static final Pattern PLUTO=Pattern.compile("https://jmp2[.]uk/plu-[a-f0-9]{24}[.]m3u8");
    static final Pattern ROKU=Pattern.compile("https://jmp2[.]uk/rok-[a-f0-9]{32}[.]m3u8");
}
