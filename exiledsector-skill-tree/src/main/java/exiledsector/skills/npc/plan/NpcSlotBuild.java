package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.weapon.NpcSlotArmament;
import exiledsector.skills.npc.weapon.NpcWeaponRules;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record NpcSlotBuild(NpcPlanSlot slot, NpcShipBuild shipBuild) {

    public String slotId() {
        return slot.id();
    }

    public String buildId() {
        return shipBuild.id();
    }

    public NpcBuildaround buildaround() {
        return slot.buildaround();
    }

    public List<String> requiredTypeIds(ShipHullSpecAPI hullSpec) {
        return slot.buildaround() == null ? List.of() : NpcBuildaroundFit.requiredTypeIds(slot.buildaround(), hullSpec);
    }

    public boolean requires(String typeId, ShipHullSpecAPI hullSpec) {
        return slot.buildaround() != null && slot.buildaround().nodeTypeIds().contains(typeId) && requiredTypeIds(hullSpec).contains(typeId);
    }

    public List<String> integratedTypeIds(ShipHullSpecAPI hullSpec) {
        return slot.buildaround() == null ? List.of() : NpcBuildaroundFit.integratedTypeIds(slot.buildaround(), hullSpec);
    }

    public List<String> requiredWingIds() {
        return slot.buildaround() == null ? List.of() : slot.buildaround().wingIds();
    }

    public String personalityId() {
        return slot.buildaround() == null ? null : slot.buildaround().personalityId();
    }

    public NpcWeaponRules weaponRules() {
        return slot.buildaround() == null ? NpcWeaponRules.NONE : slot.buildaround().weaponRules();
    }

    public Map<String, Float> weaponLean() {
        return slot.buildaround() == null ? Map.of() : slot.buildaround().weaponLean();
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
        Map<String, Float> buildaroundFocus = slot.buildaround() == null ? Map.of() : slot.buildaround().treeFocus();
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
