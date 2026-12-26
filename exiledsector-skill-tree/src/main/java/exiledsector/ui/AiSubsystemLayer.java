package exiledsector.ui;

import exiledsector.skills.SkillNode;

import java.util.Map;

public final class AiSubsystemLayer {

    static final float MIN_HIT_PIXELS = 12f;
    static final AiSubsystemLayer NONE = new AiSubsystemLayer(null, Map.of(), new float[0], new float[0], new float[0], new boolean[0],
            0f, 1f, true);

    private final SkillNode integrationNode;
    private final Map<SkillNode, Integer> slotByNode;
    private final float[] shiftX;
    private final float[] shiftY;
    private final float[] alpha;
    private final boolean[] interactive;
    private final float integrationHitRadius;
    private float surroundingAlpha;
    private boolean surroundingInteractive;

    AiSubsystemLayer(SkillNode integrationNode, Map<SkillNode, Integer> slotByNode, float[] shiftX, float[] shiftY, float[] alpha,
                         boolean[] interactive, float integrationHitRadius, float surroundingAlpha, boolean surroundingInteractive) {
        this.integrationNode = integrationNode;
        this.slotByNode = slotByNode;
        this.shiftX = shiftX;
        this.shiftY = shiftY;
        this.alpha = alpha;
        this.interactive = interactive;
        this.integrationHitRadius = integrationHitRadius;
        this.surroundingAlpha = surroundingAlpha;
        this.surroundingInteractive = surroundingInteractive;
    }

    void setSurroundings(float alpha, boolean interactive) {
        surroundingAlpha = alpha;
        surroundingInteractive = interactive;
    }

    public boolean holds(SkillNode node) {
        return slotByNode.containsKey(node);
    }

    public boolean isIntegrationNode(SkillNode node) {
        return node != null && node == integrationNode;
    }

    public float integrationHitHalfSize(float zoom) {
        return Math.max(integrationHitRadius * zoom, MIN_HIT_PIXELS);
    }

    TreeViewport viewportFor(SkillNode node, TreeViewport treeViewport) {
        int slot = slotByNode.get(node);
        return treeViewport.shiftedBy(shiftX[slot], shiftY[slot]);
    }

    float alphaFor(SkillNode node) {
        Integer slot = slotByNode.get(node);
        return slot == null ? surroundingAlpha : alpha[slot];
    }

    boolean isInteractive(SkillNode node) {
        Integer slot = slotByNode.get(node);
        return slot == null ? surroundingInteractive : interactive[slot];
    }
}
