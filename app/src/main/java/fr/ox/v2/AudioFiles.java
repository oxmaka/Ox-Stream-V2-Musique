package fr.ox.v2;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.*;
import java.util.*;
import static fr.ox.v2.AudioCatalog.*;

final class AudioFiles {
    static final int PICK=320, FOLDER=321, READ=322;
    static String permission(){return android.os.Build.VERSION.SDK_INT>=33?"android.permission.READ_MEDIA_AUDIO":"android.permission.READ_EXTERNAL_STORAGE";}
    static void scan(Context c,Map<String,Entry> out){
        Uri base=MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        String[] fields={"_id","title","artist","album","duration"};
        try(Cursor r=c.getContentResolver().query(base,fields,"is_music != 0",null,"title ASC")){
            if(r!=null)while(out.size()<8000&&r.moveToNext()){
                String link=ContentUris.withAppendedId(base,r.getLong(0)).toString();
                String name=r.getString(1),artist=r.getString(2),album=r.getString(3);
                if(name==null||name.isEmpty())continue;
                String note=artist==null||artist.equals("<unknown>")?"Sur cet appareil":artist;
                if(album!=null&&!album.isEmpty()&&!album.equals("<unknown>"))note+="  ·  "+album;
                out.put(link,new Entry(LOCAL,link,name,note,""));
            }
        }
    }
    static void read(Context c,Map<String,Entry> out,Uri root,boolean tree){
        if(!"content".equals(root.getScheme()))return;
        if(!tree){
            try(Cursor r=c.getContentResolver().query(root,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
                String name=r==null||!r.moveToFirst()?"Fichier audio":r.getString(0);
                if(name!=null)out.put(root.toString(),new Entry(LOCAL,root.toString(),name,"Mes fichiers",""));
            }
            return;
        }
        ArrayDeque<String> todo=new ArrayDeque<>();Set<String> seen=new HashSet<>();
        todo.add(DocumentsContract.getTreeDocumentId(root));
        while(!todo.isEmpty()&&seen.size()<500&&out.size()<8000){
            String parent=todo.remove();if(!seen.add(parent))continue;
            Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(root,parent);
            try(Cursor r=c.getContentResolver().query(children,new String[]{"document_id","_display_name","mime_type"},null,null,null)){
                if(r==null)continue;
                while(out.size()<8000&&r.moveToNext()){
                    String id=r.getString(0),name=r.getString(1),mime=r.getString(2);
                    if(id==null||name==null||mime==null)continue;
                    if(DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)){if(todo.size()<500)todo.add(id);continue;}
                    if(!mime.startsWith("audio/")&&!name.matches("(?i).*\\.(mp3|wav|flac|m4a|aac|ogg|opus)$"))continue;
                    String path=DocumentsContract.buildDocumentUriUsingTree(root,id).toString();
                    out.put(path,new Entry(LOCAL,path,name,"Dossier  ·  "+parent.substring(parent.lastIndexOf('/')+1),""));
                }
            }
        }
    }
    static List<Entry> load(Context context,Set<String> roots,boolean device){
        Map<String,Entry> items=new LinkedHashMap<>();
        if(device)try{scan(context,items);}catch(RuntimeException ignored){}
        for(String path:roots)try{read(context,items,Uri.parse(path.substring(1)),path.startsWith("d"));}catch(RuntimeException ignored){}
        List<Entry> list=new ArrayList<>(items.values());
        list.sort(Comparator.comparing(e->e.name,String.CASE_INSENSITIVE_ORDER));return list;
    }
}
