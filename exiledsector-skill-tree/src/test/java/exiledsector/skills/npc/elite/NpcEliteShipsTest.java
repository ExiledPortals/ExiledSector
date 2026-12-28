package exiledsector.skills.npc.elite;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ExiledSector;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.data.CsvRows;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.level.TestFleetRules;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.skills.npc.elitefleet.TestElitePlans;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class NpcEliteShipsTest {

    private static final int SEEDS = 200;
    private static final String ELITE_FACTION = "omega";
    private static final String NON_ELITE_FACTION = "hegemony";
    private static final Map<String, Float> ALL_AURAS = Map.of(TestEliteAuras.DISCIPLINE, 1f, TestEliteAuras.CLARITY, 1f, TestEliteAuras.HASTE, 1f);
    private static final NpcEliteShips.GrantedReservation TEN_PERCENT_EACH = (auraHullItemIds, hullSize) -> 10f * auraHullItemIds.size();
    private static final NpcEliteShips.Candidate CAPITAL_ANCHOR = new NpcEliteShips.Candidate("capital", HullSize.CAPITAL_SHIP, NpcShipJobs.ANCHOR,
            false, false);
    private static final NpcEliteShips.Candidate CRUISER_LINE = new NpcEliteShips.Candidate("cruiser", HullSize.CRUISER, NpcShipJobs.LINE, false, false);
    private static final NpcEliteShips.Candidate CRUISER_SUPPORT = new NpcEliteShips.Candidate("support", HullSize.CRUISER,
            NpcEliteShips.SUPPORT_JOB, false, false);
    private static final NpcEliteShips.Candidate SAFETY_OVERRIDES_CAPITAL = new NpcEliteShips.Candidate("overridden", HullSize.CAPITAL_SHIP,
            NpcShipJobs.ANCHOR, true, false);
    private static final NpcEliteShips.Candidate DISTRACTION_CRUISER = new NpcEliteShips.Candidate("distraction", HullSize.CRUISER, "distraction",
            false, false);
    private static final NpcEliteShips.Candidate ESCORT_DESTROYER = new NpcEliteShips.Candidate("escort", HullSize.DESTROYER, NpcShipJobs.ESCORT,
            false, false);
    private static final NpcEliteShips.Candidate LINE_FRIGATE = new NpcEliteShips.Candidate("frigate", HullSize.FRIGATE, NpcShipJobs.LINE, false, false);
    private static final NpcEliteShips.Candidate CARRIER = new NpcEliteShips.Candidate("carrier", HullSize.CRUISER, NpcShipJobs.PURE_CARRIER, false,
            true);

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() throws Exception {
        TestElitePlans.load(game.settings(), new JSONArray());
        TestFleetRules.load(game.settings(), ProjectFiles.csvRows(ExiledSector.configPath("npc_fleet_rules.csv")));
        TestCsv.serve(game.settings(), NpcEliteAuraTable.SOURCE_COLUMN, NpcEliteAuraTable.DATA_PATH, new JSONArray(
                "[{\"source\": \"default\", \"auras\": \"unique_discipline:1; unique_clarity:1; unique_haste:1; unique_missing:5\"}]"));
        NpcEliteAuraTable.load();
        TestEliteAuras.register();
    }

    @Test
    void theAuraShipIsTheLargestHullWithAnAnchorLineOrSupportJobAndNeverASafetyOverridesBuildOrADistraction() {
        List<NpcEliteShips.Candidate> candidates = List.of(SAFETY_OVERRIDES_CAPITAL, DISTRACTION_CRUISER, ESCORT_DESTROYER, LINE_FRIGATE,
                CRUISER_SUPPORT, CRUISER_LINE);

        for (int seed = 0; seed < SEEDS; seed++) {
            NpcEliteShips.Picks picks = NpcEliteShips.pick(candidates, NpcEliteShips.AURA_SHIPS, ALL_AURAS, TEN_PERCENT_EACH, new Random(seed));

            assertEquals(1, picks.aurasByMemberId().size());
            assertTrue(Set.of("support", "cruiser").containsAll(picks.aurasByMemberId().keySet()), picks.toString());
        }
        assertTrue(NpcEliteShips.pick(List.of(SAFETY_OVERRIDES_CAPITAL, DISTRACTION_CRUISER, ESCORT_DESTROYER, LINE_FRIGATE), 2, ALL_AURAS,
                TEN_PERCENT_EACH, new Random(1L)).aurasByMemberId().isEmpty());
    }

    @Test
    void capitalLedFleetsGetTwoAuraShipsWithOneToThreeAurasEachAndTheyRepeatAnAuraOnlyWhenTheTableRunsOut() {
        Set<Integer> auraCounts = new HashSet<>();
        for (int seed = 0; seed < SEEDS; seed++) {
            NpcEliteShips.Picks picks = NpcEliteShips.pick(List.of(CAPITAL_ANCHOR, CRUISER_LINE, LINE_FRIGATE),
                    NpcEliteShips.CAPITAL_LED_AURA_SHIPS, ALL_AURAS, TEN_PERCENT_EACH, new Random(seed));

            assertEquals(List.of("capital", "cruiser"), List.copyOf(picks.aurasByMemberId().keySet()));
            List<String> fleetAuras = new ArrayList<>();
            for (List<String> auras : picks.aurasByMemberId().values()) {
                auraCounts.add(auras.size());
                assertEquals(auras.size(), Set.copyOf(auras).size(), auras.toString());
                fleetAuras.addAll(auras);
            }
            if (fleetAuras.size() <= ALL_AURAS.size()) {
                assertEquals(fleetAuras.size(), Set.copyOf(fleetAuras).size(), fleetAuras.toString());
            }
        }
        assertEquals(Set.of(1, 2, 3), auraCounts);
    }

    @Test
    void anAuraThatWouldPushTheGrantedReservationPastTheCapIsSkippedForALighterOne() {
        Map<String, Float> reservationByAura = Map.of("heavy", 25f, "light_a", 10f, "light_b", 10f, "light_c", 10f);
        NpcEliteShips.GrantedReservation reservation = (auraHullItemIds, hullSize) ->
                (float) auraHullItemIds.stream().mapToDouble(reservationByAura::get).sum();
        Map<String, Float> weights = new LinkedHashMap<>();
        reservationByAura.keySet().stream().sorted().forEach(hullItemId -> weights.put(hullItemId, 1f));
        Set<String> outfits = new HashSet<>();

        for (int seed = 0; seed < SEEDS; seed++) {
            NpcEliteShips.Picks picks = NpcEliteShips.pick(List.of(CRUISER_LINE), NpcEliteShips.AURA_SHIPS, weights, reservation, new Random(seed));

            List<String> auras = picks.aurasByMemberId().get("cruiser");
            assertTrue(reservation.percentOf(auras, HullSize.CRUISER) <= NpcEliteShips.GRANTED_RESERVATION_CAP_PERCENT, auras.toString());
            outfits.add(auras.contains("heavy") ? "heavy+" + (auras.size() - 1) : "light x" + auras.size());
        }
        assertTrue(outfits.containsAll(Set.of("heavy+0", "heavy+1", "light x3")), outfits.toString());
        assertFalse(outfits.contains("heavy+2"), outfits.toString());
    }

    @Test
    void noShippedTableRowGrantsAShipMoreReservationThanTheCap() throws Exception {
        JSONArray rows = ProjectFiles.csvRows(NpcEliteAuraTable.DATA_PATH);
        Map<Integer, Integer> shipsByAuraCount = new LinkedHashMap<>();
        for (int index = 0; index < rows.length(); index++) {
            Map<String, Float> weights = new LinkedHashMap<>();
            for (CsvRows.WeightedEntry entry : CsvRows.weightedEntries(rows.getJSONObject(index).optString("auras"), 1f)) {
                weights.put(entry.key(), entry.weight());
            }
            for (int seed = 0; seed < SEEDS; seed++) {
                NpcEliteShips.Picks picks = NpcEliteShips.pick(List.of(CRUISER_LINE), NpcEliteShips.AURA_SHIPS, weights,
                        NpcEliteShips.AURA_ITEM_RESERVATION, new Random(seed));
                List<String> auras = picks.aurasByMemberId().get("cruiser");
                float granted = NpcEliteShips.AURA_ITEM_RESERVATION.percentOf(auras, HullSize.CRUISER);

                assertTrue(granted > 0f && granted <= NpcEliteShips.GRANTED_RESERVATION_CAP_PERCENT, auras + " reserve " + granted + "%");
                shipsByAuraCount.merge(auras.size(), 1, Integer::sum);
            }
        }
        assertTrue(shipsByAuraCount.keySet().containsAll(Set.of(1, 2)), shipsByAuraCount.toString());
    }

    @Test
    void oneToThreeOfTheOtherShipsBecomeCriticalStrikeShipsButNeverPureCarriers() {
        Set<Integer> criticalStrikeCounts = new HashSet<>();
        for (int seed = 0; seed < SEEDS; seed++) {
            NpcEliteShips.Picks picks = NpcEliteShips.pick(List.of(CAPITAL_ANCHOR, CRUISER_LINE, ESCORT_DESTROYER, LINE_FRIGATE, DISTRACTION_CRUISER,
                    CARRIER), NpcEliteShips.AURA_SHIPS, ALL_AURAS, TEN_PERCENT_EACH, new Random(seed));

            criticalStrikeCounts.add(picks.criticalStrikeMemberIds().size());
            assertFalse(picks.criticalStrikeMemberIds().contains("carrier"));
            assertFalse(picks.criticalStrikeMemberIds().contains("capital"));
        }
        assertEquals(Set.of(1, 2, 3), criticalStrikeCounts);
    }

    @Test
    void anEliteFleetStoresItsPicksAsGrantsAndAFleetOnTheSameRouteSeedPicksTheSameShips() {
        CampaignFleetAPI first = fleetOf(ELITE_FACTION, "first", "a");
        CampaignFleetAPI second = fleetOf(ELITE_FACTION, "second", "b");

        NpcEliteShips.pickAtSpawn(first);
        NpcEliteShips.pickAtSpawn(second);

        List<NpcEliteModifiers> firstModifiers = modifiersOf(first);
        assertEquals(firstModifiers, modifiersOf(second));
        assertEquals(1, firstModifiers.stream().filter(NpcEliteModifiers::auraShip).count(), firstModifiers.toString());
        long criticalStrikeShips = firstModifiers.stream().filter(NpcEliteModifiers::criticalStrikes).count();
        assertTrue(criticalStrikeShips >= 1 && criticalStrikeShips <= 3, firstModifiers.toString());
        assertTrue(firstModifiers.get(0).auraShip() || firstModifiers.get(1).auraShip(), firstModifiers.toString());
        firstModifiers.forEach(modifiers -> assertFalse(modifiers.auraHullItemIds().contains("unique_missing")));
    }

    @Test
    void pickingTwiceKeepsTheFirstPicks() {
        CampaignFleetAPI fleet = fleetOf(ELITE_FACTION, "fleet", "a");
        NpcEliteShips.pickAtSpawn(fleet);
        List<NpcEliteModifiers> picked = modifiersOf(fleet);

        NpcEliteShips.pickAtSpawn(fleet);
        NpcEliteShips.pickAtLevelling(fleet, NpcBuildQuality.UNCAPPED);

        assertEquals(picked, modifiersOf(fleet));
    }

    @Test
    void aFleetThatTurnsEliteAfterSpawningGetsItsPicksWhenItIsLevelled() {
        CampaignFleetAPI fleet = fleetOf(NON_ELITE_FACTION, "bounty", "a");

        NpcEliteShips.pickAtSpawn(fleet);
        assertFalse(fleet.getMemoryWithoutUpdate().contains(NpcEliteShips.PICKED_MEMORY_KEY));

        NpcEliteShips.pickAtLevelling(fleet, NpcBuildQuality.UNCAPPED);
        assertTrue(modifiersOf(fleet).stream().anyMatch(NpcEliteModifiers::auraShip), modifiersOf(fleet).toString());
    }

    @Test
    void aFleetLevelledBelowEliteIsDecidedForGood() {
        CampaignFleetAPI fleet = fleetOf(NON_ELITE_FACTION, "patrol", "a");

        NpcEliteShips.pickAtLevelling(fleet, NpcBuildQuality.FACTION);
        NpcEliteShips.pickAtLevelling(fleet, NpcBuildQuality.UNCAPPED);

        assertTrue(fleet.getMemoryWithoutUpdate().contains(NpcEliteShips.PICKED_MEMORY_KEY));
        assertFalse(fleet.getMemoryWithoutUpdate().contains(NpcGrants.MEMORY_KEY));
    }

    @Test
    void factionFleetsAndFleetsWithTreesFromAnOlderSaveGetNoEliteModifiers() {
        CampaignFleetAPI factionFleet = fleetOf(NON_ELITE_FACTION, "faction", "a");
        CampaignFleetAPI levelledFleet = fleetOf(ELITE_FACTION, "levelled", "b");
        NpcTreeRecords.of(levelledFleet.getMemoryWithoutUpdate()).put("b0", NpcTreeRecords.NOT_LEVELLED);

        NpcEliteShips.pickAtSpawn(factionFleet);
        NpcEliteShips.pickAtSpawn(levelledFleet);

        assertFalse(factionFleet.getMemoryWithoutUpdate().contains(NpcGrants.MEMORY_KEY));
        assertFalse(levelledFleet.getMemoryWithoutUpdate().contains(NpcGrants.MEMORY_KEY));
        assertTrue(levelledFleet.getMemoryWithoutUpdate().contains(NpcEliteShips.PICKED_MEMORY_KEY));
    }

    private CampaignFleetAPI fleetOf(String factionId, String fleetId, String memberIdPrefix) {
        game.sector();
        List<FleetMemberAPI> members = new ArrayList<>();
        members.add(ship(memberIdPrefix + 0, "ship_0", HullSize.CRUISER).flagship().build());
        members.add(ship(memberIdPrefix + 1, "ship_1", HullSize.CRUISER).build());
        for (int index = 2; index < 7; index++) {
            members.add(ship(memberIdPrefix + index, "ship_" + index, index < 4 ? HullSize.DESTROYER : HullSize.FRIGATE).build());
        }
        CampaignFleetAPI fleet = TestFleet.fleet().faction(factionId).members(members.toArray(FleetMemberAPI[]::new)).build();
        when(fleet.getId()).thenReturn(fleetId);
        when(fleet.getFlagship()).thenReturn(members.get(0));
        fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.SEED_MEMORY_KEY, "route7");
        return fleet;
    }

    private static TestMember ship(String memberId, String shipName, HullSize hullSize) {
        return TestMember.member(memberId).shipName("ISS " + shipName).hullId("hull_" + shipName).hullSize(hullSize);
    }

    private static List<NpcEliteModifiers> modifiersOf(CampaignFleetAPI fleet) {
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        return fleet.getFleetData().getMembersListCopy().stream().map(member -> NpcEliteShips.of(fleetMemory, member.getId())).toList();
    }
}
