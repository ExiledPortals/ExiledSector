package exiledsector.items.hull;

import exiledsector.items.HullItem;
import exiledsector.items.HullItemOrigin;
import exiledsector.items.HullItemType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.effects.SkillTreeEffectSource;
import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.TestItemRows;
import exiledsector.items.subroutine.SocketTreeFixture;
import exiledsector.items.subroutine.SubroutineDefinitions;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.SocketedItem;
import exiledsector.skills.SocketedItemScaling;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.special.SlotItemEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static exiledsector.skills.TestTrees.placed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HullItemEffectsTest {

    private static final float TOLERANCE = 1e-4f;

    @RegisterExtension
    final SocketTreeFixture socketTree = new SocketTreeFixture();

    private SkillNode firstSocket;
    private SkillNode secondSocket;
    private SkillNode tuning;
    private SkillNode platingFocus;

    @BeforeEach
    void setUp() throws Exception {
        SlotItemEffect platingItemEffect = SlotItemEffect.register(HullItemType.ARMOR_PLATING.id(),
                HullItemType.ARMOR_PLATING::displayName);
        SkillTree.registerType(type("socket_type", SkillTier.SOCKET, DefenseSkillEffect.HULL_PERCENT, 2f));
        SkillTree.registerType(type("tuning", SkillTier.SMALL, SpecialSkillEffect.SOCKETED_HULL_ITEM_EFFECT_PERCENT, 100f));
        SkillTree.registerType(type("plating_focus", SkillTier.SMALL, platingItemEffect, 50f));
        firstSocket = placed("socket_1", "socket_type", 0f, 0f);
        secondSocket = placed("socket_2", "socket_type", 9000f, 0f);
        tuning = placed("tuning", "tuning", 18000f, 0f);
        platingFocus = placed("plating_focus", "plating_focus", 27000f, 0f);
        JSONArray rows = new JSONArray()
                .put(HullItemRows.uniqueRow("warranty", "bridge", "TARGETED_HULL_ITEM_EFFECT_PERCENT:100:100"))
                .put(HullItemRows.uniqueRow("tally", "reactor", "HIGHEST_AFFINITY_FLAT_PER_S_MOD:1:1"));
        for (HullItemType section : HullItemType.sections()) {
            rows.put(HullItemRows.uniqueRow(itemFor(section), section.id(), "HULL_PERCENT:10:10"));
        }
        TestItemRows.register(rows);
    }

    private static String itemFor(HullItemType section) {
        return "item_" + section.id();
    }

    private static SkillType type(String id, SkillTier tier, SkillEffect effect, float magnitude) {
        return new SkillType.Builder(id, id, "a.png", tier).effects(List.of(new SkillTypeEffect(effect, magnitude))).build();
    }

    private static Item owned(String definitionId, long seed) {
        return ItemStore.get().add(ItemDefinitions.get(definitionId), seed);
    }

    private ShipSkillData shipWith(Item inFirstSocket, SkillNode... allocated) {
        ShipSkillData shipData = new ShipSkillData();
        ShipTrees.allocate(shipData, firstSocket, 0);
        ShipTrees.allocate(shipData, secondSocket, 0);
        for (SkillNode node : allocated) {
            ShipTrees.allocate(shipData, node, 0);
        }
        shipData.socketItem(firstSocket.getId(), inFirstSocket.id());
        return shipData;
    }

    private static float hullItemTotal(List<EffectContribution> contributions, SkillEffect effect) {
        return SocketedItemScaling.withScaledItems(contributions).stream()
                .filter(contribution -> contribution.origin() instanceof HullItemOrigin)
                .flatMap(contribution -> contribution.effects().stream()).filter(applied -> applied.effect() == effect)
                .map(SkillTypeEffect::magnitude).reduce(0f, Float::sum);
    }

    private static float hullItemTotal(ShipSkillData shipData, SkillEffect effect) {
        return hullItemTotal(SkillTreeEffectSource.contributions(shipData, HullSize.CRUISER), effect);
    }

    @Test
    void aSocketedHullItemsLinesComeThroughItsSocketKeyedByItsSection() {
        Item plating = owned(itemFor(HullItemType.ARMOR_PLATING), 1L);

        List<EffectContribution> contributions = SkillTreeEffectSource.contributions(shipWith(plating), HullSize.CRUISER);

        EffectContribution itemContribution = contributions.stream().filter(contribution -> contribution.origin() instanceof HullItemOrigin)
                .findFirst().orElseThrow();
        HullItemOrigin origin = (HullItemOrigin) itemContribution.origin();
        assertEquals(SocketedItem.Category.SECTION_ITEM, origin.category());
        assertEquals(HullItemType.ARMOR_PLATING.id(), origin.slotId());
        assertEquals(firstSocket.getId(), origin.socket().node().getId());
        assertEquals("exiledSector_skill_socket_1_hullItem_", itemContribution.modIdPrefix());
        assertEquals(10f, hullItemTotal(contributions, DefenseSkillEffect.HULL_PERCENT), TOLERANCE);
    }

    @Test
    void aSubroutineScalesAsASubroutineWithNoSectionSlotOrTarget() throws Exception {
        TestItemRows.register(new JSONArray().put(new JSONObject().put("id", "cache").put("name", "cache").put("rarity", "10")
                .put(SubroutineDefinitions.SUBROUTINE_KIND_COLUMN, SubroutineKind.MODSPEC_CACHE.id())));

        HullItemOrigin origin = new HullItemOrigin(null, (HullItem) owned("cache", 1L));

        assertEquals(SocketedItem.Category.SUBROUTINE, origin.category());
        assertNull(origin.slotId());
        assertNull(origin.targetSlotId());
    }

    @Test
    void componentTuningAndASectionsItemEffectScaleSocketedHullItems() {
        Item plating = owned(itemFor(HullItemType.ARMOR_PLATING), 1L);
        Item bridge = owned(itemFor(HullItemType.BRIDGE), 2L);

        assertEquals(20f, hullItemTotal(shipWith(plating, tuning), DefenseSkillEffect.HULL_PERCENT), TOLERANCE);
        assertEquals(15f, hullItemTotal(shipWith(plating, platingFocus), DefenseSkillEffect.HULL_PERCENT), TOLERANCE);
        assertEquals(25f, hullItemTotal(shipWith(plating, tuning, platingFocus), DefenseSkillEffect.HULL_PERCENT), TOLERANCE);
        assertEquals(10f, hullItemTotal(shipWith(bridge, platingFocus), DefenseSkillEffect.HULL_PERCENT), TOLERANCE);
    }

    @Test
    void aTargetingItemScalesOnlyTheItemInTheSectionItTargets() {
        SectionItem warranty = (SectionItem) owned("warranty", 7L);
        HullItemType target = warranty.targetSection();
        HullItemType other = HullItemType.sections().stream().filter(section -> section != target && section != HullItemType.BRIDGE).findFirst().orElseThrow();
        assertNotEquals(HullItemType.BRIDGE, target);

        ShipSkillData targeted = shipWith(warranty);
        targeted.socketItem(secondSocket.getId(), owned(itemFor(target), 1L).id());
        ShipSkillData untargeted = shipWith(warranty);
        untargeted.socketItem(secondSocket.getId(), owned(itemFor(other), 2L).id());

        assertEquals(target.id(), new HullItemOrigin(null, warranty).targetSlotId());
        assertEquals(20f, hullItemTotal(targeted, DefenseSkillEffect.HULL_PERCENT), TOLERANCE);
        assertEquals(10f, hullItemTotal(untargeted, DefenseSkillEffect.HULL_PERCENT), TOLERANCE);
    }

    @Test
    void perSModLinesCountTheShipsSMods() {
        ShipSkillData shipData = shipWith(owned("tally", 1L));

        assertEquals(3f, hullItemTotal(SkillTreeEffectSource.contributions(shipData, HullSize.CRUISER, 3), SpecialSkillEffect.HIGHEST_AFFINITY_FLAT_PER_S_MOD),
                TOLERANCE);
        assertEquals(0f, hullItemTotal(SkillTreeEffectSource.contributions(shipData, HullSize.CRUISER, 0), SpecialSkillEffect.HIGHEST_AFFINITY_FLAT_PER_S_MOD),
                TOLERANCE);
    }

    @Test
    void socketingAndUnsocketingAHullItemChangesTheShipsRevision() {
        Item plating = owned(itemFor(HullItemType.ARMOR_PLATING), 1L);
        ShipSkillData shipData = shipWith(plating);
        int socketedRevision = shipData.revision();

        shipData.unsocketItem(firstSocket.getId());

        assertNotEquals(socketedRevision, shipData.revision());
        assertTrue(SkillTreeEffectSource.contributions(shipData, HullSize.CRUISER).stream().noneMatch(contribution -> contribution.origin() instanceof HullItemOrigin));
    }
}
