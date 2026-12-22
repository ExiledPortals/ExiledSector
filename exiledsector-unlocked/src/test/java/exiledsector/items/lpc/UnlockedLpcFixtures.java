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
import exiledsector.items.unlocked.SpecRegistry;
import exiledsector.items.unlocked.UnlockedItemIndex;
import exiledsector.items.unlocked.UnlockedItemIndexTest;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.testkit.TestHullSpec;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class UnlockedLpcFixtures {

    public static final class MapRegistry implements SpecRegistry<FighterWingSpecAPI> {

        final Map<String, FighterWingSpecAPI> specsById = new LinkedHashMap<>();
        final FighterTable fighters = new FighterTable();

        @Override
        public FighterWingSpecAPI find(String wingId) {
            return specsById.get(wingId);
        }

        @Override
        public void put(String wingId, FighterWingSpecAPI spec) {
            specsById.put(wingId, spec);
        }
    }

    public static final class FighterTable implements SpecRegistry<ShipVariantAPI> {

        final Map<String, ShipVariantAPI> fightersById = new LinkedHashMap<>();

        @Override
        public ShipVariantAPI find(String fighterId) {
            return fightersById.get(fighterId);
        }

        @Override
        public void put(String fighterId, ShipVariantAPI fighter) {
            fightersById.put(fighterId, fighter);
        }
    }

    private UnlockedLpcFixtures() {
    }

    public static MapRegistry install(FighterWingSpecAPI... baseSpecs) throws JSONException {
        MapRegistry registry = new MapRegistry();
        for (FighterWingSpecAPI baseSpec : baseSpecs) {
            registry.put(baseSpec.getId(), baseSpec);
            if (baseSpec instanceof FakeWingSpec fakeSpec) {
                fakeSpec.resolveFightersIn(registry.fighters.fightersById);
            }
        }
        UnlockedLpcSpecs.useRegistry(registry);
        UnlockedLpcSpecs.useCopier(WingSpecCopier::copy);
        PrivateFighters.useFighterTable(registry.fighters);
        PrivateFighters.useHullCopier(UnlockedLpcFixtures::copyHull);
        UnlockedItemIndex.useStorage(new UnlockedItemIndexTest.MemoryStorage());
        ItemTypes.register(UnlockedLpcSupport.INSTANCE);
        UnlockedLpcDefinitions.register(new JSONArray());
        return registry;
    }

    public static MapRegistry installDroppable(FighterWingSpecAPI... baseSpecs) throws JSONException {
        MapRegistry registry = install(baseSpecs);
        ItemDefinitions.registerOwnType(ItemType.LPC, List.of(droppable(UnlockedLpcDefinitions.COMMON_ID), droppable(UnlockedLpcDefinitions.RARE_ID)));
        return registry;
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
        UnlockedLpc lpc = (UnlockedLpc) store.add(new ItemData(UnlockedLpcDefinitions.COMMON_ID, 1L));
        lpc.bind(baseWingId, lpcUid);
        return lpc;
    }
}
