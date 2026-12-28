package fr.ox.v2;

import java.io.*;
import java.net.*;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;
import javax.net.ssl.HttpsURLConnection;

/** Parsing M3U indépendant de l'interface, pas d'enregistrement implicite des URL. */
final class Streams {
    static final int LIMIT=5000;
    static final class Entry {
        final String title,url,group;
        Entry(String t,String u,String g){
            title=shorten(t,100);url=u;group=shorten(g,50);
        }
        boolean matches(String s){return normalized(title+" "+group).contains(normalized(s));}
    }
    static String shorten(String s,int max){
        s=s.replaceAll("[\\p{Cntrl}]+"," ").trim();
        return s.substring(0,Math.min(max,s.length()));
    }
    static String normalized(String s){
        return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);
    }
    static boolean allowed(String raw){
        try{
            URI u=new URI(raw);
            return "https".equalsIgnoreCase(u.getScheme())&&u.getHost()!=null&&u.getRawUserInfo()==null&&raw.length()<=4096;
        }catch(Exception e){return false;}
    }
    static String name(String raw){
        if(!allowed(raw))return "Fichier";
        return URI.create(raw).getHost();
    }
    static ArrayList<Entry> load(String raw)throws IOException{
        for(int i=0;i<5;i++){
            if(!allowed(raw))throw new IOException();
            HttpsURLConnection c=(HttpsURLConnection)new URL(raw).openConnection();
            try{
                c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(6000);c.setReadTimeout(9500);
                c.setUseCaches(false);
                int status=c.getResponseCode();
                if(status>=300&&status<400){
                    String next=c.getHeaderField("Location");
                    if(next==null)throw new IOException();
                    raw=new URL(c.getURL(),next).toString();continue;
                }
                if(status<200||status>299||c.getContentLengthLong()>4_194_304)throw new IOException();
                try(InputStream s=c.getInputStream()){return parse(s,raw);}
            }finally{c.disconnect();}
        }
        throw new IOException();
    }
    static ArrayList<Entry> parse(InputStream input,String base)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buf=new byte[16384];
        for(int n;(n=input.read(buf))!=-1;){
            if(out.size()+n>4_194_304||Thread.currentThread().isInterrupted())throw new IOException();
            out.write(buf,0,n);
        }
        String text=out.toString("UTF-8").replace("\ufeff","");
        ArrayList<Entry> items=new ArrayList<>();
        if(Pattern.compile("(?m)^\\s*#EXT-X-").matcher(text).find()){
            if(allowed(base))items.add(new Entry(name(base),base,"HLS"));
            return items;
        }
        BufferedReader lines=new BufferedReader(new StringReader(text));
        Pattern cat=Pattern.compile("group-title\\s*=\\s*\"([^\"]*)\"",Pattern.CASE_INSENSITIVE);
        LinkedHashSet<String> seen=new LinkedHashSet<>();
        String title="",group="",line;
        while((line=lines.readLine())!=null&&items.size()<LIMIT){
            String r=line.trim();
            if(r.length()>8192||r.isEmpty())continue;
            if(r.startsWith("#EXTINF:")){
                Matcher m=cat.matcher(r);
                group=m.find()?m.group(1):"";
                boolean quoted=false;title="";
                for(int i=8;i<r.length();i++){
                    char ch=r.charAt(i);
                    if(ch=='"')quoted=!quoted;
                    if(ch==','&&!quoted){title=r.substring(i+1).trim();break;}
                }
            }else if(r.startsWith("#EXTGRP:"))group=r.substring(8).trim();
            else if(!r.startsWith("#")){
                try{
                    String link=allowed(base)?new URI(base).resolve(r).toString():r;
                    if(allowed(link)&&seen.add(link))
                        items.add(new Entry(title.isEmpty()?name(link):title,link,group));
                }catch(Exception ignored){}
                title="";group="";
            }
        }
        return items;
    }
    static String time(int ms){
        int total=Math.max(0,ms/1000);
        return String.format(Locale.ROOT,"%d:%02d:%02d",total/3600,(total/60)%60,total%60);
    }
}
