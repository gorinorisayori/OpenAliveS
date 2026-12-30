package org.aliveclean;

/**
 * Recolors an original preset with two chosen colors. Every color of the preset keeps its own
 * relation to the average or, for the orb, to its body: a little warmer, lighter or stronger. So
 * the shading, highlights and moving gradient stay, and black areas such as the AOD background
 * stay black.
 */
final class CustomColors {
    /** Catalog entries whose colors the user chooses. They use the layout of an original preset. */
    static final int ORB=20,BUBBLES=206;
    /** Original presets mix far-apart hues; more than this no longer looks like the chosen color. */
    private static final float HUE_SHARE=.22f,HUE_LIMIT=32;

    static boolean custom(int variant){return variant==ORB||variant==BUBBLES;}
    static boolean bubbles(int variant){return variant>=201&&variant<=BUBBLES;}
    /** The orbs and the bubbles; originals keep their own layout and use chosen colors only when asked to. */
    static boolean colorable(int variant){return bubbles(variant)||variant>=1&&variant<=ORB&&variant!=2&&variant!=5;}
    /** The original preset behind a custom entry; every other variant is its own layout. */
    static int layout(int variant){return variant==ORB?1:variant==BUBBLES?201:variant;}

    /**
     * @param original AOD, lock and home values of the preset; read only.
     * @param states receives the new colors; all other values are left alone.
     * @param main offsets of the RGB(A) colors of the bubbles or the orb.
     * @param reference offsets of the main colors that should end up close to the chosen one.
     * @param floor offsets of the background colors.
     */
    static void recolor(float[][] original,float[][] states,int[] main,int[] reference,int mainColor,int[] floor,int floorColor){
        recolor(original,states,main,reference,mainColor);recolor(original,states,floor,floor,floorColor);
    }
    private static void recolor(float[][] original,float[][] states,int[] slots,int[] reference,int color){
        float[] sum=new float[4];
        // The AOD look is mostly black and would darken the average.
        for(int s=1;s<original.length;s++)for(int at:reference)add(sum,original[s],at);
        float[] from=average(sum),to=hsl(color);
        for(int s=0;s<original.length;s++)for(int at:slots)map(original[s],states[s],at,from,to);
    }

    private static void add(float[] sum,float[] values,int at){for(int i=0;i<3;i++)sum[i]+=values[at+i];sum[3]++;}
    private static float[] average(float[] sum){return hsl(sum[0]/sum[3],sum[1]/sum[3],sum[2]/sum[3]);}
    private static float[] hsl(int color){return hsl((color>>16&255)/255f,(color>>8&255)/255f,(color&255)/255f);}

    private static void map(float[] values,float[] out,int at,float[] from,float[] to){
        float[] own=hsl(values[at],values[at+1],values[at+2]);
        float turn=(own[0]-from[0]+540)%360-180,strength=own[1];
        // Greys have no hue of their own; they stay grey instead of turning red.
        float hue=strength<.02f?to[0]:to[0]+Math.max(-HUE_LIMIT,Math.min(HUE_LIMIT,turn*HUE_SHARE));
        float saturation=from[1]<=0?to[1]:Math.min(1,to[1]*Math.min(1.25f,strength/from[1]));
        float light=own[2]<=from[2]?to[2]*own[2]/Math.max(.001f,from[2])
                :1-(1-to[2])*(1-own[2])/Math.max(.001f,1-from[2]);
        rgb(hue,saturation,light,out,at);
    }

    static float[] hsl(float r,float g,float b){
        float max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b)),range=max-min,light=(max+min)/2;
        if(range<=0)return new float[]{0,0,light};
        float hue=max==r?((g-b)/range+6)%6:max==g?(b-r)/range+2:(r-g)/range+4;
        return new float[]{hue*60,Math.min(1,range/Math.max(.0001f,1-Math.abs(2*light-1))),light};
    }
    private static void rgb(float hue,float saturation,float light,float[] out,int at){
        float chroma=(1-Math.abs(2*light-1))*saturation,h=((hue%360+360)%360)/60,x=chroma*(1-Math.abs(h%2-1)),m=light-chroma/2;
        float r=h<1||h>=5?chroma:h<2||h>=4?x:0,g=h>=1&&h<3?chroma:h<1||h>=3&&h<4?x:0,b=h>=3&&h<5?chroma:h>=2&&h<3||h>=5?x:0;
        out[at]=clamp(r+m);out[at+1]=clamp(g+m);out[at+2]=clamp(b+m);
    }
    private static float clamp(float v){return Math.max(0,Math.min(1,v));}
    private CustomColors(){}
}
