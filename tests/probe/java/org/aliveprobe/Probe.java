package org.aliveprobe;

import android.graphics.*;
import android.os.Build;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

/** Plain color wallpapers. They only differ in how the manifest declares them. */
public abstract class Probe extends WallpaperService {
    public static final class One extends Probe {public One(){super(1,0xffb91c1c);}}
    public static final class Two extends Probe {public Two(){super(2,0xff15803d);}}
    public static final class Three extends Probe {public Three(){super(3,0xff1d4ed8);}}
    private final int number,color;
    Probe(int number,int color){this.number=number;this.color=color;}
    @Override public Engine onCreateEngine(){return new Plain();}

    private final class Plain extends Engine {
        private String name;
        @Override public void onCreate(SurfaceHolder holder){
            super.onCreate(holder);name="w"+number+(isPreview()?" preview":" REAL")+" #"+Integer.toHexString(hashCode()&0xfff);
            Log.add(Probe.this,name+" created"+(Build.VERSION.SDK_INT>=34?" flags "+getWallpaperFlags():""));
        }
        @Override public void onSurfaceChanged(SurfaceHolder holder,int format,int width,int height){super.onSurfaceChanged(holder,format,width,height);Log.add(Probe.this,name+" surface "+width+"x"+height);draw();}
        @Override public void onSurfaceRedrawNeeded(SurfaceHolder holder){super.onSurfaceRedrawNeeded(holder);draw();}
        @Override public void onVisibilityChanged(boolean visible){Log.add(Probe.this,name+(visible?" visible":" hidden"));if(visible)draw();}
        @Override public void onDestroy(){Log.add(Probe.this,name+" destroyed");super.onDestroy();}
        private void draw(){
            Canvas canvas=null;
            try{
                canvas=getSurfaceHolder().lockCanvas();if(canvas==null)return;
                canvas.drawColor(color);Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);paint.setColor(Color.WHITE);paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(canvas.getWidth()*.5f);canvas.drawText(""+number,canvas.getWidth()/2f,canvas.getHeight()*.55f,paint);
            }catch(RuntimeException error){Log.add(Probe.this,name+" draw failed "+error);}
            finally{if(canvas!=null)getSurfaceHolder().unlockCanvasAndPost(canvas);}
        }
    }
}
