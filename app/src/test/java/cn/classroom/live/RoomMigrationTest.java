package cn.classroom.live;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk={34,36})
public class RoomMigrationTest {
    @Before public void reset(){RuntimeEnvironment.getApplication().getSharedPreferences("classrooms",0).edit().clear().commit();}
    @Test public void packagedCatalogueHasCorrectNamesAndAllCameras() throws Exception {
        TreeMap<String,List<Integer>> rooms=new RoomRepository().load(RuntimeEnvironment.getApplication().getAssets());
        assertEquals(262,rooms.size());assertEquals(537,rooms.values().stream().mapToInt(List::size).sum());assertFalse(rooms.containsKey("wxw2409"));assertFalse(rooms.containsKey("wxw2510"));assertEquals(Arrays.asList(1093,1094),rooms.get("wx2409"));assertEquals(Arrays.asList(1135,1136),rooms.get("wx2510"));
    }
    @Test public void savedFavoritesAndRestoredAliasKeepSelection(){
        SharedPreferences prefs=RuntimeEnvironment.getApplication().getSharedPreferences("classrooms",0);prefs.edit().putString("lastRoom","wxw2510").putStringSet("favorites",new HashSet<>(Arrays.asList("wxw2510","wx2510","wxw2409"))).commit();
        Bundle saved=new Bundle();saved.putString("room","wxw2510");saved.putInt("camera",0);
        try(ActivityController<StartupCompatibilityTest.TestMainActivity> c=Robolectric.buildActivity(StartupCompatibilityTest.TestMainActivity.class).create(saved)){
            assertEquals("wx2510",prefs.getString("lastRoom",""));assertEquals(new HashSet<>(Arrays.asList("wx2510","wx2409")),prefs.getStringSet("favorites",Collections.emptySet()));
            ViewGroup content=c.get().findViewById(android.R.id.content);Button camera=content.findViewWithTag("quick-camera");assertEquals("机位 2/2",camera.getText().toString());
        }
    }
}
