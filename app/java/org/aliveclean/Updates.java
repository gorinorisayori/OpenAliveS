package org.aliveclean;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.widget.Toast;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * Looks for a newer build of this fork, downloads it with the system download service and hands it
 * to the system installer. Nothing is downloaded or installed without a tap.
 */
final class Updates {
    static final String ACTION_INSTALL="org.aliveclean.UPDATE_STATUS";
    private static final String RELEASES="https://api.github.com/repos/gorinorisayori/OpenAliveS/releases?per_page=10";
    private static final long INTERVAL=12*60*60*1000L;
    private static boolean installing;
    private final Activity activity;
    private final SharedPreferences saved;
    private final DownloadManager downloads;
    private final BroadcastReceiver finished=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){if(intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID,-1)==saved.getLong("download",-2))resumeDownload(false);}
    };
    private AlertDialog dialog;
    private boolean checking,started,reminded;

    Updates(Activity activity){this.activity=activity;saved=activity.getSharedPreferences("updates",0);downloads=activity.getSystemService(DownloadManager.class);}

    void start(){
        started=true;
        IntentFilter filter=new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        // The system download service sends this from another app.
        if(Build.VERSION.SDK_INT>=33)activity.registerReceiver(finished,filter,Context.RECEIVER_EXPORTED);else activity.registerReceiver(finished,filter);
        if(resumeDownload(false))return;
        long age=System.currentTimeMillis()-saved.getLong("checked",0);
        if(age<0||age>INTERVAL)check(false);
    }
    void stop(){if(started){started=false;activity.unregisterReceiver(finished);}}
    void close(){if(dialog!=null)dialog.dismiss();}

    /** @param asked true after a tap: also reports errors, a skipped version and "up to date". */
    void check(boolean asked){
        if(checking||asked&&resumeDownload(true))return;
        checking=true;if(asked)toast("Checking for updates…");
        new Thread(()->{
            UpdateRelease found=null;String signer="";Exception failure=null;
            try{found=UpdateRelease.newest(read(),installed(activity));signer=signer(activity);}
            catch(Exception e){failure=e;android.util.Log.w("AliveClean","Update check failed",e);}
            final UpdateRelease release=found;final String own=signer;final boolean failed=failure!=null;
            activity.runOnUiThread(()->{
                checking=false;if(!failed)saved.edit().putLong("checked",System.currentTimeMillis()).apply();
                if(activity.isDestroyed()||!asked&&!started)return;
                if(failed){if(asked)toast("Could not check for updates");}
                else if(release==null){if(asked)toast("You have the newest version");}
                else if(asked||!release.version.equals(saved.getString("skipped","")))offer(release,own);
            });
        },"UpdateCheck").start();
    }
    private void offer(UpdateRelease release,String own){
        String size=release.size/1_000_000+" MB";boolean fits=release.signer.equals(own)&&!own.isEmpty();
        AlertDialog.Builder message=new AlertDialog.Builder(activity,R.style.Theme_Clean_Dialog).setTitle("OpenAlive "+release.version+" is available")
            .setNegativeButton("Later",null).setNeutralButton("Skip this version",(d,w)->saved.edit().putString("skipped",release.version).apply());
        if(fits)message.setMessage("The download is "+size+". Your settings and photos are kept.").setPositiveButton("Download",(d,w)->download(release));
        else message.setMessage("This build is signed with another key, so Android cannot install it over this one. Download it from the release page ("+size
                +"), uninstall OpenAlive, then install the new file. Uninstalling deletes your settings and imported photos.")
            .setPositiveButton("Open release page",(d,w)->{
                try{activity.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(release.page)));}
                catch(ActivityNotFoundException e){toast("No browser found");}
            });
        show(message);
    }
    private void download(UpdateRelease release){
        try{
            File folder=activity.getExternalFilesDir(null);if(folder==null)throw new IOException("No shared storage");
            // The file, the installer's copy of it, and some room for the installation itself.
            long needed=release.size*2+300_000_000;
            if(folder.getUsableSpace()<needed){toast("Not enough free storage; about "+needed/1_000_000+" MB are needed");return;}
            long id=downloads.enqueue(new DownloadManager.Request(Uri.parse(release.url)).setTitle("OpenAlive "+release.version)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(activity,null,release.file));
            saved.edit().putLong("download",id).putString("version",release.version).putString("sha256",release.sha256).putLong("size",release.size).apply();
            toast("Downloading in the background; open OpenAlive again when it is done");
        }catch(IOException|RuntimeException e){android.util.Log.w("AliveClean","Update download",e);toast("Could not start the download");}
    }
    /** @return true while a download is running or waits to be installed. */
    private boolean resumeDownload(boolean asked){
        long id=saved.getLong("download",-1);if(id<0||installing)return installing;
        String version=saved.getString("version","");int status=0;
        if(UpdateRelease.compare(version,installed(activity))>0){
            try(Cursor row=downloads.query(new DownloadManager.Query().setFilterById(id))){
                if(row!=null&&row.moveToFirst())status=row.getInt(row.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
            }
        }
        if(status==DownloadManager.STATUS_SUCCESSFUL){
            // Once per visit is enough after "Later".
            if(reminded&&!asked)return true;
            reminded=true;show(new AlertDialog.Builder(activity,R.style.Theme_Clean_Dialog).setTitle("OpenAlive "+version+" is ready")
                .setMessage("Install it now? Android asks you to confirm. The app closes during the update.")
                .setPositiveButton("Install",(d,w)->install(id)).setNegativeButton("Later",null)
                .setNeutralButton("Delete download",(d,w)->forget(id)));
            return true;
        }
        // Already installed, removed by the user, or failed.
        if(status==0||status==DownloadManager.STATUS_FAILED){forget(id);if(status!=0)toast("The update download failed");return false;}
        if(asked)toast("OpenAlive "+version+" is still downloading");
        return true;
    }
    private void forget(long id){downloads.remove(id);saved.edit().remove("download").remove("version").remove("sha256").remove("size").apply();}

    private void install(long id){
        if(installing)return;
        if(!activity.getPackageManager().canRequestPackageInstalls()){
            toast("Allow OpenAlive to install apps, then come back");
            try{activity.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.getPackageName())));}
            catch(ActivityNotFoundException e){toast("Allow installing unknown apps for OpenAlive in the system settings");}
            return;
        }
        installing=true;toast("Checking the download…");
        Context context=activity.getApplicationContext();String expected=saved.getString("sha256","");long size=saved.getLong("size",-1);
        new Thread(()->{
            String problem=null;boolean damaged=false;
            try{stage(context,id,expected,size);}
            catch(BadDownload e){damaged=true;problem="The download is damaged and was deleted. Try again";}
            catch(Exception e){android.util.Log.e("AliveClean","Update install",e);problem="Could not start the installation: "+e.getMessage();}
            final String message=problem;final boolean delete=damaged;
            new Handler(Looper.getMainLooper()).post(()->{
                installing=false;if(message==null)return;
                if(delete)forget(id);
                Toast.makeText(context,message,Toast.LENGTH_LONG).show();
            });
        },"UpdateInstall").start();
    }
    private static final class BadDownload extends IOException {}
    /** Copies the file into an install session and compares its digest before the installer sees it. */
    private static void stage(Context context,long id,String expected,long size)throws Exception{
        PackageInstaller installer=context.getPackageManager().getPackageInstaller();
        for(PackageInstaller.SessionInfo old:installer.getMySessions())try{installer.abandonSession(old.getSessionId());}catch(RuntimeException ignored){}
        PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(context.getPackageName());if(size>0)params.setSize(size);
        int session=installer.createSession(params);boolean committed=false;
        try(PackageInstaller.Session target=installer.openSession(session)){
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            try(InputStream in=new ParcelFileDescriptor.AutoCloseInputStream(context.getSystemService(DownloadManager.class).openDownloadedFile(id));
                    OutputStream out=target.openWrite("base.apk",0,size)){
                byte[] buffer=new byte[1<<20];for(int n;(n=in.read(buffer))!=-1;){digest.update(buffer,0,n);out.write(buffer,0,n);}
                target.fsync(out);
            }
            if(!hex(digest.digest()).equals(expected))throw new BadDownload();
            // The system adds the status to this intent, so it has to be mutable.
            int flags=PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0);
            target.commit(PendingIntent.getBroadcast(context,session,new Intent(ACTION_INSTALL).setClass(context,UpdateReceiver.class),flags).getIntentSender());
            committed=true;
        }finally{if(!committed)installer.abandonSession(session);}
    }

    private static String read()throws IOException{
        HttpURLConnection connection=(HttpURLConnection)new URL(RELEASES).openConnection();
        try{
            connection.setConnectTimeout(15000);connection.setReadTimeout(20000);connection.setInstanceFollowRedirects(false);
            // The default agent would name the phone model.
            connection.setRequestProperty("User-Agent","OpenAlive");connection.setRequestProperty("Accept","application/vnd.github+json");
            if(connection.getResponseCode()!=200)throw new IOException("HTTP "+connection.getResponseCode());
            try(InputStream in=connection.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[16384];for(int n;(n=in.read(buffer))!=-1;){out.write(buffer,0,n);if(out.size()>4<<20)throw new IOException("Release list is too large");}
                return new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);
            }
        }finally{connection.disconnect();}
    }
    static String installed(Context context){
        try{return context.getPackageManager().getPackageInfo(context.getPackageName(),0).versionName;}
        catch(PackageManager.NameNotFoundException impossible){throw new IllegalStateException(impossible);}
    }
    private static String signer(Context context)throws Exception{
        SigningInfo info=context.getPackageManager().getPackageInfo(context.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES).signingInfo;
        Signature[] current=info==null?null:info.getApkContentsSigners();
        return current==null||current.length!=1?"":hex(MessageDigest.getInstance("SHA-256").digest(current[0].toByteArray()));
    }
    private static String hex(byte[] bytes){StringBuilder out=new StringBuilder();for(byte b:bytes)out.append(Character.forDigit(b>>4&15,16)).append(Character.forDigit(b&15,16));return out.toString();}
    private void show(AlertDialog.Builder message){if(activity.isFinishing()||activity.isDestroyed()||dialog!=null&&dialog.isShowing())return;dialog=message.show();}
    private void toast(String text){Toast.makeText(activity,text,Toast.LENGTH_LONG).show();}
}
