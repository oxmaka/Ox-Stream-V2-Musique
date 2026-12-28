package fr.ox.v2;

import java.io.*;
import java.util.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.app.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class OxTest {
    @Before public void init(){Hub.session=null;LiveStore.busy=true;}
    @After public void clearLive(){LiveStore.busy=false;}
    private TextView find(View v,String label){
        if(v instanceof TextView&&label.contentEquals(((TextView)v).getText()))return (TextView)v;
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){
                TextView t=find(group.getChildAt(i),label);if(t!=null)return t;
            }
        }
        return null;
    }
    void click(View parent,String label){
        View item=find(parent,label);assertNotNull(label,item);
        while(!item.isClickable())item=(View)item.getParent();
        assertTrue(item.performClick());
    }
    @Test public void standaloneRoutes(){
        for(String[] pair:new String[][]{{"Films","films"},{"Séries","series"},{"TV en direct","tv"},{"Animés","anime"},{"Recherche","search"},{"Ma liste","saved"}}){
            try(org.robolectric.android.controller.ActivityController<Hub> c=Robolectric.buildActivity(Hub.class).setup()){
                Hub h=c.get();assertNull(shadowOf(h).getNextStartedActivity());click(h.page,pair[0]);
                Intent i=shadowOf(h).getNextStartedActivity();
                assertEquals(Catalog.class.getName(),i.getComponent().getClassName());assertEquals(pair[1],i.getStringExtra("tab"));
            }
        }
    }
    @Test public void isolatedReaders()throws Exception{
        for(String route:new String[]{"movie/123","tv/123/1/2"}){
            for(String u:new String[]{"vixsrc.to/"+route+"?lang=fr&autoplay=true","vidlink.pro/"+route+"?autoplay=true",
                "vidnest.fun/"+route,"www.vidy.st/"+route+"?autoplay=true","video.moviepire.co/embed/"+route,
                "play.xpass.top/e/"+route,"player.vidzee.wtf/embed/"+route,"vidrock.to/"+route,"vidsrc.to/embed/"+route}){
                assertFalse(u,WebPlayer.allowed("https://"+u));
            }
        }
        for(String u:new String[]{"frembed.blog/embed/movie/123","frembed.blog/embed/serie/123?sa=1&epi=2",
                "www.2embed.cc/embed/123","www.2embed.cc/embedtv/123/1/2"})
            assertFalse(u,WebPlayer.allowed("https://"+u));
        for(String u:new String[]{null,"","https://example.org/","file:///foo","javascript:alert(1)",
            "https://vidrock.to/movie/abc","https://www.elahmad.ru/tv/../test.php","https://vidnest.fun/tv/1/0/1"})
            assertFalse(WebPlayer.allowed(u));
        assertEquals(503,Catalog.metadata("vod/../../external").getStatusCode());
        assertEquals(503,Catalog.metadata("tv/tv/mobile-live-stream/?id=world&more=1").getStatusCode());
    }
    @Test public void directOnly()throws Exception{
        assertTrue(WebPlayer.allowed("https://www.elahmad.ru/tv/mobiletv/example.php?id=aa"));
        assertTrue(DirectNetwork.playable(DirectNetwork.DOCUMENTARY));
        assertTrue(DirectNetwork.playable("https://mi265724.miwav.net/hls/manifest.m3u8?version=1"));
        assertTrue(DirectNetwork.allowed("probe",new java.net.URI("https://u14.vidzy.org/hls/video/part0.ts"),false));
        assertTrue(DirectNetwork.allowed("page",new java.net.URI("https://www.ravpaz.com/abcdef01/api_search.php?searchword=Un%20film&offset=0&limit=24&folder=abcdef01&pr=ravpaz"),false));
        assertFalse(DirectNetwork.allowed("page",new java.net.URI("https://www.ravpaz.com/abcdef01/api_search.php?searchword=film&offset=0&limit=24&folder=abcdef02&pr=ravpaz"),false));
        for(String bad:new String[]{"file:///a.webm","https://u14.vidzy.org/test.html","https://u14.vidzy.org:9999/hls/live.m3u8",
                    "https://u14.vidzy.org/%2E%2E/test.m3u8","https://user@u14.vidzy.org/hls/track.m3u8","https://u14.vidzy.org.invalid/movie.m3u8",
                    "https://upload.wikimedia.org/other.webm","http://u14.vidzy.org/hls/a.m3u8","https://127.0.0.1/test.m3u8"})
            assertFalse(bad,DirectNetwork.playable(bad));
    }
    @Test public void snapshotAndTelevision()throws Exception{
        try(org.robolectric.android.controller.ActivityController<Hub> c=Robolectric.buildActivity(Hub.class).setup()){
            Hub h=c.get();String json;
            try(Scanner scanner=new Scanner(h.getAssets().open("snapshot.json"),"UTF-8").useDelimiter("\\A")){json=scanner.next();}
            org.json.JSONObject data=new org.json.JSONObject(json);
            assertTrue(data.getJSONObject("films").getJSONArray("items").length()>0);
            org.json.JSONArray menu=data.getJSONObject("tv-arabic").getJSONArray("menu");
            int tested=0;
            for(int i=0;i<menu.length();i++){
                org.json.JSONObject group=data.getJSONObject("tv-"+menu.getJSONObject(i).getString("key"));
                for(String part:new String[]{"france","channels"}){
                    org.json.JSONArray items=group.getJSONArray(part);
                    for(int j=0;j<items.length();j++){
                        org.json.JSONArray pages=items.getJSONObject(j).getJSONArray("pages");
                        for(int n=0;n<pages.length();n++){String url=pages.getString(n);assertTrue(url,WebPlayer.allowed(url));tested++;}
                    }
                }
            }
            assertTrue(tested>100);
        }
    }
    @Test public void menuAndIntents(){
        try(org.robolectric.android.controller.ActivityController<Hub> c=Robolectric.buildActivity(Hub.class).setup()){
            Hub h=c.get();assertEquals(10,Hub.KEYS.length);

            click(h.page,"Mon lecteur");
            assertEquals(Library.class.getName(),shadowOf(h).getNextStartedActivity().getComponent().getClassName());
            click(h.page,"Réglages");
            for(String s:Hub.TITLES)assertNotNull(s,find(h.page,s));
            click(h.page,"Choisir un profil");
            AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
            shadowOf(dialog).clickOnItem(2);
            assertEquals(2,h.choice(0));assertEquals(2,h.choice(2));assertEquals(3,h.choice(4));
            h.render(-1);assertNotNull(find(h.page,"45 min  ›"));
        }
    }
    @Test public void mainOpensPosterCatalog(){
        Intent launch=new Intent(RuntimeEnvironment.getApplication(),Hub.class).setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        try(org.robolectric.android.controller.ActivityController<Hub> c=Robolectric.buildActivity(Hub.class,launch).setup()){
            Intent started=shadowOf(c.get()).getNextStartedActivity();
            assertNotNull(started);
            assertEquals(Catalog.class.getName(),started.getComponent().getClassName());
            assertEquals("home",started.getStringExtra("tab"));
        }
    }
    @Test public void playbackIsRestrictedToTheSelectedSession(){
        try(org.robolectric.android.controller.ActivityController<Catalog> c=Robolectric.buildActivity(Catalog.class).setup()){
            Catalog a=c.get();
            Catalog.Controls api=a.new Controls();
            api.watch("https://example.org/invalid",1,0);api.watch("javascript:alert(1)",1,0);
            api.watch("https://www.elahmad.ru/tv/test.php",1,0);
            api.trailer("https://example.org/");assertNull(shadowOf(a).getNextStartedActivity());
            assertNull(a.player);
            api.watch("https://frembed.blog/embed/serie/5920?sa=1&epi=1",7,61);assertNull(a.player);
            api.watch(DirectNetwork.DOCUMENTARY,7,61);
            assertNotNull(a.player);assertEquals(61,a.player.resumeAt);
            assertNotNull(a.player.engine);assertEquals(DirectNetwork.DOCUMENTARY,a.player.engine.getCurrentMediaItem().localConfiguration.uri.toString());
            api.command(7,"full");assertTrue(a.player.expanded);
            a.onBackPressed();assertFalse(a.player.expanded);
            api.command(7,"hide");assertEquals(View.INVISIBLE,a.player.getVisibility());
            api.command(7,"show");assertEquals(View.VISIBLE,a.player.getVisibility());
            InlinePlayer old=a.player;
            api.watch(DirectNetwork.DOCUMENTARY,8,0);
            assertTrue(old.released);api.command(7,"close");assertEquals(8,a.player.id);
            api.command(8,"close");assertNull(a.player);
        }
    }
    @Test public void noUnrequestedNetworkAndFavorites(){
        try(org.robolectric.android.controller.ActivityController<Library> c=Robolectric.buildActivity(Library.class).setup()){
            Library a=c.get();
            assertNull(a.task);
            a.address.setText("http://example.org/a.m3u");click(a.page,"Charger la liste");
            assertNull(a.task);assertTrue(a.status.getText().toString().contains("HTTPS"));
            Streams.Entry item=new Streams.Entry("Démo","https://example.org/movie.mp4","Films");
            a.saveFavorite(item,false);
            AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals(1,a.favorites().length());
            assertEquals("Démo",a.favorites().optJSONObject(0).optString("title"));
            a.entries.add(item);a.entries.add(new Streams.Entry("Direct","https://example.org/live.m3u8","TV"));
            a.search.setText("demo");assertEquals(1,a.matches.size());assertEquals("Démo",a.matches.get(0).title);
            a.search.setText("");assertEquals(2,a.matches.size());
        }
    }
    @Test public void windowPrefs(){
        try(org.robolectric.android.controller.ActivityController<Library> c=Robolectric.buildActivity(Library.class).setup()){
            Library a=c.get();
            a.prefs.edit().putInt("private",1).putInt("light",2).putInt("clock",1).putInt("awake",1).apply();
            Hub.session.onActivityResumed(a);
            WindowManager.LayoutParams settings=a.getWindow().getAttributes();
            assertEquals(.25f,settings.screenBrightness,.01);
            assertTrue((settings.flags&WindowManager.LayoutParams.FLAG_SECURE)!=0);
            assertTrue((settings.flags&WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)!=0);
            assertNotNull(a.getWindow().getDecorView().findViewWithTag("ox:window:v2"));
        }
    }
    @Test public void videoCommands(){
        try(org.robolectric.android.controller.ActivityController<Library> c=Robolectric.buildActivity(Library.class).setup()){
            Library a=c.get();
            a.begin(Arrays.asList(new Streams.Entry("A","https://example.org/a.mp4",""),new Streams.Entry("B","https://example.org/b.mp4","")),0);
            assertNotNull(a.playback);assertEquals(0,a.playback.index);
            a.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_CHANNEL_UP));
            assertEquals(1,a.playback.index);
            a.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_CHANNEL_UP));
            assertEquals(0,a.playback.index);
            a.onBackPressed();assertNull(a.playback);assertEquals(View.VISIBLE,a.scroll.getVisibility());
        }
    }
    @Test public void playlists()throws Exception{
        String m="#EXTM3U\n#EXTINF:-1 group-title=\"Cinéma, action\",La chaîne\nstream/a.m3u8\nstream/a.m3u8\nhttp://example.org/no\nfile:///private\n";
        ArrayList<Streams.Entry> list=Streams.parse(new ByteArrayInputStream(m.getBytes("UTF-8")),"https://example.org/path/list.m3u");
        assertEquals(1,list.size());assertEquals("La chaîne",list.get(0).title);
        assertEquals("Cinéma, action",list.get(0).group);
        assertEquals("https://example.org/path/stream/a.m3u8",list.get(0).url);
        assertTrue(list.get(0).matches("chaine"));
        assertFalse(Streams.allowed("https://foo:pass@example.org/"));assertFalse(Streams.allowed("javascript:test"));
        assertEquals("1:01:01",Streams.time(3661000));
        m="#EXTM3U\n#EXT-X-TARGETDURATION:10\n#EXTINF:5,\nseg.ts\n";
        list=Streams.parse(new ByteArrayInputStream(m.getBytes("UTF-8")),"https://example.org/live/index.m3u8");
        assertEquals("https://example.org/live/index.m3u8",list.get(0).url);
    }
    @Test public void vidaraValidation()throws Exception{
        String origin="s13-s501690.s1q2105.com";
        assertTrue(DirectNetwork.allowed("vidara",new java.net.URI("https://vidara.to/e/abc12345"),false));
        assertFalse(DirectNetwork.allowed("vidara",new java.net.URI("https://vidara.to/e/abc12345?test"),false));
        assertFalse(DirectNetwork.allowed("vidara",new java.net.URI("https://vidara.to.invalid/e/abc12345"),false));
        assertTrue(MovieDataSource.accepts(origin,"https://"+origin+"/hls/seg1.js"));
        assertTrue(MovieDataSource.accepts(origin,"https://"+origin+"/hls/playlist.m3u8"));
        assertFalse(MovieDataSource.accepts(origin,"https://"+origin+"/analytics.js"));
        assertFalse(MovieDataSource.accepts(origin,"https://s1-s501740.97bf1.com/hls/seg1.js"));
        assertFalse(MovieDataSource.accepts("u1.vidzy.org","https://u1.vidzy.org/hls/video.js"));
        assertFalse(MovieDataSource.accepts(origin,"https://"+origin+"/hls/%2e%2e/app.js"));
        byte[] bytes=new byte[376]; bytes[0]=0x47;
        assertFalse(DirectNetwork.validProbe("/test.js",bytes));
        bytes[188]=0x47;
        assertTrue(DirectNetwork.validProbe("/test.js",bytes));
        assertFalse(DirectNetwork.validProbe("/test.js",new byte[188]));
    }
    @Test public void movieHostBounds()throws Exception{
        String base="https://strm2.uqload.vc/hls2/01/01234/test,l,n,h,.urlset/";
        String list=base+"master.m3u8?test=1";
        assertTrue(DirectNetwork.playable(list));
        assertTrue(DirectNetwork.allowed("moon",new java.net.URI("https://uqload.vc/embed-aabbcc1122.html"),false));
        assertFalse(DirectNetwork.allowed("moon",new java.net.URI("https://uqload.vc.invalid/embed-aabbcc1122.html"),false));
        assertFalse(DirectNetwork.playable("https://strm2.uqload.vc.invalid/master.m3u8"));
        assertTrue(DirectNetwork.allowed("embed",new java.net.URI("https://vidara.to/embed-test12.html"),false));
        assertFalse(DirectNetwork.allowed("embed",new java.net.URI("https://vidara.to.invalid/embed-test12.html"),false));
        assertTrue(DirectNetwork.playable("https://cdn.vidara.to/direct/test.mp4"));
        byte[] mp4=new byte[376];assertFalse(DirectNetwork.validProbe("/test.mp4",mp4));
        System.arraycopy(new byte[]{102,116,121,112},0,mp4,4,4);assertTrue(DirectNetwork.validProbe("/test.mp4",mp4));
        assertFalse(DirectNetwork.validProbe("/test.ts",mp4));
        String value=new String(MoonBridge.extract("var source = {sources: [{file:\""+list+"\"}]};"),"UTF-8");
        assertEquals(list,value);
    }

    @Test public void metadataAndRedirectBoundaries()throws Exception{
        String relay="https://trakx.lol/voe1/newPlayer.php?id=00000000-0000-0000-0000-000000000000";
        assertTrue(DirectNetwork.allowed("relay",new java.net.URI(relay),false));
        assertFalse(DirectNetwork.allowed("relay",new java.net.URI(relay+"&p=1"),false));
        assertFalse(DirectNetwork.allowed("relay",new java.net.URI(relay),true));
        assertFalse(DirectNetwork.allowed("relay",new java.net.URI(relay.replace(".lol",".lol.invalid")),false));
        assertFalse(DirectNetwork.allowed("embed",new java.net.URI(relay),false));
        assertTrue(DirectNetwork.allowed("embed",new java.net.URI("https://vidfast.pro/tv/12345/1/5"),false));
        assertTrue(DirectNetwork.allowed("streamup",new java.net.URI("https://strmup.to/v/abcdef"),false));
        assertFalse(DirectNetwork.allowed("streamup",new java.net.URI("https://strmup.to/ajax/stream"),false));
        assertTrue(DirectNetwork.allowed("dailymotion",new java.net.URI("https://www.dailymotion.com/player/metadata/video/x12345"),false));
        assertFalse(DirectNetwork.allowed("dailymotion",new java.net.URI("https://www.dailymotion.com/player/metadata/video/x12345?p=1"),false));
        assertTrue(DirectNetwork.playable("https://cdn.dmcdn.net/title.mp4"));
        assertFalse(DirectNetwork.playable("https://cdn.dmcdn.net.invalid/title.mp4"));
    }
    @Test public void streamingCatalogsStayOnTheirOwnHosts() throws Exception {
        assertTrue(DirectNetwork.allowed("zo",new java.net.URI("https://streamzo.fr/api/web/suggest?q=Breaking%20Bad"),false));
        assertTrue(DirectNetwork.allowed("zo",new java.net.URI("https://streamzo.fr/series/fallout-2024"),false));
        assertFalse(DirectNetwork.allowed("zo",new java.net.URI("https://streamzo.fr/series/fallout-2024"),true));
        assertFalse(DirectNetwork.allowed("zo",new java.net.URI("https://streamzo.fr/api/web/suggest?q=Lupin&url=x"),false));
        assertTrue(DirectNetwork.allowed("webflix",new java.net.URI("https://webflix.art/api/search?q=Dune&page=1&limit=10"),false));
        assertTrue(DirectNetwork.allowed("webflix",new java.net.URI("https://webflix.art/api/movies?slug=titanic"),false));
        assertFalse(DirectNetwork.allowed("webflix",new java.net.URI("https://webflix.art/api/fastflux?type=movie&tmdb_id=13"),false));
        assertFalse(DirectNetwork.allowed("webflix",new java.net.URI("https://webflix.art.example/api/movies?slug=titanic"),false));
        assertTrue(DirectNetwork.allowed("moon",new java.net.URI("https://uqload.is/embed-abcdef12345.html"),false));
        assertFalse(DirectNetwork.allowed("moon",new java.net.URI("https://uqload.is/movie.mp4"),false));
    }
    @Test public void beerusHasDedicatedSeason() throws Exception {
        assertTrue(DirectNetwork.allowed("sama",new java.net.URI("https://anime-sama.tv/catalogue/dragon-ball-super/saison1hs/vostfr/"),false));
        assertFalse(DirectNetwork.allowed("sama",new java.net.URI("https://anime-sama.tv/catalogue/dragon-ball-super/saison1hs/vf/"),false));
        assertFalse(DirectNetwork.allowed("sama",new java.net.URI("https://anime-sama.tv/catalogue/naruto/saison1hs/vostfr/"),false));
    }
}
