package cn.classroom.live;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.app.Dialog;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="sw800dp-w1280dp-h800dp-land")
public class StartupCompatibilityTest {
    // Existing layout tests isolate the already-tested version gate from networking.
    public static class TestMainActivity extends MainActivity {
        @Override protected void checkStartupUpdates(Runnable ready){ready.run();}
    }
    @Before public void noRemoteCalls(){
        Context c=RuntimeEnvironment.getApplication();
        c.getSharedPreferences("classrooms",0).edit().clear().commit();
        c.getSharedPreferences("updates",0).edit().putLong("last_success",System.currentTimeMillis()).commit();
    }
    @Test public void tabletLandscapeCanCreateMainScreen(){
        try(ActivityController<TestMainActivity> controller=Robolectric.buildActivity(TestMainActivity.class)){
            MainActivity activity=controller.create().get();assertMainScreen(activity);
        }
    }
    @Test @Config(qualifiers="sw800dp-w800dp-h1280dp-port") public void tabletPortraitCanCreateMainScreen(){
        try(ActivityController<TestMainActivity> controller=Robolectric.buildActivity(TestMainActivity.class)){
            MainActivity activity=controller.create().get();assertMainScreen(activity);
        }
    }
    @Test @Config(qualifiers="sw360dp-w360dp-h800dp-port") public void phoneStillStarts(){
        try(ActivityController<TestMainActivity> controller=Robolectric.buildActivity(TestMainActivity.class)){
            MainActivity activity=controller.create().get();assertMainScreen(activity);
        }
    }
    private void assertMainScreen(MainActivity activity){
        ViewGroup content=activity.findViewById(android.R.id.content);
        assertNotNull("Normal UI must initialize rather than show recovery UI: "+CrashReports.read(),findButton(content,"选择 / 切换教室"));
    }
    private Button findButton(View view,String label){
        if(view instanceof Button&&label.contentEquals(((Button)view).getText()))return (Button)view;
        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++){Button found=findButton(group.getChildAt(i),label);if(found!=null)return found;}}return null;
    }
    private void layout(MainActivity a,int w,int h){
        ViewGroup content=a.findViewById(android.R.id.content);View root=content.getChildAt(0);float density=a.getResources().getDisplayMetrics().density;
        int width=Math.round(w*density),height=Math.round(h*density);root.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));root.layout(0,0,width,height);Shadows.shadowOf(Looper.getMainLooper()).idle();
    }
    @Test public void fullscreenCanEnterAndExitWithoutRecursion(){
        try(ActivityController<TestMainActivity> c=Robolectric.buildActivity(TestMainActivity.class)){
            MainActivity a=c.create().get();assertMainScreen(a);layout(a,1280,800);
            ViewGroup content=a.findViewById(android.R.id.content);View header=content.findViewWithTag("main-header");assertEquals(View.VISIBLE,header.getVisibility());
            findButton(content,"全屏观看").performClick();assertEquals(View.GONE,header.getVisibility());
            findButton(content,"全屏观看").performClick();assertEquals(View.VISIBLE,header.getVisibility());
        }
    }
    @Test public void resizingToSplitScreenKeepsControlsVisible(){
        try(ActivityController<TestMainActivity> c=Robolectric.buildActivity(TestMainActivity.class)){
            MainActivity a=c.create().get();assertMainScreen(a);ViewGroup content=a.findViewById(android.R.id.content);
            layout(a,1280,800);LinearLayout host=content.findViewWithTag("responsive-content");assertEquals(LinearLayout.HORIZONTAL,host.getOrientation());
            layout(a,620,800);assertEquals(LinearLayout.VERTICAL,host.getOrientation());assertEquals(View.VISIBLE,content.findViewWithTag("main-header").getVisibility());
        }
    }
    @Test public void chooserCanOpenOnTablet(){
        try(ActivityController<TestMainActivity> c=Robolectric.buildActivity(TestMainActivity.class)){
            MainActivity a=c.create().start().resume().visible().get();assertMainScreen(a);layout(a,1280,800);
            findButton(a.findViewById(android.R.id.content),"选择 / 切换教室").performClick();Dialog dialog=ShadowDialog.getLatestDialog();assertNotNull(dialog);assertTrue(dialog.isShowing());dialog.dismiss();
        }
    }
    @Test public void roomListScrollsBothWaysWithoutCollapsingSheet(){
        try(ActivityController<TestMainActivity> c=Robolectric.buildActivity(TestMainActivity.class)){
            MainActivity a=c.create().start().resume().visible().get();layout(a,1280,800);
            findButton(a.findViewById(android.R.id.content),"选择 / 切换教室").performClick();Shadows.shadowOf(Looper.getMainLooper()).idle();Dialog dialog=ShadowDialog.getLatestDialog();
            View bottom=dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            com.google.android.material.bottomsheet.BottomSheetBehavior<View> behavior=com.google.android.material.bottomsheet.BottomSheetBehavior.from(bottom);
            assertFalse("sheet must not be draggable",behavior.isDraggable());
            android.widget.ListView list=bottom.findViewWithTag("room-list");assertFalse(list.isNestedScrollingEnabled());
            View decor=dialog.getWindow().getDecorView();decor.measure(View.MeasureSpec.makeMeasureSpec(800,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1200,View.MeasureSpec.EXACTLY));decor.layout(0,0,800,1200);
            list.setSelection(30);list.layout(0,0,700,500);int before=list.getFirstVisiblePosition();list.scrollListBy(300);int after=list.getFirstVisiblePosition();assertTrue(after>before);
            list.scrollListBy(-300);assertTrue(list.getFirstVisiblePosition()<after);assertTrue(dialog.isShowing());assertEquals(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED,behavior.getState());
            findButton(bottom,"完成").performClick();assertFalse(dialog.isShowing());
        }
    }
    @Test public void rotationDoesNotEnterFullscreen(){
        try(ActivityController<TestMainActivity> c=Robolectric.buildActivity(TestMainActivity.class)){
            MainActivity a=c.create().get();assertMainScreen(a);layout(a,1280,800);
            Configuration portrait=new Configuration(a.getResources().getConfiguration());portrait.orientation=Configuration.ORIENTATION_PORTRAIT;portrait.screenWidthDp=800;portrait.screenHeightDp=1280;
            a.onConfigurationChanged(portrait);layout(a,800,1280);
            assertEquals(View.VISIBLE,a.findViewById(android.R.id.content).findViewWithTag("main-header").getVisibility());assertMainScreen(a);
        }
    }
    @Test public void recreationRestoresFullscreenWithoutCallbackLoop(){
        Bundle saved=new Bundle();
        try(ActivityController<TestMainActivity> c=Robolectric.buildActivity(TestMainActivity.class)){
            MainActivity a=c.create().get();assertMainScreen(a);layout(a,1280,800);findButton(a.findViewById(android.R.id.content),"全屏观看").performClick();c.saveInstanceState(saved);
        }
        try(ActivityController<TestMainActivity> c=Robolectric.buildActivity(TestMainActivity.class)){
            MainActivity a=c.create(saved).get();assertMainScreen(a);layout(a,1280,800);View header=a.findViewById(android.R.id.content).findViewWithTag("main-header");assertEquals(View.GONE,header.getVisibility());
            findButton(a.findViewById(android.R.id.content),"全屏观看").performClick();assertEquals(View.VISIBLE,header.getVisibility());
        }
    }
    @Test public void fpsIsSmallAndAnchoredTopLeftInBothModes(){
        try(ActivityController<TestMainActivity> c=Robolectric.buildActivity(TestMainActivity.class)){
            MainActivity a=c.create().get();layout(a,1280,800);ViewGroup content=a.findViewById(android.R.id.content);
            android.widget.TextView fps=content.findViewWithTag("video-fps");assertNotNull(fps);assertEquals("FPS --",fps.getText().toString());
            assertEquals(12f,fps.getTextSize()/a.getResources().getDisplayMetrics().scaledDensity,.01f);
            android.widget.FrameLayout.LayoutParams params=(android.widget.FrameLayout.LayoutParams)fps.getLayoutParams();assertTrue((params.gravity&android.view.Gravity.TOP)==android.view.Gravity.TOP);
            findButton(content,"全屏观看").performClick();assertEquals(View.VISIBLE,fps.getVisibility());assertEquals(1f,fps.getScaleX(),0);
        }
    }
    @Test public void fullscreenMuteAndExitWorkWithoutReturningToControls(){
        try(ActivityController<TestMainActivity> c=Robolectric.buildActivity(TestMainActivity.class)){
            MainActivity a=c.create().get();layout(a,1280,800);ViewGroup content=a.findViewById(android.R.id.content);View shortcuts=content.findViewWithTag("fullscreen-shortcuts");assertEquals(View.GONE,shortcuts.getVisibility());
            findButton(content,"全屏观看").performClick();android.widget.Button mute=content.findViewWithTag("quick-mute");mute.performClick();assertEquals("开启声音",mute.getText().toString());assertEquals("开启声音",((android.widget.Button)content.findViewWithTag("main-mute")).getText().toString());
            content.findViewWithTag("quick-exit").performClick();assertEquals(View.VISIBLE,content.findViewWithTag("main-header").getVisibility());assertEquals(View.GONE,shortcuts.getVisibility());
        }
    }
    @Test public void cameraCanSwitchWhileRemainingFullscreen(){
        RuntimeEnvironment.getApplication().getSharedPreferences("classrooms",0).edit().putString("lastRoom","wh1101").commit();
        try(ActivityController<TestMainActivity> c=Robolectric.buildActivity(TestMainActivity.class)){
            MainActivity a=c.create().get();layout(a,1280,800);ViewGroup content=a.findViewById(android.R.id.content);findButton(content,"全屏观看").performClick();
            android.widget.Button camera=content.findViewWithTag("quick-camera");assertEquals("机位 1/2",camera.getText().toString());camera.performClick();
            androidx.appcompat.app.AlertDialog dialog=(androidx.appcompat.app.AlertDialog)ShadowDialog.getLatestDialog();assertNotNull(dialog);assertTrue(dialog.isShowing());
            dialog.getListView().performItemClick(null,1,1);assertEquals("机位 2/2",camera.getText().toString());assertEquals(View.GONE,content.findViewWithTag("main-header").getVisibility());
        }
    }
}
