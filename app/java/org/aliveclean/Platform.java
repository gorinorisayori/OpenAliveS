package org.aliveclean;

import android.os.Build;

/**
 * Which vendor system this process runs on. The ColorOS adapters (root helper, AOD provider,
 * SystemUI bridge) must only run on ColorOS. Everything else uses public wallpaper APIs.
 */
final class Platform {
    enum Kind {COLOROS,SAMSUNG,OTHER}
    private static volatile Kind current;

    static Kind current(){
        Kind known=current;
        if(known==null)current=known=classify(Build.MANUFACTURER,Build.BRAND,property("ro.build.version.oplusrom"));
        return known;
    }
    static boolean colorOs(){return current()==Kind.COLOROS;}
    static boolean samsung(){return current()==Kind.SAMSUNG;}

    /** A ColorOS version property wins, so ported ColorOS builds keep the original behaviour. */
    static Kind classify(String manufacturer,String brand,String oplusRom){
        if(oplusRom!=null&&!oplusRom.trim().isEmpty())return Kind.COLOROS;
        for(String name:new String[]{manufacturer,brand}){
            if(name==null)continue;
            switch(name.trim().toLowerCase(java.util.Locale.ROOT)){
                case "samsung":return Kind.SAMSUNG;
                case "oppo":case "oneplus":case "realme":case "oplus":return Kind.COLOROS;
                default:break;
            }
        }
        return Kind.OTHER;
    }

    /** What applying a wallpaper does on systems without the ColorOS AOD interface. */
    static String appliedMessage(){
        return samsung()?"Wallpaper applied. Samsung keeps its own always-on display; the AOD scene plays when the screen wakes"
                :"Wallpaper applied. The AOD scene plays when the screen wakes; the linked AOD needs ColorOS";
    }

    private static String property(String name){
        try{return (String)Class.forName("android.os.SystemProperties").getMethod("get",String.class).invoke(null,name);}
        catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return "";}
    }
    private Platform(){}
}
