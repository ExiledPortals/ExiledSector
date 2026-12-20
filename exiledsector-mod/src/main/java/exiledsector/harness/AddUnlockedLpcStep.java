package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.PlayerFleet;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTraits;
import exiledsector.items.lpc.LpcModifierPool;
import exiledsector.items.lpc.UnlockedLpc;
import exiledsector.items.lpc.UnlockedLpcDefinitions;
import exiledsector.items.lpc.UnlockedLpcFitting;
import exiledsector.items.lpc.UnlockedLpcSpecs;
import exiledsector.items.lpc.UnlockedLpcs;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.name.ItemNames;
import exiledsector.items.unlocked.UnlockedItemCustody;
import exiledsector.ui.refit.ShipEditSession;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

final class AddUnlockedLpcStep extends CampaignStep {

    static final int ROLLED_MODIFIER_COUNT = 4;
    static final int NO_BAY = -1;

    private final String baseWingId;
    private final ItemRarity rarity;
    private final List<String> modifierIds;
    private final long seed;
    private final String shipSelector;
    private final int bayIndex;

    AddUnlockedLpcStep(String baseWingId, String rarityName, List<String> modifierIds, long seed, String shipSelector, int bayIndex) {
        if (baseWingId.isBlank()) {
            throw new IllegalArgumentException("addUnlockedLpc needs a base wing id");
        }
        this.baseWingId = baseWingId;
        this.rarity = ItemRarity.valueOf(rarityName.toUpperCase(Locale.ROOT));
        if (rarity == ItemRarity.UNIQUE) {
            throw new IllegalArgumentException("addUnlockedLpc makes common or rare LPCs, not unique ones");
        }
        this.modifierIds = List.copyOf(modifierIds);
        this.seed = seed;
        this.shipSelector = shipSelector == null || shipSelector.isBlank() ? null : shipSelector;
        this.bayIndex = bayIndex;
    }

    @Override
    public String name() {
        return "addUnlockedLpc " + rarity.name().toLowerCase(Locale.ROOT) + " " + baseWingId + (shipSelector == null ? "" : " on " + shipSelector);
    }

    @Override
    protected StepOutcome advanceInCampaign(StepContext context) {
        if (UnlockedLpcSpecs.baseSpec(baseWingId) == null) {
            return StepOutcome.failed("no fighter wing \"" + baseWingId + "\"");
        }
        ItemDefinition definition = LpcModifierPool.forBaseWing(UnlockedLpcDefinitions.forRarity(rarity), baseWingId);
        if (definition == null) {
            return StepOutcome.failed(baseWingId + " can't be a DRM-unlocked LPC");
        }
        List<RolledModifier> explicits = new ArrayList<>();
        Random random = new Random(seed);
        for (String modifierId : modifierIds) {
            PoolEntry entry = poolEntry(definition, modifierId);
            if (entry == null) {
                return StepOutcome.failed(modifierId + " doesn't roll on " + baseWingId);
            }
            explicits.add(RolledModifier.roll(entry.modifier(), random));
        }
        ItemData itemData = modifierIds.isEmpty() ? ItemData.rolled(definition, seed, ItemRoll.withModifierCount(ROLLED_MODIFIER_COUNT))
                : ItemData.rolled(definition, seed).withExplicits(explicits, ItemNames.freeze(definition, seed, explicits));
        UnlockedLpc lpc = UnlockedLpcs.add(ItemStore.get(), itemData.withTraits(ItemTraits.ofBaseSpec(baseWingId)), baseWingId);
        if (lpc == null) {
            return StepOutcome.failed(baseWingId + " was refused as a DRM-unlocked LPC; the domain may be off");
        }
        String added = "added " + lpc.name() + " (" + lpc.specId() + ")";
        if (shipSelector == null) {
            return StepOutcome.passed(added + " to storage");
        }
        FleetMemberAPI member = ShipSelector.member(Global.getSector().getPlayerFleet(), shipSelector);
        if (member == null) {
            return ShipSelector.noMatch(shipSelector);
        }
        ShipVariantAPI variant = member.getVariant();
        int bayCount = variant.getHullSpec().getFighterBays();
        int chosenBay = bayIndex == NO_BAY ? 0 : bayIndex;
        if (chosenBay >= bayCount) {
            return StepOutcome.failed(added + ", but " + member.getShipName() + " has no fighter bay " + chosenBay);
        }
        if (variant.getHullSpec().isBuiltInWing(chosenBay)) {
            return StepOutcome.failed(added + ", but fighter bay " + chosenBay + " on " + member.getShipName() + " holds a built-in wing");
        }
        UnlockedLpcFitting.INSTANCE.fit(variant, Integer.toString(chosenBay), lpc.specId());
        UnlockedItemCustody.noteFleetMounts(PlayerFleet.members(), ItemStore.get());
        ShipEditSession.applyChange(member, null, Global.getSector().getPlayerFleet().getCargo());
        return StepOutcome.passed(added + " and fitted it in fighter bay " + chosenBay + " on " + member.getShipName());
    }

    private static PoolEntry poolEntry(ItemDefinition definition, String modifierId) {
        for (PoolEntry entry : definition.pool()) {
            if (entry.modifier().id().equals(modifierId)) {
                return entry;
            }
        }
        return null;
    }
}
