package org.aliveclean;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;

/** Three distinct user-selected image providers; returned URIs are copied privately. OPPO is the phone vendor's own gallery. */
final class PhotoSources {
    static final int OPPO=0,GALLERY=1,FILES=2;
    private static final String[] VENDOR=Platform.samsung()?new String[]{"com.sec.android.gallery3d"}
            :new String[]{"com.coloros.gallery3d","com.oplus.gallery3d"};
    static final String[] LABELS={Platform.samsung()?"Samsung Gallery":"OPPO Gallery","Gallery","Android Files"};

    static Intent intent(Context context,int source){
        if(source==OPPO){
            Intent pick=new Intent(Intent.ACTION_PICK).setType("image/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,false);
            return installed(context,pick,VENDOR);
        }
        if(source==GALLERY){
            Intent pick=new Intent(Intent.ACTION_PICK).setType("image/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,false);
            // GET_CONTENT can be intercepted by the platform Photo Picker. PICK
            // exposes the installed gallery providers as an explicit chooser.
            if(context.getPackageManager().queryIntentActivities(pick,PackageManager.MATCH_DEFAULT_ONLY).isEmpty())return null;
            return Intent.createChooser(pick,"Choose a gallery");
        }
        if(source==FILES){
            Intent files=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*")
                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,false);
            Intent nativeFiles=installed(context,files,new String[]{"com.android.documentsui","com.google.android.documentsui"});
            if(nativeFiles!=null)return nativeFiles;
            return files.resolveActivity(context.getPackageManager())!=null?files:null;
        }
        throw new IllegalArgumentException("Photo source: "+source);
    }
    static Intent vivoMedia(Context context,String mime,boolean multiple){
        Intent pick=new Intent(Intent.ACTION_PICK).setType(mime)
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE,multiple)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        Intent gallery=installed(context,pick,VENDOR);
        if(gallery!=null)return gallery;
        return new Intent(Intent.ACTION_OPEN_DOCUMENT).setType(mime)
            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,multiple)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    }
    private static Intent installed(Context context,Intent base,String[] packages){
        for(String name:packages){
            Intent intent=new Intent(base).setPackage(name);
            if(intent.resolveActivity(context.getPackageManager())!=null)return intent;
        }
        return null;
    }
}
