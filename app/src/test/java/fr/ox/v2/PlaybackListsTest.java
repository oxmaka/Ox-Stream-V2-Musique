package fr.ox.v2;

import java.nio.charset.StandardCharsets;
import android.net.Uri;
import androidx.media3.datasource.*;
import java.util.Arrays;
import java.net.URI;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class PlaybackListsTest {
    private static final String H="strm7.uqload.vc",URL="https://"+H+"/test.m3u8?version=1";
    private static final byte[] SAMPLE="#EXTM3U\n#EXTINF:8,\n001.ts\n#EXT-X-ENDLIST".getBytes(StandardCharsets.UTF_8);
    @Before @After public void clear(){PlaybackLists.clear();}
    @Test public void onlyOnceForExactUrl(){
        PlaybackLists.remember(URL,SAMPLE,123);
        assertNull(PlaybackLists.take(URL+"0",124));
        assertArrayEquals(SAMPLE,PlaybackLists.take(URL,125));
        assertNull(PlaybackLists.take(URL,126));
    }
    @Test public void expiryAndBound(){
        PlaybackLists.remember(URL,SAMPLE,0);assertNull(PlaybackLists.take(URL,20_000_000_000L));
        for(int i=0;i<9;i++)PlaybackLists.remember(URL+i,SAMPLE,i);
        assertNull(PlaybackLists.take(URL+0,20));assertArrayEquals(SAMPLE,PlaybackLists.take(URL+8,20));
        PlaybackLists.clear();assertNull(PlaybackLists.take(URL+4,20));
    }
    @Test public void rejectDynamicOrUnsupported(){
        for(String body:new String[]{"#EXTM3U\n#EXTINF:9,\npart.ts","#EXTM3U\n#EXT-X-KEY:BAD\n#EXT-X-ENDLIST","<html>not a playlist</html>"}){
            PlaybackLists.remember(URL,body.getBytes(StandardCharsets.UTF_8),123);
            assertNull(PlaybackLists.take(URL,132));
        }
        byte[] tooBig=Arrays.copyOf(SAMPLE,262145);
        PlaybackLists.remember(URL,tooBig,123);assertNull(PlaybackLists.take(URL,132));
    }
    @Test public void consumeAndReturnToNetwork()throws Exception{
        byte[] net=new byte[]{8,4,0};
        MovieDataSource player=new MovieDataSource(new ByteArrayDataSource(net),URL);
        DataSpec spec=new DataSpec(Uri.parse(URL));
        PlaybackLists.remember(URL,SAMPLE,System.nanoTime());
        assertEquals(SAMPLE.length,player.open(spec));
        assertEquals(URL,player.getUri().toString());
        byte[] output=new byte[SAMPLE.length];
        assertEquals(output.length,player.read(output,0,output.length));assertArrayEquals(SAMPLE,output);player.close();
        assertEquals(net.length,player.open(spec));player.close();
        assertEquals(MovieDataSource.accepts(H,"https://another.invalid/test.m3u8"),false);
    }
    @Test public void fastResumeNeverSkipsOrMovesPastTwentySeconds(){
        String parts="#EXTM3U\n#EXTINF:20,\n0.ts\n#EXTINF:25.123456,\n1.ts\n#EXTINF:10,\n2.ts\n#EXT-X-ENDLIST";
        PlaybackLists.remember(URL,parts.getBytes(StandardCharsets.UTF_8),0);
        for(long[] pair:new long[][]{{0,0},{2999,2999},{13000,0},{20000,20000},{22000,22000},{36000,20000},{40000,20000},{40001,40001},{50000,45124},{56000,56000}})
            assertEquals(pair[1],PlaybackLists.start(URL,pair[0],1));
        assertEquals(36000,PlaybackLists.start(URL,36000,20_000_000_000L));
        assertArrayEquals(parts.getBytes(StandardCharsets.UTF_8),PlaybackLists.take(URL,10));
    }
    @Test public void noJumpForAmbiguousOrLivePlaylist(){
        String p="#EXTM3U\n#EXTINF:20,\n0.ts\n#EXT-X-ENDLIST";
        for(String bad:new String[]{"#EXT-X-DISCONTINUITY","#EXT-X-GAP","#EXT-X-START:TIME-OFFSET=0","extra.ts"})
            assertNull(PlaybackLists.boundaries(p.replace("0.ts",bad+"\n0.ts")));
        assertNull(PlaybackLists.boundaries(p.replace("20,","oops,")));
        assertNull(PlaybackLists.boundaries(p.replace("#EXT-X-ENDLIST","")));
    }
    @Test public void editionHostAndPath(){
        char[] chars=new char[64];Arrays.fill(chars,'b');
        String media="https://cdnst2.tokyvideo.com/videos/174/174595/mp4/"+new String(chars)+".mp4?secure=testonly_0123456789";
        assertTrue(DirectNetwork.playable(media));assertTrue(MovieDataSource.accepts("cdnst2.tokyvideo.com",media));
        for(String bad:new String[]{media.replace("174595","174599"),media.replace(".com",".com.invalid"),media.replace("https:","http:"),media+"#x",media+"&x=1",media.replace(".mp4",".m3u8")})assertFalse(DirectNetwork.playable(bad));
        assertFalse(DirectNetwork.allowed("toky",URI.create("https://www.tokyvideo.com/fr/video/other"),false));
    }
}
