package org.aliveclean;

/**
 * Recolors an original bubble preset with two chosen colors. Every color of the preset keeps its
 * own relation to the average (a little warmer, lighter or stronger), so the shading, highlights
 * and moving gradient stay, and black areas such as the AOD background stay black.
 */
final class BubblePalette {
    /** Catalog entry whose colors the user chooses. It uses the layout of an original preset. */
    static final int VARIANT=206,LAYOUT=201;
    static final int DEFAULT_BUBBLE=0xffff6fae,DEFAULT_BACKGROUND=0xff7b4dff;
    /** Original presets mix far-apart hues; more than this no longer looks like the chosen color. */
    private static final float HUE_SHARE=.22f,HUE_LIMIT=32;
    private static final int BACKGROUND=108,BACKGROUND_COLORS=13;

    /** @param states AOD, lock and home values in the layout of {@link BubbleMotion}. */
    static float[][] recolor(float[][] states,int bubble,int background){
        float[][] result=new float[states.length][];
        for(int s=0;s<states.length;s++)result[s]=states[s].clone();
        float[] bubbles=new float[4],floor=new float[4];
        for(int s=1;s<states.length;s++){
            for(int b=0;b<3;b++)for(int light=0;light<3;light++)add(bubbles,states[s],b*BubbleMotion.STRIDE+9+light*9);
            for(int i=0;i<BACKGROUND_COLORS;i++)add(floor,states[s],BACKGROUND+i*4);
        }
        float[] bubbleFrom=average(bubbles),floorFrom=average(floor),bubbleTo=hsl(bubble),floorTo=hsl(background);
        for(float[] state:result){
            for(int b=0;b<3;b++){
                int at=b*BubbleMotion.STRIDE;map(state,at+5,bubbleFrom,bubbleTo);
                for(int light=0;light<3;light++)map(state,at+9+light*9,bubbleFrom,bubbleTo);
            }
            for(int i=0;i<BACKGROUND_COLORS;i++)map(state,BACKGROUND+i*4,floorFrom,floorTo);
        }
        return result;
    }

    private static void add(float[] sum,float[] values,int at){for(int i=0;i<3;i++)sum[i]+=values[at+i];sum[3]++;}
    private static float[] average(float[] sum){return hsl(sum[0]/sum[3],sum[1]/sum[3],sum[2]/sum[3]);}
    private static float[] hsl(int color){return hsl((color>>16&255)/255f,(color>>8&255)/255f,(color&255)/255f);}

    private static void map(float[] values,int at,float[] from,float[] to){
        float[] own=hsl(values[at],values[at+1],values[at+2]);
        float turn=(own[0]-from[0]+540)%360-180,strength=own[1];
        // Greys have no hue of their own; they stay grey instead of turning red.
        float hue=strength<.02f?to[0]:to[0]+Math.max(-HUE_LIMIT,Math.min(HUE_LIMIT,turn*HUE_SHARE));
        float saturation=from[1]<=0?to[1]:Math.min(1,to[1]*Math.min(1.25f,strength/from[1]));
        float light=own[2]<=from[2]?to[2]*own[2]/Math.max(.001f,from[2])
                :1-(1-to[2])*(1-own[2])/Math.max(.001f,1-from[2]);
        rgb(hue,saturation,light,values,at);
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
    private BubblePalette(){}
}
