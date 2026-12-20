package exiledsector.items.weapon;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTraits;
import exiledsector.items.ItemType;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.drop.ItemChances;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.loot.DropType;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import exiledsector.ui.cargo.LootAlert;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UnlockedWeaponDropsTest {

    private static final int DRAWS = 20000;
    private static final ItemChances DOUBLED_RARITY = ItemChances.BASE.plusRarityPercent(DropType.ITEM, 100f);
    private static final ItemChances CERTAIN_UNIQUE = ItemChances.BASE.plusRarityPercent(DropType.UNLOCKED_WEAPON, 1900f);

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final WeaponSpecAPI lightMortar = TestWeaponSpec.weapon("lightmortar").name("Light Mortar").ordnancePoints(4f).build();
    private final WeaponSpecAPI hellbore = TestWeaponSpec.weapon("hellbore").name("Hellbore Cannon").ordnancePoints(16f).build();
    private final WeaponSpecAPI systemGun = TestWeaponSpec.weapon("system_gun").hints(AIHints.SYSTEM).ordnancePoints(50f).build();
    private final WeaponSpecAPI noDropGun = TestWeaponSpec.weapon("no_drop_gun").tags(Tags.NO_DROP).ordnancePoints(50f).build();

    private UnlockedWeaponFixtures.MapRegistry install(JSONObject... uniqueRows) throws Exception {
        UnlockedWeaponFixtures.MapRegistry registry = UnlockedWeaponFixtures.install(lightMortar, hellbore, systemGun, noDropGun);
        JSONArray rows = new JSONArray();
        for (JSONObject row : uniqueRows) {
            rows.put(row);
        }
        UnlockedWeaponDefinitions.register(rows);
        List<ItemDefinition> definitions = new ArrayList<>(List.of(pooled(UnlockedWeaponDefinitions.COMMON_ID), pooled(UnlockedWeaponDefinitions.RARE_ID)));
        UnlockedWeaponDefinitions.uniqueIds().forEach(uniqueId -> definitions.add(ItemDefinitions.get(uniqueId)));
        ItemDefinitions.registerOwnType(ItemType.WEAPON, definitions);
        return registry;
    }

    private static ItemDefinition pooled(String definitionId) {
        return TestItemDefinition.definition(definitionId).type(ItemType.WEAPON)
                .prefixes(modifier(ModifierSlot.PREFIX, "HULL_MULT"), modifier(ModifierSlot.PREFIX, "ARMOR_PERCENT"))
                .suffixes(modifier(ModifierSlot.SUFFIX, "HULL_PERCENT"), modifier(ModifierSlot.SUFFIX, "SENSOR_PROFILE_PERCENT"))
                .build();
    }

    private static Modifier modifier(ModifierSlot slot, String effectName) {
        return Modifier.single(slot, ModifierLine.range(effectName, 5f, 10f));
    }

    private static JSONObject uniqueRow(String definitionId, String baseWeaponId, String source) throws Exception {
        return new JSONObject().put("id", definitionId).put("name", "Test Unique").put("base_weapon", baseWeaponId).put("icon", "")
                .put("description", "").put("lines", "").put("source", source).put("rarity", "1");
    }

    private static UnlockedWeaponDrops.Source mounts(Map<String, Integer> weaponMounts) {
        return new UnlockedWeaponDrops.Source(weaponMounts, "hegemony");
    }

    private static List<ItemData> roll(int dropCount, UnlockedWeaponDrops.Source source, ItemChances chances, long seed) {
        return UnlockedWeaponDrops.roll(dropCount, source, chances, definition -> true, new Random(seed));
    }

    private static Map<ItemRarity, Integer> rarityCounts(ItemChances chances) {
        Map<ItemRarity, Integer> counts = new EnumMap<>(ItemRarity.class);
        Random random = new Random(7L);
        for (int i = 0; i < DRAWS; i++) {
            counts.merge(UnlockedWeaponDrops.rollRarity(chances, random), 1, Integer::sum);
        }
        return counts;
    }

    @Test
    void beforeItemRaritySeventyInAHundredAreCommonTwentyFiveRareAndFiveUnique() {
        Map<ItemRarity, Integer> counts = rarityCounts(ItemChances.BASE);

        assertEquals(0.05f, UnlockedWeaponDrops.uniqueShare(ItemChances.BASE), 1e-6f);
        assertEquals(0.25f, UnlockedWeaponDrops.rareShare(ItemChances.BASE), 1e-6f);
        assertEquals(0.70, counts.get(ItemRarity.COMMON) / (double) DRAWS, 0.015);
        assertEquals(0.25, counts.get(ItemRarity.RARE) / (double) DRAWS, 0.015);
        assertEquals(0.05, counts.get(ItemRarity.UNIQUE) / (double) DRAWS, 0.006);
    }

    @Test
    void itemRarityRaisesTheRareAndUniqueSharesAndCommonTakesWhatIsLeft() {
        Map<ItemRarity, Integer> counts = rarityCounts(DOUBLED_RARITY);

        assertEquals(0.10f, UnlockedWeaponDrops.uniqueShare(DOUBLED_RARITY), 1e-6f);
        assertEquals(0.50f, UnlockedWeaponDrops.rareShare(DOUBLED_RARITY), 1e-6f);
        assertEquals(0.40, counts.get(ItemRarity.COMMON) / (double) DRAWS, 0.015);
        assertEquals(1f, UnlockedWeaponDrops.uniqueShare(CERTAIN_UNIQUE), 1e-6f);
        assertEquals(0f, UnlockedWeaponDrops.rareShare(CERTAIN_UNIQUE), 1e-6f);
    }

    @Test
    void withNoUniqueToPickAUniqueDropStaysRare() throws Exception {
        install();

        List<ItemData> drops = roll(50, mounts(Map.of("lightmortar", 1)), CERTAIN_UNIQUE, 3L);

        assertEquals(50, drops.size());
        assertTrue(drops.stream().allMatch(drop -> drop.definitionId().equals(UnlockedWeaponDefinitions.RARE_ID)));
        assertTrue(drops.stream().allMatch(drop -> drop.preview().rarity() == ItemRarity.RARE));
    }

    @Test
    void aUniqueDropIsBuiltOnItsOwnBaseWeaponWhateverTheFleetLost() throws Exception {
        install(uniqueRow("unique_hellbore", "hellbore", ""));

        List<ItemData> drops = roll(5, mounts(Map.of("lightmortar", 1)), CERTAIN_UNIQUE, 3L);

        assertEquals(5, drops.size());
        for (ItemData drop : drops) {
            assertEquals("unique_hellbore", drop.definitionId());
            assertEquals("hellbore", drop.traits().baseWeaponId());
        }
    }

    @Test
    void uniquesThatDropOnlyAtASiteNeverDropFromBattlesAndTheFleetsFactionDoublesItsOwn() throws Exception {
        install(uniqueRow("unique_hegemony", "hellbore", "faction:hegemony"), uniqueRow("unique_any", "hellbore", ""),
                uniqueRow("unique_site", "hellbore", "site:research_station"));
        Map<String, Integer> picks = new HashMap<>();
        Random random = new Random(5L);

        for (int i = 0; i < 9000; i++) {
            picks.merge(UnlockedWeaponDrops.pickUnique("hegemony", definition -> true, random).id(), 1, Integer::sum);
        }

        assertFalse(picks.containsKey("unique_site"));
        assertEquals(2.0, picks.get("unique_hegemony") / (double) picks.get("unique_any"), 0.15);
        assertNull(UnlockedWeaponDrops.pickUnique("hegemony", definition -> false, random));
    }

    @Test
    void theBaseWeaponIsPickedByOrdnancePointsFromTheEligibleWeaponsTheFleetLost() throws Exception {
        install();
        Map<String, Integer> weaponMounts = new LinkedHashMap<>();
        weaponMounts.put("lightmortar", 2);
        weaponMounts.put("hellbore", 1);
        weaponMounts.put("system_gun", 3);
        weaponMounts.put("no_drop_gun", 3);
        weaponMounts.put("removed_gun", 3);
        weaponMounts.put(UnlockedWeaponSpecs.specId("aaa"), 3);
        Map<String, Integer> picks = new HashMap<>();
        Random random = new Random(9L);

        for (int i = 0; i < 12000; i++) {
            picks.merge(UnlockedWeaponDrops.pickBaseWeapon(weaponMounts, random), 1, Integer::sum);
        }

        assertEquals(Set.of("lightmortar", "hellbore"), picks.keySet());
        assertEquals(2.0, picks.get("hellbore") / (double) picks.get("lightmortar"), 0.12);
    }

    @Test
    void aFleetThatLostNoEligibleWeaponDropsNoCommonOrRareWeapon() throws Exception {
        install();

        assertTrue(roll(20, mounts(Map.of("system_gun", 2, "no_drop_gun", 1)), ItemChances.BASE, 1L).isEmpty());
        assertTrue(roll(20, UnlockedWeaponDrops.Source.NONE, ItemChances.BASE, 1L).isEmpty());
    }

    @Test
    void theWeaponsMountedOnDestroyedShipsAndTheirModulesAreCounted() {
        FleetMemberAPI member = TestMember.member().variant(TestVariant.variant()
                .weapon("WS0001", lightMortar).weapon("WS0002", lightMortar).weapon("WS0003", hellbore)
                .module("MS0001", TestVariant.variant().weapon("WS0001", hellbore).build())
                .build()).build();
        Map<String, Integer> weaponMounts = new LinkedHashMap<>();

        UnlockedWeaponDrops.countMountedWeapons(member, weaponMounts);
        UnlockedWeaponDrops.countMountedWeapons(TestMember.member().fighterWing().build(), weaponMounts);

        assertEquals(Map.of("lightmortar", 2, "hellbore", 2), weaponMounts);
    }

    @Test
    void commonDropsRollOneOrTwoModifiersAndRareDropsThreeOrFour() throws Exception {
        install();
        Set<Integer> commonCounts = new HashSet<>();
        Set<Integer> rareCounts = new HashSet<>();

        for (ItemData drop : roll(400, mounts(Map.of("hellbore", 1)), DOUBLED_RARITY, 11L)) {
            Item preview = drop.preview();
            assertEquals("hellbore", drop.traits().baseWeaponId());
            (preview.rarity() == ItemRarity.RARE ? rareCounts : commonCounts).add(preview.explicits().size());
        }

        assertEquals(Set.of(1, 2), commonCounts);
        assertEquals(Set.of(3, 4), rareCounts);
    }

    @Test
    void aDroppedWeaponTravelsAsACargoItemThatKnowsItsBaseWeapon() throws Exception {
        install();
        ItemData drop = roll(1, mounts(Map.of("lightmortar", 1)), ItemChances.BASE, 2L).get(0);

        SpecialItemData special = drop.toSpecialItem();
        UnlockedWeapon preview = assertInstanceOf(UnlockedWeapon.class, ItemData.of(special).preview());

        assertEquals(ItemData.ITEM_ID, special.getId());
        assertEquals("lightmortar", preview.baseWeaponId());
        assertNull(preview.weaponUid());
        assertEquals("Light Mortar", preview.displayName().title());
        assertEquals("lightmortar", ItemData.of(preview).traits().baseWeaponId());
    }

    @Test
    void leftBehindLootLeavesNothingAndTakingItMakesTheRecordSpecAndIndexEntryOnce() throws Exception {
        UnlockedWeaponFixtures.MapRegistry registry = install();
        ItemStore.absorbStacksWith(UnlockedWeaponDrops.ABSORBER);
        ItemData drop = roll(1, mounts(Map.of("hellbore", 1)), ItemChances.BASE, 4L).get(0);
        int registeredBefore = registry.specsById.size();
        CargoStackAPI stack = mock(CargoStackAPI.class);
        when(stack.getSpecialDataIfSpecial()).thenReturn(drop.toSpecialItem());
        when(stack.getSize()).thenReturn(1f);
        CargoAPI loot = mock(CargoAPI.class);
        when(loot.getStacksCopy()).thenReturn(List.of(stack), List.of());
        ItemStore store = new ItemStore();

        assertEquals(registeredBefore, registry.specsById.size());
        assertTrue(UnlockedWeaponIndex.shared().entries().isEmpty());

        assertEquals(1, store.absorbFrom(loot));
        assertEquals(0, store.absorbFrom(loot));

        verify(loot).removeStack(stack);
        UnlockedWeapon weapon = assertInstanceOf(UnlockedWeapon.class, store.owned().get(0));
        assertEquals(1, store.owned().size());
        assertEquals("hellbore", weapon.baseWeaponId());
        assertEquals(List.of(new UnlockedWeaponIndex.Entry(weapon.weaponUid(), "hellbore")), UnlockedWeaponIndex.shared().entries());
        assertEquals(registeredBefore + 1, registry.specsById.size());
        assertTrue(registry.specsById.containsKey(weapon.specId()));
    }

    @Test
    void aWeaponThatCannotBeStoredStaysInTheLoot() throws Exception {
        install();
        ItemData orphan = roll(1, mounts(Map.of("hellbore", 1)), ItemChances.BASE, 4L).get(0)
                .withTraits(ItemTraits.ofBaseWeapon("removed_gun"));
        CargoStackAPI stack = mock(CargoStackAPI.class);
        when(stack.getSpecialDataIfSpecial()).thenReturn(orphan.toSpecialItem());
        when(stack.getSize()).thenReturn(1f);
        ItemStore store = new ItemStore();

        assertEquals(0, UnlockedWeaponDrops.absorb(store, mock(CargoAPI.class), stack));
        assertTrue(store.owned().isEmpty());
        assertNull(UnlockedWeaponDrops.absorb(store, mock(CargoAPI.class), mock(CargoStackAPI.class)));
    }

    @Test
    void rareAndUniqueDropsRaiseTheHullItemLootAlerts() throws Exception {
        install(uniqueRow("unique_hellbore", "hellbore", ""));
        ItemData common = roll(1, mounts(Map.of("hellbore", 1)), ItemChances.BASE.plusRarityPercent(DropType.ITEM, -100f), 1L).get(0);
        ItemData rare = UnlockedWeaponDrops.roll(1, mounts(Map.of("hellbore", 1)), CERTAIN_UNIQUE, definition -> false, new Random(1L)).get(0);
        ItemData unique = roll(1, mounts(Map.of("hellbore", 1)), CERTAIN_UNIQUE, 1L).get(0);

        assertNull(LootAlert.of(stackOf(common)));
        assertSame(LootAlert.STANDARD, LootAlert.of(stackOf(rare)));
        assertSame(LootAlert.VALUABLE, LootAlert.of(stackOf(unique)));
    }

    private static CargoStackAPI stackOf(ItemData drop) {
        CargoStackAPI stack = mock(CargoStackAPI.class);
        when(stack.getSpecialDataIfSpecial()).thenReturn(drop.toSpecialItem());
        return stack;
    }
}
