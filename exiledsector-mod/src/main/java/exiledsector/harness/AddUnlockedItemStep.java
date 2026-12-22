package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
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
import exiledsector.items.unlocked.UnlockedCatalogue;
import exiledsector.items.unlocked.UnlockedItem;
import exiledsector.items.unlocked.UnlockedItemCustody;
import exiledsector.ui.refit.ShipEditSession;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

abstract class AddUnlockedItemStep extends CampaignStep {

    static final int ROLLED_MODIFIER_COUNT = 4;

    private final String command;
    private final String baseNoun;
    private final String itemNoun;
    private final UnlockedCatalogue catalogue;
    private final String baseId;
    private final ItemRarity rarity;
    private final List<String> modifierIds;
    private final long seed;
    private final String shipSelector;

    AddUnlockedItemStep(String command, String baseNoun, String itemNoun, UnlockedCatalogue catalogue, String baseId, String rarityName,
                        List<String> modifierIds, long seed, String shipSelector) {
        if (baseId.isBlank()) {
            throw new IllegalArgumentException(command + " needs a base " + baseNoun + " id");
        }
        this.command = command;
        this.baseNoun = baseNoun;
        this.itemNoun = itemNoun;
        this.catalogue = catalogue;
        this.baseId = baseId;
        this.rarity = ItemRarity.valueOf(rarityName.toUpperCase(Locale.ROOT));
        if (rarity == ItemRarity.UNIQUE) {
            throw new IllegalArgumentException(command + " makes common or rare DRM-unlocked " + itemNoun + "s, not unique ones");
        }
        this.modifierIds = List.copyOf(modifierIds);
        this.seed = seed;
        this.shipSelector = shipSelector == null || shipSelector.isBlank() ? null : shipSelector;
    }

    protected String baseId() {
        return baseId;
    }

    protected abstract StepOutcome fit(FleetMemberAPI member, UnlockedItem added, String addedText);

    @Override
    public String name() {
        return command + " " + rarity.name().toLowerCase(Locale.ROOT) + " " + baseId + (shipSelector == null ? "" : " on " + shipSelector);
    }

    @Override
    protected StepOutcome advanceInCampaign(StepContext context) {
        if (!catalogue.baseInstalled(baseId)) {
            return StepOutcome.failed("no " + baseNoun + " \"" + baseId + "\"");
        }
        ItemDefinition definition = catalogue.forRarity(rarity, baseId);
        if (definition == null) {
            return StepOutcome.failed(baseId + " can't be a DRM-unlocked " + itemNoun);
        }
        List<RolledModifier> explicits = new ArrayList<>();
        Random random = new Random(seed);
        for (String modifierId : modifierIds) {
            PoolEntry entry = poolEntry(definition, modifierId);
            if (entry == null) {
                return StepOutcome.failed(modifierId + " doesn't roll on " + baseId);
            }
            explicits.add(RolledModifier.roll(entry.modifier(), random));
        }
        ItemData itemData = modifierIds.isEmpty() ? ItemData.rolled(definition, seed, ItemRoll.withModifierCount(ROLLED_MODIFIER_COUNT))
                : ItemData.rolled(definition, seed).withExplicits(explicits, ItemNames.freeze(definition, seed, explicits));
        UnlockedItem added = catalogue.add(ItemStore.get(), itemData.withTraits(ItemTraits.ofBaseSpec(baseId)), baseId);
        if (added == null) {
            return StepOutcome.failed(baseId + " was refused as a DRM-unlocked " + itemNoun + "; the domain may be off");
        }
        String addedText = "added " + added.name() + " (" + added.specId() + ")";
        if (shipSelector == null) {
            return StepOutcome.passed(addedText + " to storage");
        }
        FleetMemberAPI member = ShipSelector.member(Global.getSector().getPlayerFleet(), shipSelector);
        if (member == null) {
            return ShipSelector.noMatch(shipSelector);
        }
        StepOutcome fitted = fit(member, added, addedText);
        if (fitted.passed()) {
            UnlockedItemCustody.noteFleetMounts(PlayerFleet.members(), ItemStore.get());
            ShipEditSession.applyChange(member, null, Global.getSector().getPlayerFleet().getCargo());
        }
        return fitted;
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
