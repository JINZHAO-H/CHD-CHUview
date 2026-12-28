package cn.classroom.live;
import android.app.Activity;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={34,36})
@androidx.media3.common.util.UnstableApi
public class PlaybackOverlayTest {
    private ZoomPlayerView player;
    private PlaybackOverlay setup(Activity a){
        a.setTheme(R.style.AppTheme);player=(ZoomPlayerView)a.getLayoutInflater().inflate(R.layout.player_surface,null);a.setContentView(player);
        PlaybackOverlay overlay=new PlaybackOverlay(a,player,new PlaybackOverlay.Actions(){public void camera(){}public void mute(){}public void exit(){}});
        layout();return overlay;
    }
    private void layout(){player.measure(View.MeasureSpec.makeMeasureSpec(1000,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(600,View.MeasureSpec.EXACTLY));player.layout(0,0,1000,600);}
    private void event(long time,int action,float... coords){
        int n=coords.length/2;MotionEvent.PointerProperties[] p=new MotionEvent.PointerProperties[n];MotionEvent.PointerCoords[] c=new MotionEvent.PointerCoords[n];
        for(int i=0;i<n;i++){p[i]=new MotionEvent.PointerProperties();p[i].id=i;p[i].toolType=MotionEvent.TOOL_TYPE_FINGER;c[i]=new MotionEvent.PointerCoords();c[i].x=coords[i*2];c[i].y=coords[i*2+1];c[i].pressure=1;c[i].size=1;}
        MotionEvent e=MotionEvent.obtain(100,time,action,n,p,c,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);player.dispatchTouchEvent(e);e.recycle();
    }
    @Test public void pinchUpdatesScaleThenToolbarResetRestoresImage(){
        try(ActivityController<Activity> c=Robolectric.buildActivity(Activity.class).setup()){
            PlaybackOverlay overlay=setup(c.get());overlay.setFullscreen(true);player.setZoomEnabled(true);player.showController();
            event(100,MotionEvent.ACTION_DOWN,400,300);event(120,MotionEvent.ACTION_POINTER_DOWN|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),400,300,600,300);
            for(int i=1;i<=5;i++)event(120+i*30,MotionEvent.ACTION_MOVE,400-i*40,300,600+i*40,300);
            event(300,MotionEvent.ACTION_POINTER_UP|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),200,300,800,300);event(320,MotionEvent.ACTION_UP,200,300);
            assertTrue(player.zoomScale()>1);Button reset=overlay.findViewWithTag("quick-reset");assertTrue(reset.isEnabled());assertFalse(reset.getText().toString().startsWith("1.0"));
            TextView fps=overlay.findViewWithTag("video-fps");overlay.setFrameRate("FPS 24.8");assertEquals(1f,fps.getScaleX(),0);assertEquals("FPS 24.8",fps.getText().toString());
            player.showController();layout();int[] where=new int[2],origin=new int[2];reset.getLocationOnScreen(where);player.getLocationOnScreen(origin);
            float x=where[0]-origin[0]+reset.getWidth()/2f,y=where[1]-origin[1]+reset.getHeight()/2f;
            event(800,MotionEvent.ACTION_DOWN,x,y);event(850,MotionEvent.ACTION_UP,x,y);Shadows.shadowOf(Looper.getMainLooper()).idle();
            assertEquals(1,player.zoomScale(),0);assertEquals("1.0× 复位",reset.getText().toString());
        }
    }
    @Test public void toolbarFollowsControllerButFpsRemainsVisible(){
        try(ActivityController<Activity> c=Robolectric.buildActivity(Activity.class).setup()){
            PlaybackOverlay overlay=setup(c.get());overlay.setFullscreen(true);player.showController();
            View shortcuts=overlay.findViewWithTag("fullscreen-shortcuts");assertEquals(View.VISIBLE,shortcuts.getVisibility());
            player.hideController();Shadows.shadowOf(Looper.getMainLooper()).idleFor(2,TimeUnit.SECONDS);assertEquals(View.GONE,shortcuts.getVisibility());assertEquals(View.VISIBLE,overlay.findViewWithTag("video-fps").getVisibility());
            player.showController();Shadows.shadowOf(Looper.getMainLooper()).idleFor(1,TimeUnit.SECONDS);assertEquals(View.VISIBLE,shortcuts.getVisibility());overlay.setFullscreen(false);assertEquals(View.GONE,shortcuts.getVisibility());
        }
    }
}
