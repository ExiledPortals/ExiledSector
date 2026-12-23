package exiledsector.harness;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.items.unlocked.UnlockedItem;
import exiledsector.items.weapon.UnlockedWeaponSpecs;
import exiledsector.items.weapon.UnlockedWeapons;

import java.util.List;

final class AddUnlockedWeaponStep extends AddUnlockedItemStep {

    private final String slotId;

    AddUnlockedWeaponStep(String baseWeaponId, String rarityName, String uniqueId, List<String> modifierIds, long seed, String shipSelector, String slotId) {
        super("addUnlockedWeapon", "weapon", "weapon", UnlockedWeapons.CATALOGUE, baseWeaponId, rarityName, uniqueId, modifierIds, seed, shipSelector);
        this.slotId = slotId == null || slotId.isBlank() ? null : slotId;
    }

    @Override
    protected StepOutcome fit(FleetMemberAPI member, UnlockedItem added, String baseId, String addedText) {
        WeaponSpecAPI baseSpec = UnlockedWeaponSpecs.baseSpec(baseId);
        ShipVariantAPI variant = member.getVariant();
        String chosenSlotId = slotId != null ? slotId : fittingSlot(variant, baseSpec);
        if (chosenSlotId == null) {
            return StepOutcome.failed(addedText + ", but " + member.getShipName() + " has no slot that fits it");
        }
        WeaponSlotAPI chosenSlot = variant.getSlot(chosenSlotId);
        if (chosenSlot == null) {
            return StepOutcome.failed(addedText + ", but " + member.getShipName() + " has no slot \"" + chosenSlotId + "\"");
        }
        if (!chosenSlot.weaponFits(baseSpec)) {
            return StepOutcome.failed(addedText + ", but it doesn't fit " + chosenSlotId + " on " + member.getShipName());
        }
        added.fitting().fit(variant, chosenSlotId, added.specId());
        return StepOutcome.passed(addedText + " and mounted it in " + chosenSlotId + " on " + member.getShipName());
    }

    private static String fittingSlot(ShipVariantAPI variant, WeaponSpecAPI baseSpec) {
        String largerSlotId = null;
        for (WeaponSlotAPI slot : variant.getHullSpec().getAllWeaponSlotsCopy()) {
            if (slot.isBuiltIn() || slot.isDecorative() || slot.isSystemSlot() || !slot.weaponFits(baseSpec)) continue;
            if (slot.getSlotSize() == baseSpec.getSize()) {
                return slot.getId();
            }
            if (largerSlotId == null) {
                largerSlotId = slot.getId();
            }
        }
        return largerSlotId;
    }
}
