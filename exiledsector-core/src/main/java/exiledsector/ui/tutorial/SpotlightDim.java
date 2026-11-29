package exiledsector.ui.tutorial;

import exiledsector.ui.ScreenRect;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.UiClip;
import org.lwjgl.opengl.GL11;

final class SpotlightDim {

    static final float FEATHER = 24f;

    private SpotlightDim() {
    }

    static void draw(ScreenRect host, ScreenRect window, float dimAlpha) {
        try (GlScope clip = UiClip.clipUi(host.left(), host.bottom(), host.width(), host.height());
             GlScope scope = GlScope.flat()) {
            GL11.glBegin(GL11.GL_QUADS);
            if (window == null || window.isEmpty()) {
                quad(host.left(), host.bottom(), host.right(), host.top(), dimAlpha);
            } else {
                drawAround(host, window, dimAlpha);
            }
            GL11.glEnd();
        }
    }

    private static void drawAround(ScreenRect host, ScreenRect window, float dimAlpha) {
        ScreenRect outer = window.inflated(FEATHER);
        float hostLeft = Math.min(host.left(), outer.left());
        float hostRight = Math.max(host.right(), outer.right());
        float hostBottom = Math.min(host.bottom(), outer.bottom());
        float hostTop = Math.max(host.top(), outer.top());
        quad(hostLeft, hostBottom, hostRight, outer.bottom(), dimAlpha);
        quad(hostLeft, outer.top(), hostRight, hostTop, dimAlpha);
        quad(hostLeft, outer.bottom(), outer.left(), outer.top(), dimAlpha);
        quad(outer.right(), outer.bottom(), hostRight, outer.top(), dimAlpha);

        vertex(outer.left(), window.bottom(), dimAlpha);
        vertex(window.left(), window.bottom(), 0f);
        vertex(window.left(), window.top(), 0f);
        vertex(outer.left(), window.top(), dimAlpha);

        vertex(window.right(), window.bottom(), 0f);
        vertex(outer.right(), window.bottom(), dimAlpha);
        vertex(outer.right(), window.top(), dimAlpha);
        vertex(window.right(), window.top(), 0f);

        vertex(window.left(), outer.bottom(), dimAlpha);
        vertex(window.right(), outer.bottom(), dimAlpha);
        vertex(window.right(), window.bottom(), 0f);
        vertex(window.left(), window.bottom(), 0f);

        vertex(window.left(), window.top(), 0f);
        vertex(window.right(), window.top(), 0f);
        vertex(window.right(), outer.top(), dimAlpha);
        vertex(window.left(), outer.top(), dimAlpha);

        corner(outer.left(), outer.bottom(), window.left(), window.bottom(), dimAlpha);
        corner(outer.right(), outer.bottom(), window.right(), window.bottom(), dimAlpha);
        corner(outer.right(), outer.top(), window.right(), window.top(), dimAlpha);
        corner(outer.left(), outer.top(), window.left(), window.top(), dimAlpha);
    }

    private static void corner(float outerX, float outerY, float innerX, float innerY, float dimAlpha) {
        vertex(outerX, outerY, dimAlpha);
        vertex(innerX, outerY, dimAlpha);
        vertex(innerX, innerY, 0f);
        vertex(outerX, innerY, dimAlpha);
    }

    private static void quad(float left, float bottom, float right, float top, float alpha) {
        if (right <= left || top <= bottom) {
            return;
        }
        vertex(left, bottom, alpha);
        vertex(right, bottom, alpha);
        vertex(right, top, alpha);
        vertex(left, top, alpha);
    }

    private static void vertex(float x, float y, float alpha) {
        GL11.glColor4f(0f, 0f, 0f, alpha);
        GL11.glVertex2f(x, y);
    }
}
