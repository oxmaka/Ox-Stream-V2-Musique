package fr.ox.v2;

import java.io.IOException;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class ArteDirectoryTest {
    final String id="012345-001-A";
    final String master=ArteDirectory.MANIFEST+"api/manifest/v1/Generate/11111111-2222-3333-4444-555555555555/fr/XQ+KS+CHEV1/"+id+".m3u8";
    final String base=ArteDirectory.CDN+"am/cmaf/012000/012300/"+id+"/abcdefgh1234/medias/"+id;
    final String main="#EXTM3U\n#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"a\",LANGUAGE=\"fr\",URI=\""+base+"_aud_VF.m3u8\"\n"+
        "#EXT-X-STREAM-INF:BANDWIDTH=4000000,RESOLUTION=1920x1080,CODECS=\"avc1.640028,mp4a.40.2\",AUDIO=\"a\"\n"+base+"_v1080.m3u8\n";
    @Test public void boundary()throws Exception{
        assertTrue(ArteDirectory.manifest(master,id));
        assertTrue(ArteDirectory.manifest(master.replace("-A.","-D."),id));
        assertFalse(ArteDirectory.manifest(master,"012345-002-A"));
        assertFalse(ArteDirectory.manifest(master.replace(".net/",".net.evil.test/"),id));
        assertFalse(ArteDirectory.child(base+"_v1080.m3u8?x=x",id));
        assertFalse(ArteDirectory.child(base+"/../abc.m3u8",id));
        assertNull(ArteDirectory.lookup(master));
    }
    @Test public void fullHd()throws Exception{
        ArteDirectory.Plan plan=ArteDirectory.parseMaster(master,id,main);
        assertEquals(2,plan.lists.size());
        assertEquals(1080,plan.offers.getJSONObject(0).getInt("height"));
        for(String bad:new String[]{main.replace("\"fr\"","\"es\""),main.replace("001-A_v","002-A_v"),
            main+"#EXT-X-SESSION-KEY:METHOD=AES-128\n",main.replace("avc1","bad1")}) {
            try{ArteDirectory.parseMaster(master,id,bad);fail();}catch(IOException expected){}
        }
    }
    @Test public void selectBeforePlayback()throws Exception{
        String low=main.substring(main.indexOf("#EXT-X-STREAM-INF")).replace("1920x1080","768x432").replace("v1080","v432");
        String body=main.replace("#EXT-X-STREAM-INF",low+"#EXT-X-STREAM-INF");
        ArteDirectory.Plan plan=ArteDirectory.parseMaster(master,id,body);
        String hd=new String(plan.selectedMaster(1920,1080),"UTF-8");
        assertTrue(hd.contains("1920x1080")&&hd.contains("_aud_VF.m3u8")&&!hd.contains("_v432"));
        String sd=new String(plan.selectedMaster(768,432),"UTF-8");
        assertTrue(sd.contains("_v432")&&!sd.contains("_v1080"));
        try{plan.selectedMaster(500,400);fail();}catch(IOException expected){}
    }
    @Test public void fragments()throws Exception{
        String path=base+"_v1080.m3u8",mp4=id+"_v1080.mp4";
        String m="#EXTM3U\n#EXT-X-MAP:URI=\""+mp4+"\",BYTERANGE=\"6000@0\"\n#EXTINF:6,\n#EXT-X-BYTERANGE:34415@6000\n"+mp4+"\n#EXT-X-ENDLIST";
        assertEquals(base+"_v1080.mp4",ArteDirectory.validateList(path,m));
        for(String bad:new String[]{m.replace(mp4,"../"+mp4),m.replace(mp4,"https://outside.invalid/a.mp4"),
              m.replace("#EXTINF","#EXT-X-KEY:METHOD=AES-128\n#EXTINF"),m.replace("#EXT-X-ENDLIST","")}){
            try{ArteDirectory.validateList(path,bad);fail();}catch(IOException expected){}
        }
    }
    @Test public void catalogue()throws Exception{
        String row="{\"deeplink\":\"arte://program/"+id+"\",\"programId\":\""+id+"\",\"title\":\"Titre\",\"kind\":{\"code\":\"SHOW\"}}";
        String html="<script>self.__next_f.push([1,"+JSONObject.quote("43:["+row+","+row+"]")+"])</script>";
        assertEquals(1,ArteDirectory.parseCatalog(html,false).length());
        assertEquals(0,ArteDirectory.parseCatalog(html,true).length());
    }
}
