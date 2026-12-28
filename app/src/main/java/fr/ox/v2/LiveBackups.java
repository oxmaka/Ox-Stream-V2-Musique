package fr.ox.v2;

import java.io.*;
import java.util.*;
import static fr.ox.v2.LiveGuide.*;

/** Les adresses de secours ne peuvent pas créer de chaîne ni changer son pays. */
final class LiveBackups {
    private static volatile List<String[]> checked=Collections.emptyList();

    // Les identifiants des favoris de la V2.12 doivent continuer à fonctionner.
    static String id(String original){return LiveTerritories.id(legacy(original));}
    private static String legacy(String original){
        switch(original){
            case "FR/cine+famiz":return "FR/cine+family";
            case "FR/cine+club":return "FR/cine+festival";
            case "FR/euronewsfrench":return "FR/euronewsfr";
            case "FR/euronewsspanish":return "FR/euronewsespanol";
            case "FR/euronewsmagyar":return "FR/euronewshungarian";
            case "FR/euronewsindiretta":return "FR/euronewsitalian";
            case "FR/tv5mondefbsm":return "FR/tv5mondefrancebelgiquesuissemonaco";
            case "FR/tv5mondeasiaasie":return "FR/tv5mondeasia";
            case "FR/bfmtechco":return "FR/techco";
            default:return original;
        }
    }
    static void load(InputStream input)throws IOException{
        ArrayList<String[]> list=new ArrayList<>();
        try(BufferedReader r=new BufferedReader(new InputStreamReader(input,"UTF-8"))){
            for(String line;(line=r.readLine())!=null;){
                String[] z=line.split("\t");
                if(z.length==4&&z[0].startsWith("FR/")&&hls(z[3])&&
                    ("first".equals(z[1])||"backup".equals(z[1])))list.add(z);
            }
        }
        checked=list;
    }
    static void apply(Index ix){
        for(String[] z:checked){
            Station c=ix.byKey.get(id(z[0]));
            if(c==null)continue;
            String url=z[3];
            Station other=ix.byUrl.get(url);
            // Certaines listes internationales classent les éditions vérifiées de Sky News
            // et CGTN Français sous le pays d'origine du diffuseur.
            if(other!=null&&other!=c&&other.code.equals(c.code))continue;
            boolean first="first".equals(z[1]);
            int found=-1;
            for(int i=0;i<c.sources.size();i++)if(c.sources.get(i).url.equals(url)){found=i;break;}
            if(found>=0){
                if(first)c.sources.set(found,Source.restore(url,c.sources.get(found).feed,12000));
            }else if(c.sources.size()<32){
                c.sources.add(Source.restore(url,z[2],first?12000:-1));
                if(other==null)ix.byUrl.put(url,c);
            }
        }
    }
}
