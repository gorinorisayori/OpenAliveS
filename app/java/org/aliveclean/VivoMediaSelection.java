package org.aliveclean;

import android.content.Context;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import java.io.*;
import java.util.*;

/** Imports a complete new snapshot; existing/applied media are never overwritten. */
final class VivoMediaSelection {
    static final int WALLPAPER=10,VIDEO=11,COVER=12,ALBUM=13,COVER_VIDEO=14,ALBUM_VIDEO=15;
    static final int SLOT_IMAGE=30,SLOT_VIDEO=33;
    static final int BATCH_IMAGES=36;
    static final int OWN=40; // AOD, then home screen.
    static boolean isOwn(int kind){return kind==OWN||kind==OWN+1;}
    static boolean isSlot(int kind){return kind>=SLOT_IMAGE&&kind<SLOT_VIDEO+3;}
    static int slotIndex(int kind){return (kind-SLOT_IMAGE)%3;}
    final VivoOptions result;
    private final Context context;
    private final ArrayList<String> created=new ArrayList<>();
    VivoMediaSelection(Context context,VivoOptions current){this.context=context;result=VivoOptions.parse(current.json());}
    static VivoOptions defaults(VivoOptions current){
        VivoOptions result=new VivoOptions(current.family);
        result.sensitivity=current.sensitivity;result.wallpaperZoom=current.wallpaperZoom;
        result.aodEffect=current.aodEffect;result.lockEffect=current.lockEffect;result.homeEffect=current.homeEffect;
        for(int i=0;i<2;i++){result.own[i]=current.own[i];result.ownSlots[i]=current.ownSlots[i].copy();}
        return result;
    }
    /** A photo for AOD (0) or the home screen (1) alone. */
    void importOwn(int index,ImageDecoder.Source source)throws IOException{
        Bitmap b=ImageDecoder.decodeBitmap(source,(decoder,info,s)->{
            float ratio=Math.min(1,2560f/Math.max(info.getSize().getWidth(),info.getSize().getHeight()));
            decoder.setTargetSize(Math.max(1,Math.round(info.getSize().getWidth()*ratio)),Math.max(1,Math.round(info.getSize().getHeight()*ratio)));
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
        });
        try{result.own[index]=write(b);}finally{b.recycle();}
        result.ownSlots[index]=new VivoOptions.Slot();
    }
    void importUris(VivoEngineRuntime runtime,int kind,List<Uri> uris)throws Exception{
        if(isOwn(kind)){importOwn(kind-OWN,ImageDecoder.createSource(context.getContentResolver(),uris.get(0)));return;}
        if(kind==BATCH_IMAGES){
            if(uris.isEmpty()||uris.size()>3)throw new IOException("Choose 1 to 3 images for cover, lenticular 1 and lenticular 2, in order");
            for(int i=0;i<uris.size();i++)importSlot(runtime,i,false,Collections.singletonList(uris.get(i)));
            clearLegacyVideo();return;
        }
        if(isSlot(kind)){importSlot(runtime,slotIndex(kind),kind>=SLOT_VIDEO,uris);return;}
        int maximum=kind==ALBUM||kind==ALBUM_VIDEO?2:1;
        if(uris.isEmpty()||uris.size()>maximum)throw new IOException(kind==ALBUM?"Choose 1 or 2 lenticular images (2 or 3 with the cover)":"Choose one item");
        if(kind==VIDEO){ensureRasterPhotos(runtime);video(uris.get(0));for(int i=1;i<result.rasterVideos.size();i++)result.rasterVideos.set(i,"");return;}
        if(kind==COVER_VIDEO||kind==ALBUM_VIDEO){
            ensureRasterPhotos(runtime);
            if(kind==COVER_VIDEO){
                VivoOptions previous=VivoOptions.parse(result.json());video(uris.get(0));
                String poster=result.videoFirstFrame,clip=result.video;
                result.video=previous.video;result.videoFirstFrame=previous.videoFirstFrame;result.videoDuration=previous.videoDuration;
                result.videoFrames=previous.videoFrames;result.videoRate=previous.videoRate;
                result.photos.set(0,poster);result.rasterVideos.set(0,clip);
                result.x=result.y=.5f;result.zoom=1;return;
            }
            ArrayList<String> posters=new ArrayList<>(),clips=new ArrayList<>();
            for(Uri uri:uris){video(uri);posters.add(result.videoFirstFrame);clips.add(result.video);}
            clearLegacyVideo();
            replaceAlbum(posters,clips);
            result.x=result.y=.5f;result.zoom=1;return;
        }
        ArrayList<String> selected=new ArrayList<>();
        for(Uri uri:uris){
            Bitmap bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.getContentResolver(),uri),(decoder,info,source)->{
                float ratio=Math.min(1,2560f/Math.max(info.getSize().getWidth(),info.getSize().getHeight()));
                decoder.setTargetSize(Math.max(1,Math.round(info.getSize().getWidth()*ratio)),Math.max(1,Math.round(info.getSize().getHeight()*ratio)));
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
            try{selected.add(write(bitmap));}finally{bitmap.recycle();}
        }
        if(kind==COVER){
            ensureRasterPhotos(runtime);
            result.photos.set(0,selected.get(0));
            result.rasterVideos.set(0,"");
        }else if(kind==ALBUM){
            ensureRasterPhotos(runtime);
            replaceAlbum(selected,Collections.nCopies(selected.size(),""));clearLegacyVideo();
        }else{
            result.photos.clear();result.photos.addAll(selected);result.video="";
            result.rasterVideos.clear();for(int i=0;i<selected.size();i++)result.rasterVideos.add("");
            result.subject="";result.paint="";result.area=4;
        }
        result.x=result.y=.5f;result.zoom=1;
    }
    private void importSlot(VivoEngineRuntime runtime,int index,boolean movie,List<Uri> uris)throws Exception{
        if(result.family!=VivoOptions.RASTER||uris.size()!=1)throw new IOException("Choose one image or video per position");
        ensureRasterPhotos(runtime);
        // Old two-image drafts gain a third default only when that position is edited.
        while(result.photos.size()<=index){
            Bitmap b=VivoImages.asset(runtime,"vivo/default/raster-"+result.photos.size()+".jpg");
            try{result.photos.add(write(b));result.rasterVideos.add("");}finally{b.recycle();}
        }
        VivoOptions previous=VivoOptions.parse(result.json());
        if(movie){
            video(uris.get(0));String poster=result.videoFirstFrame,clip=result.video;
            result.video=previous.video;result.videoFirstFrame=previous.videoFirstFrame;result.videoDuration=previous.videoDuration;
            result.videoFrames=previous.videoFrames;result.videoRate=previous.videoRate;
            result.photos.set(index,poster);result.rasterVideos.set(index,clip);
        }else{
            Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.getContentResolver(),uris.get(0)),(decoder,info,source)->{
                float ratio=Math.min(1,2560f/Math.max(info.getSize().getWidth(),info.getSize().getHeight()));
                decoder.setTargetSize(Math.max(1,Math.round(info.getSize().getWidth()*ratio)),Math.max(1,Math.round(info.getSize().getHeight()*ratio)));
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
            try{result.photos.set(index,write(b));result.rasterVideos.set(index,"");}finally{b.recycle();}
        }
        result.slots[index]=new VivoOptions.Slot();
        if(index>0)clearLegacyVideo(); // A content slot selects the ordered raster mode.
    }
    private void ensureRasterPhotos(VivoEngineRuntime runtime)throws IOException{
        if(!result.photos.isEmpty()){while(result.rasterVideos.size()<result.photos.size())result.rasterVideos.add("");return;}
        for(int i=0;i<3;i++){
            Bitmap bitmap=VivoImages.asset(runtime,"vivo/default/raster-"+i+".jpg");
            try{result.photos.add(write(bitmap));result.rasterVideos.add("");}finally{bitmap.recycle();}
        }
    }
    void swapSlots(VivoEngineRuntime runtime,int a,int b)throws IOException{
        if(a<0||a>2||b<0||b>2||!result.video.isEmpty())throw new IOException("Positions cannot be swapped in this mode");
        ensureRasterPhotos(runtime);
        if(a>=result.photos.size()||b>=result.photos.size())throw new IOException("Add media to this position first");
        Collections.swap(result.photos,a,b);Collections.swap(result.rasterVideos,a,b);
        VivoOptions.Slot slot=result.slots[a];result.slots[a]=result.slots[b];result.slots[b]=slot;
    }
    private void replaceAlbum(List<String> posters,List<String> clips){
        String cover=result.photos.get(0),coverVideo=result.rasterVideos.get(0);
        result.photos.clear();result.photos.add(cover);result.photos.addAll(posters);
        result.rasterVideos.clear();result.rasterVideos.add(coverVideo);result.rasterVideos.addAll(clips);
    }
    private void clearLegacyVideo(){result.video="";result.videoFirstFrame="";result.videoDuration=0;result.videoFrames=0;}
    private String write(Bitmap bitmap)throws IOException{
        String name="vivo-"+UUID.randomUUID()+".png";created.add(name);
        try(FileOutputStream out=context.openFileOutput(name,0)){
            if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("Could not encode the photo");
        }
        return name;
    }
    private void video(Uri uri)throws Exception{
        String name="vivo-"+UUID.randomUUID()+".mp4";created.add(name);
        try(InputStream in=context.getContentResolver().openInputStream(uri);OutputStream out=context.openFileOutput(name,0)){
            if(in==null)throw new IOException("Could not read the video");
            byte[] buffer=new byte[65536];long total=0;
            for(int n;(n=in.read(buffer))!=-1;){total+=n;if(total>512L*1024*1024)throw new IOException("Choose a video smaller than 512 MB");out.write(buffer,0,n);}
        }
        MediaMetadataRetriever media=new MediaMetadataRetriever();
        try{
            media.setDataSource(new File(context.getFilesDir(),name).getPath());
            long duration=Long.parseLong(media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            if(duration<=0)throw new IOException("Invalid video length");
            Bitmap first=media.getFrameAtTime(0,MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            if(first==null)throw new IOException("Could not decode the video cover");
            try{
                if(result.photos.isEmpty()){result.photos.add(write(first));}
                result.videoFirstFrame=write(first);
            }finally{first.recycle();}
            String count=media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT);
            String rate=media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE);
            result.videoRate=rate==null?30:Math.max(1,Math.round(Float.parseFloat(rate)));
            result.videoFrames=count==null?Math.max(1,(int)(duration*result.videoRate/1000)):Integer.parseInt(count);
            result.videoDuration=duration;result.video=name;
        }finally{media.release();}
    }
    void discard(){for(String file:created)context.deleteFile(file);created.clear();}
}
