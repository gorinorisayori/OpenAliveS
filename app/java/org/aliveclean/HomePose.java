package org.aliveclean;

/** Wallpaper position on the home screen and the movement to it. Free of Android classes, so the host can test it. */
final class HomePose {
    static final int MIN_MS=150,MAX_MS=3000;
    static final Settings DEFAULT=new Settings(.5f,.5f,1,700,70,0);
    /** Immutable; x and y are the centre of the visible part, in fractions of the wallpaper from its top left. */
    static final class Settings {
        final float x,y,zoom;
        final int ms,smooth,bounce;
        Settings(float x,float y,float zoom,int ms,int smooth,int bounce){
            this.x=limit(x,0,1,.5f);this.y=limit(y,0,1,.5f);this.zoom=limit(zoom,1,8,1);
            this.ms=Math.max(MIN_MS,Math.min(MAX_MS,ms));this.smooth=Math.max(0,Math.min(100,smooth));this.bounce=Math.max(0,Math.min(100,bounce));
        }
        Settings at(float x,float y,float zoom){return new Settings(x,y,zoom,ms,smooth,bounce);}
        boolean moved(){return Math.abs(x-.5f)>.0005f||Math.abs(y-.5f)>.0005f||zoom>1.0005f;}
    }
    private static float limit(float v,float lo,float hi,float fallback){return Float.isNaN(v)||Float.isInfinite(v)?fallback:Math.max(lo,Math.min(hi,v));}

    private Settings settings=DEFAULT;
    private float value,from,to;
    private long started;
    private boolean moving,waiting;
    void set(Settings next){settings=next;}
    /** False while the home screen shows the wallpaper as the other screens do; callers then skip all extra work. */
    boolean used(){return settings.moved();}
    boolean active(){return moving&&used();}
    void mode(int mode,boolean animate){
        float next=mode==2?1:0;
        if(!animate){to=next;finish();return;}
        if(next==to)return;
        from=value;to=next;moving=waiting=true;
    }
    void finish(){value=to;moving=false;}
    /** The movement starts with its first drawn frame, so nothing is lost while the screen is still off. */
    float sample(long now){
        if(!moving)return value;
        if(waiting){waiting=false;started=now;}
        float t=(now-started)/(settings.ms*1e6f);
        if(t>=1)finish();else value=from+(to-from)*ease(Math.max(0,t),settings.smooth/100f,settings.bounce/100f);
        return value;
    }
    static float ease(float t,float smooth,float bounce){
        float soft=t*t*t*(t*(t*6-15)+10),even=t+(soft-t)*smooth;
        float c=3,u=t-1,back=1+(c+1)*u*u*u+c*u*u;
        return even+(back-even)*bounce;
    }
    /** Visible part as left, top, width, height for a photo of this aspect at the last sampled progress. */
    float[] rect(float imageAspect,int width,int height){return rect(settings,value,imageAspect,width,height);}
    static float[] rect(Settings s,float progress,float imageAspect,int width,int height){
        PhotoViewport p=new PhotoViewport();p.dimensions(Math.max(1,Math.round(imageAspect*10000)),10000,width,height);
        float l=p.left(),t=p.top(),w=p.width(),h=p.height();
        if(progress==0)return new float[]{l,t,w,h};
        p.restore(s.x,s.y,s.zoom);
        float scale=(float)Math.pow(p.width()/w,progress),end=p.width()/w;
        // Moving the corner by the share of the size change keeps the zoom centre still.
        float share=Math.abs(1-end)<1e-4f?progress:(1-scale)/(1-end);
        w=Math.min(1,w*scale);h=Math.min(1,h*scale);
        return new float[]{inside(l+(p.left()-l)*share,w),inside(t+(p.top()-t)*share,h),w,h};
    }
    private static float inside(float start,float size){return Math.max(0,Math.min(1-size,start));}
}
