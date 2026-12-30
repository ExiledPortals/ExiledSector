package exiledsector.skills;

import exiledsector.skills.layout.ConnectorCurve;
import exiledsector.skills.layout.TreeTopology;

import java.util.Collection;

public final class SkillTreeTopology extends TreeTopology<SkillNode> {

    private static final ConnectorLinks ACTIVE_TREE_LINKS = new ConnectorLinks() {
        @Override
        public ConnectorCurve curve(String firstNodeId, String secondNodeId) {
            return SkillTree.getCurve(firstNodeId, secondNodeId);
        }

        /*
         * @sps skill-tree-topology.active-link-visibility
         * @what Check whether the active skill tree hides the connector between two nodes.
         * @params firstNodeId - ID of one endpoint.
         * @params secondNodeId - ID of the other endpoint.
         * @pre Both IDs must be non-null.
         * @sideEffects none
         * @returns True unless the unordered pair is hidden, even when no connector exists for that pair.
         */
        @Override
        public boolean isVisible(String firstNodeId, String secondNodeId) {
            return SkillTree.isConnectorVisible(firstNodeId, secondNodeId);
        }
    };

    private SkillTreeTopology(Collection<SkillNode> nodes) {
        super(nodes, ACTIVE_TREE_LINKS);
    }

    public static SkillTreeTopology of(Collection<SkillNode> nodes) {
        return new SkillTreeTopology(nodes);
    }
}
