package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.DerivedWeaponStatsAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;

import java.util.Set;

final class NpcFluxMeter {

    static final String VENTS_MOD_ID = "flux_vents";
    static final String DISSIPATION_PER_VENT_SETTING = "dissipationPerVent";
    static final String CAPACITORS_MOD_ID = "flux_capacitors";
    static final String FLUX_PER_CAPACITOR_SETTING = "fluxPerCapacitor";

    private final MutableStat dissipation;
    private final float dissipationPerVent;
    private final float dissipationMult;
    private final NpcFluxCosts costs;
    private final MutableStat capacity;
    private final float capacityPerCapacitor;

    NpcFluxMeter(MutableStat treelessDissipation, float dissipationPerVent, float dissipationMult, NpcFluxCosts costs) {
        this(treelessDissipation, dissipationPerVent, dissipationMult, costs, new MutableStat(0f), 0f);
    }

    NpcFluxMeter(MutableStat treelessDissipation, float dissipationPerVent, float dissipationMult, NpcFluxCosts costs, MutableStat treelessCapacity,
                 float capacityPerCapacitor) {
        this.dissipation = treelessDissipation.createCopy();
        this.dissipationPerVent = dissipationPerVent;
        this.dissipationMult = Math.max(0f, dissipationMult);
        this.costs = costs;
        this.capacity = treelessCapacity.createCopy();
        this.capacityPerCapacitor = capacityPerCapacitor;
    }

    static NpcFluxMeter of(NpcFluxBaseline baseline, NpcFluxImprint imprint, float dissipationPerVent, float capacityPerCapacitor) {
        return new NpcFluxMeter(baseline.dissipation(), dissipationPerVent, imprint.dissipationMult(), baseline.costs().times(imprint.costMults()),
                baseline.capacity(), capacityPerCapacitor);
    }

    float dissipationWith(int vents) {
        dissipation.modifyFlat(VENTS_MOD_ID, vents * dissipationPerVent);
        return dissipation.getModifiedValue() * dissipationMult;
    }

    float capacityWith(int capacitors) {
        capacity.modifyFlat(CAPACITORS_MOD_ID, capacitors * capacityPerCapacitor);
        return capacity.getModifiedValue();
    }

    float fluxPerSecond(WeaponSpecAPI weapon) {
        DerivedWeaponStatsAPI derived = weapon == null || isPointDefense(weapon) ? null : weapon.getDerivedStats();
        if (derived == null) {
            return 0f;
        }
        return Math.max(0f, derived.getSustainedFluxPerSecond()) * costs.multiplierFor(weapon);
    }

    static boolean isPointDefense(WeaponSpecAPI weapon) {
        Set<AIHints> hints = weapon.getAIHints();
        return hints != null && (hints.contains(AIHints.PD) || hints.contains(AIHints.PD_ONLY));
    }
}
