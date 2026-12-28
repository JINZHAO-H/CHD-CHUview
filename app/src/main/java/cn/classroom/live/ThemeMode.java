package cn.classroom.live;
import android.content.Context;
import android.content.res.Configuration;
import androidx.appcompat.app.AppCompatDelegate;
final class ThemeMode {
    static boolean isNight(Context context){return (context.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;}
    static void restore(Context context){AppCompatDelegate.setDefaultNightMode(context.getSharedPreferences("appearance",0).getBoolean("night",false)?AppCompatDelegate.MODE_NIGHT_YES:AppCompatDelegate.MODE_NIGHT_NO);}
    static void setNight(Context context,boolean night){context.getSharedPreferences("appearance",0).edit().putBoolean("night",night).apply();AppCompatDelegate.setDefaultNightMode(night?AppCompatDelegate.MODE_NIGHT_YES:AppCompatDelegate.MODE_NIGHT_NO);}
}
