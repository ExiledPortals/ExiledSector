package exiledsector.skills.tags;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.ShipFactsFixture;
import exiledsector.skills.ShipHullSizes;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NodeRequirementsTest {

    private static ShipProfile profile(HullSize hullSize, ShieldType shieldType, int fighterBays,
                                       Set<WeaponKind> weaponKinds, boolean flagship) {
        return ShipProfileFixture.of(hullSize, shieldType).fighterBays(fighterBays).weaponKinds(weaponKinds).flagship(flagship)
                .phaseHull(shieldType == ShieldType.PHASE).build();
    }

    private static ShipProfile hull(HullSize hullSize) {
        return profile(hullSize, ShieldType.FRONT, 0, Set.of(), false);
    }

    private static ShipProfile shield(ShieldType shieldType) {
        return profile(HullSize.DESTROYER, shieldType, 0, Set.of(), false);
    }

    private static ShipProfile bays(int fighterBays) {
        return profile(HullSize.DESTROYER, ShieldType.FRONT, fighterBays, Set.of(), false);
    }

    private static ShipProfile weapons(WeaponKind... kinds) {
        Set<WeaponKind> weaponKinds = EnumSet.noneOf(WeaponKind.class);
        weaponKinds.addAll(List.of(kinds));
        return profile(HullSize.DESTROYER, ShieldType.FRONT, 0, weaponKinds, false);
    }

    private static ShipProfile flagship(boolean flagship) {
        return profile(HullSize.DESTROYER, ShieldType.FRONT, 0, Set.of(), flagship);
    }

    private static ShipProfile automated() {
        return ShipProfileFixture.of(HullSize.DESTROYER, ShieldType.FRONT).automated(true).build();
    }

    private static ShipProfile scripted() {
        return ShipProfileFixture.of(HullSize.CRUISER, ShieldType.OMNI).scriptedHull(true).build();
    }

    private static ShipProfile everything() {
        return profile(HullSize.CAPITAL_SHIP, ShieldType.OMNI, 4, EnumSet.allOf(WeaponKind.class), true);
    }

    private static boolean met(String tag, ShipProfile profile) {
        return NodeRequirements.isSatisfiedBy(List.of(tag), profile);
    }

    @Test
    void reqShieldsIsMetByFrontAndOmniShieldsOnly() {
        assertTrue(met("req_shields", shield(ShieldType.FRONT)));
        assertTrue(met("req_shields", shield(ShieldType.OMNI)));
        assertFalse(met("req_shields", shield(ShieldType.NONE)));
        assertFalse(met("req_shields", shield(ShieldType.PHASE)));
    }

    @Test
    void reqFrontShieldIsMetByFrontShieldsOnly() {
        assertTrue(met("req_front_shield", shield(ShieldType.FRONT)));
        assertFalse(met("req_front_shield", shield(ShieldType.OMNI)));
        assertFalse(met("req_front_shield", shield(ShieldType.NONE)));
        assertFalse(met("req_front_shield", shield(ShieldType.PHASE)));
    }

    @Test
    void reqOmniShieldIsMetByOmniShieldsOnly() {
        assertTrue(met("req_omni_shield", shield(ShieldType.OMNI)));
        assertFalse(met("req_omni_shield", shield(ShieldType.FRONT)));
        assertFalse(met("req_omni_shield", shield(ShieldType.NONE)));
        assertFalse(met("req_omni_shield", shield(ShieldType.PHASE)));
    }

    @Test
    void reqNoShieldsIsMetOnlyWithoutAnyShieldOrPhaseCloak() {
        assertTrue(met("req_no_shields", shield(ShieldType.NONE)));
        assertFalse(met("req_no_shields", shield(ShieldType.FRONT)));
        assertFalse(met("req_no_shields", shield(ShieldType.PHASE)));
    }

    @Test
    void reqPhaseIsMetOnlyByAPhaseCloak() {
        assertTrue(met("req_phase", shield(ShieldType.PHASE)));
        assertFalse(met("req_phase", shield(ShieldType.OMNI)));
        assertFalse(met("req_phase", shield(ShieldType.NONE)));
    }

    @Test
    void reqPhaseRejectsAPhaseDefenseSlotWithoutAPhaseCloak() {
        ShipProfile phaseSlotWithoutCloak = ShipProfileFixture.of(HullSize.CAPITAL_SHIP, ShieldType.PHASE).build();

        assertFalse(met("req_phase", phaseSlotWithoutCloak));
    }

    @Test
    void concordShiftHullsMeetReqPhaseButStillCountAsNonPhaseHulls() {
        ShipProfile concordShift = ShipProfileFixture.of(HullSize.DESTROYER, ShieldType.OMNI).concordShift(true).build();

        assertTrue(met("req_phase", concordShift));
        assertTrue(met("req_omni_shield", concordShift));
        assertNull(NodeRequirements.firstUnmetHullRequirement(List.of("req_non_phase_hull"), concordShift.facts(id -> false)));
        assertTrue(concordShift.facts(id -> false).allowsPhaseNodes());
    }

    @Test
    void reqFighterBaysNeedsAtLeastOneBay() {
        assertTrue(met("req_strikecraft_bays", bays(1)));
        assertFalse(met("req_strikecraft_bays", bays(0)));
    }

    @Test
    void reqNoFighterBaysNeedsZeroBays() {
        assertTrue(met("req_no_strikecraft_bays", bays(0)));
        assertFalse(met("req_no_strikecraft_bays", bays(2)));
    }

    @Test
    void reqBallisticNeedsAFittedBallisticWeapon() {
        assertTrue(met("req_ballistic", weapons(WeaponKind.BALLISTIC)));
        assertFalse(met("req_ballistic", weapons(WeaponKind.ENERGY, WeaponKind.MISSILE)));
    }

    @Test
    void reqMissileNeedsAFittedMissileWeapon() {
        assertTrue(met("req_missile", weapons(WeaponKind.MISSILE)));
        assertFalse(met("req_missile", weapons(WeaponKind.BALLISTIC)));
    }

    @Test
    void reqEnergyNeedsAFittedEnergyWeapon() {
        assertTrue(met("req_energy", weapons(WeaponKind.ENERGY, WeaponKind.BEAM)));
        assertFalse(met("req_energy", weapons(WeaponKind.BALLISTIC)));
    }

    @Test
    void reqBeamNeedsAFittedBeamWeapon() {
        assertTrue(met("req_beam", weapons(WeaponKind.ENERGY, WeaponKind.BEAM)));
        assertFalse(met("req_beam", weapons(WeaponKind.ENERGY, WeaponKind.NON_BEAM_ENERGY)));
    }

    @Test
    void reqOffensiveBeamNeedsAFittedBeamThatIsNotPointDefense() {
        assertTrue(met("req_offensive_beam", weapons(WeaponKind.ENERGY, WeaponKind.BEAM, WeaponKind.OFFENSIVE_BEAM)));
        assertFalse(met("req_offensive_beam", weapons(WeaponKind.ENERGY, WeaponKind.BEAM)));
        assertTrue(met("req_beam", weapons(WeaponKind.ENERGY, WeaponKind.BEAM)));
    }

    @Test
    void reqNonBeamEnergyNeedsAFittedEnergyWeaponThatIsNotABeam() {
        assertTrue(met("req_non_beam_energy", weapons(WeaponKind.ENERGY, WeaponKind.NON_BEAM_ENERGY)));
        assertFalse(met("req_non_beam_energy", weapons(WeaponKind.ENERGY, WeaponKind.BEAM)));
    }

    @Test
    void reqFlagshipNeedsTheFleetFlagship() {
        assertTrue(met("req_flagship", flagship(true)));
        assertFalse(met("req_flagship", flagship(false)));
    }

    @Test
    void reqCrewedAndReqAutomatedSplitShipsOnTheAutomatedFlag() {
        ShipProfile automated = automated();

        assertTrue(met("req_crewed", hull(HullSize.DESTROYER)));
        assertFalse(met("req_crewed", automated));
        assertTrue(met("req_automated", automated));
        assertFalse(met("req_automated", hull(HullSize.DESTROYER)));
    }

    @Test
    void reqUnscriptedHullFailsOnHullsRunningAnotherModsCode() {
        assertTrue(met("req_unscripted_hull", hull(HullSize.CRUISER)));
        assertFalse(met("req_unscripted_hull", scripted()));
    }

    @Test
    void campaignOnlyAndPlayerOnlyAreNeverMetForNpcGeneration() {
        assertFalse(met("campaign_only", everything()));
        assertFalse(met("player_only", everything()));
        assertFalse(met("campaign_only", hull(HullSize.FRIGATE)));
        assertFalse(met("player_only", shield(ShieldType.NONE)));
    }

    @Test
    void themeAndVolumeTagsImposeNoRequirement() {
        List<String> tags = new ArrayList<>(ThemeTags.ids());
        tags.addAll(SkillTags.VOLUME);
        ShipProfile bare = profile(HullSize.FRIGATE, ShieldType.NONE, 0, Set.of(), false);

        assertNull(NodeRequirements.firstUnmet(tags, bare));
        assertTrue(NodeRequirements.isSatisfiedBy(tags, bare));
    }

    @Test
    void unknownTagsOutsideTheVocabularyAreIgnored() {
        assertTrue(met("req_something_new", hull(HullSize.FRIGATE)));
    }

    @Test
    void noTagsAreAlwaysSatisfied() {
        assertTrue(NodeRequirements.isSatisfiedBy(List.of(), hull(HullSize.FRIGATE)));
    }

    @Test
    void firstUnmetReturnsTheEarliestFailingRequirementInTagOrder() {
        List<String> tags = List.of("shield", "req_shields", "req_flagship", "req_phase", "core");

        assertEquals("req_flagship", NodeRequirements.firstUnmet(tags, shield(ShieldType.FRONT)));
    }

    @Test
    void everyRequirementOtherThanCampaignAndPlayerOnlyCanBeBothMetAndUnmet() {
        List<ShipProfile> profiles = new ArrayList<>();
        for (HullSize hullSize : ShipHullSizes.ORDER) {
            profiles.add(hull(hullSize));
        }
        for (ShieldType shieldType : ShieldType.values()) {
            profiles.add(shield(shieldType));
        }
        profiles.add(everything());
        profiles.add(profile(HullSize.FRIGATE, ShieldType.NONE, 0, Set.of(), false));
        profiles.add(automated());
        profiles.add(scripted());

        for (String requirement : SkillTags.REQUIREMENT) {
            if (SkillTags.isHullRequirement(requirement)) {
                continue;
            }
            boolean everMet = profiles.stream().anyMatch(p -> met(requirement, p));
            boolean everUnmet = profiles.stream().anyMatch(p -> !met(requirement, p));
            boolean npcExcluded = requirement.equals("campaign_only") || requirement.equals("player_only");
            assertEquals(!npcExcluded, everMet, requirement + " met by some profile");
            assertTrue(everUnmet, requirement + " unmet by some profile");
        }
    }

    @Test
    void reqCivilianHullNeedsTheCivilianGradeHullModAndIsLeftToTheEligibilityRule() {
        List<String> tags = List.of("logistics", "req_civilian_hull");

        assertNull(NodeRequirements.firstUnmetHullRequirement(tags, facts(false, false, HullMods.CIVGRADE::equals)));
        assertEquals("req_civilian_hull", NodeRequirements.firstUnmetHullRequirement(tags, facts(false, false, hullModId -> false)));
        assertTrue(NodeRequirements.isSatisfiedBy(tags, everything()));
    }

    @Test
    void everyHullRequirementCanBeBothMetAndUnmet() {
        for (String requirement : SkillTags.HULL_REQUIREMENT) {
            assertNull(NodeRequirements.firstUnmetHullRequirement(List.of(requirement), facts(false, true, hullModId -> true, true)), requirement);
            assertEquals(requirement, NodeRequirements.firstUnmetHullRequirement(List.of(requirement), facts(true, false, hullModId -> false, false)));
        }
    }

    @Test
    void reqNonPhaseHullRejectsPhaseHullsAndReqSystemChargesNeedsAChargedSystem() {
        assertEquals("req_non_phase_hull", NodeRequirements.firstUnmetHullRequirement(List.of("req_non_phase_hull"), facts(true, true, id -> false)));
        assertNull(NodeRequirements.firstUnmetHullRequirement(List.of("req_non_phase_hull"), facts(false, false, id -> false)));
        assertEquals("req_system_charges", NodeRequirements.firstUnmetHullRequirement(List.of("req_system_charges"), facts(false, false, id -> false)));
        assertNull(NodeRequirements.firstUnmetHullRequirement(List.of("req_system_charges"), facts(true, true, id -> false)));
    }

    @Test
    void reqPhaseConcordNeedsABuiltInPhaseConcord() {
        List<String> tags = List.of("phase", "req_phase_concord");

        assertNull(NodeRequirements.firstUnmetHullRequirement(tags, facts(true, false, "sotf_sierrasconcord"::equals)));
        assertNull(NodeRequirements.firstUnmetHullRequirement(tags, facts(true, false, "sotf_eidolonsconcord"::equals)));
        assertEquals("req_phase_concord", NodeRequirements.firstUnmetHullRequirement(tags, facts(true, false, "sotf_serenity"::equals)));
    }

    @Test
    void reqModulesNeedsAHullWithStationModules() {
        assertEquals("req_modules", NodeRequirements.firstUnmetHullRequirement(List.of("req_modules"), facts(false, false, id -> false, false)));
        assertNull(NodeRequirements.firstUnmetHullRequirement(List.of("req_modules"), facts(false, false, id -> false, true)));
    }

    private static ShipFacts facts(boolean phaseHull, boolean limitedSystemCharges, Predicate<String> hasHullMod) {
        return facts(phaseHull, limitedSystemCharges, hasHullMod, false);
    }

    private static ShipFacts facts(boolean phaseHull, boolean limitedSystemCharges, Predicate<String> hasHullMod, boolean hasModules) {
        return ShipFactsFixture.of(HullSize.FRIGATE, phaseHull ? ShieldType.PHASE : ShieldType.FRONT).phaseHull(phaseHull).baseArmor(100f)
                .limitedSystemCharges(limitedSystemCharges).hullMods(hasHullMod).hasModules(hasModules).build();
    }
}
