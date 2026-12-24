package exiledsector.skills.npc.officer;

import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.identity.NpcRangeBand;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.ship.NpcRoleFact;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record NpcOfficerBuild(Set<NpcWeaponFamily> focusFamilies, Set<NpcDefenceLayer> layers, NpcRangeBand band, boolean safetyOverrides,
                              NpcRole role, String jobId, boolean shieldOrPhase, Map<String, Float> fleetSkillWeights,
                              List<String> factionSkillIds, List<String> requiredSkillIds) {

    public NpcOfficerBuild {
        focusFamilies = focusFamilies.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(focusFamilies));
        layers = layers.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(layers));
        fleetSkillWeights = Map.copyOf(fleetSkillWeights);
        factionSkillIds = List.copyOf(factionSkillIds);
        requiredSkillIds = requiredSkillIds == null ? List.of() : List.copyOf(requiredSkillIds);
    }

    public NpcOfficerBuild(Set<NpcWeaponFamily> focusFamilies, Set<NpcDefenceLayer> layers, NpcRangeBand band, boolean safetyOverrides,
                           NpcRole role, String jobId, boolean shieldOrPhase, Map<String, Float> fleetSkillWeights, List<String> factionSkillIds) {
        this(focusFamilies, layers, band, safetyOverrides, role, jobId, shieldOrPhase, fleetSkillWeights, factionSkillIds, List.of());
    }

    public static NpcOfficerBuild of(NpcOfficerFit fit, NpcRole role, String jobId, ShipProfile profile, Map<String, Float> fleetSkillWeights,
                                     List<String> factionSkillIds, List<String> requiredSkillIds) {
        boolean shieldOrPhase = NpcRoleFact.SHIELD.valueFor(profile, NpcWeaponShare.NONE) > 0f
                || NpcRoleFact.PHASE.valueFor(profile, NpcWeaponShare.NONE) > 0f;
        return new NpcOfficerBuild(fit.focusFamilies(), fit.layers(), fit.band(), fit.safetyOverrides(), role, jobId,
                shieldOrPhase, fleetSkillWeights, factionSkillIds, requiredSkillIds);
    }

    boolean focuses(NpcWeaponFamily family) {
        return focusFamilies.contains(family);
    }

    boolean longRangeRole() {
        return band == NpcRangeBand.LONG && role != null
                && role.focus().getOrDefault(NpcRangeBand.LONG.npcTag(), 0f) > role.focus().getOrDefault(NpcRangeBand.CLOSE.npcTag(), 0f);
    }
}
