package exiledsector.skills.npc.officer;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.characters.ImportantPeopleAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.characters.SkillSpecAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import com.fs.starfarer.api.impl.campaign.ids.Skills;
import exiledsector.TestCsv;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import exiledsector.skills.npc.build.NpcTreeBuild;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcSupplements;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.ship.NpcWeaponShare.FittedWeapon;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.skills.npc.elitefleet.NpcElitePlans;
import exiledsector.skills.npc.plan.NpcBuildPlans;
import exiledsector.skills.npc.plan.NpcBuildarounds;
import exiledsector.skills.npc.plan.NpcShipBuilds;
import exiledsector.skills.npc.plan.NpcShipSlot;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestPerson;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcOfficersTest {

    private static final int ROUTES = 30;
    private static final String ROLE_ROWS = "["
            + "{\"role\": \"brawler\", \"focus\": \"close_range:2; long_range:0.75\", \"job\": \"line\"},"
            + "{\"role\": \"artillery\", \"focus\": \"long_range:2; close_range:-0.5\", \"job\": \"artillery\"},"
            + "{\"role\": \"bastion\", \"focus\": \"tank:2; long_range:1\", \"job\": \"anchor\"},"
            + "{\"role\": \"carrier\", \"focus\": \"strikecraft:2; close_range:-0.8\", \"job\": \"pure_carrier\"}]";
    private static final String THEME_ROWS = "["
            + "{\"plan\": \"raiders\", \"factions\": \"pirates:1\", \"roles\": \"brawler:2\","
            + " \"safety_overrides\": \"true\"},"
            + "{\"plan\": \"carriers\", \"factions\": \"hegemony:1\", \"roles\": \"carrier:10\"}]";
    private static final ShipProfile SHIELDED_CRUISER = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).build();

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() throws Exception {
        game.sector();
        TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, new JSONArray(ROLE_ROWS));
        TestCsv.serve(game.settings(), NpcElitePlans.PLAN_COLUMN, NpcElitePlans.DATA_PATH, new JSONArray(THEME_ROWS));
        NpcRoles.load();
        NpcElitePlans.load();
    }

    private static FleetMemberAPI cruiser(PersonAPI captain) {
        return TestMember.member("cruiser").shipName("HSS Example").hullSpec(TestHullSpec.hullSpec("enforcer").hullSize(HullSize.CRUISER)
                .shieldType(ShieldType.FRONT).build()).captain(captain).build();
    }

    private static FleetMemberAPI flagship(PersonAPI commander) {
        return TestMember.member("flagship").hullSpec(TestHullSpec.hullSpec("enforcer").hullSize(HullSize.CRUISER).shieldType(ShieldType.FRONT).build())
                .captain(commander).flagship().build();
    }

    private static CampaignFleetAPI fleetOf(FleetMemberAPI member, String jobId) {
        return withJob(TestFleet.of(member), member, jobId);
    }

    private static CampaignFleetAPI fleetOf(FleetMemberAPI member, String jobId, int aggression) {
        return withJob(TestFleet.fleet().members(member).aggression(aggression).build(), member, jobId);
    }

    private static CampaignFleetAPI withJob(CampaignFleetAPI fleet, FleetMemberAPI member, String jobId) {
        Map<String, String> jobsByMemberId = new HashMap<>();
        jobsByMemberId.put(member.getId(), jobId);
        fleet.getMemoryWithoutUpdate().set(NpcShipJobs.MEMORY_KEY, jobsByMemberId);
        return fleet;
    }

    private static NpcTreeBuild treeBuild(String roleId, boolean safetyOverrides) {
        return treeBuild(roleId, safetyOverrides, null);
    }

    private static NpcTreeBuild treeBuild(String roleId, boolean safetyOverrides, ShipSkillData shipData) {
        NpcWeaponShare ballistics = NpcWeaponShare.of(List.of(new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false,
                DamageType.KINETIC), new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.KINETIC)),
                NpcWeaponShare.WingShares.NONE);
        NpcBuildIdentity identity = NpcBuildIdentity.focusOf(ballistics, new NpcHullFrame(false, false, 0, false))
                .withRole(NpcRoles.byId(roleId), SHIELDED_CRUISER, safetyOverrides, new Random(1L), NpcSupplements.Source.NO_GAPS);
        return new NpcTreeBuild(shipData, List.of(), roleId, List.of(), identity);
    }

    private static ShipSkillData withFluxGenerator() {
        SkillNode root = TestTrees.root("root", "Root");
        SkillNode generator = TestTrees.node("generator", TestTrees.type(NpcCaptainPersonality.FLUX_GENERATOR_TYPE_ID, SkillTier.NOTABLE).build(), "root");
        return TestTrees.allocated(root, generator);
    }

    private static PersonAPI officer(String personalityId) {
        return TestPerson.officer().personality(personalityId).level(5)
                .skill(Skills.ENERGY_WEAPON_MASTERY, 2f)
                .skill(Skills.MISSILE_SPECIALIZATION, 1f)
                .skill(Skills.SYSTEMS_EXPERTISE, 1f)
                .skill(Skills.HELMSMANSHIP, 1f)
                .skill(Skills.POINT_DEFENSE, 1f)
                .build();
    }

    @Test
    void aShipWithoutAnOfficerFightsWithThePersonalityOfItsRoleAndJob() {
        FleetMemberAPI member = cruiser(TestPerson.defaultCaptain());

        NpcOfficers.fit(fleetOf(member, "artillery"), member, treeBuild("artillery", false));

        assertEquals(Personalities.CAUTIOUS, member.getPersonalityOverride());
    }

    @Test
    void aShipWithoutAnOfficerStartsFromItsFactionsDoctrineAggression() {
        FleetMemberAPI pathArtillery = cruiser(TestPerson.defaultCaptain());
        FleetMemberAPI churchLine = cruiser(TestPerson.defaultCaptain());
        FleetMemberAPI cautiousArtillery = cruiser(TestPerson.defaultCaptain());

        NpcOfficers.fit(fleetOf(pathArtillery, "artillery", 5), pathArtillery, treeBuild("artillery", false));
        NpcOfficers.fit(fleetOf(churchLine, NpcShipJobs.LINE, 3), churchLine, treeBuild("bastion", false));
        NpcOfficers.fit(fleetOf(cautiousArtillery, "artillery", 1), cautiousArtillery, treeBuild("artillery", false));

        assertEquals(Personalities.RECKLESS, pathArtillery.getPersonalityOverride());
        assertEquals(Personalities.AGGRESSIVE, churchLine.getPersonalityOverride());
        assertEquals(Personalities.TIMID, cautiousArtillery.getPersonalityOverride());
    }

    @Test
    void aFleetWithoutAFactionOrDoctrineCountsAsSteady() {
        FleetMemberAPI factionless = cruiser(TestPerson.defaultCaptain());
        CampaignFleetAPI factionlessFleet = fleetOf(factionless, "artillery");
        when(factionlessFleet.getFaction()).thenReturn(null);
        FleetMemberAPI unknownAggression = cruiser(TestPerson.defaultCaptain());

        NpcOfficers.fit(factionlessFleet, factionless, treeBuild("artillery", false));
        NpcOfficers.fit(fleetOf(unknownAggression, NpcShipJobs.LINE, 0), unknownAggression, treeBuild("bastion", false));

        assertEquals(Personalities.CAUTIOUS, factionless.getPersonalityOverride());
        assertEquals(Personalities.STEADY, unknownAggression.getPersonalityOverride());
    }

    @Test
    void aSafetyOverridesShipIsAggressiveInASteadyFactionAndRecklessInABolderOne() {
        FleetMemberAPI steadyMember = cruiser(TestPerson.defaultCaptain());
        FleetMemberAPI boldMember = cruiser(TestPerson.defaultCaptain());

        NpcOfficers.fit(fleetOf(steadyMember, NpcShipJobs.LINE), steadyMember, treeBuild("brawler", true));
        NpcOfficers.fit(fleetOf(boldMember, NpcShipJobs.LINE, 3), boldMember, treeBuild("brawler", true));

        assertEquals(Personalities.AGGRESSIVE, steadyMember.getPersonalityOverride());
        assertEquals(Personalities.RECKLESS, boldMember.getPersonalityOverride());
    }

    @Test
    void aFluxGeneratorBuildIsAtLeastAggressiveAndLiftsATimidOfficer() {
        FleetMemberAPI artilleryShip = cruiser(TestPerson.defaultCaptain());
        PersonAPI cautious = officer(Personalities.CAUTIOUS);
        FleetMemberAPI officeredShip = cruiser(cautious);

        NpcOfficers.fit(fleetOf(artilleryShip, "artillery"), artilleryShip, treeBuild("artillery", false, withFluxGenerator()));
        NpcOfficers.fit(fleetOf(officeredShip, NpcShipJobs.LINE), officeredShip, treeBuild("bastion", false, withFluxGenerator()));

        assertEquals(Personalities.AGGRESSIVE, artilleryShip.getPersonalityOverride());
        assertEquals(Personalities.AGGRESSIVE, cautious.getPersonalityAPI().getId());
    }

    @Test
    void aBuildaroundPersonalityOverridesTheRoleAndTheOfficersOwn() throws Exception {
        NpcShipBuilds.register(new JSONArray("[{\"build\": \"artillery\", \"main\": \"ballistic\", \"range\": \"long\"}]"));
        NpcBuildarounds.register(new JSONArray("[{\"buildaround\": \"martyrs\", \"nodes\": \"safety_overrides\", \"personality\": \"reckless\"}]"));
        NpcBuildPlans.register(new JSONArray("[{\"plan\": \"martyr_line\", \"slot\": \"martyrs\", \"share\": \"rest\", \"builds\": \"artillery\","
                + " \"buildaround\": \"martyrs\"}]"));
        FleetMemberAPI captainless = cruiser(TestPerson.defaultCaptain());
        PersonAPI cautious = officer(Personalities.CAUTIOUS);
        FleetMemberAPI officered = cruiser(cautious);
        NpcShipSlot.store(captainless.getVariant(), "martyr_line", "martyrs", "artillery");
        NpcShipSlot.store(officered.getVariant(), "martyr_line", "martyrs", "artillery");

        NpcOfficers.fit(fleetOf(captainless, "artillery"), captainless, treeBuild("artillery", false));
        NpcOfficers.fit(fleetOf(officered, "artillery"), officered, treeBuild("artillery", false));

        assertEquals(Personalities.RECKLESS, captainless.getPersonalityOverride());
        assertEquals(Personalities.RECKLESS, cautious.getPersonalityAPI().getId());
    }

    @Test
    void anOfficerKeepsHisOwnPersonalityAndHisSkillsAreRepickedForTheBuild() {
        PersonAPI officer = officer(Personalities.RECKLESS);
        FleetMemberAPI member = cruiser(officer);

        NpcOfficers.fit(fleetOf(member, "artillery"), member, treeBuild("artillery", false));

        assertEquals(Personalities.RECKLESS, officer.getPersonalityAPI().getId());
        assertNull(member.getPersonalityOverride());
        assertEquals(2f, officer.getStats().getSkillLevel(Skills.BALLISTIC_MASTERY));
        assertEquals(0f, officer.getStats().getSkillLevel(Skills.ENERGY_WEAPON_MASTERY));
        assertEquals(5, NpcOfficerSkills.heldBy(officer.getStats()).skillIds().size());
        assertEquals(1, NpcOfficerSkills.heldBy(officer.getStats()).eliteCount());
    }

    @Test
    void aSafetyOverridesBuildLiftsATimidOrCautiousOfficerToAggressiveAndLeavesTheRest() {
        PersonAPI cautious = officer(Personalities.CAUTIOUS);
        PersonAPI steady = officer(Personalities.STEADY);
        FleetMemberAPI cautiousShip = cruiser(cautious);
        FleetMemberAPI steadyShip = cruiser(steady);

        NpcOfficers.fit(fleetOf(cautiousShip, NpcShipJobs.LINE), cautiousShip, treeBuild("brawler", true));
        NpcOfficers.fit(fleetOf(steadyShip, NpcShipJobs.LINE), steadyShip, treeBuild("brawler", true));

        assertEquals(Personalities.AGGRESSIVE, cautious.getPersonalityAPI().getId());
        assertEquals(Personalities.STEADY, steady.getPersonalityAPI().getId());
    }

    @Test
    void aiCoresImportantPeopleAndOfficersWithTheirOwnRulesAreLeftAlone() {
        PersonAPI aiCore = TestPerson.officer().aiCore().personality("fearless").skill(Skills.ENERGY_WEAPON_MASTERY, 2f).build();
        PersonAPI storyCharacter = officer(Personalities.RECKLESS);
        PersonAPI capped = officer(Personalities.RECKLESS);
        capped.getMemoryWithoutUpdate().set(MemFlags.OFFICER_MAX_LEVEL, 7);
        PersonAPI modded = TestPerson.officer().personality(Personalities.RECKLESS).skill("modded_gunnery", 1f)
                .skill(Skills.ENERGY_WEAPON_MASTERY, 1f).build();
        ImportantPeopleAPI importantPeople = mock(ImportantPeopleAPI.class);
        when(importantPeople.containsPerson(storyCharacter)).thenReturn(true);
        when(game.sector().getImportantPeople()).thenReturn(importantPeople);

        for (PersonAPI captain : List.of(aiCore, storyCharacter, capped, modded)) {
            FleetMemberAPI member = cruiser(captain);
            String personalityBefore = captain.getPersonalityAPI().getId();

            NpcOfficers.fit(fleetOf(member, "artillery"), member, treeBuild("artillery", false));

            assertEquals(personalityBefore, captain.getPersonalityAPI().getId());
            assertEquals(0f, captain.getStats().getSkillLevel(Skills.BALLISTIC_MASTERY));
            assertNull(member.getPersonalityOverride());
        }
    }

    @Test
    void theCommanderOfAMissionFleetIsLeftAloneButItsOtherOfficersAreFitted() {
        PersonAPI commander = officer(Personalities.RECKLESS);
        PersonAPI lieutenant = officer(Personalities.RECKLESS);
        FleetMemberAPI flagship = flagship(commander);
        FleetMemberAPI escort = cruiser(lieutenant);
        CampaignFleetAPI missionFleet = TestFleet.fleet().members(flagship, escort).commander(commander).build();
        missionFleet.getMemoryWithoutUpdate().set(MemFlags.ENTITY_MISSION_IMPORTANT, true);

        NpcOfficers.fit(missionFleet, flagship, treeBuild("artillery", false));
        NpcOfficers.fit(missionFleet, escort, treeBuild("artillery", false));

        assertEquals(0f, commander.getStats().getSkillLevel(Skills.BALLISTIC_MASTERY));
        assertEquals(2f, commander.getStats().getSkillLevel(Skills.ENERGY_WEAPON_MASTERY));
        assertEquals(2f, lieutenant.getStats().getSkillLevel(Skills.BALLISTIC_MASTERY));
    }

    @Test
    void theCommandersOfWarFleetsAndRaidersAreFitted() {
        for (String fleetFlag : List.of(MemFlags.MEMORY_KEY_WAR_FLEET, MemFlags.MEMORY_KEY_RAIDER)) {
            PersonAPI commander = officer(Personalities.STEADY);
            FleetMemberAPI flagship = flagship(commander);
            CampaignFleetAPI fleet = TestFleet.fleet().members(flagship).commander(commander).build();
            fleet.getMemoryWithoutUpdate().set(fleetFlag, true);

            NpcOfficers.fit(fleet, flagship, treeBuild("artillery", false));

            assertEquals(2f, commander.getStats().getSkillLevel(Skills.BALLISTIC_MASTERY), fleetFlag);
        }
    }

    @Test
    void aFleetCommanderLeansHisAdmiralSkillsTowardsTheElitePlanAndKeepsTheirCount() {
        when(game.settings().getSkillSpec(anyString())).thenAnswer(invocation -> admiralSpec(invocation.getArgument(0)));
        int carrierTakes = 0;
        for (int route = 0; route < ROUTES; route++) {
            PersonAPI commander = TestPerson.officer().personality(Personalities.STEADY).level(5)
                    .skill(Skills.ENERGY_WEAPON_MASTERY, 1f)
                    .admiralSkill(Skills.TACTICAL_DRILLS)
                    .admiralSkill(Skills.COORDINATED_MANEUVERS)
                    .build();
            FleetMemberAPI flagship = cruiser(commander);
            CampaignFleetAPI fleet = TestFleet.fleet().members(flagship).commander(commander).build();
            when(fleet.getId()).thenReturn("fleet_" + route);
            fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.PLAN_MEMORY_KEY, "carriers");

            NpcOfficers.fit(fleet, flagship, treeBuild("bastion", false));

            List<String> admiralSkills = admiralSkillsOf(commander);
            assertEquals(2, admiralSkills.size(), admiralSkills.toString());
            carrierTakes += admiralSkills.contains(Skills.CARRIER_GROUP) || admiralSkills.contains(Skills.FIGHTER_UPLINK) ? 1 : 0;
        }
        assertTrue(carrierTakes > ROUTES * 3 / 4, Integer.toString(carrierTakes));
    }

    @Test
    void aFleetWithoutAnElitePlanKeepsItsCommandersAdmiralSkills() {
        when(game.settings().getSkillSpec(anyString())).thenAnswer(invocation -> admiralSpec(invocation.getArgument(0)));
        PersonAPI commander = TestPerson.officer().personality(Personalities.STEADY).skill(Skills.ENERGY_WEAPON_MASTERY, 1f)
                .admiralSkill(Skills.TACTICAL_DRILLS).build();
        FleetMemberAPI flagship = cruiser(commander);
        CampaignFleetAPI fleet = TestFleet.fleet().members(flagship).commander(commander).build();

        NpcOfficers.fit(fleet, flagship, treeBuild("bastion", false));

        assertEquals(List.of(Skills.TACTICAL_DRILLS), admiralSkillsOf(commander));
    }

    private static List<String> admiralSkillsOf(PersonAPI commander) {
        return NpcCommanderSkills.LEANED_ADMIRAL_SKILL_IDS.stream().filter(skillId -> commander.getStats().getSkillLevel(skillId) > 0f).toList();
    }

    private static SkillSpecAPI admiralSpec(String skillId) {
        boolean admiral = NpcCommanderSkills.LEANED_ADMIRAL_SKILL_IDS.contains(skillId);
        return mock(SkillSpecAPI.class, invocation -> switch (invocation.getMethod().getName()) {
            case "getId" -> skillId;
            case "isAdmiralSkill" -> admiral;
            case "hasTag" -> false;
            default -> null;
        });
    }

    @Test
    void anOfficerAssignedLaterIsFittedOnceAndTheSameOfficerIsNotRepicked() {
        FleetMemberAPI member = cruiser(TestPerson.defaultCaptain());
        CampaignFleetAPI fleet = fleetOf(member, "artillery");
        NpcOfficers.fit(fleet, member, treeBuild("artillery", false));
        PersonAPI officer = officer(Personalities.STEADY);
        member.setCaptain(officer);

        NpcOfficers.refresh(fleet, member);
        float fittedMastery = officer.getStats().getSkillLevel(Skills.BALLISTIC_MASTERY);
        officer.getStats().setSkillLevel(Skills.BALLISTIC_MASTERY, 0f);
        NpcOfficers.refresh(fleet, member);

        assertEquals(2f, fittedMastery);
        assertEquals(0f, officer.getStats().getSkillLevel(Skills.BALLISTIC_MASTERY));
    }

    @Test
    void theFitIsStoredAndSurvivesAnEncodeRoundTrip() {
        FleetMemberAPI member = cruiser(TestPerson.defaultCaptain());
        CampaignFleetAPI fleet = fleetOf(member, "artillery");

        NpcOfficers.fit(fleet, member, treeBuild("artillery", false));

        NpcOfficerFit stored = NpcOfficerFits.stored(fleet.getMemoryWithoutUpdate(), member);
        assertEquals(Personalities.CAUTIOUS, stored.personalityId());
        assertEquals("artillery", stored.roleId());
        assertEquals(stored, NpcOfficerFit.decode(stored.encode()));
        assertEquals(stored.forOfficer("officer-7"), NpcOfficerFit.decode(stored.forOfficer("officer-7").encode()));
        assertNull(NpcOfficerFit.decode("broken"));
    }

    @Test
    void aFitStoredBeforeBoldnessWasRecordedTakesItsBoldnessFromSafetyOverrides() {
        NpcOfficerFit safetyOverrides = NpcOfficerFit.decode("aggressive|brawler|CLOSE|true|||");
        NpcOfficerFit plain = NpcOfficerFit.decode("cautious|artillery|LONG|false|||");

        assertTrue(safetyOverrides.needsBoldness());
        assertFalse(plain.needsBoldness());
    }

    @Test
    void automatedShipsAndShipsWithoutATreeAreLeftAlone() {
        FleetMemberAPI automated = TestMember.member("drone").hullSize(HullSize.CRUISER).mods(HullMods.AUTOMATED).captain(TestPerson.defaultCaptain())
                .build();
        FleetMemberAPI unlevelled = cruiser(TestPerson.defaultCaptain());

        NpcOfficers.fit(fleetOf(automated, NpcShipJobs.LINE), automated, treeBuild("brawler", true));
        NpcOfficers.fit(fleetOf(unlevelled, NpcShipJobs.LINE), unlevelled, null);

        assertNull(automated.getPersonalityOverride());
        assertNull(unlevelled.getPersonalityOverride());
    }

    @Test
    void aRecoveredShipForgetsTheNpcPersonality() {
        FleetMemberAPI member = cruiser(TestPerson.defaultCaptain());
        NpcOfficers.fit(fleetOf(member, "artillery"), member, treeBuild("artillery", false));

        NpcOfficers.forgetPersonality(member);

        assertNull(member.getPersonalityOverride());
    }

    @Test
    void aRebuiltShipForgetsItsStoredOfficerFitUntilItsTreeRegrows() {
        FleetMemberAPI member = cruiser(TestPerson.defaultCaptain());
        CampaignFleetAPI fleet = fleetOf(member, "artillery");
        NpcOfficers.fit(fleet, member, treeBuild("artillery", false));

        NpcOfficers.forgetFit(fleet, member);

        assertNull(member.getPersonalityOverride());
        assertNull(NpcOfficerFits.stored(fleet.getMemoryWithoutUpdate(), member));
    }

    @Test
    void aRespawnedRouteFleetRepicksTheSameSkillsForTheSameShip() {
        Set<Map<String, Float>> distinctPicks = new HashSet<>();
        for (int route = 0; route < ROUTES; route++) {
            String routeSeed = Long.toString(route, Character.MAX_RADIX);
            Map<String, Float> first = fittedSkills(routeSeed, "first_" + route);
            Map<String, Float> respawned = fittedSkills(routeSeed, "respawned_" + route);

            assertEquals(first, respawned, routeSeed);
            distinctPicks.add(first);
        }
        assertTrue(distinctPicks.size() > 1, distinctPicks.toString());
    }

    private Map<String, Float> fittedSkills(String routeSeed, String fleetId) {
        PersonAPI officer = officer(Personalities.STEADY);
        FleetMemberAPI member = cruiser(officer);
        CampaignFleetAPI fleet = fleetOf(member, NpcShipJobs.LINE);
        when(fleet.getId()).thenReturn(fleetId);
        fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.SEED_MEMORY_KEY, routeSeed);

        NpcOfficers.fit(fleet, member, treeBuild("bastion", false));

        Map<String, Float> levels = new HashMap<>();
        for (String skillId : NpcOfficerSkills.heldBy(officer.getStats()).skillIds()) {
            levels.put(skillId, officer.getStats().getSkillLevel(skillId));
        }
        return levels;
    }
}
