package fr.ox.v2;

import android.content.pm.PackageInfo;
import android.content.pm.Signature;
import java.net.URI;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class UpdatesTest {
    private JSONObject release,apk;
    private static final String HASH="e7b964b3277b2b66b56c60811436438179654d8742af262b519103f1e86d8438";
    @Before public void init() throws Exception {
        apk=new JSONObject().put("name",Updates.FILE).put("size",5191928).put("state","uploaded")
                .put("digest","sha256:"+HASH).put("browser_download_url",Updates.APK);
        release=new JSONObject().put("tag_name",Updates.TAG).put("draft",false)
                .put("name","Ox Stream V2 • 2.10.0 • Test").put("assets",new JSONArray().put(apk));
    }
    private void reject() {
        try{Updates.parse(release.toString());fail("Une publication invalide a été acceptée");}
        catch(Exception expected){}
    }
    @Test public void metadata() throws Exception {
        Updates.Release r=Updates.parse(release.toString());
        assertEquals("2.10.0",r.version);assertEquals(HASH,r.digest);assertEquals(5191928,r.size);
        release.put("draft",true);reject();
        release.put("draft",false).put("tag_name","v1");reject();
        release.put("tag_name",Updates.TAG).put("name","Ox Stream V2 • 2.10.0-rc • Test");reject();
    }
    @Test public void asset() throws Exception {
        apk.put("digest","sha256:012345");reject();
        apk.put("digest","sha256:"+HASH).put("state","new");reject();
        apk.put("state","uploaded").put("size",100000000);reject();
        apk.put("size",5191928).put("browser_download_url",Updates.APK+"x");reject();
        apk.put("browser_download_url",Updates.APK);release.getJSONArray("assets").put(apk);reject();
        release.put("assets",new JSONArray());reject();
    }
    @Test public void semver(){
        assertTrue(Updates.newer("2.10.0","2.9.9"));assertTrue(Updates.newer("3.0.0","2.10.1"));
        assertTrue(Updates.newer("2.10.1","2.10.0"));assertFalse(Updates.newer("2.9.9","2.10.0"));
        assertFalse(Updates.newer("2.10.0","2.10.0"));assertFalse(Updates.newer("2.11","2.10.0"));
    }
    @Test public void fireTvUpgradeFrom2211() throws Exception {
        release.put("name","Ox Stream V2 • 2.22.0 • Télévision en direct et guide BowdTV");
        Updates.Release r=Updates.parse(release.toString());
        PackageInfo installed=pkg("2.21.1",63,(byte)1);
        assertTrue(Updates.authentic(installed,pkg("2.22.0",64,(byte)1),r));
        assertFalse(Updates.authentic(installed,pkg("2.22",64,(byte)1),r));
        assertFalse(Updates.authentic(installed,pkg("2.22.0",64,(byte)2),r));
        release.put("name","Ox Stream V2 • 2.22 • Direct");
        reject();
    }
    @Test public void urls(){
        assertTrue(Updates.github(URI.create(Updates.APK)));assertTrue(Updates.github(URI.create(Updates.META)));
        assertTrue(Updates.github(URI.create("https://release-assets.githubusercontent.com/asset?x=y")));
        for(String url:new String[]{"http://release-assets.githubusercontent.com/a","https://release-assets.githubusercontent.com.invalid/a",
                "https://u@objects.githubusercontent.com/a","https://objects.githubusercontent.com:8443/a",Updates.APK+"#x",Updates.APK+"a"})
            assertFalse(Updates.github(URI.create(url)));
    }
    private static PackageInfo pkg(String name,int code,byte key) {
        PackageInfo p=new PackageInfo();p.packageName="fr.oxstream.v2.cinema";p.versionCode=code;p.versionName=name;
        p.signatures=new Signature[]{new Signature(new byte[]{key})};return p;
    }
    @Test public void identity() throws Exception {
        Updates.Release r=Updates.parse(release.toString());
        PackageInfo old=pkg("2.9.0",50,(byte)1),next=pkg("2.10.0",51,(byte)1);
        assertTrue(Updates.authentic(old,next,r));
        assertFalse(Updates.authentic(old,pkg("2.10.0",51,(byte)2),r));
        assertFalse(Updates.authentic(old,pkg("2.10.0",50,(byte)1),r));
        assertFalse(Updates.authentic(old,pkg("2.11.0",52,(byte)1),r));
        next.packageName="other";assertFalse(Updates.authentic(old,next,r));
    }
    @Test public void modifiedFile() throws Exception {
        android.content.Context c=RuntimeEnvironment.getApplication();
        java.io.File f=java.io.File.createTempFile("update-test",".apk",c.getCacheDir());
        try {
            try(java.io.RandomAccessFile a=new java.io.RandomAccessFile(f,"rw")){a.setLength(5191928);}
            assertFalse(Updates.valid(c,f,Updates.parse(release.toString())));
        } finally {f.delete();}
    }
}
