package exiledsector.skills;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.items.ItemDefinition;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemStore;
import exiledsector.items.drop.NpcItems;
import exiledsector.items.hull.HullItem;
import exiledsector.items.hull.HullUpgradeEffectSource;
import exiledsector.items.hull.ShipSection;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipSectionsTest {

    private ShipSkillData shipData;

    @BeforeEach
    void setUp() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(definition("bridge_item", "bridge", "HULL_PERCENT:5:5"))
                .put(definition("emitter", "shield_generator", "HULL_PERCENT:10:10"))
                .put(definition("chip", "reactor", "HULL_PERCENT:20:20"))
                .put(uniqueDefinition("warranty", "bridge", "HULL_PERCENT:1:1; TARGETED_HULL_ITEM_EFFECT_PERCENT:100:100"))
                .put(definition("vault", "bridge", "HIGHEST_AFFINITY_FLAT_PER_S_MOD:3:3"))
                .put(definition("veteran", "bridge", "HULL_PERCENT:7:7").put("crew", "crewed"))
                .put(definition("core_link", "bridge", "HULL_PERCENT:7:7").put("crew", "automated"))
                .put(definition("specialists", "crew_quarters", "HULL_PERCENT:3:3")));
        shipData = new ShipSkillData();
        shipData.grantUnlockedSection("bridge");
        shipData.grantUnlockedSection("shield_generator");
        shipData.installInSection("bridge", NpcItems.id("bridge_item", 1L));
        shipData.installInSection("shield_generator", NpcItems.id("emitter", 2L));
    }

    private static JSONObject definition(String id, String kind, String prefixes) throws Exception {
        return new JSONObject().put("id", id).put("name", id).put("rarity", "10").put("prefixes", prefixes).put("section", kind);
    }

    private static JSONObject uniqueDefinition(String id, String kind, String lines) throws Exception {
        return new JSONObject().put("id", id).put("name", id).put("rarity", "10").put("unique", "true").put(ItemDefinition.UNIQUE_LINES_COLUMN, lines)
                .put("section", kind);
    }

    private static ShipProfile fit(ShieldType shieldType) {
        return ShipProfileFixture.of(HullSize.CRUISER, shieldType).baseArmor(1000f).build();
    }

    private static ShipProfile automatedFit() {
        return ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).baseArmor(1000f).automated(true).build();
    }

    private static float hullPercent(EffectTotals totals) {
        return totals.groups().get(0).totals().getOrDefault(DefenseSkillEffect.HULL_PERCENT, 0f);
    }

    @Test
    void everySocketedSectionItemCountsOnceWhenItsSocketIsActive() {
        List<ShipSections.UnlockedSection> slots = ShipSections.of(shipData, () -> fit(ShieldType.FRONT));
        EffectTotals totals = EffectTotals.of(HullUpgradeEffectSource.contributions(slots, HullSize.CRUISER, 0), 1f);

        assertEquals(2, slots.size());
        assertTrue(slots.stream().allMatch(ShipSections.UnlockedSection::active));
        assertEquals(15f, hullPercent(totals), 1e-4f);
        assertEquals(2, totals.contributions().size());
    }

    @Test
    void aRestrictedSocketTheCurrentFitFailsGoesInactiveAndStopsItsItem() {
        List<ShipSections.UnlockedSection> slots = ShipSections.of(shipData, () -> fit(ShieldType.NONE));

        assertTrue(slots.get(0).active());
        assertFalse(slots.get(1).active());
        assertEquals("req_shields", slots.get(1).unmetRequirement());
        assertEquals(5f, hullPercent(EffectTotals.of(HullUpgradeEffectSource.contributions(slots, HullSize.CRUISER, 0), 1f)), 1e-4f);
    }

    @Test
    void aCrewedItemAlreadyInstalledOnAShipThatBecameAutomatedGoesInactive() {
        shipData.installInSection("bridge", NpcItems.id("veteran", 5L));

        List<ShipSections.UnlockedSection> crewed = ShipSections.of(shipData, () -> fit(ShieldType.FRONT));
        List<ShipSections.UnlockedSection> automated = ShipSections.of(shipData, ShipSectionsTest::automatedFit);

        assertTrue(crewed.get(0).appliesItem());
        assertEquals(17f, hullPercent(EffectTotals.of(HullUpgradeEffectSource.contributions(crewed, HullSize.CRUISER, 0), 1f)), 1e-4f);
        assertFalse(automated.get(0).active());
        assertFalse(automated.get(0).appliesItem());
        assertEquals("req_crewed", automated.get(0).unmetRequirement());
        assertTrue(automated.get(1).active());
        assertEquals(10f, hullPercent(EffectTotals.of(HullUpgradeEffectSource.contributions(automated, HullSize.CRUISER, 0), 1f)), 1e-4f);
    }

    @Test
    void onlyItemsSuitedToTheShipsCrewPassTheSocketFilter() {
        HullItem veteran = (HullItem) ItemStore.lookup(NpcItems.id("veteran", 5L));
        HullItem coreLink = (HullItem) ItemStore.lookup(NpcItems.id("core_link", 6L));
        HullItem plain = (HullItem) ItemStore.lookup(NpcItems.id("bridge_item", 1L));

        assertTrue(HullItem.suitedTo(fit(ShieldType.FRONT)).test(veteran));
        assertFalse(HullItem.suitedTo(fit(ShieldType.FRONT)).test(coreLink));
        assertFalse(HullItem.suitedTo(automatedFit()).test(veteran));
        assertTrue(HullItem.suitedTo(automatedFit()).test(coreLink));
        assertTrue(HullItem.suitedTo(automatedFit()).test(plain));
    }

    @Test
    void crewQuartersUnlockedBeforeTheShipBecameAutomatedGoesInactive() {
        shipData.grantUnlockedSection("crew_quarters");
        shipData.installInSection("crew_quarters", NpcItems.id("specialists", 6L));

        List<ShipSections.UnlockedSection> automated = ShipSections.of(shipData, ShipSectionsTest::automatedFit);
        ShipSections.UnlockedSection quarters = automated.stream().filter(slot -> slot.section() == ShipSection.CREW_QUARTERS).findFirst().orElseThrow();

        assertFalse(quarters.active());
        assertEquals("req_crewed", quarters.unmetRequirement());
        assertEquals(15f, hullPercent(EffectTotals.of(HullUpgradeEffectSource.contributions(automated, HullSize.CRUISER, 0), 1f)), 1e-4f);
    }

    @Test
    void theFitIsOnlyWorkedOutForRestrictedSocketsAndAtMostOnce() {
        AtomicInteger fitRequests = new AtomicInteger();
        ShipSections.of(shipData, () -> {
            fitRequests.incrementAndGet();
            return fit(ShieldType.FRONT);
        });
        shipData.lockSection("shield_generator");
        shipData.grantUnlockedSection("reactor");
        ShipSections.of(shipData, () -> {
            fitRequests.incrementAndGet();
            return fit(ShieldType.FRONT);
        });

        assertEquals(1, fitRequests.get());
    }

    @Test
    void anItemOfTheWrongTypeInASocketDoesNothing() {
        shipData.installInSection("bridge", NpcItems.id("chip", 3L));

        List<ShipSections.UnlockedSection> slots = ShipSections.of(shipData, () -> fit(ShieldType.FRONT));

        assertFalse(slots.get(0).appliesItem());
        assertEquals(10f, hullPercent(EffectTotals.of(HullUpgradeEffectSource.contributions(slots, HullSize.CRUISER, 0), 1f)), 1e-4f);
    }

    @Test
    void theBonusMultiplierScalesSectionItems() {
        List<ShipSections.UnlockedSection> slots = ShipSections.of(shipData, () -> fit(ShieldType.FRONT));

        assertEquals(30f, hullPercent(EffectTotals.of(HullUpgradeEffectSource.contributions(slots, HullSize.CRUISER, 0), 2f)), 1e-4f);
    }

    @Test
    void aSectionEffectFromANodeScalesOnlyThatSectionsItem() {
        List<ShipSections.UnlockedSection> slots = ShipSections.of(shipData, () -> fit(ShieldType.FRONT));
        List<EffectContribution> contributions = new ArrayList<>(HullUpgradeEffectSource.contributions(slots, HullSize.CRUISER, 0));
        contributions.add(EffectContribution.scaledPermanent("node", "node_",
                List.of(new SkillTypeEffect(SkillEffect.byName("SHIELD_GENERATOR_ITEM_EFFECT_PERCENT"), 100f))));

        assertEquals(25f, hullPercent(EffectTotals.of(contributions, 1f)), 1e-4f);
    }

    private static String warrantyTargeting(ShipSection target) {
        for (long seed = 1L; seed < 500L; seed++) {
            String itemId = NpcItems.id("warranty", seed);
            if (((HullItem) ItemStore.lookup(itemId)).targetSection() == target) {
                return itemId;
            }
        }
        throw new AssertionError("no seed targets " + target);
    }

    @Test
    void aTargetingItemDoublesTheItemInItsTargetSectionAndNothingWhileThatSectionIsEmpty() {
        shipData.installInSection("bridge", warrantyTargeting(ShipSection.SHIELD_GENERATOR));
        List<ShipSections.UnlockedSection> slots = ShipSections.of(shipData, () -> fit(ShieldType.FRONT));

        assertEquals(21f, hullPercent(EffectTotals.of(HullUpgradeEffectSource.contributions(slots, HullSize.CRUISER, 0), 1f)), 1e-4f);

        shipData.installInSection("bridge", warrantyTargeting(ShipSection.REACTOR));
        List<ShipSections.UnlockedSection> emptyTarget = ShipSections.of(shipData, () -> fit(ShieldType.FRONT));

        assertEquals(11f, hullPercent(EffectTotals.of(HullUpgradeEffectSource.contributions(emptyTarget, HullSize.CRUISER, 0), 1f)), 1e-4f);
    }

    @Test
    void anItemWithoutATargetingEffectHasNoTarget() {
        HullItem plain = (HullItem) ItemStore.lookup(NpcItems.id("bridge_item", 1L));

        assertFalse(plain.targetsAnotherItem());
        assertEquals(null, plain.targetSection());
    }

    @Test
    void perSModAffinityIsMultipliedByTheShipsSMods() {
        shipData.installInSection("bridge", NpcItems.id("vault", 4L));
        List<ShipSections.UnlockedSection> slots = ShipSections.of(shipData, () -> fit(ShieldType.FRONT));

        float granted = HullUpgradeEffectSource.contributions(slots, HullSize.CRUISER, 2).stream()
                .flatMap(contribution -> contribution.effects().stream())
                .filter(effect -> effect.effect() == SpecialSkillEffect.HIGHEST_AFFINITY_FLAT_PER_S_MOD)
                .map(SkillTypeEffect::magnitude).reduce(0f, Float::sum);

        assertEquals(6f, granted, 1e-4f);
    }

    @Test
    void aTargetingItemNeverTargetsItsOwnSection() {
        for (long seed = 1L; seed < 200L; seed++) {
            HullItem warranty = (HullItem) ItemStore.lookup(NpcItems.id("warranty", seed));
            assertTrue(warranty.targetsAnotherItem());
            assertTrue(warranty.targetSection() != ShipSection.BRIDGE);
        }
    }

    @Test
    void aShipWithoutUnlockedSocketsHasNoSlots() {
        assertEquals(List.of(), ShipSections.of(new ShipSkillData(), () -> fit(ShieldType.FRONT)));
    }
}
