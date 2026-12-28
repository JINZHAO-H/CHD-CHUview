package cn.classroom.live;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import androidx.media3.common.*;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.DecoderCounters;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
import androidx.media3.ui.PlayerView;

/** Playback layer built on official Media3 components; UI owns its lifecycle. */
@androidx.media3.common.util.UnstableApi
public final class StreamPlayer {
    private final PlayerView view;
    private final ExoPlayer engine;
    interface FrameRateListener {void onFrameRate(String label);}
    private final Handler statsHandler=new Handler(Looper.getMainLooper());
    private final FrameRateMeter frameRate=new FrameRateMeter();
    private final FrameRateListener frameRateListener;
    private DecoderCounters lastCounters;
    private boolean released;
    private final Runnable sampleFrames=new Runnable(){
        @Override public void run(){
            if(released)return;
            DecoderCounters counters=engine.getVideoDecoderCounters();
            if(counters!=lastCounters){frameRate.reset();lastCounters=counters;}
            if(counters==null){frameRate.reset();frameRateListener.onFrameRate("FPS --");}
            else {counters.ensureUpdated();frameRateListener.onFrameRate(frameRate.sample(SystemClock.elapsedRealtime(),counters.renderedOutputBufferCount,engine.isPlaying()));}
            statsHandler.postDelayed(this,1000);
        }
    };
    public StreamPlayer(Context context,PlayerView view,boolean muted,Player.Listener events,FrameRateListener frameRateListener) {
        this.view=view;
        this.frameRateListener=frameRateListener;
        engine=new ExoPlayer.Builder(context).setRenderersFactory(new DefaultRenderersFactory(context).setEnableDecoderFallback(true)).build();
        view.setPlayer(engine);
        engine.setVolume(muted?0:1);
        engine.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true);
        engine.setHandleAudioBecomingNoisy(true);
        engine.addListener(events);
        frameRateListener.onFrameRate("FPS --");statsHandler.post(sampleFrames);
    }
    public void play(String url) {
        DefaultHttpDataSource.Factory http=new DefaultHttpDataSource.Factory().setConnectTimeoutMs(12000).setReadTimeoutMs(15000).setUserAgent("ClassroomLive/1.0 Android");
        engine.setMediaSource(new ProgressiveMediaSource.Factory(http).createMediaSource(MediaItem.fromUri(url)));
        engine.prepare(); engine.play();
    }
    public void setVolume(float volume){engine.setVolume(volume);}
    public void release(){released=true;statsHandler.removeCallbacks(sampleFrames);view.setPlayer(null);engine.release();view.setKeepScreenOn(false);frameRateListener.onFrameRate("FPS --");}
}
