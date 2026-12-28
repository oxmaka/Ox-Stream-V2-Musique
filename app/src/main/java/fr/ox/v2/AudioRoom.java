package fr.ox.v2;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.graphics.drawable.*;
import java.util.*;
import java.util.regex.*;
import java.io.*;
import androidx.media3.common.Format;
import static fr.ox.v2.AudioCatalog.*;

final class AudioRoom extends Dialog {
    static final int CAPTION=357;
    final AudioDesk host;
    final TextView label,byline,progress,clockLine,stats,words,control,mode,coverTitle;
    final SeekBar bar;
    final ImageView cover;
    final Runnable tick=this::draw;
    Entry shown;
    final TreeMap<Long,String> lines=new TreeMap<>();
    static final int WHITE=0xfff3f7ff,GRAY=0xffb5c8dc,GREEN=0xff56e7c2;
    static final Pattern TAG=Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\]");
    static TreeMap<Long,String> lyrics(String text){
        TreeMap<Long,String> result=new TreeMap<>();
        for(String row:text.split("\\r?\\n")){
            Matcher match=TAG.matcher(row);String words=match.replaceAll("").trim();match.reset();
            while(match.find()&&result.size()<5000){
                int ms=match.group(3)==null?0:Integer.parseInt((match.group(3)+"00").substring(0,3));
                result.put(60000L*Integer.parseInt(match.group(1))+1000L*Integer.parseInt(match.group(2))+ms,words);
            }
        }
        return result;
    }
    static String time(long millis){
        long n=Math.max(0,millis/1000);return String.format(Locale.ROOT,"%d:%02d",n/60,n%60);
    }
    TextView line(LinearLayout r,String message,int sp,int color,int dp){
        TextView t=host.text(message,sp,color,color!=GRAY);t.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(t,-1,host.dp(dp));return t;
    }
    void pad(View v,int x,int y){v.setPadding(host.dp(x),host.dp(y),host.dp(x),host.dp(y));}
    AudioRoom(AudioDesk h){
        super(h,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        host=h;LinearLayout root=h.col();
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff122f39,0xff0f1b30,0xff090e1b}));
        pad(root,h.wide?34:14,h.wide?18:8);
        LinearLayout head=h.row();root.addView(head,-1,h.dp(44));
        TextView brand=h.text("OX   /   AUDIO",17,GREEN,true);h.addWeighted(head,brand,2,-1);
        h.key(head,"File",.8f,()->{dismiss();host.queue();});
        h.key(head,"Son",.8f,()->host.sound());
        h.key(head,"Retour",.8f,this::dismiss);
        LinearLayout hero=h.row();root.addView(hero,new LinearLayout.LayoutParams(-1,0,1));
        FrameLayout artwork=new FrameLayout(h);
        artwork.setBackground(new GradientDrawable(GradientDrawable.Orientation.TR_BL,new int[]{0xff28626a,0xff176c66,0xff223954}));
        coverTitle=h.text("♫",48,WHITE,true);coverTitle.setGravity(Gravity.CENTER);
        cover=new ImageView(h);cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        artwork.addView(coverTitle,-1,-1);artwork.addView(cover,-1,-1);
        int size=h.dp(Math.min(220,Math.max(112,h.getResources().getConfiguration().screenHeightDp-310)));
        if(h.wide)hero.addView(artwork,size,size);
        LinearLayout info=h.col();if(h.wide)info.setPadding(h.dp(24),0,0,0);
        h.addWeighted(hero,info,1,-1);
        clockLine=line(info,"LECTURE",12,GREEN,25);
        label=line(info,"",h.wide?25:20,WHITE,43);
        byline=line(info,"",14,GRAY,30);
        stats=line(info,"",12,GRAY,26);
        words=line(info,"",16,GREEN,50);words.setSingleLine(false);words.setMaxLines(2);
        LinearLayout time=h.row();root.addView(time,-1,h.dp(40));
        bar=new SeekBar(h);bar.setMax(1000);bar.setKeyProgressIncrement(20);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int i,boolean user){
                AudioPlayback p=AudioPlayback.current;
                if(user&&p!=null&&p.player!=null&&p.player.getDuration()>0)p.seek(p.player.getDuration()*i/1000);
            }
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
        });
        h.addWeighted(time,bar,5,-1);progress=h.text("",12,WHITE,true);
        progress.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);h.addWeighted(time,progress,1.3f,-1);
        LinearLayout keys=h.row();root.addView(keys,-1,h.dp(54));
        h.key(keys,"Préc.",.8f,()->host.command(-1));
        control=h.key(keys,"Lecture",1.14f,()->host.command(0));
        h.key(keys,"Suivant",.96f,()->host.command(1));
        h.key(keys,"Favori",.91f,()->{if(host.active()!=null)host.star(host.active());});
        h.key(keys,"Arrêter",.91f,()->{AudioPlayback.stopAudio(host);dismiss();});
        LinearLayout more=h.row();root.addView(more,-1,h.dp(49));
        h.key(more,"Aléatoire",1.05f,()->{AudioPlayback p=AudioPlayback.current;if(p!=null)p.shuffle();});
        mode=h.key(more,"Répétition",1.25f,host::repeatMode);
        h.key(more,"Paroles",.98f,()->host.importWords());
        h.key(more,"Minuterie",1.05f,host::sleep);
        setContentView(root);control.requestFocusFromTouch();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        switch(e.getKeyCode()){
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:case KeyEvent.KEYCODE_MEDIA_PLAY:case KeyEvent.KEYCODE_MEDIA_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:case KeyEvent.KEYCODE_MEDIA_REWIND:
            case KeyEvent.KEYCODE_MEDIA_NEXT:case KeyEvent.KEYCODE_MEDIA_PREVIOUS:case KeyEvent.KEYCODE_MEDIA_STOP:
                if(host.active()!=null)host.dispatchKeyEvent(e);return true;
            case KeyEvent.KEYCODE_MENU:if(e.getAction()==0&&e.getRepeatCount()==0)host.sound();return true;
        }
        return super.dispatchKeyEvent(e);
    }
    void draw(){
        label.removeCallbacks(tick);
        AudioPlayback p=AudioPlayback.current;Entry x=host.active();
        if(x==null||p==null){dismiss();return;}
        if(shown!=x){
            shown=x;label.setText(x.name);byline.setText(x.note);
            cover.setImageDrawable(null);cover.setTag(x.key());coverTitle.setText("♫");coverTitle.setVisibility(View.VISIBLE);
            if(!x.art.isEmpty()){
                LiveGuide.Station st=new LiveGuide.Station("ZZ",x.name,"audio/"+x.art,0,"Musique");
                st.logo(x.art);LiveLogos.bind(cover,coverTitle,st);
            }
            lines.clear();String key=x.key();
            AudioDesk.io.execute(()->{
                TreeMap<Long,String> found=new TreeMap<>();
                try(FileInputStream in=host.openFileInput(captionFile(key))){found.putAll(lyrics(read(in)));}
                catch(Exception ignored){}
                host.runOnUiThread(()->{if(shown==x)lines.putAll(found);});
            });
        }
        long position=p.player==null?0:p.player.getCurrentPosition(),dur=p.player==null?0:p.player.getDuration();
        boolean live=!p.seekingAllowed();
        String timer=p.remaining()>0?"    ·    Arrêt dans "+p.remaining()+" min":"";
        clockLine.setText((live?"RADIO":"PISTE  "+(p.pos+1)+" / "+p.queue.size())+"    ·    "+p.status+timer);
        String data="";
        Format f=p.player==null?null:p.player.getAudioFormat();
        if(f!=null){
            data=(f.sampleMimeType==null?"":f.sampleMimeType.replace("audio/","").toUpperCase(Locale.ROOT));
            if(f.sampleRate>0)data+="   ·   "+f.sampleRate+" Hz";
            if(f.bitrate>0)data+="   ·   "+Math.round(f.bitrate/1000f)+" kbit/s";
            if(f.channelCount>0)data+="   ·   "+f.channelCount+" canaux";
        }
        stats.setText(data);
        bar.setEnabled(!live&&dur>0);bar.setProgress(dur>0?(int)(position*1000/dur):0);
        progress.setText(live?"DIRECT":time(position)+" / "+time(dur));
        control.setText(p.playing()?"Pause":"Lecture");
        mode.setText(new String[]{"Répétition","Boucle • file","Boucle • titre","Encore 1 fois"}[p.repeat]);
        Map.Entry<Long,String> line=lines.floorEntry(position);
        words.setText(line==null?"":line.getValue());
        label.postDelayed(tick,280);
    }
    @Override protected void onStart(){super.onStart();draw();}
    @Override protected void onStop(){label.removeCallbacks(tick);shown=null;super.onStop();}
    static String captionFile(String key){return "song-"+UUID.nameUUIDFromBytes(key.getBytes(java.nio.charset.StandardCharsets.UTF_8))+".lrc";}
    static String read(InputStream in)throws IOException{
        if(in==null)throw new IOException();
        ByteArrayOutputStream data=new ByteArrayOutputStream();byte[] part=new byte[4096];
        for(int i;(i=in.read(part))!=-1;){if(data.size()+i>256000)throw new IOException();data.write(part,0,i);}
        return data.toString("UTF-8");
    }
}
