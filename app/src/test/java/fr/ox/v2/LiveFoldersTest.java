package fr.ox.v2;

import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.junit.*;
import static org.junit.Assert.*;
import static fr.ox.v2.LiveGuide.*;

public class LiveFoldersTest {
    static ByteArrayInputStream list(String s){
        return new ByteArrayInputStream(("#EXTM3U\n"+s).getBytes(StandardCharsets.UTF_8));
    }
    static String stream(String name,String url){
        return "#EXTINF:-1 group-title=\"Séries TV\","+name+"\n"+url+"\n";
    }
    @Test public void samsungLiveIsLimitedToItsOwnFeed()throws Exception{
        Index ix=new Index();
        String u="https://jmp2.uk/stvp-FR13000020W";
        ix.parse("other","FR",list(stream("Film",u)));
        assertEquals(0,ix.sorted().size());
        ix.parse("samsfr","FR",list(stream("Film",u+"?url=http://localhost")+
           stream("Film",u.replace("uk","uk.example.org"))+stream("Film",u.replace("FR","DE"))+
           stream("Film",u.replace("https:","http:"))+stream("Film",u+"/xx")+
           stream("Film",u).replace("\nhttps:","\n#KODIPROP:inputstream.adaptive.license_type=widevine\nhttps:")));
        assertEquals(0,ix.sorted().size());
        ix.parse("samsfr","FR",list(stream("Alerte Cobra",u)));
        assertEquals(1,ix.sorted().size());
        assertEquals("Séries",ix.byKey.get("FR/alertecobra").category);
    }
    @Test public void keepOldOrderAndGroupDuplicates()throws Exception{
        Index ix=new Index();
        ix.parse("fr","FR",list(stream("BFMTV","https://example.org/a.m3u8")+stream("750g TV","https://example.org/b.m3u8")));
        ix.parse("samsfr","FR",list(stream("BFM TV","https://jmp2.uk/stvp-FR123456T")+stream("750g","https://jmp2.uk/stvp-FR123457T")));
        assertEquals(2,ix.sorted().size());
        Station s=ix.sorted().get(0);
        assertEquals(13,s.number);
        assertEquals(2,s.sources.size());
        assertEquals("fr",s.sources.get(0).feed);
        assertTrue(LiveFolders.accepts(s,"TNT"));
        assertTrue(LiveFolders.accepts(s,"Info en continu"));
    }
    @Test public void relayOnlyAfterExpectedRedirect(){
        String s="https://vuvuu-geil-m3u8.yaskar661.workers.dev/?url=https%3A%2F%2Fgeil.to%2Flive%2Fplay%2F123456789";
        assertTrue(LiveExtras.relay("extra",s));
        assertFalse(LiveExtras.relay("world",s));
        assertFalse(LiveExtras.relay("extra",s+"&url=https://example.org"));
        LiveHttp.Relay r=new LiveHttp.Relay(s);
        String u="http://109.205.187.150:8008/segment";
        assertFalse(LiveGuide.safe(u));
        assertFalse(r.allow(u,false));
        assertFalse(r.allow("http://127.0.0.1:8008/segment",true));
        assertFalse(r.allow("http://109.205.187.150:80/segment",true));
        assertFalse(r.allow("http://name@109.205.187.150:8008/segment",true));
        assertTrue(r.allow(u,true));
        assertTrue(r.allow(u+"/00001.ts",false));
        assertFalse(r.allow("http://185.244.37.56:8008/segment",false));
        assertFalse(r.allow(u+"?key=ignored",false));
        assertFalse(new LiveHttp.Relay("https://example.org").allow(u,true));
    }
    @Test public void providerKeepsExistingStationAndPrioritizesOnlyWhenSelected()throws Exception{
        Index ix=new Index();
        String low="https://example.org/two.m3u8",first="https://example.org/one.m3u8";
        ix.parse("fr","FR",list(stream("Un",first)+stream("Un",low)));
        ix.parse("vegeta","FR",list(stream("Un HD",low)+stream("Alias HD",low)));
        List<Station> rows=ix.sorted();
        assertEquals(1,rows.size());
        Station s=rows.get(0);
        assertEquals(2,s.sources.size());
        assertEquals(first,s.sources.get(0).url);
        assertEquals(1,LiveFolders.providerIndex(s,LiveFolders.VEGETA));
        assertEquals(-1,LiveFolders.providerIndex(s,LiveFolders.VAVOO));
        assertEquals(1,(int)LiveFolders.counts(rows).get(LiveFolders.VEGETA));
        assertTrue(LiveFolders.accepts(s,LiveFolders.VEGETA));
    }
    @Test public void shortLiveLinksAreScopedToCuratedFeed()throws Exception{
        Index ix=new Index();
        String endpoint="https://tvradiozap.eu/974";
        ix.parse("world","FR",list(stream("France TV Docs",endpoint)));
        ix.parse("vegeta","FR",list(stream("France TV Docs",endpoint+"?ref=test")+stream("Non",endpoint+"0")));
        assertTrue(ix.sorted().isEmpty());
        ix.parse("vegeta","FR",list(stream("France TV Docs",endpoint)));
        assertEquals(1,ix.sorted().size());
    }
    @Test public void onlyOneExtraTryForTransientLastRelayFailure(){
        Source s=Source.restore("https://vuvuu-geil-m3u8.yaskar661.workers.dev/?url=https%3A%2F%2Fgeil.to%2Flive%2Fplay%2F123456789","extra",0);
        LivePlayer.Cycle cycle=new LivePlayer.Cycle();
        cycle.start(2,0);
        assertFalse(cycle.retryRelay(s,false,"délai"));
        assertTrue(cycle.next());
        assertFalse(cycle.retryRelay(s,true,"délai"));
        assertFalse(cycle.retryRelay(s,false,"HTTP 403"));
        assertTrue(cycle.retryRelay(s,false,"délai"));
        assertFalse(cycle.retryRelay(s,false,"délai"));
        assertFalse(cycle.next());
        cycle.start(1,0);
        assertTrue(cycle.retryRelay(s,false,"réseau"));
    }
    @Test public void frenchFolderCountsMatchChannels()throws Exception{
        Index ix=new Index();
        int i=0;
        for(String t:new String[]{"Canal+ Foot","Canal+ Kids","Ciné+ OCS","BFMTV","beIN Sports 1","France 3 Centre","France 24","Alerte Cobra","Wasabi la chaîne anime","NFL Channel","Arte"}){
            ix.parse("f","FR",list(stream(t,"https://demo.example.org/"+(++i)+".m3u8")));
        }
        ix.parse("us","US",list(stream("NFL Channel","https://demo.example.org/100.m3u8")));
        List<Station> rows=ix.sorted();
        Map<String,Integer> groups=LiveFolders.counts(rows);
        for(Map.Entry<String,Integer> item:groups.entrySet()){
            int k=0;
            for(Station s:rows)if(LiveFolders.accepts(s,item.getKey()))k++;
            assertEquals(item.getKey(),k,(int)item.getValue());
        }
        assertEquals("TNT",groups.keySet().iterator().next());
        assertEquals(2,(int)groups.get("CANAL+"));
        assertEquals(1,(int)groups.get("Ciné+ OCS"));
        assertEquals(1,(int)groups.get("beIN SPORTS"));
        assertEquals(3,(int)groups.get("Sport"));
        assertEquals(1,(int)groups.get("Animation japonaise"));
        assertEquals(1,(int)groups.get("Régionales"));
        assertEquals(2,(int)groups.get("Info en continu"));
        assertFalse(LiveFolders.accepts(ix.byKey.get("FR/france3centre"),"Séries"));
    }
}
