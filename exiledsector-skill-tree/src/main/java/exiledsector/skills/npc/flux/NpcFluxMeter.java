package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.DerivedWeaponStatsAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;

import java.util.Set;

final class NpcFluxMeter {

    static final String VENTS_MOD_ID = "flux_vents";
    static final String DISSIPATION_PER_VENT_SETTING = "dissipationPerVent";

    private final MutableStat dissipation;
    private final float dissipationPerVent;
    private final float dissipationMult;
    private final NpcFluxCosts costs;

    NpcFluxMeter(MutableStat treelessDissipation, float dissipationPerVent, float dissipationMult, NpcFluxCosts costs) {
        this.dissipation = treelessDissipation.createCopy();
        this.dissipationPerVent = dissipationPerVent;
        this.dissipationMult = Math.max(0f, dissipationMult);
        this.costs = costs;
    }

    static NpcFluxMeter of(NpcFluxBaseline baseline, NpcFluxImprint imprint, float dissipationPerVent) {
        return new NpcFluxMeter(baseline.dissipation(), dissipationPerVent, imprint.dissipationMult(), baseline.costs().times(imprint.costMults()));
    }

    float dissipationWith(int vents) {
        dissipation.modifyFlat(VENTS_MOD_ID, vents * dissipationPerVent);
        return dissipation.getModifiedValue() * dissipationMult;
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
