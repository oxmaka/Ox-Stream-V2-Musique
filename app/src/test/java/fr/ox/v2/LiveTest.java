package fr.ox.v2;

import java.util.*;
import java.io.*;
import java.net.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static fr.ox.v2.LiveGuide.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class LiveTest {
    static ByteArrayInputStream data(String text)throws Exception{return new ByteArrayInputStream(("#EXTM3U\n"+text).getBytes("UTF-8"));}
    static String row(String name,String id,int url){
        return "#EXTINF:-1 tvg-id=\""+id+"\" tvg-logo=\"https://cdn.example.org/test.png\" group-title=\"Movies\","+name+"\nhttps://cdn.example.org/"+url+".m3u8\n";
    }
    @Test public void extraChannelsAndBackups()throws Exception{
        Index ix=new Index();
        ix.parse("fr","FR",data(row("France 2","",1)+row("France 3 Centre","",2)));
        ix.parse("inspire","ZZ",data(row("France 2 🇫🇷","",3)+row("carac2 🇨🇭","",4)
                +row("RTP 2 ᴸᴼᵂ 🇵🇹 (vpn 🇺🇸)","",5)+row("Telegram: https://example.org","",6)));
        ix.parse("lgfr","FR",data(row("205 Sony One | HITS Action","",7)+row("317 12 Monkeys","",8)));
        ix.parse("velkara","FR",data(row("Hits Action","",9)+row("France 3 Centre-Val de Loire","",10)));
        ix.parse("parahd","ZZ",data(row("601. Europe 1 [1080p-dailymotion.com]","Europe1.fr",11)
                .replace("Movies","RADIO")+row("Audio","",12).replace("Movies","RADIO")));
        assertEquals(7,ix.sorted().size());
        assertEquals("fr",ix.byKey.get("FR/france2").sources.get(0).feed);
        assertEquals(2,ix.byKey.get("FR/france2").sources.size());
        assertEquals(2,ix.byKey.get("FR/france3centre").sources.size());
        assertEquals(2,ix.byKey.get("FR/sonyonehitsaction").sources.size());
        assertEquals("Radios filmées",ix.byKey.get("FR/europe1tv").category);
        assertEquals("RTP 2",ix.byKey.get("PT/rtp2").title);
        assertTrue(ix.byKey.containsKey("CH/carac2"));
        assertTrue(ix.byKey.containsKey("FR/12monkeys"));
    }
    @Test public void numberingAndBackup()throws Exception{
        LiveGuide.Index ix=new LiveGuide.Index();
        ix.parse("a","ZZ",data(row("Film +","Film.fr",8)+row("La chaîne L’Équipe","Equipe.fr",3)+row("France 3 Côte d’Azur","France3.fr@CotedAzur",4)
            +row("France 3","France3.fr@National",5)+row("TF1 (720p)","TF1.fr@SD",1)+row("1. TF1 [1080p-tf1.fr]","TF1.fr",2)+row("TF1 HD","TF1.fr",1)+row("Arte","Arte.de",9)));
        List<Station> rows=ix.sorted();
        assertEquals(6,rows.size());assertEquals(1,rows.get(0).number);
        assertEquals(2,rows.get(0).sources.size());assertTrue(rows.get(0).sources.get(0).url.endsWith("2.m3u8"));
        assertEquals(3,rows.get(1).number);assertEquals(21,rows.get(2).number);
        assertEquals("Cinéma",rows.get(3).category);
        assertEquals("DE",rows.get(5).code);assertEquals(0,rows.get(5).number);
        assertTrue(rows.get(0).logos.get(0).endsWith("tf1-fr.png"));
    }
    @Test public void editionsAndCountries()throws Exception{
        Index ix=new Index();
        ix.parse("a","ZZ",data(row("France 24","France24.fr@English",1)+row("France 24","France24.fr@French",2)+row("France 24 FR","France24.fr",3)+row("France 24","France24.be",4)));
        List<Station> rows=ix.sorted();
        assertEquals(3,rows.size());assertEquals("France 24",rows.get(0).title);assertEquals(2,rows.get(0).sources.size());
        assertEquals("France 24 English",rows.get(1).title);assertEquals("BE",rows.get(2).code);
    }
    @Test public void multipleNumbersAndGenres(){
        assertEquals(25,(int)numbers.get("rmclife"));assertEquals(19,(int)numbers.get("novo19"));
        assertEquals(30,(int)numbers.get("bfmlyon"));assertEquals(30,(int)numbers.get("bfmparis"));
        assertEquals("Musique",genreOf("Music","a"));assertEquals("Documentaires",genreOf("Documentary;Science","b"));
        assertEquals("France",countryName("FR"));assertEquals("ES",flag("🇪🇸 España"));
    }
    @Test public void ignoreHeadersAndCredentials()throws Exception{
        Index ix=new Index();
        ix.parse("a","FR",data("#EXTINF:-1,Radio\nhttp://radio.example.org/x.m3u8\n#EXTINF:-1,DRM\n#KODIPROP:inputstream.adaptive.license_type=x\nhttps://cdn.example.org/drm.m3u8\n"
            +"#EXTINF:-1,Site\nhttps://site.example.org/\n#EXTINF:-1,Autre\nfile:///x.m3u8\n"));
        assertEquals(0,ix.sorted().size());
        for(String url:new String[]{"https://localhost/a.m3u8","https://127.0.0.1/a.m3u8","https://u@cdn.example.org/a","https://site.org:88/abc","https://bad.local/a","https://site.org/a?password=u"})assertFalse(url,safe(url));
        for(String addr:new String[]{"10.0.0.1","127.0.0.1","192.168.0.1","169.254.169.254","::1","fc00::1","100.64.1.1"})assertFalse(addr,LiveHttp.external(InetAddress.getByName(addr)));
        assertTrue(LiveHttp.external(InetAddress.getByName("8.8.8.8")));
    }
    @Test public void noInfiniteRetry(){
        LivePlayer.Cycle c=new LivePlayer.Cycle();
        c.start(3,2);assertEquals(2,c.at);assertTrue(c.next());assertEquals(0,c.at);assertTrue(c.next());assertEquals(1,c.at);
        assertFalse(c.next());assertFalse(c.next());c.start(1,0);assertFalse(c.next());
    }
    @Test public void perFeedRollback()throws Exception{
        File root=RuntimeEnvironment.getApplication().getCacheDir();
        LiveStore.Feed f=new LiveStore.Feed("t1\tFR\tTest\thttps://example.org/a",root);
        LiveStore.Feed other=new LiveStore.Feed("t2\tFR\tTest\thttps://example.org/b",root);
        LiveStore.save(f,"etag",data(row("TF1","TF1.fr",1)));
        LiveStore.save(other,"etag2",data(row("TF1 HD","TF1.fr",2)+row("TF1","TF1.fr",1)));
        try{LiveStore.save(f,"bad",data("#EXTINF:4,s\nbroken\n"));fail();}catch(IOException ok){}
        assertEquals("etag",LiveStore.tag(f));
        List<Station> combined=LiveStore.combine(Arrays.asList(f,other));
        assertEquals(1,combined.size());assertEquals(2,combined.get(0).sources.size());
        LiveStore.save(f,"new",data(row("Arte","Arte.fr",3)));
        assertEquals("new",LiveStore.tag(f));assertEquals(2,LiveStore.combine(Arrays.asList(f,other)).size());
    }
}
