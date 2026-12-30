package org.aliveclean;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.File;

/** Position of the wallpaper on the home screen, and speed and curve of the movement to it. Edits the preview options only. */
public final class HomePositionActivity extends Activity implements TextureView.SurfaceTextureListener {
    private static final int SPEED=0,SMOOTH=1,BOUNCE=2,ZOOM=3;
    private static final String[] NAMES={"Speed","Smoothness","Bounce","Zoom"};
    private static final int TOP_ZOOM=3;
    private SharedPreferences draft;
    private HomePose.Settings settings,original;
    private final PhotoViewport viewport=new PhotoViewport();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final SeekBar[] sliders=new SeekBar[4];
    private final TextView[] values=new TextView[4],tabs=new TextView[2];
    private RenderLoop renderer;
    private Surface surface;
    private TextureView preview;
    private int mode=2;
    private boolean binding;
    private final Runnable toHome=()->show(2,true);

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        draft=getSharedPreferences(SceneOptions.DRAFT,0);
        SceneOptions options=new SceneOptions(draft);settings=original=options.homePose;
        if(state!=null){
            original=new HomePose.Settings(state.getFloat("x"),state.getFloat("y"),state.getFloat("zoom"),state.getInt("ms"),state.getInt("smooth"),state.getInt("bounce"));
            mode=state.getInt("mode",2);
        }
        getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);getWindow().getDecorView().setSystemUiVisibility(0);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Color.BLACK);setContentView(root);VivoUi.fitSystemBars(root);
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);top.setPadding(dp(16),dp(8),dp(16),dp(8));root.addView(top,new LinearLayout.LayoutParams(-1,dp(56)));
        TextView cancel=button("Cancel",false);top.addView(cancel,new LinearLayout.LayoutParams(dp(76),-1));cancel.setOnClickListener(v->cancel());
        top.addView(text("Home position",18),new LinearLayout.LayoutParams(0,-1,1));
        TextView done=button("Done",true);top.addView(done,new LinearLayout.LayoutParams(dp(76),-1));done.setOnClickListener(v->{store();finish();});

        Point screen=new Point();getWindowManager().getDefaultDisplay().getRealSize(screen);
        final float ratio=(float)screen.x/screen.y;
        FrameLayout slot=new FrameLayout(this){@Override protected void onMeasure(int ws,int hs){
            super.onMeasure(ws,hs);int h=Math.max(1,getMeasuredHeight()-dp(8)),w=Math.min(getMeasuredWidth()-dp(32),Math.round(h*ratio));h=Math.round(w/ratio);
            preview.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(h,MeasureSpec.EXACTLY));
        }};
        preview=new TextureView(this);preview.setSurfaceTextureListener(this);preview.setContentDescription("Wallpaper preview; pinch to zoom, drag to move");
        slot.addView(preview,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));root.addView(slot,new LinearLayout.LayoutParams(-1,0,1));
        TextView hint=text("Pinch to zoom, then drag to move",12);hint.setTextColor(0xffbdbdbd);root.addView(hint,new LinearLayout.LayoutParams(-1,dp(24)));

        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);root.addView(row,new LinearLayout.LayoutParams(-1,dp(42)));
        String[] names={"Lock","Home","Play","Reset"};Runnable[] clicks={()->show(1,true),()->show(2,true),()->play(),()->reset()};
        for(int i=0;i<4;i++){
            final Runnable click=clicks[i];TextView b=button(names[i],false);b.setTextSize(14);if(i<2)tabs[i]=b;
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(74),dp(34));lp.setMargins(dp(5),0,dp(5),0);row.addView(b,lp);b.setOnClickListener(v->{main.removeCallbacks(toHome);click.run();});
        }
        for(int i=0;i<4;i++)slider(root,i);
        installGestures();
        renderer=new RenderLoop(this,SceneOptions.DRAFT);renderer.mode(mode,false);
        measure(720,1440,screen.x,screen.y);bind();highlight();
        loadSize(options,screen);
    }
    /** Photos can move within their own size; everything else is drawn for the screen and needs some zoom first. */
    private void loadSize(SceneOptions options,Point screen){
        boolean livePhoto=options.vivo==null&&options.livePhoto(2);
        if(!livePhoto&&options.cosmic!=0||options.vivo!=null){measure(screen.x,screen.y,screen.x,screen.y);return;}
        File file=new File(getFilesDir(),livePhoto?options.livePhotos[2]:options.followLock?options.photo:options.homePhoto);
        if(!file.isFile())return;
        new Thread(()->{try{
            int[] size=new int[2];
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(file),(decoder,info,source)->{
                size[0]=info.getSize().getWidth();size[1]=info.getSize().getHeight();float scale=Math.min(1,64f/Math.max(size[0],size[1]));
                decoder.setTargetSize(Math.max(1,Math.round(size[0]*scale)),Math.max(1,Math.round(size[1]*scale)));
            }).recycle();
            runOnUiThread(()->{if(!isDestroyed())measure(size[0],size[1],screen.x,screen.y);});
        }catch(Exception e){android.util.Log.w("AliveClean","Photo size unavailable",e);}},"HomePositionPhoto").start();
    }
    private void measure(int w,int h,int screenW,int screenH){viewport.restore(settings.x,settings.y,settings.zoom);viewport.dimensions(w,h,screenW,screenH);}

    private void installGestures(){
        ScaleGestureDetector scale=new ScaleGestureDetector(this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector d){viewport.scale(d.getScaleFactor(),d.getFocusX()/preview.getWidth(),d.getFocusY()/preview.getHeight());return true;}
        });
        preview.setOnTouchListener(new View.OnTouchListener(){
            float lastX,lastY;int fingers;
            @Override public boolean onTouch(View view,MotionEvent e){
                int action=e.getActionMasked();
                if(action==MotionEvent.ACTION_DOWN){main.removeCallbacks(toHome);if(mode!=2)show(2,false);}
                scale.onTouchEvent(e);
                float x=0,y=0;int count=0;
                for(int i=0;i<e.getPointerCount();i++){if(action==MotionEvent.ACTION_POINTER_UP&&i==e.getActionIndex())continue;x+=e.getX(i);y+=e.getY(i);count++;}
                x/=Math.max(1,count);y/=Math.max(1,count);
                if(action==MotionEvent.ACTION_MOVE&&count==fingers)viewport.drag((x-lastX)/preview.getWidth(),(y-lastY)/preview.getHeight());
                lastX=x;lastY=y;fingers=count;
                change(settings.at(viewport.centerX(),viewport.centerY(),viewport.zoom()));
                if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){fingers=0;store();}
                return true;
            }
        });
    }
    private void change(HomePose.Settings next){settings=next;renderer.homePose(next);bind();}
    private void store(){SceneOptions.writePose(draft.edit(),settings).apply();}
    private void cancel(){settings=original;store();finish();}
    private void reset(){viewport.reset();change(settings.at(.5f,.5f,1));store();}
    private void show(int next,boolean animate){mode=next;renderer.mode(next,animate);highlight();}
    /** From the lock screen's position to this one, as after unlocking. */
    private void play(){main.removeCallbacks(toHome);show(1,false);main.postDelayed(toHome,450);}

    private void slider(LinearLayout parent,int index){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(18),0,dp(18),0);parent.addView(row,new LinearLayout.LayoutParams(-1,dp(38)));
        TextView name=text(NAMES[index],14);name.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);row.addView(name,new LinearLayout.LayoutParams(dp(92),-1));
        SeekBar bar=sliders[index]=new SeekBar(this);bar.setMax(100);bar.setContentDescription(NAMES[index]);
        bar.setThumbTintList(ColorStateList.valueOf(0xff70aeff));bar.setProgressTintList(ColorStateList.valueOf(0xff70aeff));row.addView(bar,new LinearLayout.LayoutParams(0,-1,1));
        TextView value=values[index]=text("",13);value.setTextColor(0xffbdbdbd);value.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);row.addView(value,new LinearLayout.LayoutParams(dp(50),-1));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int p,boolean user){
                if(binding)return;
                HomePose.Settings o=settings;
                if(index==ZOOM){
                    main.removeCallbacks(toHome);if(mode!=2)show(2,false);
                    viewport.restore(o.x,o.y,1+p/100f*(TOP_ZOOM-1));change(o.at(viewport.centerX(),viewport.centerY(),viewport.zoom()));
                }else change(new HomePose.Settings(o.x,o.y,o.zoom,index==SPEED?milliseconds(p):o.ms,index==SMOOTH?p:o.smooth,index==BOUNCE?p:o.bounce));
            }
            public void onStopTrackingTouch(SeekBar s){store();if(index!=ZOOM)play();}
        });
    }
    // Equal steps feel equal: every step changes the time by the same share.
    private static int milliseconds(int progress){return (int)Math.round(HomePose.MAX_MS*Math.pow((double)HomePose.MIN_MS/HomePose.MAX_MS,progress/100.));}
    private static int progress(int ms){return (int)Math.round(100*Math.log((double)ms/HomePose.MAX_MS)/Math.log((double)HomePose.MIN_MS/HomePose.MAX_MS));}
    private void bind(){
        binding=true;
        sliders[SPEED].setProgress(progress(settings.ms));sliders[SMOOTH].setProgress(settings.smooth);sliders[BOUNCE].setProgress(settings.bounce);
        sliders[ZOOM].setProgress(Math.round((settings.zoom-1)*100/(TOP_ZOOM-1)));
        java.util.Locale l=java.util.Locale.US;
        values[SPEED].setText(String.format(l,"%.1f s",settings.ms/1000f));values[SMOOTH].setText(settings.smooth+"%");values[BOUNCE].setText(settings.bounce+"%");values[ZOOM].setText(String.format(l,"%.1f×",settings.zoom));
        binding=false;
    }
    private void highlight(){for(int i=0;i<2;i++){tabs[i].setTextColor(mode==i+1?0xff70aeff:Color.WHITE);tabs[i].setSelected(mode==i+1);}}
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private TextView text(String label,int size){TextView v=new TextView(this);v.setText(label);v.setTextColor(Color.WHITE);v.setTextSize(size);v.setGravity(Gravity.CENTER);return v;}
    private TextView button(String label,boolean primary){TextView v=text(label,16);GradientDrawable d=new GradientDrawable();d.setColor(primary?0xff1676ff:0xff292929);d.setCornerRadius(dp(24));v.setBackground(d);return v;}

    @Override public void onSurfaceTextureAvailable(SurfaceTexture texture,int width,int height){surface=new Surface(texture);renderer.attach(surface,width,height);}
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture texture,int width,int height){renderer.attach(surface,width,height);}
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture texture){renderer.detach();if(surface!=null){surface.release();surface=null;}return true;}
    @Override public void onSurfaceTextureUpdated(SurfaceTexture texture){}
    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);store();HomePose.Settings o=original;
        state.putFloat("x",o.x);state.putFloat("y",o.y);state.putFloat("zoom",o.zoom);state.putInt("ms",o.ms);state.putInt("smooth",o.smooth);state.putInt("bounce",o.bounce);state.putInt("mode",mode);
    }
    @Override protected void onResume(){super.onResume();renderer.visible(true);}
    @Override protected void onPause(){main.removeCallbacks(toHome);renderer.visible(false);super.onPause();}
    @Override protected void onDestroy(){main.removeCallbacksAndMessages(null);renderer.close();super.onDestroy();}
    @Override public void onBackPressed(){cancel();}
}
