package fr.ox.v2;

import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static fr.ox.v2.LiveGuide.*;
import static fr.ox.v2.LiveProviders.*;
import static fr.ox.v2.LiveProvidersTest.data;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class WorldGuideTest {
    static String row(String country,String title,int id){
        return VavooIndexTest.item(title,id).replace("France",country);
    }
    static Part rows(String... items)throws Exception{
        return VavooIndexTest.parse("["+String.join(",",items)+"]",VavooIndex.PRIMARY);
    }
    @Test public void allCountriesStaySeparateWithBackupsAndLogos()throws Exception{
        Snapshot snap=new Snapshot();
        snap.parts[5]=rows(row("France","CANAL J HD (7)",1),row("France","CANAL J FHD (1)",2),
            row("Belgium","CANAL J (6)",3),row("France","BE: ELEVENSPORT 1 (7)",4),
            row("France Sport","DAZN EVENT 15 (7)",5),row("Arabia","A NEWS (7)",6),
            row("Balkans","A NEWS (7)",7),row("Turkey","A NEWS (6)",8),row("France","6TER HD (7)",9),
            row("Germany","ARTE (6)",10),row("France","TF1 ULTRA HD (7)",11));
        snap.assemble();
        Index ix=new Index();snap.apply(ix);
        assertEquals(10,ix.byKey.size());
        assertEquals("FR/tf1",ix.sorted().get(0).id);
        assertEquals(22,ix.byKey.get("FR/6ter").number);
        assertEquals("Sport",ix.byKey.get("FR/daznevent15").category);
        assertTrue(ix.byKey.containsKey("BE/elevensport1"));
        assertTrue(ix.byKey.containsKey("BE/canalj"));
        assertTrue(ix.byKey.containsKey("DE/arte"));
        for(String c:Arrays.asList("TR","XA","XB"))assertTrue(ix.byKey.containsKey(c+"/anews"));
        Station junior=ix.byKey.get("FR/canalj");
        assertEquals(2,junior.sources.size());
        assertTrue(junior.sources.get(0).url.endsWith("/2.m3u8"));
        assertTrue(LiveFolders.accepts(junior,"Jeunesse"));
        assertFalse(LiveFolders.accepts(junior,LiveFolders.CANAL));
        assertEquals(1,junior.logos.size());
    }
    @Test public void keepStableTntLinkBeforeNewMirrorAndAllowProviderFolder()throws Exception{
        Snapshot snap=new Snapshot();
        snap.parts[5]=rows(row("France","TF1 FHD (7)",11),row("France","TF1 HD (1)",12));
        snap.assemble();
        Index ix=new Index();ix.add("para","FR","#EXTINF:-1,TF1","https://example.org/tf1.m3u8","");
        snap.apply(ix);
        Station tf1=ix.sorted().get(0);
        List<Source> selection=selection(tf1,snap);
        assertEquals(3,selection.size());
        assertEquals("para",selection.get(0).feed);
        assertEquals(1,choose(selection,LiveFolders.VAVOO,selection.get(0).url));
        assertEquals("vavoo",selection.get(1).feed);
        assertTrue(selection.get(1).url.endsWith("/11.m3u8"));
    }
    @Test public void historicalFranceBackupNeverMovesOtherCountriesToFrance()throws Exception{
        android.content.SharedPreferences store=RuntimeEnvironment.getApplication().getSharedPreferences("regionCache",0);
        store.edit().clear().commit();
        Snapshot current=new Snapshot();
        current.parts[5]=rows(row("United Kingdom","BBC ONE (1)",2),row("France","J ONE (1)",3));
        current.states[5]="OK";
        current.assemble();
        VavooIndex.retain(store,current,100L);
        Snapshot next=new Snapshot();
        assertEquals(1,VavooIndex.retain(store,next,200L));
        assertTrue(next.stations.containsKey("FR/jone"));
        assertFalse(next.stations.containsKey("FR/bbcone"));
        assertEquals(0,VavooIndex.retain(store,new Snapshot(),86400100L));
    }
    @Test public void noUrlInjectionNoVodOrSessions()throws Exception{
        Part part=rows(row("France","https://bad.example.org (7)",1),row("France","CANALPLAY VOD 1 HD (1)",2),
            row("Italy","LA 7 HD (1)",3),row("Italy","Bad",4).replace(".m3u8",".m3u8?key=123"));
        assertEquals(1,part.links.size());
        assertTrue(part.names.contains("IT/la7"));
        Index ix=new Index();
        ix.add("samsgl","ZZ","#EXTINF:-1,Film","https://jmp2.uk/stvp-GB800002OP","Germany");
        ix.add("samsgl","ZZ","#EXTINF:-1,Film","https://jmp2.uk/stvp-DE123456T?foo=1","Germany");
        ix.add("rokugl","US","#EXTINF:-1,Movie","https://example.org/a.m3u8","Movies");
        assertTrue(ix.sorted().isEmpty());
    }
    @Test public void worldPlaylistsPreserveEditionAndFrenchTntId()throws Exception{
        Index ix=new Index();
        ix.add("samsgl","ZZ","#EXTINF:-1,Film","https://jmp2.uk/stvp-GB800002OP","United Kingdom");
        ix.add("samsgl","ZZ","#EXTINF:-1,Film","https://jmp2.uk/stvp-DE123456T","Germany");
        ix.add("plutogl","ZZ","#EXTINF:-1,TF1","https://jmp2.uk/plu-62ba60f059624e000781c436.m3u8","France");
        ix.add("samsfr","FR","#EXTINF:-1,TF1","https://jmp2.uk/stvp-FR123456T","TNT");
        ix.add("samsgl","ZZ","#EXTINF:-1,TF1","https://jmp2.uk/stvp-FR123456T","France");
        assertEquals(3,ix.sorted().size());
        assertEquals("FR/tf1",ix.sorted().get(0).id);
        assertEquals(2,ix.byKey.get("FR/tf1").sources.size());
        assertEquals("Samsung TV Plus",LiveExtras.label(ix.byKey.get("DE/film").sources.get(0)));
        assertNotNull(ix.byKey.get("GB/film"));
    }
    @Test public void olaPublicCompanionsAreNoLongerLimitedToSpecificBrands()throws Exception{
        Snapshot snap=new Snapshot();
        snap.parts[1]=registry(data("{\"chaines\":{\"0\":{\"d\":\"J ONE HD\"}}}"),false);
        snap.parts[2]=playlist(data("#EXTM3U\n#EXTINF:-1,J ONE\nhttps://demo.example.org/j.m3u8\n#EXTINF:-1,J ONE\nhttps://demo.example.org/k.m3u8?token=x\n"),PUBLIC);
        snap.assemble();assertEquals(1,snap.find("FR/jone").size());
    }
    @Test public void bowdRequiresChoiceForNamesSharedBySeveralCountries(){
        String page="https://bowdtv.com/player/arte-test";
        Index ix=new Index();
        ix.add("example","FR","#EXTINF:-1,ARTE","https://example.org/a.m3u8","");
        assertEquals("FR/arte",BowdGuide.match(page,"ARTE · Bowd",ix.sorted()).id);
        ix.add("example","DE","#EXTINF:-1,ARTE","https://example.org/b.m3u8","");
        assertEquals(2,BowdGuide.matches(page,"ARTE · Bowd",ix.sorted()).size());
        assertNull(BowdGuide.match(page,"ARTE · Bowd",ix.sorted()));
        assertNull(BowdGuide.match(page,"ARTE X · Bowd",ix.sorted()));
        assertTrue(BowdGuide.matches(page.replace("bowdtv.com","example.org"),"ARTE · Bowd",ix.sorted()).isEmpty());
    }
}
