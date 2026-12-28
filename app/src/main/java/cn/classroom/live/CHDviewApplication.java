package cn.classroom.live;
public final class CHDviewApplication extends android.app.Application {
    @Override public void onCreate(){super.onCreate();ThemeMode.restore(this);CrashReports.install(this);}
}
