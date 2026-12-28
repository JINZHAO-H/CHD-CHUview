package cn.classroom.live;

import android.content.Context;
import android.util.AttributeSet;
import android.view.*;
import android.widget.SeekBar;
import androidx.media3.ui.PlayerView;

/** Gestures transform only the video surface, leaving playback controls readable. */
@androidx.media3.common.util.UnstableApi
public final class ZoomPlayerView extends PlayerView {
    private final VideoZoom zoom=new VideoZoom();
    private final ScaleGestureDetector scaleDetector;
    private final GestureDetector taps;
    private final int slop;
    private boolean enabled,claimed,controlTouch,dragging;
    private float downX,downY,lastX,lastY;
    interface ZoomListener {void onZoomChanged(float scale);}
    private ZoomListener zoomListener;
    public ZoomPlayerView(Context context){this(context,null);}
    public ZoomPlayerView(Context context,AttributeSet attrs){
        super(context,attrs);setClipChildren(false);setClipToPadding(false);
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
        scaleDetector=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector detector){
                zoom.zoom(detector.getScaleFactor(),detector.getFocusX()-getWidth()/2f,detector.getFocusY()-getHeight()/2f);
                applyZoom();return true;
            }
        });
        scaleDetector.setQuickScaleEnabled(false);
        taps=new GestureDetector(context,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(android.view.MotionEvent e){return true;}
            @Override public boolean onDoubleTap(android.view.MotionEvent e){claim(e);resetZoom();return true;}
        });
        View surface=getVideoSurfaceView();
        if(surface!=null)surface.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol||b-t!=ob-ot)resetZoom();});
    }
    public void setZoomEnabled(boolean value){if(enabled!=value){enabled=value;resetZoom();}}
    public void resetZoom(){zoom.reset();applyZoom();}
    void setZoomListener(ZoomListener listener){zoomListener=listener;listener.onZoomChanged(zoom.scale);}
    @Override protected void dispatchDraw(android.graphics.Canvas canvas){
        int save=canvas.save();canvas.clipRect(0,0,getWidth(),getHeight());super.dispatchDraw(canvas);canvas.restoreToCount(save);
    }
    float zoomScale(){return zoom.scale;}
    private void applyZoom(){
        View surface=getVideoSurfaceView();if(surface==null)return;
        // Let the enlarged texture fill letterboxing, but clip at the PlayerView boundary.
        if(surface.getParent() instanceof ViewGroup){ViewGroup frame=(ViewGroup)surface.getParent();frame.setClipChildren(false);frame.setClipToPadding(false);}
        zoom.constrain(surface.getWidth(),surface.getHeight(),getWidth(),getHeight());
        surface.setScaleX(zoom.scale);surface.setScaleY(zoom.scale);surface.setTranslationX(zoom.x);surface.setTranslationY(zoom.y);
        if(zoomListener!=null)zoomListener.onZoomChanged(zoom.scale);
    }
    private void claim(android.view.MotionEvent event){
        if(claimed)return;claimed=true;
        android.view.MotionEvent cancel=android.view.MotionEvent.obtain(event);cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();
        if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
        hideController();
    }
    private boolean hitsControl(View view,float x,float y){
        if(view.getVisibility()!=VISIBLE)return false;
        if(view!=this&&(view.isClickable()||view instanceof SeekBar)&&view.isEnabled())return true;
        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;
            for(int i=group.getChildCount()-1;i>=0;i--){View child=group.getChildAt(i);float cx=x-child.getLeft(),cy=y-child.getTop();
                if(cx>=0&&cy>=0&&cx<child.getWidth()&&cy<child.getHeight()&&hitsControl(child,cx,cy))return true;
            }
        }return false;
    }
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent event){
        if(!enabled)return super.dispatchTouchEvent(event);
        int action=event.getActionMasked();
        if(action==android.view.MotionEvent.ACTION_DOWN){
            claimed=false;dragging=false;controlTouch=hitsControl(this,event.getX(),event.getY());
            downX=lastX=event.getX();downY=lastY=event.getY();
        }
        if(controlTouch)return super.dispatchTouchEvent(event);
        if(event.getPointerCount()>1)claim(event);
        scaleDetector.onTouchEvent(event);
        // A pinch must not count as the first tap of a double-tap gesture.
        if(event.getPointerCount()>1){android.view.MotionEvent cancel=android.view.MotionEvent.obtain(event);cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);taps.onTouchEvent(cancel);cancel.recycle();}
        else if(!claimed)taps.onTouchEvent(event);
        if(action==android.view.MotionEvent.ACTION_MOVE&&event.getPointerCount()==1&&zoom.scale>1f){
            if(!dragging&&Math.hypot(event.getX()-downX,event.getY()-downY)>slop){dragging=true;claim(event);}
            if(dragging){zoom.pan(event.getX()-lastX,event.getY()-lastY);applyZoom();}
        }
        // After lifting one finger, start the next drag from the remaining finger.
        int remaining=action==android.view.MotionEvent.ACTION_POINTER_UP?(event.getActionIndex()==0?1:0):0;
        lastX=event.getX(remaining);lastY=event.getY(remaining);
        if(action==android.view.MotionEvent.ACTION_POINTER_UP){downX=lastX;downY=lastY;dragging=false;}
        boolean handled=claimed||super.dispatchTouchEvent(event);
        if(action==android.view.MotionEvent.ACTION_UP||action==android.view.MotionEvent.ACTION_CANCEL){
            if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);claimed=false;dragging=false;
        }
        return handled;
    }
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);if(zoom!=null)resetZoom();}
}
