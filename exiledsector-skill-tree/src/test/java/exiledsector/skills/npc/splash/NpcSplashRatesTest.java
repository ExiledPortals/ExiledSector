package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.npc.elitefleet.NpcElitePlans;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcSplashRatesTest {

    private static final float HIGH_QUALITY = 1f;
    private static final float TOLERANCE = 1e-5f;

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void loadShippedRates() throws Exception {
        TestCsv.serve(game.settings(), NpcSplashRates.SOURCE_COLUMN, NpcSplashRates.DATA_PATH, ProjectFiles.csvRows(NpcSplashRates.DATA_PATH));
        NpcSplashRates.load();
    }

    private static NpcSplashRates.Rate rate(String factionId, String fleetType, String elitePlanId, NpcBuildQuality quality, float fleetQuality) {
        return NpcSplashRates.of(new NpcSplashRates.FleetToSplash(factionId, fleetType, elitePlanId, false, quality, fleetQuality, null));
    }

    @Test
    void factionPatrolsSplashRarelyAndPiratesOftenWithLowTierWeapons() {
        NpcSplashRates.Rate patrol = rate(Factions.HEGEMONY, FleetTypes.PATROL_MEDIUM, null, NpcBuildQuality.FACTION, HIGH_QUALITY);
        NpcSplashRates.Rate pirates = rate(Factions.PIRATES, FleetTypes.PATROL_MEDIUM, null, NpcBuildQuality.FACTION, HIGH_QUALITY);

        assertTrue(pirates.shipChance() >= patrol.shipChance() * 5f, "pirates " + pirates + " patrol " + patrol);
        assertEquals(NpcSplashRates.HIGHEST_TIER, patrol.maxTier());
        assertEquals(1, pirates.maxTier());
    }

    @Test
    void aZeroRowForbidsKindredWeaponsWhileAnEmptyTableDoesNot() throws Exception {
        NpcSplashRates.FleetToSplash remnant = new NpcSplashRates.FleetToSplash(Factions.REMNANTS, FleetTypes.PATROL_MEDIUM, null, false,
                NpcBuildQuality.FACTION, HIGH_QUALITY, null);
        NpcSplashRates.FleetToSplash hegemony = new NpcSplashRates.FleetToSplash(Factions.HEGEMONY, FleetTypes.PATROL_MEDIUM, null, false,
                NpcBuildQuality.FACTION, HIGH_QUALITY, null);

        assertTrue(NpcSplashRates.forbids(remnant));
        assertFalse(NpcSplashRates.forbids(hegemony));
        TestCsv.serve(game.settings(), NpcSplashRates.SOURCE_COLUMN, NpcSplashRates.DATA_PATH, new JSONArray());
        NpcSplashRates.load();
        assertFalse(NpcSplashRates.forbids(remnant));
    }

    @Test
    void theSplashChanceRisesWithTheLoadedWeaponsUpToDoubleAtFourTimesVanilla() {
        int vanilla = NpcSplashRates.VANILLA_ELIGIBLE_WEAPONS;

        assertEquals(0.1f, NpcSplashRates.scaledByLoadedWeapons(0.1f, vanilla / 2), TOLERANCE);
        assertEquals(0.1f, NpcSplashRates.scaledByLoadedWeapons(0.1f, vanilla), TOLERANCE);
        assertEquals(0.15f, NpcSplashRates.scaledByLoadedWeapons(0.1f, (int) (vanilla * 2.5f)), 0.002f);
        assertEquals(0.2f, NpcSplashRates.scaledByLoadedWeapons(0.1f, vanilla * 4), TOLERANCE);
        assertEquals(0.2f, NpcSplashRates.scaledByLoadedWeapons(0.1f, vanilla * 10), TOLERANCE);
        assertEquals(1f, NpcSplashRates.scaledByLoadedWeapons(0.8f, vanilla * 4), TOLERANCE);
    }

    @Test
    void lowBuildQualitySplashesMoreOften() {
        NpcSplashRates.Rate faction = rate(Factions.PIRATES, FleetTypes.RAIDER, null, NpcBuildQuality.FACTION, HIGH_QUALITY);
        NpcSplashRates.Rate low = rate(Factions.PIRATES, FleetTypes.RAIDER, null, NpcBuildQuality.LOW, HIGH_QUALITY);

        assertEquals(faction.shipChance() * NpcSplashRates.LOW_QUALITY_CHANCE_MULT, low.shipChance(), TOLERANCE);
    }

    @Test
    void theFleetUsesItsMostSplashingRowAndItsLowestTierCap() {
        NpcSplashRates.Rate scavengers = rate(Factions.INDEPENDENT, FleetTypes.SCAVENGER_LARGE, null, NpcBuildQuality.FACTION, HIGH_QUALITY);

        assertEquals(0.35f, scavengers.shipChance(), TOLERANCE);
        assertEquals(2, scavengers.maxTier());
    }

    @Test
    void anElitePlansSplashChanceReplacesTheFleetsRowsWhileAZeroRowStillStopsIt() throws Exception {
        JSONArray plans = new JSONArray()
                .put(elitePlanRow("set_plan", "0.3"))
                .put(elitePlanRow("silent_plan", "0"))
                .put(elitePlanRow("unset_plan", ""));
        TestCsv.serve(game.settings(), NpcElitePlans.PLAN_COLUMN, NpcElitePlans.DATA_PATH, plans);
        NpcElitePlans.load();

        NpcSplashRates.Rate scavengers = rate(Factions.INDEPENDENT, FleetTypes.SCAVENGER_LARGE, "set_plan", NpcBuildQuality.FACTION, HIGH_QUALITY);
        NpcSplashRates.Rate patrol = rate(Factions.HEGEMONY, FleetTypes.PATROL_MEDIUM, "set_plan", NpcBuildQuality.FACTION, HIGH_QUALITY);
        NpcSplashRates.Rate unset = rate(Factions.HEGEMONY, FleetTypes.PATROL_MEDIUM, "unset_plan", NpcBuildQuality.FACTION, HIGH_QUALITY);
        NpcSplashRates.Rate unplanned = rate(Factions.HEGEMONY, FleetTypes.PATROL_MEDIUM, null, NpcBuildQuality.FACTION, HIGH_QUALITY);

        assertEquals(0.3f, scavengers.shipChance(), TOLERANCE);
        assertEquals(2, scavengers.maxTier());
        assertEquals(0.3f, patrol.shipChance(), TOLERANCE);
        assertEquals(unplanned, unset);
        assertEquals(NpcSplashRates.Rate.NONE, rate(Factions.REMNANTS, FleetTypes.PATROL_MEDIUM, "set_plan", NpcBuildQuality.FACTION, HIGH_QUALITY));
        assertEquals(NpcSplashRates.Rate.NONE, rate(Factions.HEGEMONY, FleetTypes.PATROL_MEDIUM, "silent_plan", NpcBuildQuality.FACTION, HIGH_QUALITY));
        assertTrue(NpcSplashRates.forbids(new NpcSplashRates.FleetToSplash(Factions.HEGEMONY, FleetTypes.PATROL_MEDIUM, "silent_plan", false,
                NpcBuildQuality.FACTION, HIGH_QUALITY, null)));
    }

    private static JSONObject elitePlanRow(String planId, String splashChance) throws Exception {
        return new JSONObject().put(NpcElitePlans.PLAN_COLUMN, planId).put("factions", "hegemony:1").put("splash_chance", splashChance);
    }

    @Test
    void automatedFleetsAndMachineFactionsNeverSplash() {
        NpcSplashRates.Rate automated = NpcSplashRates.of(new NpcSplashRates.FleetToSplash(Factions.INDEPENDENT, FleetTypes.MERC_PRIVATEER, null,
                true, NpcBuildQuality.LOW, HIGH_QUALITY, null));

        assertEquals(NpcSplashRates.Rate.NONE, automated);
        assertEquals(NpcSplashRates.Rate.NONE, rate(Factions.REMNANTS, FleetTypes.MERC_PRIVATEER, null, NpcBuildQuality.LOW, HIGH_QUALITY));
        assertEquals(NpcSplashRates.Rate.NONE, rate(Factions.OMEGA, null, null, NpcBuildQuality.FACTION, HIGH_QUALITY));
        assertEquals(NpcSplashRates.Rate.NONE, rate(Factions.DERELICT, null, null, NpcBuildQuality.FACTION, HIGH_QUALITY));
    }

    @Test
    void theInflatersOwnMaxTierCapsTheSplashTier() {
        NpcSplashRates.Rate capped = NpcSplashRates.of(new NpcSplashRates.FleetToSplash(Factions.HEGEMONY, FleetTypes.PATROL_LARGE, null, false,
                NpcBuildQuality.UNCAPPED, HIGH_QUALITY, 0));

        assertEquals(0, capped.maxTier());
    }

    @Test
    void fleetQualityCapsTheSplashTier() {
        assertEquals(1, NpcSplashRates.qualityTierCap(0f));
        assertEquals(2, NpcSplashRates.qualityTierCap(0.5f));
        assertEquals(3, NpcSplashRates.qualityTierCap(2f));
        assertEquals(2, rate(Factions.HEGEMONY, FleetTypes.PATROL_LARGE, null, NpcBuildQuality.UNCAPPED, 0.5f).maxTier());
    }
}
