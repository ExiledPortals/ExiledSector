package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.PlayerFleet;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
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
    private final String requestedBaseId;
    private final String uniqueId;
    private final ItemRarity rarity;
    private final List<String> modifierIds;
    private final long seed;
    private final String shipSelector;

    AddUnlockedItemStep(String command, String baseNoun, String itemNoun, UnlockedCatalogue catalogue, String baseId, String rarityName,
                        String uniqueId, List<String> modifierIds, long seed, String shipSelector) {
        this.uniqueId = uniqueId == null || uniqueId.isBlank() ? null : uniqueId;
        if (this.uniqueId == null && (baseId == null || baseId.isBlank())) {
            throw new IllegalArgumentException(command + " needs a base " + baseNoun + " id or a unique id");
        }
        this.command = command;
        this.baseNoun = baseNoun;
        this.itemNoun = itemNoun;
        this.catalogue = catalogue;
        this.requestedBaseId = baseId == null || baseId.isBlank() ? null : baseId;
        this.rarity = this.uniqueId == null ? ItemRarity.valueOf(rarityName.toUpperCase(Locale.ROOT)) : ItemRarity.UNIQUE;
        if (this.uniqueId == null && rarity == ItemRarity.UNIQUE) {
            throw new IllegalArgumentException(command + " makes a unique DRM-unlocked " + itemNoun + " from its unique id, not from a rarity");
        }
        if (this.uniqueId != null && !modifierIds.isEmpty()) {
            throw new IllegalArgumentException(command + " takes no modifiers for a unique " + itemNoun);
        }
        this.modifierIds = List.copyOf(modifierIds);
        this.seed = seed;
        this.shipSelector = shipSelector == null || shipSelector.isBlank() ? null : shipSelector;
    }

    protected abstract StepOutcome fit(FleetMemberAPI member, UnlockedItem added, String baseId, String addedText);

    @Override
    public String name() {
        String itemText = uniqueId != null ? uniqueId : rarity.name().toLowerCase(Locale.ROOT) + " " + requestedBaseId;
        return command + " " + itemText + (shipSelector == null ? "" : " on " + shipSelector);
    }

    @Override
    protected StepOutcome advanceInCampaign(StepContext context) {
        String baseId = uniqueId == null ? requestedBaseId : catalogue.uniqueBaseId(uniqueId);
        if (baseId == null) {
            return StepOutcome.failed("no unique DRM-unlocked " + itemNoun + " \"" + uniqueId + "\"");
        }
        if (!catalogue.baseInstalled(baseId)) {
            return StepOutcome.failed("no " + baseNoun + " \"" + baseId + "\"");
        }
        ItemData itemData;
        if (uniqueId != null) {
            itemData = ItemData.rolled(ItemDefinitions.get(uniqueId), seed);
        } else {
            ItemDefinition definition = catalogue.forRarity(rarity, baseId);
            if (definition == null) {
                return StepOutcome.failed(baseId + " can't be a DRM-unlocked " + itemNoun);
            }
            String unrollableModifierId = firstUnrollable(definition);
            if (unrollableModifierId != null) {
                return StepOutcome.failed(unrollableModifierId + " doesn't roll on " + baseId);
            }
            itemData = rolled(definition);
        }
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
        StepOutcome fitted = fit(member, added, baseId, addedText);
        if (fitted.passed()) {
            UnlockedItemCustody.noteFleetMounts(PlayerFleet.members(), ItemStore.get());
            ShipEditSession.applyChange(member, null, Global.getSector().getPlayerFleet().getCargo());
        }
        return fitted;
    }

    private String firstUnrollable(ItemDefinition definition) {
        for (String modifierId : modifierIds) {
            if (poolEntry(definition, modifierId) == null) {
                return modifierId;
            }
        }
        return null;
    }

    private ItemData rolled(ItemDefinition definition) {
        if (modifierIds.isEmpty()) {
            return ItemData.rolled(definition, seed, ItemRoll.withModifierCount(ROLLED_MODIFIER_COUNT));
        }
        List<RolledModifier> explicits = new ArrayList<>();
        Random random = new Random(seed);
        for (String modifierId : modifierIds) {
            explicits.add(RolledModifier.roll(poolEntry(definition, modifierId).modifier(), random));
        }
        return ItemData.rolled(definition, seed).withExplicits(explicits, ItemNames.freeze(definition, seed, explicits));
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
