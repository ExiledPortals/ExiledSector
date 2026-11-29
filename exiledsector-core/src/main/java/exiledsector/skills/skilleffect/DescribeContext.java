package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.SkillTypeEffect;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class DescribeContext {

    public static final DescribeContext NONE = new DescribeContext(null, Map.of(), true);

    private final HullSize hullSize;
    private final Map<SkillEffect, Float> magnitudes;
    private final boolean showsReservations;

    private DescribeContext(HullSize hullSize, Map<SkillEffect, Float> magnitudes, boolean showsReservations) {
        this.hullSize = hullSize;
        this.magnitudes = magnitudes;
        this.showsReservations = showsReservations;
    }

    public static DescribeContext of(List<SkillTypeEffect> effects, HullSize hullSize) {
        Map<SkillEffect, Float> magnitudes = new HashMap<>();
        for (SkillTypeEffect effect : effects) {
            magnitudes.merge(effect.effect(), effect.magnitude(), Float::sum);
        }
        return new DescribeContext(hullSize, magnitudes, true);
    }

    public static DescribeContext withoutReservationsFor(HullSize hullSize) {
        return new DescribeContext(hullSize, Map.of(), false);
    }

    public DescribeContext withoutReservations() {
        return new DescribeContext(hullSize, magnitudes, false);
    }

    public boolean showsReservations() {
        return showsReservations;
    }

    public HullSize hullSize() {
        return hullSize;
    }

    public float magnitudeOf(SkillEffect effect) {
        return magnitudes.getOrDefault(effect, 0f);
    }

    public boolean showsInParentLine(SkillEffect effect) {
        for (SkillEffect parent : effect.refines()) {
            if (magnitudes.containsKey(parent)) {
                return true;
            }
        }
        return false;
    }
}
