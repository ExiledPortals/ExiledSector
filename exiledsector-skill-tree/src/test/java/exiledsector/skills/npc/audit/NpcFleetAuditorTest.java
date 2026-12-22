package exiledsector.skills.npc.audit;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.weapon.NpcLoadoutProfile;
import exiledsector.skills.npc.weapon.NpcRoleProfile;
import exiledsector.skills.npc.weapon.NpcWeaponAxis;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFleetAuditorTest {

    private static final float MOUNT_WEIGHT = 10f;
    private static final float GOOD_SHARE = 0.6f;
    private static final float BAND_RANGE = 700f;
    private static final float OUTLIER_RANGE = 1200f;
    private static final float PD_PER_SHIP = 2f;
    private static final String ARTILLERY = "artillery";
    private static final String BRAWLER = "brawler";
    private static final String KEPT_SLOT = "WS0003";
    private static final String SWAPPED_SLOT = "WS0001";
    private static final String MODULE_SLOT = "MS0001";
    private static final String MOVED_TO_SLOT = "WS0002";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static ShipBuilder ship(String memberId) {
        return new ShipBuilder(memberId);
    }

    private static final class ShipBuilder {
        private final String memberId;
        private HullSize hullSize = HullSize.DESTROYER;
        private boolean flagship;
        private boolean repairable = true;
        private String jobId = NpcShipJobs.LINE;
        private String roleId = BRAWLER;
        private NpcBuildIdentity.Frame frame = NpcBuildIdentity.Frame.GUNSHIP;
        private final Map<NpcWeaponAxis, Float> shareByAxis = new EnumMap<>(Map.of(NpcWeaponAxis.SHIELD_PRESSURE, GOOD_SHARE,
                NpcWeaponAxis.ARMOUR_CRACKING, GOOD_SHARE));
        private float damageWeight = MOUNT_WEIGHT;
        private float gunRange = BAND_RANGE;
        private float pointDefense = PD_PER_SHIP;
        private float flak;
        private int interceptorWings;
        private boolean safetyOverrides;
        private Map<String, Float> fitByRoleId = Map.of(BRAWLER, 1f);

        ShipBuilder(String memberId) {
            this.memberId = memberId;
        }

        ShipBuilder hullSize(HullSize size) {
            hullSize = size;
            return this;
        }

        ShipBuilder flagship() {
            flagship = true;
            return this;
        }

        ShipBuilder unrepairable() {
            repairable = false;
            return this;
        }

        ShipBuilder job(String job) {
            jobId = job;
            return this;
        }

        ShipBuilder role(String role) {
            roleId = role;
            return this;
        }

        ShipBuilder carrier() {
            frame = NpcBuildIdentity.Frame.PURE_CARRIER;
            return this;
        }

        ShipBuilder share(NpcWeaponAxis axis, float share) {
            shareByAxis.put(axis, share);
            return this;
        }

        ShipBuilder unarmed() {
            damageWeight = 0f;
            gunRange = 0f;
            return this;
        }

        ShipBuilder range(float range) {
            gunRange = range;
            return this;
        }

        ShipBuilder pointDefense(float cover) {
            pointDefense = cover;
            return this;
        }

        ShipBuilder flak(float cover) {
            flak = cover;
            return this;
        }

        ShipBuilder interceptors(int wings) {
            interceptorWings = wings;
            return this;
        }

        ShipBuilder safetyOverrides() {
            safetyOverrides = true;
            return this;
        }

        ShipBuilder fits(Map<String, Float> fits) {
            fitByRoleId = fits;
            return this;
        }

        NpcAuditShip build() {
            Map<NpcWeaponAxis, Float> weighted = new EnumMap<>(NpcWeaponAxis.class);
            shareByAxis.forEach((axis, share) -> weighted.put(axis, share * damageWeight));
            NpcLoadoutProfile loadout = new NpcLoadoutProfile(new NpcRoleProfile(weighted), damageWeight, damageWeight);
            NpcGunRange guns = gunRange > 0f ? new NpcGunRange(gunRange, damageWeight) : NpcGunRange.NONE;
            NpcAuditArmament armament = new NpcAuditArmament(loadout, guns, pointDefense, flak, interceptorWings);
            return new NpcAuditShip(memberId, hullSize, flagship, jobId, roleId, frame, armament, safetyOverrides, repairable && !flagship,
                    false, fitByRoleId);
        }
    }

    private static NpcAuditedFleet fleet(List<String> neededRoleIds, ShipBuilder... ships) {
        return new NpcAuditedFleet(Arrays.stream(ships).map(ShipBuilder::build).toList(), neededRoleIds);
    }

    private static NpcAuditedFleet fleet(ShipBuilder... ships) {
        return fleet(List.of(), ships);
    }

    private static List<NpcAuditRepair> candidates(NpcAuditedFleet fleet) {
        return NpcFleetAuditor.candidates(fleet, Set.of(), Set.of(), new Random(1L));
    }

    @Test
    void aBalancedFleetPassesEveryCheckAndGetsNoRepairs() {
        NpcAuditedFleet balanced = fleet(ship("flag").hullSize(HullSize.CRUISER).flagship().job(NpcShipJobs.ANCHOR), ship("a"), ship("b"));

        assertEquals(List.of(), NpcFleetAuditor.failedCheckIds(balanced));
        assertEquals(List.of(), candidates(balanced));
    }

    @Test
    void damageCoverageCountsEveryArmedShipIncludingEscortsAndTheFlagship() {
        NpcAuditedFleet coveredByEscortAndFlagship = fleet(
                ship("flag").flagship().job(NpcShipJobs.ANCHOR).share(NpcWeaponAxis.ARMOUR_CRACKING, 1f),
                ship("line").share(NpcWeaponAxis.ARMOUR_CRACKING, 0f),
                ship("escort").job(NpcShipJobs.ESCORT).share(NpcWeaponAxis.ARMOUR_CRACKING, 0.2f),
                ship("unarmed").unarmed());

        NpcDamageCoverageCheck.Coverage coverage = NpcDamageCoverageCheck.coverageOf(coveredByEscortAndFlagship);

        assertEquals(0.4f, coverage.armourCracking(), 0.0001f);
        assertFalse(new NpcDamageCoverageCheck().fails(coveredByEscortAndFlagship));
    }

    @Test
    void aDamageGapOffersWeaponRepairsToTheArmedShipsWithMostRoomButNeverTheFlagship() {
        NpcAuditedFleet kineticOnly = fleet(
                ship("flag").flagship().job(NpcShipJobs.ANCHOR).share(NpcWeaponAxis.ARMOUR_CRACKING, 0f),
                ship("cracker").share(NpcWeaponAxis.ARMOUR_CRACKING, 0.3f),
                ship("kinetic").share(NpcWeaponAxis.ARMOUR_CRACKING, 0f));

        assertTrue(new NpcDamageCoverageCheck().fails(kineticOnly));
        assertEquals(List.of(NpcAuditRepair.weapons("kinetic", NpcDamageCoverageCheck.ID), NpcAuditRepair.weapons("cracker", NpcDamageCoverageCheck.ID)),
                new NpcDamageCoverageCheck().repairsFor(kineticOnly, new Random(1L)));
    }

    @Test
    void pointDefenseCoverScalesWithFleetSizeAndCountsInterceptorWings() {
        NpcAuditedFleet twoShipsOneMount = fleet(ship("a").pointDefense(1f), ship("b").pointDefense(0f));
        NpcAuditedFleet twoShipsWithInterceptors = fleet(ship("a").pointDefense(0f).interceptors(1), ship("b").pointDefense(0f));

        assertEquals(1f, new NpcPointDefenseCheck().shortfall(twoShipsOneMount), 0.0001f);
        assertFalse(new NpcPointDefenseCheck().fails(twoShipsWithInterceptors));
    }

    @Test
    void flakFillsAntiFighterCoverButNotPointDefense() {
        NpcAuditedFleet flakOnly = fleet(ship("a").pointDefense(0f).flak(2f), ship("b").pointDefense(0f).flak(2f));

        assertTrue(new NpcPointDefenseCheck().fails(flakOnly));
        assertFalse(new NpcAntiFighterCheck().fails(flakOnly));
    }

    @Test
    void onlyDestroyersAndSmallerAreTurnedIntoEscortsForPointDefense() {
        NpcAuditedFleet noPointDefense = fleet(
                ship("flag").hullSize(HullSize.CAPITAL_SHIP).flagship().job(NpcShipJobs.ANCHOR).pointDefense(0f),
                ship("cruiser").hullSize(HullSize.CRUISER).pointDefense(0f),
                ship("destroyer").hullSize(HullSize.DESTROYER).pointDefense(0f),
                ship("frigate").hullSize(HullSize.FRIGATE).pointDefense(0f),
                ship("carrier").hullSize(HullSize.FRIGATE).carrier().pointDefense(0f));

        List<NpcAuditRepair> repairs = new NpcPointDefenseCheck().repairsFor(noPointDefense, new Random(1L));

        assertEquals(List.of(NpcAuditRepair.job("frigate", NpcShipJobs.ESCORT), NpcAuditRepair.job("destroyer", NpcShipJobs.ESCORT)),
                repairs.stream().filter(repair -> repair.kind() == NpcAuditRepair.Kind.JOB).toList());
        assertTrue(repairs.stream().noneMatch(repair -> repair.memberId().equals("flag")));
    }

    @Test
    void theRangeBandCoversLineShipsAndEscortsWithGunsButNotCarriersOrSafetyOverrides() {
        NpcAuditedFleet split = fleet(ship("a"), ship("b"), ship("escort").job(NpcShipJobs.ESCORT).range(OUTLIER_RANGE),
                ship("so").range(300f).safetyOverrides(), ship("carrier").carrier().range(300f));

        assertEquals(List.of("a", "b", "escort"), NpcRangeBandCheck.bandedShips(split).stream().map(NpcAuditShip::memberId).toList());
        assertTrue(new NpcRangeBandCheck().fails(split));
        assertEquals(List.of(NpcAuditRepair.weapons("escort", NpcRangeBandCheck.ID)), new NpcRangeBandCheck().repairsFor(split, new Random(1L)));
    }

    @Test
    void aMissingPlanRoleGoesToAShipThatFitsItButNeverTakesTheOnlyHolderOfAnotherNeededRole() {
        Map<String, Float> fitsBoth = Map.of(BRAWLER, 1f, ARTILLERY, 1f);
        NpcAuditedFleet noArtillery = fleet(List.of(ARTILLERY, BRAWLER),
                ship("flag").flagship().role("line_holder").fits(fitsBoth),
                ship("lone_brawler").fits(fitsBoth),
                ship("brawler_two").role("striker").fits(Map.of(ARTILLERY, 0.5f)));

        assertEquals(List.of(ARTILLERY), NpcElitePlanRoleCheck.missingRoleIds(noArtillery));
        for (long seed = 1L; seed <= 20L; seed++) {
            assertEquals(List.of(NpcAuditRepair.role("brawler_two", ARTILLERY)), new NpcElitePlanRoleCheck().repairsFor(noArtillery, new Random(seed)));
        }
    }

    @Test
    void neededRolesArePlanRolesWeightedAtLeastTwiceThatSomeShipCanFill() {
        List<NpcAuditShip> ships = List.of(ship("a").fits(Map.of(ARTILLERY, 1f)).build());

        assertEquals(List.of(ARTILLERY), NpcAuditedFleet.neededRoleIds(Map.of(ARTILLERY, 2.5f, BRAWLER, 3f, "striker", 1.5f), ships));
    }

    @Test
    void candidatesSkipShipsAlreadyTriedAndPutChecksNotYetRepairedFirst() {
        NpcAuditedFleet failsTwice = fleet(
                ship("flag").flagship().job(NpcShipJobs.ANCHOR).share(NpcWeaponAxis.ARMOUR_CRACKING, 0f),
                ship("a").share(NpcWeaponAxis.ARMOUR_CRACKING, 0f),
                ship("b").share(NpcWeaponAxis.ARMOUR_CRACKING, 0f).range(OUTLIER_RANGE));

        List<NpcAuditRepair> afterDamage = NpcFleetAuditor.candidates(failsTwice, Set.of("a"), Set.of(NpcDamageCoverageCheck.ID), new Random(1L));

        assertEquals(NpcAuditRepair.weapons("b", NpcRangeBandCheck.ID), afterDamage.get(0));
        assertTrue(afterDamage.stream().noneMatch(repair -> repair.memberId().equals("a")));
        assertTrue(afterDamage.contains(NpcAuditRepair.weapons("b", NpcDamageCoverageCheck.ID)));
    }

    @Test
    void aTrialIsKeptOnlyWhenItsCheckImprovesAndNoPassingCheckBreaks() {
        NpcAuditedFleet before = fleet(ship("a").share(NpcWeaponAxis.ARMOUR_CRACKING, 0f), ship("b").share(NpcWeaponAxis.ARMOUR_CRACKING, 0f));
        float shortfall = new NpcDamageCoverageCheck().shortfall(before);
        List<String> passing = NpcFleetAuditor.passingCheckIds(before);
        NpcAuditedFleet improved = fleet(ship("a").share(NpcWeaponAxis.ARMOUR_CRACKING, 0.5f), ship("b").share(NpcWeaponAxis.ARMOUR_CRACKING, 0f));
        NpcAuditedFleet improvedButNoPointDefense = fleet(ship("a").share(NpcWeaponAxis.ARMOUR_CRACKING, 0.5f).pointDefense(0f),
                ship("b").share(NpcWeaponAxis.ARMOUR_CRACKING, 0f).pointDefense(0f));

        assertTrue(passing.contains(NpcPointDefenseCheck.ID));
        assertTrue(NpcFleetAuditor.keeps(improved, NpcDamageCoverageCheck.ID, shortfall, passing));
        assertFalse(NpcFleetAuditor.keeps(before, NpcDamageCoverageCheck.ID, shortfall, passing));
        assertFalse(NpcFleetAuditor.keeps(improvedButNoPointDefense, NpcDamageCoverageCheck.ID, shortfall, passing));
    }

    @Test
    void aRoleTrialWhoseRebuiltShipClearedAMountOnItsHullOrItsModulesIsNotKept() {
        NpcAuditedFleet before = fleet(ship("a").share(NpcWeaponAxis.ARMOUR_CRACKING, 0f), ship("b").share(NpcWeaponAxis.ARMOUR_CRACKING, 0f));
        NpcAuditedFleet improved = fleet(ship("a").share(NpcWeaponAxis.ARMOUR_CRACKING, 0.5f), ship("b").share(NpcWeaponAxis.ARMOUR_CRACKING, 0f));
        ShipVariantAPI armedEverywhere = armed(true, true);
        NpcAuditProgress.Trial roleTrial = new NpcAuditProgress.Trial("a", NpcDamageCoverageCheck.ID, new NpcDamageCoverageCheck().shortfall(before),
                NpcFleetAuditor.passingCheckIds(before), NpcShipJobs.LINE, BRAWLER, List.of(), NpcAuditWeapons.filledMountsOutside(armedEverywhere, List.of()));

        assertEquals(3, roleTrial.otherFilledMounts());
        assertTrue(NpcFleetAuditor.keeps(improved, roleTrial, armed(true, true)));
        assertFalse(NpcFleetAuditor.keeps(improved, roleTrial, armed(false, true)));
        assertFalse(NpcFleetAuditor.keeps(improved, roleTrial, armed(true, false)));
    }

    @Test
    void aWeaponTrialIgnoresItsSwappedSlotsAndATrialSavedBeforeMountsWereCountedIsJudgedOnItsChecksAlone() {
        NpcAuditedFleet before = fleet(ship("a").share(NpcWeaponAxis.ARMOUR_CRACKING, 0f), ship("b").share(NpcWeaponAxis.ARMOUR_CRACKING, 0f));
        NpcAuditedFleet improved = fleet(ship("a").share(NpcWeaponAxis.ARMOUR_CRACKING, 0.5f), ship("b").share(NpcWeaponAxis.ARMOUR_CRACKING, 0f));
        float shortfall = new NpcDamageCoverageCheck().shortfall(before);
        List<String> passing = NpcFleetAuditor.passingCheckIds(before);
        NpcAuditProgress.Trial weaponTrial = new NpcAuditProgress.Trial("a", NpcDamageCoverageCheck.ID, shortfall, passing, NpcShipJobs.LINE, BRAWLER,
                List.of(SWAPPED_SLOT), 2);
        NpcAuditProgress.Trial savedBefore = new NpcAuditProgress.Trial("a", NpcDamageCoverageCheck.ID, shortfall, passing, NpcShipJobs.LINE, BRAWLER);
        ShipVariantAPI swapSkipped = armed(true, true);
        swapSkipped.clearSlot(SWAPPED_SLOT);

        assertTrue(NpcFleetAuditor.keeps(improved, weaponTrial, swapSkipped));
        assertFalse(NpcFleetAuditor.keeps(improved, weaponTrial, armed(false, true)));
        assertTrue(NpcFleetAuditor.keeps(improved, savedBefore, TestVariant.create()));
    }

    @Test
    void aWeaponTrialWhoseRebuiltShipMovedAMountToAnotherSlotIsNotKeptButARoleTrialIs() {
        NpcAuditedFleet before = fleet(ship("a").share(NpcWeaponAxis.ARMOUR_CRACKING, 0f), ship("b").share(NpcWeaponAxis.ARMOUR_CRACKING, 0f));
        NpcAuditedFleet improved = fleet(ship("a").share(NpcWeaponAxis.ARMOUR_CRACKING, 0.5f), ship("b").share(NpcWeaponAxis.ARMOUR_CRACKING, 0f));
        float shortfall = new NpcDamageCoverageCheck().shortfall(before);
        List<String> passing = NpcFleetAuditor.passingCheckIds(before);
        ShipVariantAPI armedBefore = armed(true, true);
        List<String> swapped = List.of(SWAPPED_SLOT);
        List<String> otherSlotsBefore = NpcAuditWeapons.filledSlotIdsOutside(armedBefore, swapped);
        NpcAuditProgress.Trial weaponTrial = new NpcAuditProgress.Trial("a", NpcDamageCoverageCheck.ID, shortfall, passing, NpcShipJobs.LINE, BRAWLER,
                swapped, otherSlotsBefore.size(), otherSlotsBefore);
        NpcAuditProgress.Trial roleTrial = new NpcAuditProgress.Trial("a", NpcDamageCoverageCheck.ID, shortfall, passing, NpcShipJobs.LINE, BRAWLER,
                swapped, otherSlotsBefore.size());
        ShipVariantAPI mountMoved = armed(false, true, MOVED_TO_SLOT);

        assertEquals(List.of(KEPT_SLOT, MODULE_SLOT + NpcAuditWeapons.MODULE_SLOT_SEPARATOR + KEPT_SLOT), otherSlotsBefore);
        assertTrue(NpcFleetAuditor.keeps(improved, weaponTrial, armed(true, true)));
        assertFalse(NpcFleetAuditor.keeps(improved, weaponTrial, mountMoved));
        assertTrue(NpcFleetAuditor.keeps(improved, roleTrial, mountMoved));
    }

    private static ShipVariantAPI armed(boolean hullMountKept, boolean moduleMountKept) {
        return armed(hullMountKept, moduleMountKept, null);
    }

    private static ShipVariantAPI armed(boolean hullMountKept, boolean moduleMountKept, String extraSlotId) {
        TestVariant module = TestVariant.variant();
        if (moduleMountKept) {
            module.weapon(KEPT_SLOT, TestWeaponSpec.weapon("module_gun").build());
        }
        TestVariant hull = TestVariant.variant().weapon(SWAPPED_SLOT, TestWeaponSpec.weapon("swapped_gun").build()).module(MODULE_SLOT, module.build());
        if (hullMountKept) {
            hull.weapon(KEPT_SLOT, TestWeaponSpec.weapon("kept_gun").build());
        }
        if (extraSlotId != null) {
            hull.weapon(extraSlotId, TestWeaponSpec.weapon("kept_gun").build());
        }
        return hull.build();
    }

    private static int firstRepairedShip(NpcAuditCheck check, NpcAuditedFleet fleet, NpcAuditRepair.Kind kind) {
        NpcAuditRepair first = check.repairsFor(fleet, new Random(1L)).stream().filter(repair -> repair.kind() == kind).findFirst().orElseThrow();
        return fleet.ships().indexOf(fleet.ship(first.memberId()));
    }

    @Test
    void tiedShipsAreRepairedInFleetOrderSoARespawnedFleetWithNewMemberIdsRepairsTheSameShip() {
        for (List<String> twinIds : List.of(List.of("b_first", "a_second"), List.of("x_first", "y_second"))) {
            NpcAuditedFleet fleet = fleet(ship("flag").flagship().job(NpcShipJobs.ANCHOR),
                    ship(twinIds.get(0)).share(NpcWeaponAxis.ARMOUR_CRACKING, 0f).pointDefense(0f).range(OUTLIER_RANGE),
                    ship(twinIds.get(1)).share(NpcWeaponAxis.ARMOUR_CRACKING, 0f).pointDefense(0f).range(OUTLIER_RANGE),
                    ship("line"));

            assertEquals(1, firstRepairedShip(new NpcDamageCoverageCheck(), fleet, NpcAuditRepair.Kind.WEAPONS), twinIds.toString());
            assertEquals(1, firstRepairedShip(new NpcPointDefenseCheck(), fleet, NpcAuditRepair.Kind.JOB), twinIds.toString());
            assertEquals(1, firstRepairedShip(new NpcPointDefenseCheck(), fleet, NpcAuditRepair.Kind.WEAPONS), twinIds.toString());
            assertEquals(1, firstRepairedShip(new NpcRangeBandCheck(), fleet, NpcAuditRepair.Kind.WEAPONS), twinIds.toString());
        }
    }

    @Test
    void theSnapshottedFlagshipCountsTowardTheChecksButIsNeverRepairable() {
        FleetMemberAPI flagship = TestMember.member("flag").hullSize(HullSize.CRUISER).variant(TestVariant.create()).flagship().build();
        FleetMemberAPI wingman = TestMember.member("wing").hullSize(HullSize.DESTROYER).variant(TestVariant.create()).build();
        MemoryAPI fleetMemory = TestFleet.of(flagship, wingman).getMemoryWithoutUpdate();
        fleetMemory.set(NpcShipJobs.MEMORY_KEY, new HashMap<>(Map.of("flag", NpcShipJobs.ANCHOR, "wing", NpcShipJobs.LINE)));

        NpcAuditShip flag = NpcAuditedFleet.shipOf(fleetMemory, flagship, null, true);
        NpcAuditShip wing = NpcAuditedFleet.shipOf(fleetMemory, wingman, null, true);

        assertTrue(flag.flagship());
        assertFalse(flag.repairable());
        assertTrue(wing.repairable());
        assertNull(flag.roleId());
    }

    @Test
    void repairsRoundTripThroughTheirStoredCode() {
        NpcAuditRepair swaps = NpcAuditRepair.weapons("m", NpcRangeBandCheck.ID).withSwaps(Map.of("WS0002", "heavymauler", "WS0001", "heavymauler"));
        for (NpcAuditRepair repair : List.of(NpcAuditRepair.job("m", NpcShipJobs.ESCORT), NpcAuditRepair.role("m", ARTILLERY), swaps)) {
            assertEquals(repair, NpcAuditRepair.decode("m", repair.encode()));
        }
        assertEquals("weapons:range_band|WS0001=heavymauler,WS0002=heavymauler", swaps.encode());
        assertNull(NpcAuditRepair.decode("m", "unknown:1"));
        assertNull(NpcAuditRepair.decode("m", "job:"));
        assertNull(NpcAuditRepair.decode("m", null));
    }
}
