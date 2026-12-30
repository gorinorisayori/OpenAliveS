package org.aliveclean;

import android.opengl.GLES30;

/** Fades the last frame with the previous photo out over the frames with the next one. Leaves the original Vivo renderer's GL state as it was. */
final class VivoPhotoFade implements AutoCloseable {
    private static final long DURATION=450_000_000L;
    private static final int[] BLEND={GLES30.GL_BLEND_SRC_RGB,GLES30.GL_BLEND_DST_RGB,GLES30.GL_BLEND_SRC_ALPHA,GLES30.GL_BLEND_DST_ALPHA,GLES30.GL_BLEND_EQUATION_RGB,GLES30.GL_BLEND_EQUATION_ALPHA};
    private final GlStateGuard guard=new GlStateGuard();
    private final int[] blend=new int[BLEND.length],texture=new int[1],vao=new int[1];
    private int program,level;
    private long started;
    private boolean running;
    boolean active(){return running;}
    void stop(){running=false;}
    private static int shader(int type,String source){
        int s=GLES30.glCreateShader(type);GLES30.glShaderSource(s,source);GLES30.glCompileShader(s);
        int[] ok={0};GLES30.glGetShaderiv(s,GLES30.GL_COMPILE_STATUS,ok,0);
        if(ok[0]==0){String error=GLES30.glGetShaderInfoLog(s);GLES30.glDeleteShader(s);throw new IllegalStateException(error);}return s;
    }
    private void create(int width,int height){
        int v=shader(GLES30.GL_VERTEX_SHADER,"#version 300 es\nout vec2 uv;void main(){vec2 p=vec2(float((gl_VertexID<<1)&2),float(gl_VertexID&2));uv=p;gl_Position=vec4(p*2.0-1.0,0.0,1.0);}"),f=0;
        try{
            f=shader(GLES30.GL_FRAGMENT_SHADER,"#version 300 es\nprecision highp float;in vec2 uv;uniform sampler2D frame;uniform float level;out vec4 color;void main(){color=vec4(texture(frame,uv).rgb,level);}");
            program=GLES30.glCreateProgram();GLES30.glAttachShader(program,v);GLES30.glAttachShader(program,f);GLES30.glLinkProgram(program);
            int[] ok={0};GLES30.glGetProgramiv(program,GLES30.GL_LINK_STATUS,ok,0);
            if(ok[0]==0)throw new IllegalStateException(GLES30.glGetProgramInfoLog(program));
        }finally{GLES30.glDeleteShader(v);if(f!=0)GLES30.glDeleteShader(f);}
        level=GLES30.glGetUniformLocation(program,"level");GLES30.glGenVertexArrays(1,vao,0);
        GLES30.glGenTextures(1,texture,0);GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,texture[0]);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MIN_FILTER,GLES30.GL_LINEAR);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MAG_FILTER,GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_S,GLES30.GL_CLAMP_TO_EDGE);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_T,GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D,0,GLES30.GL_RGB8,width,height,0,GLES30.GL_RGB,GLES30.GL_UNSIGNED_BYTE,null);
    }
    /** Keeps what is drawn on the window now and starts to fade it out. */
    void start(int width,int height,long now){
        guard.enter();
        try{
            if(program==0)create(width,height);
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0);GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,texture[0]);
            GLES30.glCopyTexSubImage2D(GLES30.GL_TEXTURE_2D,0,0,0,0,0,width,height);
        }finally{guard.leave();}
        started=now;running=true;
    }
    void draw(int width,int height,long now){
        if(!running)return;
        float t=Math.max(0,(now-started)/(float)DURATION);if(t>=1){running=false;return;}
        guard.enter();for(int i=0;i<BLEND.length;i++)GLES30.glGetIntegerv(BLEND[i],blend,i);
        try{
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0);GLES30.glViewport(0,0,width,height);
            GLES30.glEnable(GLES30.GL_BLEND);GLES30.glBlendEquation(GLES30.GL_FUNC_ADD);
            GLES30.glBlendFuncSeparate(GLES30.GL_SRC_ALPHA,GLES30.GL_ONE_MINUS_SRC_ALPHA,GLES30.GL_ZERO,GLES30.GL_ONE);
            GLES30.glUseProgram(program);GLES30.glUniform1f(level,1-t*t*(3-2*t));
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,texture[0]);GLES30.glBindVertexArray(vao[0]);GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,3);
        }finally{
            GLES30.glBlendFuncSeparate(blend[0],blend[1],blend[2],blend[3]);GLES30.glBlendEquationSeparate(blend[4],blend[5]);guard.leave();
        }
    }
    @Override public void close(){
        running=false;if(program!=0)GLES30.glDeleteProgram(program);program=0;
        GLES30.glDeleteVertexArrays(1,vao,0);GLES30.glDeleteTextures(1,texture,0);vao[0]=texture[0]=0;
    }
}
