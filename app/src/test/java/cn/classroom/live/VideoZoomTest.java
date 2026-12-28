package cn.classroom.live;
import org.junit.Test;
import static org.junit.Assert.*;
public class VideoZoomTest {
    @Test public void zoomStaysBetweenOneAndFour(){VideoZoom z=new VideoZoom();z.zoom(10,0,0);assertEquals(4,z.scale,0);z.zoom(.01f,0,0);z.constrain(100,100,100,100);assertEquals(1,z.scale,0);assertEquals(0,z.x,0);}
    @Test public void focusRemainsAnchored(){VideoZoom z=new VideoZoom();z.zoom(2,40,20);assertEquals(-40,z.x,0);assertEquals(-20,z.y,0);}
    @Test public void panCannotExposeOutsideVideo(){VideoZoom z=new VideoZoom();z.zoom(2,0,0);z.pan(999,-999);z.constrain(800,450,1000,600);assertEquals(300,z.x,0);assertEquals(-150,z.y,0);}
    @Test public void letterboxedAxisStaysCentered(){VideoZoom z=new VideoZoom();z.zoom(1.2f,100,100);z.pan(500,500);z.constrain(800,450,1000,800);assertEquals(0,z.x,0);assertEquals(0,z.y,0);}
    @Test public void invalidScaleIsIgnored(){VideoZoom z=new VideoZoom();z.zoom(Float.NaN,0,0);z.zoom(Float.POSITIVE_INFINITY,0,0);z.zoom(-2,0,0);assertEquals(1,z.scale,0);}
}
