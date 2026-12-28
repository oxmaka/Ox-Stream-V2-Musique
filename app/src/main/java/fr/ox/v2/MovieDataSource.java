package fr.ox.v2;

import android.net.Uri;
import androidx.media3.datasource.*;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Map;

/** Les références HLS restent sur l'origine de la variante validée.
 * Les fragments Vidara à extension .js ne sont jamais interprétés comme du texte. */
final class MovieDataSource implements DataSource {
    private final DataSource network;
    private DataSource upstream;
    private final String origin;
    private final byte[] prefix = new byte[376];
    private int pos = prefix.length;
    MovieDataSource(DataSource source,String video){
        network=upstream=source;
        origin=video==null ? null : URI.create(video).getHost();
    }
    static boolean accepts(String origin,String address) {
        try {
            URI u=URI.create(address);
            return origin!=null && origin.equals(u.getHost()) &&
                (DirectNetwork.allowed("list",u,false)||DirectNetwork.allowed("probe",u,false));
        } catch(IllegalArgumentException ex) { return false; }
    }
    @Override public long open(DataSpec spec)throws IOException {
        pos=prefix.length;
        String address=spec.uri.toString();
        if(!accepts(origin,address))throw new IOException("Origine vidéo invalide");
        byte[] list=spec.position==0&&spec.length==-1&&address.contains(".m3u8")
            ?PlaybackLists.take(address,System.nanoTime()):null;
        upstream=list==null?network:new ByteArrayDataSource(list);
        long size=upstream.open(spec);
        Uri actual=upstream.getUri();
        if(actual==null||!accepts(origin,actual.toString()))throw new IOException("Redirection refusée");
        String path=actual.getPath();
        if(path.endsWith(".js")||spec.uri.getPath().endsWith(".js")){
            if(spec.position!=0)throw new IOException("Segment incomplet");
            int offset=0;
            while(offset<prefix.length){
                int got=upstream.read(prefix,offset,prefix.length-offset);
                if(got<=0)throw new IOException("Segment tronqué");
                offset+=got;
            }
            if(!DirectNetwork.validProbe("/video.ts",prefix))throw new IOException("MPEG-TS attendu");
            pos=0;
        }
        return size;
    }
    @Override public int read(byte[] out,int offset,int length)throws IOException{
        if(pos>=prefix.length)return upstream.read(out,offset,length);
        int n=Math.min(length,prefix.length-pos);
        System.arraycopy(prefix,pos,out,offset,n);
        pos+=n;
        return n;
    }
    @Override public Uri getUri(){return upstream.getUri();}
    @Override public Map<String,List<String>> getResponseHeaders(){return upstream.getResponseHeaders();}
    @Override public void addTransferListener(TransferListener listener){network.addTransferListener(listener);}
    @Override public void close()throws IOException{try{upstream.close();}finally{upstream=network;}}
}
