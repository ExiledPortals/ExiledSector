package exiledsector.items.unlocked;

import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.crafting.material.CraftingMaterialFamilies;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.modifier.CorruptionImplicitPool;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.loot.DropType;
import exiledsector.loot.FleetFittings;
import exiledsector.items.modifier.Modifier;
import exiledsector.items.unlocked.spec.PrivateSpecs;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

public final class UnlockedCatalogue {

    public record DropRules(DropType dropType, String rateId, Function<FleetFittings, Map<String, Integer>> fittedBaseIds,
                            ToDoubleFunction<String> baseWeight) {
    }

    private final UnlockedDefinitions definitions;
    private final UnlockedModifierPool<?> pool;
    private final CorruptionImplicitPool implicits;
    private final DropRules dropRules;
    private final Predicate<String> wrapsBase;

    public UnlockedCatalogue(UnlockedDefinitions definitions, UnlockedModifierPool<?> pool, CorruptionImplicitPool implicits, DropRules dropRules,
                             Predicate<String> wrapsBase) {
        this.definitions = definitions;
        this.pool = pool;
        this.implicits = implicits;
        this.dropRules = dropRules;
        this.wrapsBase = wrapsBase;
    }

    public void load() {
        pool.load();
        definitions.load();
        implicits.load();
        extendNanoswarms();
    }

    public void extendNanoswarms() {
        for (Nanoswarm nanoswarm : Nanoswarm.values()) {
            CraftingMaterialFamilies.extend(nanoswarm, itemType());
        }
    }

    public ItemType itemType() {
        return definitions.itemType();
    }

    public DropRules dropRules() {
        return dropRules;
    }

    public String commonId() {
        return definitions.commonId();
    }

    public String rareId() {
        return definitions.rareId();
    }

    public boolean baseInstalled(String baseId) {
        return definitions.baseInstalled(baseId);
    }

    public ItemDefinition forRarity(ItemRarity rarity, String baseId) {
        return forBase(definitions.forRarity(rarity), baseId);
    }

    public ItemDefinition forBase(ItemDefinition definition, String baseId) {
        return pool.forBase(definition, baseId);
    }

    public String uniqueBaseId(String definitionId) {
        return definitions.uniqueBaseId(definitionId);
    }

    public CorruptionImplicitPool implicits() {
        return implicits;
    }

    public List<Modifier> corruptionImplicits(String baseId) {
        return pool.rollableImplicits(implicits.implicits(), baseId);
    }

    public boolean wrapsBase(String baseId) {
        return wrapsBase.test(baseId);
    }

    public UnlockedItem add(ItemStore store, ItemData itemData, String baseId) {
        ItemDefinition definition = itemData.definition();
        if (definition == null || definition.type() != itemType()) {
            return null;
        }
        String uniqueBaseId = uniqueBaseId(definition.id());
        String boundBaseId = uniqueBaseId != null ? uniqueBaseId : baseId;
        if (!wrapsBase(boundBaseId) || !(store.add(itemData) instanceof UnlockedItem added)) {
            return null;
        }
        added.bind(boundBaseId, PrivateSpecs.newUid());
        if (!added.fitting().track(added)) {
            store.remove(added);
            return null;
        }
        return added;
    }
}
