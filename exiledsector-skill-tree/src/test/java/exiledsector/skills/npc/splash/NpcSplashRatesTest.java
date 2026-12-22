package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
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
        NpcSplashRates.Rate raiderPack = rate(Factions.PIRATES, FleetTypes.PATROL_SMALL, "pirate_raider_pack", NpcBuildQuality.FACTION,
                HIGH_QUALITY);
        NpcSplashRates.Rate pirates = rate(Factions.PIRATES, FleetTypes.PATROL_SMALL, null, NpcBuildQuality.FACTION, HIGH_QUALITY);

        assertEquals(0.35f, scavengers.shipChance(), TOLERANCE);
        assertEquals(2, scavengers.maxTier());
        assertTrue(raiderPack.shipChance() > pirates.shipChance(), "pack " + raiderPack + " pirates " + pirates);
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
