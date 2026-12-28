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
public class VavooIndexTest {
    static String item(String label,int n){
        return "{\"group\":\"France\",\"name\":\""+label+"\",\"logo\":\"/live2/logo/5151.png\",\"url\":\"https://vavoo.to/live2/play3/"+n+".m3u8\"}";
    }
    static Part parse(String text,String base)throws Exception{
        return VavooIndex.parse(new ByteArrayInputStream(text.getBytes("UTF-8")),base);
    }
    static String name(String raw){return LiveGuide.key(VavooIndex.title(raw));}

    @Test public void missingAudioOnlyRetriesWhenThereIsAnotherSource(){
        assertFalse(LivePlayer.silentBackup(14,0,1,true));
        assertTrue(LivePlayer.silentBackup(24,0,2,true));
        assertFalse(LivePlayer.silentBackup(24,1,2,true));
        assertFalse(LivePlayer.silentBackup(24,0,2,false));
    }
    @Test public void changingIndexesOnlyRestoreTemporarilyMissingChannels()throws Exception{
        android.content.SharedPreferences store=RuntimeEnvironment.getApplication().getSharedPreferences("testCache",0);
        store.edit().clear().commit();
        Snapshot current=new Snapshot();
        current.parts[5]=parse("["+item("CANAL+ LIVE 7 (6)",987)+"]",VavooIndex.PRIMARY);
        current.states[5]="OK";
        current.assemble();
        assertEquals(0,VavooIndex.retain(store,current,1000L));
        assertEquals(1,store.getAll().size());
        Snapshot missing=new Snapshot();
        assertEquals(1,VavooIndex.retain(store,missing,1001L));
        assertEquals(1,missing.find("FR/canal+live7").size());
        Snapshot updated=new Snapshot();
        updated.parts[6]=parse("["+item("CANAL+ LIVE 7 (1)",988)+"]",VavooIndex.SECONDARY);
        updated.states[6]="OK";updated.assemble();
        assertEquals(0,VavooIndex.retain(store,updated,2000L));
        assertEquals(1,updated.find("FR/canal+live7").size());
        store.edit().putString("https://example.org/1","bad").commit();
        assertEquals(0,VavooIndex.retain(store,new Snapshot(),86402000L));
        assertTrue(store.getAll().isEmpty());
    }
    @Test public void qualityBackupAndEventAreVariants(){
        assertEquals("beinsportsmax4",name("BEIN SPORTS MAX 4 HD (EVENT ONLY) (7)"));
        assertEquals("beinsports1",name("BEIN SPORTS 1 FHD [LIVE DURING EVENTS ONLY] (7)"));
        assertEquals("canal+",name("CANAL + HD (7)"));
        assertEquals("canal+cinema",name("CANAL+ CINEMAS HD (7)"));
        assertEquals("canal+sport360",name("CANAL+ 360 4K (1)"));
        assertEquals("canal+live12",name("CANAL+ LIVE 12 (1)"));
        assertEquals("canal+sport1",name("CANAL + SPORTS 1 HD (1)"));
        assertEquals("cine+frisson",name("CINE FRISSON HD (1)"));
        assertEquals("cine+family",name("CINE+ FAMIZ HD (1)"));
        assertEquals("cine+festival",name("CINE CLUB (1)"));
        assertEquals("ocsmax",name("OCS MAX HD (BACKUP) (7)"));
        assertEquals("",name("CANALPLAY VOD 1 HD (1)"));
        assertEquals("",name("CANAL J (6)"));
        assertEquals("",name("BE: beIN Sports 1 (2)"));
    }
    @Test public void onlyExactUncredentialledEndpointsAndPublicLogos()throws Exception{
        String good=item("CANAL+ (7)",134);
        String bad=item("CANAL+ (7)",135);
        Part p=parse("["+good+","+bad.replace("CANAL+ (7)","")+","+bad.replace("vavoo.to","vavoo.to.example.org")+","+
            bad.replace(".m3u8",".m3u8?secret=1")+","+bad.replace("https:","http:")+","+bad.replace("play3","../play3")+"]",VavooIndex.PRIMARY);
        assertEquals(1,p.links.size());assertEquals(1,p.names.size());
        assertTrue(p.links.containsKey("https://vavoo.net/live2/play3/134.m3u8"));
        assertEquals("https://vavoo.net/live2/logo/5151.png",p.logos.get("FR/canal+"));
        assertNull(VavooIndex.alternate("https://example.org/live2/play3/134.m3u8"));
        assertTrue(parse("["+good.replace("/live2/logo/5151.png","https://example.org/a.png")+"]",VavooIndex.SECONDARY).logos.isEmpty());
    }
    @Test public void deduplicatesMirrorsKeepsQualityAndRemembersWorkingVariant()throws Exception{
        Snapshot snap=new Snapshot();
        String hd=item("BEIN SPORTS 2 HD (BACKUP) (1)",6),full=item("BEIN SPORTS 2 FHD (7)",9);
        snap.parts[5]=parse("["+hd+","+full+","+hd+"]",VavooIndex.PRIMARY);
        snap.parts[6]=parse("["+hd+","+full+","+item("BEIN SPORTS 2 SD (6)",11)+"]",VavooIndex.SECONDARY);
        snap.assemble();
        Index index=new Index();
        index.add("olapublic","FR","#EXTINF:-1,beIN Sports 2",LiveProvidersTest.SPORT,"");
        snap.apply(index);
        List<Station> rows=index.sorted();
        assertEquals(1,rows.size());
        Station s=rows.get(0);
        List<Source> src=selection(s,snap);assertEquals(4,src.size());
        assertTrue(src.get(0).url.endsWith("/9.m3u8"));
        assertTrue(src.get(2).url.contains("voltop.net"));
        assertTrue(LiveFolders.accepts(s,LiveFolders.BEIN));assertTrue(LiveFolders.accepts(s,LiveFolders.VAVOO));
        assertEquals(1,LivePlayer.remembered(src,"/live2/play3/6.m3u8",500L,0));
        assertEquals(0,LivePlayer.remembered(src,"/live2/play3/6.m3u8",21600000L,0));
        assertEquals(0,LivePlayer.remembered(src,"/live2/play3/999.m3u8",1L,0));
        assertEquals(45000,LivePlayer.deadlineMs(src.get(0)));
        assertEquals(15000,LivePlayer.deadlineMs(Source.restore("https://example.org/tv.m3u8","world",1)));
        assertEquals(s,BowdGuide.match("https://bowdtv.com/player/bein-sports-2-example","beIN SPORTS 2 · Bowd",rows));
        assertNull(BowdGuide.match("https://bowdtv.com/player/bein-sports-2-example","beIN SPORTS 2 Réunion · Bowd",rows));
        assertNull(BowdGuide.match("https://example.org/player/bein-2","beIN SPORTS 2 · Bowd",rows));
    }
    @Test public void restrictCleartextToEntryRedirectAndItsOwnOrigin(){
        LiveHttp.Relay r=new LiveHttp.Relay("https://vavoo.net/live2/play3/134.m3u8");
        String base="http://31.43.191.140:8008/abc/123/hls/";
        assertFalse(r.allow(base+"chunk.ts",false));
        assertFalse(r.allow(base+"index.m3u8?token=xyz",true));
        assertFalse(r.allow(base.replace("31.43.191.140","127.0.0.1")+"index.m3u8",true));
        assertTrue(r.allow(base+"index.m3u8",true));
        assertTrue(r.allow(base+"chunk.ts",false));
        assertFalse(r.allow(base+"notvideo.htm",false));
        assertFalse(r.allow(base.replace(".140:",".154:")+"chunk.ts",false));
        assertFalse(new LiveHttp.Relay("https://example.org/direct.m3u8").allow(base+"index.m3u8",true));
    }
    @Test public void bowdOnlyOpensTheCatalogue(){
        assertTrue(WebPlayer.allowed(BowdGuide.GUIDE));
        assertTrue(WebPlayer.allowed(BowdGuide.GUIDE+"&country=__all"));
        assertTrue(WebPlayer.allowed("https://bowdtv.com/live?view=guide&q=CANAL%2B&country=France"));
        Station c=new Station("FR","Canal+ Live 11","FR/canal+live11",0,"Sport");
        assertEquals("CANAL+ LIVE 11",BowdGuide.filterFor(c));
        assertTrue(WebPlayer.allowed(BowdGuide.guide(BowdGuide.filterFor(c))));
        assertFalse(WebPlayer.allowed(BowdGuide.guide("CANAL+ LIVE 11")+"&other=1"));
        assertFalse(WebPlayer.allowed(BowdGuide.GUIDE+"&redirect=evil"));
        assertFalse(WebPlayer.allowed("https://bowdtv.com.example.org/live?view=guide"));
        assertFalse(WebPlayer.allowed("https://bowdtv.com/login"));
        Station family=new Station("FR","Ciné+ FAMILY","FR/cine+family",0,"Cinéma");
        assertTrue(family.matches("famiz"));assertTrue(family.matches("family"));
    }
    @Test(expected=IOException.class) public void emptyIndexCannotReplaceCurrentData()throws Exception{
        parse("[]",VavooIndex.PRIMARY);
    }
}
