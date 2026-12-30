package org.aliveclean;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

/** Status of an update that {@link Updates} handed to the system installer. */
public final class UpdateReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){
        if(!Updates.ACTION_INSTALL.equals(intent.getAction()))return;
        int status=intent.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
        if(status==PackageInstaller.STATUS_PENDING_USER_ACTION){
            Intent confirm=intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if(confirm!=null)context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }else if(status!=PackageInstaller.STATUS_SUCCESS&&status!=PackageInstaller.STATUS_FAILURE_ABORTED){
            String detail=intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            android.util.Log.w("AliveClean","Update not installed: "+status+" "+detail);
            Toast.makeText(context,status==PackageInstaller.STATUS_FAILURE_STORAGE?"Not enough free storage for the update"
                    :"The update was not installed"+(detail==null?"":": "+detail),Toast.LENGTH_LONG).show();
        }
    }
}
