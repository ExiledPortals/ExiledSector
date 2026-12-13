package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.loading.WeaponSpecAPI;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.Set;

public final class NpcSymmetry {

    static final float ASYMMETRIC_SHIP_CHANCE = 0.05f;
    private static final Set<String> ASYMMETRIC_FACTION_IDS = Set.of(Factions.PIRATES, Factions.LUDDIC_PATH);
    private static final Set<String> ASYMMETRIC_FLEET_TYPES = Set.of(FleetTypes.SCAVENGER_SMALL, FleetTypes.SCAVENGER_MEDIUM,
            FleetTypes.SCAVENGER_LARGE);

    private NpcSymmetry() {
    }

    public static boolean fleetAllowsAsymmetry(String factionId, String fleetType) {
        return factionId != null && ASYMMETRIC_FACTION_IDS.contains(factionId) || fleetType != null && ASYMMETRIC_FLEET_TYPES.contains(fleetType);
    }

    public static boolean shipIsAsymmetric(boolean fleetAllowsAsymmetry, Random random) {
        return fleetAllowsAsymmetry || random.nextFloat() < ASYMMETRIC_SHIP_CHANCE;
    }

    public static void mirrorShip(ShipVariantAPI fitted, ShipVariantAPI template, boolean asymmetric, NpcOrdnance ordnance) {
        if (fitted == null || template == null || asymmetric) {
            return;
        }
        mirrorFittedPairs(fitted, template, NpcSlotPairs.of(template.getHullSpec()), ordnance);
        for (String moduleSlotId : template.getStationModules().keySet()) {
            ShipVariantAPI moduleTemplate = template.getModuleVariant(moduleSlotId);
            if (moduleTemplate != null) {
                mirrorFittedPairs(fitted.getModuleVariant(moduleSlotId), moduleTemplate, NpcSlotPairs.of(moduleTemplate.getHullSpec()), ordnance);
            }
        }
    }

    public static void mirrorFittedPairs(ShipVariantAPI fitted, ShipVariantAPI template, NpcSlotPairs pairs, NpcOrdnance ordnance) {
        if (fitted == null) {
            return;
        }
        boolean refitted = false;
        for (NpcSlotPairs.Pair pair : pairs.pairs()) {
            String templateWeaponId = mirroredTemplateWeapon(template, pair);
            if (templateWeaponId != null && mirrorPair(fitted, pair, templateWeaponId, ordnance)) {
                refitted = true;
            }
        }
        if (refitted) {
            ordnance.spendSpareOnFlux(fitted);
        }
    }

    private static String mirroredTemplateWeapon(ShipVariantAPI template, NpcSlotPairs.Pair pair) {
        String firstWeaponId = template.getWeaponId(pair.firstSlotId());
        return firstWeaponId != null && firstWeaponId.equals(template.getWeaponId(pair.secondSlotId())) ? firstWeaponId : null;
    }

    private static boolean mirrorPair(ShipVariantAPI fitted, NpcSlotPairs.Pair pair, String templateWeaponId, NpcOrdnance ordnance) {
        WeaponSpecAPI firstWeapon = fitted.getWeaponSpec(pair.firstSlotId());
        WeaponSpecAPI secondWeapon = fitted.getWeaponSpec(pair.secondSlotId());
        if (firstWeapon == null || secondWeapon == null || firstWeapon.getWeaponId().equals(secondWeapon.getWeaponId())) {
            return false;
        }
        float spare = ordnance.spareOrdnance(fitted);
        for (WeaponSpecAPI candidate : preferenceOrder(firstWeapon, secondWeapon, templateWeaponId, fitted, ordnance)) {
            boolean firstKept = candidate == firstWeapon;
            WeaponSpecAPI replaced = firstKept ? secondWeapon : firstWeapon;
            if (ordnance.weaponCost(candidate, fitted) - ordnance.weaponCost(replaced, fitted) <= spare) {
                String replacedSlotId = firstKept ? pair.secondSlotId() : pair.firstSlotId();
                fitted.clearSlot(replacedSlotId);
                fitted.addWeapon(replacedSlotId, candidate.getWeaponId());
                return true;
            }
        }
        return false;
    }

    private static List<WeaponSpecAPI> preferenceOrder(WeaponSpecAPI firstWeapon, WeaponSpecAPI secondWeapon, String templateWeaponId,
                                                       ShipVariantAPI fitted, NpcOrdnance ordnance) {
        List<WeaponSpecAPI> candidates = new ArrayList<>(List.of(firstWeapon, secondWeapon));
        candidates.sort(Comparator.comparing((WeaponSpecAPI weapon) -> !weapon.getWeaponId().equals(templateWeaponId))
                .thenComparing(weapon -> -ordnance.weaponCost(weapon, fitted)));
        return candidates;
    }
}
