package fr.ox.v2;

import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static fr.ox.v2.AudioCatalog.*;
import org.json.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class AudioCatalogTest {
    @Test public void providerPagesAreRestricted()throws Exception{
        assertTrue(DirectNetwork.allowed("movix",new java.net.URI("https://api.movix.fun/api/fstream/movie/157336"),false));
        assertTrue(DirectNetwork.allowed("movix",new java.net.URI("https://api.movix.fun/api/fstream/tv/1396/season/1"),false));
        assertTrue(DirectNetwork.allowed("movix",new java.net.URI("https://api.movix.fun/api/search?title=Un%20film"),false));
        assertFalse(DirectNetwork.allowed("movix",new java.net.URI("https://api.movix.fun/api/search?title=Un&url=abc"),false));
        assertTrue(DirectNetwork.allowed("voirAnime",new java.net.URI("https://voiranime.cx/anime/naruto/naruto-001-vostfr/"),false));
        assertFalse(DirectNetwork.allowed("voirAnime",new java.net.URI("https://voiranime.cx/anime/naruto/naruto-001-vostfr/"),true));
        assertTrue(DirectNetwork.allowed("frenchAnime",new java.net.URI("https://ww1.french-anime.com/sitemap.xml"),false));
        assertFalse(DirectNetwork.allowed("frenchAnime",new java.net.URI("https://example.com/sitemap.xml"),false));
    }
    @Test public void playbackNotificationStopsCleanly(){
        org.robolectric.android.controller.ServiceController<AudioPlayback> ctrl=Robolectric.buildService(AudioPlayback.class);
        try{
            AudioPlayback p=ctrl.create().get();
            Entry unavailable=new Entry(RADIO,"FR/sample","Test","Station indisponible","");
            AudioPlayback.pending=Collections.singletonList(unavailable);
            AudioPlayback.start=0;
            p.onStartCommand(new android.content.Intent().setAction("start"),0,1);
            assertEquals(unavailable,p.item());assertFalse(p.playing());
            assertEquals("Station indisponible",p.status);
            p.end();assertNull(p.item());
        }finally{ctrl.destroy();}
    }
    @Test public void groupAlternatesAndIgnoreUnsafeRadio()throws Exception{
        JSONArray all=new JSONArray();
        for(String[] data:new String[][]{{"Autre","FR","100","https://example.org/a"},{"France Inter","FR","64","https://example.org/c"},
            {"France Inter HQ","FR","192","https://example.org/b"},{"France Inter","BE","128","https://example.org/d"},
            {"Local","FR","120","http://127.0.0.1/x"},{"Manquant","FR","110","https://example.org/list.pls"}})
            all.put(new JSONObject().put("name",data[0]).put("countrycode",data[1]).put("bitrate",Integer.parseInt(data[2]))
                .put("url",data[3]).put("codec","MP3").put("lastcheckok",1));
        List<Entry> result=radio(new StringReader(all.toString()));
        assertEquals(3,result.size());
        Entry first=result.get(0);
        assertEquals("FR/franceinter",first.id);
        assertEquals(Arrays.asList("https://example.org/b","https://example.org/c"),first.links);
        assertEquals(first.links,decode(encode(result)).get(0).links);
    }
    @Test public void musicMetadataNeverActsAsAnAudioStream()throws Exception{
        String raw="<script id=\"ng-state\" type=\"application/json\">{\"search-X\":{\"artistes\":[{\"artiste\":\"X\",\"id_artiste\":\"7\"}],"+
            "\"albums\":[{\"titre\":\"Album\",\"id_playlist\":\"8\"}],\"morceaux\":[{\"titre\":\"Test\",\"key\":\"0123456789a\"},"+
            "{\"titre\":\"Test\",\"key\":\"0123456789a\"},{\"titre\":\"Lien\",\"key\":\"https://example.org\"}]}}</script>";
        List<Entry> entries=parseMusic(raw,"search","X");
        assertEquals(3,entries.size());
        for(Entry x:entries){assertFalse(x.nativeAudio());assertTrue(x.links.isEmpty());}
        assertEquals("titre/0123456789a",entries.get(1).key());
    }
    @Test public void musicAlbumAndArtistAreChecked()throws Exception{
        String album="{\"id_playlist\":\"5\",\"tab_video\":[{\"titre\":\"Test\",\"key\":\"abcdefghijk\"}]}";
        assertEquals(1,parseMusic(album,ALBUM,"5").size());
        try{parseMusic(album,ALBUM,"6");fail();}catch(IOException expected){}
        assertEquals("local/content://media/external/audio/media/76",new Entry(LOCAL,"content://media/external/audio/media/76","Audio","","").key());
    }
}
