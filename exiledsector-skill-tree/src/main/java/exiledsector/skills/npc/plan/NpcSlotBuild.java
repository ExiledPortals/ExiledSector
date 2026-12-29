package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.ship.NpcRoleFact;
import exiledsector.skills.npc.weapon.NpcSlotArmament;
import exiledsector.skills.npc.weapon.NpcWeaponRules;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

public record NpcSlotBuild(NpcPlanSlot slot, NpcShipBuild shipBuild, NpcBuildaround buildaround) {

    public String slotId() {
        return slot.id();
    }

    public String buildId() {
        return shipBuild.id();
    }

    public String buildaroundId() {
        return buildaround == null ? null : buildaround.id();
    }

    public List<String> requiredTypeIds(ShipHullSpecAPI hullSpec) {
        return buildaround == null ? List.of() : NpcBuildaroundFit.requiredTypeIds(buildaround, hullSpec);
    }

    public List<String> rolledTypeIds(ShipHullSpecAPI hullSpec, Predicate<NpcRoleFact> shipHolds, Random random) {
        List<String> typeIds = new ArrayList<>(requiredTypeIds(hullSpec));
        if (buildaround != null) {
            for (NpcRequiredNode node : NpcBuildaroundFit.sometimesNodes(buildaround, hullSpec)) {
                if (random.nextFloat() < node.chance()) {
                    typeIds.add(node.typeId());
                }
            }
            for (NpcRequiredNode node : NpcBuildaroundFit.conditionalNodes(buildaround, hullSpec)) {
                if (node.takenBy(shipHolds) && (!node.sometimes() || random.nextFloat() < node.chance())) {
                    typeIds.add(node.typeId());
                }
            }
        }
        return typeIds;
    }

    public List<String> rolledOptionalTypeIds(ShipHullSpecAPI hullSpec, Predicate<NpcRoleFact> shipHolds, Random random) {
        List<String> typeIds = new ArrayList<>();
        if (buildaround != null) {
            for (NpcRequiredNode node : NpcBuildaroundFit.optionalNodes(buildaround, hullSpec)) {
                if (node.takenBy(shipHolds) && (!node.sometimes() || random.nextFloat() < node.chance())) {
                    typeIds.add(node.typeId());
                }
            }
        }
        return typeIds;
    }

    public int dModCount() {
        return buildaround == null ? NpcBuildaround.ANY_D_MODS : buildaround.dModCount();
    }

    public WingRole wingRole() {
        return buildaround == null ? null : buildaround.wingRole();
    }

    public boolean requires(String typeId, ShipHullSpecAPI hullSpec) {
        return buildaround != null && buildaround.nodeTypeIds().contains(typeId) && requiredTypeIds(hullSpec).contains(typeId);
    }

    public Map<String, List<String>> alternativeTypeIdsByTypeId(ShipHullSpecAPI hullSpec) {
        return buildaround == null ? Map.of() : NpcBuildaroundFit.alternativeTypeIdsByTypeId(buildaround, hullSpec);
    }

    public String rootDesignType(ShipHullSpecAPI hullSpec) {
        return NpcBuildaroundFit.rootDesignType(buildaround, hullSpec);
    }

    public List<String> integratedTypeIds(ShipHullSpecAPI hullSpec) {
        return buildaround == null ? List.of() : NpcBuildaroundFit.integratedTypeIds(buildaround, hullSpec);
    }

    public NpcDefenceLayer followedLayer(ShipHullSpecAPI hullSpec) {
        return buildaround == null ? null : NpcBuildaroundFit.followedLayer(buildaround, hullSpec);
    }

    public List<String> officerSkillIds() {
        return buildaround == null ? List.of() : buildaround.officerSkillIds();
    }

    public String affinityTag() {
        return buildaround == null ? null : buildaround.affinityTag();
    }

    public List<String> requiredWingIds() {
        return buildaround == null ? List.of() : buildaround.wingIds();
    }

    public String everyBayWingId() {
        return buildaround == null ? null : buildaround.everyBayWingId();
    }

    public String personalityId() {
        return buildaround == null ? null : buildaround.personalityId();
    }

    public NpcWeaponRules weaponRules() {
        return buildaround == null ? NpcWeaponRules.NONE : buildaround.weaponRules();
    }

    public Map<String, Float> weaponLean() {
        return buildaround == null ? Map.of() : buildaround.weaponLean();
    }

    public NpcWeaponFamily mainGroup() {
        return shipBuild.mainGroup();
    }

    public Set<NpcWeaponFamily> complementGroups() {
        return shipBuild.complementGroups();
    }

    public Set<NpcWeaponFamily> spikeGroups() {
        return shipBuild.spikeGroups();
    }

    public String roleId() {
        return shipBuild.roleId();
    }

    public String jobId() {
        return shipBuild.jobId();
    }

    public Set<NpcWeaponFamily> focusFamilies(NpcBuildIdentity weaponFocus) {
        return shipBuild.focusFamilies(weaponFocus);
    }

    public Map<String, Float> treeFocus() {
        Map<String, Float> buildaroundFocus = buildaround == null ? Map.of() : buildaround.treeFocus();
        return summed(summed(shipBuild.treeFocus(), slot.treeFocus()), buildaroundFocus);
    }

    public Map<String, Float> officerSkills() {
        return summed(shipBuild.officerSkills(), slot.officerSkills());
    }

    public NpcSlotArmament armament() {
        NpcPlanRange range = shipBuild.range();
        return new NpcSlotArmament(shipBuild.groups(), shipBuild.pressureGroups(), shipBuild.finisherGroups(), range.minAnchor(), range.maxAnchor(),
                weaponRules());
    }

    private static Map<String, Float> summed(Map<String, Float> buildWeights, Map<String, Float> slotWeights) {
        if (slotWeights.isEmpty()) {
            return buildWeights;
        }
        Map<String, Float> summedWeights = new LinkedHashMap<>(buildWeights);
        slotWeights.forEach((key, weight) -> summedWeights.merge(key, weight, Float::sum));
        return Map.copyOf(summedWeights);
    }
}
