package fr.ox.v2;

import android.net.Uri;
import androidx.media3.common.C;
import androidx.media3.datasource.BaseDataSource;
import androidx.media3.datasource.DataSpec;
import java.io.*;
import java.nio.charset.StandardCharsets;
import okhttp3.Response;

/** Les listes sont liées au programme préparé. Pour le MP4, n'accepter que
 * les plages demandées par Media3, avec la bonne position et sans redirection. */
final class ArteDataSource extends BaseDataSource {
    private final ArteDirectory.Plan plan;
    private final int width,height;
    private Response response;
    private InputStream in;
    private Uri uri;
    private long left;
    ArteDataSource(ArteDirectory.Plan plan,int width,int height){
        super(true);this.plan=plan;this.width=width;this.height=height;
    }
    @Override public long open(DataSpec spec)throws IOException{
        transferInitializing(spec);
        String url=spec.uri.toString();
        if(plan.url.equals(url)||plan.lists.contains(url)){
            byte[] data=plan.url.equals(url)?plan.selectedMaster(width,height):plan.playlist(url);
            ArteDirectory.check(spec.position>=0&&spec.position<=data.length);
            left=data.length-spec.position;
            if(spec.length!=C.LENGTH_UNSET)left=Math.min(left,spec.length);
            in=new ByteArrayInputStream(data,(int)spec.position,(int)left);
        }else{
            ArteDirectory.check(plan.media.contains(url)&&spec.position>=0&&spec.position<100000000000L
                &&spec.length>0&&spec.length<=33554432L);
            String range=spec.position+"-"+(spec.position+spec.length-1);
            Response r=ArteDirectory.HTTP.newCall(ArteDirectory.request(url).header("Range","bytes="+range)
                .header("Accept-Encoding","identity").build()).execute();
            if(r.code()!=206||r.body()==null||!r.header("Content-Range","").startsWith("bytes "+range+"/")){
                r.close();throw new IOException("Plage ARTE indisponible");
            }
            response=r;in=r.body().byteStream();left=spec.length;
        }
        uri=spec.uri;transferStarted(spec);return left;
    }
    @Override public int read(byte[] out,int offset,int size)throws IOException{
        if(size==0)return 0;
        if(left==0)return C.RESULT_END_OF_INPUT;
        int n=in.read(out,offset,(int)Math.min(size,left));
        if(n<0)throw new EOFException("Fragment ARTE incomplet");
        if(response!=null)plan.lastFragment=System.nanoTime();
        left-=n;bytesTransferred(n);return n;
    }
    @Override public Uri getUri(){return uri;}
    @Override public void close()throws IOException{
        try{
            if(response!=null)response.close();
            else if(in!=null)in.close();
        }finally{
            response=null;in=null;
            if(uri!=null){uri=null;transferEnded();}
        }
    }
}
