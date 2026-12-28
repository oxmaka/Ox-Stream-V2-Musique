package fr.ox.v2;

import android.net.Uri;
import androidx.media3.common.C;
import androidx.media3.datasource.*;
import java.net.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import okhttp3.*;

/** Réseau séparé pour le direct. Les mêmes contrôles s'appliquent aux variantes et aux segments HLS. */
final class LiveHttp extends BaseDataSource {
    static boolean external(InetAddress addr){
        if(addr.isAnyLocalAddress()||addr.isLoopbackAddress()||addr.isLinkLocalAddress()||
           addr.isSiteLocalAddress()||addr.isMulticastAddress())return false;
        byte[] raw=addr.getAddress();
        if(raw.length==16)return (raw[0]&0xe0)==0x20 && !(raw[0]==0x20&&raw[1]==2);
        int a=raw[0]&255,b=raw[1]&255;
        return a!=0&&a<224&&!(a==100&&b>=64&&b<=127)&&!(a==198&&(b==18||b==19))&&!(a==192&&b==0);
    }
    static final OkHttpClient client=new OkHttpClient.Builder().connectTimeout(6,TimeUnit.SECONDS)
        .readTimeout(9,TimeUnit.SECONDS).callTimeout(25,TimeUnit.SECONDS).followRedirects(false)
        .proxy(Proxy.NO_PROXY).dns(host->{
            List<InetAddress> addresses=Dns.SYSTEM.lookup(host);
            for(InetAddress a:addresses)if(!external(a))throw new UnknownHostException("Adresse non publique");
            return addresses;
        }).build();
    static final OkHttpClient patient=client.newBuilder().connectTimeout(12,TimeUnit.SECONDS)
        .readTimeout(23,TimeUnit.SECONDS).callTimeout(39,TimeUnit.SECONDS).build();
    // Une session par lecture. La liste publique et les mises à jour restent exclusivement en HTTPS.
    static final class Relay {
        final String entry;
        final boolean sports,index;
        volatile String origin;
        Relay(String entry){this(entry,false);}
        Relay(String entry,boolean sport){this.entry=entry;this.index=VavooIndex.ENTRY.matcher(entry).matches();this.sports=sport&&LiveProviders.BEIN.matcher(entry).matches();}
        boolean allow(String url,boolean fromEntry){
            if(sports)return !fromEntry&&url.length()<150&&url.matches("http://185[.]227[.]34[.]246(?::80)?/hls/[a-fA-F0-9]{32}/[0-9._-]{1,48}[.]ts");
            if((!index&&!LiveExtras.RELAY.matcher(entry).matches())||url.length()>4096)return false;
            try{
                URI u=URI.create(url);
                String host=u.getHost();
                if(!"http".equals(u.getScheme())||u.getPort()!=8008||
                   !("109.205.187.150".equals(host)||"185.244.37.56".equals(host)||
                     index&&("31.43.191.140".equals(host)||"31.43.191.154".equals(host)||"31.43.191.202".equals(host)))||
                   u.getRawUserInfo()!=null||u.getRawFragment()!=null||u.getRawQuery()!=null)return false;
                if(index&&(!u.getRawPath().matches("/[a-zA-Z0-9._~%+/=-]{1,2048}[.](?:m3u8|ts|aac|mp4|m4s)")||u.getRawPath().contains("..")))return false;
                if(fromEntry)origin=host;
                return host.equals(origin);
            }catch(IllegalArgumentException ex){return false;}
        }
    }
    static Response request(String link,String tag,String range)throws IOException{
        return request(link,tag,range,null);
    }
    static Response request(String link,String tag,String range,Relay relay)throws IOException{
        return request(link,tag,range,relay,false);
    }
    // Une radio continue peut rester ouverte plusieurs heures. Garder les délais de connexion et de lecture.
    static final OkHttpClient radioClient=client.newBuilder().callTimeout(0,TimeUnit.SECONDS).build();
    private static Response request(String link,String tag,String range,Relay relay,boolean radio)throws IOException{
        boolean fromEntry=relay!=null&&link.equals(relay.entry);
        boolean switched=false;
        for(int hops=0;hops<6;hops++){
            if(!LiveGuide.safe(link)&&(relay==null||!relay.allow(link,fromEntry&&hops==1)))throw new IOException("URL refusée");
            Request.Builder b=new Request.Builder().url(link).header("User-Agent","OxStream/2.26.5 (Android TV)");
            if(tag!=null&&!tag.isEmpty()&&hops==0)b.header("If-None-Match",tag);
            if(range!=null)b.header("Accept-Encoding","identity").header("Range",range);
            Response res;
            // Une panne de DNS ou de passerelle peut toucher un seul des deux index.
            // Seule l'adresse publique initiale est interchangeable. Jamais un segment.
            boolean mirror=fromEntry&&relay.index&&hops==0&&!switched;
            try{res=(radio?radioClient:relay==null?client:patient).newCall(b.build()).execute();}
            catch(UnknownHostException|ConnectException|SocketTimeoutException ex){
                if(!mirror||Thread.currentThread().isInterrupted())throw ex;
                link=VavooIndex.alternate(link);switched=true;hops--;continue;
            }
            if(mirror&&(res.code()==502||res.code()==503||res.code()==504)){
                res.close();link=VavooIndex.alternate(link);switched=true;hops--;continue;
            }
            if(res.isSuccessful()||res.code()==304&&tag!=null)return res;
            try{
                if(!res.isRedirect())throw new IOException("Réponse "+res.code());
                String loc=res.header("Location");
                HttpUrl dest=loc==null?null:res.request().url().resolve(loc);
                if(dest==null)throw new IOException("Destination inconnue");
                link=dest.toString();
            }finally{res.close();}
        }
        throw new IOException("Trop de redirections");
    }
    static byte[] bytes(Response r,int max)throws IOException{
        if(r.body()==null||r.body().contentLength()>max)throw new IOException("Fichier trop grand");
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[16384];
        InputStream input=r.body().byteStream();
        for(int n;(n=input.read(buffer))!=-1;){
            if(out.size()+n>max)throw new IOException("Limite atteinte");
            out.write(buffer,0,n);
        }
        return out.toByteArray();
    }
    private Response response;
    private InputStream data;
    private long left;
    private final Relay relay;
    LiveHttp(){this(null);}
    private final boolean radio;
    LiveHttp(Relay relay){this(relay,false);}
    LiveHttp(Relay relay,boolean radio){super(true);this.relay=relay;this.radio=radio;}
    @Override public long open(DataSpec spec)throws IOException{
        transferInitializing(spec);
        String range=null;
        if(spec.position!=0||spec.length!=C.LENGTH_UNSET)
            range="bytes="+spec.position+"-"+(spec.length==C.LENGTH_UNSET?"":Long.toString(spec.position+spec.length-1));
        Response r=request(spec.uri.toString(),null,range,relay,radio);
        if(r.body()==null||spec.position>0&&r.code()!=206){r.close();throw new IOException("Segment incomplet");}
        response=r;data=r.body().byteStream();
        left=spec.length==C.LENGTH_UNSET?r.body().contentLength():spec.length;
        transferStarted(spec);return left;
    }
    @Override public Uri getUri(){return response==null?null:Uri.parse(response.request().url().toString());}
    @Override public Map<String,List<String>> getResponseHeaders(){
        return response==null?Collections.emptyMap():response.headers().toMultimap();
    }
    @Override public int read(byte[] out,int off,int len)throws IOException{
        if(len==0)return 0;
        if(left==0)return C.RESULT_END_OF_INPUT;
        int n=data.read(out,off,left<0?len:(int)Math.min(left,len));
        if(n>0){if(left>0)left-=n;bytesTransferred(n);}
        return n;
    }
    @Override public void close(){
        if(response!=null){response.close();response=null;data=null;transferEnded();}
    }
}
