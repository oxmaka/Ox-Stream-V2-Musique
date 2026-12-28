package fr.ox.v2;

import java.util.*;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static fr.ox.v2.AudioCatalog.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class VideoSearchTest {
    @Test public void searchRequestOnlyHasMetadataAndAHeader(){
        String key="testKeyForOfflineUnitTests0123456789";
        okhttp3.Request r=VideoSearch.request("Chant & Écho",key);
        assertEquals("youtube.googleapis.com",r.url().host());
        assertEquals("https",r.url().scheme());
        assertEquals("/youtube/v3/search",r.url().encodedPath());
        assertEquals("Chant & Écho",r.url().queryParameter("q"));
        assertTrue(r.url().queryParameter("fields").contains("channelTitle"));
        assertEquals("true",r.url().queryParameter("videoEmbeddable"));
        assertEquals("video",r.url().queryParameter("type"));
        assertFalse(r.url().toString().contains(key));
        assertEquals(key,r.header("X-Goog-Api-Key"));
        assertFalse(VideoSearch.client.followRedirects());
        assertFalse(VideoSearch.validKey("x\nheader"));
    }
    static JSONObject row(String id)throws Exception{
        return new JSONObject().put("id",new JSONObject().put("videoId",id)).put("snippet",new JSONObject()
            .put("title","Rock &amp; Soul").put("channelTitle","Nom de cha&#238;ne"));
    }
    @Test public void parseDedupAndRefuseUnknownPlayback()throws Exception{
        JSONArray items=new JSONArray().put(row("0123456789a")).put(row("0123456789a")).put(row("invalid")).put(new JSONObject()).put(row("g8LOPattxxE"));
        List<Entry> hits=VideoSearch.parse(new JSONObject().put("items",items));
        assertEquals(2,hits.size());
        Entry ref=hits.get(0);
        assertEquals("Rock & Soul",ref.name);assertEquals("Nom de chaîne",ref.note);
        assertEquals("https://i.ytimg.com/vi/0123456789a/mqdefault.jpg",ref.art);
        assertTrue(ref.links.isEmpty());assertFalse(ref.nativeAudio());assertFalse(VideoSearch.ready(ref));
        assertTrue(VideoSearch.includes(ref,MusicVideo.VIDEO));
        assertFalse(VideoSearch.includes(ref,VideoSearch.READY));
        assertTrue(VideoSearch.includes(hits.get(1),VideoSearch.READY));
        assertEquals(0,MusicVideo.match(hits.get(1)));
        assertEquals(-1,MusicVideo.match(ref));
        assertEquals(-1,MusicVideo.match(new Entry(VideoSearch.HIT,"123456789ab","Balance","Komiku","")));
        assertFalse(VideoSearch.ready(decode(encode(hits)).get(0)));
        assertEquals(0,VideoSearch.parse(new JSONObject().put("items",new JSONArray())).size());
    }
    @Test public void fallbackRespectsOrderingAndNeverReplacesAudio()throws Exception{
        Entry artist=new Entry(ARTIST,"123","Un artiste","","");
        Entry song=new Entry(SONG,"0123456789a","Rock & Soul","Artiste  ·  3:31","");
        Entry audio=MusicShelf.get(RuntimeEnvironment.getApplication()).tracks.get(0);
        List<Entry> catalog=Arrays.asList(artist,song,song,audio,MusicVideo.clip(0));
        List<Entry> list=VideoSearch.merge(catalog,Collections.emptyList());
        assertEquals(4,list.size());assertSame(artist,list.get(0));assertSame(audio,list.get(3));
        assertTrue(VideoSearch.ready(audio));
        Entry ref=list.get(1);assertEquals(VideoSearch.REF,ref.type);assertFalse(VideoSearch.ready(ref));
        assertEquals("Artiste",ref.note);
        JSONObject details=new JSONObject().put("provider_name","YouTube").put("type","video")
            .put("title","Titre YouTube").put("author_name","Chaîne").put("html","ignored");
        Entry real=VideoSearch.metadata(ref.id,details);
        assertEquals("Titre YouTube",real.name);assertEquals("Chaîne",real.note);
        assertTrue(real.links.isEmpty());assertFalse(real.nativeAudio());
        try{VideoSearch.metadata("not-a-video-id",details);fail();}catch(JSONException expected){}
        try{VideoSearch.metadata(ref.id,details.put("type","photo"));fail();}catch(JSONException expected){}
        List<Entry> hits=VideoSearch.parse(new JSONObject().put("items",new JSONArray().put(row("g8LOPattxxE")).put(row(song.id))));
        list=VideoSearch.merge(catalog,hits);
        assertEquals(4,list.size());assertSame(hits.get(0),list.get(1));assertSame(hits.get(1),list.get(2));
    }
}
