package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.i18n.StyledText;
import exiledsector.skills.HullSizeTable;

public final class MaxCrewSteps {

    public static final HullSizeTable CREW_PER_STEP = new HullSizeTable(0f, 3f, 8f, 20f, 55f, 0f);
    public static final int MAX_STEPS = 20;

    private MaxCrewSteps() {
    }

    public static int of(MutableShipStatsAPI stats) {
        ShipVariantAPI variant = stats.getVariant();
        if (variant == null || variant.getHullSpec() == null) return 0;
        return steps(effectiveMaxCrew(stats), variant.getHullSize());
    }

    public static float effectiveMaxCrew(MutableShipStatsAPI stats) {
        ShipVariantAPI variant = stats.getVariant();
        if (variant == null || variant.getHullSpec() == null) return 0f;
        return (int) stats.getMaxCrewMod().computeEffective(variant.getHullSpec().getMaxCrew());
    }

    public static int steps(float maxCrew, HullSize hullSize) {
        float crewPerStep = CREW_PER_STEP.of(hullSize);
        if (crewPerStep <= 0f || maxCrew <= 0f) return 0;
        return Math.min(MAX_STEPS, (int) Math.floor(Math.floor(maxCrew) / crewPerStep));
    }

    public static StyledText describe(SkillEffect effect, float magnitude) {
        return CREW_PER_STEP.withShipSizeArgs(EffectText.msg(effect)).arg("value", magnitude).arg("max", magnitude * MAX_STEPS).styled();
    }
}
