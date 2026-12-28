package fr.ox.v2;

import java.net.URI;
import org.junit.Test;
import static org.junit.Assert.*;

public class SourcesTest {
    @Test public void nakiosOnlyReadsPublicDetails() {
        String base="https://nakios.live";
        for(String path:new String[]{"/movie/interstellar","/episode/mercredi/2-1"}){
            URI page=URI.create(base+path);
            assertTrue(DirectNetwork.allowed("nakios",page,false));
            assertFalse(DirectNetwork.allowed("nakios",page,true));
            assertFalse(DirectNetwork.allowed("list",page,false));
            assertFalse(DirectNetwork.playable(page.toString()));
        }
        for(String url:new String[]{base+"/",base+"/movie/a?q=1",base+"/movie/a#f",base+"/movie/../movie/b",
                base+"/episode/mercredi/0-1",base+"/episode/mercredi/1-0",base+"/episode/mercredi/1-2/3",
                "http://nakios.live/movie/test",base+".invalid/movie/x","https://user@nakios.live/movie/a",
                "https://fs27.lol/engine/ajax/film_api.php?id=23"}){
            assertFalse(url,DirectNetwork.allowed("nakios",URI.create(url),false));
        }
    }
    @Test public void mirrorsAreInternalAndExpiring(){
        for(String host:new String[]{"fs27.lol","fs26.lol","fs16.lol"}){
            URI uri=URI.create("https://"+host+"/ep-data.php?id=1");
            assertFalse(DirectNetwork.allowed("page",uri,false));
            assertFalse(DirectNetwork.allowed("page",uri,true));
        }
        long past=System.nanoTime()-240_000_000_000L;
        for(int i=0;i<4;i++){
            assertEquals(i,DirectNetwork.mirror(past));
            DirectNetwork.pauseMirror(i,past);
        }
        assertEquals(-1,DirectNetwork.mirror(past+119_999_999_999L));
        assertEquals(0,DirectNetwork.mirror(past+120_000_000_000L));
    }
}
