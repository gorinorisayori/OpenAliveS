package org.aliveclean;

import android.content.*;
import android.os.*;

/**
 * Optional wake, sleep and unlock hints from {@link SamsungBridge}. They only add earlier timing
 * to {@link StandardScenes}; a missing or partial bridge leaves the public events in charge.
 */
final class SceneHints {
    static final String ACTION="org.aliveclean.SCENE_HINT";
    interface Listener {void hint(int mode,long time);}

    static BroadcastReceiver register(Context context,Listener listener){
        BroadcastReceiver receiver=new BroadcastReceiver(){
            @Override public void onReceive(Context c,Intent intent){
                int mode=intent.getIntExtra("mode",-1);long time=intent.getLongExtra("time",-1);
                if(mode<0||mode>2||time<0||time>SystemClock.uptimeMillis())return;
                listener.hint(mode,time);
            }
        };
        // Same signature-level sender rule as the ColorOS channel. If the vendor's SystemUI
        // does not hold it, hints are dropped and the public events still work.
        IntentFilter filter=new IntentFilter(ACTION);
        if(Build.VERSION.SDK_INT>=33)context.registerReceiver(receiver,filter,ColorOsBridge.SENDER_PERMISSION,null,Context.RECEIVER_EXPORTED);
        else context.registerReceiver(receiver,filter,ColorOsBridge.SENDER_PERMISSION,null);
        return receiver;
    }
    static void send(Context context,int mode,long time){
        context.sendBroadcast(new Intent(ACTION).setPackage("org.aliveclean")
                .addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY|Intent.FLAG_RECEIVER_FOREGROUND)
                .putExtra("mode",mode).putExtra("time",time));
    }
    private SceneHints(){}
}
