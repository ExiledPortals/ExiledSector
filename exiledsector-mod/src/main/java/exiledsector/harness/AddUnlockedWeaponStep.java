package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.PlayerFleet;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTraits;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.name.ItemNames;
import exiledsector.items.unlocked.UnlockedItemCustody;
import exiledsector.items.weapon.UnlockedWeapon;
import exiledsector.items.weapon.UnlockedWeaponDefinitions;
import exiledsector.items.weapon.UnlockedWeaponFitting;
import exiledsector.items.weapon.UnlockedWeaponSpecs;
import exiledsector.items.weapon.UnlockedWeapons;
import exiledsector.items.weapon.WeaponModifierPool;
import exiledsector.ui.refit.ShipEditSession;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

final class AddUnlockedWeaponStep extends CampaignStep {

    static final int ROLLED_MODIFIER_COUNT = 4;

    private final String baseWeaponId;
    private final ItemRarity rarity;
    private final List<String> modifierIds;
    private final long seed;
    private final String shipSelector;
    private final String slotId;

    AddUnlockedWeaponStep(String baseWeaponId, String rarityName, List<String> modifierIds, long seed, String shipSelector, String slotId) {
        if (baseWeaponId.isBlank()) {
            throw new IllegalArgumentException("addUnlockedWeapon needs a base weapon id");
        }
        this.baseWeaponId = baseWeaponId;
        this.rarity = ItemRarity.valueOf(rarityName.toUpperCase(Locale.ROOT));
        if (rarity == ItemRarity.UNIQUE) {
            throw new IllegalArgumentException("addUnlockedWeapon makes common or rare weapons, not unique ones");
        }
        this.modifierIds = List.copyOf(modifierIds);
        this.seed = seed;
        this.shipSelector = shipSelector == null || shipSelector.isBlank() ? null : shipSelector;
        this.slotId = slotId == null || slotId.isBlank() ? null : slotId;
    }

    @Override
    public String name() {
        return "addUnlockedWeapon " + rarity.name().toLowerCase(Locale.ROOT) + " " + baseWeaponId + (shipSelector == null ? "" : " on " + shipSelector);
    }

    @Override
    protected StepOutcome advanceInCampaign(StepContext context) {
        WeaponSpecAPI baseSpec = UnlockedWeaponSpecs.baseSpec(baseWeaponId);
        if (baseSpec == null) {
            return StepOutcome.failed("no weapon \"" + baseWeaponId + "\"");
        }
        ItemDefinition definition = WeaponModifierPool.forBaseWeapon(UnlockedWeaponDefinitions.forRarity(rarity), baseWeaponId);
        if (definition == null) {
            return StepOutcome.failed(baseWeaponId + " can't be a DRM-unlocked weapon");
        }
        List<RolledModifier> explicits = new ArrayList<>();
        Random random = new Random(seed);
        for (String modifierId : modifierIds) {
            PoolEntry entry = poolEntry(definition, modifierId);
            if (entry == null) {
                return StepOutcome.failed(modifierId + " doesn't roll on " + baseWeaponId);
            }
            explicits.add(RolledModifier.roll(entry.modifier(), random));
        }
        ItemData itemData = modifierIds.isEmpty() ? ItemData.rolled(definition, seed, ItemRoll.withModifierCount(ROLLED_MODIFIER_COUNT))
                : ItemData.rolled(definition, seed).withExplicits(explicits, ItemNames.freeze(definition, seed, explicits));
        UnlockedWeapon weapon = UnlockedWeapons.add(ItemStore.get(), itemData.withTraits(ItemTraits.ofBaseSpec(baseWeaponId)), baseWeaponId);
        if (weapon == null) {
            return StepOutcome.failed(baseWeaponId + " was refused as a DRM-unlocked weapon; the domain may be off");
        }
        String added = "added " + weapon.name() + " (" + weapon.specId() + ")";
        if (shipSelector == null) {
            return StepOutcome.passed(added + " to storage");
        }
        FleetMemberAPI member = ShipSelector.member(Global.getSector().getPlayerFleet(), shipSelector);
        if (member == null) {
            return ShipSelector.noMatch(shipSelector);
        }
        ShipVariantAPI variant = member.getVariant();
        String chosenSlotId = slotId != null ? slotId : fittingSlot(variant, baseSpec);
        if (chosenSlotId == null) {
            return StepOutcome.failed(added + ", but " + member.getShipName() + " has no slot that fits it");
        }
        WeaponSlotAPI chosenSlot = variant.getSlot(chosenSlotId);
        if (chosenSlot == null) {
            return StepOutcome.failed(added + ", but " + member.getShipName() + " has no slot \"" + chosenSlotId + "\"");
        }
        if (!chosenSlot.weaponFits(baseSpec)) {
            return StepOutcome.failed(added + ", but it doesn't fit " + chosenSlotId + " on " + member.getShipName());
        }
        UnlockedWeaponFitting.INSTANCE.fit(variant, chosenSlotId, weapon.specId());
        UnlockedItemCustody.noteFleetMounts(PlayerFleet.members(), ItemStore.get());
        ShipEditSession.applyChange(member, null, Global.getSector().getPlayerFleet().getCargo());
        return StepOutcome.passed(added + " and mounted it in " + chosenSlotId + " on " + member.getShipName());
    }

    private static PoolEntry poolEntry(ItemDefinition definition, String modifierId) {
        for (PoolEntry entry : definition.pool()) {
            if (entry.modifier().id().equals(modifierId)) {
                return entry;
            }
        }
        return null;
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
