package org.aliveclean;

import android.content.Context;
import java.io.*;
import java.util.concurrent.TimeUnit;
import org.json.JSONObject;

/** Invoke only after a user applies this wallpaper. Never execute shell text from a preference. */
final class RootBridge {
    static void allowClockStartup(Context context)throws Exception {
        if(!Platform.colorOs())throw new IOException("Clock startup setup is only for ColorOS");
        if(android.os.Process.myUid()/100000!=0)throw new IOException("Clock startup setup supports only the primary user");
        String command="CLASSPATH="+quote(context.getApplicationInfo().sourceDir)
                +" /system/bin/app_process /system/bin org.aliveclean.PlatformApply clock-startup";
        Process process=new ProcessBuilder("su","1000","-c",command).redirectErrorStream(true).start();
        StringBuilder output=new StringBuilder();
        Thread reader=new Thread(()->{
            try(BufferedReader in=new BufferedReader(new InputStreamReader(process.getInputStream(),"UTF-8"))){
                for(String line;(line=in.readLine())!=null;){
                    synchronized(output){if(output.length()<4096)output.append(line).append('\n');}
                }
            }catch(IOException ignored){}
        },"OpenAliveClockStartupOutput");
        reader.start();
        if(!process.waitFor(20,TimeUnit.SECONDS)){
            process.destroyForcibly();throw new IOException("ColorOS clock startup setup timed out");
        }
        reader.join(1000);
        String result; synchronized(output){result=output.toString();}
        if(process.exitValue()!=0||!result.contains("\"clockStartupAllowed\":true"))
            throw new IOException("ColorOS clock startup setup failed: "+result.trim());
    }

    static String prepareAod(Context context)throws Exception {
        // Never start su or a vendor helper on a system that has no ColorOS AOD.
        if(!Platform.colorOs())return Platform.appliedMessage();
        if(android.os.Process.myUid()/100000!=0)throw new IOException("ColorOS AOD setup supports only the primary user");
        if(context.getPackageManager().resolveContentProvider("com.oplus.aod.AodMachineHelperProvider",0)==null)throw new IOException("This system has no supported ColorOS AOD interface; set up AOD in the system settings");
        String apk=context.getApplicationInfo().sourceDir;
        String command="CLASSPATH="+quote(apk)+" /system/bin/app_process /system/bin org.aliveclean.PlatformApply panoramic-aod";
        Process process;
        try{process=new ProcessBuilder("su","1000","-c",command).redirectErrorStream(true).start();}
        catch(IOException error){throw new IOException("Could not start su; check that root is available",error);}
        StringBuilder output=new StringBuilder();
        Thread reader=new Thread(()->{
            try(BufferedReader in=new BufferedReader(new InputStreamReader(process.getInputStream(),"UTF-8"))){for(String line;(line=in.readLine())!=null;){synchronized(output){if(output.length()<65536)output.append(line).append('\n');}}}catch(IOException ignored){}
        },"AliveApplyOutput");reader.start();
        if(!process.waitFor(30,TimeUnit.SECONDS)){
            process.destroyForcibly();
            boolean started;synchronized(output){started=output.indexOf("ALIVE_ADAPTER_STARTED")>=0;}
            throw new IOException(started?"Root was granted, but the system AOD interface timed out":"Timed out waiting for su; check for a superuser prompt");
        }
        reader.join(1000);String result; synchronized(output){result=output.toString();}
        for(String line:result.split("\n"))if(line.startsWith("ALIVE_RESULT ")){
            JSONObject json=new JSONObject(line.substring(13));
            if(process.exitValue()==0&&json.optBoolean("ok")){
                return json.optBoolean("backgroundAllowed")
                    ?"Wallpaper applied; panoramic AOD is on and background running is allowed"
                    :"Wallpaper applied; background running is not confirmed. Choose full background access in the system battery settings";
            }
            String stage=json.optString("stage","unknown");
            String detail=json.optString("error","The system refused to switch the AOD mode");
            throw new IOException("System AOD interface failed ("+stage+"): "+detail);
        }
        android.util.Log.e("AliveClean","Adapter exit="+process.exitValue()+" output="+result);
        String detail=result.trim();if(detail.length()>600)detail=detail.substring(detail.length()-600);
        throw new IOException("The AOD helper returned no result (exit code "+process.exitValue()+")"+(detail.isEmpty()?"; check the superuser permission":": "+detail));
    }
    private static String quote(String value){return "'"+value.replace("'","'\"'\"'")+"'";}
}
