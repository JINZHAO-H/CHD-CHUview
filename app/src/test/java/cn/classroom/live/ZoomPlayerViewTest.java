package cn.classroom.live;
import android.app.Activity;
import android.view.*;
import androidx.media3.ui.PlayerView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={34,36})
@androidx.media3.common.util.UnstableApi
public class ZoomPlayerViewTest {
    private ZoomPlayerView setup(Activity a){
        a.setTheme(R.style.AppTheme);
        ZoomPlayerView v=(ZoomPlayerView)a.getLayoutInflater().inflate(R.layout.player_surface,null);
        a.setContentView(v);v.measure(View.MeasureSpec.makeMeasureSpec(1000,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(600,View.MeasureSpec.EXACTLY));v.layout(0,0,1000,600);v.hideController();return v;
    }
    private void event(ZoomPlayerView v,long time,int action,float... coords){
        int n=coords.length/2;MotionEvent.PointerProperties[] p=new MotionEvent.PointerProperties[n];MotionEvent.PointerCoords[] c=new MotionEvent.PointerCoords[n];
        for(int i=0;i<n;i++){p[i]=new MotionEvent.PointerProperties();p[i].id=i;p[i].toolType=MotionEvent.TOOL_TYPE_FINGER;c[i]=new MotionEvent.PointerCoords();c[i].x=coords[i*2];c[i].y=coords[i*2+1];c[i].pressure=1;c[i].size=1;}
        MotionEvent e=MotionEvent.obtain(100,time,action,n,p,c,0,0,1,1,0,0,android.view.InputDevice.SOURCE_TOUCHSCREEN,0);v.dispatchTouchEvent(e);e.recycle();
    }
    private void pinch(ZoomPlayerView v){
        event(v,100,MotionEvent.ACTION_DOWN,400,300);
        event(v,120,MotionEvent.ACTION_POINTER_DOWN|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),400,300,600,300);
        for(int i=1;i<=5;i++)event(v,120+i*30,MotionEvent.ACTION_MOVE,400-i*40,300,600+i*40,300);
        event(v,300,MotionEvent.ACTION_POINTER_UP|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),200,300,800,300);
        event(v,320,MotionEvent.ACTION_UP,200,300);
    }
    @Test public void pinchTransformsOnlyVideoAndExitResets(){
        try(ActivityController<Activity> c=Robolectric.buildActivity(Activity.class).setup()){
            ZoomPlayerView v=setup(c.get());v.setZoomEnabled(true);pinch(v);
            assertTrue("Real two-pointer events must enlarge video",v.zoomScale()>1f);
            assertEquals(1f,v.getScaleX(),0);assertEquals(v.zoomScale(),v.getVideoSurfaceView().getScaleX(),.001f);
            v.setZoomEnabled(false);assertEquals(1f,v.getVideoSurfaceView().getScaleX(),0);assertEquals(0f,v.getVideoSurfaceView().getTranslationX(),0);
        }
    }
    @Test public void normalModeDoesNotZoom(){try(ActivityController<Activity> c=Robolectric.buildActivity(Activity.class).setup()){ZoomPlayerView v=setup(c.get());pinch(v);assertEquals(1,v.zoomScale(),0);}}
    @Test public void dragPansVideoButDoesNotStealButtonClicks(){
        try(ActivityController<Activity> c=Robolectric.buildActivity(Activity.class).setup()){
            ZoomPlayerView v=setup(c.get());v.setZoomEnabled(true);pinch(v);
            event(v,800,MotionEvent.ACTION_DOWN,500,300);event(v,850,MotionEvent.ACTION_MOVE,600,300);event(v,900,MotionEvent.ACTION_UP,600,300);
            assertTrue(v.getVideoSurfaceView().getTranslationX()>0);
            android.widget.Button button=new android.widget.Button(c.get());final boolean[] clicked={false};button.setOnClickListener(w->clicked[0]=true);
            v.addView(button,new android.widget.FrameLayout.LayoutParams(120,80));button.layout(0,0,120,80);
            event(v,1500,MotionEvent.ACTION_DOWN,50,40);event(v,1550,MotionEvent.ACTION_UP,50,40);
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();assertTrue(clicked[0]);
        }
    }
    @Test public void doubleTapRestoresAndResizeResets(){
        try(ActivityController<Activity> c=Robolectric.buildActivity(Activity.class).setup()){
            ZoomPlayerView v=setup(c.get());v.setZoomEnabled(true);pinch(v);assertTrue(v.zoomScale()>1);
            event(v,800,MotionEvent.ACTION_DOWN,500,300);event(v,840,MotionEvent.ACTION_UP,500,300);event(v,920,MotionEvent.ACTION_DOWN,500,300);event(v,960,MotionEvent.ACTION_UP,500,300);
            assertEquals(1,v.zoomScale(),0);pinch(v);assertTrue(v.zoomScale()>1);v.layout(0,0,600,1000);assertEquals(1,v.zoomScale(),0);
        }
    }
}
