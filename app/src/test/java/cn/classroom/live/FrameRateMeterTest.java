package cn.classroom.live;
import org.junit.Test;
import static org.junit.Assert.*;
public class FrameRateMeterTest {
    @Test public void firstSampleHasNoInventedRate(){assertEquals("FPS --",new FrameRateMeter().sample(100,50,true));}
    @Test public void usesElapsedTimeRatherThanAssumingOneSecond(){FrameRateMeter m=new FrameRateMeter();m.sample(100,10,true);assertEquals("FPS 25.0",m.sample(2100,60,true));assertEquals("FPS 20.0",m.sample(3100,80,true));}
    @Test public void pauseClearsOldCountsBeforeResume(){FrameRateMeter m=new FrameRateMeter();m.sample(100,0,true);assertEquals("FPS --",m.sample(1100,25,false));assertEquals("FPS --",m.sample(9100,25,true));assertEquals("FPS 24.0",m.sample(10100,49,true));}
    @Test public void decoderCounterResetDoesNotDisplayNegativeFps(){FrameRateMeter m=new FrameRateMeter();m.sample(100,100,true);assertEquals("FPS --",m.sample(1100,2,true));assertEquals("FPS 30.0",m.sample(2100,32,true));}
    @Test public void noRenderedFramesWhilePlayingDisplaysZero(){FrameRateMeter m=new FrameRateMeter();m.sample(100,5,true);assertEquals("FPS 0.0",m.sample(1100,5,true));}
}
