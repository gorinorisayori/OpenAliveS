package org.aliveclean;

import android.opengl.GLES30;

/** Lets our own passes run between frames of a bundled renderer that expects its GL state to stay as it left it. */
final class GlStateGuard {
    private static final int UNITS=4;
    private static final int[] STATES={GLES30.GL_CURRENT_PROGRAM,GLES30.GL_VERTEX_ARRAY_BINDING,GLES30.GL_DRAW_FRAMEBUFFER_BINDING,GLES30.GL_READ_FRAMEBUFFER_BINDING,
        GLES30.GL_ACTIVE_TEXTURE,GLES30.GL_ARRAY_BUFFER_BINDING,GLES30.GL_PIXEL_UNPACK_BUFFER_BINDING,GLES30.GL_UNPACK_ALIGNMENT,GLES30.GL_UNPACK_ROW_LENGTH};
    private static final int[] CAPS={GLES30.GL_BLEND,GLES30.GL_DEPTH_TEST,GLES30.GL_STENCIL_TEST,GLES30.GL_SCISSOR_TEST,GLES30.GL_CULL_FACE};
    private final int[] state=new int[STATES.length],textures=new int[UNITS],samplers=new int[UNITS],viewport=new int[4];
    private final boolean[] enabled=new boolean[CAPS.length],mask=new boolean[4];
    private final float[] clear=new float[4];
    private final int[] one=new int[1];
    private boolean entered;
    void enter(){
        if(entered)return;entered=true;
        for(int i=0;i<STATES.length;i++){GLES30.glGetIntegerv(STATES[i],one,0);state[i]=one[0];}
        GLES30.glGetIntegerv(GLES30.GL_VIEWPORT,viewport,0);GLES30.glGetBooleanv(GLES30.GL_COLOR_WRITEMASK,mask,0);GLES30.glGetFloatv(GLES30.GL_COLOR_CLEAR_VALUE,clear,0);
        for(int i=0;i<CAPS.length;i++){enabled[i]=GLES30.glIsEnabled(CAPS[i]);GLES30.glDisable(CAPS[i]);}
        for(int i=0;i<UNITS;i++){
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0+i);
            GLES30.glGetIntegerv(GLES30.GL_TEXTURE_BINDING_2D,one,0);textures[i]=one[0];
            GLES30.glGetIntegerv(GLES30.GL_SAMPLER_BINDING,one,0);samplers[i]=one[0];GLES30.glBindSampler(i,0);
        }
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);GLES30.glColorMask(true,true,true,true);
        GLES30.glBindBuffer(GLES30.GL_PIXEL_UNPACK_BUFFER,0);GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT,4);GLES30.glPixelStorei(GLES30.GL_UNPACK_ROW_LENGTH,0);
    }
    /** After the context is gone there is nothing to restore. */
    void reset(){entered=false;}
    void leave(){
        if(!entered)return;entered=false;
        for(int i=0;i<UNITS;i++){GLES30.glActiveTexture(GLES30.GL_TEXTURE0+i);GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,textures[i]);GLES30.glBindSampler(i,samplers[i]);}
        GLES30.glUseProgram(state[0]);GLES30.glBindVertexArray(state[1]);
        GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER,state[2]);GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER,state[3]);
        GLES30.glActiveTexture(state[4]);GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER,state[5]);
        GLES30.glBindBuffer(GLES30.GL_PIXEL_UNPACK_BUFFER,state[6]);GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT,state[7]);GLES30.glPixelStorei(GLES30.GL_UNPACK_ROW_LENGTH,state[8]);
        GLES30.glViewport(viewport[0],viewport[1],viewport[2],viewport[3]);GLES30.glColorMask(mask[0],mask[1],mask[2],mask[3]);GLES30.glClearColor(clear[0],clear[1],clear[2],clear[3]);
        for(int i=0;i<CAPS.length;i++)if(enabled[i])GLES30.glEnable(CAPS[i]);else GLES30.glDisable(CAPS[i]);
    }
}
