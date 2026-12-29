package org.aliveclean;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.widget.Toast;

/** What the editors say when the system does not confirm that the wallpaper was set. */
final class ApplyDialog {
    static void show(Activity activity,boolean active,String details,Runnable use,Runnable keep){
        if(activity.isFinishing()||activity.isDestroyed()){keep.run();return;}
        if(active){
            new AlertDialog.Builder(activity,R.style.Theme_Clean_Dialog).setTitle("Use these edits?")
                .setMessage("This is already your wallpaper, but the system did not report that it was set again. Update it with your edits?")
                .setPositiveButton("Update wallpaper",(dialog,which)->use.run())
                .setNegativeButton("Keep as draft",(dialog,which)->keep.run()).setOnCancelListener(dialog->keep.run()).show();
            return;
        }
        keep.run();
        if(Platform.colorOs()){Toast.makeText(activity,"Not applied; your edits were kept",Toast.LENGTH_LONG).show();return;}
        new AlertDialog.Builder(activity,R.style.Theme_Clean_Dialog).setTitle("Not applied; your edits were kept")
            .setMessage("The system did not set this wallpaper. If you did choose a screen in the preview, copy the details below and include them in a report.\n\n"+details)
            .setPositiveButton("Close",null)
            .setNeutralButton("Copy details",(dialog,which)->{
                activity.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("OpenAlive",details));
                Toast.makeText(activity,"Details copied",Toast.LENGTH_SHORT).show();
            }).show();
    }
    private ApplyDialog(){}
}
