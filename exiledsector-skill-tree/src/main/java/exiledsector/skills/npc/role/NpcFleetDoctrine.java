package exiledsector.skills.npc.role;

import exiledsector.data.WeightedPick;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.TagWeights;
import exiledsector.skills.tags.ThemeTags;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public record NpcFleetDoctrine(String doctrineRoleId) {

    public static final NpcFleetDoctrine NONE = new NpcFleetDoctrine(null);
    static final float FLAGSHIP_DOCTRINE_BIAS = 4f;
    static final float ESCORT_DOCTRINE_BIAS = 2f;
    static final float COMPLEMENT_BIAS = 3f;
    static final float COMPLEMENT_CHANCE = 0.25f;
    static final float COMMANDER_INTENT_BIAS = 1.5f;
    static final String SUPPORT_ROLE_ID = "support";
    private static final float UNBIASED = 1f;

    public static NpcFleetDoctrine roll(ShipProfile flagshipProfile, NpcWeaponShare flagshipWeapons, List<Map<String, Float>> fleetFocus,
                                        String commanderIntent, Random random) {
        return roll(flagshipProfile, flagshipWeapons, fleetFocus, commanderIntent, Map.of(), random);
    }

    public static NpcFleetDoctrine roll(ShipProfile flagshipProfile, NpcWeaponShare flagshipWeapons, List<Map<String, Float>> fleetFocus,
                                        String commanderIntent, Map<String, Float> themeRoleWeights, Random random) {
        TagWeights fleetWeights = TagWeights.of(fleetFocus);
        List<String> intentRoleIds = commanderIntent == null ? List.of() : NpcRoles.rolesForIntent(commanderIntent);
        Map<NpcRole, Float> weightByRole = new LinkedHashMap<>();
        for (NpcRole role : NpcRoles.all()) {
            float fit = flagshipProfile == null ? UNBIASED : role.fitFor(flagshipProfile, flagshipWeapons);
            Set<String> expandedFocus = new HashSet<>(ThemeTags.allWithAncestors(role.focusKeys()));
            float intentBias = intentRoleIds.contains(role.id()) ? COMMANDER_INTENT_BIAS : UNBIASED;
            float themeLean = themeRoleWeights.getOrDefault(role.id(), UNBIASED);
            weightByRole.put(role, fit * fleetWeights.multiplier(expandedFocus) * intentBias * themeLean);
        }
        NpcRole doctrine = WeightedPick.pick(weightByRole, random);
        return doctrine == null ? NONE : new NpcFleetDoctrine(doctrine.id());
    }

    public Map<String, Float> roleBiasFor(boolean flagship, Random random) {
        NpcRole doctrine = doctrineRoleId == null ? null : NpcRoles.byId(doctrineRoleId);
        if (doctrine == null) {
            return Map.of();
        }
        if (flagship) {
            return Map.of(doctrine.id(), FLAGSHIP_DOCTRINE_BIAS);
        }
        if (random.nextFloat() >= COMPLEMENT_CHANCE) {
            return Map.of(doctrine.id(), ESCORT_DOCTRINE_BIAS);
        }
        Map<String, Float> complementBias = new LinkedHashMap<>();
        for (String complementRoleId : doctrine.complementRoleIds()) {
            complementBias.put(complementRoleId, COMPLEMENT_BIAS);
        }
        if (!doctrine.id().equals(SUPPORT_ROLE_ID)) {
            complementBias.put(SUPPORT_ROLE_ID, COMPLEMENT_BIAS);
        }
        return complementBias;
    }
}
