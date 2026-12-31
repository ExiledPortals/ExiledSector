package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.TestCsv;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.skills.tags.RealThemeTags;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcShipBuildsTest {

    private static final String ROLE_ROWS = "[{\"role\": \"artillery\", \"focus\": \"long_range:2\"}, {\"role\": \"bastion\", \"focus\": \"tank:2\"}]";
    private static final String JOB_ROWS = "[{\"job\": \"anchor\", \"burst\": \"0.25\"}, {\"job\": \"line\", \"burst\": \"0.25\"}]";

    @BeforeEach
    void loadRolesJobsAndTags() throws Exception {
        RealThemeTags.load();
        try (TestGame game = TestGame.open()) {
            TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, new JSONArray(ROLE_ROWS));
            TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, new JSONArray(JOB_ROWS));
            NpcRoles.load();
            NpcJobs.load();
        }
    }

    @Test
    void aShipBuildCarriesEveryColumn() throws Exception {
        assertEquals(List.of(), NpcShipBuilds.register(new JSONArray("[{\"build\": \"beam_artillery\", \"hulls\": \"cruiser; capital; shield; no_bays\","
                + " \"main\": \"beam\", \"complement\": \"missile\", \"range\": \"long\", \"role\": \"artillery\", \"job\": \"anchor\","
                + " \"pressure\": \"beam\", \"spike\": \"missile\", \"finisher\": \"\", \"tree_focus\": \"beam:2; long_range:1.5\","
                + " \"officer_skills\": \"gunnery_implants:2\"}]")));

        NpcShipBuild beamArtillery = NpcShipBuilds.byId("beam_artillery");

        assertEquals(Set.of(HullSize.CRUISER, HullSize.CAPITAL_SHIP), beamArtillery.hulls().hullSizes());
        assertEquals(Set.of(NpcPlanHullFact.SHIELD), beamArtillery.hulls().requiredFacts());
        assertEquals(Set.of(NpcPlanHullFact.BAYS), beamArtillery.hulls().excludedFacts());
        assertEquals(NpcWeaponFamily.BEAM, beamArtillery.mainGroup());
        assertEquals(Set.of(NpcWeaponFamily.MISSILE), beamArtillery.complementGroups());
        assertEquals(NpcPlanRange.LONG, beamArtillery.range());
        assertEquals("artillery", beamArtillery.roleId());
        assertEquals("anchor", beamArtillery.jobId());
        assertEquals(Set.of(NpcWeaponFamily.BEAM), beamArtillery.pressureGroups());
        assertEquals(Set.of(NpcWeaponFamily.MISSILE), beamArtillery.spikeGroups());
        assertEquals(Set.of(), beamArtillery.finisherGroups());
        assertEquals(Map.of("beam", 2f, "long_range", 1.5f), beamArtillery.treeFocus());
        assertEquals(Map.of("gunnery_implants", 2f), beamArtillery.officerSkills());
        assertNull(NpcShipBuilds.byId("unknown"));
    }

    @Test
    void unknownIdsAndBadValuesAreNamedAndBuildsWithoutAMainGroupSkipped() throws Exception {
        List<String> problems = NpcShipBuilds.register(new JSONArray("["
                + "{\"build\": \"typos\", \"hulls\": \"cruser\", \"main\": \"ballistic\", \"complement\": \"misile\", \"range\": \"far\","
                + " \"role\": \"artilery\", \"job\": \"anchr\", \"tree_focus\": \"not_a_tag:1; beam:1\", \"officer_skills\": \"gunery:1\"},"
                + "{\"build\": \"no_main\", \"main\": \"railguns\"},"
                + "{\"build\": \"typos\", \"main\": \"ballistic\", \"range\": \"mid\"}]"));

        assertEquals(List.of(
                "typos hulls = 'cruser (not a hull size or a hull fact)'",
                "typos complement = 'misile (needs one of ballistic, non_beam_energy, beam, missile, strikecraft)'",
                "typos range = 'far (needs close, mid or long)'",
                "typos role = 'artilery (needs one of artillery, bastion)'",
                "typos job = 'anchr (needs one of anchor, line)'",
                "typos tree_focus = 'not_a_tag (not a ship theme tag or NPC tag)'",
                "typos officer_skills = 'gunery:1 (unknown id)'",
                "no_main skipped: its main group 'railguns' is not one of ballistic, non_beam_energy, beam, missile, strikecraft",
                "typos skipped: another row already has this build id"), problems);
        assertEquals(Map.of("beam", 1f), NpcShipBuilds.byId("typos").treeFocus());
    }

    @Test
    void aShipBuildAdmitsHullsOfItsSizesAndFactsThatCanMountItsMainGroup() throws Exception {
        NpcShipBuilds.register(new JSONArray("["
                + "{\"build\": \"beam_cruiser\", \"hulls\": \"cruiser; no_bays\", \"main\": \"beam\"},"
                + "{\"build\": \"shielded_carrier\", \"hulls\": \"shield\", \"main\": \"strikecraft\"},"
                + "{\"build\": \"missile_boat\", \"hulls\": \"missile_slots\", \"main\": \"ballistic\"}]"));
        NpcPlanHull energyCruiser = hull(HullSize.CRUISER, 0, true, Map.of(WeaponType.ENERGY, 4f, WeaponType.BALLISTIC, 4f));
        NpcPlanHull ballisticCruiser = hull(HullSize.CRUISER, 0, true, Map.of(WeaponType.ENERGY, 1f, WeaponType.BALLISTIC, 6f));
        NpcPlanHull energyCarrier = hull(HullSize.CRUISER, 2, true, Map.of(WeaponType.ENERGY, 4f));
        NpcPlanHull unshieldedCarrier = hull(HullSize.DESTROYER, 1, false, Map.of(WeaponType.MISSILE, 2f));
        NpcPlanHull compositeHull = hull(HullSize.FRIGATE, 0, false, Map.of(WeaponType.COMPOSITE, 2f));

        assertTrue(NpcShipBuilds.byId("beam_cruiser").admits(energyCruiser));
        assertFalse(NpcShipBuilds.byId("beam_cruiser").admits(ballisticCruiser));
        assertFalse(NpcShipBuilds.byId("beam_cruiser").admits(energyCarrier));
        assertTrue(NpcShipBuilds.byId("shielded_carrier").admits(energyCarrier));
        assertFalse(NpcShipBuilds.byId("shielded_carrier").admits(unshieldedCarrier));
        assertFalse(NpcShipBuilds.byId("shielded_carrier").admits(energyCruiser));
        assertTrue(NpcShipBuilds.byId("missile_boat").admits(compositeHull));
        assertFalse(NpcShipBuilds.byId("missile_boat").admits(unshieldedCarrier));
    }

    @Test
    void theCarrierFactTakesOnlyHullsTheGameHintsAsCarriers() throws Exception {
        NpcShipBuilds.register(new JSONArray("[{\"build\": \"carrier_only\", \"hulls\": \"carrier\", \"main\": \"strikecraft\"},"
                + "{\"build\": \"no_carriers\", \"hulls\": \"no_carrier\", \"main\": \"strikecraft\"}]"));
        ShipHullSpecAPI carrierSpec = TestHullSpec.hullSpec("condor").fighterBays(2).hints(ShipTypeHints.CARRIER).build();
        ShipHullSpecAPI cruiserWithABaySpec = TestHullSpec.hullSpec("anubis").fighterBays(1).build();

        assertTrue(NpcShipBuilds.byId("carrier_only").admits(NpcPlanHull.of(carrierSpec)));
        assertFalse(NpcShipBuilds.byId("carrier_only").admits(NpcPlanHull.of(cruiserWithABaySpec)));
        assertFalse(NpcShipBuilds.byId("no_carriers").admits(NpcPlanHull.of(carrierSpec)));
        assertTrue(NpcShipBuilds.byId("no_carriers").admits(NpcPlanHull.of(cruiserWithABaySpec)));
    }

    @Test
    void aShipBuildTakesNoShipWhoseTemplateVariantCarriesNoWeaponsOfItsMainGroup() throws Exception {
        NpcShipBuilds.register(new JSONArray("[{\"build\": \"breaker\", \"main\": \"ballistic\"}, {\"build\": \"carrier\", \"main\": \"strikecraft\"}]"));
        NpcHullFrame carrierFrame = new NpcHullFrame(false, false, 3, false, Map.of(WeaponType.BALLISTIC, 8f, WeaponType.MISSILE, 4f));
        NpcPlanHull bareHull = new NpcPlanHull(HullSize.CRUISER, true, false, carrierFrame, 0f);
        NpcPlanHull pureCarrierTemplate = new NpcPlanHull(HullSize.CRUISER, true, false, carrierFrame, 0f,
                Set.of(NpcWeaponFamily.STRIKECRAFT, NpcWeaponFamily.MISSILE));
        NpcPlanHull gunshipTemplate = new NpcPlanHull(HullSize.CRUISER, true, false, carrierFrame, 0f,
                Set.of(NpcWeaponFamily.STRIKECRAFT, NpcWeaponFamily.BALLISTIC));

        assertTrue(NpcShipBuilds.byId("breaker").admits(bareHull));
        assertFalse(NpcShipBuilds.byId("breaker").admits(pureCarrierTemplate));
        assertEquals(0f, NpcShipBuilds.byId("breaker").score(pureCarrierTemplate));
        assertTrue(NpcShipBuilds.byId("breaker").admits(gunshipTemplate));
        assertTrue(NpcShipBuilds.byId("carrier").admits(pureCarrierTemplate));
    }

    private static NpcPlanHull hull(HullSize hullSize, int fighterBays, boolean shielded, Map<WeaponType, Float> slotWeightByType) {
        return new NpcPlanHull(hullSize, shielded, false, new NpcHullFrame(false, false, fighterBays, false, slotWeightByType), 0f);
    }
}
