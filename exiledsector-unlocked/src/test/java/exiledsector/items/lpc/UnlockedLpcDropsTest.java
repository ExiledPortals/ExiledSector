package exiledsector.items.lpc;

import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.drop.ItemChances;
import exiledsector.items.unlocked.UnlockedItemDrops;
import exiledsector.loot.DropType;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnlockedLpcDropsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void install() throws Exception {
        UnlockedLpcFixtures.install(FakeWingSpec.wing("talon_wing", WingRole.INTERCEPTOR).costing(4f),
                FakeWingSpec.wing("longbow_wing", WingRole.BOMBER).costing(8f),
                FakeWingSpec.wing("drone_wing", WingRole.SUPPORT).tagged(Tags.WING_NO_DROP).costing(20f));
        ItemDefinitions.registerOwnType(ItemType.LPC, List.of(pooled(UnlockedLpcDefinitions.COMMON_ID), pooled(UnlockedLpcDefinitions.RARE_ID)));
    }

    private static ItemDefinition pooled(String definitionId) {
        return TestItemDefinition.definition(definitionId).type(ItemType.LPC)
                .prefixes(modifier(ModifierSlot.PREFIX, "HULL_MULT"), modifier(ModifierSlot.PREFIX, "ARMOR_PERCENT"))
                .suffixes(modifier(ModifierSlot.SUFFIX, "HULL_PERCENT"), modifier(ModifierSlot.SUFFIX, "SENSOR_PROFILE_PERCENT"))
                .build();
    }

    private static Modifier modifier(ModifierSlot slot, String effectName) {
        return Modifier.single(slot, ModifierLine.range(effectName, 5f, 10f));
    }

    @Test
    void theBaseWingIsPickedByOrdnancePointsFromTheEligibleWingsTheFleetLost() {
        Map<String, Integer> fittedWings = new LinkedHashMap<>();
        fittedWings.put("talon_wing", 2);
        fittedWings.put("longbow_wing", 1);
        fittedWings.put("drone_wing", 4);
        fittedWings.put(UnlockedLpcSpecs.specId("aaa"), 4);
        Map<String, Integer> picks = new HashMap<>();
        Random random = new Random(9L);

        for (int i = 0; i < 12000; i++) {
            picks.merge(UnlockedLpcDrops.pickBaseWing(fittedWings, random), 1, Integer::sum);
        }

        assertEquals(Set.of("talon_wing", "longbow_wing"), picks.keySet());
        assertEquals(1.0, picks.get("longbow_wing") / (double) picks.get("talon_wing"), 0.08);
    }

    @Test
    void dropsAreLpcsCarryingTheirBaseWingAndAreAbsorbedIntoStorage() {
        List<ItemData> drops = UnlockedLpcDrops.roll(20, new UnlockedItemDrops.Source(Map.of("talon_wing", 1), "hegemony"), ItemChances.BASE,
                definition -> true, new Random(3L));

        assertEquals(20, drops.size());
        assertTrue(drops.stream().allMatch(drop -> drop.definition().type() == ItemType.LPC && "talon_wing".equals(drop.traits().baseSpecId())));

        ItemStore store = new ItemStore();
        assertTrue(UnlockedLpcs.add(store, drops.get(0), drops.get(0).traits().baseSpecId()) != null);
        assertEquals(DropType.UNLOCKED_LPC, UnlockedLpcCatalogue.INSTANCE.dropType());
    }

    @Test
    void aFleetWithNoEligibleWingDropsNoCommonOrRareLpc() {
        assertTrue(UnlockedLpcDrops.roll(20, new UnlockedItemDrops.Source(Map.of("drone_wing", 3), "hegemony"), ItemChances.BASE,
                definition -> true, new Random(1L)).isEmpty());
    }
}
