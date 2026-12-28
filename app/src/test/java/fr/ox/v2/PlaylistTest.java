package fr.ox.v2;

import java.util.*;
import java.io.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static fr.ox.v2.AudioCatalog.*;
import android.content.*;
import android.net.Uri;
import android.view.KeyEvent;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class PlaylistTest {
    @Test public void metadataOnly()throws Exception{
        String id="PLabcdefghijklmn";
        MusicLists.Link l=MusicLists.Link.parse("https://music.youtube.com/watch?v=abcdefghijk\\&list="+id+"&si=anything");
        assertEquals(id,l.list);assertEquals("abcdefghijk",l.video);
        assertEquals(id,MusicLists.Link.parse("https://youtu.be/abcdefghijk?list="+id).list);
        assertTrue(MusicLists.Link.parse("https://www.youtube.com.evil.example/watch?list="+id).list.isEmpty());
        assertTrue(MusicLists.Link.parse("https://user@youtube.com/playlist?list="+id).list.isEmpty());
        String xml="<feed xmlns:yt=\"http://www.youtube.com/xml/schemas/2015\"><title>Album</title>"+
            "<entry><title>Titre</title><yt:videoId>abcdefghijk</yt:videoId><author><name>Test</name></author></entry></feed>";
        MusicLists part=MusicLists.fromFeed(xml,l);
        assertTrue(part.partial);assertEquals("Test",part.tracks.get(0).note);
        assertFalse(VideoSearch.ready(part.tracks.get(0)));
        assertTrue(VideoSearch.includes(part.tracks.get(0),MusicLists.MISSING));
        String html="<script>var ytInitialData = {\"metadata\":{\"playlistMetadataRenderer\":{\"title\":\"Exemple\"}},"+
            "\"contents\":{\"playlistVideoListRenderer\":{\"contents\":[{\"playlistVideoRenderer\":{\"videoId\":\"abcdefghijk\",\"title\":{\"runs\":[{\"text\":\"Un\"}]}}},{\"continuationItemRenderer\":{}}]}}};</script>";
        assertTrue(MusicLists.fromHtml(html,l).partial);
    }
    @Test public void mobileAndLyra()throws Exception{
        String value=MusicLists.initialData("'\\x7b\\x22a\\x22\\x3a\\x22\\u00e9\\x22\\x7d';");
        assertEquals("{\"a\":\"é\"}",value);
        MusicLists lyra=MusicLists.file("Track name,Artist name,Album,Playlist name\r\n\"Un, deux\",Moi,Disque,Favoris","File.csv");
        assertEquals("Favoris",lyra.title);assertEquals("Un, deux",lyra.tracks.get(0).name);
        assertEquals("Moi",lyra.tracks.get(0).note);
    }
    @Test public void csvExports()throws Exception{
        String[] exports={
            "\ufeffTitle,Artist,Album,URL\r\n\"Roller Fever\",Loyalty Freak Music,,https://music.youtube.com/watch?v=g8LOPattxxE",
            "Title,Artist,Album,YouTube Video ID\nRoller Fever,Loyalty Freak Music,A,g8LOPattxxE",
            "PlaylistBrowseId,PlaylistName,MediaId,Title,Artists,Duration,ThumbnailUrl\n,Test,g8LOPattxxE,Roller Fever,Loyalty Freak Music,66,",
            "playlist_remote_id,playlist_name,song_id,name,artists,artist_ids,album_id,album_name,album_year,album_position,duration,thumbnail,origin\n,Test,g8LOPattxxE,Roller Fever,Loyalty Freak Music,,,,,,,,"
        };
        for(String raw:exports){
            MusicLists list=MusicLists.file(raw,"Test.csv");assertEquals("Test",list.title);
            assertEquals(0,MusicVideo.match(list.tracks.get(0)));
        }
        MusicLists csv=MusicLists.file("\"Track Name\",\"Artist Name(s)\",\"Album\",\"Duration\"\n\"Roller Fever\",Loyalty Freak Music,X,0\n\"Titre, \"\"A\"\"\",Un,X,0","Monochrome.csv");
        csv.matchLibrary(MusicShelf.get(RuntimeEnvironment.getApplication()));
        assertTrue(csv.tracks.get(0).nativeAudio());
        assertEquals("Titre, \"A\"",csv.tracks.get(1).name);
        assertFalse(VideoSearch.ready(csv.tracks.get(1)));
    }
    @Test public void jsonAndLocalFiles()throws Exception{
        String nuclear="{\"version\":1,\"playlist\":{\"name\":\"Test\",\"items\":[{\"track\":{\"title\":\"Titre\",\"artists\":[{\"name\":\"Un\"}]}}]}}";
        String jspf="{\"playlist\":{\"title\":\"Test\",\"track\":[{\"creator\":\"Un\",\"title\":\"Titre\",\"location\":[\"https://example.invalid/audio.mp3\"]}]}}";
        String m3u="#EXTM3U\n#EXTINF:90,Un - Titre\n/private/path/file.flac";
        String csv="Track Name,Artist Name(s),Album Name,Duration (ms),ISRC,Track URI\nTitre,Un,Test,1000,,https://example.invalid/audio.mp3";
        Context c=RuntimeEnvironment.getApplication();
        Entry local=new Entry(LOCAL,"content://media/1","01 - Un - Titre.flac","Mes fichiers","");
        for(String raw:new String[]{nuclear,jspf,m3u,csv}){
            MusicLists list=MusicLists.file(raw,"Test.m3u8");assertEquals("Test",list.title);
            assertEquals("Un",list.tracks.get(0).note);assertFalse(VideoSearch.ready(list.tracks.get(0)));
            assertFalse(encode(list.tracks).contains("example.invalid"));
            list.save(c);
            MusicLists loaded=MusicLists.reopen(c,list.reference());
            loaded.matchLocal(Arrays.asList(local,local));assertFalse(loaded.tracks.get(0).nativeAudio());
            loaded.matchLocal(Collections.singletonList(local));assertTrue(loaded.tracks.get(0).nativeAudio());
        }
        MusicLists paths=MusicLists.file("D:\\song\\01 - Un - Titre.flac","Test.m3u");
        assertFalse(encode(paths.tracks).contains("song"));
        paths.matchLocal(Collections.singletonList(local));assertTrue(paths.tracks.get(0).nativeAudio());
    }
    @Test public void exportSafeCsv()throws Exception{
        MusicLists one=MusicLists.file("Title,Artist,Album,YouTube Video ID\n\"Test, A\",Artiste,Album,-2345678901\n=SUM(1),+Code,Album,","Playlist.csv");
        String csv=one.csv();
        assertTrue(csv.contains("'=SUM(1)"));assertTrue(csv.contains("'+Code"));
        MusicLists copy=MusicLists.file(csv,"Copie.csv");
        assertEquals(2,copy.tracks.size());assertEquals("-2345678901",copy.tracks.get(0).id);
        assertEquals("Test, A",copy.tracks.get(0).name);
        assertFalse(csv.contains("http"));assertFalse(csv.contains("content://"));
    }
    @Test public void malformedFile()throws Exception{
        for(String bad:new String[]{"#EXTM3U\n#EXT-X-TARGETDURATION:12\n#EXTINF:8,Part\nfile.mp3","{bad","Title,secret\nx,y","a\0b"}){
            try{MusicLists.file(bad,"x.csv");fail("Fichier accepté");}catch(IOException expected){}
        }
    }
    @Test public void tvRoutesAndRemote(){
        assertTrue(TvNavigation.allows(Uri.parse(TvNavigation.HOME),"GET",true));
        assertTrue(TvNavigation.allows(Uri.parse("https://www.youtube.com/youtubei/v1/search"),"POST",false));
        for(String url:new String[]{"intent://youtube","file:///local","https://www.youtube.com/watch","https://www.youtube.com/youtubei/v1/player",
                "https://r1.googlevideo.com/videoplayback","https://ads.doubleclick.net/x","https://i.ytimg.com/vi/music.webm","https://evil.example/tv"}){
            assertFalse(TvNavigation.allows(Uri.parse(url),"GET",false));assertFalse(TvNavigation.page(Uri.parse(url)));
        }
        assertEquals(0,TvNavigation.clip(Uri.parse(TvNavigation.HOME+"#/watch?v=g8LOPattxxE")));
        try(org.robolectric.android.controller.ActivityController<TvPortal> ctrl=Robolectric.buildActivity(TvPortal.class)){
            TvPortal tv=ctrl.setup().get();
            assertNotNull(tv.web);assertFalse(tv.web.getSettings().getAllowFileAccess());
            tv.ready=true;
            tv.dispatchKeyEvent(new KeyEvent(0,KeyEvent.KEYCODE_MENU));assertTrue(tv.dialog.isShowing());tv.dialog.dismiss();
            tv.openSelection(Uri.parse(TvNavigation.HOME+"#/watch?v=abcdefghijk"),false);
            assertNull(Shadows.shadowOf(tv).getNextStartedActivity());
            tv.onBackPressed();assertFalse(tv.isFinishing());tv.onBackPressed();assertTrue(tv.isFinishing());
        }
    }
    @Test public void clipOrder(){
        Context c=RuntimeEnvironment.getApplication();
        Hub.session=new Hub.Session(c.getSharedPreferences("ox_v2_window",0));
        Intent i=new Intent(c,MusicVideo.class).putExtra("clip",MusicVideo.VIDEOS[3][0]).putExtra("order",new int[]{3,1});
        try(org.robolectric.android.controller.ActivityController<MusicVideo> ctrl=Robolectric.buildActivity(MusicVideo.class,i)){
            MusicVideo clip=ctrl.setup().get();assertEquals(3,clip.position);
            clip.move(1);assertEquals(1,clip.position);
            clip.move(-1);assertEquals(3,clip.position);
        }
    }
    @Test public void timer(){
        AudioPlayback playback=new AudioPlayback();
        playback.sleep(30);assertEquals(30,playback.remaining());playback.clear();assertEquals(30,playback.remaining());
        playback.sleep(0);assertEquals(0,playback.remaining());
    }
}
