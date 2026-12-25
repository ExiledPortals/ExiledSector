package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.data.WeightedPick;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.ToDoubleFunction;

public final class NpcWingSplashes {

    static final float COST_BAND = 0.5f;
    static final float SMALLEST_COST_SCALE = 4f;
    static final float CLOSENESS_AT_BAND_EDGE = 0.25f;

    public record WingToSplash(FighterWingSpecAPI fitted, float fittedCost, boolean automatedShip) {
    }

    public record Weighted(FighterWingSpecAPI wing, float weight) {
    }

    private NpcWingSplashes() {
    }

    public static List<Weighted> candidatesFor(WingToSplash target, List<FighterWingSpecAPI> candidates, int maxTier,
                                               ToDoubleFunction<FighterWingSpecAPI> costOf) {
        FighterWingSpecAPI fitted = target.fitted();
        if (fitted == null || fitted.getRole() == null) {
            return List.of();
        }
        float costScale = Math.max(SMALLEST_COST_SCALE, target.fittedCost());
        List<Weighted> matching = new ArrayList<>();
        for (FighterWingSpecAPI wing : candidates) {
            if (wing.getTier() > maxTier || wing.getRole() != fitted.getRole() || wing.getId().equals(fitted.getId())
                    || !NpcAutomatedWings.fitsShip(wing, target.automatedShip())) {
                continue;
            }
            float costGap = Math.abs((float) costOf.applyAsDouble(wing) - target.fittedCost()) / costScale;
            if (costGap <= COST_BAND) {
                matching.add(new Weighted(wing, 1f - (1f - CLOSENESS_AT_BAND_EDGE) * costGap / COST_BAND));
            }
        }
        return matching;
    }

    public static FighterWingSpecAPI pick(List<Weighted> weighted, Random random) {
        Weighted picked = WeightedPick.pick(weighted, Weighted::weight, random);
        return picked == null ? null : picked.wing();
    }
}
