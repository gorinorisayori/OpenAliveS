package org.aliveclean;

interface WallpaperMotion {
    void change(int scene,boolean animate);
    void advance(long time,float speed);
    void follow(float x,float y);
    void pause();
    default void finish(){}
    boolean active();
    /** Replaces the preset's colors; positions, sizes and timing are unchanged. */
    default void colors(int main,int background){}
}
