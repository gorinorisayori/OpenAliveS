package org.aliveclean;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.Locale;
import java.util.function.IntConsumer;

/** Presets, three sliders and a color code. The preview follows; closing without Done restores. */
final class BubbleColorPicker {
    private static final int[] PRESETS={0xffff6fae,0xffff4d4d,0xffff9838,0xffffd53d,0xff41d67c,0xff2fc6ff,0xff3d6bff,0xff7b4dff,0xfff2f2f2,0xff202028};
    private static final String[] PRESET_NAMES={"Pink","Red","Orange","Yellow","Green","Sky blue","Blue","Purple","White","Black"};
    private final Context ui;
    private final IntConsumer changed;
    private final float[] hsv=new float[3];
    private final SeekBar[] sliders=new SeekBar[3];
    private final View sample;
    private final EditText code;
    private boolean binding,done;

    static void show(Context ui,OfficialDialogs dialogs,String title,int color,IntConsumer changed){
        LinearLayout content=new LinearLayout(ui);content.setOrientation(LinearLayout.VERTICAL);
        BubbleColorPicker picker=new BubbleColorPicker(ui,content,changed);
        picker.set(color,false);
        TextView finish=new TextView(ui);finish.setText("Done");finish.setTextColor(0xff70aeff);finish.setTextSize(16);finish.setGravity(Gravity.CENTER);
        finish.setPadding(0,picker.dp(12),0,picker.dp(12));content.addView(finish,new LinearLayout.LayoutParams(-1,-2));
        Dialog dialog=dialogs.content(title,content);
        finish.setOnClickListener(v->{picker.done=true;dialog.dismiss();});
        dialog.setOnDismissListener(d->{if(!picker.done)changed.accept(color);});
        dialog.show();
        // Keep the wallpaper behind the sheet bright enough to judge the color.
        if(dialog.getWindow()!=null){dialog.getWindow().setGravity(Gravity.BOTTOM);dialog.getWindow().setDimAmount(.1f);}
    }

    private BubbleColorPicker(Context ui,LinearLayout content,IntConsumer changed){
        this.ui=ui;this.changed=changed;content.setPadding(dp(16),dp(4),dp(16),0);
        for(int line=0;line<2;line++){
            LinearLayout row=new LinearLayout(ui);
            for(int i=line*5;i<line*5+5;i++){
                final int preset=PRESETS[i];FrameLayout cell=new FrameLayout(ui);View dot=new View(ui);dot.setBackground(circle(preset));
                cell.addView(dot,new FrameLayout.LayoutParams(dp(32),dp(32),Gravity.CENTER));cell.setContentDescription(PRESET_NAMES[i]);
                cell.setOnClickListener(v->set(preset,true));row.addView(cell,new LinearLayout.LayoutParams(0,dp(48),1));
            }
            content.addView(row,new LinearLayout.LayoutParams(-1,-2));
        }
        String[] names={"Color","Strength","Brightness"};int[] ranges={359,100,100};
        for(int i=0;i<3;i++){
            TextView label=new TextView(ui);label.setText(names[i]);label.setTextColor(0xffbdbdbd);label.setTextSize(13);label.setPadding(0,dp(6),0,0);content.addView(label);
            final int channel=i;SeekBar slider=sliders[i]=new SeekBar(ui);slider.setMax(ranges[i]);slider.setContentDescription(names[i]);
            slider.setThumbTintList(ColorStateList.valueOf(-1));slider.setSplitTrack(false);
            if(Build.VERSION.SDK_INT>=29){slider.setMinHeight(dp(8));slider.setMaxHeight(dp(8));}
            slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onStartTrackingTouch(SeekBar bar){}
                public void onStopTrackingTouch(SeekBar bar){}
                public void onProgressChanged(SeekBar bar,int value,boolean user){
                    if(binding)return;hsv[channel]=channel==0?value:value/100f;show(true);changed.accept(Color.HSVToColor(hsv));
                }
            });
            content.addView(slider,new LinearLayout.LayoutParams(-1,dp(40)));
        }
        LinearLayout row=new LinearLayout(ui);row.setGravity(Gravity.CENTER_VERTICAL);
        sample=new View(ui);row.addView(sample,new LinearLayout.LayoutParams(dp(32),dp(32)));
        code=new EditText(ui);code.setSingleLine();code.setTextColor(-1);code.setHintTextColor(0xff999999);code.setHint("#RRGGBB");code.setContentDescription("Color code");
        code.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);code.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(7)});
        code.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable text){
                if(binding)return;String value=text.toString().trim();if(value.startsWith("#"))value=value.substring(1);
                if(value.matches("[0-9a-fA-F]{6}")){Color.colorToHSV(0xff000000|Integer.parseInt(value,16),hsv);show(false);changed.accept(0xff000000|Integer.parseInt(value,16));}
            }
        });
        LinearLayout.LayoutParams field=new LinearLayout.LayoutParams(0,-2,1);field.leftMargin=dp(12);row.addView(code,field);
        content.addView(row,new LinearLayout.LayoutParams(-1,-2));
    }

    private void set(int color,boolean notify){Color.colorToHSV(color,hsv);show(true);if(notify)changed.accept(color);}
    /** @param writeCode false while the user types, so the cursor stays in place. */
    private void show(boolean writeCode){
        int color=Color.HSVToColor(hsv);binding=true;
        sliders[0].setProgress(Math.round(hsv[0])%360);sliders[1].setProgress(Math.round(hsv[1]*100));sliders[2].setProgress(Math.round(hsv[2]*100));
        track(0,0xffff0000,0xffffff00,0xff00ff00,0xff00ffff,0xff0000ff,0xffff00ff,0xffff0000);
        track(1,Color.HSVToColor(new float[]{hsv[0],0,hsv[2]}),Color.HSVToColor(new float[]{hsv[0],1,hsv[2]}));
        track(2,0xff000000,Color.HSVToColor(new float[]{hsv[0],hsv[1],1}));
        sample.setBackground(circle(color));
        if(writeCode)code.setText(String.format(Locale.ROOT,"#%06X",color&0xffffff));
        binding=false;
    }
    private void track(int slider,int... colors){
        GradientDrawable line=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,colors);line.setCornerRadius(dp(4));
        android.graphics.Rect bounds=sliders[slider].getProgressDrawable()==null?null:sliders[slider].getProgressDrawable().copyBounds();
        sliders[slider].setProgressDrawable(line);if(bounds!=null)line.setBounds(bounds);
    }
    static GradientDrawable circle(int color){GradientDrawable dot=new GradientDrawable();dot.setShape(GradientDrawable.OVAL);dot.setColor(color);dot.setStroke(2,0x66ffffff);return dot;}
    private int dp(int n){return Math.round(n*ui.getResources().getDisplayMetrics().density);}
}
