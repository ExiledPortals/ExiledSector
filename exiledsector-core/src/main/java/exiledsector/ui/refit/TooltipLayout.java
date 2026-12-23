package exiledsector.ui.refit;

import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;

import java.util.List;

final class TooltipLayout {

    static final float EDGE_TOLERANCE = 1f;
    static final String UPDATE_SIZE = "updateSize";

    private TooltipLayout() {
    }

    static boolean laidOut(UIComponentAPI contents, UIComponentAPI component) {
        PositionAPI contentsPosition = contents.getPosition();
        PositionAPI componentPosition = component.getPosition();
        float contentsTop = contentsPosition.getY() + contentsPosition.getHeight();
        float componentTop = componentPosition.getY() + componentPosition.getHeight();
        return contentsPosition.getHeight() > 0f && componentPosition.getHeight() > 0f && contentsTop > 0f
                && componentTop <= contentsTop + EDGE_TOLERANCE && componentPosition.getY() >= contentsPosition.getY() - EDGE_TOLERANCE;
    }

    static float grow(StatGrid grid, float heightChange) throws Throwable {
        UIComponentAPI grownChild = grid.component();
        float childChange = heightChange;
        List<UIComponentAPI> ancestors = grid.ancestors();
        for (int level = ancestors.size() - 1; level >= 0 && childChange != 0f; level--) {
            childChange = growChild(ancestors.get(level), grownChild, childChange);
            grownChild = ancestors.get(level);
        }
        return childChange;
    }

    static void resize(TooltipMakerAPI tooltip, UIComponentAPI contents, float heightChange) throws Throwable {
        if (heightChange == 0f) return;
        float newHeight = tooltip.getHeightSoFar() + heightChange;
        tooltip.setHeightSoFar(newHeight);
        PositionAPI contentsPosition = contents.getPosition();
        contentsPosition.setSize(contentsPosition.getWidth(), newHeight);
        UiReflection.call(tooltip, UPDATE_SIZE);
    }

    private static float growChild(UIComponentAPI parent, UIComponentAPI grownChild, float childChange) throws Throwable {
        PositionAPI parentPosition = parent.getPosition();
        float parentTop = parentPosition.getY() + parentPosition.getHeight();
        PositionAPI grownPosition = grownChild.getPosition();
        float grownTop = grownPosition.getY() + grownPosition.getHeight();
        float oldExtent = 0f;
        float newExtent = 0f;
        for (Object child : UiReflection.children(parent)) {
            if (!(child instanceof UIComponentAPI sibling)) continue;
            PositionAPI siblingPosition = sibling.getPosition();
            float relativeLeft = siblingPosition.getX() - parentPosition.getX();
            float relativeTop = parentTop - (siblingPosition.getY() + siblingPosition.getHeight());
            float relativeBottom = relativeTop + siblingPosition.getHeight();
            oldExtent = Math.max(oldExtent, relativeBottom);
            if (sibling == grownChild) {
                siblingPosition.setSize(siblingPosition.getWidth(), siblingPosition.getHeight() + childChange);
                siblingPosition.inTL(relativeLeft, relativeTop);
                newExtent = Math.max(newExtent, relativeBottom + childChange);
            } else if (siblingPosition.getY() + siblingPosition.getHeight() < grownTop - EDGE_TOLERANCE) {
                siblingPosition.inTL(relativeLeft, relativeTop + childChange);
                newExtent = Math.max(newExtent, relativeBottom + childChange);
            } else {
                newExtent = Math.max(newExtent, relativeBottom);
            }
        }
        return newExtent - oldExtent;
    }
}
