package fr.ox.v2;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import com.ead.lib.moongetter.uqload.UqloadPayload;

/** Analyseur MoonGetter 2.0.0-beta02, sans moteur de navigateur ni appel de script distant. */
final class MoonBridge {
    private MoonBridge(){}
    static byte[] extract(String html)throws IOException {
        if(html==null||html.length()>750000)throw new IOException();
        try{
            LinkedHashSet<String> urls=new LinkedHashSet<>();
            for(String url:UqloadPayload.INSTANCE.sources(html)){
                if(DirectNetwork.playable(url)&&url.matches("https://strm[0-9]{1,3}[.]uqload[.]vc/[^\\s]+"))urls.add(url);
                if(urls.size()>=5)break;
            }
            if(urls.isEmpty())throw new IOException();
            StringBuilder body=new StringBuilder();for(String url:urls){if(body.length()>0)body.append('\n');body.append(url);}return body.toString().getBytes(StandardCharsets.UTF_8);
        }catch(RuntimeException|LinkageError|StackOverflowError e){throw new IOException("Analyse de la vidéo impossible");}
    }
}
