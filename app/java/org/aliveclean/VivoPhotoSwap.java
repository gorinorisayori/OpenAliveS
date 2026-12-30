package org.aliveclean;

import android.graphics.Rect;
import android.opengl.GLES30;
import android.util.Size;

/** Replaces the content of the textures the Vivo engine already uses. The engine keeps their names, so its effect goes on undisturbed. */
final class VivoPhotoSwap implements AutoCloseable {
    private final GlStateGuard guard=new GlStateGuard();
    private final int[] framebuffer=new int[1],vao=new int[1];
    private final java.util.ArrayList<Integer> copies=new java.util.ArrayList<>();
    private int program,part;
    private static int shader(int type,String source){
        int s=GLES30.glCreateShader(type);GLES30.glShaderSource(s,source);GLES30.glCompileShader(s);
        int[] ok={0};GLES30.glGetShaderiv(s,GLES30.GL_COMPILE_STATUS,ok,0);
        if(ok[0]==0){String error=GLES30.glGetShaderInfoLog(s);GLES30.glDeleteShader(s);throw new IllegalStateException(error);}return s;
    }
    private void create(){
        if(program!=0)return;
        int v=shader(GLES30.GL_VERTEX_SHADER,"#version 300 es\nuniform vec4 part;out vec2 uv;void main(){vec2 p=vec2(float((gl_VertexID<<1)&2),float(gl_VertexID&2));uv=p*part.xy+part.zw;gl_Position=vec4(p*2.0-1.0,0.0,1.0);}"),f=0;
        try{
            f=shader(GLES30.GL_FRAGMENT_SHADER,"#version 300 es\nprecision highp float;in vec2 uv;uniform sampler2D source;out vec4 color;void main(){color=texture(source,clamp(uv,0.0,1.0));}");
            int p=GLES30.glCreateProgram();GLES30.glAttachShader(p,v);GLES30.glAttachShader(p,f);GLES30.glLinkProgram(p);
            int[] ok={0};GLES30.glGetProgramiv(p,GLES30.GL_LINK_STATUS,ok,0);
            if(ok[0]==0){String error=GLES30.glGetProgramInfoLog(p);GLES30.glDeleteProgram(p);throw new IllegalStateException(error);}program=p;
        }finally{GLES30.glDeleteShader(v);if(f!=0)GLES30.glDeleteShader(f);}
        part=GLES30.glGetUniformLocation(program,"part");GLES30.glGenVertexArrays(1,vao,0);GLES30.glGenFramebuffers(1,framebuffer,0);
    }
    private void target(int texture){
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,framebuffer[0]);
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER,GLES30.GL_COLOR_ATTACHMENT0,GLES30.GL_TEXTURE_2D,texture,0);
        int state=GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER);
        if(state!=GLES30.GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("The Vivo picture cannot be replaced: "+state);
    }
    /** The present content, to restore it later. */
    int copy(int source,Size size){
        guard.enter();
        try{
            create();target(source);int[] id=new int[1];GLES30.glGenTextures(1,id,0);copies.add(id[0]);GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,id[0]);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MIN_FILTER,GLES30.GL_LINEAR);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MAG_FILTER,GLES30.GL_LINEAR);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_S,GLES30.GL_CLAMP_TO_EDGE);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_T,GLES30.GL_CLAMP_TO_EDGE);
            // Painted areas are stored in alpha; a picture without alpha cannot fill an RGBA copy.
            int[] alpha=new int[1];GLES30.glGetFramebufferAttachmentParameteriv(GLES30.GL_FRAMEBUFFER,GLES30.GL_COLOR_ATTACHMENT0,GLES30.GL_FRAMEBUFFER_ATTACHMENT_ALPHA_SIZE,alpha,0);
            GLES30.glCopyTexImage2D(GLES30.GL_TEXTURE_2D,0,alpha[0]>0?GLES30.GL_RGBA:GLES30.GL_RGB,0,0,size.getWidth(),size.getHeight(),0);
            return id[0];
        }finally{guard.leave();}
    }
    void restore(int copy,int target,Size size){draw(copy,target,size,1,1,0,0);}
    /** Draws the crop of one picture to where the engine reads its crop of another. Both are stored with the same row order. */
    void place(int source,Size sourceSize,Rect sourceCrop,int target,Size size,Rect crop,boolean flipped){
        float[] x=axis((float)sourceCrop.left/sourceSize.getWidth(),(float)sourceCrop.width()/sourceSize.getWidth(),(float)crop.left/size.getWidth(),(float)crop.width()/size.getWidth(),false);
        float[] y=axis((float)sourceCrop.top/sourceSize.getHeight(),(float)sourceCrop.height()/sourceSize.getHeight(),(float)crop.top/size.getHeight(),(float)crop.height()/size.getHeight(),flipped);
        draw(source,target,size,x[0],y[0],x[1],y[1]);
    }
    /** Scale and offset from the target's coordinate to the source's. */
    static float[] axis(float from,float length,float to,float space,boolean flipped){
        float scale=length/Math.max(space,1e-4f),offset=from-to*scale;
        return new float[]{scale,flipped?1-offset-scale:offset};
    }
    private void draw(int source,int target,Size size,float sx,float sy,float x,float y){
        guard.enter();
        try{
            create();target(target);GLES30.glViewport(0,0,size.getWidth(),size.getHeight());GLES30.glUseProgram(program);GLES30.glUniform4f(part,sx,sy,x,y);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,source);GLES30.glBindVertexArray(vao[0]);GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,3);
        }finally{guard.leave();}
    }
    void white(int target){
        guard.enter();
        try{create();target(target);GLES30.glClearColor(1,1,1,1);GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);}finally{guard.leave();}
    }
    @Override public void close(){
        for(int id:copies)GLES30.glDeleteTextures(1,new int[]{id},0);copies.clear();
        if(program!=0)GLES30.glDeleteProgram(program);program=0;GLES30.glDeleteVertexArrays(1,vao,0);GLES30.glDeleteFramebuffers(1,framebuffer,0);vao[0]=framebuffer[0]=0;
    }
}
