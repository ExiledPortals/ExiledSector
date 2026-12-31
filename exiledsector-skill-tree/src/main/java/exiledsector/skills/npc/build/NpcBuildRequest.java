package exiledsector.skills.npc.build;

import exiledsector.skills.SkillType;
import exiledsector.skills.npc.elite.NpcEliteModifiers;
import exiledsector.skills.npc.faction.NpcTechLevel;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.ship.NpcFreedOp;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcHullMods;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public record NpcBuildRequest(ShipProfile profile, NpcTechLevel rootTech, NpcHullMods hullMods,
                              NpcFreedOp freedOp, int nodeCount, Predicate<SkillType> lockedTypes, String hullId,
                              List<Map<String, Float>> focusSources, List<String> grantedNodeIds, NpcWeaponShare weaponShare,
                              Map<String, Float> roleBias, String personality, NpcHullFrame hullFrame,
                              List<String> fittedWeaponIds, NpcBuildQuality buildQuality, String fitRoleId, String jobId,
                              NpcEliteModifiers eliteModifiers, boolean slotDecidesSafetyOverrides,
                              NpcBuildaroundNeeds buildaroundNeeds) {

    private static final Predicate<SkillType> NOTHING_LOCKED = type -> false;

    public NpcBuildRequest {
        hullMods = hullMods == null ? NpcHullMods.NONE : hullMods;
        freedOp = freedOp == null ? NpcFreedOp.NONE : freedOp;
        lockedTypes = lockedTypes == null ? NOTHING_LOCKED : lockedTypes;
        focusSources = focusSources == null ? List.of() : List.copyOf(focusSources);
        grantedNodeIds = grantedNodeIds == null ? List.of() : List.copyOf(grantedNodeIds);
        weaponShare = weaponShare != null ? weaponShare : profile == null ? NpcWeaponShare.NONE : NpcWeaponShare.presenceOf(profile.weaponKinds());
        roleBias = roleBias == null ? Map.of() : Map.copyOf(roleBias);
        hullFrame = hullFrame != null ? hullFrame : NpcHullFrame.of(profile);
        fittedWeaponIds = fittedWeaponIds == null ? List.of() : List.copyOf(fittedWeaponIds);
        buildQuality = buildQuality == null ? NpcBuildQuality.FACTION : buildQuality;
        eliteModifiers = eliteModifiers == null ? NpcEliteModifiers.NONE : eliteModifiers;
        buildaroundNeeds = buildaroundNeeds == null ? NpcBuildaroundNeeds.NONE : buildaroundNeeds;
    }

    public NpcBuildRequest(ShipProfile profile, NpcTechLevel rootTech, NpcHullMods hullMods, NpcFreedOp freedOp,
                           int nodeCount, Predicate<SkillType> lockedTypes, String hullId,
                           List<Map<String, Float>> focusSources, List<String> grantedNodeIds) {
        this(profile, rootTech, hullMods, freedOp, nodeCount, lockedTypes, hullId, focusSources,
                grantedNodeIds, null, null, null, null, null, null, null, null, null, false, NpcBuildaroundNeeds.NONE);
    }

    public NpcBuildRequest withFleetBuild(NpcWeaponShare fittedWeaponShare, Map<String, Float> fleetRoleBias) {
        return new NpcBuildRequest(profile, rootTech, hullMods, freedOp, nodeCount, lockedTypes, hullId,
                focusSources, grantedNodeIds, fittedWeaponShare, fleetRoleBias, personality, hullFrame, fittedWeaponIds, buildQuality, fitRoleId, jobId, eliteModifiers, slotDecidesSafetyOverrides, buildaroundNeeds);
    }

    public NpcBuildRequest withPersonality(String personalityId) {
        return new NpcBuildRequest(profile, rootTech, hullMods, freedOp, nodeCount, lockedTypes, hullId,
                focusSources, grantedNodeIds, weaponShare, roleBias, personalityId, hullFrame, fittedWeaponIds, buildQuality, fitRoleId, jobId, eliteModifiers, slotDecidesSafetyOverrides, buildaroundNeeds);
    }

    public NpcBuildRequest withFittedWeapons(List<String> weaponIds, NpcBuildQuality fleetQuality) {
        return new NpcBuildRequest(profile, rootTech, hullMods, freedOp, nodeCount, lockedTypes, hullId,
                focusSources, grantedNodeIds, weaponShare, roleBias, personality, hullFrame, weaponIds, fleetQuality, fitRoleId, jobId, eliteModifiers, slotDecidesSafetyOverrides, buildaroundNeeds);
    }

    public NpcBuildRequest withShipFit(String shipFitRoleId, String shipJobId) {
        return new NpcBuildRequest(profile, rootTech, hullMods, freedOp, nodeCount, lockedTypes, hullId,
                focusSources, grantedNodeIds, weaponShare, roleBias, personality, hullFrame, fittedWeaponIds, buildQuality, shipFitRoleId, shipJobId, eliteModifiers, slotDecidesSafetyOverrides, buildaroundNeeds);
    }

    public NpcBuildRequest withMoreGrants(List<String> moreGrantedNodeIds) {
        if (moreGrantedNodeIds.isEmpty()) {
            return this;
        }
        List<String> allGranted = new ArrayList<>(grantedNodeIds);
        allGranted.addAll(moreGrantedNodeIds);
        return new NpcBuildRequest(profile, rootTech, hullMods, freedOp, nodeCount, lockedTypes, hullId,
                focusSources, allGranted, weaponShare, roleBias, personality, hullFrame, fittedWeaponIds, buildQuality, fitRoleId, jobId, eliteModifiers, slotDecidesSafetyOverrides, buildaroundNeeds);
    }

    public NpcBuildRequest withEliteModifiers(NpcEliteModifiers shipEliteModifiers) {
        return new NpcBuildRequest(profile, rootTech, hullMods, freedOp, nodeCount, lockedTypes, hullId,
                focusSources, grantedNodeIds, weaponShare, roleBias, personality, hullFrame, fittedWeaponIds, buildQuality, fitRoleId, jobId,
                shipEliteModifiers, slotDecidesSafetyOverrides, buildaroundNeeds);
    }

    public NpcBuildRequest withSlotDecidingSafetyOverrides() {
        return new NpcBuildRequest(profile, rootTech, hullMods, freedOp, nodeCount, lockedTypes, hullId,
                focusSources, grantedNodeIds, weaponShare, roleBias, personality, hullFrame, fittedWeaponIds, buildQuality, fitRoleId, jobId, eliteModifiers, true, buildaroundNeeds);
    }

    public NpcBuildRequest withHullFrame(NpcHullFrame fittedHullFrame) {
        return new NpcBuildRequest(profile, rootTech, hullMods, freedOp, nodeCount, lockedTypes, hullId,
                focusSources, grantedNodeIds, weaponShare, roleBias, personality, fittedHullFrame, fittedWeaponIds, buildQuality, fitRoleId, jobId, eliteModifiers, slotDecidesSafetyOverrides, buildaroundNeeds);
    }

    public NpcBuildRequest withBuildaroundNeeds(NpcBuildaroundNeeds slotBuildaroundNeeds) {
        return new NpcBuildRequest(profile, rootTech, hullMods, freedOp, nodeCount, lockedTypes, hullId,
                focusSources, grantedNodeIds, weaponShare, roleBias, personality, hullFrame, fittedWeaponIds, buildQuality, fitRoleId, jobId, eliteModifiers,
                slotDecidesSafetyOverrides, slotBuildaroundNeeds);
    }
}
