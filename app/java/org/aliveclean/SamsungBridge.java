package org.aliveclean;

import android.content.Context;
import android.os.*;
import de.robv.android.xposed.*;

/**
 * Optional SystemUI extra for Samsung: reports wake, sleep and unlock a little earlier.
 *
 * <p>Only class and method names published in AOSP SystemUI are used. It has not been checked
 * whether One UI still ships or calls them, so each one is optional: a missing name is logged and
 * skipped, and the wallpaper never depends on this bridge.</p>
 */
final class SamsungBridge {
    private static boolean installed;
    private static Handler worker;

    static synchronized void install(ClassLoader loader){
        if(installed)return;
        int ready=0;
        if(hook(loader,"com.android.systemui.keyguard.WakefulnessLifecycle","dispatchStartedGoingToSleep",0,false))ready++;
        if(hook(loader,"com.android.systemui.keyguard.WakefulnessLifecycle","dispatchStartedWakingUp",1,false))ready++;
        if(hook(loader,"com.android.systemui.statusbar.policy.KeyguardStateControllerImpl","notifyKeyguardGoingAway",2,true))ready++;
        // SystemUI also loads plugin contexts whose loader has none of these classes.
        installed=ready>0;
        if(installed)XposedBridge.log("OpenAlive: Samsung SystemUI hints installed "+ready+"/3");
    }

    private static boolean hook(ClassLoader loader,String type,String method,int mode,boolean onlyWhenTrue){
        try{
            Class<?> target=XposedHelpers.findClassIfExists(type,loader);
            if(target==null){XposedBridge.log("OpenAlive: optional class not found: "+type);return false;}
            boolean hooked=!XposedBridge.hookAllMethods(target,method,new XC_MethodHook(){
                @Override protected void beforeHookedMethod(MethodHookParam call){
                    try{
                        if(onlyWhenTrue&&(call.args.length==0||!Boolean.TRUE.equals(call.args[0])))return;
                        send(mode);
                    }catch(Throwable error){XposedBridge.log("OpenAlive: scene hint skipped: "+error);}
                }
            }).isEmpty();
            if(!hooked)XposedBridge.log("OpenAlive: optional method not found: "+type+"#"+method);
            return hooked;
        }catch(Throwable error){
            XposedBridge.log("OpenAlive: optional hook unavailable: "+type+"#"+method+": "+error);
            return false;
        }
    }

    private static synchronized void send(int mode){
        Context context=ModuleActivationHook.context();
        if(context==null)return;
        if(worker==null){HandlerThread thread=new HandlerThread("OpenAliveHints");thread.start();worker=new Handler(thread.getLooper());}
        long time=SystemClock.uptimeMillis();
        worker.post(()->{
            try{SceneHints.send(context,mode,time);}
            catch(RuntimeException error){android.util.Log.w("AliveClean","Scene hint not sent",error);}
        });
    }
    private SamsungBridge(){}
}
