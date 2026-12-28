package cn.classroom.live;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.ui.PlayerView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.bottomsheet.*;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.*;
import java.util.*;

/** Light-blue native Material UI; the catalogue and playback remain separate layers. */
@androidx.media3.common.util.UnstableApi
public class MainActivity extends AppCompatActivity {
    private final TreeMap<String,List<Integer>> rooms=new TreeMap<>();
    private final List<String> visible=new ArrayList<>();
    private final Set<String> favorites=new HashSet<>();
    private int ink,blue,mutedInk,canvas,tint,line,surface,primary,errorColor;
    private void readTheme(){
        ink=color(R.color.app_ink);blue=color(R.color.app_accent);mutedInk=color(R.color.app_muted);
        canvas=color(R.color.app_canvas);tint=color(R.color.app_tint);line=color(R.color.app_line);
        surface=color(R.color.app_surface);primary=color(R.color.app_primary);errorColor=color(R.color.app_error);
    }
    private int color(int resource){return androidx.core.content.ContextCompat.getColor(this,resource);}
    private SharedPreferences prefs;
    private LinearLayout root,details,cameraRow,headerRow,contentHost,videoPane;
    private ScrollView controlsScroll;
    private int lastWidth=-1,lastHeight=-1;
    private boolean lastFull=false;
    private MaterialCardView playerCard;
    private ZoomPlayerView playerView;
    private PlaybackOverlay playbackOverlay;
    private StreamPlayer player;
    private UpdateController updates;
    private TextView status,title,roomSummary,emptyPlayer,count;
    private ListView roomList;
    private BaseAdapter roomAdapter;
    private BottomSheetDialog roomChooser;
    private MaterialButton buildingButton,floorButton,favoritesButton,audioButton;
    private String selected="",query="",buildingCode="全部",floorCode="全部";
    private int cameraIndex=0;
    private boolean full=false,muted=false,favoritesOnly=false,started=false,mainReady=false;

