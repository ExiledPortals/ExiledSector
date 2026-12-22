package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.thoughtworks.xstream.XStream;
import exiledsector.TestSaves;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStatPool;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.crafting.ItemCrafting;
import exiledsector.items.crafting.ItemDisassembly;
import exiledsector.items.crafting.material.CraftingMaterialFamilies;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.crafting.material.TestCraftingMaterials;
import exiledsector.items.custody.SocketCustody;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.unlocked.UnlockedFixtures;
import exiledsector.items.unlocked.UnlockedItemIndex;
import exiledsector.items.unlocked.UnlockedItemsDomain;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

import static exiledsector.items.weapon.UnlockedWeaponPools.BASE_WEAPON;
import static exiledsector.items.weapon.UnlockedWeaponPools.OTHER_BASE_WEAPON;
import static exiledsector.items.weapon.UnlockedWeaponPools.OTHER_UNIQUE;
import static exiledsector.items.weapon.UnlockedWeaponPools.UNIQUE;
import static exiledsector.items.weapon.UnlockedWeaponPools.prefix;
import static exiledsector.items.weapon.UnlockedWeaponPools.suffix;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class UnlockedWeaponCraftingTest {

    private static final Predicate<ItemDefinition> ANY_UNIQUE = definition -> true;
    private static final Set<Nanoswarm> MAY_CHANGE_DEFINITION = EnumSet.of(Nanoswarm.CORRUPTION, Nanoswarm.METAMORPH);

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final ItemStore store = new ItemStore();
    private UnlockedFixtures.MapRegistry<WeaponSpecAPI> registry;

    @BeforeEach
    void installWeapons() throws Exception {
        registry = UnlockedWeaponFixtures.install(TestWeaponSpec.weapon(BASE_WEAPON).build(), TestWeaponSpec.weapon(OTHER_BASE_WEAPON).build());
        UnlockedWeaponPools.install();
        UnlockedWeapons.CATALOGUE.extendNanoswarms();
    }

    private UnlockedWeapon common(String weaponUid) {
        return UnlockedWeaponPools.weapon(store, UnlockedWeapons.COMMON_ID, weaponUid, prefix(0));
    }

    private UnlockedWeapon rare(String weaponUid) {
        return UnlockedWeaponPools.weapon(store, UnlockedWeapons.RARE_ID, weaponUid, prefix(0), prefix(1), suffix(0));
    }

    private UnlockedWeapon unique(String weaponUid) {
        return UnlockedWeaponPools.weapon(store, UNIQUE, weaponUid);
    }

    private static CraftingMaterials materialsHolding(Nanoswarm nanoswarm) {
        Map<String, Integer> storedCounts = new HashMap<>();
        storedCounts.put(nanoswarm.itemId(), 5);
        return TestCraftingMaterials.stored(storedCounts);
    }

    private Item use(Nanoswarm nanoswarm, Item weapon, long seed) {
        return ItemCrafting.use(nanoswarm, weapon, materialsHolding(nanoswarm), store, new Random(seed), ANY_UNIQUE, Set.of());
    }

    @Test
    void everyNanoswarmWorksOnWeapons() {
        for (Nanoswarm nanoswarm : Nanoswarm.values()) {
            assertTrue(CraftingMaterialFamilies.appliesTo(nanoswarm, ItemType.WEAPON), nanoswarm.name());
        }
    }

    @Test
    void onlyCorruptionOrMetamorphChangeTheDefinition() {
        Map<Nanoswarm, Set<ItemRarity>> usableOn = new HashMap<>();
        int weaponCount = 0;
        for (Nanoswarm nanoswarm : Nanoswarm.values()) {
            for (UnlockedWeapon weapon : List.of(common("c" + weaponCount), rare("r" + weaponCount), unique("u" + weaponCount))) {
                weaponCount++;
                ItemRarity before = weapon.rarity();
                String definitionBefore = weapon.definitionId();
                if (!ItemCrafting.canUse(nanoswarm, weapon, ANY_UNIQUE)) {
                    continue;
                }
                Item result = use(nanoswarm, weapon, 7L);
                assertNotNull(result, nanoswarm + " on " + before);
                usableOn.computeIfAbsent(nanoswarm, unused -> EnumSet.noneOf(ItemRarity.class)).add(before);
                if (!MAY_CHANGE_DEFINITION.contains(nanoswarm)) {
                    assertEquals(definitionBefore, result.definitionId(), nanoswarm + " on " + before);
                }
            }
        }
        assertEquals(EnumSet.of(ItemRarity.COMMON, ItemRarity.RARE), usableOn.get(Nanoswarm.AUGMENTATION));
        assertEquals(EnumSet.of(ItemRarity.COMMON, ItemRarity.RARE), usableOn.get(Nanoswarm.RESHAPING));
        assertEquals(EnumSet.of(ItemRarity.COMMON, ItemRarity.RARE), usableOn.get(Nanoswarm.ANNULMENT));
        assertEquals(EnumSet.of(ItemRarity.COMMON, ItemRarity.RARE, ItemRarity.UNIQUE), usableOn.get(Nanoswarm.TUNING));
        assertEquals(EnumSet.of(ItemRarity.RARE), usableOn.get(Nanoswarm.IMMUTABLE));
        assertEquals(EnumSet.of(ItemRarity.UNIQUE), usableOn.get(Nanoswarm.METAMORPH));
        assertEquals(EnumSet.of(ItemRarity.COMMON, ItemRarity.RARE, ItemRarity.UNIQUE), usableOn.get(Nanoswarm.CORRUPTION));
        assertEquals(EnumSet.of(ItemRarity.COMMON, ItemRarity.RARE, ItemRarity.UNIQUE), usableOn.get(Nanoswarm.REPLICATION));
        assertNull(usableOn.get(Nanoswarm.FUNDAMENTAL), "a weapon without implicits has no fundamentals to reroll");
    }

    @Test
    void theAdvancedSearchListsEveryWeaponModifierUnderTheWeaponsChip() {
        List<String> weaponStats = ItemStatPool.stats(List.of(), List.of(ItemType.WEAPON));

        assertTrue(weaponStats.containsAll(UnlockedWeaponPools.PREFIX_LINES), weaponStats.toString());
        assertTrue(weaponStats.containsAll(UnlockedWeaponPools.SUFFIX_LINES), weaponStats.toString());
        assertTrue(weaponStats.contains(UnlockedWeaponPools.UNIQUE_LINE), weaponStats.toString());
    }

    @Test
    void augmentingACommonWeaponPastTwoModifiersMakesItRareUpToTheRareCap() {
        UnlockedWeapon weapon = common("aaa");
        assertNotNull(use(Nanoswarm.AUGMENTATION, weapon, 1L));
        assertEquals(ItemRarity.COMMON, weapon.rarity());

        assertNotNull(use(Nanoswarm.AUGMENTATION, weapon, 2L));

        assertEquals(3, weapon.explicits().size());
        assertEquals(ItemRarity.RARE, weapon.rarity());
        assertEquals(ItemRarity.RARE, weapon.displayName().rarity());
        assertEquals(ItemRarity.RARE.color(), weapon.frameColor());
        assertEquals(UnlockedWeapons.COMMON_ID, weapon.definitionId());
        assertNotNull(use(Nanoswarm.AUGMENTATION, weapon, 3L));
        assertEquals(4, weapon.explicits().size());
        assertFalse(ItemCrafting.canUse(Nanoswarm.AUGMENTATION, weapon, ANY_UNIQUE));
    }

    @Test
    void annullingARareWeaponDownToTwoModifiersMakesItCommon() {
        UnlockedWeapon weapon = rare("aaa");

        assertNotNull(use(Nanoswarm.ANNULMENT, weapon, 1L));

        assertEquals(2, weapon.explicits().size());
        assertEquals(ItemRarity.COMMON, weapon.rarity());
        assertEquals(ItemRarity.COMMON, weapon.displayName().rarity());
        assertEquals(ItemRarity.COMMON.color(), weapon.frameColor());
        assertTrue(ItemCrafting.canUse(Nanoswarm.AUGMENTATION, weapon, ANY_UNIQUE));
    }

    @Test
    void weaponsSavedUnderEitherOldDefinitionReadTheirRarityFromTheModifierCount() {
        XStream xstream = TestSaves.withItemAliases();
        new UnlockedItemsDomain().configureXStream(xstream);
        UnlockedWeapon savedRare = UnlockedWeaponPools.weapon(store, UnlockedWeapons.RARE_ID, "aaa", prefix(0), suffix(0));
        UnlockedWeapon savedCommon = UnlockedWeaponPools.weapon(store, UnlockedWeapons.COMMON_ID, "bbb", prefix(0), prefix(1), suffix(0));

        UnlockedWeapon loadedRare = (UnlockedWeapon) xstream.fromXML(xstream.toXML(savedRare));
        UnlockedWeapon loadedCommon = (UnlockedWeapon) xstream.fromXML(xstream.toXML(savedCommon));

        assertEquals(UnlockedWeapons.RARE_ID, loadedRare.definitionId());
        assertEquals(ItemRarity.COMMON, loadedRare.rarity());
        assertEquals(UnlockedWeapons.COMMON_ID, loadedCommon.definitionId());
        assertEquals(ItemRarity.RARE, loadedCommon.rarity());
    }

    @Test
    void uniquesStayUniqueAndTakeNoAugmentation() {
        UnlockedWeapon weapon = unique("aaa");

        assertEquals(ItemRarity.UNIQUE, weapon.rarity());
        assertFalse(ItemCrafting.canUse(Nanoswarm.AUGMENTATION, weapon, ANY_UNIQUE));
        assertFalse(ItemCrafting.canUse(Nanoswarm.ANNULMENT, weapon, ANY_UNIQUE));
    }

    @Test
    void metamorphKeepsTheBaseWeapon() {
        UnlockedWeapon weapon = unique("aaa");

        Item result = use(Nanoswarm.METAMORPH, weapon, 3L);

        UnlockedWeapon metamorphed = (UnlockedWeapon) result;
        assertEquals(OTHER_UNIQUE, metamorphed.definitionId());
        assertEquals(BASE_WEAPON, metamorphed.baseWeaponId());
        assertEquals("aaa", metamorphed.weaponUid());
    }

    @Test
    void metamorphNeedsAnotherUniqueOnTheSameBaseWeapon() {
        UnlockedWeapon foreign = UnlockedWeaponPools.weapon(store, UnlockedWeaponPools.FOREIGN_UNIQUE, "aaa");

        assertFalse(ItemCrafting.canUse(Nanoswarm.METAMORPH, foreign, ANY_UNIQUE));
    }

    @Test
    void aCorruptedWeaponIsLockedFromCraftingItems() {
        UnlockedWeapon weapon = common("aaa");
        weapon.corrupt(CorruptionOutcome.NOTHING);

        for (Nanoswarm nanoswarm : Nanoswarm.values()) {
            assertFalse(ItemCrafting.canUse(nanoswarm, weapon, ANY_UNIQUE), nanoswarm.name());
        }
    }

    @Test
    void everyChangeRebuildsTheWeaponsSpecAtOnce() {
        UnlockedWeapon weapon = common("aaa");
        Object specBefore = registry.find(weapon.specId());

        use(Nanoswarm.AUGMENTATION, weapon, 1L);
        SocketCustody.itemChanged(weapon);

        assertNotSame(specBefore, registry.find(weapon.specId()));
    }

    @Test
    void aReplicatedWeaponGetsItsOwnSpec() {
        UnlockedWeapon weapon = common("aaa");

        UnlockedWeapon copy = (UnlockedWeapon) use(Nanoswarm.REPLICATION, weapon, 1L);
        SocketCustody.itemChanged(copy);

        assertNotNull(registry.find(copy.specId()));
        assertFalse(copy.weaponUid().equals(weapon.weaponUid()));
    }

    @Test
    void disassemblyReturnsFeedstockByRarityAndRemovesTheRecordButKeepsTheSpec() {
        for (UnlockedWeapon weapon : List.of(common("aaa"), rare("bbb"), unique("ccc"))) {
            Map<String, Integer> storedCounts = new HashMap<>();

            int gained = ItemDisassembly.disassemble(weapon, TestCraftingMaterials.stored(storedCounts), store, Map.of());

            assertEquals(weapon.rarity().disassemblyFeedstock(), gained);
            assertEquals(gained, storedCounts.get(ItemDisassembly.FEEDSTOCK_ITEM_ID));
            assertNull(store.find(weapon.id()));
            assertTrue(UnlockedItemIndex.shared().contains(UnlockedItemIndex.UNTAGGED_FAMILY, weapon.weaponUid()));
            assertNotNull(registry.find(weapon.specId()));
        }
    }

    @Test
    void aMountedWeaponIsNotDisassembled() {
        UnlockedWeapon weapon = common("aaa");
        weapon.mountOn("ship");

        assertEquals(0, ItemDisassembly.disassemble(weapon, TestCraftingMaterials.stored(new HashMap<>()), store, Map.of()));

        assertSame(weapon, store.find(weapon.id()));
    }

    @Test
    void aWeaponSittingOnAnOwnedModuleIsNeitherDisassembledNorCorruptedEvenWhenItsRecordSaysStored() {
        UnlockedWeapon weapon = common("aaa");
        ShipVariantAPI moduleVariant = TestVariant.variant().weapon("WS0", TestWeaponSpec.weapon(weapon.specId()).build()).build();
        FleetMemberAPI station = TestMember.member("station").variant(TestVariant.variant().module("MODULE", moduleVariant).build()).build();
        when(game.playerFleetData().getMembersListCopy()).thenReturn(List.of(station));

        assertEquals(0, ItemDisassembly.disassemble(weapon, TestCraftingMaterials.stored(new HashMap<>()), store, Map.of()));
        assertNull(use(Nanoswarm.CORRUPTION, weapon, 1L));

        assertSame(weapon, store.find(weapon.id()));
        assertFalse(weapon.corrupted());
        assertTrue(SocketCustody.isMountedRightNow(weapon));
    }
}
