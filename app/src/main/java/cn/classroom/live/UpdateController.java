package cn.classroom.live;

import android.app.*;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.Base64;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import androidx.core.content.FileProvider;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.button.MaterialButton;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class UpdateController {
    public static final String REPOSITORY="https://gitee.com/jin-zhaoheng/chdview";
    private static final String[] FEEDS={
        "https://gitee.com/api/v5/repos/jin-zhaoheng/chdview/contents/update.json",
        REPOSITORY+"/raw/master/update.json", REPOSITORY+"/raw/main/update.json"};
    private final Activity activity;
    private final SharedPreferences prefs;
    interface VersionSource {UpdateInfo load() throws Exception;}
    private final ExecutorService worker;
    private final VersionSource source;
    private final AtomicBoolean checking=new AtomicBoolean(), downloading=new AtomicBoolean();
    private File pending;
    private boolean awaitingPermission;
    private boolean blocking;
    private UpdateInfo required;
    private Runnable ready, onBlocked=()->{};

    public UpdateController(Activity activity){
        this(activity,null,Executors.newSingleThreadExecutor());
    }
    UpdateController(Activity activity,VersionSource source,ExecutorService worker){
        this.activity=activity; prefs=activity.getSharedPreferences("updates",Context.MODE_PRIVATE);
        this.source=source==null?this::fetch:source;this.worker=worker;
    }
    private void ui(Runnable action){activity.runOnUiThread(()->{if(!activity.isFinishing()&&!activity.isDestroyed())action.run();});}
    private void message(String text){ui(()->Toast.makeText(activity,text,Toast.LENGTH_LONG).show());}
    private PackageInfo installed() throws Exception {return activity.getPackageManager().getPackageInfo(activity.getPackageName(),PackageManager.GET_SIGNATURES);}
    @SuppressWarnings("deprecation") private static long code(PackageInfo info){return Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;}
    public void setBlockListener(Runnable action){onBlocked=action;}
    public boolean isBlocking(){return blocking;}
    public void checkAtStartup(Runnable allowed){
        ready=allowed;enterGate();check(false);
    }
    private void enterGate(){
        if(!blocking){blocking=true;onBlocked.run();}
        WindowCompat.getInsetsController(activity.getWindow(),activity.getWindow().getDecorView()).show(WindowInsetsCompat.Type.systemBars());
        activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    public void check(boolean manual){
        if(!checking.compareAndSet(false,true)){if(manual)message("正在检查更新，请稍候");return;}
        if(blocking)showChecking();else if(manual)message("正在检查更新…");
        worker.execute(()->{
            try{
                UpdateInfo info=source.load(); long current=code(installed());
                prefs.edit().putLong("last_success",System.currentTimeMillis()).apply();
                checking.set(false);
                ui(()->{
                    if(info.newerThan(current)){
                        enterGate();if(required==null||required.code!=info.code)pending=null;required=info;showRequired(null);
                    }else if(blocking){
                        required=null;pending=null;blocking=false;if(ready!=null)ready.run();
                    }else if(manual)message("当前已是最新版本");
                });
            }catch(Exception e){checking.set(false);ui(()->{
                if(blocking){if(required!=null)showRequired("检查失败，仍需完成更新。\n"+e.getMessage());else showFailure(e.getMessage());}
                else new MaterialAlertDialogBuilder(activity).setTitle("暂时无法检查更新")
                    .setMessage("请检查网络或稍后重试。\n\n"+e.getMessage()).setPositiveButton("重试",(d,w)->check(true)).setNegativeButton("关闭",null).show();
            });}
            finally{checking.set(false);}
        });
    }
    private int dp(int n){return Math.round(n*activity.getResources().getDisplayMetrics().density);}
    private LinearLayout gate(String title,String description,boolean busy){
        ScrollView scroll=new ScrollView(activity);scroll.setFillViewport(true);scroll.setBackground(GlassStyle.background(scroll));scroll.setTag("update-gate");
        LinearLayout outer=new LinearLayout(activity);outer.setGravity(Gravity.CENTER);outer.setPadding(dp(24),dp(36),dp(24),dp(36));scroll.addView(outer,new ScrollView.LayoutParams(-1,-1));
        LinearLayout panel=new LinearLayout(activity);panel.setOrientation(LinearLayout.VERTICAL);outer.addView(panel,new LinearLayout.LayoutParams(dp(400),-2));
        // Limit width on tablets, while allowing the layout to shrink in narrow windows.
        outer.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{int w=Math.min(dp(400),Math.max(1,r-l-outer.getPaddingLeft()-outer.getPaddingRight()));if(panel.getLayoutParams().width!=w){panel.getLayoutParams().width=w;panel.requestLayout();}});
        TextView brand=new TextView(activity);brand.setText("CHDview");brand.setTextSize(30);brand.setTextColor(androidx.core.content.ContextCompat.getColor(activity,R.color.app_accent));brand.setPadding(0,0,0,dp(24));panel.addView(brand);
        TextView heading=new TextView(activity);heading.setText(title);heading.setTextSize(22);heading.setTextColor(androidx.core.content.ContextCompat.getColor(activity,R.color.app_ink));heading.setTag("update-gate-title");panel.addView(heading);
        TextView body=new TextView(activity);body.setText(description);body.setTextSize(15);body.setTextColor(androidx.core.content.ContextCompat.getColor(activity,R.color.app_muted));body.setPadding(0,dp(16),0,dp(24));panel.addView(body);
        if(busy){ProgressBar progress=new ProgressBar(activity);panel.addView(progress,new LinearLayout.LayoutParams(-1,dp(48)));}
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(scroll,(v,insets)->{androidx.core.graphics.Insets i=insets.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout());v.setPadding(i.left,i.top,i.right,i.bottom);return insets;});
        activity.setContentView(scroll);androidx.core.view.ViewCompat.requestApplyInsets(scroll);return panel;
    }
    private void action(LinearLayout panel,String label,Runnable click){
        MaterialButton button=new MaterialButton(activity);button.setText(label);button.setAllCaps(false);button.setCornerRadius(dp(16));button.setMinHeight(dp(48));button.setOnClickListener(v->click.run());panel.addView(button,new LinearLayout.LayoutParams(-1,-2));
    }
    private void showChecking(){LinearLayout panel=gate("正在检查版本","确认当前版本后进入应用，请保持网络连接。",true);action(panel,"退出应用",()->activity.finish());}
    private void showFailure(String error){
        LinearLayout panel=gate("暂时无法检查版本","为确保使用最新版本，暂不能进入应用。请检查网络后重试。\n\n"+error,false);
        action(panel,"重新检查",()->check(true));action(panel,"打开发布页",this::openReleases);action(panel,"退出应用",()->activity.finish());
    }
    private void showRequired(String extra){
        if(required==null)return;
        boolean supported=Build.VERSION.SDK_INT>=required.minSdk;
        String description="当前版本："+BuildConfig.VERSION_NAME+"\n最新版本："+required.version+"\n\n"+required.notes+"\n\n必须完成更新才能进入应用。";
        if(!supported)description+="\n新版最低要求 Android API "+required.minSdk+"，此设备暂不满足要求。";
        if(extra!=null)description+="\n\n"+extra;
        LinearLayout panel=gate("需要更新至 "+required.version,description,false);
        if(supported)action(panel,pending!=null&&pending.isFile()?"继续安装更新":"下载并安装更新",()->{if(pending!=null&&pending.isFile())installPending();else download(required);});
        action(panel,"重新检查",()->check(true));action(panel,"打开发布页",this::openReleases);action(panel,"退出应用",()->activity.finish());
    }
    private UpdateInfo fetch() throws Exception {
        Exception last=null;
        for(String address:FEEDS){
            try{
                HttpURLConnection conn=open(address);
                try(InputStream in=conn.getInputStream()){
                    ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buffer=new byte[4096];int n;
                    while((n=in.read(buffer))!=-1){bytes.write(buffer,0,n);if(bytes.size()>256*1024)throw new IOException("版本信息过大");}
                    JSONObject json=new JSONObject(bytes.toString("UTF-8"));
                    if(json.has("content"))json=new JSONObject(new String(Base64.decode(json.getString("content"),Base64.DEFAULT),"UTF-8"));
                    return new UpdateInfo(json);
                }finally{conn.disconnect();}
            }catch(Exception e){last=e;}
        }
        throw new IOException("版本信息尚未发布或暂不可访问",last);
    }
    private static HttpURLConnection open(String address) throws Exception {
        URL url=new URL(address);
        for(int hop=0;hop<6;hop++){
            if(!url.getProtocol().equals("https"))throw new IOException("仅支持 HTTPS 下载");
            HttpURLConnection c=(HttpURLConnection)url.openConnection();c.setConnectTimeout(10000);c.setReadTimeout(15000);
            c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setRequestProperty("User-Agent","CHDview-Android/Neo");
            int status=c.getResponseCode();
            if(status>=300&&status<400){String location=c.getHeaderField("Location");c.disconnect();if(location==null)throw new IOException("无效下载跳转");url=new URL(url,location);continue;}
            if(status!=200){c.disconnect();throw new IOException("HTTP "+status);}
            return c;
        }
        throw new IOException("下载跳转次数过多");
    }
    private void download(UpdateInfo info){
        try{info.validateDownload();}catch(Exception e){showRequired(e.getMessage());return;}
        if(!downloading.compareAndSet(false,true)){message("安装包正在下载");return;}
        ProgressBar bar=new ProgressBar(activity,null,android.R.attr.progressBarStyleHorizontal);bar.setIndeterminate(true);
        AlertDialog dialog=new MaterialAlertDialogBuilder(activity).setTitle("正在下载 "+info.version).setView(bar).setCancelable(false)
            .setNegativeButton("取消",null).create();
        AtomicBoolean cancelled=new AtomicBoolean();dialog.setOnShowListener(d->dialog.getButton(-2).setOnClickListener(v->{cancelled.set(true);dialog.dismiss();showRequired("下载已取消，完成更新后才能进入应用。");}));dialog.show();
        worker.execute(()->{
            File partial=new File(activity.getCacheDir(),"updates/update.part");
            File target=new File(activity.getCacheDir(),"updates/update.apk");
            try{
                if(!partial.getParentFile().isDirectory()&&!partial.getParentFile().mkdirs())throw new IOException("无法创建下载目录");
                HttpURLConnection conn=open(info.url);MessageDigest digest=MessageDigest.getInstance("SHA-256");
                try(InputStream in=conn.getInputStream();FileOutputStream out=new FileOutputStream(partial)){
                    long length=conn.getContentLength(),total=0;byte[] buffer=new byte[32768];int n;
                    while((n=in.read(buffer))!=-1){
                        if(cancelled.get()||Thread.currentThread().isInterrupted())throw new InterruptedIOException("下载已取消");
                        total+=n;if(total>200*1024*1024L)throw new IOException("安装包超过大小限制");out.write(buffer,0,n);digest.update(buffer,0,n);
                        if(length>0){final int percent=(int)Math.min(100,total*100/length);ui(()->{bar.setIndeterminate(false);bar.setProgress(percent);});}
                    }
                }finally{conn.disconnect();}
                if(cancelled.get())throw new InterruptedIOException("下载已取消");
                if(!hex(digest.digest()).equals(info.sha256))throw new IOException("安装包校验失败，请重新下载");
                validateApk(partial,info.code);
                if(target.exists()&&!target.delete())throw new IOException("无法替换旧安装包");
                if(!partial.renameTo(target))throw new IOException("无法保存安装包");
                pending=target;ui(()->{dialog.dismiss();showRequired("安装包已校验，请完成系统安装。");installPending();});
            }catch(Exception e){partial.delete();ui(()->{dialog.dismiss();if(!cancelled.get())showRequired("更新下载未完成："+e.getMessage());});}
            finally{downloading.set(false);}
        });
    }
    @SuppressWarnings("deprecation") private void validateApk(File file,long expected) throws Exception {
        PackageInfo candidate=activity.getPackageManager().getPackageArchiveInfo(file.getAbsolutePath(),PackageManager.GET_SIGNATURES);
        PackageInfo current=installed();
        if(candidate==null||!current.packageName.equals(candidate.packageName)||code(candidate)!=expected||code(candidate)<=code(current))
            throw new IOException("安装包的应用或版本不匹配");
        Set<String> before=new HashSet<>(),after=new HashSet<>();
        if(current.signatures!=null)for(android.content.pm.Signature s:current.signatures)before.add(s.toCharsString());
        if(candidate.signatures!=null)for(android.content.pm.Signature s:candidate.signatures)after.add(s.toCharsString());
        if(before.isEmpty()||!before.equals(after))throw new IOException("安装包签名不匹配，无法覆盖更新");
    }
    private void installPending(){
        if(pending==null||!pending.isFile())return;
        try{
            if(Build.VERSION.SDK_INT>=26&&!activity.getPackageManager().canRequestPackageInstalls()){
                new MaterialAlertDialogBuilder(activity).setTitle("允许安装更新")
                    .setMessage("请在系统设置中允许此应用安装更新，返回后继续安装。")
                    .setPositiveButton("前往设置",(d,w)->{try{awaitingPermission=true;activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.getPackageName())));}catch(Exception e){awaitingPermission=false;message("无法打开设置，请在系统设置中允许安装应用");}})
                    .setNegativeButton("取消",null).setCancelable(false).show();return;
            }
            Uri uri=FileProvider.getUriForFile(activity,activity.getPackageName()+".updates",pending);
            Intent install=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(install);
        }catch(Exception e){message("无法启动安装，请稍后重试");}
    }
    public void onResume(){
        if(awaitingPermission){awaitingPermission=false;if(Build.VERSION.SDK_INT<26||activity.getPackageManager().canRequestPackageInstalls())installPending();else showRequired("尚未获得安装权限，请点击继续安装并在设置中允许。");}
        else if(blocking&&pending!=null&&!downloading.get())showRequired("如未完成系统安装，请点击继续安装更新。");
    }
    public void openReleases(){try{activity.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(REPOSITORY+"/releases")));}catch(Exception e){message("未找到可打开发布页的浏览器");}}
    public void close(){worker.shutdownNow();}
    static String hex(byte[] bytes){StringBuilder b=new StringBuilder();for(byte v:bytes)b.append(String.format(Locale.ROOT,"%02x",v&255));return b.toString();}
}
