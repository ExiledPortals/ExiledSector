package exiledsector.items.lpc;

import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.items.ItemData;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTraits;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.unlocked.UnlockedFixtures;
import exiledsector.items.unlocked.UnlockedItemIndex;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnlockedLpcSpecsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void anAddedLpcRegistersAHiddenPrivateWingAndIndexesItUnderItsOwnTag() throws Exception {
        UnlockedFixtures.MapRegistry<FighterWingSpecAPI> registry =
                UnlockedLpcFixtures.installDroppable(FakeWingSpec.wing("talon_wing", WingRole.INTERCEPTOR)).wings();
        ItemStore store = new ItemStore();
        ItemData drop = ItemData.rolled(UnlockedLpcs.DEFINITIONS.forRarity(ItemRarity.COMMON), 1L)
                .withTraits(ItemTraits.ofBaseSpec("talon_wing"));

        UnlockedLpc lpc = (UnlockedLpc) UnlockedLpcs.CATALOGUE.add(store, drop, "talon_wing");

        assertNotNull(lpc);
        FighterWingSpecAPI spec = registry.find(UnlockedLpcSpecs.ID_PREFIX + lpc.lpcUid());
        assertNotNull(spec);
        assertSame(spec, UnlockedLpcSpecs.spec(lpc.lpcUid()));
        UnlockedLpcSpecs.HIDING_TAGS.forEach(tag -> assertTrue(spec.hasTag(tag), tag));
        assertEquals(WingRole.INTERCEPTOR, spec.getRole());
        assertTrue(UnlockedItemIndex.shared().contains("l", lpc.lpcUid()));
        assertFalse(UnlockedItemIndex.shared().contains("w", lpc.lpcUid()));
        assertEquals("talon_wing", lpc.traits().baseSpecId());
    }

    @Test
    void wingsThatNeverDropOrSellSwarmWingsPrivateWingsAndExcludedWingsAreNeverWrapped() throws Exception {
        UnlockedLpcFixtures.install();
        UnlockedLpcs.EXCLUSIONS.register(new JSONArray().put(new JSONObject().put(UnlockedLpcs.EXCLUSIONS_COLUMN, "excluded_wing")));

        assertTrue(UnlockedLpcs.canWrap(FakeWingSpec.wing("talon_wing", WingRole.INTERCEPTOR)));
        assertFalse(UnlockedLpcs.canWrap(FakeWingSpec.wing("drone_wing", WingRole.SUPPORT).tagged(Tags.WING_NO_DROP)));
        assertFalse(UnlockedLpcs.canWrap(FakeWingSpec.wing("shop_wing", WingRole.SUPPORT).tagged(Tags.WING_NO_SELL)));
        assertFalse(UnlockedLpcs.canWrap(FakeWingSpec.wing("swarm_wing", WingRole.FIGHTER).tagged(Tags.SWARM_FIGHTER)));
        assertFalse(UnlockedLpcs.canWrap(FakeWingSpec.wing(UnlockedLpcSpecs.ID_PREFIX + "aaa", WingRole.FIGHTER)));
        assertFalse(UnlockedLpcs.canWrap(FakeWingSpec.wing("excluded_wing", WingRole.FIGHTER)));
        assertFalse(UnlockedLpcs.canWrap(null));
    }

    @Test
    void anLpcOnAWingThatCannotBeWrappedIsNotAdded() throws Exception {
        UnlockedLpcFixtures.installDroppable(FakeWingSpec.wing("drone_wing", WingRole.SUPPORT).tagged(Tags.WING_NO_DROP));
        ItemStore store = new ItemStore();

        assertNull((UnlockedLpc) UnlockedLpcs.CATALOGUE.add(store, new ItemData(UnlockedLpcs.COMMON_ID, 1L), "drone_wing"));
        assertTrue(store.owned().isEmpty());
    }

    @Test
    void aMirroredLpcGetsItsOwnUidAndNoHost() throws Exception {
        UnlockedLpcFixtures.install(FakeWingSpec.wing("talon_wing", WingRole.INTERCEPTOR));
        UnlockedLpc lpc = UnlockedLpcFixtures.lpc(new ItemStore(), "talon_wing", "aaa");
        lpc.mountOn("ship");

        UnlockedLpc copy = (UnlockedLpc) lpc.mirrorAs("copy");

        assertEquals("talon_wing", copy.baseWingId());
        assertFalse("aaa".equals(copy.lpcUid()));
        assertNull(copy.mountedOnShipId());
        assertEquals("Modified talon Wing", lpc.displayName().title());
    }
}
