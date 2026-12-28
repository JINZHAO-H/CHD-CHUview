package cn.classroom.live;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import androidx.media3.ui.PlayerView;
import com.google.android.material.button.MaterialButton;
import java.util.Locale;

/** Unscaled video stats and a fullscreen toolbar, sharing native controller visibility. */
@androidx.media3.common.util.UnstableApi
final class PlaybackOverlay extends FrameLayout {
    interface Actions {void camera();void mute();void exit();}
    private final ZoomPlayerView player;
    private final TextView fps;
    private final HorizontalScrollView shortcuts;
    private final MaterialButton camera,mute,reset;
    private boolean fullscreen;
    PlaybackOverlay(Context context,ZoomPlayerView player,Actions actions){
        super(context);this.player=player;setTag("playback-overlay");
        fps=new TextView(context);fps.setTag("video-fps");fps.setText("FPS --");fps.setTextSize(12);fps.setTextColor(Color.WHITE);fps.setTypeface(Typeface.MONOSPACE);fps.setIncludeFontPadding(false);fps.setPadding(dp(8),dp(4),dp(8),dp(4));fps.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        GradientDrawable badge=new GradientDrawable();badge.setColor(Color.argb(150,20,20,20));badge.setCornerRadius(dp(8));fps.setBackground(badge);
        FrameLayout.LayoutParams stats=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);stats.setMargins(dp(12),dp(12),dp(12),0);addView(fps,stats);
        shortcuts=new HorizontalScrollView(context);shortcuts.setTag("fullscreen-shortcuts");shortcuts.setHorizontalScrollBarEnabled(false);shortcuts.setFillViewport(true);shortcuts.setClipToPadding(false);
        LinearLayout row=new LinearLayout(context);row.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);shortcuts.addView(row,new HorizontalScrollView.LayoutParams(-2,-2));
        camera=action(row,"机位","quick-camera",actions::camera);camera.setEnabled(false);
        mute=action(row,"静音","quick-mute",actions::mute);
        reset=action(row,"1.0× 复位","quick-reset",player::resetZoom);
        action(row,"退出全屏","quick-exit",actions::exit);
        FrameLayout.LayoutParams toolbar=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP);toolbar.setMargins(dp(8),dp(42),dp(8),0);addView(shortcuts,toolbar);shortcuts.setVisibility(GONE);
        player.setControllerVisibilityListener((PlayerView.ControllerVisibilityListener)visibility->shortcuts.setVisibility(fullscreen&&visibility==VISIBLE?VISIBLE:GONE));
        player.setZoomListener(scale->{reset.setText(String.format(Locale.ROOT,"%.1f× 复位",scale));reset.setEnabled(scale>1.001f);});
        // Added above the native controller so buttons remain tappable without scaling.
        player.addView(this,new FrameLayout.LayoutParams(-1,-1));
    }
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private MaterialButton action(LinearLayout row,String text,String tag,Runnable clicked){
        MaterialButton button=new MaterialButton(getContext());button.setText(text);button.setTag(tag);button.setTextSize(12);button.setAllCaps(false);button.setCornerRadius(dp(14));button.setMinWidth(0);button.setMinimumWidth(0);button.setMinHeight(dp(48));button.setMinimumHeight(dp(48));button.setInsetTop(dp(4));button.setInsetBottom(dp(4));button.setPadding(dp(10),0,dp(10),0);button.setTextColor(Color.WHITE);button.setBackgroundTintList(ColorStateList.valueOf(Color.argb(175,20,20,20)));button.setStrokeWidth(dp(1));button.setStrokeColor(ColorStateList.valueOf(Color.argb(65,230,230,230)));button.setOnClickListener(v->clicked.run());
        LinearLayout.LayoutParams layout=new LinearLayout.LayoutParams(-2,dp(48));layout.leftMargin=dp(4);row.addView(button,layout);return button;
    }
    void setFrameRate(String value){fps.setText(value);}
    void setFullscreen(boolean value){fullscreen=value;shortcuts.setVisibility(value&&player.isControllerFullyVisible()?VISIBLE:GONE);}
    void setMuted(boolean value){mute.setText(value?"开启声音":"静音");mute.setContentDescription(value?"开启直播声音":"静音直播声音");}
    void setCamera(String room,int index,int count){camera.setEnabled(count>0);camera.setText(count>0?"机位 "+(index+1)+"/"+count:"机位");camera.setContentDescription(count>0?room+"，当前机位 "+(index+1)+"，共 "+count+" 个机位，点击切换":"选择教室后切换机位");}
}