    @Override public void onCreate(Bundle state){
        super.onCreate(state);readTheme();
        WindowInsetsControllerCompat systemBars=new WindowInsetsControllerCompat(getWindow(),getWindow().getDecorView());
        systemBars.setAppearanceLightStatusBars(!ThemeMode.isNight(this));systemBars.setAppearanceLightNavigationBars(!ThemeMode.isNight(this));
        updates=createUpdateController();
        updates.setBlockListener(()->{mainReady=false;releasePlayer();if(roomChooser!=null)roomChooser.dismiss();});
        checkStartupUpdates(()->initializeMain(state));
    }
    protected UpdateController createUpdateController(){return new UpdateController(this);}
    protected void checkStartupUpdates(Runnable ready){updates.checkAtStartup(ready);}
    private void initializeMain(Bundle state){
        prefs=getSharedPreferences("classrooms",MODE_PRIVATE);
        favorites.addAll(prefs.getStringSet("favorites",Collections.emptySet()));
        selected=state==null?prefs.getString("lastRoom",""):state.getString("room","");
        cameraIndex=state==null?0:state.getInt("camera",0);muted=state!=null&&state.getBoolean("muted",false);
        try{rooms.putAll(new RoomRepository().load(getAssets()));}
        catch(Exception e){new MaterialAlertDialogBuilder(this).setTitle("教室目录暂不可用").setMessage(e.getMessage()).setPositiveButton("关闭",null).show();}
        Set<String> migratedFavorites=new HashSet<>();for(String room:favorites)migratedFavorites.add(RoomRepository.canonicalRoom(room));
        favorites.clear();favorites.addAll(migratedFavorites);
        cameraIndex=RoomRepository.migratedCamera(selected,cameraIndex,rooms);selected=RoomRepository.canonicalRoom(selected);
        prefs.edit().putStringSet("favorites",new HashSet<>(favorites)).putString("lastRoom",selected).apply();
        full=state!=null&&state.getBoolean("fullscreen",false);
        if(state!=null){query=RoomRepository.canonicalRoom(state.getString("query",""));buildingCode=state.getString("building","全部");floorCode=state.getString("floor","全部");favoritesOnly=state.getBoolean("favorites_only",false);}
        try {
            buildUi();mainReady=true;
            getOnBackPressedDispatcher().addCallback(this,new androidx.activity.OnBackPressedCallback(true){
                @Override public void handleOnBackPressed(){
                    if(updates.isBlocking()){finish();return;}
                    if(full)toggleFullscreen();else {setEnabled(false);getOnBackPressedDispatcher().onBackPressed();setEnabled(true);}
                }
            });
            if(rooms.containsKey(selected))selectRoom(selected,cameraIndex);
            applyFullscreen();
            if(state!=null){
                controlsScroll.post(()->controlsScroll.scrollTo(0,state.getInt("controls_scroll",0)));
                if(state.getBoolean("chooser_open",false))root.post(()->{if(!isFinishing())showRoomChooser();});
            }
        } catch(RuntimeException error){mainReady=false;CrashReports.record(error);showRecoveryUi();}
    }
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private TextView text(String value,int size,int color){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(false);return t;}
    private void bold(TextView t){t.setTypeface(null,Typeface.BOLD);}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));}
    private void gap(LinearLayout parent,int height){parent.addView(new View(this),lp(1,height));}
    private MaterialButton button(String value,boolean primary,Runnable action){
        MaterialButton b=new MaterialButton(this);b.setText(value);b.setTextSize(14);b.setAllCaps(false);b.setCornerRadius(dp(16));
        b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setInsetTop(0);b.setInsetBottom(0);
        b.setPadding(dp(14),dp(8),dp(14),dp(8));b.setElevation(0);b.setStateListAnimator(null);
        styleButton(b,primary);b.setOnClickListener(v->action.run());return b;
    }
    private void styleButton(MaterialButton b,boolean active){
        b.setBackgroundTintList(null);b.setBackground(GlassStyle.control(b,dp(16),active));b.setTextColor(active?color(R.color.app_on_primary):ink);
        b.setIconTint(ColorStateList.valueOf(active?color(R.color.app_on_primary):ink));
    }
    private MaterialCardView card(int color,int radius){boolean glass=color==surface||color==tint;MaterialCardView c=glass?new GlassStyle.Card(this):new MaterialCardView(this);c.setRadius(dp(radius));c.setCardBackgroundColor(glass?Color.TRANSPARENT:color);c.setCardElevation(glass?dp(4):0);c.setStrokeWidth(glass?0:dp(1));c.setStrokeColor(line);return c;}
    private String floorOf(String room){for(int i=0;i<room.length();i++)if(Character.isDigit(room.charAt(i)))return room.substring(i,i+1);return "其他";}

    private void buildUi(){
        root=column();root.setBackground(GlassStyle.background(root));setContentView(root);
        ViewCompat.setOnApplyWindowInsetsListener(root,(v,insets)->{
            androidx.core.graphics.Insets i=insets.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout());
            v.setPadding(i.left,i.top,i.right,i.bottom);v.post(()->applyResponsiveLayout(true));return insets;
        });
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->applyResponsiveLayout(false));
                LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(20),dp(18),dp(20),dp(14));
        LinearLayout brand=column();TextView name=text("CHDview",27,ink);bold(name);brand.addView(name);gap(brand,6);brand.addView(text("课堂画面，随时直达",12,mutedInk));
        header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));androidx.appcompat.widget.AppCompatImageButton theme=new androidx.appcompat.widget.AppCompatImageButton(this);
        theme.setOnClickListener(v->ThemeMode.setNight(this,!ThemeMode.isNight(this)));theme.setBackground(GlassStyle.control(theme,dp(16),false));
        theme.setTag("theme-toggle");theme.setContentDescription(ThemeMode.isNight(this)?"切换到白天模式":"切换到夜间模式");
        theme.setImageResource(ThemeMode.isNight(this)?R.drawable.ic_sun:R.drawable.ic_moon);theme.setImageTintList(ColorStateList.valueOf(ink));theme.setScaleType(ImageView.ScaleType.CENTER_INSIDE);theme.setPadding(dp(12),dp(8),dp(12),dp(8));
        LinearLayout.LayoutParams themeLayout=lp(48,44);themeLayout.rightMargin=dp(8);header.addView(theme,themeLayout);MaterialButton about=button("关于",false,()->showAbout());header.addView(about,lp(68,44));headerRow=header;headerRow.setTag("main-header");root.addView(header);
        contentHost=new LinearLayout(this);contentHost.setTag("responsive-content");root.addView(contentHost,new LinearLayout.LayoutParams(-1,0,1));videoPane=column();contentHost.addView(videoPane);

        playerCard=card(Color.rgb(18,18,18),20);playerCard.setStrokeWidth(0);playerCard.setClipToOutline(true);
        try {playerView=(ZoomPlayerView)getLayoutInflater().inflate(R.layout.player_surface,playerCard,false);}
        catch(RuntimeException error){CrashReports.record(error);playerView=new ZoomPlayerView(this);}
        playerView.setUseController(true);playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);
        playerView.setShowNextButton(false);playerView.setShowPreviousButton(false);playerView.setFullscreenButtonClickListener(this::setFullscreen);
        playbackOverlay=new PlaybackOverlay(this,playerView,new PlaybackOverlay.Actions(){
            public void camera(){showFullscreenCameras();}
            public void mute(){toggleMuted();}
            public void exit(){setFullscreen(false);}
        });playbackOverlay.setMuted(muted);
        playerCard.addView(playerView,new FrameLayout.LayoutParams(-1,-1));
        emptyPlayer=text("▶\n\n选择教室，开始观看",16,Color.rgb(201,222,244));emptyPlayer.setGravity(Gravity.CENTER);emptyPlayer.setContentDescription("尚未选择教室");
        playerCard.addView(emptyPlayer,new FrameLayout.LayoutParams(-1,-1));videoPane.addView(playerCard);

        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);scroll.setClipToPadding(false);scroll.setPadding(dp(16),dp(12),dp(16),dp(20));
        controlsScroll=scroll;contentHost.addView(scroll);LinearLayout content=column();scroll.addView(content,new ScrollView.LayoutParams(-1,-2));
        status=text("选择教室后连接实时画面",13,mutedInk);status.setPadding(dp(4),0,dp(4),dp(12));content.addView(status);
        MaterialCardView controls=card(surface,24);controls.setTag("glass-controls");content.addView(controls,lp(-1,-2));details=column();details.setPadding(dp(16),dp(18),dp(16),dp(16));controls.addView(details);
        TextView eyebrow=text("当前教室",12,mutedInk);details.addView(eyebrow);gap(details,8);
        title=text("尚未选择教室",23,ink);bold(title);details.addView(title);gap(details,7);
        roomSummary=text("选择一个教室，查看现场音视频",13,mutedInk);details.addView(roomSummary);gap(details,18);
        MaterialButton choose=button("选择 / 切换教室",true,()->showRoomChooser());choose.setIconResource(R.drawable.ic_arrow);choose.setIconGravity(MaterialButton.ICON_GRAVITY_END);choose.setIconPadding(dp(12));details.addView(choose,lp(-1,52));gap(details,16);
        LinearLayout actions=new LinearLayout(this);
        addAction(actions,button("重新连接",false,()->startPlayback()),false);
        audioButton=button(muted?"开启声音":"静音",false,this::toggleMuted);audioButton.setTag("main-mute");addAction(actions,audioButton,true);
        addAction(actions,button("全屏观看",false,()->toggleFullscreen()),true);details.addView(actions);gap(details,22);
        TextView cameraLabel=text("摄像头机位",13,mutedInk);bold(cameraLabel);details.addView(cameraLabel);gap(details,10);
        HorizontalScrollView cameras=new HorizontalScrollView(this);cameras.setHorizontalScrollBarEnabled(false);cameraRow=new LinearLayout(this);cameras.addView(cameraRow);details.addView(cameras);
        cameraRow.addView(text("选择教室后显示可用机位",13,mutedInk));
        gap(content,16);TextView footer=text("Neo  ·  实时音视频",12,mutedInk);footer.setGravity(Gravity.CENTER);content.addView(footer);
        buildRoomChooser();
    }
    private int widthDp(){int pixels=root==null?0:root.getWidth()-root.getPaddingLeft()-root.getPaddingRight();return pixels>0?Math.max(1,Math.round(pixels/getResources().getDisplayMetrics().density)):getResources().getConfiguration().screenWidthDp;}
    private int heightDp(){int pixels=root==null?0:root.getHeight()-root.getPaddingTop()-root.getPaddingBottom();return pixels>0?Math.max(1,Math.round(pixels/getResources().getDisplayMetrics().density)):getResources().getConfiguration().screenHeightDp;}
    private void applyResponsiveLayout(boolean force){
        if(contentHost==null||playerCard==null||controlsScroll==null)return;
        int w=widthDp(),h=heightDp();if(w<=0||h<=0)return;
        if(!force&&w==lastWidth&&h==lastHeight&&full==lastFull)return;
        lastWidth=w;lastHeight=h;lastFull=full;
        headerRow.setVisibility(full?View.GONE:View.VISIBLE);controlsScroll.setVisibility(full?View.GONE:View.VISIBLE);
        boolean wide=!full&&WindowLayoutPolicy.useTwoPanes(w,h);contentHost.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(full){videoPane.setLayoutParams(new LinearLayout.LayoutParams(-1,-1));}
        else if(wide){videoPane.setLayoutParams(new LinearLayout.LayoutParams(0,-1,3));controlsScroll.setLayoutParams(new LinearLayout.LayoutParams(0,-1,2));}
        else {videoPane.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));controlsScroll.setLayoutParams(new LinearLayout.LayoutParams(-1,0,1));}
        int headerHeight=headerRow.getHeight()>0?Math.round(headerRow.getHeight()/getResources().getDisplayMetrics().density):80;
        LinearLayout.LayoutParams video=new LinearLayout.LayoutParams(-1,full?0:dp(WindowLayoutPolicy.playerHeight(w,Math.max(48,h-headerHeight),wide)),full?1:0);
        if(!full)video.setMargins(dp(16),dp(4),dp(16),dp(4));playerCard.setLayoutParams(video);playerCard.setRadius(full?0:dp(20));playerView.setFullscreenButtonState(full);
    }
        private void addAction(LinearLayout row,View action,boolean withGap){
        if(action instanceof MaterialButton){MaterialButton b=(MaterialButton)action;b.setTextSize(12);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(6),dp(8),dp(6),dp(8));
            String label=b.getText().toString();if(label.equals("重新连接")||label.equals("静音")||label.equals("开启声音")||label.equals("全屏观看")){
                b.setIconResource(label.equals("重新连接")?R.drawable.ic_reconnect:label.equals("全屏观看")?R.drawable.ic_fullscreen:R.drawable.ic_speaker);b.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_TOP);b.setIconPadding(dp(5));
            }
        }
        boolean playbackAction=action instanceof MaterialButton&&(((MaterialButton)action).getText().toString().equals("重新连接")||action==audioButton||((MaterialButton)action).getText().toString().equals("全屏观看"));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(playbackAction?68:48),1);if(withGap)p.leftMargin=dp(8);row.addView(action,p);
    }

    private void buildRoomChooser(){
        LinearLayout sheet=column();sheet.setPadding(dp(20),dp(12),dp(20),dp(12));sheet.setBackground(GlassStyle.background(sheet));
        TextView handle=text("━━",18,mutedInk);handle.setGravity(Gravity.CENTER);sheet.addView(handle,lp(-1,18));gap(sheet,12);
        LinearLayout heading=new LinearLayout(this);heading.setGravity(Gravity.CENTER_VERTICAL);TextView h=text("选择教室",24,ink);bold(h);heading.addView(h,new LinearLayout.LayoutParams(0,-2,1));heading.addView(button("完成",false,()->roomChooser.dismiss()),lp(68,44));sheet.addView(heading);gap(sheet,16);
        TextInputLayout input=new TextInputLayout(this);input.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);input.setBoxCornerRadii(dp(16),dp(16),dp(16),dp(16));input.setHint("搜索教室编号");input.setStartIconDrawable(R.drawable.ic_search);input.setEndIconMode(TextInputLayout.END_ICON_CLEAR_TEXT);
        TextInputEditText search=new TextInputEditText(input.getContext());search.setSingleLine();search.setTextSize(16);search.setTextColor(ink);search.setPadding(dp(12),dp(16),dp(12),dp(16));input.addView(search,new LinearLayout.LayoutParams(-1,-2));sheet.addView(input,lp(-1,-2));gap(sheet,12);
        search.setText(query);
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){query=s.toString().trim().toLowerCase(Locale.ROOT);filterRooms();}public void afterTextChanged(Editable e){} });
        LinearLayout selectors=new LinearLayout(this);buildingButton=button("全部楼栋",false,()->showBuildingChoices());floorButton=button("全部楼层",false,()->showFloorChoices());
        buildingButton.setIconResource(R.drawable.ic_expand);buildingButton.setIconGravity(MaterialButton.ICON_GRAVITY_END);floorButton.setIconResource(R.drawable.ic_expand);floorButton.setIconGravity(MaterialButton.ICON_GRAVITY_END);
        addAction(selectors,buildingButton,false);addAction(selectors,floorButton,true);sheet.addView(selectors);gap(sheet,10);
        LinearLayout resultBar=new LinearLayout(this);resultBar.setGravity(Gravity.CENTER_VERTICAL);count=text("",12,mutedInk);resultBar.addView(count,new LinearLayout.LayoutParams(0,-2,1));
        favoritesButton=button("只看收藏",false,()->{favoritesOnly=!favoritesOnly;favoritesButton.setText(favoritesOnly?"已选收藏":"只看收藏");styleButton(favoritesButton,favoritesOnly);filterRooms();});resultBar.addView(favoritesButton,lp(108,44));sheet.addView(resultBar);gap(sheet,10);
        FrameLayout listHost=new FrameLayout(this);sheet.addView(listHost,new LinearLayout.LayoutParams(-1,0,1));roomList=new ListView(this);roomList.setNestedScrollingEnabled(false);roomList.setTag("room-list");roomList.setDivider(null);roomList.setSelector(android.R.color.transparent);roomList.setVerticalScrollBarEnabled(false);listHost.addView(roomList,new FrameLayout.LayoutParams(-1,-1));
        TextView empty=text("没有匹配的教室\n\n试试其他编号，或调整筛选条件",15,mutedInk);empty.setGravity(Gravity.CENTER);listHost.addView(empty,new FrameLayout.LayoutParams(-1,-1));roomList.setEmptyView(empty);
        roomAdapter=new BaseAdapter(){
            public int getCount(){return visible.size();}public Object getItem(int pos){return visible.get(pos);}public long getItemId(int pos){return pos;}
            public View getView(int pos,View recycled,android.view.ViewGroup parent){
                String room=visible.get(pos);boolean active=room.equals(selected);
                LinearLayout outer=column();outer.setPadding(0,0,0,dp(8));MaterialCardView c=card(active?tint:surface,18);c.setStrokeColor(active?blue:line);c.setStrokeWidth(active?dp(1):0);c.setClickable(false);c.setFocusable(false);outer.addView(c,lp(-1,-2));
                LinearLayout row=new LinearLayout(MainActivity.this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(16),dp(16),dp(16),dp(16));c.addView(row,new FrameLayout.LayoutParams(-1,-2));
                LinearLayout info=column();TextView code=text(room.toUpperCase(Locale.ROOT),18,ink);bold(code);info.addView(code);gap(info,6);info.addView(text(rooms.get(room).size()+" 路机位"+(favorites.contains(room)?"  ·  已收藏":""),12,mutedInk));row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
                TextView trailing=text(active?"当前":"›",active?12:26,blue);if(active)bold(trailing);row.addView(trailing);outer.setContentDescription(room+"，"+rooms.get(room).size()+" 路机位"+(active?"，当前选择":"")+(favorites.contains(room)?"，已收藏":""));return outer;
            }
        };
        roomList.setAdapter(roomAdapter);roomList.setOnItemClickListener((p,v,pos,id)->{selectRoom(visible.get(pos),0);roomChooser.dismiss();});
        roomList.setOnItemLongClickListener((p,v,pos,id)->{String r=visible.get(pos);boolean added=favorites.add(r);if(!added)favorites.remove(r);prefs.edit().putStringSet("favorites",new HashSet<>(favorites)).apply();Toast.makeText(this,added?"已收藏 "+r.toUpperCase(Locale.ROOT):"已取消收藏",Toast.LENGTH_SHORT).show();filterRooms();return true;});
        TextView hint=text("长按教室可收藏或取消收藏",12,mutedInk);hint.setGravity(Gravity.CENTER);hint.setPadding(0,dp(10),0,dp(4));sheet.addView(hint);
        buildingButton.setText(buildingCode.equals("全部")?"全部楼栋":buildingCode.toUpperCase(Locale.ROOT)+" 楼栋");
        floorButton.setText(floorCode.equals("全部")?"全部楼层":floorCode+" 层");
        favoritesButton.setText(favoritesOnly?"已选收藏":"只看收藏");styleButton(favoritesButton,favoritesOnly);
        roomChooser=new BottomSheetDialog(this);roomChooser.setContentView(sheet,new android.view.ViewGroup.LayoutParams(-1,-1));roomChooser.getBehavior().setDraggable(false);roomChooser.setOnShowListener(d->{
            View bottom=roomChooser.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if(bottom!=null){android.view.ViewGroup.LayoutParams p=bottom.getLayoutParams();p.height=dp(WindowLayoutPolicy.chooserHeight(heightDp()));bottom.setLayoutParams(p);BottomSheetBehavior<View> b=BottomSheetBehavior.from(bottom);b.setDraggable(false);b.setSkipCollapsed(true);b.setState(BottomSheetBehavior.STATE_EXPANDED);}
        });filterRooms();
    }
    private void showBuildingChoices(){List<String> values=new ArrayList<>();values.add("全部");for(String room:rooms.keySet())if(room.length()>=2&&!values.contains(room.substring(0,2)))values.add(room.substring(0,2));showChoices("选择楼栋",values,buildingCode,true);}
    private void showFloorChoices(){TreeSet<String> floors=new TreeSet<>();for(String room:rooms.keySet())floors.add(floorOf(room));List<String> values=new ArrayList<>();values.add("全部");values.addAll(floors);showChoices("选择楼层",values,floorCode,false);}
    private void showChoices(String title,List<String> values,String selectedValue,boolean isBuilding){
        String[] labels=new String[values.size()];for(int i=0;i<labels.length;i++)labels[i]=i==0?(isBuilding?"全部楼栋":"全部楼层"):(isBuilding?values.get(i).toUpperCase(Locale.ROOT)+" 楼栋":values.get(i)+" 层");
        new MaterialAlertDialogBuilder(this).setTitle(title).setSingleChoiceItems(labels,values.indexOf(selectedValue),(d,index)->{
            if(isBuilding){buildingCode=values.get(index);buildingButton.setText(labels[index]);}else{floorCode=values.get(index);floorButton.setText(labels[index]);}filterRooms();d.dismiss();
        }).setNegativeButton("取消",null).show();
    }
    private void filterRooms(){
        if(roomAdapter==null)return;visible.clear();
        for(String r:rooms.keySet())if(r.toLowerCase(Locale.ROOT).contains(query)&&(buildingCode.equals("全部")||r.startsWith(buildingCode))&&(floorCode.equals("全部")||floorOf(r).equals(floorCode))&&(!favoritesOnly||favorites.contains(r)))visible.add(r);
        roomAdapter.notifyDataSetChanged();count.setText(visible.size()+" / "+rooms.size()+" 间教室");
    }
    private void showRoomChooser(){
        if(isFinishing()||roomChooser==null)return;
        try {roomChooser.show();if(roomChooser.getWindow()!=null){roomChooser.getWindow().setLayout(dp(WindowLayoutPolicy.chooserWidth(widthDp())),-1);roomChooser.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);}}
        catch(RuntimeException error){CrashReports.record(error);Toast.makeText(this,"教室面板暂不可用，可在关于中复制诊断信息",Toast.LENGTH_LONG).show();}
    }
    private void showAbout(){
        String version;try{version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception e){version="—";}
        new MaterialAlertDialogBuilder(this).setTitle(R.string.about_title).setMessage(getString(R.string.about_details,version,getString(R.string.publisher_name)))
            .setPositiveButton("检查更新",(d,w)->updates.check(true)).setNeutralButton("更多",(d,w)->showMore()).setNegativeButton("关闭",null).show();
    }
    private void showMore(){new MaterialAlertDialogBuilder(this).setTitle("更多").setItems(new String[]{"打开发布页","复制诊断信息"},(d,i)->{if(i==0)updates.openReleases();else copyDiagnostics();}).setNegativeButton("关闭",null).show();}
    private void copyDiagnostics(){
        String value="窗口："+widthDp()+" × "+heightDp()+" dp\n"+CrashReports.read();
        android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        if(clipboard!=null){clipboard.setPrimaryClip(android.content.ClipData.newPlainText("CHDview 诊断信息",value));Toast.makeText(this,"诊断信息已复制",Toast.LENGTH_SHORT).show();}
    }
    private void showRecoveryUi(){
        LinearLayout panel=column();panel.setPadding(dp(24),dp(48),dp(24),dp(24));panel.setBackground(GlassStyle.background(panel));setContentView(panel);
        TextView heading=text("CHDview",26,ink);bold(heading);panel.addView(heading);gap(panel,16);panel.addView(text("界面初始化遇到兼容问题，请复制诊断信息反馈给 Neo。",16,mutedInk));gap(panel,24);
        Button copy=new Button(this);copy.setText("复制诊断信息");copy.setOnClickListener(v->copyDiagnostics());panel.addView(copy);Button close=new Button(this);close.setText("关闭");close.setOnClickListener(v->finish());panel.addView(close);
    }
        private void selectRoom(String room,int index){
        if(!rooms.containsKey(room))return;selected=room;cameraIndex=Math.min(Math.max(0,index),rooms.get(room).size()-1);prefs.edit().putString("lastRoom",room).apply();
        title.setText(room.toUpperCase(Locale.ROOT));roomSummary.setText(rooms.get(room).size()+" 路摄像头  ·  当前机位 "+(cameraIndex+1));emptyPlayer.setVisibility(View.GONE);cameraRow.removeAllViews();
        for(int i=0;i<rooms.get(room).size();i++){final int n=i;MaterialButton b=button("机位 "+(i+1),i==cameraIndex,()->selectRoom(selected,n));b.setContentDescription("摄像头 "+rooms.get(room).get(i)+(i==cameraIndex?"，已选择":""));LinearLayout.LayoutParams p=lp(-2,48);if(i>0)p.leftMargin=dp(8);cameraRow.addView(b,p);}
        filterRooms();if(started)startPlayback();
        if(playbackOverlay!=null)playbackOverlay.setCamera(room.toUpperCase(Locale.ROOT),cameraIndex,rooms.get(room).size());
    }
    private void toggleMuted(){
        muted=!muted;if(player!=null)player.setVolume(muted?0:1);
        if(audioButton!=null)audioButton.setText(muted?"开启声音":"静音");
        if(playbackOverlay!=null)playbackOverlay.setMuted(muted);
    }
    private void showFullscreenCameras(){
        List<Integer> cameras=rooms.get(selected);if(cameras==null||cameras.isEmpty())return;
        String[] labels=new String[cameras.size()];for(int i=0;i<labels.length;i++)labels[i]="机位 "+(i+1);
        new MaterialAlertDialogBuilder(this).setTitle(selected.toUpperCase(Locale.ROOT)+" · 切换机位")
            .setSingleChoiceItems(labels,cameraIndex,(dialog,index)->{if(index!=cameraIndex)selectRoom(selected,index);dialog.dismiss();playerView.showController();})
            .setNegativeButton("关闭",null).show();
    }
    private void startPlayback(){
        playerView.resetZoom();
        releasePlayer();if(!started||!rooms.containsKey(selected))return;status.setTextColor(mutedInk);status.setText("正在连接 "+selected.toUpperCase(Locale.ROOT)+" · 机位 "+(cameraIndex+1));
        try {player=new StreamPlayer(this,playerView,muted,new Player.Listener(){
            @Override public void onPlaybackStateChanged(int state){
                if(state==Player.STATE_BUFFERING){status.setTextColor(mutedInk);status.setText("正在缓冲，请稍候…");}
                if(state==Player.STATE_READY){status.setTextColor(blue);status.setText("● 实时直播  ·  "+selected.toUpperCase(Locale.ROOT)+"  ·  机位 "+(cameraIndex+1));}
                if(state==Player.STATE_ENDED){status.setTextColor(mutedInk);status.setText("直播已结束，可重新连接或切换机位");}
            }
            @Override public void onIsPlayingChanged(boolean playing){playerView.setKeepScreenOn(playing);}
            @Override public void onPlayerError(PlaybackException error){status.setTextColor(errorColor);status.setText("连接暂不可用，请检查校园网 / VPN，或切换机位重试\n"+error.getErrorCodeName());}
        },label->{if(playbackOverlay!=null)playbackOverlay.setFrameRate(label);});player.play(RoomRepository.streamUrl(rooms.get(selected).get(cameraIndex)));}
        catch(RuntimeException|LinkageError error){CrashReports.record(error);releasePlayer();status.setTextColor(errorColor);status.setText("此设备暂时无法初始化播放器，请在关于中复制诊断信息反馈");}
    }
    private void releasePlayer(){if(player!=null){player.release();player=null;}if(playerView!=null)playerView.setKeepScreenOn(false);if(playbackOverlay!=null)playbackOverlay.setFrameRate("FPS --");}
    private void toggleFullscreen(){setFullscreen(!full);}
    private void setFullscreen(boolean requested){
        // Programmatic PlayerView state changes also call its fullscreen listener.
        if(full==requested)return;
        full=requested;applyFullscreen();
        if(full&&!prefs.getBoolean("zoom_hint_shown",false)){
            Toast.makeText(this,"双指缩放画面，放大后单指拖动，双击恢复",Toast.LENGTH_LONG).show();
            prefs.edit().putBoolean("zoom_hint_shown",true).apply();
        }
    }
    private void applyFullscreen(){
        if(playerView==null||contentHost==null)return;
        playerView.setZoomEnabled(full);
        if(playbackOverlay!=null)playbackOverlay.setFullscreen(full);
        if(full)playerView.showController();
        WindowInsetsControllerCompat bars=new WindowInsetsControllerCompat(getWindow(),root);
        if(full){bars.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);bars.hide(WindowInsetsCompat.Type.systemBars());}
        else bars.show(WindowInsetsCompat.Type.systemBars());
        applyResponsiveLayout(true);ViewCompat.requestApplyInsets(root);
    }
    @Override public void onConfigurationChanged(Configuration c){
        super.onConfigurationChanged(c);if(!mainReady||root==null)return;root.post(()->{applyResponsiveLayout(true);if(roomChooser!=null&&roomChooser.isShowing()){roomChooser.dismiss();showRoomChooser();}});
    }
    @Override protected void onStart(){super.onStart();started=true;}
    @Override protected void onResume(){super.onResume();if(mainReady&&player==null&&playerView!=null&&status!=null)startPlayback();if(updates!=null)updates.onResume();}
    @Override protected void onDestroy(){if(roomChooser!=null)roomChooser.dismiss();if(updates!=null)updates.close();super.onDestroy();}
    @Override protected void onStop(){started=false;releasePlayer();super.onStop();}
    @Override protected void onSaveInstanceState(Bundle b){b.putString("room",selected);b.putInt("camera",cameraIndex);b.putBoolean("muted",muted);b.putBoolean("fullscreen",full);b.putString("query",query);b.putString("building",buildingCode);b.putString("floor",floorCode);b.putBoolean("favorites_only",favoritesOnly);if(controlsScroll!=null)b.putInt("controls_scroll",controlsScroll.getScrollY());b.putBoolean("chooser_open",roomChooser!=null&&roomChooser.isShowing());super.onSaveInstanceState(b);}
}
