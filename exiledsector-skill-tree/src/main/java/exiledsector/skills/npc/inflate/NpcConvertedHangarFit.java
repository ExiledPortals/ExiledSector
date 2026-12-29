package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.GameSpecs;
import exiledsector.skills.npc.identity.NpcConvertedHangar;

import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

final class NpcConvertedHangarFit {

    private NpcConvertedHangarFit() {
    }

    static boolean install(ShipVariantAPI variant, List<FighterWingSpecAPI> fleetWings, List<FighterWingSpecAPI> knownWings, Random random) {
        FighterWingSpecAPI wing = pickWing(fleetWings, knownWings, variant.getHullSpec().getHullSize(), random);
        if (wing == null) {
            return false;
        }
        variant.addMod(HullMods.CONVERTED_HANGAR);
        variant.setWingId(NpcConvertedHangar.convertedBayIndex(variant), wing.getId());
        variant.addTag(NpcConvertedHangar.VARIANT_TAG);
        return true;
    }

    static FighterWingSpecAPI pickWing(List<FighterWingSpecAPI> fleetWings, List<FighterWingSpecAPI> knownWings, HullSize hullSize,
                                       Random random) {
        List<FighterWingSpecAPI> wanted = fleetWings.isEmpty() ? knownWings : fleetWings;
        if (wanted.isEmpty()) {
            return null;
        }
        FighterWingSpecAPI wantedWing = wanted.get(random.nextInt(wanted.size()));
        if (NpcConvertedHangar.withinWingCap(wantedWing, hullSize)) {
            return wantedWing;
        }
        FighterWingSpecAPI sameRole = dearestWithinCap(knownWings, hullSize, wing -> wing.getRole() == wantedWing.getRole());
        return sameRole != null ? sameRole : dearestWithinCap(knownWings, hullSize, wing -> true);
    }

    private static FighterWingSpecAPI dearestWithinCap(List<FighterWingSpecAPI> knownWings, HullSize hullSize, Predicate<FighterWingSpecAPI> wanted) {
        return knownWings.stream().filter(wing -> NpcConvertedHangar.withinWingCap(wing, hullSize) && wanted.test(wing))
                .max(Comparator.comparingDouble(NpcConvertedHangar::wingCost).thenComparing(FighterWingSpecAPI::getId, Comparator.reverseOrder()))
                .orElse(null);
    }

    static void settleRequired(ShipVariantAPI variant, List<FighterWingSpecAPI> knownWings, Random random) {
        FighterWingSpecAPI fittedWing = GameSpecs.wingOrNull(variant.getWingId(NpcConvertedHangar.convertedBayIndex(variant)));
        boolean wingFits = NpcConvertedHangar.withinWingCap(fittedWing, variant.getHullSpec().getHullSize());
        if (variant.hasHullMod(HullMods.CONVERTED_HANGAR) && wingFits) {
            return;
        }
        if (!install(variant, fittedWing == null ? List.of() : List.of(fittedWing), knownWings, random)) {
            settle(variant);
        }
    }

    static void settle(ShipVariantAPI variant) {
        if (!NpcConvertedHangar.carries(variant)) {
            return;
        }
        int bayIndex = NpcConvertedHangar.convertedBayIndex(variant);
        FighterWingSpecAPI wing = GameSpecs.wingOrNull(variant.getWingId(bayIndex));
        if (variant.hasHullMod(HullMods.CONVERTED_HANGAR) && NpcConvertedHangar.withinWingCap(wing, variant.getHullSpec().getHullSize())) {
            return;
        }
        variant.setWingId(bayIndex, null);
        variant.removeMod(HullMods.CONVERTED_HANGAR);
        variant.removeTag(NpcConvertedHangar.VARIANT_TAG);
    }
}
