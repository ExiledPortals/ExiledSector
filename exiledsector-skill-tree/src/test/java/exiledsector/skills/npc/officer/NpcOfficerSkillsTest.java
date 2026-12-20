package exiledsector.skills.npc.officer;

import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.ids.Skills;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.identity.NpcRangeBand;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.testkit.TestPerson;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcOfficerSkillsTest {

    private static final int SEEDS = 50;
    private static final int OFFICER_LEVEL = 6;
    private static final float FULL_REPICK = 1f;
    private static final float HALF_REPICK = 0.5f;

    private static NpcOfficerBuild build(Set<NpcWeaponFamily> focus, Set<NpcDefenceLayer> layers, NpcRangeBand band, boolean safetyOverrides,
                                         NpcRole role, String jobId) {
        return new NpcOfficerBuild(focus, layers, band, safetyOverrides, role, jobId, !layers.equals(Set.of(NpcDefenceLayer.ARMOUR)), Map.of(),
                List.of());
    }

    private static NpcOfficerBuild ballisticShieldLine() {
        return build(Set.of(NpcWeaponFamily.BALLISTIC), Set.of(NpcDefenceLayer.SHIELD), NpcRangeBand.LONG, false, NpcCaptainPersonalityTest.BASTION,
                NpcShipJobs.LINE);
    }

    private static NpcOfficerBuild closeRangeEnergy() {
        return build(Set.of(NpcWeaponFamily.NON_BEAM_ENERGY), Set.of(NpcDefenceLayer.SHIELD), NpcRangeBand.CLOSE, true,
                NpcCaptainPersonalityTest.BRAWLER, NpcShipJobs.LINE);
    }

    private static List<String> held(int skillCount) {
        return NpcOfficerSkills.MANAGED_SKILL_IDS.subList(0, skillCount);
    }

    private static PersonAPI vanillaOfficer() {
        return TestPerson.officer().level(OFFICER_LEVEL)
                .skill(Skills.HELMSMANSHIP, 2f)
                .skill(Skills.MISSILE_SPECIALIZATION, 1f)
                .skill(Skills.POINT_DEFENSE, 1f)
                .skill(Skills.ENERGY_WEAPON_MASTERY, 2f)
                .skill(Skills.SYSTEMS_EXPERTISE, 1f)
                .skill(Skills.COMBAT_ENDURANCE, 1f)
                .nonCombatSkill("crew_training", 1f)
                .build();
    }

    @Test
    void aBallisticShieldShipTakesBallisticMasteryAndFieldModulationAndNoOtherWeaponMastery() {
        for (int seed = 0; seed < SEEDS; seed++) {
            NpcOfficerSkills.Pick pick = NpcOfficerSkills.pick(ballisticShieldLine(), held(6), 2, FULL_REPICK, new Random(seed));

            assertEquals(List.of(Skills.BALLISTIC_MASTERY, Skills.FIELD_MODULATION), pick.skillIds().subList(0, 2));
            assertFalse(pick.skillIds().contains(Skills.ENERGY_WEAPON_MASTERY));
            assertFalse(pick.skillIds().contains(Skills.MISSILE_SPECIALIZATION));
            assertEquals(Set.of(Skills.BALLISTIC_MASTERY, Skills.FIELD_MODULATION), pick.eliteSkillIds());
        }
    }

    @Test
    void aCloseRangeEnergyBuildNeverTakesGunneryImplants() {
        for (int seed = 0; seed < SEEDS; seed++) {
            NpcOfficerSkills.Pick pick = NpcOfficerSkills.pick(closeRangeEnergy(), held(10), 1, FULL_REPICK, new Random(seed));

            assertTrue(pick.skillIds().contains(Skills.ENERGY_WEAPON_MASTERY));
            assertFalse(pick.skillIds().contains(Skills.GUNNERY_IMPLANTS));
        }
    }

    @Test
    void aLongRangeRoleTakesGunneryImplantsAfterItsFocusAndLayer() {
        NpcOfficerBuild artillery = build(Set.of(NpcWeaponFamily.BEAM), Set.of(NpcDefenceLayer.SHIELD), NpcRangeBand.LONG, false,
                NpcCaptainPersonalityTest.ARTILLERY, "artillery");

        NpcOfficerSkills.Pick pick = NpcOfficerSkills.pick(artillery, held(3), 0, FULL_REPICK, new Random(1L));

        assertEquals(List.of(Skills.ENERGY_WEAPON_MASTERY, Skills.FIELD_MODULATION, Skills.GUNNERY_IMPLANTS), pick.skillIds());
    }

    @Test
    void escortsAndScreensTakePointDefenseAndArmouredShipsTheArmourSkills() {
        NpcOfficerBuild armouredEscort = build(Set.of(NpcWeaponFamily.BALLISTIC), Set.of(NpcDefenceLayer.ARMOUR), NpcRangeBand.LONG, false,
                NpcCaptainPersonalityTest.BASTION, NpcShipJobs.ESCORT);

        NpcOfficerSkills.Pick pick = NpcOfficerSkills.pick(armouredEscort, held(4), 0, FULL_REPICK, new Random(1L));

        assertEquals(List.of(Skills.BALLISTIC_MASTERY, Skills.POINT_DEFENSE, Skills.IMPACT_MITIGATION, Skills.POLARIZED_ARMOR), pick.skillIds());
    }

    @Test
    void aShipWithoutShieldsOrPhaseNeverTakesFieldModulation() {
        NpcOfficerBuild shieldless = build(Set.of(NpcWeaponFamily.BALLISTIC), Set.of(NpcDefenceLayer.ARMOUR), NpcRangeBand.LONG, false,
                NpcCaptainPersonalityTest.BASTION, NpcShipJobs.LINE);

        for (int seed = 0; seed < SEEDS; seed++) {
            assertFalse(NpcOfficerSkills.pick(shieldless, held(10), 2, FULL_REPICK, new Random(seed)).skillIds().contains(Skills.FIELD_MODULATION));
        }
    }

    @Test
    void anOfficerWithMoreSkillsThanTheBuildAllowsKeepsHisOwnInTheLeftoverSlots() {
        NpcOfficerBuild shieldlessBrawler = build(Set.of(), Set.of(NpcDefenceLayer.ARMOUR), NpcRangeBand.CLOSE, false,
                NpcCaptainPersonalityTest.BRAWLER, NpcShipJobs.LINE);
        List<String> disallowed = List.of(Skills.BALLISTIC_MASTERY, Skills.ENERGY_WEAPON_MASTERY, Skills.MISSILE_SPECIALIZATION,
                Skills.GUNNERY_IMPLANTS, Skills.FIELD_MODULATION);
        List<String> allowed = NpcOfficerSkills.MANAGED_SKILL_IDS.stream().filter(skillId -> !disallowed.contains(skillId)).toList();
        List<String> heldSkillIds = new ArrayList<>(allowed);
        heldSkillIds.add(Skills.MISSILE_SPECIALIZATION);
        heldSkillIds.add(Skills.BALLISTIC_MASTERY);

        for (int seed = 0; seed < SEEDS; seed++) {
            NpcOfficerSkills.Pick pick = NpcOfficerSkills.pick(shieldlessBrawler, heldSkillIds, 0, FULL_REPICK, new Random(seed));

            assertEquals(new HashSet<>(heldSkillIds), new HashSet<>(pick.skillIds()));
            assertTrue(allowed.containsAll(pick.skillIds().subList(0, allowed.size())));
        }
    }

    @Test
    void aCarrierLeansOnTheSkillsThatKeepItAliveWhileItsWingsFight() {
        NpcOfficerBuild carrier = build(Set.of(NpcWeaponFamily.STRIKECRAFT), Set.of(NpcDefenceLayer.SHIELD), NpcRangeBand.NONE, false,
                NpcCaptainPersonalityTest.CARRIER, NpcShipJobs.PURE_CARRIER);

        NpcOfficerSkills.Pick pick = NpcOfficerSkills.pick(carrier, held(4), 1, FULL_REPICK, new Random(1L));

        assertEquals(List.of(Skills.FIELD_MODULATION, Skills.HELMSMANSHIP, Skills.DAMAGE_CONTROL, Skills.COMBAT_ENDURANCE), pick.skillIds());
        assertEquals(Set.of(Skills.FIELD_MODULATION), pick.eliteSkillIds());
    }

    @Test
    void theFleetThemeLeansTheFillerSkills() {
        NpcOfficerBuild plain = ballisticShieldLine();
        NpcOfficerBuild themed = new NpcOfficerBuild(plain.focusFamilies(), plain.layers(), plain.band(), false, plain.role(), plain.jobId(), true,
                Map.of(Skills.TARGET_ANALYSIS, 50f), List.of());
        int plainTakes = 0;
        int themedTakes = 0;
        for (int seed = 0; seed < SEEDS; seed++) {
            plainTakes += NpcOfficerSkills.pick(plain, held(4), 0, FULL_REPICK, new Random(seed)).skillIds().contains(Skills.TARGET_ANALYSIS) ? 1 : 0;
            themedTakes += NpcOfficerSkills.pick(themed, held(4), 0, FULL_REPICK, new Random(seed)).skillIds().contains(Skills.TARGET_ANALYSIS) ? 1 : 0;
        }

        assertTrue(themedTakes > plainTakes, themedTakes + " against " + plainTakes);
        assertTrue(themedTakes > SEEDS * 0.8f, String.valueOf(themedTakes));
    }

    @Test
    void aRepickKeepsTheOfficersLevelSkillCountAndEliteCountAndLeavesOtherSkillsAlone() {
        PersonAPI officer = vanillaOfficer();

        assertTrue(NpcOfficerSkills.repick(officer.getStats(), ballisticShieldLine(), FULL_REPICK, new Random(7L)));

        NpcOfficerSkills.Held held = NpcOfficerSkills.heldBy(officer.getStats());
        assertEquals(6, held.skillIds().size());
        assertEquals(2, held.eliteCount());
        assertEquals(OFFICER_LEVEL, officer.getStats().getLevel());
        assertEquals(1f, officer.getStats().getSkillLevel("crew_training"));
        assertEquals(2f, officer.getStats().getSkillLevel(Skills.BALLISTIC_MASTERY));
        assertEquals(2f, officer.getStats().getSkillLevel(Skills.FIELD_MODULATION));
        assertEquals(0f, officer.getStats().getSkillLevel(Skills.ENERGY_WEAPON_MASTERY));
        assertEquals(0f, officer.getStats().getSkillLevel(Skills.MISSILE_SPECIALIZATION));
    }

    @Test
    void theSameSeedRepicksTheSameSkillsAndRepickingAgainChangesNothing() {
        Set<List<String>> picks = new HashSet<>();
        for (int seed = 0; seed < SEEDS; seed++) {
            PersonAPI first = vanillaOfficer();
            PersonAPI second = vanillaOfficer();
            NpcOfficerSkills.repick(first.getStats(), ballisticShieldLine(), FULL_REPICK, new Random(seed));
            NpcOfficerSkills.repick(second.getStats(), ballisticShieldLine(), FULL_REPICK, new Random(seed));
            Map<String, Float> firstLevels = levels(first);

            assertEquals(firstLevels, levels(second));
            NpcOfficerSkills.repick(first.getStats(), ballisticShieldLine(), FULL_REPICK, new Random(seed));
            assertEquals(firstLevels, levels(first));
            picks.add(NpcOfficerSkills.heldBy(first.getStats()).skillIds());
        }
        assertTrue(picks.size() > 1, picks.toString());
    }

    @Test
    void anOfficerWithoutManagedSkillsIsLeftAlone() {
        PersonAPI officer = TestPerson.officer().nonCombatSkill("crew_training", 1f).build();

        assertFalse(NpcOfficerSkills.repick(officer.getStats(), ballisticShieldLine(), FULL_REPICK, new Random(1L)));
        assertEquals(1f, officer.getStats().getSkillLevel("crew_training"));
    }

    @Test
    void aCombatSkillFromAnotherModCountsAsTheOfficersOwnRules() {
        assertTrue(NpcOfficerSkills.holdsOtherCombatSkills(TestPerson.officer().skill("modded_gunnery", 1f).build().getStats()));
        assertFalse(NpcOfficerSkills.holdsOtherCombatSkills(vanillaOfficer().getStats()));
    }

    @Test
    void aHalfRepickTakesTheFirstHalfOfTheFullPickAndKeepsTheRestOfTheHeldSkills() {
        List<String> heldSkillIds = NpcOfficerSkills.heldBy(vanillaOfficer().getStats()).skillIds();
        for (int seed = 0; seed < SEEDS; seed++) {
            List<String> full = NpcOfficerSkills.pick(ballisticShieldLine(), heldSkillIds, 2, FULL_REPICK, new Random(seed)).skillIds();
            List<String> half = NpcOfficerSkills.pick(ballisticShieldLine(), heldSkillIds, 2, HALF_REPICK, new Random(seed)).skillIds();

            assertEquals(heldSkillIds.size(), half.size(), "seed " + seed);
            assertEquals(full.subList(0, 3), half.subList(0, 3), "seed " + seed);
            assertTrue(heldSkillIds.containsAll(half.subList(3, half.size())), "seed " + seed + ": " + half);
        }
    }

    @Test
    void repickingAgainAtHalfShareChangesNothing() {
        for (int seed = 0; seed < SEEDS; seed++) {
            PersonAPI officer = vanillaOfficer();
            NpcOfficerSkills.repick(officer.getStats(), ballisticShieldLine(), HALF_REPICK, new Random(seed));
            Map<String, Float> firstLevels = levels(officer);

            NpcOfficerSkills.repick(officer.getStats(), ballisticShieldLine(), HALF_REPICK, new Random(seed));

            assertEquals(firstLevels, levels(officer), "seed " + seed);
        }
    }

    private static Map<String, Float> levels(PersonAPI officer) {
        Map<String, Float> levels = new HashMap<>();
        for (String skillId : NpcOfficerSkills.MANAGED_SKILL_IDS) {
            float level = officer.getStats().getSkillLevel(skillId);
            if (level > 0f) {
                levels.put(skillId, level);
            }
        }
        return levels;
    }
}
