package org.aliveclean;

public final class HomePoseTest {
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    private static boolean near(float a,float b){return Math.abs(a-b)<.002f;}
    public static void main(String[] args){
        check(!HomePose.DEFAULT.moved(),"default position");
        HomePose.Settings bad=new HomePose.Settings(Float.NaN,9,99,1,-5,500);
        check(bad.x==.5f&&bad.y==1&&bad.zoom==8&&bad.ms==HomePose.MIN_MS&&bad.smooth==0&&bad.bounce==100,"limits");
        for(int s=0;s<=100;s+=10)for(int b=0;b<=100;b+=10){
            check(near(HomePose.ease(0,s/100f,b/100f),0)&&near(HomePose.ease(1,s/100f,b/100f),1),"ends "+s+" "+b);
            float top=0;for(int i=0;i<=100;i++)top=Math.max(top,HomePose.ease(i/100f,s/100f,b/100f));
            check(b>0||top<=1.0001f,"no overshoot without bounce");check(top<1.3f,"overshoot "+top);
        }
        float peak=0;for(int i=0;i<=100;i++)peak=Math.max(peak,HomePose.ease(i/100f,.7f,1));
        check(peak>1.1f,"bounce is visible");
        // Every crop stays inside the photo and keeps the screen's proportions, also while bouncing past the end.
        int w=1080,h=2340;
        for(float aspect:new float[]{.3f,(float)w/h,.75f,1.8f})for(float zoom:new float[]{1,1.4f,8})for(float x:new float[]{0,.5f,1})for(float y:new float[]{0,.6f,1})
            for(int i=0;i<=26;i++){
                float[] r=HomePose.rect(new HomePose.Settings(x,y,zoom,700,70,100),i/20f,aspect,w,h);
                check(r[2]>0&&r[3]>0&&r[0]>=-1e-5f&&r[1]>=-1e-5f&&r[0]+r[2]<=1.0001f&&r[1]+r[3]<=1.0001f,"inside photo");
                check(Math.abs(r[2]*aspect/r[3]*h/w-1)<.002f,"proportions "+aspect+" "+zoom+" "+i);
            }
        float[] start=HomePose.rect(new HomePose.Settings(1,1,2,700,70,0),0,(float)w/h,w,h),end=HomePose.rect(new HomePose.Settings(1,1,2,700,70,0),1,(float)w/h,w,h);
        check(near(start[0],0)&&near(start[2],1),"other screens show everything");
        check(near(end[0],.5f)&&near(end[1],.5f)&&near(end[2],.5f),"bottom right quarter");
        float[] wide=HomePose.rect(new HomePose.Settings(0,.5f,1,700,70,0),1,1.8f,w,h);check(near(wide[0],0)&&near(wide[3],1),"a wide photo moves without zoom");

        HomePose pose=new HomePose();pose.mode(2,true);check(!pose.active(),"unused position costs no frames");
        pose=new HomePose();pose.set(new HomePose.Settings(1,1,2,1000,70,0));pose.mode(1,false);check(pose.sample(5)==0,"lock");
        pose.mode(2,true);long late=9_000_000_000L;
        check(pose.active()&&pose.sample(late)==0,"starts with its first frame");
        float half=pose.sample(late+500_000_000L);check(half>.4f&&half<.6f&&pose.active(),"halfway "+half);
        pose.mode(1,true);check(near(pose.sample(late+510_000_000L),half),"turns around without a jump");
        check(pose.sample(late+1_600_000_000L)==0&&!pose.active(),"back on lock");
        pose.mode(0,true);check(!pose.active(),"AOD uses the lock position");
        pose.mode(2,true);pose.finish();check(pose.sample(late)==1&&!pose.active(),"finished");
        System.out.println("HOME_POSE_OK");
    }
}
