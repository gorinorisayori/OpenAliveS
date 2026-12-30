package org.aliveclean;

import android.app.WallpaperInfo;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Package-scoped wallpaper capability bridge. No checks run inside the render loop. */
public final class CleanHooks implements IXposedHookLoadPackage {
    private static final String SYSTEM_UI="com.android.systemui",OPLUS_WALLPAPERS="com.oplus.wallpapers";
    /**
     * Off by default on Samsung, where forcing ambient mode is unchecked. For testing:
     * {@code adb shell setprop persist.log.tag.OpenAliveAmbient DEBUG}, then restart the framework.
     */
    private static final String AMBIENT_TEST_TAG="OpenAliveAmbient";
    private static boolean ambientHooked;

    @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p){
        boolean framework="android".equals(p.packageName);
        if(!framework&&!SYSTEM_UI.equals(p.packageName)&&!OPLUS_WALLPAPERS.equals(p.packageName))return;
        if(SYSTEM_UI.equals(p.packageName))step("module status",ModuleActivationHook::install);
        if(Platform.samsung()){
            if(android.util.Log.isLoggable(AMBIENT_TEST_TAG,android.util.Log.DEBUG)&&(!framework||grantAmbient(p.classLoader)))
                step("ambient test",CleanHooks::reportAmbient);
            if(SYSTEM_UI.equals(p.packageName))step("Samsung hints",()->SamsungBridge.install(p.classLoader));
            return;
        }
        if(OPLUS_WALLPAPERS.equals(p.packageName))step("clock policy",()->NativeClockApplyPolicy.install(p.classLoader));
        if(!framework)step("clock fonts",()->ColorOsNativeClockFonts.install(p.classLoader));
        // The wallpaper no longer declares ambient mode itself: without this module the framework
        // would refuse to bind it. Report it only where the binding check is also satisfied.
        if(!framework||grantAmbient(p.classLoader))step("ambient mode",CleanHooks::reportAmbient);
        if(SYSTEM_UI.equals(p.packageName))step("ColorOS bridge",()->ColorOsBridge.install(p.classLoader));
        {if(Diagnostics.TRACE)XposedBridge.log("AliveClean: platform hooks v26 loaded in "+p.packageName);}
    }

    private static synchronized void reportAmbient(){
        if(ambientHooked)return;
        XposedHelpers.findAndHookMethod(WallpaperInfo.class,"supportsAmbientMode",new XC_MethodHook(){
            @Override protected void afterHookedMethod(MethodHookParam call){
                if("org.openalives".equals(((WallpaperInfo)call.thisObject).getPackageName()))call.setResult(true);
            }
        });
        ambientHooked=true;
    }

    /** Binding checks this exact permission independently of supportsAmbientMode(). */
    private static boolean grantAmbient(ClassLoader loader){
        try{
            // Verified on ColorOS against WallpaperManagerService and IPackageManagerBase Smali.
            Class<?> base=XposedHelpers.findClassIfExists("com.android.server.pm.IPackageManagerBase",loader);
            if(base==null){XposedBridge.log("AliveClean: ambient permission adapter unavailable on this framework");return false;}
            XposedHelpers.findAndHookMethod(base,"checkPermission",String.class,String.class,int.class,new XC_MethodHook(){
                @Override protected void beforeHookedMethod(MethodHookParam call){
                    if("android.permission.AMBIENT_WALLPAPER".equals(call.args[0])&&"org.openalives".equals(call.args[1]))call.setResult(android.content.pm.PackageManager.PERMISSION_GRANTED);
                }
            });
            return true;
        }catch(Throwable error){XposedBridge.log("AliveClean: ambient permission adapter failed: "+error);return false;}
    }

    /** One unavailable adapter must not stop the others, or the hooked system process. */
    private static void step(String name,Runnable action){
        try{action.run();}catch(Throwable error){XposedBridge.log("AliveClean: "+name+" unavailable: "+error);}
    }
}
