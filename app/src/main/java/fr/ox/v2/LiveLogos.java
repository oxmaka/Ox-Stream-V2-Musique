package fr.ox.v2;

import android.graphics.*;
import android.util.LruCache;
import android.widget.*;
import java.io.*;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.*;
import okhttp3.Response;

/** Uniquement les vignettes visibles. Pas de WebView, de SVG actif ou de fichier image sans limite. */
final class LiveLogos {
    static final ThreadPoolExecutor workers=new ThreadPoolExecutor(3,3,15,TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(40),new ThreadPoolExecutor.DiscardOldestPolicy());
    static final LruCache<String,Bitmap> images=new LruCache<String,Bitmap>(4*1024*1024){
        @Override protected int sizeOf(String key,Bitmap bmp){return bmp.getByteCount();}
    };
    static final LruCache<String,Long> failures=new LruCache<>(300);
    static Bitmap decode(byte[] bytes){
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
        if(opts.outWidth<8||opts.outHeight<8||opts.outWidth>6000||opts.outHeight>6000)return null;
        opts.inSampleSize=1;
        while(opts.outWidth/opts.inSampleSize>220||opts.outHeight/opts.inSampleSize>160)opts.inSampleSize*=2;
        opts.inJustDecodeBounds=false;
        return BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
    }
    static synchronized void prune(File folder){
        File[] files=folder.listFiles();
        if(files==null||files.length<180)return;
        Arrays.sort(files,Comparator.comparingLong(File::lastModified));
        for(int i=0;i<files.length-150;i++)files[i].delete();
    }
    static Bitmap fetch(File root,List<String> links){
        root.mkdirs();
        for(String url:links){
            try{
                String hash=Playback.bookmarkKey(url).replace('/','_');
                File cache=new File(root,hash);
                if(cache.isFile()&&cache.length()<400000&&System.currentTimeMillis()-cache.lastModified()<604800000L){
                    try(DataInputStream d=new DataInputStream(new FileInputStream(cache))){
                        byte[] bytes=new byte[(int)cache.length()];d.readFully(bytes);
                        Bitmap hit=decode(bytes);if(hit!=null)return hit;
                    }
                }
                try(Response r=LiveHttp.request(url,null,null)){
                    byte[] bytes=LiveHttp.bytes(r,786432);
                    Bitmap bmp=decode(bytes);
                    if(bmp!=null){
                        try{
                            prune(root);
                            try(OutputStream out=new FileOutputStream(cache)){bmp.compress(Bitmap.CompressFormat.PNG,100,out);}
                        }catch(IOException ignored){}
                        return bmp;
                    }
                }
            }catch(Exception ignored){}
        }
        return null;
    }
    static String initials(LiveGuide.Station c){
        if(c.number>=2&&c.number<=5)return "F"+c.number;
        String text=c.title.toUpperCase(Locale.ROOT);
        String[] parts=text.split("\\s+");
        if(parts.length>1){
            StringBuilder result=new StringBuilder();
            for(String part:parts){
                if(part.isEmpty())continue;
                int first=part.codePointAt(0);
                if(Character.isDigit(first)&&part.length()<=3)result.append(part);
                else if(Character.isLetterOrDigit(first))result.appendCodePoint(first);
                if(result.length()>=3)break;
            }
            if(result.length()>=2&&result.length()<=5)return result.toString();
        }
        return text.substring(0,text.offsetByCodePoints(0,Math.min(4,text.codePointCount(0,text.length()))));
    }
    static void bind(ImageView image,TextView fallback,LiveGuide.Station c){
        image.setTag(c.id);image.setImageDrawable(null);
        fallback.setText(initials(c));
        Bitmap hit=images.get(c.id);
        if(hit!=null){image.setImageBitmap(hit);fallback.setText("");return;}
        Long failed=failures.get(c.id);
        if(c.logos.isEmpty()||failed!=null&&System.currentTimeMillis()-failed<90000)return;
        File root=new File(image.getContext().getCacheDir(),"tv-badges");
        WeakReference<ImageView> ref=new WeakReference<>(image);
        WeakReference<TextView> text=new WeakReference<>(fallback);
        workers.execute(()->{
            Bitmap result=images.get(c.id);
            if(result==null)result=fetch(root,c.logos);
            if(result==null){failures.put(c.id,System.currentTimeMillis());return;}
            images.put(c.id,result);
            Bitmap ready=result;
            LiveStore.ui.post(()->{
                ImageView v=ref.get();TextView t=text.get();
                if(v!=null&&t!=null&&c.id.equals(v.getTag())){v.setImageBitmap(ready);t.setText("");}
            });
        });
    }
}
