package exiledsector.charts.anomaly.excavation;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.LiveAnomalyRuns;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.loot.ChartLootContext;
import exiledsector.charts.run.ChartRun;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class ExcavationDeliveriesTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static FleetMemberAPI member(HullSize size, boolean civilian) {
        TestMember member = TestMember.member().hullSize(size);
        return (civilian ? member.civilian() : member).build();
    }

    private static SectorEntityToken planetWith(MemoryAPI memory) {
        SectorEntityToken planet = mock(SectorEntityToken.class);
        when(planet.getMemoryWithoutUpdate()).thenReturn(memory);
        return planet;
    }

    @Test
    void onlyTheConvoysWarshipFrigatesAndDestroyersGoDownTheShaft() {
        FleetMemberAPI flagship = member(HullSize.DESTROYER, false);
        FleetMemberAPI freighter = member(HullSize.FRIGATE, true);
        FleetMemberAPI frigate = member(HullSize.FRIGATE, false);
        FleetMemberAPI destroyer = member(HullSize.DESTROYER, false);
        FleetMemberAPI cruiser = member(HullSize.CRUISER, false);
        CampaignFleetAPI convoyFleet = TestFleet.of(flagship, freighter, frigate, destroyer, cruiser);
        when(convoyFleet.getFlagship()).thenReturn(flagship);
        CampaignFleetAPI guardians = TestFleet.of();

        List<FleetMemberAPI> taken = ExcavationDeliveries.takeShaftShips(convoyFleet, ExcavationRules.MAX_SHIP_SIZE);
        assertEquals(List.of(frigate, destroyer), taken);
        ExcavationDeliveries.addShips(guardians, taken);

        verify(convoyFleet.getFleetData()).removeFleetMember(frigate);
        verify(guardians.getFleetData()).addFleetMember(destroyer);
        verify(guardians.getFleetData(), never()).addFleetMember(flagship);
        verify(guardians.getFleetData(), never()).addFleetMember(freighter);
        verify(guardians.getFleetData(), never()).addFleetMember(cruiser);
        verify(guardians.getFleetData()).sort();
        assertEquals(List.of(), ExcavationDeliveries.takeShaftShips(null, ExcavationRules.MAX_SHIP_SIZE));
    }

    @Test
    void shipsDeliveredToGuardiansThatAlreadyLostShipsAddOnlyTheirOwnShareToTheLootLedger() {
        FleetMemberAPI survivor = TestMember.member().hullSize(HullSize.DESTROYER).deploymentPoints(60f).fleetPoints(6).build();
        CampaignFleetAPI guardians = TestFleet.of(survivor);
        MemoryAPI ledger = guardians.getMemoryWithoutUpdate();
        ledger.set(ChartIds.START_DP_MEMORY_KEY, 100f);
        ledger.set(ChartIds.START_FP_MEMORY_KEY, 10f);
        FleetMemberAPI delivered = TestMember.member().hullSize(HullSize.FRIGATE).deploymentPoints(10f).fleetPoints(1).build();

        ExcavationDeliveries.addShips(guardians, List.of(delivered));

        assertEquals(110f, ledger.getFloat(ChartIds.START_DP_MEMORY_KEY), 0.001f);
        assertEquals(11f, ledger.getFloat(ChartIds.START_FP_MEMORY_KEY), 0.001f);
    }

    @Test
    void aDeliveredSiteReadsItsRaidDifficultyLootBonusAndStoredCacheFromThePlanet() {
        MemoryAPI memory = mock(MemoryAPI.class);
        CargoAPI cache = mock(CargoAPI.class);
        when(memory.get(ExcavationDeliveries.RAID_DIFFICULTY_KEY)).thenReturn(100f);
        when(memory.get(ExcavationDeliveries.LOOT_KEY)).thenReturn(30f);
        when(memory.get(ExcavationDeliveries.CACHE_KEY)).thenReturn(cache);
        SectorEntityToken planet = planetWith(memory);

        assertEquals(2f, ExcavationDeliveries.raidDifficultyMult(planet), 0.001f);
        assertEquals(30f, ExcavationDeliveries.lootPercent(planet), 0.001f);
        assertSame(cache, ExcavationDeliveries.takeCache(planet));
        verify(memory).unset(ExcavationDeliveries.CACHE_KEY);
    }

    @Test
    void aConvoyDeliveryAddsToTheSitesInhibitorQuantity() {
        ChartGenContext context = ChartGenContext.of(List.of(new ChartGenContext.AppliedEffect(ChartModifier.CHART_EXCAVATION_LOOT_QUANTITY_PERCENT, 20f)));

        ChartLootContext loot = new ChartLootContext(context, ChartTiers.LOWEST_TIER);

        assertEquals(15f, ExcavationLoot.expectedInhibitors(10f, loot, 30f, 1f), 0.001f);
        assertEquals(13f, ExcavationLoot.expectedInhibitors(10f, ChartLootContext.of(null), 30f, 1f), 0.001f);
        assertEquals(12f, ExcavationLoot.expectedInhibitors(10f, loot, 0f, 1f), 0.001f);
    }

    @Test
    void anUntouchedSiteKeepsItsUsualRaid() {
        SectorEntityToken planet = planetWith(mock(MemoryAPI.class));

        assertEquals(1f, ExcavationDeliveries.raidDifficultyMult(planet), 0.001f);
        assertEquals(1f, ExcavationDeliveries.raidDifficultyMult(null), 0.001f);
        assertEquals(0f, ExcavationDeliveries.lootPercent(planet), 0.001f);
        assertNull(ExcavationDeliveries.takeCache(planet));
        assertEquals(List.of(), ExcavationDeliveries.standingPlanetIds(null));
    }

    @Test
    void aFrigatesOnlyShaftTakesOnlyTheConvoysFrigates() {
        FleetMemberAPI flagship = member(HullSize.FRIGATE, false);
        FleetMemberAPI frigate = member(HullSize.FRIGATE, false);
        FleetMemberAPI destroyer = member(HullSize.DESTROYER, false);
        CampaignFleetAPI convoyFleet = TestFleet.of(flagship, frigate, destroyer);
        when(convoyFleet.getFlagship()).thenReturn(flagship);

        assertEquals(List.of(frigate), ExcavationDeliveries.takeShaftShips(convoyFleet, ExcavationRules.FRIGATES_ONLY_SHIP_SIZE));
    }

    static Stream<Arguments> deliveredAccesses() {
        return Stream.of(arguments(ExcavationSite.Access.BOTH, 2f), arguments(ExcavationSite.Access.OPEN, 1f));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("deliveredAccesses")
    void aDeliveryGivesTheOpenShaftsGuardiansTheLootLineAndHardensOnlyACollapsedShaftsRaid(ExcavationSite.Access access, float raidDifficultyMult) {
        game.sector();
        ChartRun run = LiveAnomalyRuns.run(4, ExcavationSites.ANOMALY_ID);
        ExcavationStates.record(ExcavationStates.of(run), new ExcavationSite(0, "rock", access, 1L, false));
        MemoryAPI planetMemory = new Memory();
        SectorEntityToken planet = planetWith(planetMemory);
        when(planet.getId()).thenReturn("rock");
        when(planet.getLocation()).thenReturn(new Vector2f());
        CampaignFleetAPI guardians = TestFleet.of();
        guardians.getMemoryWithoutUpdate();
        planetMemory.set(ExcavationFleets.SITE_FLEET_KEY, guardians);

        assertTrue(ExcavationDeliveries.accepts(run, planet));
        ExcavationDeliveries.deliverCache(run, planet, null, 100f, 30f);

        assertEquals(30f, ExcavationDeliveries.lootPercent(guardians), 0.001f);
        assertEquals(30f, ExcavationDeliveries.lootPercent(planet), 0.001f);
        assertEquals(raidDifficultyMult, ExcavationDeliveries.raidDifficultyMult(planet), 0.001f);
    }

    @Test
    void aConvoyAtAnUnguardedOpenShaftWaitsForTheFirstCavernsGuardiansInsteadOfRaisingThem() {
        game.sector();
        ChartRun run = LiveAnomalyRuns.run(4, ExcavationSites.ANOMALY_ID);
        ExcavationStates.record(ExcavationStates.of(run), new ExcavationSite(0, "rock", ExcavationSite.Access.OPEN, 1L, false));
        MemoryAPI planetMemory = new Memory();
        SectorEntityToken planet = planetWith(planetMemory);
        when(planet.getId()).thenReturn("rock");
        FleetMemberAPI flagship = member(HullSize.DESTROYER, false);
        FleetMemberAPI frigate = member(HullSize.FRIGATE, false);
        CampaignFleetAPI convoyFleet = TestFleet.of(flagship, frigate);
        when(convoyFleet.getFlagship()).thenReturn(flagship);
        CargoAPI cache = mock(CargoAPI.class);

        assertTrue(ExcavationDeliveries.accepts(run, planet));
        ExcavationDeliveries.joinGuardians(run, planet, convoyFleet);
        ExcavationDeliveries.deliverCache(run, planet, cache, 100f, 30f);

        assertFalse(ExcavationFleets.isHeld(planet));
        assertEquals(List.of(frigate), planetMemory.get(ExcavationDeliveries.WAITING_SHIPS_KEY));
        assertSame(cache, planetMemory.get(ExcavationDeliveries.WAITING_CACHE_KEY));
        assertNull(planetMemory.get(ExcavationDeliveries.CACHE_KEY));
        assertEquals(1f, ExcavationDeliveries.raidDifficultyMult(planet), 0.001f);

        CampaignFleetAPI guardians = TestFleet.of();
        MemoryAPI guardianMemory = guardians.getMemoryWithoutUpdate();
        planetMemory.unset(ExcavationDeliveries.WAITING_CACHE_KEY);

        assertSame(guardians, ExcavationDeliveries.withDeliveries(planet, guardians, ExcavationGuardians.FIRST_CAVERN.asCorrupted()));
        verify(guardians.getFleetData()).addFleetMember(frigate);
        assertEquals(30f, ExcavationDeliveries.lootPercent(guardians), 0.001f);
        assertNull(planetMemory.get(ExcavationDeliveries.WAITING_SHIPS_KEY));
    }

    @Test
    void aSecondCavernsFleetLeavesTheWaitingConvoyShipsAlone() {
        MemoryAPI planetMemory = new Memory();
        FleetMemberAPI frigate = member(HullSize.FRIGATE, false);
        planetMemory.set(ExcavationDeliveries.WAITING_SHIPS_KEY, new ArrayList<>(List.of(frigate)));
        CampaignFleetAPI secondCavern = TestFleet.of();
        MemoryAPI secondCavernMemory = secondCavern.getMemoryWithoutUpdate();

        ExcavationDeliveries.withDeliveries(planetWith(planetMemory), secondCavern, new ExcavationGuardians(true, false));

        verify(secondCavern.getFleetData(), never()).addFleetMember(frigate);
        assertEquals(List.of(frigate), planetMemory.get(ExcavationDeliveries.WAITING_SHIPS_KEY));
    }

    @Test
    void aSecondCavernsFleetKeepsTheDeliveredSitesLootLine() {
        MemoryAPI planetMemory = new Memory();
        planetMemory.set(ExcavationDeliveries.LOOT_KEY, 30f);
        CampaignFleetAPI secondCavern = TestFleet.of();
        MemoryAPI secondCavernMemory = secondCavern.getMemoryWithoutUpdate();
        SectorEntityToken planet = planetWith(planetMemory);
        SectorEntityToken undelivered = planetWith(new Memory());

        assertSame(secondCavern, ExcavationDeliveries.withDeliveries(planet, secondCavern, new ExcavationGuardians(true, false)));
        assertEquals(30f, ExcavationDeliveries.lootPercent(secondCavern), 0.001f);
        assertNull(ExcavationDeliveries.withDeliveries(planet, null, ExcavationGuardians.FIRST_CAVERN));
        assertFalse(ExcavationDeliveries.lootPercent(undelivered) > 0f);
    }
}
