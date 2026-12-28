package fr.ox.v2;
import java.io.*;
import java.net.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public final class M6LiveTest {
    @Test public void onlyNationalM6(){
        assertTrue(M6Live.matches(new LiveGuide.Station("FR","M6","FR/m6",6,"TNT")));
        assertFalse(M6Live.matches(new LiveGuide.Station("FR","M6 Music","FR/m6music",0,"Musique")));
        assertFalse(M6Live.matches(new LiveGuide.Station("FR","6ter","FR/6ter",22,"TNT")));
    }
    @Test public void shortLocalDiagnostics(){
        M6Live m=new M6Live();
        m.record(0,M6Live.error(new IOException("Erreur",new IOException("Réponse 403"))));
        m.reduced=true;
        m.record(1,M6Live.error(new UnknownHostException("ne-pas-afficher")));
        m.record(2,M6Live.error(new SocketTimeoutException()));
        assertEquals("1 · HTTP 403    /    2 SD · DNS    /    3 SD · délai",m.summary());
        m.reset();assertEquals("",m.summary());assertFalse(m.reduced);
    }
}
