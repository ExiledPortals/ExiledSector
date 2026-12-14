package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.loading.WeaponSpecAPI;

record NpcFluxCosts(float ballistic, float energy, float missile, float beam) {

    static final NpcFluxCosts UNCHANGED = new NpcFluxCosts(1f, 1f, 1f, 1f);

    static NpcFluxCosts of(MutableShipStatsAPI stats) {
        return new NpcFluxCosts(effective(stats.getBallisticWeaponFluxCostMod()), effective(stats.getEnergyWeaponFluxCostMod()),
                effective(stats.getMissileWeaponFluxCostMod()), effective(stats.getBeamWeaponFluxCostMult()));
    }

    float multiplierFor(WeaponSpecAPI weapon) {
        float multiplier = weapon.getType() == null ? 1f : switch (weapon.getType()) {
            case BALLISTIC -> ballistic;
            case ENERGY -> energy;
            case MISSILE -> missile;
            default -> 1f;
        };
        if (weapon.isBeam()) {
            multiplier *= beam;
        }
        return Math.max(0f, multiplier);
    }

    NpcFluxCosts times(NpcFluxCosts other) {
        return new NpcFluxCosts(ballistic * other.ballistic, energy * other.energy, missile * other.missile, beam * other.beam);
    }

    NpcFluxCosts relativeTo(NpcFluxCosts before) {
        return new NpcFluxCosts(ratio(ballistic, before.ballistic), ratio(energy, before.energy), ratio(missile, before.missile),
                ratio(beam, before.beam));
    }

    static float ratio(float after, float before) {
        return before > 0f && after >= 0f ? after / before : 1f;
    }

    private static float effective(StatBonus costModifier) {
        return costModifier == null ? 1f : costModifier.computeEffective(1f);
    }

    private static float effective(MutableStat costMultiplier) {
        return costMultiplier == null ? 1f : costMultiplier.getModifiedValue();
    }
}
