package fr.ox.v2;

import java.util.*;
import java.nio.*;
import java.io.*;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static fr.ox.v2.AudioCatalog.*;
import android.content.*;
import androidx.media3.common.C;
import androidx.media3.common.audio.AudioProcessor;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class SoundTest {
    static Entry local(int n){return new Entry(LOCAL,"content://media/"+n,"Fichier "+n,"Dossier  ·  privé","");}
    @Test public void metadataOnly()throws Exception{
        JSONObject page=new JSONObject("{\"data\":[{\"id\":5288900,\"name\":\"Niska\"}]}");
        Entry artist=Discography.cards(0,page,null).get(0);
        assertTrue(Discography.albumUrl(artist).contains("/artist/5288900/"));
        Entry album=Discography.cards(0,new JSONObject("{\"data\":[{\"id\":269864462,\"title\":\"Le monde est méchant\"}]}"),artist).get(0);
        assertTrue(Discography.tracksUrl(album).contains("/album/269864462/"));
        MusicLists titles=Discography.parseTracks(album,new JSONObject("{\"data\":[{\"title\":\"Blue Magic\",\"preview\":\"https://invalid.example/example.mp3\"}]}"));
        assertEquals(1,titles.tracks.size());
        assertEquals("Niska",titles.tracks.get(0).note);assertFalse(VideoSearch.ready(titles.tracks.get(0)));
        assertFalse(encode(titles.tracks).contains("example.mp3"));
        for(String bad:new String[]{"disc/1/../../","disc/0/1?query","disc/2/1234","https://example.net"}){
            try{Discography.tracksUrl(new Entry(ALBUM,bad,"","",""));fail();}catch(IOException ok){}
        }
    }
    @Test public void queues(){
        AudioPlayback p=new AudioPlayback();
        p.queue=new ArrayList<>(Arrays.asList(local(1),local(2),local(3)));p.pos=1;
        Entry active=p.item();p.move(0,2);assertSame(active,p.item());p.move(p.pos,1);assertSame(active,p.item());
        Entry first=local(4);p.add(first,true);assertSame(first,p.queue.get(2));
        p.remove(0);assertSame(active,p.item());p.add(local(5),false);
        assertEquals("Fichier 5",p.queue.get(p.queue.size()-1).name);
        p.shuffle();assertSame(active,p.item());assertEquals(0,p.pos);
        assertEquals(4,new HashSet<>(p.queue).size());
        assertEquals(1,AudioPlayback.next(0,3,0));assertEquals(-1,AudioPlayback.next(2,3,0));
        assertEquals(0,AudioPlayback.next(2,3,1));assertEquals(1,AudioPlayback.next(1,3,2));assertEquals(2,AudioPlayback.next(2,3,3));
    }
    @Test public void playerInitialization(){
        org.robolectric.android.controller.ServiceController<AudioPlayback> ctrl=Robolectric.buildService(AudioPlayback.class);
        try{
            AudioPlayback p=ctrl.create().get();
            AudioPlayback.pending=Arrays.asList(local(1),local(2));AudioPlayback.start=0;
            p.onStartCommand(new Intent().setAction("start"),0,2);
            assertNotNull(p.player);assertNotNull(p.tone);assertEquals(0,p.pos);
            p.pauseAudio();assertFalse(p.playing());
            p.settings.edit().putInt("speed",125).putBoolean("silence",true).apply();
            p.tune();assertEquals(1.25f,p.player.getPlaybackParameters().speed,.01f);
            assertTrue(p.player.getSkipSilenceEnabled());
            p.repeat(3);p.completion();assertEquals(0,p.pos);assertEquals(0,p.repeat);
            p.completion();assertEquals(1,p.pos);
            p.end();assertNull(p.player);
        }finally{ctrl.destroy();}
    }
    @Test public void signal()throws Exception{
        AudioTone eq=new AudioTone();
        eq.configure(new AudioProcessor.AudioFormat(44100,2,C.ENCODING_PCM_16BIT));eq.flush();
        ByteBuffer data=ByteBuffer.allocateDirect(4096).order(ByteOrder.nativeOrder());
        data.putShort((short)10000);data.position(0);
        eq.queueInput(data);
        ByteBuffer result=eq.getOutput().order(ByteOrder.nativeOrder());
        assertEquals(4096,result.remaining());assertEquals(10000,result.getShort());
        eq.desired=AudioTone.PRESETS[1];
        data.rewind();eq.queueInput(data);
        result=eq.getOutput().order(ByteOrder.nativeOrder());
        assertNotEquals(10000,result.getShort());assertEquals(0,result.getShort());
        boolean tail=false;
        while(result.hasRemaining()){tail|=result.getShort()!=0;assertEquals(0,result.getShort());}
        assertTrue(tail);eq.reset();
    }
    @Test public void localLrcAndExport(){
        TreeMap<Long,String> m=AudioRoom.lyrics("[00:02.30]A\n[00:04.081][01:00]B\n[ar:Test]\n");
        assertEquals(3,m.size());assertEquals("A",m.get(2300L));assertEquals("B",m.get(4081L));assertEquals("B",m.get(60000L));
        assertEquals("1:01",AudioRoom.time(61111));
        MusicLists list=new MusicLists();list.tracks.add(local(4));assertFalse(list.csv().contains("privé"));assertFalse(list.csv().contains("content://"));
    }
    @Test public void savedMix()throws Exception{
        Context c=RuntimeEnvironment.getApplication();
        MusicLists list=new MusicLists();list.id=UUID.randomUUID().toString();list.title="Mes titres";
        list.tracks.add(local(1));list.tracks.add(local(2));list.save(c);
        MusicLists reopened=MusicLists.reopen(c,list.reference());assertEquals(2,reopened.tracks.size());
        assertEquals(local(1).id,reopened.tracks.get(0).id);assertTrue(reopened.tracks.get(1).nativeAudio());
    }
}
