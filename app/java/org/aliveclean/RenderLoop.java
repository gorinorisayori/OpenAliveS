package org.aliveclean;

import android.content.Context;
import android.graphics.*;
import android.opengl.*;
import android.os.*;
import android.util.Log;
import android.view.Surface;
import android.view.Choreographer;
import java.io.*;
import java.nio.ByteBuffer;

/** All EGL, native handles and textures belong to this single worker. */
final class RenderLoop {
    private final Context context;
    private final android.content.SharedPreferences preferences;
    private final HandlerThread thread=new HandlerThread("AliveGL");
    private final Handler handler;
    private EGLDisplay display=EGL14.EGL_NO_DISPLAY;
    private EGLContext egl=EGL14.EGL_NO_CONTEXT;
    private EGLSurface window=EGL14.EGL_NO_SURFACE;
    private long scene;
    private WallpaperRenderer cosmic;
    private StereoSensor stereoSensor;
    private SceneOptions renderedOptions;
    private boolean stereoAodAnimation=true;
    private VivoEngineScene vivo;
    private final HomePose pose=new HomePose();
    private final GlStateGuard guard=new GlStateGuard();
    private WallpaperStage stage;
    private float[] shown;
    private Runnable retry=()->{};
    private boolean homeStaged;
    private boolean vivoDarkWallpaper;
    private float vivoAodMask=.5f;
    private long cosmicUntil;
    private boolean cosmicContinuousAod,cosmicContinuousHome,sailContinuousAod;
    private Surface attachedSurface;
    private SceneMotion motion;
    private TextureMotion textureMotion;
    private FrameMotion frameMotion;
    private final FrameSample frameSample=new FrameSample();
    private MaskFrames masks;
    private Choreographer choreographer;
    private final VsyncPacer pacer=new VsyncPacer();
    private boolean framePosted;
    private long frameTime;
    private int photo,decorator,width,height,mode=1;
    private final int[] auxiliary=new int[7];
    private int homeWidth,homeHeight;
    private float aspect=1;
    private boolean visible=true;
    private boolean backdropCovered;
    private boolean stateReported;
    private long clockToken,seenClockToken;
    private long modeChangedAt=SystemClock.uptimeMillis();
    private final Runnable clockFallback=()->reportClock(false);
    private final AodMotionWindow aodMotion=new AodMotionWindow();
    private final boolean preview;
    private AodRegion aodRegion;
    private int displayId;
    private volatile boolean closed;
    private final Runnable renderTask=()->render(frameTime);
    // Queue GL work after all animation callbacks for this vsync have run.
    private final Choreographer.FrameCallback frame=this::onVsync;
    private final Runnable reloadTask=()->reloadScene();
    private final Runnable cropTask=()->applyPendingCrop();
    private final Object cropLock=new Object();
    private float pendingCropX=.5f,pendingCropY=.5f,pendingCropZoom=1;
    private boolean cropQueued,cropFinal;
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener changes=(p,key)->{if(key!=null&&key.startsWith(SceneOptions.POSE))readPose();else reload();};
    RenderLoop(Context context){this(context,SceneOptions.APPLIED);}
    RenderLoop(Context context,String name){this.context=context.getApplicationContext();preview=SceneOptions.DRAFT.equals(name);preferences=context.getSharedPreferences(name,0);thread.start();handler=new Handler(thread.getLooper());preferences.registerOnSharedPreferenceChangeListener(changes);}
    void attach(Surface surface,int w,int h){handler.post(()->start(surface,w,h,0));}
    /** The first use of the Vivo engine unpacks it, which a busy phone may not finish in time. Without another try the wallpaper would stay black. */
    private void start(Surface surface,int w,int h,int attempt){
        handler.removeCallbacks(retry);release();if(closed||!surface.isValid()||w<1||h<1)return;
        try{init(surface,w,h);schedule();}
        catch(Exception e){
            Log.e("AliveClean","Renderer initialization failed",e);release();
            if(attempt<2){retry=()->start(surface,w,h,attempt+1);handler.postDelayed(retry,1000);}
        }
    }
    void touch(int action,float x,float y){handler.post(()->{if(vivo!=null){float[] r=shown;if(r==null)vivo.touch(action,x,y);else vivo.touch(action,r[0]+x*r[2],r[1]+y*r[3]);}if(cosmic!=null&&action==0){cosmic.interaction();schedule();}});}
    /** Position while a finger or slider moves in the editor; the stored one follows later. */
    void homePose(HomePose.Settings value){handler.post(()->{pose.set(value);schedule();});}
    private void readPose(){if(!closed)homePose(new SceneOptions(preferences).homePose);}
    void vivoDarkWallpaper(boolean dark){handler.post(()->{vivoDarkWallpaper=dark;if(vivo!=null){vivo.darkWallpaper(dark,renderingVisible());schedule();}});}
    void vivoCrop(float x,float y,float zoom){
        queueCrop(x,y,zoom,false);
    }
    void vivoCropNow(float x,float y,float zoom){
        queueCrop(x,y,zoom,true);
    }
    private void queueCrop(float x,float y,float zoom,boolean finish){
        synchronized(cropLock){
            if(closed)return;pendingCropX=x;pendingCropY=y;pendingCropZoom=zoom;cropFinal=finish;
            if(finish){handler.removeCallbacks(cropTask);cropQueued=true;handler.post(cropTask);}
            else if(!cropQueued){cropQueued=true;handler.postDelayed(cropTask,16);}
        }
    }
    private void applyPendingCrop(){
        PhotoViewport p=new PhotoViewport();boolean finish;
        synchronized(cropLock){cropQueued=false;p.restore(pendingCropX,pendingCropY,pendingCropZoom);finish=cropFinal;}
        if(vivo==null)return;
        try{vivo.crop(p,finish);schedule();}
        catch(Exception e){Log.w("AliveClean","Vivo crop failed",e);}
    }
    void detach(){handler.post(()->{handler.removeCallbacks(retry);release();attachedSurface=null;});}
    void mode(int next){mode(next,true);}
    void clockTransition(long token){handler.post(()->{
        if(preview||token==seenClockToken)return;
        handler.removeCallbacks(clockFallback);seenClockToken=token;clockToken=token;
        if(token!=0){
            if(renderingVisible())schedule();
            else if(mode==1&&!backdropCovered)handler.postDelayed(clockFallback,600);
            else reportClock(false);
        }
    });}
    private void reportClock(boolean submitted){
        handler.removeCallbacks(clockFallback);
        long token=clockToken;clockToken=0;
        if(token!=0&&!preview){{if(Diagnostics.TRACE)Log.i("AliveClean","Frame clock token="+token+" submitted="+submitted);}SceneChannel.frameReady(token,submitted);}
    }
    void aodRegion(AodRegion region,int display){
        if(region==null||region.displayId!=display)return;
        handler.post(()->{displayId=display;aodRegion=region;applyAodRegion();schedule();});
    }
    private void applyAodRegion(){
        if(cosmic!=null&&aodRegion!=null&&aodRegion.fits(displayId,width,height))cosmic.motion().follow(aodRegion.sceneX(),aodRegion.sceneY());
        if(motion!=null&&aodRegion!=null&&aodRegion.fits(displayId,width,height)){
            if(frameMotion==null)motion.followClock(aodRegion.sceneX(),aodRegion.sceneY());
            else frameMotion.followClock(aodRegion.sceneX(),aodRegion.sceneY());
        }
    }
    private void finishAwakePose(){
        pose.finish();
        if(vivo!=null)vivo.finish();
        if(cosmic!=null)cosmic.motion().finish();
        if(textureMotion!=null)textureMotion.finish();
        if(frameMotion!=null)frameMotion.finish();
        if(motion!=null)motion.finish();
    }
    void mode(int next,boolean animate){mode(next,animate,Float.NaN,Float.NaN);}
    void mode(int next,boolean animate,float nightLevel,float aodMask){handler.post(()->{
        boolean lightSnapshot=(nightLevel==1f||nightLevel==.76f)&&aodMask>=0&&aodMask<1;
        if(lightSnapshot){vivoDarkWallpaper=nightLevel<1;vivoAodMask=aodMask;}
        if(mode!=next){
            long nowUptime=SystemClock.uptimeMillis();
            if(next==0&&mode!=0&&!renderingVisible()&&nowUptime-modeChangedAt>1500L)finishAwakePose();
            modeChangedAt=nowUptime;
            stateReported=false;frameSample.clear();if(next==0)aodMotion.enter(System.nanoTime());else aodMotion.leave();
        }
        if(cosmic!=null&&mode!=next){if(cosmicMode(mode)!=cosmicMode(next))cosmic.motion().change(cosmicMode(next),animate);cosmicUntil=System.nanoTime()+5_000_000_000L;}
        // Apply the wake target and scene together, before any frame can be submitted.
        if(vivo!=null&&(mode!=next||lightSnapshot)){vivo.transition(next,animate,vivoDarkWallpaper?.76f:1f,vivoAodMask);vivo.visible(renderingVisible());}
        if(mode!=next||!animate)pose.mode(next,animate);
        mode=next;updateCosmicLifecycle();if(textureMotion!=null){textureMotion.change(next,animate);textureMotion.pause(next==0&&!renderingVisible());}if(motion!=null){if(frameMotion!=null){frameMotion.change(next,motion);if(!animate)frameMotion.finish();if(!renderingVisible())frameMotion.pause(true);}motion.change(next);if(!animate)motion.finish();if(!renderingVisible())motion.pause(true);}schedule();
    });}
    /** An AOD effect shows the live wallpaper as it is on the lock screen, not its own small and dark AOD look. */
    private int cosmicMode(int scene){return scene==0&&renderedOptions!=null&&(renderedOptions.liveAod>=0||renderedOptions.livePhoto(0))?1:scene;}
    private boolean renderingVisible(){return visible&&!backdropCovered;}
    void backdrop(boolean covered){handler.post(()->{if(preview||backdropCovered==covered)return;backdropCovered=covered;updateRenderActivity();});}
    void visible(boolean value){handler.post(()->{if(visible==value)return;visible=value;updateRenderActivity();});}
    private void updateRenderActivity(){
        boolean active=renderingVisible();
        if(active&&reloadPending)reloadScene();
        if(vivo!=null)vivo.visible(active);if(cosmic!=null)cosmic.motion().pause();updateCosmicLifecycle();
        if(textureMotion!=null)textureMotion.pause(!active&&mode==0);
        if(motion!=null)motion.pause(!active);if(frameMotion!=null)frameMotion.pause(!active);stopFrames();
        if(active){
            if(mode==2&&SystemClock.uptimeMillis()-modeChangedAt>1500L)finishAwakePose();
            long now=System.nanoTime();if(mode==0)aodMotion.enter(now);cosmicUntil=now+5_000_000_000L;
            pacer.reset();schedule();
        }else{frameSample.clear();if(clockToken!=0&&(mode!=1||backdropCovered))reportClock(false);}
    }
    void resumeDisplay(){handler.post(()->{
        if(!renderingVisible())return;
        if(vivo!=null)vivo.visible(true);
        if(cosmic!=null)cosmic.interaction();
        // A pending vsync may belong to the previous display power state.
        // Re-arm once per display-state change, not on every sensor sample.
        stopFrames();pacer.reset();schedule();
    });}
    private boolean reloadPending;
    void reload(){if(!closed){handler.removeCallbacks(reloadTask);handler.post(reloadTask);}}
    private void reloadScene(){if(scene==0&&cosmic==null&&vivo==null)return;
        // Editors behind the current page share its draft. They load it when they are shown again, not all at once.
        if(preview&&!visible){reloadPending=true;return;}
        reloadPending=false;try{
        SceneOptions options=new SceneOptions(preferences);
        if(cosmic instanceof StereoRenderer&&renderedOptions!=null&&options.cosmic==renderedOptions.cosmic&&options.cosmicKeepLock==renderedOptions.cosmicKeepLock&&options.sameLiveEffects(renderedOptions)){
            ((StereoRenderer)cosmic).configure(options.stereoSensitivity,options.stereoAodAnimation);
            renderedOptions=options;stereoAodAnimation=options.stereoAodAnimation;updateCosmicLifecycle();schedule();return;
        }
        if(cosmic!=null&&options.vivo==null&&options.colored()&&renderedOptions!=null&&renderedOptions.cosmic==options.cosmic&&renderedOptions.colored()&&options.sameLiveEffects(renderedOptions)
                &&(options.customColor()!=renderedOptions.customColor()||options.customBackground()!=renderedOptions.customBackground())
                &&options.cosmicKeepLock==renderedOptions.cosmicKeepLock&&options.cosmicContinuousAod==renderedOptions.cosmicContinuousAod
                &&options.cosmicContinuousHome==renderedOptions.cosmicContinuousHome){
            // Dragging a color slider must not restart the animation or rebuild the shaders.
            cosmic.motion().colors(options.customColor(),options.customBackground());
            renderedOptions=options;cosmicUntil=System.nanoTime()+5_000_000_000L;schedule();return;
        }
        if(vivo!=null&&vivo.updateSensitivity(options.vivo))return;
        if(vivo!=null||options.vivo!=null){Surface surface=attachedSurface;release();if(surface!=null&&surface.isValid()){init(surface,width,height);schedule();}return;}
        if((cosmic!=null)!=(options.cosmic!=0)){
            Surface surface=attachedSurface;release();
            if(surface!=null&&surface.isValid()){init(surface,width,height);schedule();}return;
        }if(motion!=null){motion.close();motion=null;}closeFrame();closeCosmic();if(scene!=0)NativeScene.destroy(scene);scene=0;GLES30.glDeleteTextures(1,new int[]{photo},0);photo=0;clearAuxiliary();if(options.cosmic==0)photo=loadPhoto(options.photo,true);createScene(options);schedule();}catch(Exception e){Log.e("AliveClean","Scene reload failed",e);release();}}
    void close(){if(closed)return;closed=true;preferences.unregisterOnSharedPreferenceChangeListener(changes);handler.post(()->{handler.removeCallbacks(retry);release();thread.quitSafely();});}
    private void schedule(){if(renderingVisible()&&(scene!=0||cosmic!=null||vivo!=null)&&choreographer!=null&&!framePosted){framePosted=true;choreographer.postFrameCallback(frame);}}
    private void onVsync(long time){framePosted=false;frameTime=time;handler.post(renderTask);}
    private void stopFrames(){if(choreographer!=null)choreographer.removeFrameCallback(frame);framePosted=false;handler.removeCallbacks(renderTask);}
    private void updateCosmicLifecycle(){
        try{
            if(cosmic!=null){
                cosmic.continuous(preview||(mode==0?cosmicContinuousAod:cosmicContinuousHome));
                cosmic.visible(renderingVisible());
            }
            if(stereoSensor!=null)stereoSensor.setActive(renderingVisible()&&(mode!=0||stereoAodAnimation));
        }catch(RuntimeException failure){Log.e("AliveClean","Wallpaper lifecycle failed",failure);release();}
    }
    private void closeCosmic(){
        if(stereoSensor!=null){stereoSensor.close();stereoSensor=null;}
        if(cosmic!=null){cosmic.close();cosmic=null;}
    }
    private void createScene(SceneOptions options)throws IOException{
        renderedOptions=options;stereoAodAnimation=options.stereoAodAnimation;pose.set(options.homePose);pose.mode(mode,false);
        if(options.vivo!=null){
            try{
                VivoEngineRuntime runtime=VivoEngineRuntime.prepare(context).get(20,java.util.concurrent.TimeUnit.SECONDS);
                choreographer=Choreographer.getInstance();
                try(VivoImages images=VivoImages.load(context,runtime,options.vivo)){
                    vivo=new VivoEngineScene(runtime,options.vivo,width,height,images.photos,images.subject,images.paint,preview,()->handler.post(()->schedule()));
                }
                vivo.transition(mode,false,vivoDarkWallpaper?.76f:1f,vivoAodMask);vivo.visible(renderingVisible());
                if(options.vivo.mixed())try{
                    int effect=options.vivo.aodEffect;guard.enter();
                    // Only now: textures bound while the Vivo engine starts can be overwritten by it.
                    loadDecorator();mixScene(options,effect,options.vivo.lockEffect,options.vivo.homeEffect);
                }finally{guard.leave();}
                pacer.reset();return;
            }catch(Exception e){throw new IOException("Vivo engine initialization failed",e);}
        }
        cosmicContinuousAod=options.cosmicContinuousAod;cosmicContinuousHome=options.cosmicContinuousHome;
        sailContinuousAod=options.cosmic==0&&options.aod==0&&options.sailContinuousAod;
        if(options.cosmic!=0){
            boolean dark=(context.getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;
            cosmic=WallpaperRenderer.create(context.getAssets(),options.cosmic,dark,width,height,cosmicMode(mode),options.cosmicKeepLock,this::schedule);
            if(options.colored())cosmic.motion().colors(options.customColor(),options.customBackground());
            if(cosmic instanceof StereoRenderer)((StereoRenderer)cosmic).configure(options.stereoSensitivity,options.stereoAodAnimation);
            if(cosmic instanceof StereoRenderer)stereoSensor=new StereoSensor(context,handler,(x,y,z,time)->{
                if(cosmic instanceof StereoRenderer){((StereoMotion)cosmic.motion()).gyroscope(x,y,z,time);if(cosmic.motion().active())schedule();}
            });
            updateCosmicLifecycle();
            cosmicUntil=System.nanoTime()+5_000_000_000L;
            if(options.liveMixed())try{guard.enter();mixScene(options,options.liveAod,options.liveLock,options.liveHome);}finally{guard.leave();}
            applyAodRegion();choreographer=Choreographer.getInstance();pacer.reset();return;
        }
        createPhotoScene(options,options.aod,options.lock,options.home);
    }
    /** Photo effects over a moving wallpaper, whose frame takes the place of the photo. Full-screen AOD at zero strength leaves it unchanged. */
    private void mixScene(SceneOptions options,int aod,int lock,int home)throws IOException{
        createPhotoScene(options,aod<0?101:aod,lock,home);
        // A photo of its own gets the full-screen photo AOD instead.
        if(aod<0&&auxiliary[6]==0)motion.values[SceneMotion.FULL]=motion.values[SceneMotion.FULL+1]=0;
    }
    private void createPhotoScene(SceneOptions options,int aod,int lock,int home)throws IOException{
        boolean ownPhotos=options.vivo==null&&options.cosmic==0,paired=ownPhotos&&options.pairedFrame();
        boolean ownHome=ownPhotos&&options.ownHomePhoto()&&new File(context.getFilesDir(),options.homePhoto).isFile();
        if(!ownPhotos)sailContinuousAod=aod==0&&(options.vivo!=null?options.sailContinuousAod:cosmic instanceof StereoRenderer?options.stereoAodAnimation:options.cosmicContinuousAod);
        scene=NativeScene.create(width,height,mode,aod,lock,home);
        if(scene==0)throw new IllegalStateException("Native scene creation failed; see shader log");
        motion=new SceneMotion(width,height,mode,PhotoStyle.supported(aod)||!ownPhotos&&aod==101&&!hasLivePhoto(options,0)?-1:aod,lock,home,false);
        textureMotion=new TextureMotion(width,height,mode,lock,home);
        if(PhotoStyle.supported(aod)){
            PhotoStyle style=PhotoStyle.get(aod);
            frameMotion=new FrameMotion(width,height,mode,paired,ownHome,style);
            if(paired){
                auxiliary[5]=loadPhoto(options.framePhoto,false);
                NativeScene.texture(scene,5,auxiliary[5],homeWidth,homeHeight);
                NativeScene.frameCrop(scene,options.frameX,options.frameY,options.frameSize,options.frameAngle);
            }
            int[] id=new int[1];GLES30.glGenTextures(1,id,0);auxiliary[0]=id[0];GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,id[0]);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MIN_FILTER,GLES30.GL_LINEAR);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MAG_FILTER,GLES30.GL_LINEAR);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_S,GLES30.GL_CLAMP_TO_EDGE);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_T,GLES30.GL_CLAMP_TO_EDGE);
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D,0,GLES30.GL_RGB,1,1,0,GLES30.GL_RGB,GLES30.GL_UNSIGNED_BYTE,ByteBuffer.allocateDirect(3));
            NativeScene.texture(scene,0,id[0],style.size,style.size);
            // A decoded mask belongs to the current animation sample. Deferring
            // its upload to the next vsync would advance the timeline first and
            // repeatedly miss that mask, leaving the old shape until the end.
            masks=new MaskFrames(context.getAssets(),handler,()->{if(renderingVisible()&&scene!=0)render(frameTime);},style);
        }
        applyAodRegion();
        choreographer=Choreographer.getInstance();pacer.reset();
        NativeScene.tint(scene,options.color);
        if(hasLivePhoto(options,1))photo=loadPhoto(options.livePhotos[1],true);
        boolean liveAodPhoto=hasLivePhoto(options,0);
        if(liveAodPhoto||ownPhotos&&options.ownAodPhoto()&&new File(context.getFilesDir(),options.aodPhoto).isFile()){
            auxiliary[6]=loadPhoto(liveAodPhoto?options.livePhotos[0]:options.aodPhoto,false);NativeScene.texture(scene,6,auxiliary[6],homeWidth,homeHeight);
        }
        // Last, because the home photo's size is needed again when it moves.
        boolean liveHomePhoto=hasLivePhoto(options,2);
        if(liveHomePhoto||ownHome){
            auxiliary[4]=loadPhoto(liveHomePhoto?options.livePhotos[2]:options.homePhoto,false);NativeScene.texture(scene,4,auxiliary[4],homeWidth,homeHeight);
        }
        if(lock==3||home==9){loadAuxiliary(1,"shader/photo/lock/groundGlass/gray.png",false);loadAuxiliary(2,"shader/photo/lock/groundGlass/mask.png",true);}
        if(aod==101)loadAuxiliary(3,"shader/photo/aod/fullAod/gray.png",false);
    }
    private boolean hasLivePhoto(SceneOptions options,int scene){return options.vivo==null&&options.livePhoto(scene)&&new File(context.getFilesDir(),options.livePhotos[scene]).isFile();}
    /** Whether a photo has fully replaced the live wallpaper, which then need not move. */
    private boolean liveHidden(){
        return (mode==0?auxiliary[6]:mode==1?photo:auxiliary[4])!=0&&!motion.transitionActive()&&!textureMotion.active()&&(frameMotion==null||!frameMotion.active());
    }
    private void loadAuxiliary(int slot,String path,boolean repeat)throws IOException{
        try(InputStream in=context.getAssets().open(path)){
            Bitmap b=BitmapFactory.decodeStream(in);if(b==null)throw new IOException("Invalid texture: "+path);
            try{auxiliary[slot]=upload(b);if(repeat){GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_S,GLES30.GL_REPEAT);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_T,GLES30.GL_REPEAT);}NativeScene.texture(scene,slot,auxiliary[slot],b.getWidth(),b.getHeight());}finally{b.recycle();}
        }
    }
    private void clearAuxiliary(){homeStaged=false;GLES30.glDeleteTextures(auxiliary.length,auxiliary,0);java.util.Arrays.fill(auxiliary,0);}
    private void init(Surface surface,int w,int h)throws IOException{
        SceneOptions options=new SceneOptions(preferences);attachedSurface=surface;reloadPending=false;
        width=w;height=h;display=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        int[] version=new int[2];if(!EGL14.eglInitialize(display,version,0,version,1))throw new IllegalStateException("eglInitialize");
        EGLConfig[] configs=new EGLConfig[1];int[] count=new int[1];
        int[] attrs={EGL14.EGL_RENDERABLE_TYPE,0x40,EGL14.EGL_SURFACE_TYPE,EGL14.EGL_WINDOW_BIT,EGL14.EGL_RED_SIZE,8,EGL14.EGL_GREEN_SIZE,8,EGL14.EGL_BLUE_SIZE,8,EGL14.EGL_ALPHA_SIZE,8,EGL14.EGL_DEPTH_SIZE,options.cosmic!=0?16:0,EGL14.EGL_NONE};
        if(options.cosmic!=0)configs[0]=CosmicEgl.choose(display,EGL14.EGL_WINDOW_BIT);
        else if(!EGL14.eglChooseConfig(display,attrs,0,configs,0,1,count,0)||count[0]==0)throw new IllegalStateException("No GLES3 EGL config");
        egl=EGL14.eglCreateContext(display,configs[0],EGL14.EGL_NO_CONTEXT,new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION,3,EGL14.EGL_NONE},0);
        window=options.vivo!=null?VivoColorSpace.window(display,configs[0],surface):EGL14.eglCreateWindowSurface(display,configs[0],surface,new int[]{EGL14.EGL_NONE},0);
        if(!EGL14.eglMakeCurrent(display,window,window,egl))throw new IllegalStateException("eglMakeCurrent");
        EGL14.eglSwapInterval(display,1);if(options.cosmic==0&&options.vivo==null)photo=loadPhoto(options.photo,true);
        if(options.vivo==null)loadDecorator();
        createScene(options);{if(Diagnostics.TRACE)Log.i("AliveClean","GLES3 scene ready "+w+"x"+h);}
    }
    private void loadDecorator()throws IOException{
        try(InputStream in=context.getAssets().open("shader/photo/aod/lensPhoto/lens_decorator.png")){Bitmap b=BitmapFactory.decodeStream(in);if(b==null)throw new IOException("Invalid decorator");decorator=upload(b);b.recycle();}
    }
    private int loadPhoto(String name,boolean primary){
        File file=new File(context.getFilesDir(),name);Bitmap bitmap=null;
        if(file.exists())try{android.graphics.ImageDecoder.Source source=android.graphics.ImageDecoder.createSource(file);bitmap=android.graphics.ImageDecoder.decodeBitmap(source,(decoder,info,s)->{int w=info.getSize().getWidth(),h=info.getSize().getHeight();float ratio=Math.min(1f,2048f/Math.max(w,h));decoder.setTargetSize(Math.max(1,(int)(w*ratio)),Math.max(1,(int)(h*ratio)));decoder.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);});}catch(IOException e){Log.e("AliveClean","Photo decode failed",e);}
        if(bitmap==null){bitmap=Bitmap.createBitmap(720,1440,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);Paint p=new Paint(3);p.setShader(new LinearGradient(0,0,720,1440,new int[]{0xff183955,0xffce865c,0xff5b526e},null,Shader.TileMode.CLAMP));canvas.drawRect(0,0,720,1440,p);p.setShader(null);p.setColor(0xffe6b282);canvas.drawCircle(490,480,230,p);p.setColor(0xff254452);canvas.drawOval(-220,800,930,1880,p);}
        if(primary)aspect=(float)bitmap.getWidth()/bitmap.getHeight();else{homeWidth=bitmap.getWidth();homeHeight=bitmap.getHeight();}int id=upload(bitmap);bitmap.recycle();return id;
    }
    private static int upload(Bitmap bitmap){
        int[] ids=new int[1];GLES30.glGenTextures(1,ids,0);GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,ids[0]);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MIN_FILTER,GLES30.GL_LINEAR);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MAG_FILTER,GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_S,GLES30.GL_CLAMP_TO_EDGE);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_T,GLES30.GL_CLAMP_TO_EDGE);
        if(bitmap.hasAlpha()&&bitmap.isPremultiplied()){
            // getPixels returns straight ARGB; the effect shader performs alpha composition.
            // In strips: whole copies of the largest pictures take 45 MB of the app's 200 MB heap.
            int w=bitmap.getWidth(),h=bitmap.getHeight(),strip=Math.min(h,64);int[] pixels=new int[w*strip];
            ByteBuffer rgba=ByteBuffer.allocateDirect(pixels.length*4);
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D,0,GLES30.GL_RGBA,w,h,0,GLES30.GL_RGBA,GLES30.GL_UNSIGNED_BYTE,null);
            for(int y=0;y<h;y+=strip){
                int rows=Math.min(strip,h-y);bitmap.getPixels(pixels,0,w,0,y,w,rows);rgba.clear();
                for(int i=0;i<w*rows;i++){int p=pixels[i];rgba.put((byte)(p>>16)).put((byte)(p>>8)).put((byte)p).put((byte)(p>>24));}
                rgba.flip();GLES30.glTexSubImage2D(GLES30.GL_TEXTURE_2D,0,0,y,w,rows,GLES30.GL_RGBA,GLES30.GL_UNSIGNED_BYTE,rgba);
            }
        }else GLUtils.texImage2D(GLES30.GL_TEXTURE_2D,0,bitmap,0);
        return ids[0];
    }
    private void render(long time){
        if(!renderingVisible()||(scene==0&&cosmic==null&&vivo==null))return;
        float progress=pose.sample(time);boolean moved=pose.used()&&progress!=0;
        if(vivo!=null&&scene==0){try{vivo.draw();if(moved)presentMoved();else shown=null;if(!EGL14.eglSwapBuffers(display,window))throw new IllegalStateException("EGL swap error "+EGL14.eglGetError());if(clockToken!=0)reportClock(false);if(vivo.transitionActive()||pose.active())schedule();}catch(Exception e){Log.e("AliveClean","Vivo frame failed",e);release();}return;}
        if(cosmic!=null&&scene==0){
            try{
                boolean moving=advanceCosmic(time)||pose.active();
                if(pacer.due(time)||!moving){
                    if(moved)try{
                        shown=pose.rect((float)width/height,width,height);
                        drawCosmic().end(shown);
                    }finally{guard.leave();GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0);}
                    else{shown=null;cosmic.render();}
                    if(!EGL14.eglSwapBuffers(display,window))throw new IllegalStateException("Cosmic EGL swap failed");
                }
                if(moving)schedule();
            }catch(Exception e){Log.e("AliveClean","Cosmic frame failed",e);release();}
            return;
        }
        try{
            boolean resumedSample=frameMotion!=null&&frameSample.pending;
            motion.advance(time,preview||mode!=0||sailContinuousAod?1f:aodMotion.speed(time));
            if(frameMotion!=null){
                // Do not chase a newer animator sample while waiting for its mask:
                // a busy app can otherwise starve every intermediate mask until
                // the final one. Geometry, photo blend and paper share one sample.
                if(!frameSample.pending)frameSample.captureTextures(textureMotion);
                frameSample.capture(frameMotion,motion,SystemClock.uptimeMillis());
                boolean uploaded;try{if(vivo!=null||cosmic!=null)guard.enter();uploaded=masks.upload(frameSample.mask,auxiliary[0]);}finally{guard.leave();}
                if(!uploaded){if(!masks.failed())schedule();else reportClock(false);return;}
                if(!NativeScene.frame(scene,frameSample.effect))throw new IllegalStateException("Invalid frame effect packet");
            }
            if(Diagnostics.TRACE&&mode==0&&!stateReported&&motion.values[0]>.999f){stateReported=true;Log.i("AliveClean","AOD frame lensScale="+motion.values[4]+" x="+motion.values[8]+" y="+motion.values[9]+" viewport="+width+"x"+height+" photo="+photo);}
            // Behind a moving wallpaper only the Set Sail lens moves on its own; the rest follows the wallpaper's own frames.
            boolean aodMoves=(vivo==null&&cosmic==null||(vivo!=null?renderedOptions.vivo.aodEffect:renderedOptions.liveAod)==0)&&(preview||sailContinuousAod||aodMotion.running(time));
            boolean hidden=cosmic!=null&&liveHidden();if(hidden)cosmic.motion().pause();
            boolean moving=cosmic!=null&&!hidden&&advanceCosmic(time)||pose.active()||(vivo!=null&&vivo.transitionActive())||textureMotion.active()||motion.transitionActive()||(frameMotion!=null?frameMotion.active():mode==0&&aodMoves);
            if(pacer.due(time)||!moving){
                if(vivo!=null){vivo.draw();guard.enter();}
                int input=photo;float inputAspect=aspect;
                if(vivo!=null){float[] part=pose.rect((float)width/height,width,height);stage().capture();input=stage().captured(part);inputAspect=(float)width/height;shown=moved?part:null;}
                else if(cosmic!=null){float[] part=pose.rect((float)width/height,width,height);input=drawCosmic().layer(part);inputAspect=(float)width/height;shown=moved?part:null;
                    if(photo!=0){
                        // The lock screen has a photo of its own, so the live wallpaper takes the place of the other two where they have none.
                        if(auxiliary[6]==0)NativeScene.texture(scene,6,input,width,height);
                        if(auxiliary[4]==0)NativeScene.texture(scene,4,input,width,height);
                        input=photo;inputAspect=aspect;
                    }
                }
                else if(moved){input=stage().photo(0,photo,pose.rect(aspect,width,height));inputAspect=(float)width/height;}
                stageHomePhoto(moved);
                if(!NativeScene.effects(scene,frameMotion==null?textureMotion.packet():frameSample.textures))throw new IllegalStateException("Invalid texture effect packet");
                if(!NativeScene.render(scene,input,decorator,inputAspect,frameMotion==null?motion.packet():frameSample.base))throw new IllegalStateException("Invalid native frame packet");
                guard.leave();if(cosmic!=null)GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0);
                if(!EGL14.eglSwapBuffers(display,window))throw new IllegalStateException("EGL swap error "+EGL14.eglGetError());
                if(clockToken!=0&&mode==1){if(frameMotion==null)reportClock(false);else if(frameSample.expanded)reportClock(true);}
                if(frameMotion!=null){
                    if(Diagnostics.TRACE){long wait=SystemClock.uptimeMillis()-frameSample.capturedAt;if(wait>80)Log.i("AliveClean","Frame sample mask="+frameSample.mask+" waitMs="+wait);}
                    frameSample.clear();
                }
            }
            if(moving||frameSample.pending||resumedSample)schedule();
        }catch(Exception e){Log.e("AliveClean","Frame failed",e);release();}
    }
    /** Whether the live wallpaper needs another frame after this one. */
    private boolean advanceCosmic(long time){
        boolean continuous=preview||(mode==0?cosmicContinuousAod:cosmicContinuousHome);
        cosmic.motion().advance(time,continuous?1:Math.max(0,Math.min(1,(cosmicUntil-time)/3_000_000_000f)));
        boolean ownsTiming=cosmic instanceof FlymeVideoRenderer||cosmic instanceof StereoRenderer;
        return cosmic.motion().active()||(!ownsTiming&&(continuous||time<cosmicUntil));
    }
    /** Draws the live wallpaper into the stage's own buffer. Leaves the guard entered for the passes that follow. */
    private WallpaperStage drawCosmic(){
        // Created inside the guard: its set-up changes bindings the renderer may rely on.
        guard.enter();WallpaperStage layer=stage();guard.leave();
        layer.begin();cosmic.render();guard.enter();return layer;
    }
    private WallpaperStage stage(){if(stage==null)stage=new WallpaperStage(width,height);return stage;}
    /** Shows the finished frame at its home screen position. */
    private void presentMoved(){
        shown=pose.rect((float)width/height,width,height);
        try{guard.enter();stage().capture();stage().present(shown);}finally{guard.leave();}
    }
    /** A separate home photo moves by the same choice, within its own size. */
    private void stageHomePhoto(boolean moved){
        if(auxiliary[4]==0||!moved&&!homeStaged)return;
        if(moved)NativeScene.texture(scene,4,stage().photo(1,auxiliary[4],pose.rect((float)homeWidth/homeHeight,width,height)),width,height);
        else NativeScene.texture(scene,4,auxiliary[4],homeWidth,homeHeight);
        homeStaged=moved;
    }
    private void closeFrame(){if(textureMotion!=null){textureMotion.close();textureMotion=null;}if(scene!=0)reportClock(false);frameSample.clear();if(frameMotion!=null){frameMotion.close();frameMotion=null;}if(masks!=null){masks.close();masks=null;}}
    private void release(){guard.reset();stopFrames();handler.removeCallbacks(clockFallback);if(vivo!=null){vivo.close();vivo=null;}closeCosmic();handler.removeCallbacks(reloadTask);closeFrame();if(motion!=null){motion.close();motion=null;}if(display!=EGL14.EGL_NO_DISPLAY){if(scene!=0){NativeScene.destroy(scene);scene=0;}clearAuxiliary();if(stage!=null){stage.close();stage=null;}GLES30.glDeleteTextures(2,new int[]{photo,decorator},0);photo=decorator=0;EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT);if(window!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(display,window);if(egl!=EGL14.EGL_NO_CONTEXT)EGL14.eglDestroyContext(display,egl);EGL14.eglTerminate(display);EGL14.eglReleaseThread();}display=EGL14.EGL_NO_DISPLAY;egl=EGL14.EGL_NO_CONTEXT;window=EGL14.EGL_NO_SURFACE;}
}
