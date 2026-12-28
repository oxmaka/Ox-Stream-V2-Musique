package fr.ox.v2;

import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import java.util.zip.GZIPInputStream;
import android.content.Context;
import android.webkit.WebResourceResponse;

/** Seuls les noms validés à partir de l'annuaire et les deux miroirs connus
 * peuvent fournir des fiches. Aucun script distant n'est exécuté. */
final class CoflixDirectory {
    static final String DIRECTORY="https://coflix.domains/";
    static final String[] DEFAULTS={"coflix.esq","coflix.meme"};
    static volatile List<String> domains=Collections.unmodifiableList(Arrays.asList(DEFAULTS));
    static volatile String status="Détection en cours…";
    static volatile String homeHost="",home="";
    static boolean busy;
    static final Pattern LINK=Pattern.compile("(?i)href\\s*=\\s*[\"']https://(coflix[.][a-z]{2,20})/?[\"']");
    static boolean domain(String host){
        return host!=null&&host.matches("coflix[.][a-z]{2,20}")&&!host.matches("coflix[.](domains|blog|localhost|local|internal|onion|invalid|test|example|home|lan)");
    }
    static Set<String> candidates(String body){
        Set<String> result=new LinkedHashSet<>();
        Matcher m=LINK.matcher(body);
        while(m.find()&&result.size()<4){
            String h=m.group(1).toLowerCase(Locale.ROOT);
            if(domain(h))result.add(h);
        }
        return result;
    }
    static boolean homepage(String source,String host){
        return domain(host)&&source.contains("https://"+host+"/film/")&&source.contains("https://"+host+"/serie/")&&
            source.contains("https://"+host+"/animes/")&&source.contains("https://coflix.domains/");
    }
    static boolean permitted(URI u,List<String> current){
        if(!DirectNetwork.clean(u)||!domain(u.getHost())||!current.contains(u.getHost()))return false;
        String p=u.getRawPath(),q=u.getRawQuery();
        if(q==null)return p.equals("/")||p.matches("/(?:films|series|animes)/")||
            p.matches("/(?:film|serie|anime|episode)/[a-zA-Z0-9_-]{1,190}/");
        if(p.equals("/"))return q.matches("s=[a-zA-Z0-9_%.~-]{2,420}");
        if(p.equals("/wp-json/coflix/v1/resolve"))
            return q.matches("(?:tmdb=[1-9][0-9]{0,8}|title=[a-zA-Z0-9_%.~-]{2,420})&type=(?:movie&year=(?:19|20)[0-9]{2}&pid=[1-9][0-9]{0,9}|tv&season=[1-9][0-9]{0,2}&episode=[1-9][0-9]{0,3}&tid=[1-9][0-9]{0,9})(?:&anime=1)?");
        return p.equals("/wp-json/coflix/v1/play")&&q.matches("k=[A-Za-z0-9_%.~-]{1,380}&i=[0-9]{1,3}");
    }
    static String get(URI uri,Set<String> redirects)throws IOException{
        for(InetAddress ip:InetAddress.getAllByName(uri.getHost())){
            if(ip.isSiteLocalAddress()||ip.isAnyLocalAddress()||ip.isLoopbackAddress()||
                ip.isLinkLocalAddress()||ip.isMulticastAddress()||
                (ip instanceof Inet6Address&&(ip.getAddress()[0]&254)==252))throw new IOException("Réseau privé");
        }
        HttpsURLConnection c=(HttpsURLConnection)uri.toURL().openConnection();
        c.setConnectTimeout(4200);c.setReadTimeout(6000);c.setUseCaches(false);
        c.setInstanceFollowRedirects(false);c.setRequestProperty("Accept-Encoding","gzip");
        c.setRequestProperty("User-Agent","OxStreamAndroid/2.16");
        boolean json=uri.getPath().startsWith("/wp-json/");
        c.setRequestProperty("Accept",json?"application/json":"text/html");
        try{
            int code=c.getResponseCode();
            if(redirects!=null&&(code==301||code==302||code==307||code==308)){
                String location=c.getHeaderField("Location");
                if(location!=null&&location.matches("https://coflix[.][a-z]{2,20}/?")){
                    String h=URI.create(location).getHost();if(domain(h))redirects.add(h);
                }
            }
            if(code!=200)throw new IOException("HTTP "+code);
            String mime=String.valueOf(c.getContentType()).toLowerCase(Locale.ROOT);
            if(!mime.startsWith(json?"application/json":"text/html"))throw new IOException("Format incorrect");
            try(InputStream raw=c.getInputStream();InputStream in="gzip".equalsIgnoreCase(c.getContentEncoding())?new GZIPInputStream(raw):raw;
                ByteArrayOutputStream data=new ByteArrayOutputStream()){
                byte[] buf=new byte[16384];
                for(int n;(n=in.read(buf))!=-1;){
                    if(data.size()+n>(json?160000:1600000))throw new IOException("Limite");
                    data.write(buf,0,n);
                }
                return data.toString("UTF-8");
            }
        }finally{c.disconnect();}
    }
    static synchronized void launch(Context ctx){
        if(busy)return;
        busy=true;
        android.content.SharedPreferences prefs=ctx.getSharedPreferences("ox_coflix",0);
        String previous=prefs.getString("last","");
        LinkedHashSet<String> known=new LinkedHashSet<>();
        if(domain(previous))known.add(previous);
        known.addAll(Arrays.asList(DEFAULTS));domains=Collections.unmodifiableList(new ArrayList<>(known));
        status="Détection en cours…";
        new Thread(()->{
            try{
                Set<String> options=new LinkedHashSet<>();
                try{options.addAll(candidates(get(URI.create(DIRECTORY),options)));}catch(IOException ignored){}
                options.addAll(known);
                Set<String> more=new LinkedHashSet<>();
                for(int round=0;round<2;round++){
                    for(String host:options)try{
                        String source=get(URI.create("https://"+host+"/"),more);
                        if(!homepage(source,host))continue;
                        LinkedHashSet<String> list=new LinkedHashSet<>();
                        list.add(host);list.addAll(known);
                        homeHost=host;home=source;domains=Collections.unmodifiableList(new ArrayList<>(list));
                        prefs.edit().putString("last",host).apply();
                        status=host+" · catalogue joignable";return;
                    }catch(IOException ignored){}
                    more.removeAll(options);options=new LinkedHashSet<>(more);
                }
                status="Vérification indisponible";
            }finally{synchronized(CoflixDirectory.class){busy=false;}}
        },"OxCoflix").start();
    }
    static WebResourceResponse read(String target)throws Exception{
        String result;
        if(target.equals("domains"))result=android.text.TextUtils.join("\n",domains);
        else{
            URI u=new URI(target);
            if(!permitted(u,domains))return Catalog.reject();
            result=u.getHost().equals(homeHost)&&u.getRawPath().equals("/")&&u.getRawQuery()==null&&!home.isEmpty()?home:get(u,null);
        }
        return new WebResourceResponse("text/plain","UTF-8",200,"OK",Collections.singletonMap("Cache-Control","no-store"),
            new ByteArrayInputStream(result.getBytes(StandardCharsets.UTF_8)));
    }
}
