package org.aliveclean;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Four arrows from the center, for the home screen position. */
final class MoveIcon extends Drawable {
    private final Paint line=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int size;
    MoveIcon(int size){this.size=size;line.setColor(Color.WHITE);line.setStyle(Paint.Style.STROKE);line.setStrokeWidth(size/13f);line.setStrokeCap(Paint.Cap.ROUND);line.setStrokeJoin(Paint.Join.ROUND);}
    @Override public void draw(Canvas canvas){
        Rect b=getBounds();float r=Math.min(b.width(),b.height())*.42f,head=r*.32f;Path arrow=new Path();
        arrow.moveTo(0,0);arrow.lineTo(0,-r);arrow.moveTo(-head,head-r);arrow.lineTo(0,-r);arrow.lineTo(head,head-r);
        canvas.save();canvas.translate(b.exactCenterX(),b.exactCenterY());for(int i=0;i<4;i++){canvas.drawPath(arrow,line);canvas.rotate(90);}canvas.restore();
    }
    @Override public int getIntrinsicWidth(){return size;}
    @Override public int getIntrinsicHeight(){return size;}
    @Override public void setAlpha(int alpha){line.setAlpha(alpha);}
    @Override public void setColorFilter(ColorFilter filter){line.setColorFilter(filter);}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
