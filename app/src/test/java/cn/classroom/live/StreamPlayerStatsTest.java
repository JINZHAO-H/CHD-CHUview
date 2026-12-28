package cn.classroom.live;
import android.app.Activity;
import android.os.Looper;
import androidx.media3.common.Player;
import java.util.*;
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
public class StreamPlayerStatsTest {
    @Test public void releaseStopsStatisticsTimerAndClearsLastValue(){
        try(ActivityController<Activity> activity=Robolectric.buildActivity(Activity.class).setup()){
            activity.get().setTheme(R.style.AppTheme);ZoomPlayerView view=new ZoomPlayerView(activity.get());List<String> labels=new ArrayList<>();
            StreamPlayer player=new StreamPlayer(activity.get(),view,false,new Player.Listener(){},labels::add);
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(2,TimeUnit.SECONDS);assertTrue(labels.size()>1);assertEquals("FPS --",labels.get(labels.size()-1));
            player.release();int after=labels.size();Shadows.shadowOf(Looper.getMainLooper()).idleFor(3,TimeUnit.SECONDS);assertEquals(after,labels.size());assertNull(view.getPlayer());
        }
    }
}
