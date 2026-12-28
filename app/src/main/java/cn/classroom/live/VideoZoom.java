package cn.classroom.live;

/** Center-relative video transform, bounded to keep the image inside the viewport. */
final class VideoZoom {
    float scale=1f,x=0f,y=0f;
    void reset(){scale=1f;x=0f;y=0f;}
    void zoom(float factor,float focusX,float focusY){
        if(Float.isNaN(factor)||Float.isInfinite(factor)||factor<=0)return;
        float next=Math.max(1f,Math.min(4f,scale*factor)),ratio=next/scale;
        x=focusX+(x-focusX)*ratio;y=focusY+(y-focusY)*ratio;scale=next;
    }
    void pan(float dx,float dy){x+=dx;y+=dy;}
    void constrain(int videoW,int videoH,int viewportW,int viewportH){
        float maxX=Math.max(0,(videoW*scale-viewportW)/2f),maxY=Math.max(0,(videoH*scale-viewportH)/2f);
        x=Math.max(-maxX,Math.min(maxX,x));y=Math.max(-maxY,Math.min(maxY,y));
        if(scale<=1f)reset();
    }
}
