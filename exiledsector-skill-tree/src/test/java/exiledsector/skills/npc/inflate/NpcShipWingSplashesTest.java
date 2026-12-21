package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionSpecAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.TestCsv;
import exiledsector.skills.npc.identity.NpcConvertedHangar;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.splash.NpcAutomatedWings;
import exiledsector.skills.npc.splash.NpcSplashRates;
import exiledsector.skills.npc.splash.NpcSplashStops;
import exiledsector.skills.npc.splash.NpcSplashes;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWingSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcShipWingSplashesTest {

    private static final int SEEDS = 40;
    private static final String ALWAYS_SPLASH = "alwaysSplash";
    private static final String NEVER_SPLASH = "neverSplash";
    private static final String HALF_SPLASH = "halfSplash";
    private static final int ROOMY_ORDNANCE_POINTS = 60;
    private static final int TIGHT_ORDNANCE_POINTS = 20;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final FighterWingSpecAPI knownBomber = bomber("known_bomber", 12f);
    private final FighterWingSpecAPI knownFighter = TestWingSpec.wing("known_fighter").role(WingRole.FIGHTER).opCost(8f).tier(1).build();
    private final FighterWingSpecAPI builtInBomber = bomber("builtin_bomber", 12f);
    private final FighterWingSpecAPI foreignBomber = bomber("foreign_bomber", 12f);
    private final FighterWingSpecAPI otherForeignBomber = bomber("other_foreign_bomber", 13f);
    private final FighterWingSpecAPI dearForeignBomber = bomber("dear_foreign_bomber", 20f);
    private final FighterWingSpecAPI droneForeignBomber = TestWingSpec.wing("drone_foreign_bomber").role(WingRole.BOMBER).opCost(12f).tier(1)
            .fighterMinCrew(0f).build();
    private final FighterWingSpecAPI hangarInterceptor = interceptor("hangar_interceptor", 4f);
    private final FighterWingSpecAPI cheapForeignInterceptor = interceptor("cheap_foreign_interceptor", 5f);
    private final FighterWingSpecAPI dearForeignInterceptor = interceptor("dear_foreign_interceptor", 5.5f);

    private static final class BudgetOrdnance implements NpcOrdnance {

        @Override
        public float weaponCost(WeaponSpecAPI weapon, ShipVariantAPI variant) {
            return weapon.getOrdnancePointCost(null, variant.getStatsForOpCosts());
        }

        @Override
        public float spareOrdnance(ShipVariantAPI variant) {
            return variant.getHullSpec().getOrdnancePoints(null) - variant.computeOPCost(null);
        }

        @Override
        public void spendSpareOnFlux(ShipVariantAPI variant) {
            variant.setNumFluxVents(variant.getNumFluxVents() + Math.round(spareOrdnance(variant)));
        }
    }

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.serve(game.settings(), NpcSplashRates.SOURCE_COLUMN, NpcSplashRates.DATA_PATH, new JSONArray()
                .put(rate(NpcSplashRates.DEFAULT_SOURCE, "0.05"))
                .put(rate(NpcSplashRates.FLEET_TYPE_PREFIX + ALWAYS_SPLASH, "1"))
                .put(rate(NpcSplashRates.FLEET_TYPE_PREFIX + HALF_SPLASH, "0.5"))
                .put(rate(NpcSplashRates.FLEET_TYPE_PREFIX + NEVER_SPLASH, "0")));
        TestCsv.serve(game.settings(), NpcSplashStops.WING_COLUMN, NpcSplashStops.WING_DATA_PATH, new JSONArray());
        TestCsv.serve(game.settings(), NpcAutomatedWings.WING_COLUMN, NpcAutomatedWings.DATA_PATH, new JSONArray());
        game.fighterWings(knownBomber, knownFighter, builtInBomber, foreignBomber, otherForeignBomber, dearForeignBomber, droneForeignBomber,
                hangarInterceptor, cheapForeignInterceptor, dearForeignInterceptor);
        FactionSpecAPI otherFaction = mock(FactionSpecAPI.class);
        when(otherFaction.getId()).thenReturn("other_faction");
        Set<String> otherKnownWingIds = Set.of(foreignBomber.getId(), otherForeignBomber.getId(), dearForeignBomber.getId(), droneForeignBomber.getId(),
                cheapForeignInterceptor.getId(), dearForeignInterceptor.getId());
        when(otherFaction.getKnownFighters()).thenReturn(otherKnownWingIds);
        List<FactionSpecAPI> factionSpecs = List.of(otherFaction);
        when(game.settings().getAllFactionSpecs()).thenReturn(factionSpecs);
        NpcSplashes.load();
        TestCsv.serve(game.settings(), NpcConvertedHangar.HULL_SIZE_COLUMN, NpcConvertedHangar.DATA_PATH, new JSONArray().put(new JSONObject()
                .put(NpcConvertedHangar.HULL_SIZE_COLUMN, "DESTROYER").put("wing_op_cap", "5").put("chance_per_lean", "0")));
        NpcConvertedHangar.load();
    }

    private static FighterWingSpecAPI interceptor(String wingId, float opCost) {
        return TestWingSpec.wing(wingId).role(WingRole.INTERCEPTOR).opCost(opCost).tier(1).build();
    }

    private static JSONObject rate(String source, String shipChance) throws Exception {
        return new JSONObject().put(NpcSplashRates.SOURCE_COLUMN, source).put("ship_chance", shipChance).put("max_tier", "");
    }

    private static FighterWingSpecAPI bomber(String wingId, float opCost) {
        return TestWingSpec.wing(wingId).role(WingRole.BOMBER).opCost(opCost).tier(1).build();
    }

    private static FleetMemberAPI carrier(String memberId, Carrier carrierShape) {
        ShipHullSpecAPI hullSpec = TestHullSpec.hullSpec().hullSize(HullSize.CRUISER).ordnancePoints(carrierShape.ordnancePoints())
                .builtInWings(carrierShape.builtInWingIds()).build();
        ShipVariantAPI variant = TestVariant.variant().hullSpec(hullSpec).wings(carrierShape.fittedWingIds()).fluxVents(carrierShape.fluxVents())
                .mods(carrierShape.hullModIds()).build();
        return TestMember.member(memberId).shipName("ISS " + memberId).hullSize(HullSize.CRUISER).hullSpec(hullSpec).variant(variant).build();
    }

    private record Carrier(int ordnancePoints, int fluxVents, String[] builtInWingIds, String[] hullModIds, String... fittedWingIds) {
    }

    private Carrier roomyCarrier(String... builtInWingIds) {
        return new Carrier(ROOMY_ORDNANCE_POINTS, 4, builtInWingIds, new String[0], knownBomber.getId(), knownBomber.getId(), knownFighter.getId());
    }

    private Carrier automatedCarrier() {
        return new Carrier(ROOMY_ORDNANCE_POINTS, 4, new String[0], new String[]{HullMods.AUTOMATED}, knownBomber.getId(), knownBomber.getId(),
                knownFighter.getId());
    }

    private CampaignFleetAPI fleet(String fleetId, String fleetType, List<FleetMemberAPI> members) {
        CampaignFleetAPI fleet = TestFleet.fleet().faction(Factions.HEGEMONY).members(members.toArray(FleetMemberAPI[]::new)).build();
        when(fleet.getId()).thenReturn(fleetId);
        fleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_FLEET_TYPE, fleetType);
        Set<String> knownWingIds = new LinkedHashSet<>(List.of(knownBomber.getId(), knownFighter.getId()));
        when(fleet.getFaction().getKnownFighters()).thenReturn(knownWingIds);
        when(fleet.getFaction().isFighterKnownAt(anyString(), any())).thenAnswer(call -> knownWingIds.contains(call.<String>getArgument(0)));
        return fleet;
    }

    private List<FleetMemberAPI> splashedCarriers(long seed, String fleetType, Carrier carrierShape) {
        String fleetId = "fleet-" + seed;
        List<FleetMemberAPI> members = new ArrayList<>();
        for (int memberIndex = 0; memberIndex < 3; memberIndex++) {
            members.add(carrier(fleetId + "_" + memberIndex, carrierShape));
        }
        CampaignFleetAPI fleet = fleet(fleetId, fleetType, members);
        new NpcShipWingSplashes(fleet, NpcBuildQuality.FACTION, new BudgetOrdnance()).place(members, fleet.getFaction(), 1f, null);
        return members;
    }

    private static List<List<String>> wingsOf(List<FleetMemberAPI> members) {
        return members.stream().map(member -> List.copyOf(member.getVariant().getWings())).toList();
    }

    private long changedBays(List<String> wings, List<String> before) {
        long changed = 0;
        for (int bayIndex = 0; bayIndex < before.size(); bayIndex++) {
            changed += before.get(bayIndex).equals(wings.get(bayIndex)) ? 0 : 1;
        }
        return changed;
    }

    @Test
    void aHitSwapsExactlyOneBayForAForeignWingOfTheSameRoleAndCloseCost() {
        List<String> before = List.of(knownBomber.getId(), knownBomber.getId(), knownFighter.getId());
        Set<String> splashed = new LinkedHashSet<>();
        for (long seed = 1; seed <= SEEDS; seed++) {
            for (List<String> wings : wingsOf(splashedCarriers(seed, ALWAYS_SPLASH, roomyCarrier()))) {
                assertEquals(1, changedBays(wings, before), wings.toString());
                assertEquals(knownFighter.getId(), wings.get(2), wings.toString());
                splashed.addAll(wings);
            }
        }
        splashed.removeAll(before);
        assertEquals(Set.of(foreignBomber.getId(), otherForeignBomber.getId()), splashed);
    }

    @Test
    void anAutomatedCarrierMayTakeACrewlessWing() {
        List<String> before = List.of(knownBomber.getId(), knownBomber.getId(), knownFighter.getId());
        Set<String> splashed = new LinkedHashSet<>();
        for (long seed = 1; seed <= SEEDS; seed++) {
            wingsOf(splashedCarriers(seed, ALWAYS_SPLASH, automatedCarrier())).forEach(splashed::addAll);
        }
        splashed.removeAll(before);
        assertEquals(Set.of(foreignBomber.getId(), otherForeignBomber.getId(), droneForeignBomber.getId()), splashed);
    }

    @Test
    void builtInWingsAreNeverSwapped() {
        for (long seed = 1; seed <= SEEDS; seed++) {
            for (List<String> wings : wingsOf(splashedCarriers(seed, ALWAYS_SPLASH, roomyCarrier(builtInBomber.getId())))) {
                assertEquals(builtInBomber.getId(), wings.get(0), wings.toString());
                assertEquals(1, changedBays(wings, List.of(builtInBomber.getId(), knownBomber.getId(), knownBomber.getId(), knownFighter.getId())),
                        wings.toString());
            }
        }
    }

    @Test
    void aSwapTheOrdnancePointsCannotCoverIsSkipped() {
        Carrier fullCarrier = new Carrier(TIGHT_ORDNANCE_POINTS, 0, new String[0], new String[0], knownBomber.getId(), knownFighter.getId());
        for (long seed = 1; seed <= SEEDS; seed++) {
            for (FleetMemberAPI member : splashedCarriers(seed, ALWAYS_SPLASH, fullCarrier)) {
                ShipVariantAPI variant = member.getVariant();
                assertEquals(foreignBomber.getId(), variant.getWingId(0), variant.getWings().toString());
                assertTrue(variant.computeOPCost(null) <= TIGHT_ORDNANCE_POINTS, variant.getWings().toString());
            }
        }
    }

    @Test
    void aFleetWhoseRowIsZeroNeverSplashesWings() {
        for (long seed = 1; seed <= SEEDS; seed++) {
            wingsOf(splashedCarriers(seed, NEVER_SPLASH, roomyCarrier()))
                    .forEach(wings -> assertEquals(List.of(knownBomber.getId(), knownBomber.getId(), knownFighter.getId()), wings));
        }
    }

    @Test
    void theSameSeedSplashesTheSameWingsAndOnlySomeShipsHit() {
        int splashedShips = 0;
        int keptShips = 0;
        for (long seed = 1; seed <= SEEDS; seed++) {
            List<List<String>> first = wingsOf(splashedCarriers(seed, HALF_SPLASH, roomyCarrier()));
            assertEquals(first, wingsOf(splashedCarriers(seed, HALF_SPLASH, roomyCarrier())), "seed " + seed);
            for (List<String> wings : first) {
                boolean kept = wings.equals(List.of(knownBomber.getId(), knownBomber.getId(), knownFighter.getId()));
                keptShips += kept ? 1 : 0;
                splashedShips += kept ? 0 : 1;
            }
        }
        assertTrue(splashedShips > 0 && keptShips > 0, "splashed " + splashedShips + " kept " + keptShips);
    }
    @Test
    void aConvertedHangarBaySplashesOnlyToWingsWithinTheHangarCap() {
        Set<String> splashedWingIds = new LinkedHashSet<>();
        for (long seed = 1; seed <= SEEDS; seed++) {
            String fleetId = "hangar-fleet-" + seed;
            ShipHullSpecAPI hullSpec = TestHullSpec.hullSpec().hullSize(HullSize.DESTROYER).ordnancePoints(ROOMY_ORDNANCE_POINTS).build();
            ShipVariantAPI variant = TestVariant.variant().hullSpec(hullSpec).mods(HullMods.CONVERTED_HANGAR).tags(NpcConvertedHangar.VARIANT_TAG)
                    .wings(hangarInterceptor.getId()).build();
            FleetMemberAPI member = TestMember.member(fleetId + "_0").shipName("ISS hangar").hullSize(HullSize.DESTROYER).hullSpec(hullSpec)
                    .variant(variant).build();
            CampaignFleetAPI fleet = fleet(fleetId, ALWAYS_SPLASH, List.of(member));
            new NpcShipWingSplashes(fleet, NpcBuildQuality.FACTION, new BudgetOrdnance()).place(List.of(member), fleet.getFaction(), 1f, null);
            splashedWingIds.add(variant.getWingId(0));
        }

        assertEquals(Set.of(cheapForeignInterceptor.getId()), splashedWingIds);
    }
}
