package org.aliveclean;

import android.app.Activity;
import android.app.WallpaperInfo;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/**
 * Decides whether the system preview really set our wallpaper. Some systems return to the editor
 * first, sometimes with a canceled result, and switch the wallpaper a moment later. One look right
 * after the result then reports a failure for a wallpaper that is in place.
 */
final class ApplyCheck {
    interface Outcome {
        void applied();
        /** @param active this app already is the wallpaper, but nothing shows that it was set again. */
        void unconfirmed(boolean active,String details);
    }
    static final int INTERVAL=400,ATTEMPTS=15;
    private static ApplyCheck waiting;
    private static int engines,enginesStarted;

    private final WallpaperManager manager;
    private final ComponentName wallpaper;
    private final Outcome outcome;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Runnable tick=this::tick;
    private int previousHomeId,previousLockId,previousEngines,result,attempts;
    private boolean open,returned,reliable,resumed;

    ApplyCheck(WallpaperManager manager,ComponentName wallpaper,Outcome outcome){this.manager=manager;this.wallpaper=wallpaper;this.outcome=outcome;}

    /** The system preview is open and has not answered yet. */
    boolean busy(){return open&&!returned;}
    boolean open(){return open;}

    /** Call before the preview opens; replaces a check that is still running. */
    void begin(){
        main.removeCallbacks(tick);
        previousHomeId=manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM);previousLockId=manager.getWallpaperId(WallpaperManager.FLAG_LOCK);
        previousEngines=enginesStarted;open=true;returned=false;reliable=false;waiting=this;
    }
    void opened(boolean reliableResult){reliable=reliableResult;}
    void cancel(){open=false;main.removeCallbacks(tick);if(waiting==this)waiting=null;}

    void returned(int result){
        if(!open)return;
        this.result=result;returned=true;attempts=0;main.removeCallbacks(tick);tick();
    }
    void resume(){resumed=true;if(open&&returned){attempts=0;main.removeCallbacks(tick);tick();}}
    void pause(){resumed=false;main.removeCallbacks(tick);}

    private void tick(){
        if(!open)return;
        if(confirmed()){cancel();outcome.applied();return;}
        // The result may arrive while the preview still covers the editor; wait for the editor.
        if(!returned||!resumed)return;
        if(++attempts<ATTEMPTS){main.postDelayed(tick,INTERVAL);return;}
        boolean active=active();String details=details();
        cancel();outcome.unconfirmed(active,details);
    }
    private boolean confirmed(){
        if(WallpaperPicker.applied(manager,wallpaper,returned?result:Activity.RESULT_CANCELED,reliable,previousHomeId,previousLockId))return true;
        // A preview engine is gone once the preview has closed; one that stays is the wallpaper.
        return returned&&engines>0&&enginesStarted!=previousEngines;
    }
    private boolean active(){
        return engines>0||matches(manager.getWallpaperInfo())||Build.VERSION.SDK_INT>=34&&matches(manager.getWallpaperInfo(WallpaperManager.FLAG_LOCK));
    }
    private boolean matches(WallpaperInfo info){return info!=null&&wallpaper.equals(info.getComponent());}
    private static String name(WallpaperInfo info){return info==null?"none reported":info.getComponent().getPackageName();}
    private String details(){
        return "result "+result+(reliable?"":" (list)")
                +"\nhome "+name(manager.getWallpaperInfo())+", id "+previousHomeId+" > "+manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
                +"\nlock "+(Build.VERSION.SDK_INT>=34?name(manager.getWallpaperInfo(WallpaperManager.FLAG_LOCK)):"unknown")+", id "+previousLockId+" > "+manager.getWallpaperId(WallpaperManager.FLAG_LOCK)
                +"\nengines "+engines+", started "+(enginesStarted-previousEngines)
                +"\nAndroid SDK "+Build.VERSION.SDK_INT;
    }

    /** Live engines of {@link CleanWallpaper}, which shares the editor's process and main thread. */
    static void engineStarted(){
        engines++;enginesStarted++;
        // Some systems go to the home screen instead of returning to the editor.
        ApplyCheck check=waiting;if(check!=null)check.main.postDelayed(check.tick,INTERVAL);
    }
    static void engineStopped(){engines--;}

    void save(Bundle state){
        state.putBoolean("apply_open",open);state.putBoolean("apply_returned",returned);state.putBoolean("apply_reliable",reliable);
        state.putInt("apply_result",result);state.putInt("apply_home",previousHomeId);state.putInt("apply_lock",previousLockId);
    }
    void restore(Bundle state){
        open=state.getBoolean("apply_open",false);returned=state.getBoolean("apply_returned",false);reliable=state.getBoolean("apply_reliable",false);
        result=state.getInt("apply_result",0);previousHomeId=state.getInt("apply_home",0);previousLockId=state.getInt("apply_lock",0);
        previousEngines=enginesStarted;if(open)waiting=this;
    }
}
