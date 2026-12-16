package exiledsector.items.hull;

import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.PlayerFleet;
import exiledsector.effects.ModuleLinks;
import exiledsector.effects.ShipEffectContext;
import exiledsector.items.ItemStore;
import exiledsector.officers.ShippedOfficerSkills;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.AffinitySteps;
import exiledsector.skills.DiminishingReturns;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.EffectTotals;
import exiledsector.skills.ShipSections;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.StatBaseline;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.aura.AuraReservations;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HullUpgradeModuleShareTest {

    private static final String PARENT_ID = "parent";
    private static final String MODULE_RECORD_ID = ShipRecords.moduleRecordId(PARENT_ID, "WS0001");

    @Test
    void everyHullItemLineReachesTheModuleInFullExceptThoseThatMisbehaveOnModules() {
        List<EffectContribution> parent = resolved(
                hullItem(ShipSection.ARMOR_PLATING, effect("HULL_PERCENT", 20f), effect("TOP_SPEED_PERCENT", 10f), effect("VENT_RATE_PERCENT", 15f)),
                EffectContribution.scaledPermanent("node", "node_", List.of(effect("HULL_PERCENT", 7f))));

        Map<SkillEffect, Float> moduleTotals = HullUpgradeEffectSource.moduleTotals(parent, HullSize.CAPITAL_SHIP, HullSize.CAPITAL_SHIP);

        assertEquals(Map.of(SkillEffect.byName("HULL_PERCENT"), 20f, SkillEffect.byName("TOP_SPEED_PERCENT"), 10f), moduleTotals);
    }

    @Test
    void hullItemAffinityGivesTheModuleTheSteppedBonusesItAddsOnTopOfTheTree() {
        List<EffectContribution> parent = resolved(
                hullItem(ShipSection.CREW_QUARTERS, effect("LOW_TECH_AFFINITY_FLAT", 3f)),
                EffectContribution.scaledPermanent("node", "node_", List.of(effect("LOW_TECH_AFFINITY_FLAT", 3f))));

        Map<SkillEffect, Float> moduleTotals = HullUpgradeEffectSource.moduleTotals(parent, HullSize.CRUISER, HullSize.CRUISER);

        float addedOnTopOfTheTree = steppedHullMult(6f) - steppedHullMult(3f);
        assertTrue(addedOnTopOfTheTree > 0f);
        assertEquals(addedOnTopOfTheTree, moduleTotals.get(SkillEffect.byName("HULL_MULT")), 1e-4f);
        assertFalse(moduleTotals.containsKey(SkillEffect.byName("LOW_TECH_AFFINITY_FLAT")));
    }

    private static float steppedHullMult(float lowTechAffinity) {
        return AffinitySteps.bonuses(Map.of(SkillEffect.byName("LOW_TECH_AFFINITY_FLAT"), lowTechAffinity)).stream()
                .filter(bonus -> bonus.effect() == SkillEffect.byName("HULL_MULT")).map(SkillTypeEffect::magnitude).reduce(0f, Float::sum);
    }

    @Test
    void aPerAffinityHullItemLineGivesTheModuleWhatItGivesTheParent() {
        List<EffectContribution> parent = resolved(
                hullItem(ShipSection.ARMOR_PLATING, effect("ARMOR_PERCENT_PER_LOW_TECH_AFFINITY", 1f)),
                EffectContribution.scaledPermanent("node", "node_", List.of(effect("LOW_TECH_AFFINITY_FLAT", 30f))));
        float parentArmor = parent.stream().filter(contribution -> contribution.origin() instanceof AffinitySteps.ScaledOrigin)
                .flatMap(contribution -> contribution.effects().stream()).filter(effect -> effect.effect() == SkillEffect.byName("ARMOR_PERCENT"))
                .map(SkillTypeEffect::magnitude).reduce(0f, Float::sum);

        Map<SkillEffect, Float> moduleTotals = HullUpgradeEffectSource.moduleTotals(parent, HullSize.CRUISER, HullSize.CRUISER);

        assertTrue(parentArmor > 0f);
        assertEquals(parentArmor, moduleTotals.get(SkillEffect.byName("ARMOR_PERCENT")), 1e-4f);
        assertFalse(moduleTotals.containsKey(SkillEffect.byName("ARMOR_PERCENT_PER_LOW_TECH_AFFINITY")));
        assertFalse(moduleTotals.containsKey(SkillEffect.byName("HULL_MULT")));
    }

    @Test
    void aParentWithoutHullItemsGivesTheModuleNothing() {
        List<EffectContribution> parent = resolved(EffectContribution.scaledPermanent("node", "node_", List.of(effect("HULL_PERCENT", 7f))));

        assertTrue(HullUpgradeEffectSource.moduleTotals(parent, HullSize.CRUISER, HullSize.CRUISER).isEmpty());
    }

    @Test
    void aModuleWithItsOwnHullItemsGetsTheirLinesAndAffinityBonusesButNotWhatMisbehavesOnModules() {
        List<EffectContribution> moduleItems = List.of(
                hullItem(ShipSection.CREW_QUARTERS, effect("LOW_TECH_AFFINITY_FLAT", 5f), effect("VENT_RATE_PERCENT", 15f)),
                hullItem(ShipSection.ARMOR_PLATING, effect("HULL_PERCENT", 20f)));

        Map<SkillEffect, Float> moduleTotals = HullUpgradeEffectSource.ownModuleTotals(moduleItems, StatBaseline.NONE, DiminishingReturns.OFF);

        assertEquals(20f, moduleTotals.get(SkillEffect.byName("HULL_PERCENT")), 1e-4f);
        assertEquals(steppedHullMult(5f), moduleTotals.get(SkillEffect.byName("HULL_MULT")), 1e-4f);
        assertFalse(moduleTotals.containsKey(SkillEffect.byName("VENT_RATE_PERCENT")));
        assertFalse(moduleTotals.containsKey(SkillEffect.byName("LOW_TECH_AFFINITY_FLAT")));
    }

    @Test
    void aModuleWithItsOwnTreeReadsItsParentsHullItemsUnlessModulesHoldTheirOwn() {
        ShipSkillData parentRecord = new ShipSkillData();
        ShipVariantAPI parentVariant = refitVariant();
        FleetMemberAPI parent = TestMember.member(PARENT_ID).variant(parentVariant).build();
        ShipVariantAPI moduleVariant = refitVariant(ShipRecords.SHIP_TAG_PREFIX + MODULE_RECORD_ID);
        ShipEffectContext moduleContext = new ShipEffectContext(new ShipSkillData(), null, moduleVariant, HullSize.CRUISER);

        try (MockedStatic<ShipSkillDataManager> records = Mockito.mockStatic(ShipSkillDataManager.class);
             MockedStatic<PlayerFleet> playerFleet = Mockito.mockStatic(PlayerFleet.class)) {
            records.when(() -> ShipSkillDataManager.find(PARENT_ID)).thenReturn(parentRecord);
            playerFleet.when(() -> PlayerFleet.member(PARENT_ID)).thenReturn(parent);

            HullUpgradeEffectSource.SectionSource shared = HullUpgradeEffectSource.sectionSource(moduleContext);
            HullUpgradesSetting.setModuleHullItemsForTests(true);
            HullUpgradeEffectSource.SectionSource own = HullUpgradeEffectSource.sectionSource(moduleContext);

            assertTrue(shared.parentsItems());
            assertFalse(own.parentsItems());
            assertSame(parentRecord, shared.shipData());
            assertSame(parentVariant, shared.variant());
            assertSame(moduleContext.shipData(), own.shipData());
            assertSame(moduleVariant, own.variant());
        }
    }

    @Test
    void aModuleTreeGetsTheParentsHullItemsWithoutWhatMisbehavesOnModules() {
        List<EffectContribution> usable = HullUpgradeEffectSource.withoutEffectsModulesCannotUse(List.of(
                hullItem(ShipSection.REACTOR, effect("VENT_RATE_PERCENT", 15f)),
                hullItem(ShipSection.ARMOR_PLATING, effect("HULL_PERCENT", 20f), effect("VENT_RATE_PERCENT", 5f))));

        assertEquals(1, usable.size());
        assertEquals(List.of(effect("HULL_PERCENT", 20f)), usable.get(0).effects());
    }

    @Test
    void aModuleTreeKeepsTheParentsHullItemAffinityAndPerAffinityLines() {
        List<EffectContribution> usable = HullUpgradeEffectSource.withoutEffectsModulesCannotUse(List.of(
                hullItem(ShipSection.CREW_QUARTERS, effect("HIGHEST_AFFINITY_FLAT_PER_S_MOD", 2f), effect("LOW_TECH_AFFINITY_FLAT", 3f)),
                hullItem(ShipSection.ARMOR_PLATING, effect("ARMOR_PERCENT_PER_LOW_TECH_AFFINITY", 1f))));

        assertEquals(List.of(effect("HIGHEST_AFFINITY_FLAT_PER_S_MOD", 2f), effect("LOW_TECH_AFFINITY_FLAT", 3f)), usable.get(0).effects());
        assertEquals(List.of(effect("ARMOR_PERCENT_PER_LOW_TECH_AFFINITY", 1f)), usable.get(1).effects());
    }

    @Test
    void hullItemDrawbacksReachTheModuleAlongsideTheirUpsides() {
        List<EffectContribution> parent = resolved(
                hullItem(ShipSection.WEAPON_MOUNT, effect("WEAPON_RATE_OF_FIRE_PERCENT", 10f), effect("WEAPON_MALFUNCTION_PERCENT", 4f)),
                hullItem(ShipSection.BRIDGE, effect("NON_MISSILE_WEAPON_RANGE_CAP_FLAT", 500f)),
                hullItem(ShipSection.SHIELD_GENERATOR, effect("SHIELD_ARC_FIXED", 60f)),
                hullItem(ShipSection.CREW_QUARTERS, effect("COMBAT_DMOD_EFFECT_MULT_PER_DMOD", 8f)));

        Map<SkillEffect, Float> moduleTotals = HullUpgradeEffectSource.moduleTotals(parent, HullSize.CRUISER, HullSize.CRUISER);

        assertEquals(4f, moduleTotals.get(SkillEffect.byName("WEAPON_MALFUNCTION_PERCENT")), 1e-4f);
        assertTrue(moduleTotals.containsKey(SkillEffect.byName("NON_MISSILE_WEAPON_RANGE_CAP_FLAT")));
        assertTrue(moduleTotals.containsKey(SkillEffect.byName("SHIELD_ARC_FIXED")));
        assertTrue(moduleTotals.containsKey(SkillEffect.byName("COMBAT_DMOD_EFFECT_MULT_PER_DMOD")));
    }

    @Test
    void aDockedShipAlwaysReadsItsOwnHullItems() {
        ShipVariantAPI dockedVariant = refitVariant(ShipRecords.SHIP_TAG_PREFIX + "docked_frigate");
        ShipEffectContext dockedContext = new ShipEffectContext(new ShipSkillData(), null, dockedVariant, HullSize.FRIGATE);

        HullUpgradeEffectSource.SectionSource source = HullUpgradeEffectSource.sectionSource(dockedContext);

        assertSame(dockedContext.shipData(), source.shipData());
        assertSame(dockedVariant, source.variant());
    }

    @Test
    void aModuleInheritsEverythingButTheAuraLineOfAnAuraHullItemAndKeepsAnAuraSocketedOnItself() {
        EffectContribution auraItem = hullItem(ShipSection.BRIDGE, effect("ELECTRONIC_WARFARE", 1f), effect("MALFUNCTION_AURA_PERCENT", 5f));
        EffectContribution armorItem = hullItem(ShipSection.ARMOR_PLATING, effect("HULL_PERCENT", 20f));

        Map<SkillEffect, Float> sharedTotals = HullUpgradeEffectSource.moduleTotals(resolved(auraItem, armorItem), HullSize.CRUISER, HullSize.CRUISER);
        Map<SkillEffect, Float> ownTotals = HullUpgradeEffectSource.ownModuleTotals(List.of(auraItem, armorItem), StatBaseline.NONE, DiminishingReturns.OFF);
        List<EffectContribution> moduleTree = HullUpgradeEffectSource.withoutEffectsModulesCannotUse(List.of(auraItem, armorItem));

        assertEquals(Map.of(SkillEffect.byName("HULL_PERCENT"), 20f, SkillEffect.byName("ELECTRONIC_WARFARE"), 1f), sharedTotals);
        assertEquals(List.of(List.of(effect("ELECTRONIC_WARFARE", 1f)), List.of(effect("HULL_PERCENT", 20f))),
                moduleTree.stream().map(EffectContribution::effects).toList());
        assertEquals(Map.of(SkillEffect.byName("HULL_PERCENT"), 20f, SkillEffect.byName("ELECTRONIC_WARFARE"), 1f,
                SkillEffect.byName("MALFUNCTION_AURA_PERCENT"), 5f), ownTotals);
    }

    @Test
    void anAuraLineModulesWouldOtherwiseSkipStillNeverReachesThem() {
        EffectContribution auraItem = hullItem(ShipSection.BRIDGE, effect("ALLY_SHIELD_AND_PHASE_UPKEEP_PERCENT", 10f), effect("HULL_PERCENT", 20f));

        Map<SkillEffect, Float> sharedTotals = HullUpgradeEffectSource.moduleTotals(resolved(auraItem), HullSize.CRUISER, HullSize.CRUISER);
        List<EffectContribution> moduleTree = HullUpgradeEffectSource.withoutEffectsModulesCannotUse(List.of(auraItem));

        assertEquals(Map.of(SkillEffect.byName("HULL_PERCENT"), 20f), sharedTotals);
        assertEquals(List.of(List.of(effect("HULL_PERCENT", 20f))), moduleTree.stream().map(EffectContribution::effects).toList());
    }

    @Test
    void aModulesOwnAuraItemsSwitchOffPastTheReservationLimitLikeTheParents() throws Exception {
        AuraReservations.register(new JSONArray()
                .put(new JSONObject().put("aura", "malfunction").put("percent", "60"))
                .put(new JSONObject().put("aura", "rate_of_fire").put("percent", "60")));
        EffectContribution malfunctionItem = hullItem(ShipSection.BRIDGE, effect("MALFUNCTION_AURA_PERCENT", 5f));
        EffectContribution rateOfFireItem = hullItem(ShipSection.ARMOR_PLATING, effect("RATE_OF_FIRE_AURA_MULT", 5f));

        Map<SkillEffect, Float> ownTotals = HullUpgradeEffectSource.ownModuleTotals(List.of(malfunctionItem, rateOfFireItem),
                StatBaseline.NONE, DiminishingReturns.OFF);

        assertEquals(Map.of(SkillEffect.byName("MALFUNCTION_AURA_PERCENT"), 5f), ownTotals);
    }

    @Test
    void ownModuleHullItemsAreOnlyLookedUpWhileTheSettingIsOn() {
        ShipVariantAPI linkedModule = refitVariant(ModuleLinks.PARENT_TAG_PREFIX + PARENT_ID, ModuleLinks.SLOT_TAG_PREFIX + "WS0001");

        assertNull(ModuleHullItems.ownRecordId(linkedModule));
        HullUpgradesSetting.setModuleHullItemsForTests(true);
        assertEquals(MODULE_RECORD_ID, ModuleHullItems.ownRecordId(linkedModule));
    }

    @Test
    void switchingModuleHullItemsOffEmptiesOnlyModuleRecords() {
        ShipSkillData moduleRecord = new ShipSkillData();
        moduleRecord.grantUnlockedSection("bridge");
        moduleRecord.installInSection("bridge", "module_item");
        ShipSkillData shipRecord = new ShipSkillData();
        shipRecord.grantUnlockedSection("bridge");
        shipRecord.installInSection("bridge", "ship_item");

        ModuleHullItems.returnToStorage(Map.of(MODULE_RECORD_ID, moduleRecord, PARENT_ID, shipRecord), Mockito.mock(ItemStore.class));

        assertTrue(moduleRecord.getSectionItems().isEmpty());
        assertTrue(moduleRecord.isSectionUnlocked("bridge"));
        assertEquals(Map.of("bridge", "ship_item"), shipRecord.getSectionItems());
    }

    @Test
    void aModulesOwnHullItemsAndAurasTakeTheParentCaptainsComponentTuningAndEmitterDiscipline() throws Exception {
        ShippedOfficerSkills.register();
        ShipEffectContext parentContext = captainedParent(Map.of("exiledSector_component_tuning", 2f, "exiledSector_emitter_discipline", 2f));
        EffectContribution auraItem = hullItem(ShipSection.BRIDGE, effect("MALFUNCTION_AURA_PERCENT", 5f));
        EffectContribution armorItem = hullItem(ShipSection.ARMOR_PLATING, effect("HULL_PERCENT", 20f));

        Map<SkillEffect, Float> ownTotals = HullUpgradeEffectSource.ownModuleTotals(
                HullUpgradeEffectSource.withOfficerModifiers(parentContext, List.of(auraItem, armorItem)), StatBaseline.NONE, DiminishingReturns.OFF);

        assertEquals(26.6f, ownTotals.get(SkillEffect.byName("HULL_PERCENT")), 0.001f);
        assertEquals(6.65f, ownTotals.get(SkillEffect.byName("MALFUNCTION_AURA_PERCENT")), 0.001f);
        assertEquals(10f, ownTotals.get(SkillEffect.byName("AURA_EFFECT_PERCENT")));
        assertEquals(25f, ownTotals.get(SkillEffect.byName("AURA_AREA_OF_EFFECT_PERCENT")));
        assertEquals(40f, ownTotals.get(SkillEffect.byName("FLUX_RESERVATION_EFFICIENCY_PERCENT")));
        assertFalse(ownTotals.containsKey(SkillEffect.byName("SOCKETED_HULL_ITEM_EFFECT_PERCENT")));
    }

    @Test
    void aModuleWithoutAnAuraOfItsOwnGetsTheParentCaptainsComponentTuningButNotItsAuraSkills() throws Exception {
        ShippedOfficerSkills.register();
        ShipEffectContext parentContext = captainedParent(Map.of("exiledSector_component_tuning", 2f, "exiledSector_emitter_discipline", 2f));
        EffectContribution armorItem = hullItem(ShipSection.ARMOR_PLATING, effect("HULL_PERCENT", 20f));

        Map<SkillEffect, Float> ownTotals = HullUpgradeEffectSource.ownModuleTotals(
                HullUpgradeEffectSource.withOfficerModifiers(parentContext, List.of(armorItem)), StatBaseline.NONE, DiminishingReturns.OFF);

        assertEquals(Set.of(SkillEffect.byName("HULL_PERCENT")), ownTotals.keySet());
        assertEquals(26.6f, ownTotals.get(SkillEffect.byName("HULL_PERCENT")), 0.001f);
        assertEquals(List.of(), HullUpgradeEffectSource.withOfficerModifiers(parentContext, List.of()));
    }

    private static ShipEffectContext captainedParent(Map<String, Float> skillLevels) {
        MutableCharacterStatsAPI stats = Mockito.mock(MutableCharacterStatsAPI.class);
        Mockito.when(stats.getSkillLevel(Mockito.anyString())).thenAnswer(call -> skillLevels.getOrDefault(call.<String>getArgument(0), 0f));
        PersonAPI captain = Mockito.mock(PersonAPI.class);
        Mockito.when(captain.getStats()).thenReturn(stats);
        FleetMemberAPI parentMember = TestMember.member(PARENT_ID).captain(captain).build();
        return new ShipEffectContext(null, parentMember, parentMember.getVariant(), HullSize.CAPITAL_SHIP);
    }

    private static ShipVariantAPI refitVariant(String... variantTags) {
        return TestVariant.variant().source(VariantSource.REFIT).hullSize(HullSize.CRUISER).tags(variantTags).build();
    }

    private static List<EffectContribution> resolved(EffectContribution... contributions) {
        return EffectTotals.of(List.of(contributions), 1f).contributions();
    }

    private static EffectContribution hullItem(ShipSection section, SkillTypeEffect... effects) {
        return EffectContribution.scaledPermanent(new HullItemOrigin(new ShipSections.UnlockedSection(section, null, null)),
                "item_", List.of(effects));
    }

    private static SkillTypeEffect effect(String name, float magnitude) {
        return new SkillTypeEffect(SkillEffect.byName(name), magnitude);
    }
}
