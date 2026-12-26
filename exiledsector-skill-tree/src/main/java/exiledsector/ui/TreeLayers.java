package exiledsector.ui;

import exiledsector.skills.ExoshipNodes;
import exiledsector.skills.SkillNode;

public record TreeLayers(TreeViewport treeViewport, TreeViewport carriedViewport, float treeAlpha, float carriedAlpha,
                         boolean carriedInteractive, float exoshipRadius, AiSubsystemLayer aiSubsystems, Focus focus) {

    public record Focus(SkillNode node, float surroundingAlpha) {

        public static final Focus NONE = new Focus(null, 1f);

        public float alphaFor(SkillNode candidate) {
            return candidate != null && candidate == node ? 1f : surroundingAlpha;
        }
    }

    public TreeLayers(TreeViewport treeViewport, TreeViewport carriedViewport, float treeAlpha, float carriedAlpha,
                      boolean carriedInteractive, float exoshipRadius) {
        this(treeViewport, carriedViewport, treeAlpha, carriedAlpha, carriedInteractive, exoshipRadius, AiSubsystemLayer.NONE, Focus.NONE);
    }

    public TreeLayers withAiSubsystems(AiSubsystemLayer aiSubsystemLayer) {
        return new TreeLayers(treeViewport, carriedViewport, treeAlpha, carriedAlpha, carriedInteractive, exoshipRadius, aiSubsystemLayer, focus);
    }

    public TreeLayers withFocus(Focus shownFocus) {
        return new TreeLayers(treeViewport, carriedViewport, treeAlpha, carriedAlpha, carriedInteractive, exoshipRadius, aiSubsystems, shownFocus);
    }

    public TreeViewport viewportFor(SkillNode node) {
        if (ExoshipNodes.isCarried(node)) {
            return carriedViewport;
        }
        return aiSubsystems.holds(node) ? aiSubsystems.viewportFor(node, treeViewport) : treeViewport;
    }

    public float alphaFor(SkillNode node) {
        return ExoshipNodes.isCarried(node) ? carriedAlpha : treeAlpha * aiSubsystems.alphaFor(node) * focus.alphaFor(node);
    }

    public boolean isInteractive(SkillNode node) {
        boolean carried = ExoshipNodes.isCarried(node);
        return carried == carriedInteractive && (carried || aiSubsystems.isInteractive(node));
    }

    public TreeLayers withAlpha(float alphaMult) {
        return new TreeLayers(treeViewport, carriedViewport, treeAlpha * alphaMult, carriedAlpha * alphaMult, carriedInteractive, exoshipRadius,
                aiSubsystems, focus);
    }
}
