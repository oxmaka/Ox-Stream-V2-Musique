package fr.ox.v2;

import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;
import androidx.media3.common.PlaybackException;
import java.net.*;
import java.util.ArrayList;
import javax.net.ssl.SSLException;

/** Diagnostic local de M6. Ne conserve ni URL, ni jeton, ni adresse IP. */
final class M6Live {
    static final String DIRECT="https://www.m6.fr/m6/direct";
    static boolean matches(LiveGuide.Station c){
        return c!=null&&c.number==6&&"FR/m6".equals(c.id);
    }
    boolean reduced;
    final ArrayList<String> errors=new ArrayList<>();
    void reset(){reduced=false;errors.clear();}
    void record(int source,String reason){
        if(errors.size()>=4)errors.remove(0);
        errors.add((source+1)+(reduced?" SD":"")+" · "+reason);
    }
    String summary(){return android.text.TextUtils.join("    /    ",errors);}
    static String error(Throwable ex){
        Throwable t=ex;
        for(int i=0;t!=null&&i<12;i++,t=t.getCause()){
            if(t instanceof UnknownHostException)return "DNS";
            if(t instanceof SocketTimeoutException)return "délai";
            if(t instanceof SSLException)return "TLS";
            if(t instanceof ConnectException||t instanceof NoRouteToHostException)return "réseau";
            String m=t.getMessage();
            if(m!=null&&m.matches("Réponse [0-9]{3}"))return "HTTP "+m.substring(8);
            if("URL refusée".equals(m))return "lien refusé";
        }
        if(ex instanceof PlaybackException){
            int code=((PlaybackException)ex).errorCode;
            if(code>=4000&&code<5000)return "vidéo "+code;
            if(code>=5000&&code<6000)return "audio "+code;
            if(code>=3000&&code<4000)return "format "+code;
            return "lecteur "+code;
        }
        return "connexion";
    }
    static void official(LiveTV host){
        try{
            host.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(DIRECT)).addCategory(Intent.CATEGORY_BROWSABLE));
        }catch(RuntimeException unavailable){
            Toast.makeText(host,"Ouvre M6+ sur la TV ou www.m6.fr/m6/direct",Toast.LENGTH_LONG).show();
        }
    }
}
