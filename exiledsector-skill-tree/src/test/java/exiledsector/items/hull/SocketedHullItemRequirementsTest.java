package exiledsector.items.hull;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.effects.ShipEffectContext;
import exiledsector.effects.SkillTreeEffectSource;
import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.TestItemRows;
import exiledsector.items.crafting.ItemCrafting;
import exiledsector.items.custody.SocketCustody;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.AllocatedSkillEffects;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.fighter.FighterSkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class SocketedHullItemRequirementsTest {

    private static final String SHIP_ID = "ship";
    private static final String SOCKET_ID = "socket_1";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private ItemStore store;
    private ShipSkillData shipData;

    @BeforeEach
    void setUp() throws Exception {
        store = ItemStore.get();
        TestItemRows.register(new JSONArray()
                .put(HullItemRows.uniqueRow("emitter", "shield_generator", "HULL_PERCENT:10:10"))
                .put(HullItemRows.uniqueRow("deck", "flight_deck", "HULL_PERCENT:10:10"))
                .put(HullItemRows.uniqueRow("deck_crew", "flight_deck", "HULL_PERCENT:10:10; FIGHTER_BAYS_FLAT:1:1"))
                .put(HullItemRows.uniqueRow("officer", "bridge", "HULL_PERCENT:10:10")));
        shipData = new ShipSkillData();
        SkillType socketType = new SkillType.Builder("socket_type", "Socket", "", SkillTier.SOCKET).build();
        ShipTrees.allocate(shipData, TestTrees.node(SOCKET_ID, socketType), 1);
        ShipSkillDataManager.put(SHIP_ID, shipData);
    }

    private Item socketed(String definitionId) {
        Item item = store.add(ItemDefinitions.get(definitionId), 1L);
        shipData.socketItem(SOCKET_ID, item.id());
        return item;
    }

    private static ShipVariantAPI variant(ShieldType shieldType, int fighterBays) {
        ShipHullSpecAPI hullSpec = TestHullSpec.hullSpec("test_hull").hullSize(HullSize.CRUISER).shieldType(shieldType).build();
        when(hullSpec.getFighterBays()).thenReturn(fighterBays);
        return TestVariant.variant().hullSpec(hullSpec).build();
    }

    private List<SkillEffect> appliedEffects(ShipVariantAPI variant) {
        SkillTreeEffectSource.INSTANCE.beforeStatsApplied(new ShipEffectContext(shipData, null, variant, HullSize.CRUISER));
        return AllocatedSkillEffects.forData(shipData, HullSize.CRUISER);
    }

    @Test
    void aShieldGeneratorItemDoesNothingWhileAHullModRemovesTheShieldsAndComesBackWithThem() {
        socketed("emitter");
        ShipVariantAPI variant = variant(ShieldType.FRONT, 0);
        assertTrue(appliedEffects(variant).contains(DefenseSkillEffect.HULL_PERCENT));

        variant.addMod(HullMods.SHIELD_SHUNT);

        assertFalse(appliedEffects(variant).contains(DefenseSkillEffect.HULL_PERCENT));
        assertEquals("req_shields", SocketedHullItemRequirements.unmetRequirement(shipData, variant, SOCKET_ID));
        assertEquals(SOCKET_ID, shipData.getSocketedItems().keySet().iterator().next(), "the item stays socketed");

        variant.removeMod(HullMods.SHIELD_SHUNT);

        assertTrue(appliedEffects(variant).contains(DefenseSkillEffect.HULL_PERCENT));
        assertNull(SocketedHullItemRequirements.unmetRequirement(shipData, variant, SOCKET_ID));
    }

    @Test
    void aShieldGeneratorItemDoesNothingWhileANodeRemovesTheShields() {
        socketed("emitter");
        ShipVariantAPI variant = variant(ShieldType.FRONT, 0);
        SkillType shieldsOff = TestTrees.typeWithEffect("shields_off", "Shields Off", SkillTier.SMALL, ShieldSkillEffect.REMOVE_SHIELD, 1f);
        SkillNode shieldsOffNode = TestTrees.node("shields_off_node", shieldsOff);
        ShipTrees.allocate(shipData, shieldsOffNode, 1);

        assertFalse(appliedEffects(variant).contains(DefenseSkillEffect.HULL_PERCENT));

        ShipTrees.deallocate(shipData, shieldsOffNode);

        assertTrue(appliedEffects(variant).contains(DefenseSkillEffect.HULL_PERCENT));
    }

    @Test
    void aFlightDeckItemDoesNothingOnceAHullModRemovesTheBays() {
        socketed("deck");
        ShipVariantAPI variant = variant(ShieldType.NONE, 2);
        assertTrue(appliedEffects(variant).contains(DefenseSkillEffect.HULL_PERCENT));

        variant.addMod(HullMods.CONVERTED_BAY);

        assertFalse(appliedEffects(variant).contains(DefenseSkillEffect.HULL_PERCENT));
        assertEquals("req_strikecraft_bays", SocketedHullItemRequirements.unmetRequirement(shipData, variant, SOCKET_ID));
    }

    @Test
    void aFlightDeckItemsOwnBayLineNeverMeetsItsOwnRequirement() {
        socketed("deck_crew");
        ShipVariantAPI bayless = variant(ShieldType.NONE, 0);

        List<SkillEffect> applied = appliedEffects(bayless);

        assertFalse(applied.contains(FighterSkillEffect.FIGHTER_BAYS_FLAT));
        assertFalse(applied.contains(DefenseSkillEffect.HULL_PERCENT));
        assertTrue(appliedEffects(variant(ShieldType.NONE, 1)).contains(FighterSkillEffect.FIGHTER_BAYS_FLAT));
    }

    @Test
    void anItemCraftedIntoASectionTheShipCannotTakeStopsApplyingWhileStillSocketed() {
        Item officer = socketed("officer");
        ShipVariantAPI shieldless = variant(ShieldType.NONE, 0);
        assertTrue(appliedEffects(shieldless).contains(DefenseSkillEffect.HULL_PERCENT));

        Item emitter = ItemCrafting.metamorph(store, officer, new Random(1L), definition -> definition.id().equals("emitter"));
        assertNotNull(emitter);
        SocketCustody.markHostsChanged(emitter);

        assertEquals(officer.id(), shipData.getSocketedItem(SOCKET_ID));
        assertFalse(appliedEffects(shieldless).contains(DefenseSkillEffect.HULL_PERCENT));
        assertEquals("req_shields", SocketedHullItemRequirements.unmetRequirement(shipData, shieldless, SOCKET_ID));
    }

    @Test
    void theEffectSourceCacheKeyChangesWithTheFitsHullMods() {
        ShipVariantAPI variant = variant(ShieldType.FRONT, 0);
        ShipEffectContext context = new ShipEffectContext(shipData, null, variant, HullSize.CRUISER);
        Object before = SkillTreeEffectSource.INSTANCE.cacheKey(context);

        variant.addMod(HullMods.SHIELD_SHUNT);

        assertNotEquals(before, SkillTreeEffectSource.INSTANCE.cacheKey(context));
    }
}
