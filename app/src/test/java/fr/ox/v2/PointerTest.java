package fr.ox.v2;

import android.app.Activity;
import android.content.Intent;
import android.os.Looper;
import android.view.*;
import android.widget.FrameLayout;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35},qualifiers="w960dp-h540dp-land-mdpi")
public class PointerTest {
    ActivityController<Activity> activity;
    RemotePointer pointer;
    FrameLayout root;
    View target;
    final ArrayList<MotionEvent> taps=new ArrayList<>();
    void layout(int w,int h){
        root.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                     View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        root.layout(0,0,w,h);
    }
    @Before public void setup(){
        activity=Robolectric.buildActivity(Activity.class).setup();
        Activity a=activity.get();root=new FrameLayout(a);
        target=new View(a);target.setOnTouchListener((v,e)->{taps.add(MotionEvent.obtain(e));return true;});
        pointer=new RemotePointer(a);
        root.addView(target,new FrameLayout.LayoutParams(-1,-1));
        root.addView(pointer,new FrameLayout.LayoutParams(-1,-1));
        a.setContentView(root);layout(960,540);
    }
    @After public void close(){
        for(MotionEvent e:taps)e.recycle();
        activity.close();
    }
    void press(int key){
        assertTrue(pointer.key(new KeyEvent(KeyEvent.ACTION_DOWN,key),target));
        assertTrue(pointer.key(new KeyEvent(KeyEvent.ACTION_UP,key),target));
    }
    @Test public void okSendsSingleFingerAtCenter(){
        pointer.reset(true);
        assertTrue(taps.isEmpty());
        press(23);assertEquals(2,taps.size());
        for(int i=0;i<2;i++){
            MotionEvent t=taps.get(i);
            assertEquals(i,t.getActionMasked());
            assertEquals(MotionEvent.TOOL_TYPE_FINGER,t.getToolType(0));
            assertTrue(t.isFromSource(InputDevice.SOURCE_TOUCHSCREEN));
            assertEquals(480,t.getX(),.01f);assertEquals(270,t.getY(),.01f);
        }
        shadowOf(Looper.getMainLooper()).idleFor(1,TimeUnit.SECONDS);
        assertEquals(View.INVISIBLE,pointer.getVisibility());
    }
    @Test public void positionSurvivesResizeAndPlayRecenters(){
        press(22);press(19);press(66);
        assertTrue(taps.get(0).getX()>480);assertTrue(taps.get(0).getY()<270);
        layout(1920,1080);press(23);
        assertEquals(taps.get(0).getX()*2,taps.get(2).getX(),.1f);
        press(85);
        assertEquals(960,taps.get(4).getX(),.01f);assertEquals(540,taps.get(4).getY(),.01f);
        assertFalse(pointer.key(new KeyEvent(0,KeyEvent.KEYCODE_BACK),target));
        assertFalse(pointer.key(new KeyEvent(0,KeyEvent.KEYCODE_VOLUME_UP),target));
    }
    @Test public void holdsAndUnmatchedReleasesNeverDoubleClick(){
        pointer.key(new KeyEvent(1,23),target);
        pointer.key(new KeyEvent(0,23),target);
        for(int n=1;n<14;n++)pointer.key(new KeyEvent(10,20+n,0,23,n),target);
        assertTrue(taps.isEmpty());pointer.key(new KeyEvent(1,23),target);
        pointer.key(new KeyEvent(1,23),target);
        pointer.key(new KeyEvent(0,23),target);
        pointer.key(new KeyEvent(1,23),root);
        pointer.key(new KeyEvent(0,23),target);pointer.dismiss();pointer.key(new KeyEvent(1,23),target);
        pointer.key(new KeyEvent(0,23),target);
        pointer.key(KeyEvent.changeFlags(new KeyEvent(1,23),KeyEvent.FLAG_CANCELED),target);
        assertEquals(2,taps.size());
    }
    @Test public void honorsBoundariesAndStillAllowsTouch(){
        for(int i=0;i<170;i++){press(21);press(20);}
        press(23);assertTrue(taps.get(0).getX()>=0&&taps.get(0).getX()<5);
        assertTrue(taps.get(0).getY()<540&&taps.get(0).getY()>535);
        assertFalse(pointer.isClickable());assertFalse(pointer.isFocusable());
    }
    @Test public void playerHandlesCenterInFullScreenAndReturnsToWebView(){
        Intent i=new Intent(RuntimeEnvironment.getApplication(),WebPlayer.class)
            .putExtra("url","https://www.elahmad.ru/tv/mobiletv/example.php?id=aa").putExtra("title","Essai");
        try(ActivityController<WebPlayer> c=Robolectric.buildActivity(WebPlayer.class,i).setup()){
            WebPlayer player=c.get();
            assertNotNull(player.video);
            root=player.root;
            // Le WebView Chromium est testé sur Android par tests/remote/RemoteProof.
            player.full=new View(player);root.addView(player.full,new FrameLayout.LayoutParams(-1,-1));layout(960,540);
            assertEquals(960,player.pointer.getWidth());assertFalse(player.failed);
            player.full.setOnTouchListener((v,e)->{taps.add(MotionEvent.obtain(e));return true;});
            assertTrue(player.dispatchKeyEvent(new KeyEvent(0,23)));
            assertTrue(player.dispatchKeyEvent(new KeyEvent(1,23)));
            assertEquals(2,taps.size());assertEquals(480,taps.get(0).getX(),.01f);
            assertEquals(270,taps.get(0).getY(),.01f);
            player.onBackPressed();assertNull(player.full);assertFalse(player.isFinishing());
            player.dispatchKeyEvent(new KeyEvent(0,KeyEvent.KEYCODE_MENU));
            android.app.AlertDialog menu=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
            assertTrue(menu.isShowing());shadowOf(menu).clickOnItem(1);
            assertFalse(player.pointerEnabled);
        }
    }
}
