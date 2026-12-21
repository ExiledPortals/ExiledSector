package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FactionSpecAPI;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.Seeds;
import exiledsector.TestCsv;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWingSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcWingSplashesTest {

    private static final int SEEDS = 2000;
    private static final String EXCLUDED = "excluded_wing";
    private static final String WHITELISTED = "wasp_wing";
    private static final String WHITELISTED_RESTRICTED = "whitelisted_restricted_wing";
    private static final String MISSING_MOD_WING = "missing_mod_wing";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final FighterWingSpecAPI knownBomber = bomber("known_bomber", 12f, 1);
    private final FighterWingSpecAPI closeBomber = bomber("close_bomber", 12f, 1);
    private final FighterWingSpecAPI nearBomber = bomber("near_bomber", 16f, 1);
    private final FighterWingSpecAPI dearBomber = bomber("dear_bomber", 20f, 1);
    private final FighterWingSpecAPI rareBomber = bomber("rare_bomber", 12f, 3);
    private final FighterWingSpecAPI foreignInterceptor = TestWingSpec.wing("foreign_interceptor").role(WingRole.INTERCEPTOR).opCost(12f).tier(1)
            .build();
    private final FighterWingSpecAPI noSellBomber = TestWingSpec.wing("nosell_bomber").role(WingRole.BOMBER).opCost(12f).tier(1).tags("no_sell")
            .build();
    private final FighterWingSpecAPI orphanBomber = bomber("orphan_bomber", 12f, 1);
    private final FighterWingSpecAPI taggedDroneBomber = TestWingSpec.wing("tagged_drone_bomber").role(WingRole.BOMBER).opCost(12f).tier(1)
            .tags(Tags.AUTOMATED_FIGHTER).build();
    private final FighterWingSpecAPI crewlessBomber = TestWingSpec.wing("crewless_bomber").role(WingRole.BOMBER).opCost(12f).tier(1)
            .fighterMinCrew(0f).build();
    private final FighterWingSpecAPI crewedBomber = TestWingSpec.wing("crewed_bomber").role(WingRole.BOMBER).opCost(12f).tier(1)
            .fighterMinCrew(1f).build();
    private final FighterWingSpecAPI waspBomber = TestWingSpec.wing(WHITELISTED).role(WingRole.BOMBER).opCost(12f).tier(1)
            .tags(Tags.AUTOMATED_FIGHTER).fighterMinCrew(0f).build();
    private final FighterWingSpecAPI whitelistedRestrictedBomber = TestWingSpec.wing(WHITELISTED_RESTRICTED).role(WingRole.BOMBER).opCost(12f)
            .tier(1).tags(Tags.AUTOMATED_FIGHTER, "restricted").build();
    private final List<FighterWingSpecAPI> stopped = Stream.concat(
            Stream.of("restricted", "no_drop", "omega", "threat", "dweller")
                    .map(tag -> TestWingSpec.wing(tag + "_bomber").role(WingRole.BOMBER).opCost(12f).tier(1).tags(tag).build()),
            Stream.of(TestWingSpec.wing("rarity_bomber").role(WingRole.BOMBER).opCost(12f).tier(1).rarity(0f).build(), bomber(EXCLUDED, 12f, 1),
                    whitelistedRestrictedBomber))
            .toList();
    private final List<FighterWingSpecAPI> automatedWings = List.of(taggedDroneBomber, crewlessBomber, waspBomber);

    private final FactionAPI carrierFaction = faction(knownBomber);

    @BeforeEach
    void setUp() throws Exception {
        game.fighterWings(knownBomber, closeBomber, nearBomber, dearBomber, rareBomber, foreignInterceptor, noSellBomber, orphanBomber);
        game.fighterWings(stopped.toArray(FighterWingSpecAPI[]::new));
        game.fighterWings(crewedBomber);
        game.fighterWings(automatedWings.toArray(FighterWingSpecAPI[]::new));
        Set<String> knownSomewhere = new LinkedHashSet<>(List.of(knownBomber.getId(), closeBomber.getId(), nearBomber.getId(), dearBomber.getId(),
                rareBomber.getId(), foreignInterceptor.getId(), noSellBomber.getId(), crewedBomber.getId()));
        stopped.forEach(wing -> knownSomewhere.add(wing.getId()));
        automatedWings.forEach(wing -> knownSomewhere.add(wing.getId()));
        FactionSpecAPI otherFaction = mock(FactionSpecAPI.class);
        when(otherFaction.getId()).thenReturn("other_faction");
        when(otherFaction.getKnownFighters()).thenReturn(knownSomewhere);
        List<FactionSpecAPI> factionSpecs = List.of(otherFaction);
        when(game.settings().getAllFactionSpecs()).thenReturn(factionSpecs);
        TestCsv.serve(game.settings(), NpcSplashStops.WING_COLUMN, NpcSplashStops.WING_DATA_PATH,
                new JSONArray().put(new JSONObject().put(NpcSplashStops.WING_COLUMN, EXCLUDED)));
        TestCsv.serve(game.settings(), NpcAutomatedWings.WING_COLUMN, NpcAutomatedWings.DATA_PATH, new JSONArray()
                .put(new JSONObject().put(NpcAutomatedWings.WING_COLUMN, WHITELISTED))
                .put(new JSONObject().put(NpcAutomatedWings.WING_COLUMN, WHITELISTED_RESTRICTED))
                .put(new JSONObject().put(NpcAutomatedWings.WING_COLUMN, MISSING_MOD_WING)));
        NpcSplashes.load();
    }

    private static FighterWingSpecAPI bomber(String wingId, float opCost, int tier) {
        return TestWingSpec.wing(wingId).role(WingRole.BOMBER).opCost(opCost).tier(tier).build();
    }

    private static FactionAPI faction(FighterWingSpecAPI... knownWings) {
        FactionAPI faction = mock(FactionAPI.class);
        when(faction.getId()).thenReturn("carrier_faction");
        Set<String> knownWingIds = new LinkedHashSet<>(Arrays.stream(knownWings).map(FighterWingSpecAPI::getId).toList());
        when(faction.getKnownFighters()).thenReturn(knownWingIds);
        when(faction.isFighterKnownAt(anyString(), any())).thenAnswer(call -> knownWingIds.contains(call.<String>getArgument(0)));
        return faction;
    }

    private Set<String> candidateIds() {
        Set<String> candidateIds = new LinkedHashSet<>();
        NpcWingSplashPool.forFaction(carrierFaction, null).forEach(wing -> candidateIds.add(wing.getId()));
        return candidateIds;
    }

    private List<NpcWingSplashes.Weighted> splashesFor(FighterWingSpecAPI fitted, int maxTier) {
        return splashesFor(fitted, maxTier, false);
    }

    private List<NpcWingSplashes.Weighted> splashesFor(FighterWingSpecAPI fitted, int maxTier, boolean automatedShip) {
        return NpcWingSplashes.candidatesFor(new NpcWingSplashes.WingToSplash(fitted, fitted.getOpCost(null), automatedShip),
                NpcWingSplashPool.forFaction(carrierFaction, null), maxTier, wing -> wing.getOpCost(null));
    }

    private static Set<String> idsOf(List<NpcWingSplashes.Weighted> weighted) {
        Set<String> wingIds = new LinkedHashSet<>();
        weighted.forEach(entry -> wingIds.add(entry.wing().getId()));
        return wingIds;
    }

    @Test
    void stoppedExcludedOrphanedAndKnownWingsAreNeverCandidatesWhileNoSellWingsAre() {
        Set<String> candidates = candidateIds();

        stopped.forEach(wing -> assertFalse(candidates.contains(wing.getId()), wing.getId() + " in " + candidates));
        assertFalse(candidates.contains(orphanBomber.getId()), candidates.toString());
        assertFalse(candidates.contains(knownBomber.getId()), candidates.toString());
        assertTrue(candidates.contains(closeBomber.getId()), candidates.toString());
        assertTrue(candidates.contains(noSellBomber.getId()), candidates.toString());
    }

    @Test
    void automatedWingsStayOffCrewedShipsUnlessWhitelisted() {
        Set<String> placeable = idsOf(splashesFor(knownBomber, 1));

        assertFalse(placeable.contains(taggedDroneBomber.getId()), placeable.toString());
        assertFalse(placeable.contains(crewlessBomber.getId()), placeable.toString());
        assertTrue(placeable.contains(crewedBomber.getId()), placeable.toString());
        assertTrue(placeable.contains(waspBomber.getId()), placeable.toString());
    }

    @Test
    void automatedShipsMayTakeAutomatedWings() {
        Set<String> placeable = idsOf(splashesFor(knownBomber, 1, true));

        assertTrue(placeable.containsAll(Set.of(taggedDroneBomber.getId(), crewlessBomber.getId(), waspBomber.getId(), crewedBomber.getId())),
                placeable.toString());
    }

    @Test
    void stopTagsWinOverTheWhitelistAndUnknownWhitelistIdsAreIgnored() {
        Set<String> candidates = candidateIds();

        assertFalse(candidates.contains(whitelistedRestrictedBomber.getId()), candidates.toString());
        assertFalse(candidates.contains(MISSING_MOD_WING), candidates.toString());
        assertTrue(NpcAutomatedWings.fitsShip(waspBomber, false));
        assertFalse(NpcAutomatedWings.fitsShip(taggedDroneBomber, false));
    }

    @Test
    void aSplashKeepsTheRoleACloseCostAndTheTierCap() {
        Set<String> placeable = idsOf(splashesFor(knownBomber, 1));

        assertTrue(placeable.containsAll(Set.of(closeBomber.getId(), nearBomber.getId(), noSellBomber.getId())), placeable.toString());
        assertFalse(placeable.contains(foreignInterceptor.getId()), placeable.toString());
        assertFalse(placeable.contains(dearBomber.getId()), placeable.toString());
        assertFalse(placeable.contains(rareBomber.getId()), placeable.toString());
        assertTrue(idsOf(splashesFor(knownBomber, NpcSplashRates.HIGHEST_TIER)).contains(rareBomber.getId()));
    }

    @Test
    void aCloserCostIsPickedMoreOften() {
        List<NpcWingSplashes.Weighted> weighted = splashesFor(knownBomber, 1);
        Map<String, Integer> counts = new HashMap<>();
        for (long seed = 0; seed < SEEDS; seed++) {
            counts.merge(NpcWingSplashes.pick(weighted, Seeds.random(seed)).getId(), 1, Integer::sum);
        }

        assertTrue(counts.getOrDefault(closeBomber.getId(), 0) > counts.getOrDefault(nearBomber.getId(), 0) * 1.5f, counts.toString());
        assertEquals(SEEDS, counts.values().stream().mapToInt(Integer::intValue).sum());
    }
}
