package exiledsector.items;

import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.Modifier;
import exiledsector.items.modifier.ModifierLine;
import exiledsector.items.modifier.ModifierSlot;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UniquePoolRepairTest {

    private static final Modifier ZEAL = new Modifier("zeal", ModifierSlot.PREFIX, List.of(ModifierLine.range("ARMOR_PERCENT", 30f, 50f)));
    private static final Modifier PENANCE = new Modifier("penance", ModifierSlot.PREFIX, List.of(ModifierLine.range("PEAK_CR_DURATION_PERCENT", -40f, -30f)));
    private static final Modifier VOW = new Modifier("vow", ModifierSlot.SUFFIX, List.of(ModifierLine.range("HULL_PERCENT", 5f, 5f)));
    private static final RolledModifier OWNED_PENANCE = new RolledModifier("penance", ModifierSlot.PREFIX,
            List.of(new RolledLine("PEAK_CR_DURATION_PERCENT", -35f)));
    private static final RolledModifier RETIRED_SPEED = new RolledModifier("speed", ModifierSlot.PREFIX,
            List.of(new RolledLine("TOP_SPEED_PERCENT", 30f)));
    private static final RolledModifier UNLOADED = new RolledModifier("unloaded", ModifierSlot.PREFIX,
            List.of(new RolledLine("NOT_A_LOADED_EFFECT", 10f)));

    private static void register(boolean unique, String mechanic) {
        TestItemDefinition cell = TestItemDefinition.definition("cell", HullItemType.BRIDGE).name("Cell").mechanic(mechanic);
        ItemDefinitions.register(List.of((unique ? cell.unique().uniqueModifiers(inUniqueSlot(ZEAL), inUniqueSlot(PENANCE), inUniqueSlot(VOW))
                : cell.prefixes(ZEAL, PENANCE).suffixes(VOW)).build()));
    }

    private static Modifier inUniqueSlot(Modifier modifier) {
        return new Modifier(modifier.id(), ModifierSlot.UNIQUE, modifier.lines());
    }

    private static List<String> modifierIds(Item item) {
        return item.explicits().stream().map(RolledModifier::modifierId).toList();
    }

    @Test
    void aUniqueFollowsItsCurrentPoolOnLoad() {
        register(true, null);
        Item owned = Item.create("cell_1", "cell", 7L, List.of(RETIRED_SPEED, OWNED_PENANCE));

        assertEquals(List.of("penance", "zeal", "vow"), modifierIds(owned));
        assertTrue(owned.explicits().stream().allMatch(modifier -> modifier.slot() == ModifierSlot.UNIQUE));
        assertEquals(OWNED_PENANCE.inSlot(ModifierSlot.UNIQUE), owned.explicits().get(0));
        float zeal = owned.explicits().get(1).lines().get(0).magnitude();
        assertTrue(zeal >= 30f && zeal <= 50f);
        assertEquals(5f, owned.explicits().get(2).lines().get(0).magnitude(), 0.001f);
        assertEquals(zeal, Item.create("cell_2", "cell", 7L, List.of(OWNED_PENANCE)).explicits().get(1).lines().get(0).magnitude(), 0.001f,
                "the added roll comes from the item's seed");
    }

    @Test
    void aFixedLineFollowsItsCurrentValueWhileVaryingRollsStay() {
        register(true, null);
        RolledModifier oldVow = new RolledModifier("vow", ModifierSlot.SUFFIX, List.of(new RolledLine("HULL_PERCENT", 3f)));
        Item owned = Item.create("cell_1", "cell", 7L, List.of(OWNED_PENANCE, oldVow));

        assertEquals(OWNED_PENANCE.inSlot(ModifierSlot.UNIQUE), owned.explicits().get(0));
        assertEquals(5f, owned.explicits().get(1).lines().get(0).magnitude(), 0.001f);
    }

    @Test
    void aSavedPrefixWhoseUniqueNowListsItsOwnCopyBecomesThatCopyAndKeepsItsRoll() {
        register(true, null);
        RolledModifier sharedZeal = new RolledModifier("zeal_shared", ModifierSlot.PREFIX, List.of(new RolledLine("ARMOR_PERCENT", 42f)));
        Item owned = Item.create("cell_1", "cell", 7L, List.of(OWNED_PENANCE, sharedZeal));

        assertEquals(new RolledModifier("zeal", ModifierSlot.UNIQUE, List.of(new RolledLine("ARMOR_PERCENT", 42f))), owned.explicits().get(1));
    }

    @Test
    void anImplicitSharingAUniqueLinesEffectKeepsItsOwnId() {
        register(true, null);
        RolledModifier implicit = new RolledModifier("armor_implicit", ModifierSlot.IMPLICIT, List.of(new RolledLine("ARMOR_PERCENT", 12f)));

        assertEquals(List.of(implicit), ItemDefinitions.get("cell").withCurrentIds(List.of(implicit)));
    }

    @Test
    void aModifierWhoseEffectNoLongerLoadsIsKept() {
        register(true, null);
        Item owned = Item.create("cell_1", "cell", 7L, List.of(UNLOADED, OWNED_PENANCE));

        assertEquals(List.of("unloaded", "penance", "zeal", "vow"), modifierIds(owned));
    }

    @Test
    void ordinaryAndOneOfItemsKeepTheirRolls() {
        register(false, null);
        assertEquals(List.of("speed", "penance"), modifierIds(Item.create("cell_1", "cell", 7L, List.of(RETIRED_SPEED, OWNED_PENANCE))));

        register(true, ItemDefinition.ONE_OF_MECHANIC);
        assertEquals(List.of("penance"), modifierIds(Item.create("cell_2", "cell", 7L, List.of(OWNED_PENANCE))));
    }
}
