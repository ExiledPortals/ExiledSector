package exiledsector.skills.npc.build;

import exiledsector.skills.SkillType;
import exiledsector.skills.npc.ship.NpcFreedOp;
import exiledsector.skills.npc.ship.NpcHullMods;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public record NpcBuildRequest(ShipProfile profile, String designType, String factionVolume, NpcHullMods hullMods,
                              NpcFreedOp freedOp, int nodeCount, String factionAnchorItemId, Predicate<SkillType> lockedTypes, String hullId,
                              List<Map<String, Float>> focusSources, List<String> grantedNodeIds, NpcWeaponShare weaponShare,
                              Map<String, Float> roleBias, String personality) {

    private static final Predicate<SkillType> NOTHING_LOCKED = type -> false;

    public NpcBuildRequest {
        hullMods = hullMods == null ? NpcHullMods.NONE : hullMods;
        freedOp = freedOp == null ? NpcFreedOp.NONE : freedOp;
        lockedTypes = lockedTypes == null ? NOTHING_LOCKED : lockedTypes;
        focusSources = focusSources == null ? List.of() : List.copyOf(focusSources);
        grantedNodeIds = grantedNodeIds == null ? List.of() : List.copyOf(grantedNodeIds);
        weaponShare = weaponShare != null ? weaponShare : profile == null ? NpcWeaponShare.NONE : NpcWeaponShare.presenceOf(profile.weaponKinds());
        roleBias = roleBias == null ? Map.of() : Map.copyOf(roleBias);
    }

    public NpcBuildRequest(ShipProfile profile, String designType, String factionVolume, NpcHullMods hullMods, NpcFreedOp freedOp,
                           int nodeCount, String factionAnchorItemId, Predicate<SkillType> lockedTypes, String hullId,
                           List<Map<String, Float>> focusSources, List<String> grantedNodeIds) {
        this(profile, designType, factionVolume, hullMods, freedOp, nodeCount, factionAnchorItemId, lockedTypes, hullId, focusSources,
                grantedNodeIds, null, null, null);
    }

    public NpcBuildRequest(ShipProfile profile, String designType, String factionVolume, NpcHullMods hullMods, NpcFreedOp freedOp,
                           int nodeCount, String factionAnchorItemId, Predicate<SkillType> lockedTypes, String hullId, List<Map<String, Float>> focusSources) {
        this(profile, designType, factionVolume, hullMods, freedOp, nodeCount, factionAnchorItemId, lockedTypes, hullId, focusSources, null);
    }

    public NpcBuildRequest(ShipProfile profile, String designType, String factionVolume, NpcHullMods hullMods, NpcFreedOp freedOp,
                           int nodeCount, String factionAnchorItemId, Predicate<SkillType> lockedTypes, String hullId) {
        this(profile, designType, factionVolume, hullMods, freedOp, nodeCount, factionAnchorItemId, lockedTypes, hullId, null);
    }

    public NpcBuildRequest(ShipProfile profile, String designType, String factionVolume, NpcHullMods hullMods, NpcFreedOp freedOp,
                           int nodeCount, String factionAnchorItemId, Predicate<SkillType> lockedTypes) {
        this(profile, designType, factionVolume, hullMods, freedOp, nodeCount, factionAnchorItemId, lockedTypes, null, null);
    }

    public NpcBuildRequest(ShipProfile profile, String designType, String factionVolume, NpcHullMods hullMods, NpcFreedOp freedOp,
                           int nodeCount, String factionAnchorItemId) {
        this(profile, designType, factionVolume, hullMods, freedOp, nodeCount, factionAnchorItemId, null, null, null);
    }

    public NpcBuildRequest(ShipProfile profile, String designType, String factionVolume, NpcHullMods hullMods, NpcFreedOp freedOp,
                           int nodeCount) {
        this(profile, designType, factionVolume, hullMods, freedOp, nodeCount, null, null, null, null);
    }

    public NpcBuildRequest withFleetBuild(NpcWeaponShare fittedWeaponShare, Map<String, Float> fleetRoleBias) {
        return new NpcBuildRequest(profile, designType, factionVolume, hullMods, freedOp, nodeCount, factionAnchorItemId, lockedTypes, hullId,
                focusSources, grantedNodeIds, fittedWeaponShare, fleetRoleBias, personality);
    }

    public NpcBuildRequest withPersonality(String personalityId) {
        return new NpcBuildRequest(profile, designType, factionVolume, hullMods, freedOp, nodeCount, factionAnchorItemId, lockedTypes, hullId,
                focusSources, grantedNodeIds, weaponShare, roleBias, personalityId);
    }
}
