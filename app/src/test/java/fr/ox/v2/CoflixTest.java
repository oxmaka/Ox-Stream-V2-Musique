package fr.ox.v2;
import java.net.URI;
import java.util.*;
import static org.junit.Assert.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class CoflixTest {
    @Test public void domainDiscovery(){
        Set<String> names=CoflixDirectory.candidates("<a href=\"https://coflix.esq/\"></a><a href='https://coflix.esq'></a><a href='https://coflix.meme/'></a><a href='https://coflix.esq.invalid/'></a><a href='https://coflix.domains/'></a><a href='https://coflix.local/'></a>");
        assertEquals(Arrays.asList("coflix.esq","coflix.meme"),new ArrayList<>(names));
        assertTrue(CoflixDirectory.homepage("https://coflix.esq/film/a/ https://coflix.esq/serie/b/ https://coflix.esq/animes/ https://coflix.domains/","coflix.esq"));
        assertFalse(CoflixDirectory.homepage("https://coflix.esq/film/a/","coflix.esq"));
    }
    @Test public void addresses(){
        List<String> mirrors=Arrays.asList("coflix.esq","coflix.meme");
        for(String route:new String[]{"/","/films/","/episode/test-1x02-a1b2c3d4/","/film/test/","/anime/test/","/serie/test/","/?s=Anim%C3%A9","/wp-json/coflix/v1/resolve?tmdb=123&type=tv&season=1&episode=2&tid=101&anime=1","/wp-json/coflix/v1/resolve?tmdb=42&type=movie&year=2010&pid=1","/wp-json/coflix/v1/play?k=demo&i=0"})
            assertTrue(route,CoflixDirectory.permitted(URI.create("https://coflix.esq"+route),mirrors));
        for(String u:new String[]{"http://coflix.esq/","https://u@coflix.esq/","https://coflix.esq:8000/","https://coflix.esq.invalid/","https://coflix.click/","https://coflix.esq/episode/a/../b","https://coflix.esq/film/%2e/","https://coflix.esq/?s=a&x=test","https://coflix.esq/wp-admin/"})
            assertFalse(u,CoflixDirectory.permitted(URI.create(u),mirrors));
    }
    @Test public void frames(){
        for(String u:new String[]{"https://voembed.net/embed-abcdefgh1234.html","https://mfw09.org/e/0123456789ab","https://lecteurvideo.com/embed.php?id=1234"}){
            assertTrue(DirectNetwork.allowed("coframe",URI.create(u),false));
            assertFalse(DirectNetwork.allowed("coframe",URI.create(u),true));
            assertFalse(DirectNetwork.playable(u));
        }
        for(String u:new String[]{"https://voembed.net/embed-a.html","https://mfw09.org/","https://lecteurvideo.com/embed.php?id=1234&url=test"})
            assertFalse(DirectNetwork.allowed("coframe",URI.create(u),false));
    }
}
