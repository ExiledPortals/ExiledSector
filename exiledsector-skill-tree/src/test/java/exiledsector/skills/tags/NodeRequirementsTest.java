package exiledsector.skills.tags;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.ShipFactsFixture;
import exiledsector.skills.ShipHullSizes;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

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
        return NodeRequirements.firstUnmet(List.of(tag), profile) == null;
    }

    private static Arguments row(String tag, String profileName, ShipProfile profile, boolean expectedMet) {
        return Arguments.of(tag + (expectedMet ? " is met by " : " is not met by ") + profileName, tag, profile, expectedMet);
    }

    static Stream<Arguments> requirementCases() {
        return Stream.of(
                row("req_shields", "a front shield", shield(ShieldType.FRONT), true),
                row("req_shields", "an omni shield", shield(ShieldType.OMNI), true),
                row("req_shields", "no shield", shield(ShieldType.NONE), false),
                row("req_shields", "a phase cloak", shield(ShieldType.PHASE), false),
                row("req_front_shield", "a front shield", shield(ShieldType.FRONT), true),
                row("req_front_shield", "an omni shield", shield(ShieldType.OMNI), false),
                row("req_front_shield", "no shield", shield(ShieldType.NONE), false),
                row("req_front_shield", "a phase cloak", shield(ShieldType.PHASE), false),
                row("req_omni_shield", "an omni shield", shield(ShieldType.OMNI), true),
                row("req_omni_shield", "a front shield", shield(ShieldType.FRONT), false),
                row("req_omni_shield", "no shield", shield(ShieldType.NONE), false),
                row("req_omni_shield", "a phase cloak", shield(ShieldType.PHASE), false),
                row("req_no_shields", "no shield", shield(ShieldType.NONE), true),
                row("req_no_shields", "a front shield", shield(ShieldType.FRONT), false),
                row("req_no_shields", "a phase cloak", shield(ShieldType.PHASE), false),
                row("req_phase", "a phase cloak", shield(ShieldType.PHASE), true),
                row("req_phase", "an omni shield", shield(ShieldType.OMNI), false),
                row("req_phase", "no shield", shield(ShieldType.NONE), false),
                row("req_phase", "a phase defense slot without a phase cloak", ShipProfileFixture.of(HullSize.CAPITAL_SHIP, ShieldType.PHASE).build(), false),
                row("req_strikecraft_bays", "one bay", bays(1), true),
                row("req_strikecraft_bays", "no bays", bays(0), false),
                row("req_no_strikecraft_bays", "no bays", bays(0), true),
                row("req_no_strikecraft_bays", "two bays", bays(2), false),
                row("req_ballistic", "a ballistic weapon", weapons(WeaponKind.BALLISTIC), true),
                row("req_ballistic", "energy and missile weapons", weapons(WeaponKind.ENERGY, WeaponKind.MISSILE), false),
                row("req_missile", "a missile weapon", weapons(WeaponKind.MISSILE), true),
                row("req_missile", "a ballistic weapon", weapons(WeaponKind.BALLISTIC), false),
                row("req_energy", "an energy beam", weapons(WeaponKind.ENERGY, WeaponKind.BEAM), true),
                row("req_energy", "a ballistic weapon", weapons(WeaponKind.BALLISTIC), false),
                row("req_beam", "an energy beam", weapons(WeaponKind.ENERGY, WeaponKind.BEAM), true),
                row("req_beam", "a non-beam energy weapon", weapons(WeaponKind.ENERGY, WeaponKind.NON_BEAM_ENERGY), false),
                row("req_offensive_beam", "an offensive beam", weapons(WeaponKind.ENERGY, WeaponKind.BEAM, WeaponKind.OFFENSIVE_BEAM), true),
                row("req_offensive_beam", "a point defense beam", weapons(WeaponKind.ENERGY, WeaponKind.BEAM), false),
                row("req_non_beam_energy", "a non-beam energy weapon", weapons(WeaponKind.ENERGY, WeaponKind.NON_BEAM_ENERGY), true),
                row("req_non_beam_energy", "an energy beam", weapons(WeaponKind.ENERGY, WeaponKind.BEAM), false),
                row("req_flagship", "the fleet flagship", flagship(true), true),
                row("req_flagship", "another ship", flagship(false), false),
                row("req_crewed", "a crewed ship", hull(HullSize.DESTROYER), true),
                row("req_crewed", "an automated ship", automated(), false),
                row("req_automated", "an automated ship", automated(), true),
                row("req_automated", "a crewed ship", hull(HullSize.DESTROYER), false));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("requirementCases")
    void eachRequirementIsMetOnlyByTheShipsItDescribes(String caseName, String tag, ShipProfile profile, boolean expectedMet) {
        assertEquals(expectedMet, met(tag, profile));
    }

    @Test
    void concordShiftHullsMeetReqPhaseButStillCountAsNonPhaseHulls() {
        ShipProfile concordShift = ShipProfileFixture.of(HullSize.DESTROYER, ShieldType.OMNI).concordShift(true).build();

        assertTrue(met("req_phase", concordShift));
        assertTrue(met("req_omni_shield", concordShift));
        assertNull(NodeRequirements.firstUnmetHullRequirement(List.of("req_non_phase_hull"), concordShift.facts(id -> false, null, id -> false)));
        assertTrue(concordShift.facts(id -> false, null, id -> false).allowsPhaseNodes());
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
    }

    @Test
    void unknownTagsOutsideTheVocabularyAreIgnored() {
        assertTrue(met("req_something_new", hull(HullSize.FRIGATE)));
    }

    @Test
    void noTagsAreAlwaysSatisfied() {
        assertNull(NodeRequirements.firstUnmet(List.of(), hull(HullSize.FRIGATE)));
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

        for (String requirement : NodeRequirements.TAGS) {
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
        assertNull(NodeRequirements.firstUnmet(tags, everything()));
    }

    @Test
    void everyHullRequirementCanBeBothMetAndUnmet() {
        for (String requirement : NodeRequirements.HULL_TAGS) {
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
