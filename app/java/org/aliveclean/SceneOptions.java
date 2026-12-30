package org.aliveclean;

import android.content.SharedPreferences;

/** A complete snapshot; preview edits never change the applied snapshot. */
final class SceneOptions {
    static final String APPLIED="scene", DRAFT="scene.preview";
    final int aod,lock,home,color,cosmic;
    final VivoOptions vivo;
    final String photo,homePhoto,framePhoto,aodPhoto;
    final boolean followLock,aodFollowLock,framePair,cosmicKeepLock;
    final boolean cosmicContinuousAod,cosmicContinuousHome,sailContinuousAod;
    /** Chosen colors, kept separately for orbs and bubbles. */
    final int bubbleColor,bubbleBackground,orbColor,orbBackground;
    /** The original orb and bubble wallpaper that uses the chosen colors, or 0. */
    final int orbTint,bubbleTint;
    /** Effects over a live wallpaper: AOD (-1 is the wallpaper's own), lock screen and home screen. */
    final int liveAod,liveLock,liveHome;
    /** Photos that replace the live wallpaper on AOD, lock screen and home screen; empty where it stays. */
    final String[] livePhotos=new String[3];
    static final String[] LIVE_PHOTOS={"live_photo_aod","live_photo_lock","live_photo_home"};
    final HomePose.Settings homePose;
    final int stereoSensitivity;
    final boolean stereoAodAnimation;
    final float frameX,frameY,frameSize,frameAngle;

    SceneOptions(SharedPreferences prefs) {
        int a=prefs.getInt("aod",0),l=prefs.getInt("lock",2),h=prefs.getInt("home",6);
        vivo=VivoOptions.parse(prefs.getString("vivo",""));
        int c=prefs.getInt("cosmic",0);cosmic=supportedCosmic(c)?c:0;
        cosmicKeepLock=prefs.getBoolean("cosmic_keep_lock",false);
        bubbleColor=0xff000000|prefs.getInt("bubble_color",0xffff6fae);
        bubbleBackground=0xff000000|prefs.getInt("bubble_background",0xff7b4dff);
        orbColor=0xff000000|prefs.getInt("orb_color",0xffff6fae);
        orbBackground=0xff000000|prefs.getInt("orb_background",0xff7b4dff);
        orbTint=prefs.getInt("orb_tint",0);bubbleTint=prefs.getInt("bubble_tint",0);
        int effect=prefs.getInt("live_aod",-1);liveAod=effect==0||PhotoStyle.supported(effect)?effect:-1;
        effect=prefs.getInt("live_lock",0);liveLock=effect>=0&&effect<=3?effect:0;
        effect=prefs.getInt("live_home",6);liveHome=effect>=6&&effect<=9?effect:6;
        for(int i=0;i<3;i++){String n=prefs.getString(LIVE_PHOTOS[i],"");livePhotos[i]=n!=null&&n.matches("photo-[A-Za-z0-9._-]+")?n:"";}
        homePose=readPose(prefs);
        stereoSensitivity=Math.max(-50,Math.min(50,prefs.getInt("stereo_sensitivity",0)));
        stereoAodAnimation=prefs.getBoolean("stereo_aod_animation",true);
        cosmicContinuousAod=prefs.getBoolean("cosmic_continuous_aod",true);
        cosmicContinuousHome=prefs.getBoolean("cosmic_continuous_home",true);
        sailContinuousAod=prefs.getBoolean("sail_continuous_aod",true);
        aod=cosmic!=0?0:a==-1||a==0||PhotoStyle.supported(a)||a==101?a:0;
        lock=l>=0&&l<=5?l:2;
        home=h>=6&&h<=9?h:6;
        color=prefs.getInt("color",0xff264552);
        String name=prefs.getString("photo","photo");
        photo=name!=null&&name.matches("[A-Za-z0-9._-]+")&&!name.equals(".")&&!name.equals("..")?name:"photo";
        name=prefs.getString("home_photo",photo);
        homePhoto=name!=null&&name.matches("[A-Za-z0-9._-]+")&&!name.equals(".")&&!name.equals("..")?name:photo;
        followLock=prefs.getBoolean("home_follow_lock",true);
        name=prefs.getString("aod_photo",photo);
        aodPhoto=name!=null&&name.matches("[A-Za-z0-9._-]+")&&!name.equals(".")&&!name.equals("..")?name:photo;
        aodFollowLock=prefs.getBoolean("aod_follow_lock",true);
        framePair=prefs.getBoolean("frame_pair",true);
        name=prefs.getString("frame_photo",photo);
        framePhoto=name!=null&&name.matches("[A-Za-z0-9._-]+")&&!name.equals(".")&&!name.equals("..")?name:photo;
        frameX=finite(prefs.getFloat("frame_x",.5f),0,1,.5f);
        frameY=finite(prefs.getFloat("frame_y",.5f),0,1,.5f);
        frameSize=finite(prefs.getFloat("frame_size",1),.05f,1,1);
        frameAngle=finite(prefs.getFloat("frame_angle",0),-45,45,0);
    }

