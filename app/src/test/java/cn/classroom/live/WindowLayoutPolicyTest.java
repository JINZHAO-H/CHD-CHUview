package cn.classroom.live;
import org.junit.Test;
import static org.junit.Assert.*;
public class WindowLayoutPolicyTest {
    @Test public void tabletLandscapeUsesTwoPanes(){assertTrue(WindowLayoutPolicy.useTwoPanes(1280,800));}
    @Test public void portraitAndPhoneKeepControlsInOneColumn(){assertFalse(WindowLayoutPolicy.useTwoPanes(800,1280));assertFalse(WindowLayoutPolicy.useTwoPanes(360,800));}
    @Test public void splitScreenUsesItsOwnWidth(){assertFalse(WindowLayoutPolicy.useTwoPanes(620,800));}
    @Test public void veryShortWindowDoesNotUseTwoPanes(){assertFalse(WindowLayoutPolicy.useTwoPanes(1280,300));}
    @Test public void tabletVideoIsNotCappedAtPhoneSize(){assertTrue(WindowLayoutPolicy.playerHeight(1280,700,true)>235);}
    @Test public void phoneKeepsRoomForControls(){assertTrue(WindowLayoutPolicy.playerHeight(360,600,false)<=270);}
    @Test public void chooserFitsSmallAndLargeWindows(){assertEquals(640,WindowLayoutPolicy.chooserWidth(1280));assertEquals(360,WindowLayoutPolicy.chooserWidth(360));assertTrue(WindowLayoutPolicy.chooserHeight(400)<400);assertEquals(900,WindowLayoutPolicy.chooserHeight(1600));}
}
