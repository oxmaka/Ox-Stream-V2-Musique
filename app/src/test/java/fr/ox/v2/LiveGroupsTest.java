package fr.ox.v2;

import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static fr.ox.v2.LiveGuide.*;
import static fr.ox.v2.LiveGroups.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class LiveGroupsTest {
    static ByteArrayInputStream bytes(String s)throws Exception{return new ByteArrayInputStream(s.getBytes("UTF-8"));}
    static Station station(String title){
        String k=key(title);
        return new Station("FR",title,"FR/"+k,numbers.getOrDefault(k,0),"Autres");
    }
    @After public void clear()throws Exception{
        LiveBackups.load(bytes(""));LiveGroups.load(bytes(""));
    }
    @Test public void national(){
        for(int i=1;i<=26;i++){
            Station s=station(TNT[i]);
            assertEquals(i,s.number);
            assertTrue(s.title,accepts(s,MAIN));
            assertEquals(s.title,i>=13&&i<=16,accepts(s,NEWS));
            assertFalse(accepts(s,LOCAL));
        }
    }
    @Test public void localAndNews(){
        for(String name:new String[]{"France 3 Alpes","TV Alsace","viàOccitanie","TÉLÉGOHELLE","TV7 Colmar"}){
            Station c=station(name);
            assertTrue(name,accepts(c,LOCAL));assertFalse(name,accepts(c,MAIN));
            assertTrue(accepts(c,ALL));
        }
        for(String name:new String[]{"BFM Lyon","Wéo TV","Tébéo TV","Vosges Télévision"}){
            Station c=station(name);
            assertTrue(name,accepts(c,LOCAL));assertTrue(name,accepts(c,MAIN));
        }
        assertTrue(accepts(station("BFM Lyon"),NEWS));
        for(String name:new String[]{"France 24","France 24 English","BFM Business","Euronews FR","TV5Monde Info"}){
            assertTrue(name,accepts(station(name),NEWS));assertFalse(name,accepts(station(name),MAIN));
        }
        for(String name:new String[]{"TV5Monde Europe","CNEWS PRIME","CANAL+ EN CLAIR","France TV Sport"})
            assertTrue(name,accepts(station(name),MAIN));
    }
    @Test public void refreshAndMerge()throws Exception{
        Index ix=new Index();
        ix.parse("a","FR",bytes("#EXTM3U\n#EXTINF:-1 group-title=\"News\",Flux test\nhttps://video.example.org/1.m3u8\n"));
        ix.parse("b","FR",bytes("#EXTM3U\n#EXTINF:-1 group-title=\"Local\",Flux test\nhttps://video.example.org/2.m3u8\n"));
        Station c=ix.sorted().get(0);
        assertFalse(accepts(c,MAIN));assertTrue(accepts(c,NEWS));assertTrue(accepts(c,LOCAL));
        LiveGroups.load(bytes("GB/station\t2\n"));
        assertTrue(accepts(new Station("GB","Station","GB/station",0,"Autres"),LOCAL));
        assertTrue(accepts(station("Station"),MAIN));
    }
    @Test public void shortcutsOnlyForExactMatch()throws Exception{
        Index ix=new Index();
        String root="https://video.example.org/";
        ix.parse("a","FR",bytes("#EXTM3U\n#EXTINF:-1,M6\n"+root+"1.m3u8\n#EXTINF:-1,M6\n"+root+"2.m3u8\n"));
        LiveBackups.load(bytes("FR/m6\tfirst\ta\t"+root+"2.m3u8\nFR/m6\tbackup\ta\t"+root+"3.m3u8\n"+
            "FR/m6\tfirst\ta\thttp://video.example.org/4.m3u8\nFR/tf1\tbackup\ta\t"+root+"5.m3u8\n"));
        LiveBackups.apply(ix);LiveBackups.apply(ix);
        assertEquals(1,ix.byKey.size());
        Station s=ix.sorted().get(0);
        assertEquals(3,s.sources.size());assertEquals(root+"2.m3u8",s.sources.get(0).url);
        assertEquals(root+"3.m3u8",s.sources.get(2).url);
        assertEquals("FR/euronewsfr",LiveBackups.id("FR/euronewsfrench"));
        assertEquals("GB/euronewsfrench",LiveBackups.id("GB/euronewsfrench"));
    }
    @Test public void sameAddressUnderTwoCountries()throws Exception{
        File dir=RuntimeEnvironment.getApplication().getCacheDir();
        LiveStore.Feed a=new LiveStore.Feed("fr1\tFR\tTest\thttps://example.org/a.m3u",dir);
        LiveStore.Feed b=new LiveStore.Feed("de\tDE\tTest\thttps://example.org/b.m3u",dir);
        LiveStore.Feed c=new LiveStore.Feed("fr2\tFR\tTest\thttps://example.org/c.m3u",dir);
        try{
            String m="#EXTM3U\n#EXTINF:-1,Arte\nhttps://video.example.org/1.m3u8\n";
            for(LiveStore.Feed feed:Arrays.asList(a,b,c))LiveStore.save(feed,"",bytes(m));
            List<Station> rows=LiveStore.combine(Arrays.asList(a,b,c));
            assertEquals(2,rows.size());
            for(Station s:rows)assertEquals(1,s.sources.size());
        }finally{a.file.delete();b.file.delete();c.file.delete();}
    }
    @Test public void importOldCache()throws Exception{
        File dir=RuntimeEnvironment.getApplication().getCacheDir();
        LiveStore.Feed f=new LiveStore.Feed("cache33\tFR\tTest\thttps://example.org/a.m3u",dir);
        try{
            try(DataOutputStream d=new DataOutputStream(new FileOutputStream(f.file))){
                d.writeUTF("v212");d.writeInt(1);
                d.writeUTF("FR/tebeotv");d.writeUTF("FR");d.writeUTF("Tébéo TV");
                d.writeInt(0);d.writeUTF("Autres");d.writeInt(0);
                d.writeInt(1);d.writeUTF("https://cdn.example.org/t.m3u8");d.writeInt(9);
            }
            List<Station> old=LiveStore.combine(Collections.singletonList(f));
            assertEquals(1,old.size());assertEquals(31,old.get(0).number);
            assertTrue(accepts(old.get(0),MAIN));assertTrue(accepts(old.get(0),LOCAL));
            LiveStore.save(f,"v213",bytes("#EXTM3U\n#EXTINF:-1 group-title=\"News\",Test\nhttps://cdn.example.org/n.m3u8\n"));
            Station current=LiveStore.combine(Collections.singletonList(f)).get(0);
            assertTrue(accepts(current,NEWS));assertFalse(accepts(current,MAIN));
        }finally{f.file.delete();}
    }
}
