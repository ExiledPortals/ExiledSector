package exiledsector.ui;

import exiledsector.skills.skilleffect.render.Fade;

final class ShipPartsState {

    enum Click { EXPAND, COLLAPSE, SWAP, REFUSE }

    static final float EXPAND_SECONDS = 0.35f;
    static final float SHOW_SECONDS = 0.2f;
    static final float HOVER_SECONDS = 0.12f;
    static final float SHOWN_PART_DIM_SHARE = 0.5f;
    static final float INTERACTIVE_VISIBILITY = 0.5f;

    private final float[] hoverLevels;
    private final int shownPart;
    private boolean expanded;
    private boolean shown;
    private boolean advancedOnce;
    private float expansion;
    private float visibility;
    private float figureHoverLevel;
    private int hoveredPart = ShipPartsLayout.NO_PART;

    ShipPartsState(int partCount, int shownPart) {
        this.hoverLevels = new float[partCount];
        this.shownPart = shownPart;
    }

    void startExpanded() {
        expanded = true;
        expansion = 1f;
    }

    void advance(float amount, boolean shownNow, int partUnderPointer, boolean figureUnderPointer) {
        shown = shownNow;
        if (!shown) {
            expanded = false;
        }
        visibility = advancedOnce ? Fade.step(visibility, shown, amount / SHOW_SECONDS) : shown ? 1f : 0f;
        advancedOnce = true;
        expansion = Fade.step(expansion, expanded, amount / EXPAND_SECONDS);
        hoveredPart = expanded && interactive() ? partUnderPointer : ShipPartsLayout.NO_PART;
        for (int part = 0; part < hoverLevels.length; part++) {
            hoverLevels[part] = Fade.step(hoverLevels[part], part == hoveredPart, amount / HOVER_SECONDS);
        }
        figureHoverLevel = Fade.step(figureHoverLevel, !expanded && interactive() && figureUnderPointer, amount / HOVER_SECONDS);
    }

    boolean interactive() {
        return shown && visibility >= INTERACTIVE_VISIBILITY;
    }

    boolean isExpanded() {
        return expanded;
    }

    boolean collapse() {
        if (!expanded) {
            return false;
        }
        expanded = false;
        return true;
    }

    Click click(int part, boolean selectable) {
        if (!expanded) {
            expanded = true;
            return Click.EXPAND;
        }
        if (part == ShipPartsLayout.NO_PART || part == shownPart) {
            expanded = false;
            return Click.COLLAPSE;
        }
        return selectable ? Click.SWAP : Click.REFUSE;
    }

    float visibility() {
        return visibility;
    }

    float expansion() {
        return expansion;
    }

    float explodeShare() {
        return Fade.smooth(expansion);
    }

    int hoveredPart() {
        return hoveredPart;
    }

    int shownPart() {
        return shownPart;
    }

    float dim(int part) {
        float shownShare = part == shownPart ? SHOWN_PART_DIM_SHARE : 1f;
        return explodeShare() * shownShare * (1f - hoverLevels[part]);
    }

    float glow(int part) {
        float share = explodeShare();
        return hoverLevels[part] * share + figureHoverLevel * (1f - share);
    }
}
