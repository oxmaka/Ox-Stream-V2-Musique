package fr.ox.v2;
import static org.junit.Assert.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class VodDirectoryTest {
    @Test public void onlyExactEpisode(){
        String path="/serie/111/3/8", target="https://api.moviez.ac"+path;
        assertTrue(VodDirectory.sameVideo(target+"?lang=vf",path));
        for(String bad:new String[]{"http://api.moviez.ac"+path,target+"9",target+"#foo",target+"/../8",
           "https://api.moviez.ac.evil.test"+path,"https://other.invalid@api.moviez.ac"+path})
            assertFalse(VodDirectory.sameVideo(bad,path));
        assertTrue(VodDirectory.landLink("/api/v/a/test-abc_1"));
        assertFalse(VodDirectory.landLink("//example.com/api/v/a/test-abc_1"));
        assertFalse(VodDirectory.landLink("/api/v/a/test-abc_1?x=y"));
    }
    @Test public void language() throws Exception{
        String sample="window.P2 = {\"lang\":\"vf\",\"t\":\"test_012345\"};";
        assertEquals("vf",VodDirectory.settings(sample,"vf").getString("lang"));
        assertEquals("vostfr",VodDirectory.settings(sample.replace("vf","vostfr"),"vf").getString("lang"));
        for(String invalid:new String[]{sample,sample+sample,"",sample.replace("vf","vo")}){
            try{VodDirectory.settings(invalid,"vostfr");fail();}catch(Exception expected){}
        }
    }
    @Test public void invalidCommands(){
        for(String cmd:new String[]{"search/../","check/00","info/https://example.com","play/movie/10/2/3/vf",
            "play/tv/0/1/1/vf","land/tv/321/1/0/vf","play/tv/111/1/3/vf?x","land/tv/222/2/5/vo"}){
            try{VodDirectory.resolve(cmd);fail();}catch(java.io.IOException expected){}catch(Exception wrong){fail();}
        }
    }
}
