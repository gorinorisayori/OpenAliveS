package org.aliveclean;

/**
 * Scene decisions from public events on systems without the ColorOS bridge.
 * Wallpaper commands can arrive before KeyguardManager reports the new state, and
 * broadcasts can arrive after it, so every event carries its own time.
 */
final class StandardScenes {
    /** KeyguardManager may still report "locked" while the unlock animation is running. */
    static final long UNLOCK_GRACE_MS=1500;
    /** Events can be late, reordered or missing, above all with a fingerprint. While not on the home scene and the screen is on, the real state is read this often. */
    static final long WATCH_MS=250;
    private static final long WAKE_LIMIT_MS=1000;
    private long last=-1,unlockUntil=-1;
    private boolean asleep;

    boolean sleep(long time){if(!accept(time))return false;asleep=true;unlockUntil=-1;return true;}
    boolean wake(long time){if(!accept(time))return false;asleep=false;return true;}
    boolean unlock(long time){if(!accept(time))return false;asleep=false;unlockUntil=time+UNLOCK_GRACE_MS;return true;}

    /** A screen that has been on for a while without a wake event is awake all the same. */
    boolean missedWake(boolean interactive,long now){if(!asleep||!interactive||now-last<WAKE_LIMIT_MS)return false;return wake(now);}

    boolean asleep(){return asleep;}
    boolean locked(boolean keyguard,long now){return keyguard&&now>=unlockUntil;}

    private boolean accept(long time){if(time<last)return false;last=time;return true;}
}
