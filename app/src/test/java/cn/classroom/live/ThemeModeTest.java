package cn.classroom.live;
import android.content.Context;
import android.graphics.Color;
import android.view.View;
import androidx.appcompat.app.AppCompatDelegate;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk={34,36})
public class ThemeModeTest {
    public static class Screen extends MainActivity {@Override protected void checkStartupUpdates(Runnable ready){ready.run();}}
    @Before public void setup(){RuntimeEnvironment.getApplication().getSharedPreferences("classrooms",0).edit().clear().commit();}
    @After public void reset(){ThemeMode.setNight(RuntimeEnvironment.getApplication(),false);}
    @Test public void dayHasLightCanvasAndMoonSwitch(){
        ThemeMode.setNight(RuntimeEnvironment.getApplication(),false);
        try(ActivityController<Screen> c=Robolectric.buildActivity(Screen.class).create()){
            Screen a=c.get();assertFalse(ThemeMode.isNight(a));assertEquals(Color.parseColor("#E4E4E4"),a.getResources().getColor(R.color.app_canvas));
            View toggle=a.findViewById(android.R.id.content).findViewWithTag("theme-toggle");assertNotNull(toggle);assertEquals("切换到夜间模式",toggle.getContentDescription());
        }
    }
    @Test public void nightHasDarkCanvasReadableTextAndSunSwitch(){
        ThemeMode.setNight(RuntimeEnvironment.getApplication(),true);
        try(ActivityController<Screen> c=Robolectric.buildActivity(Screen.class).create()){
            Screen a=c.get();assertTrue(ThemeMode.isNight(a));assertEquals(Color.parseColor("#181818"),a.getResources().getColor(R.color.app_canvas));assertEquals(Color.parseColor("#F3F3F3"),a.getResources().getColor(R.color.app_ink));
            assertEquals("切换到白天模式",a.findViewById(android.R.id.content).findViewWithTag("theme-toggle").getContentDescription());
        }
    }
    @Test public void selectedModeIsRestoredOnNextLaunch(){Context app=RuntimeEnvironment.getApplication();ThemeMode.setNight(app,true);AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);ThemeMode.restore(app);assertEquals(AppCompatDelegate.MODE_NIGHT_YES,AppCompatDelegate.getDefaultNightMode());}
}
