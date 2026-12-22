package exiledsector.items.lpc;

import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.ItemTypes;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.unlocked.UnlockedFixtures;
import exiledsector.items.unlocked.UnlockedItemIndex;
import exiledsector.items.unlocked.UnlockedItemIndexTest;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.List;

public final class UnlockedLpcFixtures {

    private UnlockedLpcFixtures() {
    }

    public static UnlockedFixtures.MapRegistry<FighterWingSpecAPI> install(FighterWingSpecAPI... baseSpecs) throws JSONException {
        UnlockedFixtures.MapRegistry<FighterWingSpecAPI> registry = new UnlockedFixtures.MapRegistry<>();
        for (FighterWingSpecAPI baseSpec : baseSpecs) {
            registry.put(baseSpec.getId(), baseSpec);
        }
        UnlockedLpcSpecs.useRegistry(registry);
        UnlockedLpcSpecs.useCopier(WingSpecCopier::copy);
        UnlockedItemIndex.useStorage(new UnlockedItemIndexTest.MemoryStorage());
        ItemTypes.register(UnlockedLpcs.SUPPORT);
        UnlockedLpcs.DEFINITIONS.register(new JSONArray());
        return registry;
    }

    public static UnlockedFixtures.MapRegistry<FighterWingSpecAPI> installDroppable(FighterWingSpecAPI... baseSpecs) throws JSONException {
        UnlockedFixtures.MapRegistry<FighterWingSpecAPI> registry = install(baseSpecs);
        ItemDefinitions.registerOwnType(ItemType.LPC, List.of(droppable(UnlockedLpcs.COMMON_ID), droppable(UnlockedLpcs.RARE_ID)));
        return registry;
    }

    private static ItemDefinition droppable(String definitionId) {
        return TestItemDefinition.definition(definitionId).type(ItemType.LPC)
                .prefixes(Modifier.single(ModifierSlot.PREFIX, ModifierLine.range("HULL_MULT", 5f, 10f)))
                .suffixes(Modifier.single(ModifierSlot.SUFFIX, ModifierLine.range("HULL_PERCENT", 5f, 10f)))
                .build();
    }

    public static UnlockedLpc lpc(ItemStore store, String baseWingId, String lpcUid) {
        UnlockedLpc lpc = (UnlockedLpc) store.add(new ItemData(UnlockedLpcs.COMMON_ID, 1L));
        lpc.bind(baseWingId, lpcUid);
        return lpc;
    }
}
