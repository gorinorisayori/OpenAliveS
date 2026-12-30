package org.aliveprobe;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.View;
import android.widget.*;

/** Opens the system preview for each wallpaper and writes down what the system did with it. */
public final class Main extends Activity {
    private static final String[] NAMES={"1 · red","2 · green","3 · blue","4 · OpenAlive itself"};
    private static final ComponentName[] TARGETS={
        new ComponentName("org.aliveprobe","org.aliveprobe.Probe$One"),new ComponentName("org.aliveprobe","org.aliveprobe.Probe$Two"),
        new ComponentName("org.aliveprobe","org.aliveprobe.Probe$Three"),new ComponentName("org.aliveclean","org.aliveclean.CleanWallpaper")};
    private final Handler main=new Handler(Looper.getMainLooper());
    private TextView output;

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        int pad=(int)(20*getResources().getDisplayMetrics().density);
        LinearLayout page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setPadding(pad,pad*3,pad,pad*3);
        TextView help=new TextView(this);help.setTextSize(16);help.setText("Tap 1 and set it as your wallpaper, home and lock. Come back here, wait 5 seconds, then do 2, 3 and 4 the same way. Tap Copy report at the end.");page.addView(help);
        for(int i=0;i<NAMES.length;i++){
            final int index=i;Button button=new Button(this);button.setAllCaps(false);button.setText(NAMES[i]);
            button.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View view){open(index);}});page.addView(button);
        }
        Button copy=new Button(this);copy.setAllCaps(false);copy.setText("Copy report");
        copy.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View view){
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Wallpaper test",report()));Toast.makeText(Main.this,"Copied",Toast.LENGTH_SHORT).show();
        }});page.addView(copy);
        output=new TextView(this);output.setTextSize(11);output.setTypeface(android.graphics.Typeface.MONOSPACE);output.setTextIsSelectable(true);page.addView(output);
        ScrollView scroll=new ScrollView(this);scroll.addView(page);setContentView(scroll);
        if(state==null)Log.add(this,"app opened, "+status());
    }
    private void open(int index){
        ComponentName target=TARGETS[index];
        Intent intent=new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,target);
        ComponentName preview=intent.resolveActivity(getPackageManager());
        String installed="";
        if(index==3)try{installed=", OpenAlive "+getPackageManager().getPackageInfo("org.aliveclean",0).versionName;}catch(android.content.pm.PackageManager.NameNotFoundException missing){installed=", OpenAlive is not installed";}
        Log.add(this,"== test "+(index+1)+" via "+(preview==null?"nothing":preview.flattenToShortString())+installed+", "+status());
        try{startActivityForResult(intent,index);}catch(RuntimeException error){Log.add(this,"could not open: "+error);}
    }
    @Override protected void onActivityResult(final int request,int result,Intent data){
        super.onActivityResult(request,result,data);Log.add(this,"test "+(request+1)+" result "+result+", "+status());
        for(final int seconds:new int[]{1,5})main.postDelayed(new Runnable(){@Override public void run(){Log.add(Main.this,"test "+(request+1)+" after "+seconds+" s, "+status());show();}},seconds*1000L);
    }
    @Override protected void onResume(){super.onResume();show();}
    private void show(){output.setText(report());}

    private String status(){
        WallpaperManager manager=WallpaperManager.getInstance(this);
        return "home "+name(manager.getWallpaperInfo())+" id "+manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
                +", lock "+(Build.VERSION.SDK_INT>=34?name(manager.getWallpaperInfo(WallpaperManager.FLAG_LOCK)):"?")+" id "+manager.getWallpaperId(WallpaperManager.FLAG_LOCK);
    }
    private static String name(WallpaperInfo info){return info==null?"-":info.getComponent().flattenToShortString();}
    private String report(){
        StringBuilder text=new StringBuilder(Build.MODEL+", Android "+Build.VERSION.RELEASE+", SDK "+Build.VERSION.SDK_INT+", "+Build.DISPLAY+"\nnow: "+status()+"\n");
        if(Build.VERSION.SDK_INT>=30)for(ApplicationExitInfo exit:getSystemService(ActivityManager.class).getHistoricalProcessExitReasons(null,0,3))
            text.append("exit reason ").append(exit.getReason()).append(' ').append(exit.getDescription()).append('\n');
        return text.append(Log.text(this)).toString();
    }
}
