package exiledsector.skills.npc.identity;

import exiledsector.GameSpecs;
import exiledsector.SpecTraits;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class NpcLayerBalance {

    public static final float STRONG_ARMOUR_SCORE = 1f;
    public static final float AVERAGE_SHIELD_SCORE = 1f;
    public static final float MINIMUM_SHIELD_SCORE = 0.6f;
    public static final float SPLIT_LAYER_SHARE = 0.5f;
    static final float FRONT_SHIELD_FULL_ARC = 180f;
    static final float OMNI_SHIELD_FULL_ARC = 360f;

    private static List<ShipHullSpecAPI> measuredHulls;
    private static Map<HullSize, Float> medianArmourBySize;
    private static Map<HullSize, Float> medianShieldEfficiencyBySize;

    private NpcLayerBalance() {
    }

    public static boolean balanced(String hullId) {
        ShipHullSpecAPI hullSpec = GameSpecs.hullOrNull(hullId);
        return hullSpec != null && balanced(hullSpec);
    }

    public static boolean balanced(ShipHullSpecAPI hullSpec) {
        float shieldScore = shieldScore(hullSpec);
        return armourScore(hullSpec) >= STRONG_ARMOUR_SCORE && shieldScore >= MINIMUM_SHIELD_SCORE && shieldScore <= AVERAGE_SHIELD_SCORE;
    }

    public static NpcDefenceLayer mainLayer(ShipHullSpecAPI hullSpec) {
        if (hullSpec.isPhase()) {
            return NpcDefenceLayer.PHASE;
        }
        return shielded(hullSpec) && shieldEfficiencyScore(hullSpec) >= armourScore(hullSpec) ? NpcDefenceLayer.SHIELD : NpcDefenceLayer.ARMOUR;
    }

    public static float armourScore(ShipHullSpecAPI hullSpec) {
        Float medianArmour = hullSpec == null ? null : medians().armour().get(hullSpec.getHullSize());
        return medianArmour == null || medianArmour <= 0f ? 0f : hullSpec.getArmorRating() / medianArmour;
    }

    public static float shieldScore(ShipHullSpecAPI hullSpec) {
        if (!shielded(hullSpec)) {
            return 0f;
        }
        ShipHullSpecAPI.ShieldSpecAPI shieldSpec = hullSpec.getShieldSpec();
        float fullArc = shieldSpec.getType() == ShieldType.OMNI ? OMNI_SHIELD_FULL_ARC : FRONT_SHIELD_FULL_ARC;
        return shieldEfficiencyScore(hullSpec) * Math.min(1f, shieldSpec.getArc() / fullArc);
    }

    private static float shieldEfficiencyScore(ShipHullSpecAPI hullSpec) {
        Float medianEfficiency = medians().shieldEfficiency().get(hullSpec.getHullSize());
        return medianEfficiency == null ? 0f : medianEfficiency / hullSpec.getShieldSpec().getFluxPerDamageAbsorbed();
    }

    private static boolean shielded(ShipHullSpecAPI hullSpec) {
        ShipHullSpecAPI.ShieldSpecAPI shieldSpec = hullSpec == null ? null : hullSpec.getShieldSpec();
        return shieldSpec != null && SpecTraits.hasShields(shieldSpec.getType())
                && shieldSpec.getFluxPerDamageAbsorbed() > 0f;
    }

    private record Medians(Map<HullSize, Float> armour, Map<HullSize, Float> shieldEfficiency) {
    }

    private static Medians medians() {
        SettingsAPI settings = Global.getSettings();
        List<ShipHullSpecAPI> hulls = settings == null ? null : settings.getAllShipHullSpecs();
        if (hulls == null) {
            return new Medians(Map.of(), Map.of());
        }
        if (hulls != measuredHulls) {
            measuredHulls = hulls;
            Map<HullSize, List<Float>> armourBySize = new EnumMap<>(HullSize.class);
            Map<HullSize, List<Float>> efficiencyBySize = new EnumMap<>(HullSize.class);
            for (ShipHullSpecAPI hull : hulls) {
                if (!counts(hull)) {
                    continue;
                }
                armourBySize.computeIfAbsent(hull.getHullSize(), size -> new ArrayList<>()).add(hull.getArmorRating());
                if (shielded(hull)) {
                    efficiencyBySize.computeIfAbsent(hull.getHullSize(), size -> new ArrayList<>()).add(hull.getShieldSpec().getFluxPerDamageAbsorbed());
                }
            }
            medianArmourBySize = mediansOf(armourBySize);
            medianShieldEfficiencyBySize = mediansOf(efficiencyBySize);
        }
        return new Medians(medianArmourBySize, medianShieldEfficiencyBySize);
    }

    private static boolean counts(ShipHullSpecAPI hull) {
        HullSize size = hull == null ? null : hull.getHullSize();
        return size != null && size != HullSize.FIGHTER && size != HullSize.DEFAULT && !hull.isDHull()
                && (hull.getHints() == null || !hull.getHints().contains(ShipTypeHints.STATION));
    }

    private static Map<HullSize, Float> mediansOf(Map<HullSize, List<Float>> valuesBySize) {
        Map<HullSize, Float> medianBySize = new EnumMap<>(HullSize.class);
        valuesBySize.forEach((size, values) -> {
            Collections.sort(values);
            int middle = values.size() / 2;
            medianBySize.put(size, values.size() % 2 == 1 ? values.get(middle) : (values.get(middle - 1) + values.get(middle)) / 2f);
        });
        return medianBySize;
    }
}
