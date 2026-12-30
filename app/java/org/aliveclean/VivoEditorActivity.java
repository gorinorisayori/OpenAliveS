package org.aliveclean;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.json.*;

/** Vivo wallpaper editor; system clocks, widgets and shortcuts remain system-owned. */
public final class VivoEditorActivity extends Activity implements TextureView.SurfaceTextureListener {
    private VivoOptions options;
    private VivoEngineRuntime runtime;
    private VivoUi ui;
    private RenderLoop renderer;
    private Surface surface;
    private TextureView preview;
    private FrameLayout root;
    private TextView apply,status;
    private final PhotoViewport crop=new PhotoViewport();
    private int imageWidth=1080,imageHeight=2400;
    private boolean busy,resumed;
    private int mode=1;
    private final TextView[] sceneTabs=new TextView[3];
    private TextView effectButton,photoButton,wallpaperLabel,hint;
    // Titles as in the photo editor, so both work the same way.
    private static final String[] SCENES={"AOD","Lock screen","Launcher"},EFFECTS={"AOD animation","Texture","Special effect"};
    private ApplyCheck applyCheck;
    private final Handler main=new Handler(Looper.getMainLooper());
    private Dialog panel;
    private VivoMaskEditor maskEditor;
    private VivoSlotCropEditor slotEditor;
    private final TextView[] slotDetails=new TextView[3];
    private Intent pendingMedia;
    private int pendingMediaRequest;
    private final Runnable saveCrop=()->saveDraft();

