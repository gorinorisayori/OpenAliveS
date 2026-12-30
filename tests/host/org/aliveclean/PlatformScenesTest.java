package org.aliveclean;

/** Platform choice and the scene order used without the ColorOS bridge. */
public final class PlatformScenesTest {
    private static int checks;
    private static void check(boolean value){checks++;if(!value)throw new AssertionError("platform check "+checks);}
    private static int mode(SceneState state,StandardScenes events,boolean keyguard,long now){
        return state.fallback(events.asleep(),events.locked(keyguard,now));
    }
    public static void main(String[] args){
        check(Platform.classify("samsung","samsung","")==Platform.Kind.SAMSUNG);
        check(Platform.classify("Samsung",null,null)==Platform.Kind.SAMSUNG);
        check(Platform.classify("OnePlus","OnePlus","")==Platform.Kind.COLOROS);
        check(Platform.classify("OPPO","OPPO","V17.0.0")==Platform.Kind.COLOROS);
        check(Platform.classify("realme","realme",null)==Platform.Kind.COLOROS);
        // A ColorOS port on other hardware must keep the ColorOS adapters.
        check(Platform.classify("Xiaomi","Redmi","V16.0.0")==Platform.Kind.COLOROS);
        check(Platform.classify("Google","google","")==Platform.Kind.OTHER);
        check(Platform.classify(null,null,null)==Platform.Kind.OTHER);

        SceneState state=new SceneState();StandardScenes events=new StandardScenes();
        check(mode(state,events,false,0)==2);
        // Screen off, wake to the lock screen, then unlock.
        check(events.sleep(100));check(mode(state,events,true,100)==0);
        check(events.wake(200));check(mode(state,events,true,200)==1);
        check(events.unlock(300));
        // KeyguardManager still says locked during the animation: never bounce to lock.
        check(mode(state,events,true,310)==2);
        check(mode(state,events,false,900)==2);
        // The late unlock broadcast after the wallpaper command changes nothing.
        check(events.unlock(900));check(mode(state,events,false,900)==2);
        // A cancelled unlock settles on the lock scene after the grace time.
        check(events.unlock(5000));check(mode(state,events,true,5000+StandardScenes.UNLOCK_GRACE_MS)==1);
        // Sleep right after unlocking wins over the unlock grace time.
        check(events.unlock(9000));check(events.sleep(9100));check(mode(state,events,true,9100)==0);
        // Wake straight after that sleep shows the lock scene, not the old unlock.
        check(events.wake(9200));check(mode(state,events,true,9200)==1);
        // A delayed hint must not rewind a newer event.
        check(!events.sleep(9150));check(mode(state,events,true,9210)==1);
        // No secure lock: wake goes straight home.
        check(events.sleep(9300));check(events.wake(9400));check(mode(state,events,false,9400)==2);
        // Fingerprint: the wake arrives after the unlock and must not bring the lock scene back.
        check(events.sleep(10000));check(events.unlock(10100));check(events.wake(10150));check(mode(state,events,true,10200)==2);
        // A lost wake is noticed once the screen has been on for a while, and never while it is off.
        check(events.sleep(20000));check(!events.missedWake(true,20500));check(!events.missedWake(false,25000));
        check(events.missedWake(true,25000));check(mode(state,events,true,25000)==1);check(!events.missedWake(true,27000));
        System.out.println("PLATFORM_SCENES_OK "+checks);
    }
}
