package cn.classroom.live;

import android.content.res.Configuration;
import android.view.*;
import android.widget.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={34,36},qualifiers="sw800dp-w1280dp-h800dp-land")
public class StartupUpdateGateTest {
    private static UpdateController.VersionSource source;
    private static int reads;
    private static UpdateController updates;
    static final class DirectWorker extends AbstractExecutorService {
        boolean closed;
        public void shutdown(){closed=true;}public List<Runnable> shutdownNow(){closed=true;return Collections.emptyList();}
        public boolean isShutdown(){return closed;}public boolean isTerminated(){return closed;}public boolean awaitTermination(long n,TimeUnit u){return closed;}
        public void execute(Runnable task){if(closed)throw new RejectedExecutionException();task.run();}
    }
    public static class GateActivity extends MainActivity {
        @Override protected UpdateController createUpdateController(){
            updates=new UpdateController(this,()->{reads++;return source.load();},new DirectWorker());return updates;
        }
    }
    private static UpdateInfo feed(long code) throws Exception {
        return new UpdateInfo(new JSONObject().put("versionCode",code).put("versionName","test-"+code).put("downloadUrl","https://example.com/update.apk").put("sha256","a".repeat(64)));
    }
    @Before public void reset(){reads=0;source=()->feed(BuildConfig.VERSION_CODE);RuntimeEnvironment.getApplication().getSharedPreferences("classrooms",0).edit().clear().commit();}
    private static Button button(View v,String label){
        if(v instanceof Button&&label.contentEquals(((Button)v).getText()))return (Button)v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){Button b=button(g.getChildAt(i),label);if(b!=null)return b;}}return null;
    }
    private void assertBlocked(GateActivity a){assertTrue(updates.isBlocking());assertNotNull(a.findViewById(android.R.id.content).findViewWithTag("update-gate"));assertNull(button(a.findViewById(android.R.id.content),"选择 / 切换教室"));}
    @Test public void currentVersionEntersActualMainUi(){
        try(ActivityController<GateActivity> c=Robolectric.buildActivity(GateActivity.class)){
            GateActivity a=c.create().get();assertFalse(updates.isBlocking());assertNotNull(button(a.findViewById(android.R.id.content),"选择 / 切换教室"));assertEquals(1,reads);
        }
    }
    @Test public void olderPublishedVersionDoesNotDemandDowngrade(){
        source=()->feed(BuildConfig.VERSION_CODE-1);
        try(ActivityController<GateActivity> c=Robolectric.buildActivity(GateActivity.class)){GateActivity a=c.create().get();assertFalse(updates.isBlocking());assertNotNull(button(a.findViewById(android.R.id.content),"选择 / 切换教室"));}
    }
    @Test public void newerVersionBlocksBeforeClassroomUiAndCannotBeSkipped(){
        source=()->feed(BuildConfig.VERSION_CODE+1);
        try(ActivityController<GateActivity> c=Robolectric.buildActivity(GateActivity.class)){
            GateActivity a=c.create().start().resume().get();assertBlocked(a);assertNotNull(button(a.findViewById(android.R.id.content),"下载并安装更新"));assertNull(button(a.findViewById(android.R.id.content),"稍后再说"));
            Configuration changed=new Configuration(a.getResources().getConfiguration());changed.orientation=Configuration.ORIENTATION_PORTRAIT;a.onConfigurationChanged(changed);assertBlocked(a);
        }
    }
    @Test public void lastSuccessDoesNotSkipNextLaunchCheck(){
        RuntimeEnvironment.getApplication().getSharedPreferences("updates",0).edit().putLong("last_success",System.currentTimeMillis()).commit();
        source=()->feed(BuildConfig.VERSION_CODE+1);
        for(int i=0;i<2;i++)try(ActivityController<GateActivity> c=Robolectric.buildActivity(GateActivity.class)){assertBlocked(c.create().get());}
        assertEquals(2,reads);
    }
    @Test public void offlineCannotEnterButRetryCanRecover(){
        source=()->{throw new IOException("offline");};
        try(ActivityController<GateActivity> c=Robolectric.buildActivity(GateActivity.class)){
            GateActivity a=c.create().get();assertBlocked(a);source=()->feed(BuildConfig.VERSION_CODE);
            button(a.findViewById(android.R.id.content),"重新检查").performClick();assertFalse(updates.isBlocking());assertNotNull(button(a.findViewById(android.R.id.content),"选择 / 切换教室"));
        }
    }
    @Test public void malformedDownloadDoesNotUnlockGate(){
        source=()->new UpdateInfo(new JSONObject().put("versionCode",BuildConfig.VERSION_CODE+1).put("versionName","next"));
        try(ActivityController<GateActivity> c=Robolectric.buildActivity(GateActivity.class)){
            GateActivity a=c.create().get();button(a.findViewById(android.R.id.content),"下载并安装更新").performClick();assertBlocked(a);
        }
    }
    @Test public void newerUnsupportedAndroidStillBlocksAndOffersExit(){
        source=()->new UpdateInfo(new JSONObject().put("versionCode",BuildConfig.VERSION_CODE+1).put("versionName","next").put("minSdk",99));
        try(ActivityController<GateActivity> c=Robolectric.buildActivity(GateActivity.class)){
            GateActivity a=c.create().get();assertBlocked(a);assertNull(button(a.findViewById(android.R.id.content),"下载并安装更新"));button(a.findViewById(android.R.id.content),"退出应用").performClick();assertTrue(a.isFinishing());
        }
    }
}
