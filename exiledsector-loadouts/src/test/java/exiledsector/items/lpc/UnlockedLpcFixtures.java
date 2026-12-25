package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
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
import exiledsector.items.modifier.Modifier;
import exiledsector.items.modifier.ModifierLine;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.testkit.TestHullSpec;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.List;

public final class UnlockedLpcFixtures {

    public record InstalledTables(UnlockedFixtures.MapRegistry<FighterWingSpecAPI> wings, UnlockedFixtures.MapRegistry<ShipVariantAPI> fighters) {
    }

    private UnlockedLpcFixtures() {
    }

    public static InstalledTables install(FighterWingSpecAPI... baseSpecs) throws JSONException {
        InstalledTables tables = new InstalledTables(new UnlockedFixtures.MapRegistry<>(), new UnlockedFixtures.MapRegistry<>());
        for (FighterWingSpecAPI baseSpec : baseSpecs) {
            tables.wings().put(baseSpec.getId(), baseSpec);
            if (baseSpec instanceof FakeWingSpec fakeSpec) {
                fakeSpec.resolveFightersIn(tables.fighters().specsById());
            }
        }
        UnlockedLpcSpecs.useRegistry(tables.wings());
        UnlockedLpcSpecs.useCopier(WingSpecCopier::copy);
        PrivateFighters.useFighterTable(tables.fighters());
        PrivateFighters.useHullCopier(UnlockedLpcFixtures::copyHull);
        UnlockedItemIndex.useStorage(new UnlockedItemIndexTest.MemoryStorage());
        ItemTypes.register(UnlockedLpcs.SUPPORT);
        UnlockedLpcs.DEFINITIONS.register(new JSONArray());
        return tables;
    }

    public static InstalledTables installDroppable(FighterWingSpecAPI... baseSpecs) throws JSONException {
        InstalledTables tables = install(baseSpecs);
        ItemDefinitions.registerOwnType(ItemType.LPC, List.of(droppable(UnlockedLpcs.COMMON_ID), droppable(UnlockedLpcs.RARE_ID)));
        return tables;
    }

    private static ItemDefinition droppable(String definitionId) {
        return TestItemDefinition.definition(definitionId).type(ItemType.LPC)
                .prefixes(Modifier.single(ModifierSlot.PREFIX, ModifierLine.range("HULL_MULT", 5f, 10f)))
                .suffixes(Modifier.single(ModifierSlot.SUFFIX, ModifierLine.range("HULL_PERCENT", 5f, 10f)))
                .build();
    }

    private static ShipHullSpecAPI copyHull(ShipHullSpecAPI baseHull) {
        ShipHullSpecAPI hullCopy = TestHullSpec.hullSpec(baseHull.getHullId()).baseHullId(baseHull.getBaseHullId()).hullName(baseHull.getHullName())
                .hullSize(baseHull.getHullSize()).shieldType(baseHull.getShieldType()).tags(baseHull.getTags().toArray(String[]::new)).build();
        hullCopy.getHints().addAll(baseHull.getHints());
        return hullCopy;
    }

    public static UnlockedLpc lpc(ItemStore store, String baseWingId, String lpcUid) {
        UnlockedLpc lpc = (UnlockedLpc) store.add(new ItemData(UnlockedLpcs.COMMON_ID, 1L));
        lpc.bind(baseWingId, lpcUid);
        return lpc;
    }
}
