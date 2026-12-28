package fr.ox.v2;

import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static fr.ox.v2.LiveGuide.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class LiveTerritoriesTest {
    @Test public void redirectsByEditionAndKeepsFrenchVariants()throws Exception{
        Index ix=new Index();
        ix.add("world","ZZ","#EXTINF:-1 tvg-id=\"PersianaCinema.fr@SD\",Persiana Cinema","https://example.org/1.m3u8","");
        ix.add("nex","FR","#EXTINF:-1 tvg-language=\"Persian\",Persiana Cinema HD","https://example.org/2.m3u8","");
        ix.add("other","FR","#EXTINF:-1 tvg-language=\"fas\",Autre télé","https://example.org/3.m3u8","");
        ix.add("other","FR","#EXTINF:-1 tvg-language=\"fas,fra\",Bilingue","https://example.org/4.m3u8","");
        ix.add("other","FR","#EXTINF:-1 tvg-language=\"fas\",France 3","https://example.org/5.m3u8","");
        ix.add("other","FR","#EXTINF:-1,Eurosport 1","https://example.org/6.m3u8","");
        ix.add("other","FR","#EXTINF:-1 tvg-id=\"Eurosport1.fr@UK\",Eurosport 1","https://example.org/7.m3u8","");
        ix.add("other","FR","#EXTINF:-1,Eurosport 1 UK","https://example.org/8.m3u8","");
        assertEquals(6,ix.sorted().size());
        assertEquals(2,ix.byKey.get("IR/persianacinema").sources.size());
        assertFalse(ix.byKey.containsKey("FR/persianacinema"));
        assertTrue(ix.byKey.containsKey("IR/autretele"));
        assertTrue(ix.byKey.containsKey("FR/bilingue"));
        assertEquals(3,ix.byKey.get("FR/france3").number);
        assertEquals(2,ix.byKey.get("GB/eurosport1").sources.size());
        assertEquals(1,ix.byKey.get("FR/eurosport1").sources.size());
    }
    @Test public void legacyCacheMergesWithCorrectEditionAndFavourite()throws Exception{
        File root=RuntimeEnvironment.getApplication().getCacheDir();
        LiveStore.Feed f=new LiveStore.Feed("fixture\tFR\tFixture\thttps://example.org/list.m3u",root);
        try(DataOutputStream out=new DataOutputStream(new FileOutputStream(f.file))){
            out.writeUTF("cache");out.writeInt(-1);out.writeUTF("FR/persianatravel");out.writeUTF("FR");
            out.writeUTF("Persiana Travel");out.writeInt(0);out.writeUTF("Découverte et voyages");
            out.writeByte(0);out.writeInt(0);out.writeInt(1);out.writeUTF("https://example.org/a.m3u8");out.writeInt(0);
        }
        Index ix=new Index();LiveStore.read(f,ix);
        ix.add("world","IR","#EXTINF:-1,Persiana Travel","https://example.org/b.m3u8","");
        assertEquals(1,ix.sorted().size());
        Station s=ix.sorted().get(0);
        assertEquals("IR",s.code);assertEquals(2,s.sources.size());
        assertEquals(s.id,LiveBackups.id("FR/persianatravel"));
        assertEquals("IR/persianamusic",LiveBackups.id("FR/4music"));
        assertEquals("BE/ln24",LiveBackups.id("FR/ln24belgica"));
        assertEquals("GB/eurosport2",LiveBackups.id("FR/eurosport2uk"));
        assertEquals("DE/euronewsgerman",LiveBackups.id("FR/euronewsdeutsch"));
        assertEquals("FR/euronewsfr",LiveBackups.id("FR/euronewsfrench"));
    }
    @Test public void dynamicListingsUseNewCountries()throws Exception{
        LiveProviders.Snapshot snapshot=new LiveProviders.Snapshot();
        snapshot.parts[5]=VavooIndexTest.parse("["+VavooIndexTest.item("RTS UNE HD (1)",731)+","+
            VavooIndexTest.item("LA TROIS (1)",732)+"]",VavooIndex.PRIMARY);
        snapshot.assemble();Index ix=new Index();snapshot.apply(ix);
        assertEquals(1,snapshot.find("BE/latrois").size());
        assertEquals(1,snapshot.find("CH/rtsune").size());
        assertEquals(2,ix.sorted().size());
        for(Station s:ix.sorted()){
            assertNotEquals("FR",s.code);assertEquals(1,LiveProviders.selection(s,snapshot).size());
        }
    }
    @Test public void editionDoesNotInheritTheFrenchChannelNumber(){
        Index ix=new Index();
        ix.add("world","ZZ","#EXTINF:-1 tvg-id=\"M6.fr@Suisse\",M6","https://example.org/ch.m3u8","");
        ix.add("world","FR","#EXTINF:-1,M6","https://example.org/fr.m3u8","");
        assertEquals(2,ix.sorted().size());
        assertEquals(0,ix.byKey.get("CH/m6").number);
        assertEquals(6,ix.byKey.get("FR/m6").number);
        assertEquals("ZZ/traceurbansouthernafrica",LiveTerritories.playlist("FR","traceurban","southernafrica",""));
        assertEquals("DE/eurosport1",LiveBackups.id("FR/eurosport1germanyhd"));
        assertEquals("ME/tvcgmne",LiveBackups.id("FR/rtcgsatmontenegro"));
        assertEquals("ES/tveinternacionaleuropeasia",LiveBackups.id("FR/tveeuropa"));
        assertEquals("SM/sanmarinortv",LiveBackups.id("SM/sanmarinortv1"));
        assertEquals("CN/cgtnfrancais",LiveBackups.id("FR/cgtnfrancais"));
    }
    @Test public void channelsKeepTheirBackupsAndGroups(){
        Index ix=new Index();
        ix.add("world","FR","#EXTINF:-1,Vosges TV","https://example.org/a.m3u8","");
        ix.add("world","FR","#EXTINF:-1,Vosges Télévision","https://example.org/b.m3u8","");
        ix.add("world","FR","#EXTINF:-1,Africanews Français","https://example.org/c.m3u8","");
        ix.add("world","FR","#EXTINF:-1,Africanews French","https://example.org/d.m3u8","");
        assertEquals(2,ix.sorted().size());
        Station local=ix.byKey.get(LiveBackups.id("FR/vosgestv"));
        assertTrue(LiveGroups.accepts(local,LiveGroups.LOCAL));
        assertEquals(2,local.sources.size());
        Station news=ix.byKey.get("ZZ/africanewsfrench");
        assertTrue(LiveGroups.accepts(news,LiveGroups.NEWS));
        assertEquals(2,news.sources.size());
    }
    @Test public void numbersSortNaturallyWithinThemes(){
        Index ix=new Index();
        for(int i:new int[]{11,2,10,1,7,9}){
            ix.add("world","FR","#EXTINF:-1,Canal+ LIVE "+i,"https://example.org/"+i+".m3u8","");
        }
        ArrayList<String> ids=new ArrayList<>();
        for(Station s:ix.sorted())ids.add(s.search);
        assertEquals(Arrays.asList("canal+live1","canal+live2","canal+live7","canal+live9","canal+live10","canal+live11"),ids);
        assertTrue(natural("tv9","tv123456789123456789123456789")<0);
        assertEquals("F2",LiveLogos.initials(new Station("FR","France 2","FR/france2",2,"TNT")));
    }
}
