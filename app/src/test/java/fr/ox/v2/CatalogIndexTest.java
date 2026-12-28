package fr.ox.v2;

import java.io.*;
import java.net.URI;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class CatalogIndexTest {
    File dir;
    @Before public void init()throws Exception{
        dir=new File(RuntimeEnvironment.getApplication().getCacheDir(),"index-"+System.nanoTime());
        assertTrue(dir.mkdirs());
    }
    int save(int i,String xml)throws Exception{
        return CatalogIndex.replace(dir,i,new ByteArrayInputStream(xml.getBytes("UTF-8")));
    }
    String loc(String path){return "<loc>https://frembed.blog/"+path+"</loc>";}
    @Test public void searchAndDeduplicate()throws Exception{
        assertEquals(1,save(0,"<urlset>"+loc("movies/cinema/921")+loc("movies/cinema-bis/921")+loc("tv-show/cinema/922")+loc("movies/%2e%2e/12")+"</urlset>"));
        assertEquals(1,save(1,"<urlset>"+loc("tv-show/cinema/921")+"</urlset>"));
        assertEquals(2,save(2,"<urlset>"+loc("animes/tv/cinema/921")+loc("animes/movie/cinema/921")+"</urlset>"));
        org.json.JSONArray list=CatalogIndex.search(dir,"Cinéma");
        assertEquals(4,list.length());
        assertFalse(list.getJSONObject(0).getBoolean("series"));
        assertTrue(list.getJSONObject(1).getBoolean("series"));
        assertTrue(list.getJSONObject(2).getBoolean("anime"));
        assertFalse(list.getJSONObject(3).getBoolean("series"));
        assertEquals(0,CatalogIndex.search(dir,"/").length());
    }
    @Test public void keepLastSnapshot()throws Exception{
        save(0,"<urlset>"+loc("movies/valide/1")+"</urlset>");
        for(String bad:new String[]{"<urlset>"+loc("movies/test/2"),"<urlset></urlset>","<urlset><loc>https://example.org/movies/test/1</loc></urlset>"}){
            try{save(0,bad);fail();}catch(IOException expected){}
            assertEquals(1,CatalogIndex.search(dir,"Valide").length());
        }
    }
    @Test public void updaterPaths(){
        Updates.Release r=new Updates.Release("2.15.0","1234567890abcdef1234567890abcdef",123456);
        r.asset=9999;
        for(String path:Updates.paths(r))assertTrue(Updates.github(URI.create(path)));
        assertTrue(Updates.github(URI.create(Updates.BACKUP)));
        for(String path:new String[]{Updates.APK+"?v=abc",Updates.ASSETS+"1234?test",Updates.BACKUP+".html",Updates.ASSETS+"../x"})
            assertFalse(Updates.github(URI.create(path)));
        assertTrue(Updates.reason(new java.net.UnknownHostException("test")).contains("DNS"));
        assertFalse(Updates.reason(new IOException("https://example.org/?private")).contains("private"));
    }
    @Test public void webm()throws Exception{
        byte[] head=new byte[376];assertFalse(DirectNetwork.validProbe("film.webm",head));
        head[0]=0x1a;head[1]=0x45;head[2]=(byte)0xdf;head[3]=(byte)0xa3;
        assertTrue(DirectNetwork.allowed("probe",URI.create(DirectNetwork.DOCUMENTARY),false));
        assertTrue(DirectNetwork.validProbe("film.webm",head));
        assertFalse(DirectNetwork.allowed("probe",URI.create(DirectNetwork.DOCUMENTARY+"a"),false));
    }
}