    private static float finite(float v,float min,float max,float fallback){return Float.isNaN(v)||Float.isInfinite(v)?fallback:Math.max(min,Math.min(max,v));}
    /** Keys of the home screen position; a change of these alone never rebuilds the scene. */
    static final String POSE="home_pose_";
    private static HomePose.Settings readPose(SharedPreferences p){
        HomePose.Settings d=HomePose.DEFAULT;
        return new HomePose.Settings(p.getFloat(POSE+"x",d.x),p.getFloat(POSE+"y",d.y),p.getFloat(POSE+"zoom",d.zoom),
            p.getInt(POSE+"ms",d.ms),p.getInt(POSE+"smooth",d.smooth),p.getInt(POSE+"bounce",d.bounce));
    }
    static SharedPreferences.Editor writePose(SharedPreferences.Editor edit,HomePose.Settings s){
        return edit.putFloat(POSE+"x",s.x).putFloat(POSE+"y",s.y).putFloat(POSE+"zoom",s.zoom)
            .putInt(POSE+"ms",s.ms).putInt(POSE+"smooth",s.smooth).putInt(POSE+"bounce",s.bounce);
    }
    /** Another wallpaper starts centred; speed and curve stay as chosen. */
    static SharedPreferences.Editor resetPosition(SharedPreferences.Editor edit){return edit.remove(POSE+"x").remove(POSE+"y").remove(POSE+"zoom");}
    int customColor(){return CustomColors.bubbles(cosmic)?bubbleColor:orbColor;}
    int customBackground(){return CustomColors.bubbles(cosmic)?bubbleBackground:orbBackground;}
    /** Whether the live wallpaper uses the chosen colors. */
    boolean colored(){return CustomColors.custom(cosmic)||CustomColors.colorable(cosmic)&&cosmic==(CustomColors.bubbles(cosmic)?bubbleTint:orbTint);}
    /** Whether a live wallpaper has effects of the photo editor on top. */
    boolean liveMixed(){return cosmic!=0&&(liveAod>=0||liveLock!=0||liveHome!=6||livePhoto(0)||livePhoto(1)||livePhoto(2));}
    boolean livePhoto(int scene){return cosmic!=0&&!livePhotos[scene].isEmpty();}
    boolean sameLiveEffects(SceneOptions o){return liveAod==o.liveAod&&liveLock==o.liveLock&&liveHome==o.liveHome&&java.util.Arrays.equals(livePhotos,o.livePhotos);}
    static boolean supportedCosmic(int c){return c==1||c==3||c==4||(c>=6&&c<=CustomColors.ORB)||(c>=101&&c<=105)||(c>=201&&c<=CustomColors.BUBBLES)||(c>=301&&c<=303)||(c>=401&&c<=403)||(c>=501&&c<=503);}
    boolean pairedFrame(){return aod==1&&framePair;}
    /** Whether the home screen shows a photo of its own. */
    boolean ownHomePhoto(){return !followLock&&!homePhoto.equals(photo);}
    /** Names the screens that show the photo chosen for the lock screen. */
    String lockPhotoLabel(){
        boolean home=!ownHomePhoto(),aod=!pairedFrame()&&!ownAodPhoto();
        return aod?home?"Wallpaper":"AOD & lock photo":home?"Lock & home photo":"Lock photo";
    }
    /** Whether AOD shows a photo of its own. A framed photo is one already and is chosen separately. */
    boolean ownAodPhoto(){return !pairedFrame()&&!aodFollowLock&&!aodPhoto.equals(photo);}

    boolean save(SharedPreferences target) {
        return writePose(target.edit(),homePose).putString("vivo",vivo==null?"":vivo.json()).putInt("aod",aod).putInt("cosmic",cosmic).putInt("lock",lock)
            .putBoolean("cosmic_keep_lock",cosmicKeepLock)
            .putInt("bubble_color",bubbleColor).putInt("bubble_background",bubbleBackground)
            .putInt("orb_color",orbColor).putInt("orb_background",orbBackground)
            .putInt("orb_tint",orbTint).putInt("bubble_tint",bubbleTint)
            .putInt("live_aod",liveAod).putInt("live_lock",liveLock).putInt("live_home",liveHome)
            .putString(LIVE_PHOTOS[0],livePhotos[0]).putString(LIVE_PHOTOS[1],livePhotos[1]).putString(LIVE_PHOTOS[2],livePhotos[2])
            .putInt("stereo_sensitivity",stereoSensitivity).putBoolean("stereo_aod_animation",stereoAodAnimation)
            .putBoolean("cosmic_continuous_aod",cosmicContinuousAod)
            .putBoolean("cosmic_continuous_home",cosmicContinuousHome)
            .putBoolean("sail_continuous_aod",sailContinuousAod)
            .putInt("home",home).putInt("color",color).putString("photo",photo)
            .putString("home_photo",homePhoto).putBoolean("home_follow_lock",followLock)
            .putString("aod_photo",aodPhoto).putBoolean("aod_follow_lock",aodFollowLock)
            .putBoolean("frame_pair",framePair).putString("frame_photo",framePhoto)
            .putFloat("frame_x",frameX).putFloat("frame_y",frameY).putFloat("frame_size",frameSize).putFloat("frame_angle",frameAngle).commit();
    }
}
