package fr.ox.v2;
import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static fr.ox.v2.LiveGuide.*;
import static fr.ox.v2.LiveProviders.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class LiveProvidersTest {
    static InputStream data(String s)throws IOException{return new ByteArrayInputStream(s.getBytes("UTF-8"));}
    static final String SPORT="https://ranapkz.site/RANAPKX73/MAXCDN9/play.php?id=000000";
    @Test public void keysKeepProvidersAndEditionsSeparate(){
        assertEquals("beinsports2",identity("FR: beIN SPORT 2 | |"));
        assertEquals("beinsports2",identity("beIN Sports 2 France"));
        assertEquals("canal+",identity("CANAL+ HD [abc]"));
        assertNotEquals(identity("CANAL+"),identity("Canal+ en clair"));
        assertNotEquals(identity("Ciné+ OCS"),identity("OCS Max"));
        assertNotEquals(identity("beIN Sports 2"),identity("beIN Sports English 2"));
        assertNotEquals(identity("beIN Sports 2"),identity("beIN Sports Max 2"));
    }
    @Test public void onlyDirectAddressesNoPortalOrSession()throws Exception{
        Part v=registry(data("{\"channels\":{\"a\":{\"streams\":[{\"url\":\"https://demo.example.org/new.m3u8\"},{\"url\":\"https://portal.example.org/live/u/p/234.m3u8\"},{\"url\":\"https://demo.example.org/v.m3u8?key=x\"}],\"displayName\":\"RMC Wow\"}}}"),true);
        assertEquals(1,v.links.size());
        assertEquals("FR/rmcwow",v.links.values().iterator().next().id);
        assertFalse(isPublicHls("http://demo.example.org/demo.m3u8"));
        assertFalse(isPublicHls("https://demo.example.org/name/pass/123.m3u8"));
        assertFalse(isPublicHls("https://demo.example.org/a/eyJ123.m3u8"));
        assertFalse(isPublicHls("https://127.0.0.1/a.m3u8"));
    }
    @Test public void olaNeedsIndependentMatchingPublicLink()throws Exception{
        Snapshot snap=new Snapshot();
        snap.parts[1]=registry(data("{\"portails\":[],\"chaines\":{\"a\":{\"d\":\"BEIN SPORTS 2 | |\",\"s\":[[1,2]]},\"b\":{\"d\":\"OCS MAX\",\"s\":[[3,4]]}}}"),false);
        snap.assemble();
        assertTrue(snap.stations.isEmpty());
        snap.parts[2]=playlist(data("#EXTM3U\n#EXTINF:-1,beIN Sports 2 France\n"+SPORT+"\n#EXTINF:-1,OCS City\nhttps://demo.example.org/city.m3u8\n"),PUBLIC);
        snap.assemble();
        assertEquals(1,snap.stations.size());
        Index ix=new Index();snap.apply(ix);
        assertEquals(1,ix.sorted().size());
        assertEquals("FR/beinsports2",ix.sorted().get(0).id);
        assertEquals("Sport",ix.sorted().get(0).category);
        assertEquals(1,(int)LiveFolders.counts(ix.sorted()).get("beIN SPORTS"));
        assertFalse(sports("extra",SPORT));
        assertFalse(sports("olapublic",SPORT+"&key=1"));
    }
    @Test public void mediaScopeIsStrict(){
        LiveHttp.Relay r=new LiveHttp.Relay(SPORT,true);
        String url="http://185.227.34.246:80/hls/00000000000000000000000000000000/123-9.ts";
        assertTrue(r.allow(url,false));assertFalse(r.allow(url,true));
        assertFalse(new LiveHttp.Relay("https://demo.example.org/video.m3u8",true).allow(url,false));
        assertFalse(r.allow(url+"?a=b",false));assertFalse(r.allow(url.replace(":80/",":8080/"),false));
        assertFalse(r.allow(url.replace("185.227.34.246","127.0.0.1"),false));
    }
    @Test public void shortLiveEndpointCanRetryOnceOnTimeout(){
        Source s=Source.restore(SPORT,"olapublic",10);
        LivePlayer.Cycle c=new LivePlayer.Cycle();
        c.start(1,0);
        assertFalse(c.retryRelay(s,false,"HTTP 403"));
        assertFalse(c.retryRelay(s,false,"lien refusé"));
        assertTrue(c.retryRelay(s,false,"délai"));
        assertFalse(c.retryRelay(s,false,"délai"));
        c.start(2,0);
        assertFalse(c.retryRelay(s,false,"délai"));
    }
    @Test public void expiredMediaIsRejectedOnImportAndCache(){
        String old="https://ysahwcw3awufuoc.fu8oefd4v2dvlmaarur6crfp.com/live/"+String.join("",Collections.nCopies(90,"a"))+"/main.m3u8";
        assertTrue(stale("velkara",old));
        assertFalse(stale("velkara","https://example.org/hls/video.m3u8"));
        Index ix=new Index();ix.add("velkara","FR","#EXTINF:-1,Films",old,"");
        assertTrue(ix.sorted().isEmpty());
    }
    @Test public void rotationDoesNotChangeOriginalSelectionOrLoseBackup()throws Exception{
        Snapshot snap=new Snapshot();
        String pre="https://vuvuu-geil-m3u8.yaskar661.workers.dev/?url=https%3A%2F%2Fgeil.to%2Flive%2Fplay%2F";
        Index ix=new Index();ix.add("extra","FR","#EXTINF:-1,Canal+",pre+"12345678","");
        snap.parts[3]=playlist(data("#EXTM3U\n#EXTINF:-1,Canal+ HD\n"+pre+"22345678\n#EXTINF:-1,Canal+\n"+pre+"22345678\n"),FR);
        snap.assemble();Station c=ix.sorted().get(0);
        List<Source> selection=selection(c,snap);
        assertEquals(2,selection.size());assertEquals(1,c.sources.size());
        assertEquals(pre+"22345678",selection.get(0).url);
        assertEquals(pre+"12345678",selection.get(1).url);
        assertEquals(0,choose(selection,LiveFolders.VAVOO,selection.get(1).url));
    }
    @Test(expected=IOException.class) public void rejectsEmptyResponse()throws Exception{
        registry(data("{}"),true);
    }
}
