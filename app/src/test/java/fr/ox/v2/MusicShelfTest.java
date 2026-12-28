package fr.ox.v2;

import android.content.*;
import java.util.*;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static fr.ox.v2.AudioCatalog.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class MusicShelfTest {
    private final Context app=RuntimeEnvironment.getApplication();
    private MusicShelf library()throws Exception{return MusicShelf.get(app);}

    @After public void clear(){AudioPlayback.pending=null;AudioPlayback.start=0;}

    @Test public void searchArtistAlbumTracks()throws Exception{
        MusicShelf s=library();
        Entry artist=s.view("search","mONplaïsir").get(0);
        assertEquals(ARTIST,artist.type);
        Entry album=s.view(ARTIST,artist.id).get(0);
        assertEquals("On ne court plus",album.name);
        List<Entry> songs=s.view(ALBUM,album.id);
        assertEquals(16,songs.size());
        assertEquals("Ne pas courir",songs.get(0).name);
        assertTrue(s.view("search","ne pas courir").contains(songs.get(0)));
        assertTrue(s.view("search","Loyalty Freak Music").get(0).type.equals(ARTIST));
        assertEquals("Frédéric Chopin",s.view("search","frederic chopin").get(0).name);
        assertTrue(s.view("search","Soprano").isEmpty());
        assertTrue(s.view("search","...").isEmpty());
        assertFalse(s.view("search","Roller Fever").isEmpty());
    }
    @Test public void entireIndexAndFavoritesArePlayable()throws Exception{
        MusicShelf s=library();
        assertTrue(s.albums.size()>=60);assertTrue(s.tracks.size()>900);
        for(Entry x:s.artists)assertFalse(s.view(ARTIST,x.id).isEmpty());
        for(Entry x:s.albums)assertFalse(s.view(ALBUM,x.id).isEmpty());
        int backups=0;
        for(Entry song:s.tracks){
            assertTrue(song.name,song.nativeAudio());assertSame(song,s.index.get(song.key()));
            assertTrue(song.links.get(song.links.size()-1).endsWith(".mp3"));
            if(song.links.size()>1){assertTrue(song.links.get(0).endsWith(".flac"));backups++;}
            for(String u:song.links)assertTrue(MusicShelf.stream(song,u));
        }
        assertTrue(backups>450);
        List<Entry> saved=decode(encode(s.tracks.subList(0,40)));
        assertEquals(40,saved.size());
        for(Entry song:saved){assertTrue(song.nativeAudio());assertEquals(s.index.get(song.key()).links,song.links);}
    }
    @Test public void rejectUnexpectedLinksAndOldBookmarks(){
        Entry e=new Entry(SONG,"cc0/project/one","Test","","");
        for(String url:new String[]{"https://example.com/song.mp3","https://archive.org/download/other/title.mp3",
                "https://archive.org/download/project/%2e%2e/off.mp3","https://archive.org/download/project/file.m3u8",
                "https://archive.org/download/project/file.mp3?url=other.mp3","http://archive.org/download/project/a.mp3"})
            assertFalse(url,MusicShelf.stream(e,url));
        assertFalse(new Entry(SONG,"123456789ab","Ancien","","").nativeAudio());
    }
    @Test public void queueRespectsOrderAndIgnoresNavigation()throws Exception{
        MusicShelf s=library();
        List<Entry> songs=s.view(ALBUM,s.albums.get(1).id);
        List<Entry> list=new ArrayList<>(songs);list.add(0,s.albums.get(1));list.add(s.artists.get(0));
        AudioPlayback.play(app,list,songs.get(2),false);
        assertEquals(songs,AudioPlayback.pending);assertEquals(2,AudioPlayback.start);
        AudioPlayback.play(app,list,songs.get(2),true);
        assertSame(songs.get(2),AudioPlayback.pending.get(0));assertEquals(0,AudioPlayback.start);
        assertEquals(new HashSet<>(songs),new HashSet<>(AudioPlayback.pending));
        AudioPlayback service=new AudioPlayback();service.queue=songs;
        assertTrue(service.hasBackup());assertTrue(service.info(songs.get(0)).contains("FLAC"));
        service.attempt=1;
        assertFalse(service.hasBackup());assertTrue(service.info(songs.get(0)).contains("MP3"));
        assertTrue(service.seekingAllowed());
    }
}