    @Override public void onCreate(Bundle state){
        super.onCreate(state);getWindow().setColorMode(android.content.pm.ActivityInfo.COLOR_MODE_WIDE_COLOR_GAMUT);getWindow().setStatusBarColor(0xff000000);getWindow().setNavigationBarColor(0xff000000);
        getWindow().getDecorView().setSystemUiVisibility(0);
        int family=getIntent().getIntExtra("family",1);if(family<1||family>3)family=1;
        options=VivoOptions.parse(state==null?getSharedPreferences("vivo.editor",0).getString("family."+family,""):state.getString("options"));
        applyCheck=new ApplyCheck(WallpaperManager.getInstance(this),new ComponentName(this,CleanWallpaper.class),new ApplyCheck.Outcome(){
            @Override public void applied(){commit();}
            @Override public void unconfirmed(boolean active,String details){ApplyDialog.show(VivoEditorActivity.this,active,details,()->commit(),()->{});}
        });
        if(state!=null){applyCheck.restore(state);pendingMedia=state.getParcelable("pendingMedia");pendingMediaRequest=state.getInt("pendingMediaRequest");}
        if(options==null||options.family!=family)options=new VivoOptions(family);
        if(state==null){
            mode=Math.max(0,Math.min(2,getIntent().getIntExtra("scene",1)));
            SceneOptions applied=new SceneOptions(getSharedPreferences(SceneOptions.APPLIED,0));applied.save(getSharedPreferences(SceneOptions.DRAFT,0));
            if(applied.vivo==null||applied.vivo.family!=family)SceneOptions.resetPosition(getSharedPreferences(SceneOptions.DRAFT,0).edit()).apply();
        }else mode=state.getInt("mode",1);
        saveDraft();
        root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);setContentView(root);
        VivoUi.fitSystemBars(root);
        status=new TextView(this);status.setTextColor(-1);status.setGravity(Gravity.CENTER);status.setText("Loading wallpaper");root.addView(status,new FrameLayout.LayoutParams(-1,-1));
        new Thread(()->{try{VivoEngineRuntime ready=VivoEngineRuntime.prepare(this).get();runOnUiThread(()->{if(!isDestroyed()){runtime=ready;showEditor();loadImageSize();}});}
            catch(Exception e){runOnUiThread(()->status.setText("Could not load the wallpaper: "+e.getMessage()));}},"VivoEditorResources").start();
    }
    private void showEditor(){
        ui=new VivoUi(this,runtime);root.removeAllViews();
        LinearLayout column=new LinearLayout(this);column.setOrientation(1);root.addView(column,new FrameLayout.LayoutParams(-1,-1));
        FrameLayout header=new FrameLayout(this);column.addView(header,new LinearLayout.LayoutParams(-1,ui.dp(54)));
        TextView cancel=button("Cancel");FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(ui.dp(84),ui.dp(36),Gravity.START|Gravity.CENTER_VERTICAL);cp.leftMargin=ui.dp(18);header.addView(cancel,cp);cancel.setOnClickListener(v->finish());
        apply=button("Apply");apply.setEnabled(!busy);FrameLayout.LayoutParams ap=new FrameLayout.LayoutParams(ui.dp(84),ui.dp(36),Gravity.END|Gravity.CENTER_VERTICAL);ap.rightMargin=ui.dp(18);header.addView(apply,ap);apply.setOnClickListener(v->applyWallpaper());
        LinearLayout scenes=new LinearLayout(this);scenes.setGravity(Gravity.CENTER);column.addView(scenes,new LinearLayout.LayoutParams(-1,ui.dp(36)));
        for(int i=0;i<3;i++){final int scene=i;sceneTabs[i]=ui.text(SCENES[i],16);scenes.addView(sceneTabs[i],new LinearLayout.LayoutParams(ui.dp(104),-1));sceneTabs[i].setOnClickListener(v->show(scene,true));}
        FrameLayout previewSlot=new FrameLayout(this){@Override protected void onMeasure(int ws,int hs){super.onMeasure(ws,hs);int maxW=getMeasuredWidth()-ui.dp(74),maxH=getMeasuredHeight()-ui.dp(10);float aspect=(float)getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().heightPixels;int w=Math.min(maxW,Math.round(maxH*aspect)),h=Math.min(maxH,Math.round(w/aspect));if(getChildCount()>0)getChildAt(0).measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(h,MeasureSpec.EXACTLY));}};
        column.addView(previewSlot,new LinearLayout.LayoutParams(-1,0,1));
        FrameLayout frame=new FrameLayout(this);GradientDrawable outline=new GradientDrawable();outline.setColor(Color.BLACK);outline.setCornerRadius(ui.dp(28));outline.setStroke(ui.dp(1),0xff444444);frame.setBackground(outline);frame.setClipToOutline(true);
        previewSlot.addView(frame,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        preview=new TextureView(this);frame.addView(preview,new FrameLayout.LayoutParams(-1,-1));preview.setSurfaceTextureListener(this);installGestures();
        TextView reset=ui.text("Reset",13);reset.setBackground(ui.capsule());FrameLayout.LayoutParams rp=new FrameLayout.LayoutParams(ui.dp(56),ui.dp(30),Gravity.BOTTOM|Gravity.END);rp.setMargins(0,0,ui.dp(12),ui.dp(12));frame.addView(reset,rp);
        reset.setOnClickListener(v->{crop.reset();updateCrop();if(renderer!=null)renderer.vivoCropNow(crop.centerX(),crop.centerY(),crop.zoom());saveDraft();});
        if(options.family==VivoOptions.RASTER)reset.setVisibility(View.GONE);
        hint=ui.text("",12);hint.setTextColor(0xffbdbdbd);column.addView(hint,new LinearLayout.LayoutParams(-1,ui.dp(28)));
        if(options.family==VivoOptions.RASTER)rasterMediaButtons(column);
        else {
            LinearLayout footer=new LinearLayout(this);footer.setGravity(Gravity.CENTER);column.addView(footer,new LinearLayout.LayoutParams(-1,ui.dp(98)));
            wallpaperLabel=footer(footer,"Wallpaper","ic_decorate_refresh",()->showWallpaperChoices());footer(footer,"Decorate","ic_unlock_decorate",()->showPanel(0));
            screenButtons(column);
        }
        renderer=new RenderLoop(this,SceneOptions.DRAFT);renderer.visible(resumed);show(mode,false);
        if(pendingMedia!=null){Intent ready=pendingMedia;int request=pendingMediaRequest;pendingMedia=null;onActivityResult(request,RESULT_OK,ready);}
    }
    private void show(int scene,boolean animate){
        mode=scene;renderer.mode(scene,animate);
        for(int i=0;i<3;i++){sceneTabs[i].setTextColor(i==scene?0xff70aeff:0xff9a9a9a);sceneTabs[i].setSelected(i==scene);}
        effectButton.setText(EFFECTS[scene]);
        String photo=scene==0?"AOD photo":scene==1?"Wallpaper":"Home photo";
        photoButton.setText(photo);if(wallpaperLabel!=null)wallpaperLabel.setText(photo);
        // The three pictures of the lenticular effect have their own buttons, which stay the lock screen's.
        photoButton.setVisibility(options.family==VivoOptions.RASTER&&options.video.isEmpty()&&scene!=1?View.VISIBLE:View.GONE);
        showSource();configureCrop();
    }
    /** Says which photo the chosen screen shows, and that it can have another one. */
    private void showSource(){
        if(hint==null)return;boolean own=options.ownIndex(mode)>=0,movable=options.family!=VivoOptions.RASTER;
        hint.setText(mode==1||own?(own?mode==0?"AOD has its own photo":"Home has its own photo":"Lock screen")+(movable?" · pinch or drag to move it":"")
            :"Same as lock screen · tap "+(mode==0?"AOD photo":"Home photo")+" to change");
    }
    /** The options of the chosen screen. Wallpaper and motion settings above them belong to all three. */
    private void screenButtons(LinearLayout parent){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);parent.addView(row,new LinearLayout.LayoutParams(-1,ui.dp(48)));
        boolean raster=options.family==VivoOptions.RASTER;effectButton=ui.text("",14);photoButton=ui.text("",14);TextView position=ui.text("Position",14);
        photoButton.setOnClickListener(v->showWallpaperChoices());
        effectButton.setOnClickListener(v->{if(!busy)showEffects();});position.setOnClickListener(v->{if(!busy)startActivity(new Intent(this,HomePositionActivity.class));});
        for(TextView b:new TextView[]{photoButton,effectButton,position}){
            b.setBackground(ui.capsule());b.setMaxLines(1);b.setPadding(ui.dp(6),0,ui.dp(6),0);b.setAutoSizeTextTypeUniformWithConfiguration(8,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            LinearLayout.LayoutParams lp=raster?new LinearLayout.LayoutParams(0,ui.dp(38),1):new LinearLayout.LayoutParams(ui.dp(140),ui.dp(38));lp.setMargins(ui.dp(4),0,ui.dp(4),0);row.addView(b,lp);
        }
    }
    private void showEffects(){
        if(panel!=null)panel.dismiss();panel=new Dialog(this);LinearLayout body=new LinearLayout(ui);body.setOrientation(1);body.setPadding(ui.dp(12),ui.dp(14),ui.dp(12),ui.dp(18));
        GradientDrawable background=new GradientDrawable();background.setColor(0xff1c1c1e);background.setCornerRadii(new float[]{ui.dp(28),ui.dp(28),ui.dp(28),ui.dp(28),0,0,0,0});body.setBackground(background);
        TextView title=ui.text(EFFECTS[mode],18);title.setTypeface(null,Typeface.BOLD);body.addView(title,new LinearLayout.LayoutParams(-1,ui.dp(44)));
        String[] names=mode==0?new String[]{"Vivo original","Set Sail","Leave Light","Moon & Star","Light Start","Mountain","Galaxy"}:new String[]{"None","Reeded","Wave","Frosted"};
        String[] images=mode==0?new String[]{"aod_fullscreen","aod_set_sail","aod_leave_light","aod_moon_and_star","aod_light_start","aod_mountain","aod_galaxy"}:
            new String[]{"lockscreen_source","lockscreen_straight_line","lockscreen_curve","lockscreen_frosted_glass"};
        int selected=mode==0?options.aodEffect+1:mode==1?options.lockEffect:options.homeEffect-6;
        View[] frames=new View[names.length];LinearLayout row=null;
        for(int i=0;i<(names.length+3)/4*4;i++){
            if(i%4==0){row=new LinearLayout(ui);body.addView(row,new LinearLayout.LayoutParams(-1,-2));}
            LinearLayout item=new LinearLayout(ui);item.setOrientation(1);item.setGravity(Gravity.CENTER_HORIZONTAL);row.addView(item,new LinearLayout.LayoutParams(0,-2,1));
            if(i>=names.length)continue;
            final int index=i;FrameLayout frame=new FrameLayout(ui);frames[i]=frame;frame.setPadding(ui.dp(3),ui.dp(3),ui.dp(3),ui.dp(3));mark(frame,i==selected);
            ImageView image=new ImageView(ui);image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            GradientDrawable shape=new GradientDrawable();shape.setColor(0xff303033);shape.setCornerRadius(ui.dp(14));image.setBackground(shape);image.setClipToOutline(true);
            try(InputStream in=getAssets().open("editor/alive_photo_wallpaper_"+images[i]+".png")){image.setImageBitmap(BitmapFactory.decodeStream(in));}
            catch(IOException e){android.util.Log.w("AliveClean","Effect preview unavailable",e);}
            frame.addView(image,new FrameLayout.LayoutParams(-1,-1));item.addView(frame,new LinearLayout.LayoutParams(ui.dp(74),ui.dp(74)));
            item.addView(ui.text(names[i],12),new LinearLayout.LayoutParams(-1,ui.dp(28)));item.setContentDescription(names[i]);
            item.setOnClickListener(v->{
                for(int f=0;f<frames.length;f++)mark(frames[f],f==index);
                if(mode==0)options.aodEffect=index-1;else if(mode==1)options.lockEffect=index;else options.homeEffect=index+6;
                saveDraft();
            });
        }
        panel.setContentView(body);Window window=panel.getWindow();window.setBackgroundDrawableResource(android.R.color.transparent);window.setDimAmount(0);window.setGravity(Gravity.BOTTOM);panel.show();window.setLayout(-1,-2);
    }
    private void mark(View frame,boolean selected){
        GradientDrawable d=new GradientDrawable();d.setCornerRadius(ui.dp(17));if(selected)d.setStroke(ui.dp(2),0xff70aeff);frame.setBackground(d);frame.setSelected(selected);
    }
    private TextView button(String name){TextView t=ui.text(name,16);t.setBackground(ui.official("ic_theme_editer_title_bg"));return t;}
    private TextView footer(LinearLayout row,String title,String icon,Runnable action){
        LinearLayout item=new LinearLayout(this);item.setOrientation(1);item.setGravity(Gravity.CENTER);row.addView(item,new LinearLayout.LayoutParams(ui.dp(104),-1));
        ImageView circle=new ImageView(this);circle.setImageDrawable(ui.official(icon));circle.setScaleType(ImageView.ScaleType.FIT_CENTER);int pad=ui.dp(icon.equals("ic_unlock_decorate")?0:16);circle.setPadding(pad,pad,pad,pad);circle.setBackground(ui.capsule());item.addView(circle,new LinearLayout.LayoutParams(ui.dp(58),ui.dp(58)));
        TextView label=ui.text(title,13);label.setTextColor(0xffbcbcbc);item.addView(label,new LinearLayout.LayoutParams(-1,ui.dp(28)));item.setOnClickListener(v->action.run());return label;
    }
    private void installGestures(){
        ScaleGestureDetector scale=new ScaleGestureDetector(this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector d){crop.scale(d.getScaleFactor(),d.getFocusX()/preview.getWidth(),d.getFocusY()/preview.getHeight());updateCrop();return true;}
        });
        preview.setOnTouchListener(new View.OnTouchListener(){float x,y;boolean dragging;
            public boolean onTouch(View v,MotionEvent e){if(options.family==VivoOptions.RASTER&&options.video.isEmpty()){if(renderer!=null)renderer.touch(e.getActionMasked(),e.getX()/preview.getWidth(),e.getY()/preview.getHeight());return true;}scale.onTouchEvent(e);if(e.getPointerCount()>=2){if(!dragging&&renderer!=null)renderer.touch(MotionEvent.ACTION_CANCEL,0,0);float nx=(e.getX(0)+e.getX(1))/2,ny=(e.getY(0)+e.getY(1))/2;if(dragging&&e.getActionMasked()==MotionEvent.ACTION_MOVE){crop.drag((nx-x)/preview.getWidth(),(ny-y)/preview.getHeight());updateCrop();}x=nx;y=ny;dragging=true;}else if(!dragging&&renderer!=null)renderer.touch(e.getActionMasked(),e.getX()/preview.getWidth(),e.getY()/preview.getHeight());
                if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL){if(dragging){if(renderer!=null)renderer.vivoCropNow(crop.centerX(),crop.centerY(),crop.zoom());main.removeCallbacks(saveCrop);saveDraft();}dragging=false;}return true;}
        });
    }
    private void updateCrop(){
        int own=options.ownIndex(mode);if(own<0)updateSharedCrop();
        else{VivoOptions.Slot slot=options.ownSlots[own];slot.x=crop.centerX();slot.y=crop.centerY();slot.zoom=crop.zoom();}
        if(renderer!=null)renderer.vivoCrop(crop.centerX(),crop.centerY(),crop.zoom());
    }
    private void updateSharedCrop(){options.x=crop.centerX();options.y=crop.centerY();options.zoom=crop.zoom();if(options.family==VivoOptions.RASTER&&!options.video.isEmpty()){for(VivoOptions.Slot slot:options.slots){slot.x=options.x;slot.y=options.y;slot.zoom=options.zoom;}}}
    private void loadImageSize(){final VivoOptions selected=VivoOptions.parse(options.json());new Thread(()->{try(VivoImages images=VivoImages.load(this,runtime,selected)){
        int w=images.photos.get(0).getWidth(),h=images.photos.get(0).getHeight();runOnUiThread(()->{if(isDestroyed()||!selected.json().equals(options.json()))return;imageWidth=w;imageHeight=h;configureCrop();});
    }catch(Exception e){runOnUiThread(()->toast("Could not load the photo: "+e.getMessage()));}},"VivoPhotoSize").start();}
    private void configureCrop(){
        if(preview==null||preview.getWidth()==0)return;
        int own=options.ownIndex(mode);
        if(own>=0){
            BitmapFactory.Options size=new BitmapFactory.Options();size.inJustDecodeBounds=true;BitmapFactory.decodeFile(new File(getFilesDir(),options.own[own]).getPath(),size);
            if(size.outWidth>0)crop.dimensions(size.outWidth,size.outHeight,preview.getWidth(),preview.getHeight());
            VivoOptions.Slot slot=options.ownSlots[own];crop.restore(slot.x,slot.y,slot.zoom);return;
        }
        crop.dimensions(imageWidth,imageHeight,preview.getWidth(),preview.getHeight());crop.restore(options.x,options.y,options.zoom);}
    private void saveDraft(){
        if(options==null)return;
        updateSlotDetails();if(ui!=null)showSource();
        getSharedPreferences("vivo.editor",0).edit().putString("family."+options.family,options.json()).apply();
        getSharedPreferences(SceneOptions.DRAFT,0).edit().putString("vivo",options.json()).putInt("cosmic",0).putInt("aod",101).putInt("lock",0).putInt("home",6).apply();
    }
    private void showPanel(int tab){
        if(panel!=null)panel.dismiss();panel=new Dialog(this);LinearLayout body=new LinearLayout(ui);body.setOrientation(1);body.setPadding(0,ui.dp(14),0,ui.dp(18));
        GradientDrawable background=new GradientDrawable();background.setColor(0xfffafafa);background.setCornerRadii(new float[]{ui.dp(28),ui.dp(28),ui.dp(28),ui.dp(28),0,0,0,0});body.setBackground(background);
        FrameLayout heading=new FrameLayout(ui);body.addView(heading,new LinearLayout.LayoutParams(-1,ui.dp(48)));
        TextView title=ui.panelText(options.family==VivoOptions.RASTER?"Lenticular effect":"Decorate",20);title.setTypeface(null,Typeface.BOLD);heading.addView(title,new FrameLayout.LayoutParams(-1,-1));
        ImageView close=new ImageView(this);close.setImageDrawable(ui.official("ic_decorate_dialog_close"));close.setPadding(ui.dp(12),ui.dp(12),ui.dp(12),ui.dp(12));close.setContentDescription("Close");FrameLayout.LayoutParams closeLp=new FrameLayout.LayoutParams(ui.dp(48),ui.dp(48),Gravity.END);closeLp.rightMargin=ui.dp(12);heading.addView(close,closeLp);close.setOnClickListener(v->panel.dismiss());
        LinearLayout tabs=new LinearLayout(ui);tabs.setGravity(Gravity.CENTER);body.addView(tabs,new LinearLayout.LayoutParams(-1,ui.dp(44)));
        if(options.family!=VivoOptions.RASTER){tab(tabs,"Effect area",tab==0,()->showPanel(0));tab(tabs,"Motion effect",tab==1,()->showPanel(1));}
        else tabs.setVisibility(View.GONE);
        try{
            if(options.family==VivoOptions.RASTER)rasterOptions(body);
            else if(tab==0)areaOptions(body);
            else effectOptions(body);
        }catch(Exception e){TextView error=ui.text("Could not load the options: "+e.getMessage(),14);body.addView(error);android.util.Log.e("AliveClean","Vivo panel failed",e);}
        sensitivity(body);
        Switch zoom=effectSwitch(body,"Zoom between AOD and screen on",options.wallpaperZoom);
        zoom.setOnCheckedChangeListener((v,on)->{options.wallpaperZoom=on;saveDraft();});
        Switch aod=effectSwitch(body,"Keep motion on AOD",options.aodAnimation);
        aod.setOnCheckedChangeListener((v,on)->{options.aodAnimation=on;saveDraft();});
        panel.setContentView(body);Window window=panel.getWindow();window.setBackgroundDrawableResource(android.R.color.transparent);window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);window.setDimAmount(0);window.setGravity(Gravity.BOTTOM);window.setLayout(-1,-2);panel.show();window.setLayout(-1,-2);
    }
    private Switch effectSwitch(LinearLayout body,String text,boolean checked){
        Switch toggle=new Switch(ui);toggle.setText(text);toggle.setTextColor(0xff111111);toggle.setTextSize(14);toggle.setPadding(ui.dp(24),ui.dp(8),ui.dp(24),ui.dp(8));
        toggle.setThumbTintList(new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[0]},new int[]{0xff0f77ff,0xffeeeeee}));
        toggle.setTrackTintList(new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[0]},new int[]{0x660f77ff,0xffcccccc}));
        toggle.setChecked(checked);body.addView(toggle,new LinearLayout.LayoutParams(-1,ui.dp(52)));return toggle;
    }
    private void tab(LinearLayout row,String text,boolean selected,Runnable click){
        LinearLayout column=new LinearLayout(ui);column.setOrientation(1);column.setGravity(Gravity.CENTER);row.addView(column,new LinearLayout.LayoutParams(0,-1,1));
        TextView label=ui.panelText(text,17);label.setTextColor(selected?0xff111111:0xff888888);column.addView(label,new LinearLayout.LayoutParams(-1,0,1));
        View underline=new View(ui);underline.setBackgroundColor(selected?0xff0f77ff:Color.TRANSPARENT);column.addView(underline,new LinearLayout.LayoutParams(ui.dp(26),ui.dp(3)));column.setOnClickListener(v->click.run());
    }
    private LinearLayout originalRow(LinearLayout parent){View layout=ui.inflate("flashcard_effect_select_layout",parent);parent.addView(layout);return (LinearLayout)layout.findViewById(ui.id("id","ll_options"));}
    private void option(LinearLayout row,String path,String label,boolean selected,Runnable action)throws Exception{
        LinearLayout item=new LinearLayout(ui);item.setOrientation(1);item.setGravity(Gravity.CENTER);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(ui.dp(76),-2);lp.setMargins(ui.dp(6),0,ui.dp(6),0);row.addView(item,lp);
        View tile=ui.inflate("item_flashcard_effect_option",item);item.addView(tile,new LinearLayout.LayoutParams(ui.dp(66),ui.dp(66)));
        ImageView icon=(ImageView)tile.findViewById(ui.id("id","iv_icon"));icon.setImageBitmap(VivoImages.asset(runtime,path));tile.findViewById(ui.id("id","iv_selected")).setVisibility(selected?View.VISIBLE:View.GONE);
        if(label!=null)item.addView(ui.panelText(label,12),new LinearLayout.LayoutParams(-1,ui.dp(28)));item.setOnClickListener(v->action.run());
    }
    private String category(){return options.family==VivoOptions.LIQUID?"liquid":"flash";}
    private void areaOptions(LinearLayout parent)throws Exception{
        LinearLayout row=originalRow(parent);String[]names={"Custom","Subject","Backdrop","Full"},icons={"custom_paint","main_body","background","full_pic"};
        int tileWidth=Math.min(ui.dp(86),(getResources().getDisplayMetrics().widthPixels-ui.dp(64))/4);
        for(int i=0;i<4;i++){final int area=i+1;View tile=ui.inflate("item_flashcard_interact_option",row);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(tileWidth,ui.dp(130));lp.setMargins(ui.dp(4),ui.dp(6),ui.dp(4),ui.dp(12));row.addView(tile,lp);
            ((ImageView)tile.findViewById(ui.id("id","iv_icon"))).setImageBitmap(VivoImages.asset(runtime,"vivo/ui/"+category()+"/effect_area/light_"+icons[i]+".webp"));
            ((TextView)tile.findViewById(ui.id("id","tv_label"))).setText(names[i]);tile.findViewById(ui.id("id","iv_selected")).setVisibility(options.area==area?View.VISIBLE:View.GONE);
            View edit=tile.findViewById(ui.id("id","iv_edit_btn"));edit.setVisibility(area<4&&options.area==area?View.VISIBLE:View.GONE);
            edit.setOnClickListener(v->{panel.dismiss();editMask(area!=1,area);});
            tile.setOnClickListener(v->{
            if(area==1){panel.dismiss();editMask(false,area);return;}
            if((area==2||area==3)&&!options.photos.isEmpty()&&options.subject.isEmpty()){panel.dismiss();editMask(true,area);return;}
            options.area=area;saveDraft();showPanel(0);
        });}
    }
    private void effectOptions(LinearLayout parent)throws Exception{
        LinearLayout row=originalRow(parent);int count=options.family==VivoOptions.FLASH?5:4;
        for(int i=1;i<=count;i++){final int style=i;String label=options.family==VivoOptions.FLASH?runtime.getString(ui.id("string","flash_style_"+i)):null;
            option(row,"vivo/ui/"+category()+"/effect_type/"+i+".webp",label,options.style==i,()->{options.style=style;saveDraft();showPanel(1);});}
        if(options.family==VivoOptions.LIQUID&&options.style>1){TextView label=ui.panelText("Refraction",14);parent.addView(label);SeekBar seek=new SeekBar(ui);seek.setMax(3);seek.setProgress(options.refraction-1);parent.addView(seek);seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onProgressChanged(SeekBar s,int p,boolean user){if(user){options.refraction=p+1;main.removeCallbacks(saveCrop);main.postDelayed(saveCrop,90);}}public void onStopTrackingTouch(SeekBar s){saveDraft();}});}
        if(options.family==VivoOptions.FLASH&&options.style==3){
            JSONArray list=new JSONObject(AssetGl.text(runtime.getAssets(),"vivo/ui/flash/panelConfig.json")).getJSONArray("FlashCardEffect").getJSONObject(2).getJSONArray("patternIcons");
            LinearLayout patterns=originalRow(parent);for(int i=0;i<list.length();i++){JSONObject j=list.getJSONObject(i);String name=j.getString("name");option(patterns,"vivo/ui/flash/"+j.getString("darkIcon"),null,name.equals(options.pattern),()->{options.pattern=name;saveDraft();showPanel(1);});}
        }
    }
    private void rasterOptions(LinearLayout parent)throws Exception{
        HorizontalScrollView scroll=new HorizontalScrollView(ui);scroll.setHorizontalScrollBarEnabled(false);LinearLayout row=new LinearLayout(ui);row.setPadding(ui.dp(16),ui.dp(16),ui.dp(16),ui.dp(16));scroll.addView(row);parent.addView(scroll);
        VivoCalls api=new VivoCalls(runtime);
        for(int i=1;i<=4;i++){final int style=i;View tile=ui.inflate("raster_trans_list_item_layout",row);row.addView(tile);tile.findViewById(ui.id("id","iv_selected")).setVisibility(options.style==i?View.VISIBLE:View.GONE);
            Object pag=tile.findViewById(ui.id("id","iv_style_img"));Object composition=api.type("org.libpag.PAGFile").getMethod("Load",android.content.res.AssetManager.class,String.class).invoke(null,runtime.getAssets(),"vivo/ui/raster/icon_"+i+".pag");
            api.call(pag,"setComposition",new Class<?>[]{api.type("org.libpag.PAGComposition")},composition);api.call(pag,"setScaleMode",new Class<?>[]{int.class},3);api.call(pag,"setRepeatCount",new Class<?>[]{int.class},1);
            ((View)pag).post(()->{try{api.call(pag,"setCurrentFrame",new Class<?>[]{int.class},0);api.call(pag,"flush");}catch(Exception e){android.util.Log.w("AliveClean","Vivo option preview failed",e);}});
            tile.setContentDescription("Lenticular effect "+i);tile.setOnClickListener(v->{options.style=style;saveDraft();showPanel(0);});}
    }
    private void sensitivity(LinearLayout parent){
        TextView label=ui.panelText(sensitivityLabel(),14);parent.addView(label);
        SeekBar seek=new SeekBar(ui);ui.tintSlider(seek);seek.setMax(100);seek.setProgress(options.sensitivity+50);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,ui.dp(38));lp.setMargins(ui.dp(24),0,ui.dp(24),0);parent.addView(seek,lp);
        seek.setContentDescription("Sensor sensitivity, minus 50 to plus 50, 0 is the Vivo default");
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onProgressChanged(SeekBar s,int p,boolean user){if(user){options.sensitivity=p-50;label.setText(sensitivityLabel());main.removeCallbacks(saveCrop);main.postDelayed(saveCrop,120);}}public void onStopTrackingTouch(SeekBar s){main.removeCallbacks(saveCrop);saveDraft();}});
        LinearLayout ends=new LinearLayout(ui);ends.setPadding(ui.dp(26),0,ui.dp(26),0);parent.addView(ends);
        TextView low=ui.text("−50  Slower",12),high=ui.text("Faster  +50",12);low.setGravity(Gravity.START);high.setGravity(Gravity.END);low.setTextColor(0xffbdbdbd);high.setTextColor(0xffbdbdbd);ends.addView(low,new LinearLayout.LayoutParams(0,-2,1));ends.addView(high,new LinearLayout.LayoutParams(0,-2,1));
        TextView reset=ui.text("Restore default (0)",13);reset.setTextColor(0xff70aeff);parent.addView(reset,new LinearLayout.LayoutParams(-1,ui.dp(32)));reset.setOnClickListener(v->{main.removeCallbacks(saveCrop);options.sensitivity=0;seek.setProgress(50);label.setText(sensitivityLabel());saveDraft();});
    }
    private String sensitivityLabel(){return "Sensitivity  "+(options.sensitivity>0?"+":"")+options.sensitivity+(options.sensitivity==0?" (Vivo default)":"");}
    private static String slotName(int index){return index==0?"Cover image/video":"Lenticular image/video "+index;}
    private void rasterMediaButtons(LinearLayout parent){
        LinearLayout slots=new LinearLayout(this);slots.setOrientation(1);slots.setPadding(ui.dp(18),0,ui.dp(18),0);parent.addView(slots);
        for(int i=0;i<3;i++){
            final int index=i;
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(ui.dp(14),0,ui.dp(14),0);row.setBackground(ui.capsule());
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,ui.dp(43));lp.bottomMargin=ui.dp(5);slots.addView(row,lp);
            TextView title=ui.text(slotName(i),14);title.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);row.addView(title,new LinearLayout.LayoutParams(0,-1,1));
            TextView detail=slotDetails[i]=ui.text("",12);detail.setTextColor(0xffbdbdbd);row.addView(detail,new LinearLayout.LayoutParams(-2,-1));
            row.setContentDescription(slotName(i));row.setOnClickListener(v->showSlotChoices(index));
        }
        LinearLayout actions=new LinearLayout(this);slots.addView(actions,new LinearLayout.LayoutParams(-1,ui.dp(44)));
        String[] names={"Pick several","Tilt video","Effects"};
        Runnable[] clicks={()->chooseMedia(VivoMediaSelection.BATCH_IMAGES),()->chooseMedia(VivoMediaSelection.VIDEO),()->showPanel(0)};
        for(int i=0;i<names.length;i++){final Runnable click=clicks[i];TextView button=ui.text(names[i],14);actions.addView(button,new LinearLayout.LayoutParams(0,-1,1));button.setOnClickListener(v->{if(!busy)click.run();});}
        screenButtons(slots);
        updateSlotDetails();
    }
    private void updateSlotDetails(){
        for(int i=0;i<3;i++)if(slotDetails[i]!=null){
            String type=i<options.rasterVideos.size()&&!options.rasterVideos.get(i).isEmpty()?"Looping video":"Image";
            if(!options.video.isEmpty()&&i>0)type="Tilt video mode";
            else if(i>=options.photos.size())type=options.photos.isEmpty()?"Default image":"Not added";
            slotDetails[i].setText(type+"  ›");
        }
    }
    private void showSlotChoices(int index){
        if(busy)return;
        new AlertDialog.Builder(this).setTitle(slotName(index)).setItems(new String[]{"Choose an image","Choose a video · muted loop","Crop / rotate","Change order","Restore defaults"},(d,which)->{
            if(which==0||which==1)chooseMedia((which==0?VivoMediaSelection.SLOT_IMAGE:VivoMediaSelection.SLOT_VIDEO)+index);
            else if(which==2)editSlot(index);
            else if(which==3)reorderSlot(index);
            else new AlertDialog.Builder(this).setMessage("Restore the default images and crops for all three positions?").setNegativeButton("Cancel",null).setPositiveButton("Restore",(dialog,w)->{options=VivoMediaSelection.defaults(options);saveDraft();loadImageSize();}).show();
        }).setNegativeButton("Cancel",null).show();
    }
    private void reorderSlot(int index){
        if(!options.video.isEmpty()){toast("Tilt video does not use an image order");return;}
        String[] names=new String[2];int[] targets=new int[2];for(int i=0,n=0;i<3;i++)if(i!=index){targets[n]=i;names[n++]="Swap with "+slotName(i)+"";}
        new AlertDialog.Builder(this).setTitle("Change order").setItems(names,(d,which)->{
            if(busy)return;busy=true;apply.setEnabled(false);VivoMediaSelection selection=new VivoMediaSelection(getApplicationContext(),options);
            new Thread(()->{try{selection.swapSlots(runtime,index,targets[which]);runOnUiThread(()->{busy=false;if(isDestroyed()){selection.discard();return;}options=selection.result;apply.setEnabled(true);saveDraft();loadImageSize();});}
                catch(Exception e){selection.discard();runOnUiThread(()->{busy=false;if(!isDestroyed()){apply.setEnabled(true);toast("Could not change the order: "+e.getMessage());}});}},"VivoSlotOrder").start();
        }).show();
    }
    private void editSlot(int index){
        if(busy||runtime==null)return;
        if(!options.video.isEmpty()&&index>0){toast("Tilt video uses the pinch and move from the main preview");return;}
        if(!options.photos.isEmpty()&&index>=options.photos.size()){toast("Choose media for this position first");return;}
        busy=true;apply.setEnabled(false);VivoOptions selected=VivoOptions.parse(options.json());
        new Thread(()->{try{
            Bitmap bitmap=VivoImages.slot(this,runtime,selected,index);
            runOnUiThread(()->{busy=false;if(isDestroyed()||!selected.json().equals(options.json())){bitmap.recycle();return;}apply.setEnabled(true);
                slotEditor=new VivoSlotCropEditor(this,slotName(index),bitmap,selected.slots[index],index<selected.rasterVideos.size()&&!selected.rasterVideos.get(index).isEmpty(),slot->{
                    if(isDestroyed()||!selected.json().equals(options.json()))return;options.slots[index]=slot;saveDraft();loadImageSize();
                });
            });
        }catch(Exception e){runOnUiThread(()->{busy=false;if(!isDestroyed()){apply.setEnabled(true);toast("Could not edit the media: "+e.getMessage());}});}},"VivoSlotCrop").start();
    }
    private void showWallpaperChoices(){
        if(busy)return;
        if(mode!=1){
            final int own=mode==0?0:1;
            new AlertDialog.Builder(this).setTitle(mode==0?"AOD photo":"Home photo").setItems(new String[]{"Same as lock screen","Meizu static wallpapers","Choose a photo"},(dialog,which)->{
                if(which==0){options.own[own]="";saveDraft();configureCrop();}
                else if(which==1)chooseBundled(own);
                else chooseMedia(VivoMediaSelection.OWN+own);
            }).setNegativeButton("Cancel",null).show();
            return;
        }
        new AlertDialog.Builder(this).setTitle("Wallpaper").setItems(new String[]{"Restore defaults","Choose a wallpaper"},(dialog,which)->{
            if(which==0){options=VivoMediaSelection.defaults(options);saveDraft();loadImageSize();}
            else chooseMedia(VivoMediaSelection.WALLPAPER);
        }).setNegativeButton("Cancel",null).show();
    }
    private void chooseBundled(int own){
        try{
            WallpaperLibrary.show(this,new OfficialDialogs(new OfficialUi(this,true)),asset->load(selection->selection.importOwn(own,ImageDecoder.createSource(getAssets(),asset))));
        }catch(Exception e){android.util.Log.e("AliveClean","Static wallpapers unavailable",e);toast("Could not open the static wallpapers: "+e.getMessage());}
    }
    private interface Import {void into(VivoMediaSelection selection)throws Exception;}
    private void chooseMedia(int kind){
        if(busy)return;
        boolean video=kind==VivoMediaSelection.VIDEO||kind>=VivoMediaSelection.SLOT_VIDEO&&kind<VivoMediaSelection.SLOT_VIDEO+3;
        try{startActivityForResult(PhotoSources.vivoMedia(this,video?"video/*":"image/*",kind==VivoMediaSelection.BATCH_IMAGES)
            .putExtra(Intent.EXTRA_TITLE,kind==VivoMediaSelection.BATCH_IMAGES?"Pick 1 to 3: cover, lenticular 1, lenticular 2, in order":"Choose media"),kind);}
        catch(ActivityNotFoundException|SecurityException e){toast("Could not open the gallery; check that it is available");}
    }
    private void applyWallpaper(){
        if(busy||applyCheck.busy())return;saveDraft();
        try{
            applyCheck.begin();
            applyCheck.opened(WallpaperPicker.open(this,new ComponentName(this,CleanWallpaper.class),20));
        }catch(RuntimeException e){applyCheck.cancel();toast("Could not open the apply page: "+e.getMessage());}
    }
    private void commit(){
        if(!new SceneOptions(getSharedPreferences(SceneOptions.DRAFT,0)).save(getSharedPreferences(SceneOptions.APPLIED,0))){toast("Could not save; try again");return;}
        SceneProvider.changed(this);
        if(!Platform.colorOs()){toast(Platform.appliedMessage());return;}
        busy=true;if(apply!=null)apply.setEnabled(false);toast("Wallpaper applied; setting up AOD");
        new Thread(()->{String message;try{message=RootBridge.prepareAod(this);}catch(Exception e){message="Wallpaper applied, but AOD setup did not finish: "+e.getMessage();}final String done=message;runOnUiThread(()->{busy=false;if(!isDestroyed()){if(apply!=null)apply.setEnabled(true);toast(done);}});},"VivoApply").start();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==20){applyCheck.returned(result);return;}
        if(result!=RESULT_OK||data==null||!(request>=10&&request<=15||VivoMediaSelection.isSlot(request)||VivoMediaSelection.isOwn(request)||request==VivoMediaSelection.BATCH_IMAGES)||busy)return;
        if(runtime==null||apply==null){pendingMedia=data;pendingMediaRequest=request;return;}
        ArrayList<Uri> uris=new ArrayList<>();if(data.getClipData()!=null)for(int i=0;i<data.getClipData().getItemCount();i++)uris.add(data.getClipData().getItemAt(i).getUri());else if(data.getData()!=null)uris.add(data.getData());
        if(uris.isEmpty())return;
        load(selection->selection.importUris(runtime,request,uris));
    }
    private void load(Import source){
        if(busy)return;
        VivoMediaSelection selection=new VivoMediaSelection(getApplicationContext(),options);
        busy=true;apply.setEnabled(false);
        new Thread(()->{try{
            source.into(selection);
            runOnUiThread(()->{if(isDestroyed()){selection.discard();return;}options=selection.result;saveDraft();loadImageSize();
                busy=false;apply.setEnabled(true);
            });
        }catch(Exception e){selection.discard();runOnUiThread(()->{busy=false;if(!isDestroyed()){apply.setEnabled(true);toast("Could not import the media: "+e.getMessage());}});}},"VivoImport").start();
    }
    private void editMask(boolean subject,int area){
        if(busy||runtime==null)return;busy=true;apply.setEnabled(false);
        VivoOptions selected=VivoOptions.parse(options.json());
        new Thread(()->{try(VivoImages images=VivoImages.load(this,runtime,selected)){
            Bitmap photo=images.photos.get(0).copy(Bitmap.Config.ARGB_8888,false);
            Bitmap source=subject?images.subject:images.paint;
            Bitmap initial=source==null?null:source.copy(Bitmap.Config.ARGB_8888,false);
            runOnUiThread(()->{busy=false;if(!isDestroyed())apply.setEnabled(true);if(isDestroyed()||!selected.json().equals(options.json())){photo.recycle();if(initial!=null)initial.recycle();return;}
                maskEditor=new VivoMaskEditor(this,photo,initial,subject,file->{
                    if(isDestroyed()||!selected.json().equals(options.json())){deleteFile(file);return;}
                    if(subject)options.subject=file;else options.paint=file;options.area=area;saveDraft();
                });
            });
        }catch(Exception e){runOnUiThread(()->{busy=false;if(!isDestroyed()){apply.setEnabled(true);toast("Could not open the editor: "+e.getMessage());}});}},"VivoMaskLoad").start();
    }
    private void toast(String text){Toast.makeText(this,text,Toast.LENGTH_LONG).show();}
    @Override public void onSurfaceTextureAvailable(SurfaceTexture texture,int width,int height){surface=new Surface(texture);if(renderer!=null)renderer.attach(surface,width,height);configureCrop();}
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture texture,int width,int height){if(renderer!=null&&surface!=null)renderer.attach(surface,width,height);configureCrop();}
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture texture){if(renderer!=null)renderer.detach();if(surface!=null){surface.release();surface=null;}return true;}
    @Override public void onSurfaceTextureUpdated(SurfaceTexture texture){}
    @Override protected void onResume(){super.onResume();resumed=true;if(renderer!=null)renderer.visible(true);applyCheck.resume();}
    @Override protected void onPause(){resumed=false;applyCheck.pause();if(renderer!=null)renderer.visible(false);super.onPause();}
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putString("options",options.json());state.putInt("mode",mode);applyCheck.save(state);if(pendingMedia!=null){state.putParcelable("pendingMedia",pendingMedia);state.putInt("pendingMediaRequest",pendingMediaRequest);}}
    @Override protected void onDestroy(){applyCheck.cancel();main.removeCallbacksAndMessages(null);if(panel!=null)panel.dismiss();if(maskEditor!=null)maskEditor.close();if(slotEditor!=null)slotEditor.close();if(renderer!=null)renderer.close();super.onDestroy();}
}
