package exiledsector.skills.npc.weapon;

import exiledsector.ExiledSector;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import org.apache.log4j.Logger;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class NpcFighterOnlyWeapons {

    private static final Logger LOG = Logger.getLogger(NpcFighterOnlyWeapons.class);

    private NpcFighterOnlyWeapons() {
    }

    public static Set<String> of(SettingsAPI settings) {
        Set<String> wingVariantIds = new HashSet<>();
        Set<String> wingWeaponIds = new HashSet<>();
        for (FighterWingSpecAPI wingSpec : orEmpty(settings.getAllFighterWingSpecs())) {
            try {
                wingVariantIds.add(wingSpec.getVariantId());
                addFittedWeapons(wingSpec.getVariant(), wingWeaponIds);
            } catch (RuntimeException e) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Skipping fighter wing " + wingSpec.getId() + " when finding fighter-only weapons", e);
            }
        }
        if (wingWeaponIds.isEmpty()) {
            return Set.of();
        }
        Set<String> shipWeaponIds = new HashSet<>();
        for (String variantId : orEmpty(settings.getAllVariantIds())) {
            if (wingVariantIds.contains(variantId)) {
                continue;
            }
            try {
                ShipVariantAPI variant = settings.getVariant(variantId);
                if (variant != null && variant.getHullSize() != HullSize.FIGHTER) {
                    addFittedWeapons(variant, shipWeaponIds);
                }
            } catch (RuntimeException e) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Skipping variant " + variantId + " when finding fighter-only weapons", e);
            }
        }
        wingWeaponIds.removeAll(shipWeaponIds);
        return Set.copyOf(wingWeaponIds);
    }

    private static void addFittedWeapons(ShipVariantAPI variant, Set<String> weaponIds) {
        if (variant == null) {
            return;
        }
        for (String slotId : orEmpty(variant.getFittedWeaponSlots())) {
            String weaponId = variant.getWeaponId(slotId);
            if (weaponId != null) {
                weaponIds.add(weaponId);
            }
        }
    }

    private static <T> Collection<T> orEmpty(Collection<T> values) {
        return values == null ? List.of() : values;
    }
}
