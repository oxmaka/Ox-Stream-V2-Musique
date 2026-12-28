package fr.ox.v2;

import android.app.*;
import android.content.*;
import android.net.Uri;
import java.util.*;

/** Le guide appartient au site. Ox n'échange avec lui ni clé ni adresse de lecture. */
final class BowdGuide {
    static final int REQUEST=3425;
    static final String GUIDE="https://bowdtv.com/live?view=guide";
    static final String[] FILTERS={"__all","","CANAL+","OCS","beIN"};
    static String guide(String filter){
        if(filter.equals("__all"))return GUIDE+"&country=__all";
        return filter.isEmpty()?GUIDE:GUIDE+"&q="+Uri.encode(filter)+"&country=France";
    }
    static boolean allowed(String url){
        if(url==null||!url.startsWith(GUIDE))return false;
        for(String q:FILTERS)if(url.equals(guide(q)))return true;
        String candidate=Uri.parse(url).getQueryParameter("q");
        return candidate!=null&&candidate.matches("CANAL[+] (?:LIVE (?:1[0-2]|[1-9])|SPORT [1-5]|PREMIERE)")&&guide(candidate).equals(url);
    }
    static void choose(LiveTV host){
        new AlertDialog.Builder(host).setTitle("BowdTV  ·  Guide en ligne")
            .setItems(new String[]{"Toutes les chaînes et tous les pays","France  ·  Toutes les chaînes","France  ·  Canal+","France  ·  OCS","France  ·  beIN Sports","Ouvrir le guide dans le navigateur"},
            (dialog,i)->{
                if(i==FILTERS.length)browser(host,guide("__all"));
                else open(host,FILTERS[i]);
            }).show();
    }
    static void open(LiveTV host,String filter){
        host.startActivityForResult(new Intent(host,WebPlayer.class).putExtra("url",guide(filter))
            .putExtra("title","BowdTV"),REQUEST);
    }
    static void browser(Activity a,String url){
        if(!allowed(url))return;
        try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE));}
        catch(ActivityNotFoundException|SecurityException ex){
            android.widget.Toast.makeText(a,"Navigateur indisponible sur cet appareil",android.widget.Toast.LENGTH_LONG).show();
        }
    }
    // Une correspondance utilise les sources propres au guide Ox, jamais les liens de session du site.
    static List<LiveGuide.Station> matches(String page,String title,List<LiveGuide.Station> rows){
        if(page==null||title==null||title.length()>130||!page.matches("https://bowdtv[.]com/player/[a-z0-9-]{1,140}")||
            !title.endsWith(" · Bowd"))return Collections.emptyList();
        String name=title.substring(0,title.length()-" · Bowd".length()).trim();
        if(name.isEmpty()||name.contains("://"))return Collections.emptyList();
        String key=LiveProviders.identity(name);
        if(key.isEmpty())return Collections.emptyList();
        String fr=LiveGuide.key(VavooIndex.channel(name,"FR"));
        if(key.equals("ocs"))fr="cine+ocs";
        String id=LiveBackups.id("FR/"+fr);
        List<LiveGuide.Station> matches=new ArrayList<>();
        for(LiveGuide.Station row:rows){
            if(row.sources.isEmpty())continue;
            if(id.equals(row.id)||key.equals(row.search))matches.add(row);
        }
        return matches;
    }
    static LiveGuide.Station match(String page,String title,List<LiveGuide.Station> rows){
        List<LiveGuide.Station> options=matches(page,title,rows);
        return options.size()==1?options.get(0):null;
    }
    static void select(Activity host,List<LiveGuide.Station> options){
        if(options.size()==1){finish(host,options.get(0));return;}
        String[] names=new String[options.size()];
        for(int i=0;i<names.length;i++){
            LiveGuide.Station row=options.get(i);
            names[i]=LiveGuide.countryName(row.code)+"  ·  "+row.title;
        }
        new AlertDialog.Builder(host).setTitle("Choisir l’édition dans Ox")
            .setItems(names,(d,i)->finish(host,options.get(i))).show();
    }
    private static void finish(Activity host,LiveGuide.Station station){
        host.setResult(Activity.RESULT_OK,new Intent().putExtra("station",station.id));
        host.finish();
    }
    static String filterFor(LiveGuide.Station station){
        if(!"FR".equals(station.code))return "";
        String k=station.search;
        if(k.matches("canal[+]live(?:1[0-2]|[1-9])"))return "CANAL+ LIVE "+k.substring(10);
        if(k.matches("canal[+]sport[1-5]"))return "CANAL+ SPORT "+k.substring(11);
        if(k.equals("canal+premiere"))return "CANAL+ PREMIERE";
        return k.startsWith("canal+")?"CANAL+":k.startsWith("beinsport")?"beIN":k.startsWith("ocs")||k.equals("cine+ocs")?"OCS":"";
    }
}
