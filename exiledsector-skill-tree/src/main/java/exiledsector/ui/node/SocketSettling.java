package exiledsector.ui.node;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.shiptree.StartingRoots;

public final class SocketSettling {

    private SocketSettling() {
    }

    public static void settle(FleetMemberAPI holder) {
        settle(allocatorFor(holder));
    }

    static NodeAllocator allocatorFor(FleetMemberAPI holder) {
        return new NodeAllocator(holder, holder.getVariant(), () -> startingRoot(holder));
    }

    static void settle(NodeAllocator allocator) {
        allocator.openAnchorWormholes();
        allocator.grantSocketedNodes();
        allocator.syncAiSubsystems();
    }

    private static SkillNode startingRoot(FleetMemberAPI holder) {
        String rootId = StartingRoots.resolveId(ShipSkillDataManager.get(holder.getId()));
        return rootId == null ? null : SkillTree.get(rootId);
    }
}
