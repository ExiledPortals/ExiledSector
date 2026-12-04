package exiledsector.skills.npc.build;

import exiledsector.skills.npc.ship.NpcFreedOp;
import exiledsector.skills.npc.ship.NpcHullMods;
import exiledsector.skills.tags.ShipProfile;

import java.util.List;
import java.util.Map;

final class NpcBuildRequestFixture {

    private final ShipProfile profile;
    private final int nodeCount;
    private String designType;
    private String factionVolume;
    private NpcHullMods hullMods;
    private NpcFreedOp freedOp;
    private String factionAnchorItemId;
    private List<Map<String, Float>> focusSources;
    private List<String> grantedNodeIds;

    private NpcBuildRequestFixture(ShipProfile profile, int nodeCount) {
        this.profile = profile;
        this.nodeCount = nodeCount;
    }

    static NpcBuildRequestFixture of(ShipProfile profile, int nodeCount) {
        return new NpcBuildRequestFixture(profile, nodeCount);
    }

    NpcBuildRequestFixture designType(String designType) {
        this.designType = designType;
        return this;
    }

    NpcBuildRequestFixture factionVolume(String factionVolume) {
        this.factionVolume = factionVolume;
        return this;
    }

    NpcBuildRequestFixture hullMods(NpcHullMods hullMods) {
        this.hullMods = hullMods;
        return this;
    }

    NpcBuildRequestFixture freedOp(NpcFreedOp freedOp) {
        this.freedOp = freedOp;
        return this;
    }

    NpcBuildRequestFixture factionAnchorItemId(String factionAnchorItemId) {
        this.factionAnchorItemId = factionAnchorItemId;
        return this;
    }

    NpcBuildRequestFixture focusSources(List<Map<String, Float>> focusSources) {
        this.focusSources = focusSources;
        return this;
    }

    NpcBuildRequestFixture grantedNodeIds(List<String> grantedNodeIds) {
        this.grantedNodeIds = grantedNodeIds;
        return this;
    }

    NpcBuildRequest build() {
        return new NpcBuildRequest(profile, designType, factionVolume, hullMods, freedOp, nodeCount, factionAnchorItemId, null, null, focusSources,
                grantedNodeIds);
    }
}
