package fr.ox.v2;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import okhttp3.*;
import java.util.concurrent.TimeUnit;

/** Canal public utilisé par le code Downloader. Aucun compte GitHub sur le téléviseur. */
final class Updates {
    static final String TAG="v2.0-reezn",FILE="Ox-Stream-V2.apk";
    static final String META="https://api.github.com/repos/oxmaka/Ox-Stream/releases/tags/"+TAG;
    static final String APK="https://github.com/oxmaka/Ox-Stream/releases/download/"+TAG+"/"+FILE;
    static final AtomicBoolean busy=new AtomicBoolean();
    static final String AUTO="update_auto";
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("ox_v2_window",0);}
    static boolean enabled(Context c){return prefs(c).getBoolean(AUTO,true);}
    static final class Release {
        final String version,digest;
        final int size;long asset;
        Release(String v,String d,int n){version=v;digest=d;size=n;}
    }
    static Release parse(String json)throws Exception{
        JSONObject root=new JSONObject(json);
        Matcher m=Pattern.compile("^Ox Stream V2\\s*•\\s*([0-9]{1,4}\\.[0-9]{1,4}\\.[0-9]{1,4})\\s*•.*$").matcher(root.getString("name"));
        if(!TAG.equals(root.getString("tag_name"))||root.optBoolean("draft",true)||!m.matches())throw new IOException();
        JSONArray list=root.getJSONArray("assets");
        Release result=null;
        for(int i=0;i<list.length();i++){
            JSONObject row=list.getJSONObject(i);
            if(!FILE.equals(row.optString("name")))continue;
            String value=row.getString("digest");
            long bytes=row.getLong("size");
            if(result!=null||!"uploaded".equals(row.getString("state"))||!APK.equals(row.getString("browser_download_url"))
                ||!value.matches("sha256:[0-9a-f]{64}")||bytes<100000||bytes>75000000)throw new IOException();
            result=new Release(m.group(1),value.substring(7),(int)bytes);
            result.asset=row.optLong("id",0);
        }
        if(result==null)throw new IOException();
        return result;
    }
    static boolean newer(String candidate,String current){
        if(candidate==null||current==null||!candidate.matches("[0-9]{1,4}([.][0-9]{1,4}){2}")||
                !current.matches("[0-9]{1,4}([.][0-9]{1,4}){2}"))return false;
        String[] n=candidate.split("[.]"),o=current.split("[.]");
        for(int i=0;i<3;i++){int delta=Integer.parseInt(n[i])-Integer.parseInt(o[i]);if(delta!=0)return delta>0;}
        return false;
    }
    static final String BACKUP=APK.substring(0,APK.lastIndexOf('/')+1)+"Ox-Stream-update.json";
    static final String ASSETS="https://api.github.com/repos/oxmaka/Ox-Stream/releases/assets/";
    private static final class Transport {
        static final OkHttpClient client=new OkHttpClient.Builder()
            .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(true)
            .connectTimeout(12,TimeUnit.SECONDS).readTimeout(25,TimeUnit.SECONDS)
            .callTimeout(90,TimeUnit.SECONDS).build();
    }
    static boolean github(URI u){
        String host=u.getHost(),text=u.toString();
        return "https".equals(u.getScheme())&&u.getUserInfo()==null&&u.getPort()==-1&&u.getFragment()==null&&
            ("release-assets.githubusercontent.com".equals(host)||"objects.githubusercontent.com".equals(host)||
            "github-releases.githubusercontent.com".equals(host)||APK.equals(text)||META.equals(text)||BACKUP.equals(text)||
            text.startsWith(ASSETS)&&text.substring(ASSETS.length()).matches("[1-9][0-9]{0,17}")||
            text.startsWith(APK+"?v=")&&text.substring(APK.length()+3).matches("[a-f0-9]{16}"));
    }
    private static void fetch(String target,OutputStream out,int max)throws Exception{
        HttpUrl url=HttpUrl.get(target);
        for(int hop=0;hop<5;hop++){
            if(url==null||!github(url.uri()))throw new IOException("Adresse GitHub refusée");
            Request req=new Request.Builder().url(url).header("User-Agent","OxStream-Updater/2.15")
                .header("Cache-Control","no-cache")
                .header("Accept",target.startsWith(ASSETS)?"application/octet-stream":"*/*").build();
            try(Response response=Transport.client.newCall(req).execute()){
                if(response.isRedirect()){
                    String loc=response.header("Location");
                    if(loc==null)throw new IOException("Redirection incomplète");
                    url=url.resolve(loc);continue;
                }
                if(response.code()!=200)throw new IOException("GitHub HTTP "+response.code());
                ResponseBody body=response.body();
                if(body==null||body.contentLength()>max)throw new IOException("Taille inattendue");
                try(InputStream in=body.byteStream()){
                    byte[] chunk=new byte[32768];int total=0;
                    for(int n;(n=in.read(chunk))!=-1;){
                        total+=n;if(total>max)throw new IOException("Taille inattendue");
                        out.write(chunk,0,n);
                    }
                    if(total==0)throw new IOException("Réponse vide");
                }
                return;
            }
        }
        throw new IOException("Trop de redirections");
    }
    static Release metadata(String endpoint)throws Exception{
        ByteArrayOutputStream body=new ByteArrayOutputStream();
        fetch(endpoint,body,250000);
        try{return parse(body.toString("UTF-8"));}
        catch(Exception malformed){throw new IOException("Fiche de version illisible");}
    }
    static Release latest()throws Exception{
        try{return metadata(META);}
        catch(Exception first){
            try{return metadata(BACKUP);}
            catch(Exception second){second.addSuppressed(first);throw second;}
        }
    }
    static String[] paths(Release r){
        String fresh=APK+"?v="+r.digest.substring(0,16);
        return new String[]{fresh,r.asset>0?ASSETS+r.asset:APK,APK};
    }
    static void download(Context c,File dir,File apk,Release r)throws Exception{
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Dossier inaccessible");
        if(valid(c,apk,r))return;
        if(dir.getUsableSpace()<r.size+1048576L)throw new IOException("Stockage insuffisant");
        File tmp=new File(dir,"pending.apk");
        Exception last=null;
        for(String url:new java.util.LinkedHashSet<>(Arrays.asList(paths(r)))){
            try{
                try(FileOutputStream file=new FileOutputStream(tmp)){fetch(url,file,r.size);file.getFD().sync();}
                if(tmp.length()!=r.size)throw new IOException("Fichier incomplet");
                if(!valid(c,tmp,r))throw new IOException("APK non conforme");
                if(!tmp.renameTo(apk))throw new IOException("Écriture impossible");
                return;
            }catch(Exception e){last=e;}
            finally{tmp.delete();}
        }
        throw last;
    }
    static boolean authentic(PackageInfo old,PackageInfo next,Release release){
        return next!=null&&old.packageName!=null&&old.packageName.equals(next.packageName)&&
            release.version.equals(next.versionName)&&newer(next.versionName,old.versionName)&&
            next.versionCode>old.versionCode&&old.signatures!=null&&old.signatures.length==1&&
            Arrays.equals(old.signatures,next.signatures);
    }
    static boolean valid(Context c,File f,Release r)throws Exception{
        if(!f.isFile()||f.length()!=r.size)return false;
        MessageDigest sha=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(f)){
            byte[] buf=new byte[32768];for(int n;(n=in.read(buf))!=-1;)sha.update(buf,0,n);
        }
        StringBuilder d=new StringBuilder();for(byte b:sha.digest())d.append(String.format(Locale.ROOT,"%02x",b&255));
        if(!r.digest.equals(d.toString()))return false;
        PackageManager pm=c.getPackageManager();
        PackageInfo old=pm.getPackageInfo(c.getPackageName(),PackageManager.GET_SIGNATURES);
        PackageInfo next=pm.getPackageArchiveInfo(f.getAbsolutePath(),PackageManager.GET_SIGNATURES);
        if(!authentic(old,next,r))return false;
        if(Build.VERSION.SDK_INT>=28){
            // Sur Android 9, le drapeau moderne seul ne remplit pas toujours signingInfo
            // pour une archive. Demander les deux et contrôler le signataire installé.
            int flags=PackageManager.GET_SIGNATURES|PackageManager.GET_SIGNING_CERTIFICATES;
            PackageInfo installed=pm.getPackageInfo(c.getPackageName(),flags);
            PackageInfo modern=pm.getPackageArchiveInfo(f.getAbsolutePath(),flags);
            if(installed==null||installed.signingInfo==null||modern==null||!authentic(old,modern,r))return false;
            android.content.pm.Signature[] expected=installed.signingInfo.getApkContentsSigners();
            if(expected==null||expected.length!=1||!Arrays.equals(expected,modern.signatures))return false;
            if(modern.signingInfo==null||!Arrays.equals(expected,modern.signingInfo.getApkContentsSigners()))return false;
        }
        return true;
    }
    static void toast(Activity a,String msg){Toast.makeText(a,msg,Toast.LENGTH_LONG).show();}
    static boolean visible(Activity a){
        return !a.isFinishing()&&!a.isDestroyed()&&a.hasWindowFocus()&&(!(a instanceof Catalog)||((Catalog)a).player==null);
    }
    static boolean permission(Activity a){
        return Build.VERSION.SDK_INT<26||a.getPackageManager().canRequestPackageInstalls();
    }
    static void settings(Activity a){
        for(Intent i:new Intent[]{new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())),
                new Intent(Settings.ACTION_SECURITY_SETTINGS),new Intent(Settings.ACTION_SETTINGS)}){
            try{
                a.startActivity(i);prefs(a).edit().putBoolean("resume_update",true).apply();return;
            }catch(RuntimeException ignored){}
        }
        toast(a,"Réglages indisponibles. Code Downloader 3425293.");
    }
    static void show(Activity a,File f,Release r){
        if(!permission(a)){
            new AlertDialog.Builder(a).setTitle("Ox Stream "+r.version+" est prête")
                .setMessage("Autorise l’installation pour Ox Stream dans les réglages, puis reviens ici pour confirmer la mise à jour.")
                .setNegativeButton("Plus tard",null).setPositiveButton("Réglages",(dialog,which)->settings(a)).show();return;
        }
        try{
            Uri uri=FileProvider.getUriForFile(a,a.getPackageName()+".updates",f);
            for(String action:new String[]{Intent.ACTION_VIEW,Intent.ACTION_INSTALL_PACKAGE})try{
                Intent install=new Intent(action).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                if(Intent.ACTION_VIEW.equals(action))install.setDataAndType(uri,"application/vnd.android.package-archive");
                else install.setData(uri);
                install.setClipData(android.content.ClipData.newRawUri("Ox Stream",uri));
                a.startActivity(install);return;
            }catch(RuntimeException ignored){}
        }catch(RuntimeException ignored){}
        toast(a,"Installateur Android indisponible. Code Downloader 3425293.");
    }
    static String reason(Exception e){
        if(e instanceof java.net.UnknownHostException)return "GitHub inaccessible (DNS)";
        if(e instanceof javax.net.ssl.SSLException)return "Connexion sécurisée refusée. Vérifie la date de la TV";
        if(e instanceof InterruptedIOException)return "Délai réseau dépassé";
        String s=e.getMessage();
        if(s!=null&&s.matches("GitHub HTTP [0-9]{3}|Taille inattendue|Fichier incomplet|APK non conforme|Écriture impossible|Stockage insuffisant|Dossier inaccessible|Fiche de version illisible|Réponse vide|Adresse GitHub refusée"))return s;
        return "Connexion interrompue";
    }
    // Accès sur le fil UI. Une vérification manuelle peut reprendre le contrôle de celle du démarrage.
    private static java.lang.ref.WeakReference<Activity> owner=new java.lang.ref.WeakReference<>(null);
    private static boolean requested;
    private static Release ready;
    private static File saved;
    static void deliver(Activity a){
        if(ready==null||!visible(a)||!requested&&!enabled(a))return;
        Release release=ready;ready=null;
        prefs(a).edit().putLong("update_checked",System.currentTimeMillis()).apply();
        show(a,saved,release);
    }
    static void resume(Activity a,boolean first){
        boolean back=prefs(a).getBoolean("resume_update",false);
        if(back)prefs(a).edit().remove("resume_update").apply();
        if(back&&permission(a))check(a,true);
        else if(back)toast(a,"Ox n’a pas encore l’autorisation d’installer la mise à jour.");
        else if(first&&enabled(a)&&ready==null)check(a,false);
    }
    static void check(Activity a,boolean manual){
        long since=System.currentTimeMillis()-prefs(a).getLong("update_checked",0);
        if(!manual&&since>=0&&since<6*60*60*1000L)return;
        if(manual){
            owner=new java.lang.ref.WeakReference<>(a);requested=true;
            toast(a,"Vérification de la version et du fichier…");
        }
        if(!busy.compareAndSet(false,true))return;
        owner=new java.lang.ref.WeakReference<>(a);requested=manual;ready=null;
        Context c=a.getApplicationContext();
        new Thread(()->{
            File dir=new File(c.getCacheDir(),"updates"),apk=new File(dir,FILE);
            String step="Version";
            try{
                Release r=latest();
                String current=c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName;
                if(!newer(r.version,current)){
                    apk.delete();prefs(c).edit().putLong("update_checked",System.currentTimeMillis()).apply();
                    a.runOnUiThread(()->{
                        busy.set(false);Activity activity=owner.get();
                        if(requested&&activity!=null)toast(activity,"Ox Stream "+current+" est à jour");
                    });
                    return;
                }
                step="Téléchargement";
                a.runOnUiThread(()->{Activity activity=owner.get();if(requested&&activity!=null)toast(activity,"Téléchargement d’Ox Stream "+r.version+"…");});
                download(c,dir,apk,r);
                a.runOnUiThread(()->{
                    busy.set(false);saved=apk;ready=r;
                    Activity activity=owner.get();if(activity!=null)deliver(activity);
                });
            }catch(Exception e){
                String msg=step+" · "+reason(e);
                a.runOnUiThread(()->{
                    busy.set(false);Activity activity=owner.get();
                    if(!requested||activity==null||activity.isDestroyed()||activity.isFinishing())return;
                    new AlertDialog.Builder(activity).setTitle("Mise à jour interrompue")
                        .setMessage(msg).setNegativeButton("Fermer",null)
                        .setPositiveButton("Réessayer",(d,w)->check(activity,true)).show();
                });
            }
        },"OxUpdate").start();
    }
}
