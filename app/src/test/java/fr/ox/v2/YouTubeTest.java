package fr.ox.v2;

import android.content.Intent;
import android.view.KeyEvent;
import android.widget.ListView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={25,35})
public class YouTubeTest {
    @Test public void independentEntry(){
        try(ActivityController<Catalog> c=Robolectric.buildActivity(Catalog.class)){
            Catalog catalog=c.create().get();
            Catalog.Controls controls=catalog.new Controls();
            controls.youtube();
            assertEquals(TvPortal.class.getName(),Shadows.shadowOf(catalog).getNextStartedActivity().getComponent().getClassName());
            controls.audio();
            assertEquals(AudioDesk.class.getName(),Shadows.shadowOf(catalog).getNextStartedActivity().getComponent().getClassName());
            catalog.finish();controls.youtube();
            assertNull(Shadows.shadowOf(catalog).getNextStartedActivity());
        }
    }
    void select(TvPortal tv,int i){
        ListView list=tv.dialog.getListView();
        assertTrue(list.performItemClick(list.getAdapter().getView(i,null,list),i,i));
    }
    @Test public void remoteMenuAndSearch(){
        try(ActivityController<TvPortal> c=Robolectric.buildActivity(TvPortal.class)){
            TvPortal tv=c.setup().get();tv.ready=true;
            tv.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MENU));
            select(tv,0);
            assertEquals(TvNavigation.SEARCH,tv.web.getUrl());
            tv.dialog.dismiss();
            tv.menu();select(tv,1);
            assertEquals(MusicVideo.VIDEOS.length,tv.dialog.getListView().getCount());
            select(tv,2);
            Intent play=Shadows.shadowOf(tv).getNextStartedActivity();
            assertEquals(MusicVideo.class.getName(),play.getComponent().getClassName());
            assertEquals(MusicVideo.VIDEOS[2][0],play.getStringExtra("clip"));
        }
    }
    @Test public void playlistBeyondNine(){
        try(ActivityController<TvPortal> c=Robolectric.buildActivity(TvPortal.class)){
            TvPortal tv=c.setup().get();
            MusicLists list=new MusicLists();list.start=MusicVideo.VIDEOS[1][0];
            for(int i=0;i<17;i++)list.add("Titre "+i,"",i==14?list.start:"unlisted0"+(10+i));
            tv.showPlaylist(list);
            assertEquals(17,tv.dialog.getListView().getCount());
            assertEquals(14,tv.dialog.getListView().getCheckedItemPosition());
            select(tv,16);
            assertNull(Shadows.shadowOf(tv).getNextStartedActivity());assertTrue(tv.dialog.isShowing());
            select(tv,14);
            Intent play=Shadows.shadowOf(tv).getNextStartedActivity();
            assertEquals(MusicVideo.class.getName(),play.getComponent().getClassName());
            assertEquals(list.start,play.getStringExtra("clip"));
        }
    }
}
