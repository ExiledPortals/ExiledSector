package exiledsector.skills.npc.weapon;

import exiledsector.skills.npc.identity.NpcWeaponFamily;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

record NpcWeaponOverride(NpcWeaponFamily family, Map<NpcWeaponAxis, Float> scoreByAxis, Float shieldSpike) {

    NpcWeaponOverride {
        scoreByAxis = scoreByAxis == null || scoreByAxis.isEmpty() ? Map.of() : Collections.unmodifiableMap(new EnumMap<>(scoreByAxis));
    }

    boolean isEmpty() {
        return family == null && scoreByAxis.isEmpty() && shieldSpike == null;
    }

    NpcWeaponFamily familyOr(NpcWeaponFamily computedFamily) {
        return family == null ? computedFamily : family;
    }

    float shieldSpikeOr(float computedShieldSpike) {
        return shieldSpike == null ? computedShieldSpike : shieldSpike;
    }

    NpcRoleProfile applyTo(NpcRoleProfile computedScores) {
        if (scoreByAxis.isEmpty()) {
            return computedScores;
        }
        Map<NpcWeaponAxis, Float> scores = new EnumMap<>(NpcWeaponAxis.class);
        for (NpcWeaponAxis axis : NpcWeaponAxis.values()) {
            scores.put(axis, scoreByAxis.getOrDefault(axis, computedScores.score(axis)));
        }
        return new NpcRoleProfile(scores);
    }
}
