package exiledsector.items.lpc;

import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.drop.ItemChances;
import exiledsector.items.unlocked.UnlockedFixtures;
import exiledsector.items.unlocked.UnlockedItemDrops;
import exiledsector.loot.DropType;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnlockedLpcDropsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void install() throws Exception {
        UnlockedLpcFixtures.install(FakeWingSpec.wing("talon_wing", WingRole.INTERCEPTOR).costing(4f),
                FakeWingSpec.wing("longbow_wing", WingRole.BOMBER).costing(8f),
                FakeWingSpec.wing("drone_wing", WingRole.SUPPORT).tagged(Tags.WING_NO_DROP).costing(20f));
        ItemDefinitions.registerOwnType(ItemType.LPC, List.of(UnlockedFixtures.pooled(ItemType.LPC, UnlockedLpcs.COMMON_ID),
                UnlockedFixtures.pooled(ItemType.LPC, UnlockedLpcs.RARE_ID)));
    }

    @Test
    void theBaseWingIsPickedByOrdnancePointsFromTheEligibleWingsTheFleetLost() {
        Map<String, Integer> fittedWings = new LinkedHashMap<>();
        fittedWings.put("talon_wing", 2);
        fittedWings.put("longbow_wing", 1);
        fittedWings.put("drone_wing", 4);
        fittedWings.put(UnlockedLpcSpecs.ID_PREFIX + "aaa", 4);
        Map<String, Integer> picks = new HashMap<>();
        Random random = new Random(9L);

        for (int i = 0; i < 12000; i++) {
            picks.merge(UnlockedItemDrops.pickBase(fittedWings, UnlockedLpcs::dropWeight, random), 1, Integer::sum);
        }

        assertEquals(Set.of("talon_wing", "longbow_wing"), picks.keySet());
        assertEquals(1.0, picks.get("longbow_wing") / (double) picks.get("talon_wing"), 0.08);
    }

    @Test
    void dropsAreLpcsCarryingTheirBaseWingAndAreAbsorbedIntoStorage() {
        List<ItemData> drops = UnlockedItemDrops.roll(UnlockedLpcs.CATALOGUE, 20, new UnlockedItemDrops.Source(Map.of("talon_wing", 1), "hegemony"),
                ItemChances.BASE, definition -> true, new Random(3L));

        assertEquals(20, drops.size());
        assertTrue(drops.stream().allMatch(drop -> drop.definition().type() == ItemType.LPC && "talon_wing".equals(drop.traits().baseSpecId())));

        ItemStore store = new ItemStore();
        assertNotNull(UnlockedLpcs.CATALOGUE.add(store, drops.get(0), drops.get(0).traits().baseSpecId()));
        assertEquals(DropType.UNLOCKED_LPC, UnlockedLpcs.CATALOGUE.dropRules().dropType());
    }

    @Test
    void aFleetWithNoEligibleWingDropsNoCommonOrRareLpc() {
        assertTrue(UnlockedItemDrops.roll(UnlockedLpcs.CATALOGUE, 20, new UnlockedItemDrops.Source(Map.of("drone_wing", 3), "hegemony"),
                ItemChances.BASE, definition -> true, new Random(1L)).isEmpty());
    }
}
