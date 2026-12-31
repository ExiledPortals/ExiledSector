package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import exiledsector.skills.npc.build.NpcBuildaroundNeeds;
import exiledsector.skills.npc.faction.NpcTechLevel;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.ship.NpcRoleFact;
import exiledsector.skills.npc.weapon.NpcSlotArmament;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

public record NpcSlotBuild(NpcPlanSlot slot, NpcShipBuild shipBuild, NpcBuildaround buildaround) {

    public NpcSlotBuild {
        buildaround = buildaround == null ? NpcBuildaround.NONE : buildaround;
    }

    public String slotId() {
        return slot.id();
    }

    public String buildId() {
        return shipBuild.id();
    }

    public String buildaroundId() {
        return buildaround.id();
    }

    public boolean hasBuildaround() {
        return !buildaround.isNone();
    }

    public List<String> requiredTypeIds(ShipHullSpecAPI hullSpec) {
        return NpcHullNodes.requiredTypeIds(buildaround, hullSpec);
    }

    public boolean requires(String typeId, ShipHullSpecAPI hullSpec) {
        return buildaround.nodeTypeIds().contains(typeId) && requiredTypeIds(hullSpec).contains(typeId);
    }

    public NpcBuildaroundNeeds rollNeeds(ShipHullSpecAPI hullSpec, Predicate<NpcRoleFact> shipHolds, Random random) {
        return hasBuildaround() ? NpcHullNodes.roll(buildaround, hullSpec, shipHolds, random) : NpcBuildaroundNeeds.NONE;
    }

    public NpcTechLevel rootTech(ShipHullSpecAPI hullSpec) {
        return buildaround.rootTech(hullSpec);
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
        return summed(summed(shipBuild.treeFocus(), slot.treeFocus()), buildaround.treeFocus());
    }

    public Map<String, Float> officerSkills() {
        return summed(shipBuild.officerSkills(), slot.officerSkills());
    }

    public NpcSlotArmament armament() {
        NpcPlanRange range = shipBuild.range();
        return new NpcSlotArmament(shipBuild.groups(), shipBuild.pressureGroups(), shipBuild.finisherGroups(), range.minAnchor(), range.maxAnchor(),
                buildaround.weaponRules());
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
