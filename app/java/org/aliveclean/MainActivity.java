package org.aliveclean;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.*;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.*;

/** Original editor UI with portable photo/apply transactions. */
public final class MainActivity extends Activity implements TextureView.SurfaceTextureListener {
    private RenderLoop renderer;
    private SharedPreferences draft;
    private OfficialEditor editor;
    private int mode=1;
    private boolean importing;
    private ApplyCheck applyCheck;
    private int importTarget; // 0 shared/lock photo, 1 independent home, 2 frame photo, 3 independent AOD, 4 to 6 AOD, lock and home of a live wallpaper.
    private Surface previewSurface;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        draft=getSharedPreferences(SceneOptions.DRAFT,0);
        if(!draft.contains("aod"))new SceneOptions(getSharedPreferences(SceneOptions.APPLIED,0)).save(draft);
        if(draft.getInt("aod",0)<0)draft.edit().putInt("aod",0).apply();
        if(state==null){
            mode=Math.max(0,Math.min(2,getIntent().getIntExtra("scene",1)));
            int variant=getIntent().getIntExtra("cosmic_variant",0);
            SceneOptions before=new SceneOptions(draft);
            if(before.vivo!=null||(SceneOptions.supportedCosmic(variant)?before.cosmic!=variant:getIntent().getBooleanExtra("photo_editor",false)&&before.cosmic!=0))
                SceneOptions.resetPosition(draft.edit()).apply();
            draft.edit().remove("vivo").apply();
            if(SceneOptions.supportedCosmic(variant))draft.edit().putInt("cosmic",variant).apply();
            else if(getIntent().getBooleanExtra("photo_editor",false))draft.edit().putInt("cosmic",0).apply();
        }
        applyCheck=new ApplyCheck(WallpaperManager.getInstance(this),new ComponentName(this,CleanWallpaper.class),new ApplyCheck.Outcome(){
            @Override public void applied(){commitDraft();}
            @Override public void unconfirmed(boolean active,String details){ApplyDialog.show(MainActivity.this,active,details,()->commitDraft(),()->{});}
        });
        if(state!=null){mode=state.getInt("mode",1);applyCheck.restore(state);importTarget=state.getInt("importTarget",0);}
        renderer=new RenderLoop(this,SceneOptions.DRAFT);
        try{
            editor=new OfficialEditor(this,new OfficialEditor.Actions(){
                @Override public void scene(int value){mode=value;showScene();}
                @Override public void choose(String key,int value){SharedPreferences.Editor edit=draft.edit().putInt(key,value);if(key.equals("aod"))edit.putInt("cosmic",0);edit.apply();showScene();}
                @Override public void photo(){choosePhoto();}
                @Override public void crop(){openFrameCrop(new SceneOptions(draft).framePhoto,false);}
                @Override public void example(){loadPhotoExample();}
                @Override public void follow(){if(draft.getInt("cosmic",0)!=0){draft.edit().remove(SceneOptions.LIVE_PHOTOS[mode]).apply();showScene();return;}draft.edit().putBoolean(mode==0?"aod_follow_lock":"home_follow_lock",true).apply();showScene();}
                @Override public void apply(){applyDraft();}
                @Override public void keepLock(boolean value){draft.edit().putBoolean("cosmic_keep_lock",value).apply();showScene();}
                @Override public void continuous(String key,boolean value){draft.edit().putBoolean(key,value).apply();showScene();}
                @Override public void useColors(boolean value){
                    int variant=draft.getInt("cosmic",0);draft.edit().putInt(CustomColors.bubbles(variant)?"bubble_tint":"orb_tint",value?variant:0).apply();showScene();
                }
                @Override public void customColor(String key,int value){draft.edit().putInt(key,value).apply();if(editor!=null)editor.customColors(new SceneOptions(draft));}
                @Override public void homePosition(){startActivity(new Intent(MainActivity.this,HomePositionActivity.class));}
                @Override public void stereoSensitivity(int value){draft.edit().putInt("stereo_sensitivity",value).apply();}
            },this);
            showScene();
        }catch(Exception e){
            android.util.Log.e("AliveClean","Official editor initialization failed",e);
            new android.app.AlertDialog.Builder(this).setTitle("Could not open the editor").setMessage(e.toString())
                .setPositiveButton("Close",(dialog,which)->finish()).setOnCancelListener(dialog->finish()).show();
        }
    }

    private void showScene(){
        renderer.mode(mode);
        if(editor!=null)editor.update(new SceneOptions(draft),mode,importing);
    }
    private void choosePhoto(){
        SceneOptions chosen=new SceneOptions(draft);
        importTarget=mode==0?(chosen.pairedFrame()?2:3):mode==2?1:0;
        String title=mode==0?(chosen.pairedFrame()?"Frame photo":"AOD photo"):mode==2?"Home photo":chosen.lockPhotoLabel();
        if(chosen.cosmic!=0){
            importTarget=4+mode;boolean own=chosen.livePhoto(mode);
            String[] choices=own?new String[]{"Meizu static wallpapers","Choose a photo","Another live wallpaper","Show the live wallpaper"}:new String[]{"Meizu static wallpapers","Choose a photo","Another live wallpaper"};
            editor.dialogs.choices(mode==0?"AOD photo":mode==1?"Lock photo":"Home photo",choices,(dialog,which)->{
                if(which==2)startActivity(new Intent(this,DynamicLibraryActivity.class));
                else if(which==3){draft.edit().remove(SceneOptions.LIVE_PHOTOS[mode]).apply();showScene();}
                else photoSource(which);
            }).show();
            return;
        }
        boolean separate=mode==0?!chosen.pairedFrame()&&chosen.ownAodPhoto():mode==2&&chosen.ownHomePhoto();
        editor.dialogs.choices(title,separate?new String[]{"Meizu static wallpapers","Choose a photo","Same as lock screen"}:new String[]{"Meizu static wallpapers","Choose a photo"},(dialog,which)->{
            if(which==2){draft.edit().putBoolean(mode==0?"aod_follow_lock":"home_follow_lock",true).apply();showScene();}else photoSource(which);
        }).show();
    }
    private void photoSource(int which){
        if(which==0)WallpaperLibrary.show(this,editor.dialogs,asset->importImage(()->getAssets().open(asset)));
        else editor.dialogs.choices("Choose a photo source",PhotoSources.LABELS,(dialog,source)->openPhotoSource(source)).show();
    }
    private void openPhotoSource(int source){
        Intent intent=PhotoSources.intent(this,source);
        if(intent==null){toast(source==PhotoSources.OPPO?PhotoSources.LABELS[source]+" was not found; choose another source":"This photo source is unavailable; choose another one");return;}
        try{startActivityForResult(intent,10);}
        catch(ActivityNotFoundException|SecurityException e){android.util.Log.e("AliveClean","Photo source unavailable",e);toast("Could not open "+PhotoSources.LABELS[source]+"; choose another source");}
    }

    private void applyDraft() {
        if(importing||applyCheck.busy())return;
        // Even an already-bound home service may not be applied to the lock screen.
        try{
            applyCheck.begin();
            applyCheck.opened(WallpaperPicker.open(this,new ComponentName(this,CleanWallpaper.class),20));
        }catch(RuntimeException e){applyCheck.cancel();android.util.Log.e("AliveClean","Wallpaper picker failed",e);toast("Could not open the wallpaper apply page: "+e.getMessage());}
    }

    private void toast(String text){Toast.makeText(this,text,Toast.LENGTH_LONG).show();}
    private void importBusy(boolean busy){importing=busy;showScene();}
    private void commitDraft(){
        SceneOptions chosen=new SceneOptions(draft);
        // The SystemUI bridge may become ready a little after the editor. Do not
        // make applying a wallpaper depend on that race: the bridge observes the
        // committed configuration and attaches the AOD clock when it is ready.
        if(chosen.save(getSharedPreferences(SceneOptions.APPLIED,0))){
            SceneProvider.changed(this);
            if(!Platform.colorOs())toast(Platform.appliedMessage());
            else if(chosen.aod>=0){
                prepareAod();
                if(chosen.aod==1&&!SceneChannel.hasClockHost())
                    toast("Wallpaper applied; the AOD clock is connecting");
            }else toast("Wallpaper applied");
        }else toast("Could not save the settings; try again");
    }

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==30){showScene();return;}
        if(request==31){
            if(result==RESULT_OK&&data!=null){String name=data.getStringExtra("photo");
                if(name!=null&&name.matches("crop-[A-Za-z0-9._-]+")&&new File(getFilesDir(),name).isFile()){
                    setPhoto(importTarget,name);
                }
            }
            showScene();return;
        }
        if(request==20){applyCheck.returned(result);return;}
        if(request!=10||result!=RESULT_OK||data==null||importing)return;
        android.net.Uri returned=data.getData();
        if(returned==null&&data.getClipData()!=null&&data.getClipData().getItemCount()==1)returned=data.getClipData().getItemAt(0).getUri();
        if(returned==null){toast("The photo source did not return a readable image");return;}
        final android.net.Uri uri=returned;importImage(()->getContentResolver().openInputStream(uri),true);
    }

    interface ImageInput { InputStream open() throws IOException; }
    private void prepareAod(){
        importBusy(true);toast("Wallpaper applied; setting up AOD mode");
        new Thread(()->{
            String result;boolean success;
            try{result=RootBridge.prepareAod(this);success=true;}
            catch(Exception e){android.util.Log.e("AliveClean","AOD setup failed",e);result="Wallpaper applied, but AOD setup did not finish.\n\n"+e.getMessage();success=false;}
            final String message=result;
            final boolean ok=success;
            getSharedPreferences("integration_diagnostics",0).edit().putBoolean("success",ok).putString("message",message).apply();
            runOnUiThread(()->{if(!isDestroyed()){
                importBusy(false);
                if(ok){{if(Diagnostics.TRACE)android.util.Log.i("AliveClean","AOD setup verified");}toast(message);}
                else new android.app.AlertDialog.Builder(this,R.style.Theme_Clean_Dialog).setTitle("AOD setup did not finish").setMessage(message)
                    .setPositiveButton("Retry",(dialog,which)->prepareAod())
                    .setNeutralButton("Copy details",(dialog,which)->{getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("OpenAlive",message));toast("Error details copied");})
                    .setNegativeButton("Close",null).show();
            }});
        },"AliveApply").start();
    }
    private void importImage(ImageInput source) {
        importImage(source,false);
    }
    private void importImage(ImageInput source,boolean cropPhoto) {
        if(importing)return;
        final int target=importTarget;
        importBusy(true);
        new Thread(()->{
            File image=null;
            try{
                image=File.createTempFile("photo-",".image",getFilesDir());
                try(InputStream in=source.open();OutputStream out=new FileOutputStream(image)){
                    if(in==null)throw new IOException("Could not read the photo");
                    byte[] buffer=new byte[65536];long total=0;
                    for(int n;(n=in.read(buffer))!=-1;){total+=n;if(total>100L*1024*1024)throw new IOException("The photo must not exceed 100 MB");out.write(buffer,0,n);}
                }
                Bitmap probe=ImageDecoder.decodeBitmap(ImageDecoder.createSource(image),(decoder,info,input)->{
                    int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                    float scale=Math.min(1f,64f/Math.max(w,h));
                    decoder.setTargetSize(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)));
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                });
                probe.recycle();
                File completed=image;
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed()){completed.delete();return;}
                    // Immutable image + one preference transaction keeps the active wallpaper intact.
                    if(target==2){importBusy(false);openFrameCrop(completed.getName(),true);return;}
                    if(cropPhoto){importBusy(false);startActivityForResult(new Intent(this,PhotoCropActivity.class).putExtra("photo",completed.getName()),31);return;}
                    setPhoto(target,completed.getName());importBusy(false);showScene();
                });
            }catch(Exception e){
                if(image!=null)image.delete();
                runOnUiThread(()->{if(!isDestroyed()){importBusy(false);toast("Import failed: "+e.getMessage());}});
            }
        },"PhotoImport").start();
    }

    private void setPhoto(int target,String name){
        if(target>=4){
            SharedPreferences.Editor live=draft.edit().putString(SceneOptions.LIVE_PHOTOS[target-4],name);
            if(target==6)SceneOptions.resetPosition(live);live.apply();return;
        }
        SharedPreferences.Editor edit=draft.edit().putInt("cosmic",0).putString(target==3?"aod_photo":target==1?"home_photo":"photo",name);
        if(target==3)edit.putBoolean("aod_follow_lock",false);else SceneOptions.resetPosition(edit);
        if(target==1)edit.putBoolean("home_follow_lock",false);
        edit.apply();
    }
    private void openFrameCrop(String name,boolean newPhoto){
        if(!new File(getFilesDir(),name).isFile()){toast("Choose a frame photo first");return;}
        startActivityForResult(new Intent(this,FrameCropActivity.class).putExtra("photo",name).putExtra("new_photo",newPhoto),30);
    }
    private void loadPhotoExample(){
        if(importing)return;importBusy(true);
        new Thread(()->{
            File frame=null,background=null;
            try{
                frame=copyExample("examples/sakura-color.jpg");background=copyExample("examples/sakura-outline.png");
                final File selectedFrame=frame,selectedBackground=background;
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed()){selectedFrame.delete();selectedBackground.delete();return;}
                    draft.edit().putInt("aod",1).putBoolean("frame_pair",true).putBoolean("home_follow_lock",true).putString("frame_photo",selectedFrame.getName())
                        .putInt("cosmic",0).putString("photo",selectedBackground.getName()).putFloat("frame_x",.5f).putFloat("frame_y",.5f)
                        .putFloat("frame_size",1).putFloat("frame_angle",0).apply();
                    importBusy(false);showScene();toast("Example loaded; you can replace both photos");
                });
            }catch(Exception e){if(frame!=null)frame.delete();if(background!=null)background.delete();runOnUiThread(()->{if(!isDestroyed()){importBusy(false);toast("Could not load the example: "+e.getMessage());}});}
        },"PhotoExample").start();
    }
    private File copyExample(String asset)throws IOException{
        File file=File.createTempFile("example-",".image",getFilesDir());
        try(InputStream in=getAssets().open(asset);FileOutputStream out=new FileOutputStream(file)){
            byte[] b=new byte[65536];for(int n;(n=in.read(b))!=-1;)out.write(b,0,n);return file;
        }catch(IOException e){file.delete();throw e;}
    }
    @Override protected void onSaveInstanceState(Bundle state){state.putInt("mode",mode);state.putInt("importTarget",importTarget);applyCheck.save(state);super.onSaveInstanceState(state);}
    @Override public void onSurfaceTextureAvailable(SurfaceTexture texture,int width,int height){previewSurface=new Surface(texture);renderer.attach(previewSurface,width,height);}
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture texture,int width,int height){renderer.attach(previewSurface,width,height);}
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture texture){renderer.detach();if(previewSurface!=null){previewSurface.release();previewSurface=null;}return true;}
    @Override public void onSurfaceTextureUpdated(SurfaceTexture texture){}
    @Override protected void onResume(){super.onResume();renderer.visible(true);showScene();applyCheck.resume();}
    @Override protected void onPause(){applyCheck.pause();renderer.visible(false);super.onPause();}
    @Override protected void onDestroy(){applyCheck.cancel();if(editor!=null)editor.close();renderer.close();super.onDestroy();}
    @Override public void onBackPressed(){if(editor==null||!editor.closePanel())super.onBackPressed();}
}
