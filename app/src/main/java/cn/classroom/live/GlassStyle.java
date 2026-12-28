package cn.classroom.live;

import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.View;
import com.google.android.material.card.MaterialCardView;

/** Static architectural light is redrawn beneath translucent controls; video is untouched. */
final class GlassStyle {
    static void scene(Canvas c,int width,int height,boolean night){
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        int[] colors=night?new int[]{0xff171717,0xff505050,0xff222222,0xff353535,0xff171717}:new int[]{0xffeeeeee,0xffc9c9c9,0xffe8e8e8,0xffbdbdbd,0xffe2e2e2};
        p.setShader(new LinearGradient(0,0,width,height,colors,new float[]{0,.24f,.49f,.72f,1},Shader.TileMode.CLAMP));c.drawRect(0,0,width,height,p);
    }
    static Drawable background(View view){return new Surface(view,0,0);}
    static Drawable control(View view,float radius,boolean primary){
        Surface face=new Surface(view,radius,primary?2:1);
        GradientDrawable mask=new GradientDrawable();mask.setColor(Color.WHITE);mask.setCornerRadius(radius);
        return new RippleDrawable(ColorStateList.valueOf(ThemeMode.isNight(view.getContext())?0x33ffffff:0x22000000),face,mask);
    }
    static final class Card extends MaterialCardView {
        private final Surface face;
        Card(android.content.Context context){super(context);setWillNotDraw(false);face=new Surface(this,0,1);setCardBackgroundColor(Color.TRANSPARENT);}
        @Override protected void onDraw(Canvas canvas){face.radius=getRadius();face.setBounds(0,0,getWidth(),getHeight());face.draw(canvas);super.onDraw(canvas);}
    }
    private static final class Surface extends Drawable {
        final View owner;final int mode;float radius;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        Surface(View owner,float radius,int mode){this.owner=owner;this.radius=radius;this.mode=mode;}
        @Override public void draw(Canvas canvas){
            Rect b=getBounds();if(b.isEmpty())return;boolean night=ThemeMode.isNight(owner.getContext());
            if(mode==0){scene(canvas,b.width(),b.height(),night);return;}
            float density=owner.getResources().getDisplayMetrics().density;
            RectF rect=new RectF(b);rect.inset(density*.6f,density*.6f);Path path=new Path();path.addRoundRect(rect,radius,radius,Path.Direction.CW);
            int save=canvas.save();canvas.clipPath(path);
            if(mode==2){paint.setShader(new LinearGradient(0,0,0,b.height(),night?0xfffafafa:0xff242424,night?0xffdedede:0xff090909,Shader.TileMode.CLAMP));canvas.drawRect(rect,paint);}
            else {
                int[] xy=new int[2];owner.getLocationInWindow(xy);View root=owner.getRootView();
                int layer=canvas.save();canvas.translate(-xy[0],-xy[1]);scene(canvas,Math.max(root.getWidth(),b.width()),Math.max(root.getHeight(),b.height()),night);canvas.restoreToCount(layer);
                paint.setShader(new LinearGradient(0,0,b.width(),b.height(),night?0x404b4b4b:0xaaffffff,night?0x28202020:0x60ffffff,Shader.TileMode.CLAMP));canvas.drawRect(rect,paint);
            }
            canvas.restoreToCount(save);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(density);
            paint.setShader(new LinearGradient(0,0,b.width()*.35f,b.height(),new int[]{0xdfffffff,0x50ffffff,night?0x35ffffff:0x90ffffff},null,Shader.TileMode.CLAMP));canvas.drawRoundRect(rect,radius,radius,paint);
            RectF inset=new RectF(rect);inset.inset(density*1.5f,density*1.5f);paint.setStrokeWidth(density*.6f);paint.setShader(new LinearGradient(0,0,0,Math.max(density*24,b.height()*.25f),0x60ffffff,0x00ffffff,Shader.TileMode.CLAMP));canvas.drawRoundRect(inset,Math.max(0,radius-density),Math.max(0,radius-density),paint);
            paint.setStyle(Paint.Style.FILL);paint.setShader(null);
        }
        @Override public void setAlpha(int value){}
        @Override public void setColorFilter(ColorFilter filter){}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
