package fr.ox.v2;

import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static fr.ox.v2.AudioCatalog.*;
import android.content.*;
import android.view.KeyEvent;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class MusicVideoTest {
    @Test public void restoreCatalogueAndResolveEligibleClips()throws Exception{
        List<Entry> songs=parseMusic("{\"id_playlist\":\"1\",\"tab_video\":[{\"titre\":\"Balance\",\"artiste\":\"Komiku\",\"key\":\"aaaaaaaaaaa\",\"duree\":\"132\"},{\"titre\":\"Balance\",\"artiste\":\"Another artist\",\"key\":\"bbbbbbbbbbb\"}]}",ALBUM,"1");
        assertEquals(2,songs.size());
        assertEquals("Komiku  ·  2:12",songs.get(0).note);
        assertEquals("Balance",MusicVideo.VIDEOS[MusicVideo.match(songs.get(0))][1]);
        assertEquals(-1,MusicVideo.match(songs.get(1)));
        assertEquals(3,MusicVideo.match(new Entry(SONG,"fzbrubmOmZ8","Balance","Komiku  ·  YouTube","")));
        assertEquals(-1,MusicVideo.match(new Entry(SONG,"123456789ab","Tour du Monde","Soprano  ·  YouTube","")));
        assertEquals(-1,MusicVideo.match(new Entry(ARTIST,"fzbrubmOmZ8","Komiku","","")));
        MusicShelf s=MusicShelf.get(RuntimeEnvironment.getApplication());
        assertEquals(7,s.tracks.stream().filter(e->MusicVideo.match(e)>=0).count());
        List<Entry> rows=AudioDesk.results(songs,s.view("search","Komiku"),"Komiku");
        assertEquals(ARTIST,rows.get(0).type);
        assertEquals(2,rows.stream().filter(x->x.type.equals(MusicVideo.VIDEO)).count());
        assertTrue(rows.containsAll(songs));
    }
    @Test public void visibleOfficialClips(){
        assertEquals(9,MusicVideo.clips("").size());
        assertEquals(2,MusicVideo.clips("Komiku").size());
        assertTrue(MusicVideo.clips("Soprano").isEmpty());
        Set<String> seen=new HashSet<>();
        for(Entry x:MusicVideo.clips("")){
            assertTrue(seen.add(x.id));assertFalse(x.nativeAudio());
            String html=MusicVideo.html(MusicVideo.index(x.id),"fr.oxstream.v2.cinema");
            assertTrue(html.contains("https://www.youtube.com/iframe_api"));
            assertTrue(html.contains("controls:1"));assertTrue(html.contains("https://fr.oxstream.v2.cinema"));
            assertTrue(html.contains(x.id));assertFalse(html.contains("display:none"));
        }
        assertEquals(-1,MusicVideo.index(null));assertEquals(-1,MusicVideo.index("<html>"));
    }
    @Test public void internalNavigationAndRemote(){
        Context app=RuntimeEnvironment.getApplication();
        Hub.session=new Hub.Session(app.getSharedPreferences("ox_v2_window",0));
        Intent intent=new Intent(app,MusicVideo.class).putExtra("clip",MusicVideo.VIDEOS[0][0]);
        try(org.robolectric.android.controller.ActivityController<MusicVideo> ctrl=Robolectric.buildActivity(MusicVideo.class,intent)){
            MusicVideo d=ctrl.create().start().resume().visible().get();
            assertNotNull(d.web);assertTrue(d.visible);assertNotNull(d.web.getParent());
            assertTrue(Shadows.shadowOf(d.web).getLastLoadDataWithBaseURL().data.contains(MusicVideo.VIDEOS[0][0]));
            d.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_NEXT));assertEquals(1,d.position);
            assertTrue(Shadows.shadowOf(d.web).getLastLoadDataWithBaseURL().data.contains(MusicVideo.VIDEOS[1][0]));
            d.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_PREVIOUS));assertEquals(0,d.position);
            d.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_PAUSE));
            assertTrue(Shadows.shadowOf(d.web).getLastEvaluatedJavascript().contains("pause"));
            ctrl.pause();assertFalse(d.visible);
        }
    }
}
