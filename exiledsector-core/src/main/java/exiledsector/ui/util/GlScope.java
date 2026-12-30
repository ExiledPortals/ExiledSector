package exiledsector.ui.util;

import org.lwjgl.opengl.GL11;

public final class GlScope implements AutoCloseable {

    public static final int DRAW_ATTRIBS = GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LINE_BIT | GL11.GL_CURRENT_BIT;
    public static final int CLIP_ATTRIBS = GL11.GL_SCISSOR_BIT;

    private static final GlScope OPEN_SCOPE = new GlScope();

    /*
     * @sps gl-scope.constructor
     * @what Construct the stateless closeable token shared by calls to save.
     * @params none
     * @sideEffects none
     */
    private GlScope() {
    }

    public static GlScope save(int attribMask) {
        GL11.glPushAttrib(attribMask);
        return OPEN_SCOPE;
    }

    public static GlScope flat() {
        return save(DRAW_ATTRIBS).untextured().blend(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
    }

    public static GlScope textured(int sourceFactor, int destinationFactor) {
        return save(DRAW_ATTRIBS).enable(GL11.GL_TEXTURE_2D).blend(sourceFactor, destinationFactor);
    }

    public static GlScope clip(int scissorX, int scissorY, int scissorWidth, int scissorHeight) {
        GlScope scope = save(CLIP_ATTRIBS).enable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(scissorX, scissorY, scissorWidth, scissorHeight);
        return scope;
    }

    public static void restore() {
        GL11.glPopAttrib();
    }

    public GlScope enable(int capability) {
        GL11.glEnable(capability);
        return this;
    }

    public GlScope disable(int capability) {
        GL11.glDisable(capability);
        return this;
    }

    public GlScope untextured() {
        return disable(GL11.GL_TEXTURE_2D);
    }

    public GlScope blend(int sourceFactor, int destinationFactor) {
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(sourceFactor, destinationFactor);
        return this;
    }

    public GlScope additive() {
        return blend(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
    }

    public GlScope normalBlend() {
        return blend(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
    }

    public GlScope lineWidth(float lineWidth) {
        GL11.glLineWidth(lineWidth);
        return this;
    }

    @Override
    public void close() {
        restore();
    }
}
