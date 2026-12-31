package exiledsector.skills.npc.elite;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.SkillTreeDomain;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.skills.npc.elitefleet.TestElitePlans;
import exiledsector.skills.npc.grant.NpcGrantOrigin;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.npc.plan.NpcAuraRule;
import exiledsector.skills.npc.plan.NpcBuildaround;
import exiledsector.skills.npc.plan.NpcBuildaroundFixture;
import exiledsector.skills.npc.plan.NpcBuildarounds;
import exiledsector.skills.npc.plan.NpcBuildPlans;
import exiledsector.skills.npc.plan.NpcShipBuilds;
import exiledsector.skills.npc.plan.NpcShipSlot;
import exiledsector.skills.npc.plan.NpcSlots;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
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
    private static final String PLAN = "siege";
    private static final NpcGrantOrigin OTHER_GRANT_SOURCE = new NpcGrantOrigin(SkillTreeDomain.ID, "other", "test.source");
    private static final Map<String, Float> PLAN_AURAS = Map.of(TestEliteAuras.DISCIPLINE, 1f, TestEliteAuras.CLARITY, 1f, TestEliteAuras.HASTE, 1f);
    private static final NpcEliteShips.GrantedReservation TEN_PERCENT_EACH = (auraHullItemIds, hullSize) -> 10f * auraHullItemIds.size();

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() throws Exception {
        TestElitePlans.load(game.settings(), new JSONArray("[{\"plan\": \"siege\", \"tech\": \"50\","
                + " \"auras\": \"unique_discipline:1; unique_clarity:1; unique_haste:1; unique_missing:50\"}]"));
        TestEliteAuras.register();
        assertEquals(List.of(), NpcShipBuilds.register(new JSONArray("[{\"build\": \"gunline\", \"main\": \"ballistic\", \"range\": \"mid\"}]")));
        assertEquals(List.of(), NpcBuildarounds.register(new JSONArray("["
                + "{\"buildaround\": \"aura_anchor\", \"nodes\": \"heavy_armor\", \"aura_count\": \"1\"},"
                + "{\"buildaround\": \"crit_gunline\", \"nodes\": \"heavy_armor\", \"critical_strike_chance\": \"20\"},"
                + "{\"buildaround\": \"plain_gunline\", \"nodes\": \"heavy_armor\"}]")));
        assertEquals(List.of(), NpcSlots.register(new JSONArray("[{\"slot\": \"line\", \"builds\": \"gunline\","
                + " \"buildaround\": \"aura_anchor:1; crit_gunline:1; plain_gunline:1\"}]")));
        assertEquals(List.of(), NpcBuildPlans.register(new JSONArray("[{\"plan\": \"siege\", \"slot\": \"line\", \"share\": \"rest\"}]")));
    }

    @Test
    void onlyTheLargestShipsOfABuildaroundUpToItsShipLimitCarryAuras() {
        NpcBuildaround anchor = auraBuildaround("anchor", new NpcAuraRule(2, 2, Map.of()));
        List<NpcEliteShips.AuraCandidate> candidates = List.of(candidate("frigate", HullSize.FRIGATE, anchor),
                candidate("cruiser", HullSize.CRUISER, anchor), candidate("destroyer", HullSize.DESTROYER, anchor),
                candidate("capital", HullSize.CAPITAL_SHIP, anchor));

        for (int seed = 0; seed < SEEDS; seed++) {
            Map<String, List<String>> auras = pick(candidates, Set.of(), TEN_PERCENT_EACH, seed);

            assertEquals(Set.of("capital", "cruiser"), auras.keySet());
            auras.values().forEach(shipAuras -> assertEquals(2, Set.copyOf(shipAuras).size(), shipAuras.toString()));
        }
    }

    @Test
    void everyBuildaroundHasItsOwnShipLimitAndItsOwnAurasReplaceThePlans() {
        NpcBuildaround anchor = auraBuildaround("anchor", new NpcAuraRule(1, 1, Map.of()));
        NpcBuildaround slab = auraBuildaround("slab", new NpcAuraRule(1, 1, Map.of(TestEliteAuras.VITALITY, 1f)));
        List<NpcEliteShips.AuraCandidate> candidates = List.of(candidate("anchor_a", HullSize.CRUISER, anchor),
                candidate("anchor_b", HullSize.CRUISER, anchor), candidate("slab", HullSize.CRUISER, slab));

        for (int seed = 0; seed < SEEDS; seed++) {
            Map<String, List<String>> auras = pick(candidates, Set.of(), TEN_PERCENT_EACH, seed);

            assertEquals(2, auras.size(), auras.toString());
            assertEquals(List.of(TestEliteAuras.VITALITY), auras.get("slab"));
        }
    }

    @Test
    void aurasNoOtherShipOfTheFleetHasComeFirst() {
        NpcBuildaround anchor = auraBuildaround("anchor", new NpcAuraRule(1, 2, Map.of()));
        List<NpcEliteShips.AuraCandidate> candidates = List.of(candidate("first", HullSize.CRUISER, anchor),
                candidate("second", HullSize.CRUISER, anchor));

        for (int seed = 0; seed < SEEDS; seed++) {
            Map<String, List<String>> auras = pick(candidates, Set.of(TestEliteAuras.HASTE), TEN_PERCENT_EACH, seed);

            assertEquals(Set.of(TestEliteAuras.DISCIPLINE, TestEliteAuras.CLARITY), Set.of(auras.get("first").get(0), auras.get("second").get(0)));
        }
    }

    @Test
    void anAuraThatWouldPushTheGrantedReservationPastTheCapIsSkippedForALighterOne() {
        Map<String, Float> reservationByAura = Map.of("heavy_a", 25f, "heavy_b", 25f, "light", 10f);
        NpcEliteShips.GrantedReservation reservation = (auraHullItemIds, hullSize) ->
                (float) auraHullItemIds.stream().mapToDouble(reservationByAura::get).sum();
        NpcBuildaround anchor = auraBuildaround("anchor", new NpcAuraRule(2, 1, Map.of("heavy_a", 1f, "heavy_b", 1f, "light", 1f)));

        for (int seed = 0; seed < SEEDS; seed++) {
            List<String> auras = pick(List.of(candidate("ship", HullSize.CRUISER, anchor)), Set.of(), reservation, seed).get("ship");

            assertEquals(2, auras.size(), auras.toString());
            assertTrue(auras.contains("light"), auras.toString());
        }
    }

    @Test
    void aFleetsBuildaroundsDecideItsAuraAndCriticalStrikeShips() {
        CampaignFleetAPI fleet = plannedFleet("fleet");

        NpcEliteShips.pickBeforeFitting(fleet);

        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        assertEquals(1, NpcEliteShips.of(fleetMemory, "aura_cruiser").auraHullItemIds().size());
        assertTrue(PLAN_AURAS.keySet().containsAll(NpcEliteShips.of(fleetMemory, "aura_cruiser").auraHullItemIds()));
        assertFalse(NpcEliteShips.of(fleetMemory, "aura_cruiser").criticalStrikes());
        assertEquals(NpcEliteModifiers.NONE, NpcEliteShips.of(fleetMemory, "aura_destroyer"));
        assertEquals(NpcEliteModifiers.NONE, NpcEliteShips.of(fleetMemory, "plain"));
        for (String criticalStrikeShip : List.of("crit_a", "crit_b")) {
            assertEquals(new NpcEliteModifiers(List.of(), true), NpcEliteShips.of(fleetMemory, criticalStrikeShip));
            assertEquals(Map.of(WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_FLAT, 20f),
                    NpcGrants.active(fleetMemory).set(NpcEliteShips.ORIGIN).memberGrants(criticalStrikeShip).effects());
        }
    }

    @Test
    void aShipCarryingAStarChartAuraLeavesTheBuildaroundsAurasToTheNextShip() {
        CampaignFleetAPI fleet = plannedFleet("boss");
        NpcGrants.writer(OTHER_GRANT_SOURCE).memberAura("aura_cruiser", TestEliteAuras.DISCIPLINE).writeTo(fleet);

        NpcEliteShips.pickBeforeFitting(fleet);

        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        assertFalse(NpcEliteShips.of(fleetMemory, "aura_cruiser").auraShip());
        assertTrue(NpcEliteShips.of(fleetMemory, "aura_destroyer").auraShip());
        assertFalse(NpcEliteShips.of(fleetMemory, "aura_destroyer").auraHullItemIds().contains(TestEliteAuras.DISCIPLINE));
    }

    @Test
    void anAuraOnAShipTheFleetNoLongerHasIsNotCountedAsTaken() {
        CampaignFleetAPI fleet = plannedFleet("fleet");
        NpcGrants.writer(OTHER_GRANT_SOURCE).memberAura("lost_ship", TestEliteAuras.DISCIPLINE).memberAura("lost_ship", TestEliteAuras.CLARITY)
                .memberAura("plain", TestEliteAuras.HASTE).writeTo(fleet);
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();

        NpcEliteShips.pickBeforeFitting(fleet);

        assertFalse(NpcEliteShips.of(fleetMemory, "aura_cruiser").auraHullItemIds().contains(TestEliteAuras.HASTE));
        assertTrue(NpcEliteShips.of(fleetMemory, "aura_cruiser").auraShip());
    }

    @Test
    void levellingKeepsThePicksMadeBeforeFittingAndMakesThemForAFleetThatWasNotFitted() {
        CampaignFleetAPI fitted = plannedFleet("fitted");
        CampaignFleetAPI unfitted = plannedFleet("unfitted");
        NpcEliteShips.pickBeforeFitting(fitted);
        List<NpcEliteModifiers> picked = modifiersOf(fitted);
        fitted.getMemoryWithoutUpdate().set(NpcElitePlanRecord.SEED_MEMORY_KEY, "another seed");

        NpcEliteShips.pickAtLevelling(fitted);
        NpcEliteShips.pickAtLevelling(unfitted);

        assertEquals(picked, modifiersOf(fitted));
        assertTrue(modifiersOf(unfitted).stream().anyMatch(NpcEliteModifiers::auraShip));
    }

    @Test
    void aFleetWithoutAPlanOrWithTreesFromAnOlderSaveGetsNothing() {
        CampaignFleetAPI unplanned = plannedFleet("unplanned");
        unplanned.getMemoryWithoutUpdate().unset(NpcElitePlanRecord.PLAN_MEMORY_KEY);
        CampaignFleetAPI levelled = plannedFleet("levelled");
        NpcTreeRecords.of(levelled.getMemoryWithoutUpdate()).put("plain", NpcTreeRecords.NOT_LEVELLED);

        NpcEliteShips.pickBeforeFitting(unplanned);
        assertFalse(unplanned.getMemoryWithoutUpdate().contains(NpcEliteShips.PICKED_MEMORY_KEY));
        NpcEliteShips.pickAtLevelling(unplanned);
        NpcEliteShips.pickBeforeFitting(levelled);

        for (CampaignFleetAPI fleet : List.of(unplanned, levelled)) {
            assertTrue(fleet.getMemoryWithoutUpdate().contains(NpcEliteShips.PICKED_MEMORY_KEY));
            assertFalse(fleet.getMemoryWithoutUpdate().contains(NpcGrants.MEMORY_KEY));
        }
    }

    private static Map<String, List<String>> pick(List<NpcEliteShips.AuraCandidate> candidates, Set<String> fleetAuras,
                                                  NpcEliteShips.GrantedReservation reservation, int seed) {
        return NpcEliteShips.pickAuras(candidates, PLAN_AURAS, fleetAuras, hullItemId -> true, reservation, new Random(seed));
    }

    private static NpcEliteShips.AuraCandidate candidate(String memberId, HullSize hullSize, NpcBuildaround buildaround) {
        return new NpcEliteShips.AuraCandidate(memberId, hullSize, buildaround);
    }

    private static NpcBuildaround auraBuildaround(String buildaroundId, NpcAuraRule auraRule) {
        return NpcBuildaroundFixture.buildaround(buildaroundId).auraRule(auraRule).build();
    }

    private CampaignFleetAPI plannedFleet(String fleetId) {
        game.sector();
        List<FleetMemberAPI> members = new ArrayList<>();
        members.add(ship("aura_destroyer", HullSize.DESTROYER, "aura_anchor"));
        members.add(ship("aura_cruiser", HullSize.CRUISER, "aura_anchor"));
        members.add(ship("crit_a", HullSize.CRUISER, "crit_gunline"));
        members.add(ship("crit_b", HullSize.FRIGATE, "crit_gunline"));
        members.add(ship("plain", HullSize.CAPITAL_SHIP, "plain_gunline"));
        CampaignFleetAPI fleet = TestFleet.fleet().faction("hegemony").members(members.toArray(FleetMemberAPI[]::new)).build();
        when(fleet.getId()).thenReturn(fleetId);
        fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.SEED_MEMORY_KEY, "route7");
        fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.PLAN_MEMORY_KEY, PLAN);
        return fleet;
    }

    private static FleetMemberAPI ship(String memberId, HullSize hullSize, String buildaroundId) {
        FleetMemberAPI member = TestMember.member(memberId).hullId("hull_" + memberId).hullSize(hullSize).build();
        NpcShipSlot.store(member.getVariant(), PLAN, "line", "gunline", buildaroundId);
        return member;
    }

    private static List<NpcEliteModifiers> modifiersOf(CampaignFleetAPI fleet) {
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        return fleet.getFleetData().getMembersListCopy().stream().map(member -> NpcEliteShips.of(fleetMemory, member.getId())).toList();
    }
}
