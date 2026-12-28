package fr.ox.v2;

import android.content.Context;
import android.net.Uri;
import android.webkit.WebResourceResponse;
import android.util.AtomicFile;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import java.util.zip.GZIPInputStream;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.text.Normalizer;
import org.json.*;

/** Index des chemins de fiches. Aucun flux temporaire ni historique de visionnage. */
final class CatalogIndex {
    static final String[] NAMES={"movies","tvshows","animes"};
    static final String[] LABELS={"Films","Séries","Animés Ox"};
    static final String[] PREFIX={"movies/","tv-show/","animes/"};
    static final int LIMIT=16*1024*1024;
    static final Pattern PATH=Pattern.compile("<loc>https://frembed[.]blog/((?:movies|tv-show|animes/(?:tv|movie))/[a-zA-Z0-9_%.-]{1,200}/[1-9][0-9]{0,8})</loc>");
    static final ExecutorService queue=Executors.newSingleThreadExecutor();
    static final Object lock=new Object();
    static volatile boolean started,busy;
    static volatile String[] states={"En attente","En attente","En attente"};
    static File file(File dir,int i){return new File(dir,"ox-index-"+NAMES[i]+".tsv");}
    static synchronized void launch(Context app,boolean force){
        if(busy||started&&!force)return;
        started=busy=true;
        File root=app.getFilesDir();
        states=new String[]{"Vérification…","Vérification…","Vérification…"};
        queue.execute(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            try{
                for(int i=0;i<3;i++){
                    String label;
                    try{
                        int count=refresh(root,i);
                        label=count+" fiches · à jour";
                    }catch(Exception e){
                        int n=0;
                        try(BufferedReader r=reader(root,i)){while(r.readLine()!=null)n++;}catch(IOException ignored){}
                        label=n>0?n+" fiches · en cache":"Indisponible";
                    }
                    String[] copy=states.clone();copy[i]=label;states=copy;
                }
            }finally{busy=false;}
        });
    }
    static BufferedReader reader(File dir,int i)throws IOException{
        synchronized(lock){
            return new BufferedReader(new InputStreamReader(new AtomicFile(file(dir,i)).openRead(),"UTF-8"),32768);
        }
    }
    static int refresh(File root,int n)throws Exception{
        URL url=new URL("https://frembed.blog/sitemap-"+NAMES[n]+".xml");
        HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
        c.setConnectTimeout(7500);c.setReadTimeout(18000);
        c.setInstanceFollowRedirects(false);c.setUseCaches(false);
        c.setRequestProperty("Accept-Encoding","gzip");c.setRequestProperty("User-Agent","OxStreamAndroid/2.15");
        try{
            if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());
            try(InputStream raw=c.getInputStream();
                InputStream in="gzip".equalsIgnoreCase(c.getContentEncoding())?new GZIPInputStream(raw,32768):raw){
                return replace(root,n,in);
            }
        }finally{c.disconnect();}
    }
    static int replace(File root,int n,InputStream in)throws IOException{
        // La lecture et la validation ont lieu avant toute modification du fichier courant.
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        HashSet<String> ids=new HashSet<>();
        BufferedReader br=new BufferedReader(new InputStreamReader(in,"UTF-8"),32768);
        int size=0;boolean begin=false,end=false;
        for(String line;(line=br.readLine())!=null;){
            if((size+=line.length()+1)>LIMIT||line.length()>65536)throw new IOException("Limite");
            if(line.contains("<urlset"))begin=true;
            if(line.contains("</urlset>"))end=true;
            Matcher m=PATH.matcher(line);
            while(m.find()){
                String route=m.group(1);
                if(!route.startsWith(PREFIX[n])||route.contains("..")||route.contains("%")&&route.matches("(?i).*%(2e|2f|5c).*"))continue;
                int slash=route.lastIndexOf('/');
                String id=route.substring(slash+1);
                String kind=route.substring(0,route.lastIndexOf('/',slash-1));
                if(!ids.add(kind+"/"+id))continue;
                if(ids.size()>85000)throw new IOException("Index trop long");
                data.write(('/'+route+'\n').getBytes("UTF-8"));
            }
        }
        if(!begin||!end||ids.isEmpty())throw new IOException("Index incomplet");
        synchronized(lock){
            AtomicFile dest=new AtomicFile(file(root,n));
            FileOutputStream out=dest.startWrite();
            try{data.writeTo(out);dest.finishWrite(out);}
            catch(IOException e){dest.failWrite(out);throw e;}
        }
        return ids.size();
    }
    static String key(String s){
        return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}+","")
            .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+","-").replaceAll("^-|-$","");
    }
    static JSONArray search(File root,String term)throws JSONException{
        JSONArray result=new JSONArray();
        String needle=key(term);
        if(needle.length()<2||needle.length()>70)return result;
        for(int n=0;n<3;n++)try(BufferedReader br=reader(root,n)){
            int count=0;
            for(String route;(route=br.readLine())!=null;){
                if(!route.contains(needle))continue;
                int last=route.lastIndexOf('/');
                String name=Uri.decode(route.substring(route.lastIndexOf('/',last-1)+1,last)).replace('-',' ').trim();
                if(name.isEmpty()||!key(name).contains(needle))continue;
                JSONObject t=new JSONObject().put("id",route).put("title",name.substring(0,1).toUpperCase(Locale.ROOT)+name.substring(1))
                    .put("tmdb",route.substring(last+1)).put("series",route.startsWith("/tv-show/")||route.startsWith("/animes/tv/"))
                    .put("anime",n==2).put("indexed",true);
                result.put(t);
                if(++count>=16)break;
            }
        }catch(IOException ignored){}
        return result;
    }
    static WebResourceResponse read(Context c,String path)throws Exception{
        String result;
        if(path.equals("status")||path.equals("refresh")){
            if(path.equals("refresh"))launch(c,true);
            JSONArray rows=new JSONArray();
            String[] now=states;
            for(int i=0;i<now.length;i++)rows.put(LABELS[i]+" · "+now[i]);
            rows.put("FRAnime · "+AnimeFeed.status);
            rows.put("Coflix · "+CoflixDirectory.status);
            rows.put("TV · "+LiveStore.status);
            result=new JSONObject().put("rows",rows).put("busy",busy).toString();
        }else if(path.startsWith("find/")&&path.length()<=850){
            result=search(c.getFilesDir(),Uri.decode(path.substring(5))).toString();
        }else return Catalog.reject();
        return new WebResourceResponse("application/json","UTF-8",200,"OK",Collections.singletonMap("Cache-Control","no-store"),new ByteArrayInputStream(result.getBytes("UTF-8")));
    }
}
