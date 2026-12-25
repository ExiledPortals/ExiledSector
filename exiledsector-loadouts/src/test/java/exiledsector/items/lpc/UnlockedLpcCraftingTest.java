package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.crafting.ItemCrafting;
import exiledsector.items.crafting.ItemDisassembly;
import exiledsector.items.crafting.material.CraftingMaterialFamilies;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.crafting.material.TestCraftingMaterials;
import exiledsector.items.custody.SocketCustody;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.unlocked.UnlockedItemReforging;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class UnlockedLpcCraftingTest {

    private static final Predicate<ItemDefinition> ANY_UNIQUE = definition -> true;
    private static final String BASE_WING = "talon_wing";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final ItemStore store = new ItemStore();

    private static JSONObject row(String modifierId, String affix, String lines) throws Exception {
        return new JSONObject().put("id", modifierId).put("affix", affix).put("scopes", "unlocked_lpc").put("lines", lines)
                .put("name", "").put("tags", "strikecraft").put("weight", "500").put("requires", "");
    }

    @BeforeEach
    void install() throws Exception {
        UnlockedLpcFixtures.install(FakeWingSpec.wing(BASE_WING, WingRole.INTERCEPTOR));
        UnlockedLpcs.EFFECTS.register();
        UnlockedLpcs.POOL.register(new JSONArray()
                .put(row("UL_DAMAGE", "prefix", "UNLOCKED_LPC_WEAPON_DAMAGE_PERCENT:5:10"))
                .put(row("UL_SPEED", "prefix", "UNLOCKED_LPC_TOP_SPEED_PERCENT:5:10"))
                .put(row("UL_ARMOR", "prefix", "UNLOCKED_LPC_ARMOR_PERCENT:10:20"))
                .put(row("UL_REFIT", "suffix", "UNLOCKED_LPC_REFIT_TIME_MULT:5:10"))
                .put(row("UL_RANGE", "suffix", "UNLOCKED_LPC_ENGAGEMENT_RANGE_FLAT:200:400"))
                .put(row("UL_COST", "suffix", "UNLOCKED_LPC_ORDNANCE_POINT_COST_FLAT:1:3")));
        UnlockedLpcs.DEFINITIONS.register(new JSONArray());
        UnlockedLpcs.CATALOGUE.extendNanoswarms();
    }

    private UnlockedLpc lpc(String definitionId, String lpcUid, RolledModifier... modifiers) {
        UnlockedLpc lpc = (UnlockedLpc) store.add(new ItemData(definitionId, 1L));
        lpc.bind(BASE_WING, lpcUid);
        lpc.replaceExplicits(List.of(modifiers));
        UnlockedLpcSpecs.SPECS.track(lpc);
        return lpc;
    }

    private static RolledModifier prefix(String modifierId, String effectName) {
        return new RolledModifier(modifierId, ModifierSlot.PREFIX, List.of(new RolledLine(effectName, 5f)));
    }

    private static RolledModifier suffix(String modifierId, String effectName) {
        return new RolledModifier(modifierId, ModifierSlot.SUFFIX, List.of(new RolledLine(effectName, 5f)));
    }

    private static CraftingMaterials materialsHolding(Nanoswarm nanoswarm) {
        Map<String, Integer> storedCounts = new HashMap<>();
        storedCounts.put(nanoswarm.itemId(), 5);
        return TestCraftingMaterials.stored(storedCounts);
    }

    private Item use(Nanoswarm nanoswarm, Item item, long seed) {
        return ItemCrafting.use(nanoswarm, item, materialsHolding(nanoswarm), store, new Random(seed), ANY_UNIQUE, Set.of());
    }

    @Test
    void everyNanoswarmWorksOnLpcsAndTheyTakeForgeProgramsAndInfusedCrafting() {
        for (Nanoswarm nanoswarm : Nanoswarm.values()) {
            assertTrue(CraftingMaterialFamilies.appliesTo(nanoswarm, ItemType.LPC), nanoswarm.name());
        }
        assertTrue(UnlockedLpcs.SUPPORT.takesForgePrograms());
        assertTrue(UnlockedLpcs.SUPPORT.takesInfusedCrafting(null));
    }

    @Test
    void augmentingACommonLpcPastTwoModifiersMakesItRareUpToTheRareCap() {
        UnlockedLpc common = lpc(UnlockedLpcs.COMMON_ID, "aaa", prefix("UL_DAMAGE", "UNLOCKED_LPC_WEAPON_DAMAGE_PERCENT"));
        assertNotNull(use(Nanoswarm.AUGMENTATION, common, 1L));
        assertEquals(ItemRarity.COMMON, common.rarity());

        assertNotNull(use(Nanoswarm.AUGMENTATION, common, 2L));

        assertEquals(3, common.explicits().size());
        assertEquals(ItemRarity.RARE, common.rarity());
        assertEquals(ItemRarity.RARE, common.displayName().rarity());
        assertEquals(ItemRarity.RARE.color(), common.frameColor());
        assertNotNull(use(Nanoswarm.AUGMENTATION, common, 3L));
        assertEquals(4, common.explicits().size());
        assertFalse(ItemCrafting.canUse(Nanoswarm.AUGMENTATION, common, ANY_UNIQUE));
    }

    @Test
    void annullingARareLpcDownToTwoModifiersMakesItCommon() {
        UnlockedLpc rare = lpc(UnlockedLpcs.RARE_ID, "aaa", prefix("UL_DAMAGE", "UNLOCKED_LPC_WEAPON_DAMAGE_PERCENT"),
                prefix("UL_SPEED", "UNLOCKED_LPC_TOP_SPEED_PERCENT"), suffix("UL_REFIT", "UNLOCKED_LPC_REFIT_TIME_MULT"));

        assertNotNull(use(Nanoswarm.ANNULMENT, rare, 1L));

        assertEquals(2, rare.explicits().size());
        assertEquals(ItemRarity.COMMON, rare.rarity());
        assertEquals(ItemRarity.COMMON.color(), rare.frameColor());
    }

    @Test
    void aRareLpcCorruptedIntoCommonKeepsTwoModifiers() {
        UnlockedLpc rare = lpc(UnlockedLpcs.COMMON_ID, "aaa", prefix("UL_DAMAGE", "UNLOCKED_LPC_WEAPON_DAMAGE_PERCENT"),
                prefix("UL_SPEED", "UNLOCKED_LPC_TOP_SPEED_PERCENT"), suffix("UL_REFIT", "UNLOCKED_LPC_REFIT_TIME_MULT"),
                suffix("UL_RANGE", "UNLOCKED_LPC_ENGAGEMENT_RANGE_FLAT"));
        assertEquals(ItemRarity.RARE, rare.rarity());

        UnlockedLpc common = (UnlockedLpc) UnlockedItemReforging.becomeRare(store, rare, new Random(2L));

        assertEquals(ItemRarity.COMMON, common.rarity());
        assertEquals(2, common.explicits().size());
        assertEquals("aaa", common.lpcUid());
    }

    @Test
    void aCommonLpcCorruptedIntoRareGainsTwoModifiersAndKeepsItsWingAndUid() {
        UnlockedLpc common = lpc(UnlockedLpcs.COMMON_ID, "aaa", prefix("UL_DAMAGE", "UNLOCKED_LPC_WEAPON_DAMAGE_PERCENT"));

        UnlockedLpc rare = (UnlockedLpc) UnlockedItemReforging.becomeRare(store, common, new Random(2L));

        assertEquals(ItemRarity.RARE, rare.rarity());
        assertEquals(3, rare.explicits().size());
        assertEquals(BASE_WING, rare.baseWingId());
        assertEquals("aaa", rare.lpcUid());
    }

    @Test
    void specLinesReachThePrivateWing() {
        UnlockedLpc lpc = lpc(UnlockedLpcs.COMMON_ID, "aaa",
                new RolledModifier("UL_COST", ModifierSlot.SUFFIX, List.of(new RolledLine("UNLOCKED_LPC_ORDNANCE_POINT_COST_FLAT", 3f))));

        assertEquals(7f, UnlockedLpcSpecs.spec(lpc.lpcUid()).getOpCost(null));
        assertEquals(10f, UnlockedLpcSpecs.baseSpec(BASE_WING).getOpCost(null));
    }

    @Test
    void anLpcFittedInAnOwnedCarriersBayIsNotDisassembledButCraftingItemsStillChangeIt() {
        UnlockedLpc lpc = lpc(UnlockedLpcs.COMMON_ID, "aaa", prefix("UL_DAMAGE", "UNLOCKED_LPC_WEAPON_DAMAGE_PERCENT"));
        ShipVariantAPI carrier = TestVariant.variant().wings(lpc.specId()).build();
        FleetMemberAPI ship = TestMember.member("carrier").variant(carrier).build();
        when(game.playerFleetData().getMembersListCopy()).thenReturn(List.of(ship));
        Object specBefore = UnlockedLpcSpecs.spec(lpc.lpcUid());

        assertEquals(0, ItemDisassembly.disassemble(lpc, TestCraftingMaterials.stored(new HashMap<>()), store, Map.of()));
        assertSame(lpc, use(Nanoswarm.AUGMENTATION, lpc, 1L));
        SocketCustody.itemChanged(lpc);

        assertSame(lpc, store.find(lpc.id()));
        assertEquals(2, lpc.explicits().size());
        assertNotSame(specBefore, UnlockedLpcSpecs.spec(lpc.lpcUid()));
        assertTrue(SocketCustody.isMountedRightNow(lpc));
    }
}
