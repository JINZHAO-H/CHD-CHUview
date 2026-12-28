package cn.classroom.live;

import java.util.Locale;

/** Measures rendered frames against elapsed wall time, independent of stream metadata. */
final class FrameRateMeter {
    private long time=-1,frames;
    void reset(){time=-1;frames=0;}
    String sample(long now,long rendered,boolean playing){
        if(!playing||rendered<0){reset();return "FPS --";}
        if(time<0||now<=time||rendered<frames){time=now;frames=rendered;return "FPS --";}
        double fps=(rendered-frames)*1000.0/(now-time);time=now;frames=rendered;
        return String.format(Locale.ROOT,"FPS %.1f",fps);
    }
}
