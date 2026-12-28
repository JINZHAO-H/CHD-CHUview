package cn.classroom.live;

import android.content.Context;
import android.os.Build;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** A small local-only report survives a startup failure and can be copied by the user. */
final class CrashReports {
    private static File report;
    static void install(Context context){
        report=new File(context.getFilesDir(),"last-crash.txt");
        Thread.UncaughtExceptionHandler previous=Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread,error)->{
            record(error);
            if(previous!=null)previous.uncaughtException(thread,error);
            else {android.os.Process.killProcess(android.os.Process.myPid());System.exit(10);}
        });
    }
    static synchronized void record(Throwable error){
        if(report==null)return;
        try(PrintWriter out=new PrintWriter(new OutputStreamWriter(new FileOutputStream(report),StandardCharsets.UTF_8))){
            out.println("CHDview "+BuildConfig.VERSION_NAME+" · Neo");out.println("Android SDK "+Build.VERSION.SDK_INT+" · "+Build.MANUFACTURER+" "+Build.MODEL);
            error.printStackTrace(out);
        }catch(Exception ignored){}
    }
    static String read(){
        if(report==null||!report.isFile())return "暂无异常记录。";
        try(FileInputStream in=new FileInputStream(report);ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
            byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){bytes.write(buf,0,n);if(bytes.size()>128*1024)break;}return bytes.toString("UTF-8");
        }catch(Exception e){return "暂时无法读取异常记录。";}
    }
}
