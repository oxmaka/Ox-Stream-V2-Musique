package fr.ox.v2;

import android.webkit.WebResourceResponse;
import java.io.*;
import java.util.*;
import java.net.URL;
import java.util.zip.GZIPInputStream;
import javax.net.ssl.HttpsURLConnection;

/** FRAnime indexe des références. Jamais de page de lecture dans le navigateur. */
final class AnimeFeed {
    static final String API="https://api.franime.fr/api/";
    static final int LIMIT=18*1024*1024;
    private static final long AGE=6L*3600*1000;
    private static final Object LOCK=new Object();
    private static final java.util.concurrent.atomic.AtomicBoolean launched=new java.util.concurrent.atomic.AtomicBoolean();
    private static volatile long checkedAt;
    static volatile String status="Vérification…";
    static void launch(File root){
        if(!launched.compareAndSet(false,true))return;
        checkedAt=0;status="Vérification…";
        new Thread(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            try(InputStream ignored=catalogue(root)){}catch(IOException unavailable){status="Indisponible";}
            finally{launched.set(false);}
        },"ox-index-anime").start();
    }
    static boolean reference(String key){
        return key!=null&&key.matches("[1-9][0-9]{0,15}/[0-9]{1,3}/[0-9]{1,4}/(?:vf|vo)/[0-9]{1,2}");
    }
    private static boolean download(String route,OutputStream out,int limit,long since)throws IOException{
        HttpsURLConnection c=(HttpsURLConnection)new URL(API+route).openConnection();
        if(since>0)c.setIfModifiedSince(since);
        c.setConnectTimeout(6000);c.setReadTimeout(16000);
        c.setInstanceFollowRedirects(false);c.setUseCaches(false);
        c.setRequestProperty("User-Agent","OxStreamAndroid/2.6");
        c.setRequestProperty("Accept-Encoding","gzip");
        c.setRequestProperty("Accept",route.equals("animes")?"application/json":"text/plain");
        try{
            if(since>0&&c.getResponseCode()==304)return false;
            if(c.getResponseCode()!=200)throw new IOException("Catalogue indisponible");
            if(route.equals("animes")&&!String.valueOf(c.getContentType()).toLowerCase(Locale.ROOT).contains("application/json"))
                throw new IOException("Format inattendu");
            try(InputStream raw=c.getInputStream();
                InputStream in="gzip".equalsIgnoreCase(c.getContentEncoding())?new GZIPInputStream(raw,32768):raw){
                byte[] b=new byte[32768];int total=0,n,first=-1,last=-1;
                while((n=in.read(b))!=-1){
                    total+=n;
                    if(total>limit)throw new IOException("Réponse trop longue");
                    for(int i=0;i<n&&first<0;i++)if(b[i]>32)first=b[i];
                    for(int i=n-1;i>=0;i--)if(b[i]>32){last=b[i];break;}
                    out.write(b,0,n);
                }
                if(total==0||route.equals("animes")&&(first!='['||last!=']'||total<1024))
                    throw new IOException("Réponse incomplète");
            }
            return true;
        }finally{c.disconnect();}
    }
    static InputStream catalogue(File root)throws IOException{
        synchronized(LOCK){
            File index=new File(root,"franime-index.json");
            long age=System.currentTimeMillis()-index.lastModified();
            long now=System.currentTimeMillis();
            boolean fresh=checkedAt>0&&checkedAt<=now&&now-checkedAt<AGE;
            if(!index.isFile()||age<0||!fresh){
                File part=File.createTempFile("franime-",".part",root);
                try{
                    boolean changed;
                    long since=index.isFile()&&age>=0&&age<7L*24*3600*1000?index.lastModified():0L;
                    try(FileOutputStream file=new FileOutputStream(part)){changed=download("animes",file,LIMIT,since);}
                    if(changed){
                        // Un corps HTML ou un JSON tronqué ne doit pas écraser le dernier index lisible.
                        try(android.util.JsonReader json=new android.util.JsonReader(
                                new InputStreamReader(new BufferedInputStream(new FileInputStream(part)),"UTF-8"))){
                            json.beginArray();
                            int count=0;
                            while(json.hasNext()){
                                if(++count>15000||json.peek()!=android.util.JsonToken.BEGIN_OBJECT)throw new IOException("Index incorrect");
                                json.skipValue();
                            }
                            json.endArray();
                            if(count==0||json.peek()!=android.util.JsonToken.END_DOCUMENT)throw new IOException("Index vide");
                        }catch(RuntimeException malformed){throw new IOException("Format incorrect",malformed);}
                        if(!part.renameTo(index))throw new IOException("Cache non disponible");
                    }else index.setLastModified(now);
                    checkedAt=now;status="À jour";
                }catch(IOException unavailable){
                    if(!index.isFile()||age<0||age>7L*24*3600*1000){status="Indisponible";throw unavailable;}
                    status="En cache";
                    checkedAt=now-AGE+60000;
                }finally{if(part.exists())part.delete();}
            }
            return new BufferedInputStream(new FileInputStream(index),65536);
        }
    }
    static WebResourceResponse read(File root,String path)throws IOException{
        InputStream response;
        if("index".equals(path))response=catalogue(root);
        else if(reference(path)){
            ByteArrayOutputStream body=new ByteArrayOutputStream();
            download("anime/"+path,body,4096,0L);
            response=new ByteArrayInputStream(body.toByteArray());
        }else return Catalog.reject();
        return new WebResourceResponse("text/plain","UTF-8",200,"OK",Collections.singletonMap("Cache-Control","no-store"),response);
    }
}
