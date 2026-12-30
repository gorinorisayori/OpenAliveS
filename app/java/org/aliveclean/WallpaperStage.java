package org.aliveclean;

import android.opengl.GLES30;

/** Redraws a photo or a finished frame with another crop. Owned by the GL thread. */
final class WallpaperStage implements AutoCloseable {
    private final int width,height;
    private final int[] textures=new int[3],framebuffers=new int[2];
    private final int[] layerFramebuffer=new int[1],layerBuffers=new int[2];
    private int program,vao,part;
    WallpaperStage(int width,int height){
        this.width=width;this.height=height;
        try{
            int v=shader(GLES30.GL_VERTEX_SHADER,"#version 300 es\nuniform vec4 part;out vec2 uv;void main(){vec2 p=vec2(float((gl_VertexID<<1)&2),float(gl_VertexID&2));uv=p*part.xy+part.zw;gl_Position=vec4(p*2.0-1.0,0.0,1.0);}"),f=0;
            try{
                f=shader(GLES30.GL_FRAGMENT_SHADER,"#version 300 es\nprecision highp float;in vec2 uv;uniform sampler2D source;out vec4 color;void main(){color=texture(source,uv);}");
                program=GLES30.glCreateProgram();GLES30.glAttachShader(program,v);GLES30.glAttachShader(program,f);GLES30.glLinkProgram(program);
                int[] ok={0};GLES30.glGetProgramiv(program,GLES30.GL_LINK_STATUS,ok,0);
                if(ok[0]==0)throw new IllegalStateException(GLES30.glGetProgramInfoLog(program));
            }finally{GLES30.glDeleteShader(v);if(f!=0)GLES30.glDeleteShader(f);}
            part=GLES30.glGetUniformLocation(program,"part");
            int[] id=new int[1];GLES30.glGenVertexArrays(1,id,0);vao=id[0];
            GLES30.glGenTextures(3,textures,0);
            for(int i=0;i<3;i++){
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,textures[i]);
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MIN_FILTER,GLES30.GL_LINEAR);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MAG_FILTER,GLES30.GL_LINEAR);
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_S,GLES30.GL_CLAMP_TO_EDGE);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_T,GLES30.GL_CLAMP_TO_EDGE);
                // The captured frame needs no alpha; a window without alpha could not fill an RGBA copy.
                if(i==2)GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D,0,GLES30.GL_RGB8,width,height,0,GLES30.GL_RGB,GLES30.GL_UNSIGNED_BYTE,null);
                else GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D,0,GLES30.GL_RGBA8,width,height,0,GLES30.GL_RGBA,GLES30.GL_UNSIGNED_BYTE,null);
            }
            GLES30.glGenFramebuffers(2,framebuffers,0);
            for(int i=0;i<2;i++){
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,framebuffers[i]);
                GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER,GLES30.GL_COLOR_ATTACHMENT0,GLES30.GL_TEXTURE_2D,textures[i],0);
                if(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)!=GLES30.GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("Wallpaper stage framebuffer");
            }
        }catch(RuntimeException e){close();throw e;}
        finally{GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0);}
    }
    private static int shader(int type,String source){
        int s=GLES30.glCreateShader(type);GLES30.glShaderSource(s,source);GLES30.glCompileShader(s);
        int[] ok={0};GLES30.glGetShaderiv(s,GLES30.GL_COMPILE_STATUS,ok,0);
        if(ok[0]==0){String error=GLES30.glGetShaderInfoLog(s);GLES30.glDeleteShader(s);throw new IllegalStateException(error);}return s;
    }
    /**
     * Sends the next drawing to a buffer of our own with the window's antialiasing. A multisampled window
     * cannot be relied on for copies, so live wallpapers draw here whenever they are shown moved.
     */
    void begin(){
        if(layerFramebuffer[0]==0){
            int[] max=new int[1];GLES30.glGetInternalformativ(GLES30.GL_RENDERBUFFER,GLES30.GL_RGBA8,GLES30.GL_SAMPLES,1,max,0);
            int samples=Math.min(4,Math.max(0,max[0]));
            GLES30.glGenRenderbuffers(2,layerBuffers,0);GLES30.glGenFramebuffers(1,layerFramebuffer,0);
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,layerFramebuffer[0]);
            for(int i=0;i<2;i++){
                GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER,layerBuffers[i]);
                GLES30.glRenderbufferStorageMultisample(GLES30.GL_RENDERBUFFER,samples,i==0?GLES30.GL_RGBA8:GLES30.GL_DEPTH_COMPONENT16,width,height);
                GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER,i==0?GLES30.GL_COLOR_ATTACHMENT0:GLES30.GL_DEPTH_ATTACHMENT,GLES30.GL_RENDERBUFFER,layerBuffers[i]);
            }
            GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER,0);
            if(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)!=GLES30.GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("Wallpaper layer framebuffer");
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,layerFramebuffer[0]);
    }
    /** Shows what was drawn since begin() on the window, cropped. */
    void end(float[] rect){resolve(0);draw(0,textures[0],rect[2],rect[3],rect[0],1-rect[1]-rect[3]);}
    /** What was drawn since begin(), cropped, as a texture that reads like an uploaded bitmap. Slot 1 is free: only photos have a second one. */
    int layer(float[] rect){resolve(1);draw(framebuffers[0],textures[1],rect[2],-rect[3],rect[0],1-rect[1]);return textures[0];}
    private void resolve(int slot){
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST);GLES30.glDisable(GLES30.GL_BLEND);GLES30.glDisable(GLES30.GL_DEPTH_TEST);GLES30.glDisable(GLES30.GL_CULL_FACE);
        GLES30.glColorMask(true,true,true,true);
        GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER,layerFramebuffer[0]);GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER,framebuffers[slot]);
        GLES30.glBlitFramebuffer(0,0,width,height,0,0,width,height,GLES30.GL_COLOR_BUFFER_BIT,GLES30.GL_NEAREST);
    }
    /** Keeps the frame just drawn to the window, before it is swapped. */
    void capture(){
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0);GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,textures[2]);GLES30.glCopyTexSubImage2D(GLES30.GL_TEXTURE_2D,0,0,0,0,0,width,height);
    }
    // Uploaded bitmaps hold their top row first, captured frames their bottom row.
    /** Crops a bitmap texture into one of two screen-sized textures, which read like an uploaded bitmap. */
    int photo(int slot,int source,float[] rect){draw(framebuffers[slot],source,rect[2],rect[3],rect[0],rect[1]);return textures[slot];}
    /** The captured frame, cropped, as a texture that reads like an uploaded bitmap. */
    int captured(float[] rect){draw(framebuffers[0],textures[2],rect[2],-rect[3],rect[0],1-rect[1]);return textures[0];}
    /** The captured frame, cropped, back to the window. */
    void present(float[] rect){draw(0,textures[2],rect[2],rect[3],rect[0],1-rect[1]-rect[3]);}
    private void draw(int target,int source,float sx,float sy,float x,float y){
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,target);GLES30.glViewport(0,0,width,height);
        GLES30.glUseProgram(program);GLES30.glUniform4f(part,sx,sy,x,y);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,source);
        GLES30.glBindVertexArray(vao);GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,3);
    }
    @Override public void close(){
        if(program!=0)GLES30.glDeleteProgram(program);if(vao!=0)GLES30.glDeleteVertexArrays(1,new int[]{vao},0);
        GLES30.glDeleteFramebuffers(2,framebuffers,0);GLES30.glDeleteFramebuffers(1,layerFramebuffer,0);GLES30.glDeleteRenderbuffers(2,layerBuffers,0);GLES30.glDeleteTextures(3,textures,0);program=vao=0;
    }
}
