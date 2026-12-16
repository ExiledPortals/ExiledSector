package exiledsector.officers;

import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ProjectFiles;
import exiledsector.effects.ModuleLinks;
import exiledsector.effects.ShipEffectContext;
import exiledsector.effects.ShipEffectSources;
import exiledsector.persistence.ShipRecords;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OfficerSkillEffectSourceTest {

    private static final String COMPONENT_TUNING = "exiledSector_component_tuning";
    private static final String WING_MARKSMANSHIP = "exiledSector_wing_marksmanship";
    private static final String WEAK_POINT_ANALYSIS = "exiledSector_weak_point_analysis";
    private static final String EMITTER_DISCIPLINE = "exiledSector_emitter_discipline";
    private static final String HIGH_TECH_EXPERTISE = "exiledSector_high_tech_expertise";

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void loadSkills() throws Exception {
        OfficerSkills.register(ProjectFiles.csvRows(OfficerSkills.DATA_PATH));
    }

    private static PersonAPI captainWith(Map<String, Float> levels) {
        MutableCharacterStatsAPI stats = mock(MutableCharacterStatsAPI.class);
        when(stats.getSkillLevel(anyString())).thenAnswer(call -> levels.getOrDefault(call.<String>getArgument(0), 0f));
        PersonAPI captain = mock(PersonAPI.class);
        when(captain.getStats()).thenReturn(stats);
        return captain;
    }

    private static ShipEffectContext contextFor(PersonAPI captain) {
        FleetMemberAPI member = TestMember.member().captain(captain).build();
        return new ShipEffectContext(null, member, member.getVariant(), HullSize.CRUISER);
    }

    @Test
    void aCaptainWithoutOfficerSkillsContributesNothing() {
        ShipEffectContext context = contextFor(captainWith(Map.of("helmsmanship", 2f)));

        assertEquals(List.of(), OfficerSkillEffectSource.INSTANCE.contributions(context));
        assertEquals(Map.of(), OfficerSkillEffectSource.INSTANCE.cacheKey(context));
    }

    @Test
    void eachLearnedSkillContributesItsEffectsAtTheCaptainsLevel() {
        ShipEffectContext context = contextFor(captainWith(Map.of(COMPONENT_TUNING, 2f, WING_MARKSMANSHIP, 1f)));

        List<EffectContribution> contributions = OfficerSkillEffectSource.INSTANCE.contributions(context);

        assertEquals(2, contributions.size());
        EffectContribution tuning = contributions.stream()
                .filter(contribution -> contribution.origin().equals(new OfficerSkillEffectSource.Origin(COMPONENT_TUNING))).findFirst().orElseThrow();
        assertEquals(List.of(new SkillTypeEffect(SkillEffect.byName("SOCKETED_HULL_ITEM_EFFECT_PERCENT"), 33f)), tuning.effects());
        assertTrue(tuning.permanent());
    }

    @Test
    void theCacheKeyChangesWhenTheCaptainsSkillsChange() {
        Object base = OfficerSkillEffectSource.INSTANCE.cacheKey(contextFor(captainWith(Map.of(COMPONENT_TUNING, 1f))));
        Object elite = OfficerSkillEffectSource.INSTANCE.cacheKey(contextFor(captainWith(Map.of(COMPONENT_TUNING, 2f))));

        assertNotEquals(base, elite);
    }

    @Test
    void aShipWithoutACaptainContributesNothing() {
        FleetMemberAPI member = TestMember.member().build();

        assertEquals(List.of(), OfficerSkillEffectSource.INSTANCE.contributions(
                new ShipEffectContext(null, member, member.getVariant(), HullSize.CRUISER)));
    }

    @Test
    void stationModulesGetTheStationCaptainsSharedEffectsInFull() {
        ShipEffectContext stationContext = contextFor(captainWith(Map.of(WEAK_POINT_ANALYSIS, 2f, WING_MARKSMANSHIP, 1f)));

        Map<SkillEffect, Float> moduleTotals = OfficerSkillEffectSource.INSTANCE.moduleContributions(stationContext, null, null);

        assertEquals(5f, moduleTotals.get(SkillEffect.byName("CRITICAL_STRIKE_CHANCE_FLAT")));
        assertEquals(30f, moduleTotals.get(SkillEffect.byName("CRITICAL_STRIKE_CHANCE_PERCENT")));
        assertEquals(25f, moduleTotals.get(SkillEffect.byName("CRITICAL_STRIKE_MULTIPLIER_FLAT")));
        assertEquals(8f, moduleTotals.get(SkillEffect.byName("FIGHTER_CRITICAL_STRIKE_CHANCE_FLAT")));
    }

    @Test
    void effectsThatDoNotWorkOnModulesStayOnTheStation() {
        ShipEffectContext stationContext = contextFor(captainWith(Map.of(EMITTER_DISCIPLINE, 2f, HIGH_TECH_EXPERTISE, 2f, COMPONENT_TUNING, 2f)));

        assertEquals(Map.of(), OfficerSkillEffectSource.INSTANCE.moduleContributions(stationContext, null, null));
    }

    @Test
    void aStationWithoutACaptainGivesItsModulesNothing() {
        FleetMemberAPI member = TestMember.member().build();

        assertEquals(Map.of(), OfficerSkillEffectSource.INSTANCE.moduleContributions(
                new ShipEffectContext(null, member, member.getVariant(), HullSize.CAPITAL_SHIP), null, null));
    }

    @Test
    void aModuleWithItsOwnTreeTakesTheSkillsOfItsParentsCaptain() {
        FleetMemberAPI parentMember = parentMember(captainWith(Map.of(EMITTER_DISCIPLINE, 1f)));
        when(game.playerFleetData().getMembersListCopy()).thenReturn(List.of(parentMember));

        ShipEffectContext moduleContext = ownTreeModuleContext();

        assertEquals(List.of(new OfficerSkillEffectSource.Origin(EMITTER_DISCIPLINE)),
                OfficerSkillEffectSource.INSTANCE.contributions(moduleContext).stream().map(EffectContribution::origin).toList());
        assertEquals(Map.of(EMITTER_DISCIPLINE, 1f), OfficerSkillEffectSource.INSTANCE.cacheKey(moduleContext));
    }

    @Test
    void aModuleWhoseParentCannotBeFoundGetsNoOfficerSkills() {
        assertEquals(List.of(), OfficerSkillEffectSource.INSTANCE.contributions(ownTreeModuleContext()));
    }

    @Test
    void ownModuleItemsTakeOnlyTheItemScalingAndAuraModifiersAndAuraModifiersOnlyWhenTheModuleHasAnAura() {
        ShipEffectContext stationContext = contextFor(captainWith(Map.of(COMPONENT_TUNING, 1f, EMITTER_DISCIPLINE, 2f, WEAK_POINT_ANALYSIS, 1f)));

        List<SkillEffect> withAura = effectsOf(OfficerSkillEffectSource.ownModuleItemModifiers(stationContext, true));
        List<SkillEffect> withoutAura = effectsOf(OfficerSkillEffectSource.ownModuleItemModifiers(stationContext, false));

        assertTrue(withAura.containsAll(List.of(SkillEffect.byName("SOCKETED_HULL_ITEM_EFFECT_PERCENT"), SkillEffect.byName("AURA_EFFECT_PERCENT"),
                SkillEffect.byName("AURA_AREA_OF_EFFECT_PERCENT"), SkillEffect.byName("FLUX_RESERVATION_EFFICIENCY_PERCENT"))));
        assertFalse(withAura.contains(SkillEffect.byName("CRITICAL_STRIKE_CHANCE_FLAT")));
        assertEquals(List.of(SkillEffect.byName("SOCKETED_HULL_ITEM_EFFECT_PERCENT")), withoutAura);
    }

    private static List<SkillEffect> effectsOf(List<EffectContribution> contributions) {
        return contributions.stream().flatMap(contribution -> contribution.effects().stream()).map(SkillTypeEffect::effect).toList();
    }

    private FleetMemberAPI parentMember(PersonAPI captain) {
        ShipVariantAPI parentVariant = TestVariant.variant().module("WS0001", TestVariant.create()).build();
        return TestMember.member("parent").variant(parentVariant).captain(captain).fleetData(game.playerFleetData()).build();
    }

    private static ShipEffectContext ownTreeModuleContext() {
        ShipVariantAPI moduleVariant = TestVariant.variant().tags(ModuleLinks.PARENT_TAG_PREFIX + "parent",
                ShipRecords.SHIP_TAG_PREFIX + ShipRecords.moduleRecordId("parent", "WS0001")).build();
        FleetMemberAPI moduleMember = TestMember.member("temp").variant(moduleVariant).build();
        return new ShipEffectContext(null, moduleMember, moduleVariant, HullSize.CRUISER);
    }

    @Test
    void theSourceIsOnWhateverTheDomainSwitchesSay() {
        assertTrue(ShipEffectSources.all().contains(OfficerSkillEffectSource.INSTANCE));
    }
}
