package cn.classroom.live;
import android.graphics.*;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import java.io.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w412dp-h900dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class GlassRenderTest {
    @After public void reset(){ThemeMode.setNight(RuntimeEnvironment.getApplication(),false);}
    @Test public void lightAndDarkGlassDrawAndPrimaryTextHasContrast() throws Exception {
        for(boolean night:new boolean[]{false,true}){
            ThemeMode.setNight(RuntimeEnvironment.getApplication(),night);
            RuntimeEnvironment.getApplication().getSharedPreferences("classrooms",0).edit().putString("lastRoom","wx2409").commit();
            try(ActivityController<StartupCompatibilityTest.TestMainActivity> c=Robolectric.buildActivity(StartupCompatibilityTest.TestMainActivity.class).create()){
                MainActivity a=c.get();View root=((ViewGroup)a.findViewById(android.R.id.content)).getChildAt(0);
                for(int i=0;i<3;i++){root.measure(View.MeasureSpec.makeMeasureSpec(412,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(900,View.MeasureSpec.EXACTLY));root.layout(0,0,412,900);Shadows.shadowOf(Looper.getMainLooper()).idle();}
                assertNotNull(root.findViewWithTag("glass-controls"));assertEquals(night?Color.parseColor("#151515"):Color.WHITE,a.getResources().getColor(R.color.app_on_primary));
                Bitmap bitmap=Bitmap.createBitmap(412,900,Bitmap.Config.ARGB_8888);root.draw(new Canvas(bitmap));
                File file=new File("build/glass-preview-"+(night?"night":"day")+".png");file.getParentFile().mkdirs();try(FileOutputStream out=new FileOutputStream(file)){bitmap.compress(Bitmap.CompressFormat.PNG,100,out);}bitmap.recycle();assertTrue(file.length()>1000);
            }
        }
    }
}
