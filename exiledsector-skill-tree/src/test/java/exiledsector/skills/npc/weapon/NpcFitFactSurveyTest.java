package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.npc.ship.NpcFitFacts;
import exiledsector.skills.npc.ship.NpcRoleFact;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSlot;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

class NpcFitFactSurveyTest {

    private static final String SLOW_GUN = "test_slow_gun";
    private static final String FAST_GUN = "test_fast_gun";
    private static final String HEAVY_GUN = "test_heavy_gun";
    private static final String BEAM = "test_beam";
    private static final String REGENERATING_PULSER = "test_regenerating_pulser";
    private static final String LIMITED_BLASTER = "test_limited_blaster";
    private static final String POINT_DEFENSE_GUN = "test_point_defense_gun";
    private static final String TORPEDO = "test_torpedo";
    private static final String GUIDED_MISSILE = "test_guided_missile";
    private static final String REGENERATING_MISSILE = "test_regenerating_missile";
    private static final String BROKEN_GUN = "test_broken_gun";
    private static final float DISSIPATION_PER_VENT = 10f;
    private static final ShipProfile CRUISER = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).build();
    private static final float NO_DISSIPATION = 0f;

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void installWeapons() throws Exception {
        WeaponSpecAPI brokenGun = TestWeaponSpec.weapon(BROKEN_GUN).projectile(40f).projectileSpeed(900f).damagePerShot(40f).dps(100f).build();
        when(brokenGun.getSpreadBuildup()).thenThrow(new IllegalStateException("unreadable spread"));
        when(game.settings().getFloat(NpcFitFactSurvey.DISSIPATION_PER_VENT_SETTING)).thenReturn(DISSIPATION_PER_VENT);
        game.weapons(brokenGun,
                TestWeaponSpec.weapon(SLOW_GUN).damageType(DamageType.HIGH_EXPLOSIVE).projectile(60f).projectileSpeed(500f).spreadBuildup(3f)
                        .damagePerShot(60f).dps(100f).fluxPerDamage(1f).build(),
                TestWeaponSpec.weapon(FAST_GUN).damageType(DamageType.KINETIC).projectile(20f).projectileSpeed(1200f).damagePerShot(20f)
                        .dps(100f).fluxPerDamage(1f).build(),
                TestWeaponSpec.weapon(HEAVY_GUN).damageType(DamageType.HIGH_EXPLOSIVE).projectile(900f).projectileSpeed(900f)
                        .damagePerShot(900f).dps(100f).fluxPerDamage(1f).build(),
                TestWeaponSpec.weapon(BEAM).type(WeaponType.ENERGY).damageType(DamageType.ENERGY).beam().dps(100f).fluxPerDamage(1f).build(),
                TestWeaponSpec.weapon(REGENERATING_PULSER).type(WeaponType.ENERGY).damageType(DamageType.ENERGY).projectile(90f)
                        .projectileSpeed(1000f).ammo(20, 2f).damagePerShot(90f).dps(100f).fluxPerDamage(1f).build(),
                TestWeaponSpec.weapon(LIMITED_BLASTER).type(WeaponType.ENERGY).damageType(DamageType.ENERGY).projectile(1200f)
                        .projectileSpeed(1000f).ammo(14, 0f).damagePerShot(1200f).dps(100f).fluxPerDamage(1f).build(),
                TestWeaponSpec.weapon(POINT_DEFENSE_GUN).damageType(DamageType.FRAGMENTATION).hints(AIHints.PD).projectile(25f)
                        .projectileSpeed(800f).damagePerShot(25f).dps(400f).fluxPerDamage(1f).build(),
                TestWeaponSpec.weapon(TORPEDO).type(WeaponType.MISSILE).damageType(DamageType.HIGH_EXPLOSIVE).missile(1500f).ammo(2, 0f)
                        .damagePerShot(1500f).dps(1500f).build(),
                TestWeaponSpec.weapon(GUIDED_MISSILE).type(WeaponType.MISSILE).damageType(DamageType.HIGH_EXPLOSIVE).hints(AIHints.DO_NOT_AIM)
                        .missile(750f).ammo(3, 0f).damagePerShot(750f).dps(750f).build(),
                TestWeaponSpec.weapon(REGENERATING_MISSILE).type(WeaponType.MISSILE).damageType(DamageType.FRAGMENTATION)
                        .hints(AIHints.DO_NOT_AIM).missile(250f).ammo(30, 0.1f).damagePerShot(250f).dps(250f).build());
        TestCsv.serve(game.settings(), NpcWeaponOverrides.WEAPON_COLUMN, NpcWeaponOverrides.DATA_PATH,
                ProjectFiles.csvRows(NpcWeaponOverrides.DATA_PATH));
        NpcWeaponOverrides.load();
    }

    private static ShipVariantAPI variant(float hullDissipation, int vents, String... weaponIds) {
        List<WeaponSlotAPI> slots = new ArrayList<>();
        for (int index = 0; index < weaponIds.length; index++) {
            slots.add(TestWeaponSlot.slot("slot_" + index).build());
        }
        TestVariant variant = TestVariant.variant().fluxVents(vents)
                .hullSpec(TestHullSpec.hullSpec().fluxDissipation(hullDissipation).weaponSlots(slots.toArray(WeaponSlotAPI[]::new)).build());
        for (int index = 0; index < weaponIds.length; index++) {
            variant.weapon("slot_" + index, Global.getSettings().getWeaponSpec(weaponIds[index]));
        }
        return variant.build();
    }

    private static NpcWeaponShare surveyed(String... weaponIds) {
        return NpcFitFactSurvey.shareOf(variant(NO_DISSIPATION, 0, weaponIds));
    }

    private static boolean holds(NpcRoleFact fact, NpcWeaponShare weaponShare) {
        return fact.valueFor(CRUISER, weaponShare) > 0f;
    }

    private static List<Boolean> holds(NpcRoleFact fact, NpcWeaponShare... weaponShares) {
        List<Boolean> results = new ArrayList<>();
        for (NpcWeaponShare weaponShare : weaponShares) {
            results.add(holds(fact, weaponShare));
        }
        return results;
    }

    @Test
    void slowProjectilesNeedProjectileGunsCarryingHalfTheMountsAndMostlySlow() {
        assertEquals(List.of(true, false, false), holds(NpcRoleFact.SLOW_PROJECTILES, surveyed(SLOW_GUN, SLOW_GUN, FAST_GUN),
                surveyed(SLOW_GUN, FAST_GUN, FAST_GUN), surveyed(SLOW_GUN, BEAM, BEAM)));
        assertEquals(2f / 3f, NpcRoleFact.PROJECTILE_SHARE.valueFor(CRUISER, surveyed(SLOW_GUN, FAST_GUN, BEAM)), 1e-6f);
    }

    @Test
    void noProjectilesHoldsOnlyOnASurveyedFitWithoutProjectileGuns() {
        assertEquals(List.of(true, false, false, false, false), holds(NpcRoleFact.NO_PROJECTILES, surveyed(BEAM, TORPEDO), surveyed(),
                surveyed(BEAM, FAST_GUN), NpcWeaponShare.NONE, NpcWeaponShare.presenceOf(Set.of())));
    }

    @Test
    void recoilSpreadCountsWeaponsThatBuildSpreadAsTheyFire() {
        assertEquals(List.of(true, false), holds(NpcRoleFact.RECOIL_SPREAD, surveyed(SLOW_GUN, FAST_GUN), surveyed(SLOW_GUN, FAST_GUN, BEAM)));
        assertEquals(List.of(true, false), holds(NpcRoleFact.NO_RECOIL_SPREAD, surveyed(FAST_GUN, BEAM, TORPEDO), surveyed(BEAM, SLOW_GUN)));
    }

    @Test
    void lowHitStrengthRanksDamagePerHitOfProjectilesAndMissilesWithinTheirSize() {
        assertEquals(List.of(true, false, true, true, false), holds(NpcRoleFact.LOW_HIT_STRENGTH, surveyed(FAST_GUN, FAST_GUN, HEAVY_GUN),
                surveyed(FAST_GUN, HEAVY_GUN, HEAVY_GUN), surveyed(FAST_GUN, POINT_DEFENSE_GUN, POINT_DEFENSE_GUN), surveyed(SLOW_GUN, BEAM, BEAM),
                surveyed(REGENERATING_PULSER, TORPEDO)));
    }

    @Test
    void gunAmmoFactsSplitRegeneratingFromLimitedAmmo() {
        NpcWeaponShare regenerating = surveyed(REGENERATING_PULSER, FAST_GUN);
        NpcWeaponShare limited = surveyed(LIMITED_BLASTER, FAST_GUN);
        NpcWeaponShare noAmmo = surveyed(FAST_GUN, REGENERATING_MISSILE);

        assertEquals(List.of(true, false, false), holds(NpcRoleFact.REGENERATING_GUN_AMMO, regenerating, limited, noAmmo));
        assertEquals(List.of(false, true, true), holds(NpcRoleFact.NO_GUN_AMMO_REGENERATION, regenerating, limited, noAmmo));
        assertEquals(List.of(false, false, true), holds(NpcRoleFact.NO_GUN_AMMO, regenerating, limited, noAmmo));
    }

    @Test
    void missileFactsReadRegenerationLimitedAmmoAndGuidance() {
        NpcWeaponShare torpedoes = surveyed(TORPEDO, TORPEDO, GUIDED_MISSILE);
        NpcWeaponShare guided = surveyed(GUIDED_MISSILE, GUIDED_MISSILE, TORPEDO);
        NpcWeaponShare regenerating = surveyed(REGENERATING_MISSILE, REGENERATING_MISSILE, TORPEDO);

        assertEquals(List.of(true, false, false), holds(NpcRoleFact.UNGUIDED_MISSILES, torpedoes, guided, regenerating));
        assertEquals(List.of(true, true, false), holds(NpcRoleFact.LIMITED_AMMO_MISSILES, torpedoes, guided, regenerating));
        assertEquals(List.of(false, false, true), holds(NpcRoleFact.REGENERATING_MISSILES, torpedoes, guided, regenerating));
        assertEquals(List.of(true, true, false), holds(NpcRoleFact.NO_REGENERATING_MISSILES, torpedoes, guided, regenerating));
    }

    @Test
    void weaponFluxIsSustainedNonPointDefenseFluxOverHullAndVentDissipation() {
        NpcFitFacts strained = NpcFitFactSurvey.of(variant(100f, 5, SLOW_GUN, FAST_GUN, POINT_DEFENSE_GUN));
        NpcFitFacts comfortable = NpcFitFactSurvey.of(variant(300f, 10, SLOW_GUN, FAST_GUN, POINT_DEFENSE_GUN));

        assertEquals(List.of(200f, 150f, 400f), List.of(strained.weaponFluxPerSecond(), strained.fluxDissipation(), comfortable.fluxDissipation()));
        assertEquals(List.of(true, false), holds(NpcRoleFact.FLUX_STRAINED, share(strained), share(comfortable)));
        assertEquals(List.of(false, true), holds(NpcRoleFact.FLUX_COMFORTABLE, share(strained), share(comfortable)));
    }

    private static NpcWeaponShare share(NpcFitFacts fitFacts) {
        return NpcWeaponShare.NONE.withFitFacts(fitFacts);
    }

    @Test
    void smallTurretsIgnoreHardpointsAndBiggerMounts() {
        TestVariant hardpoints = TestVariant.variant().hullSpec(TestHullSpec.hullSpec().weaponSlots(TestWeaponSlot.slot("turret").build(),
                TestWeaponSlot.slot("left").hardpoint().build(), TestWeaponSlot.slot("right").hardpoint().build()).build());
        TestVariant mediumTurrets = TestVariant.variant().hullSpec(TestHullSpec.hullSpec().weaponSlots(TestWeaponSlot.slot("turret").build(),
                TestWeaponSlot.slot("left").size(WeaponSize.MEDIUM).build(), TestWeaponSlot.slot("right").size(WeaponSize.MEDIUM).build()).build());
        TestVariant smallTurrets = TestVariant.variant().hullSpec(TestHullSpec.hullSpec().weaponSlots(TestWeaponSlot.slot("turret").build(),
                TestWeaponSlot.slot("left").build(), TestWeaponSlot.slot("right").hardpoint().build()).build());
        for (TestVariant variant : List.of(hardpoints, mediumTurrets, smallTurrets)) {
            for (String slotId : List.of("turret", "left", "right")) {
                variant.weapon(slotId, Global.getSettings().getWeaponSpec(FAST_GUN));
            }
        }

        assertEquals(List.of(false, false, true), holds(NpcRoleFact.SMALL_TURRETS, NpcFitFactSurvey.shareOf(hardpoints.build()),
                NpcFitFactSurvey.shareOf(mediumTurrets.build()), NpcFitFactSurvey.shareOf(smallTurrets.build())));
    }

    @Test
    void moduleWeaponsAndDissipationStayOutOfTheFitFacts() {
        ShipVariantAPI module = variant(200f, 0, BEAM, BEAM);
        TestVariant parent = TestVariant.variant().hullSpec(TestHullSpec.hullSpec().fluxDissipation(100f)
                .weaponSlots(TestWeaponSlot.slot("slot_0").build()).build()).module("module", module);
        parent.weapon("slot_0", Global.getSettings().getWeaponSpec(SLOW_GUN));
        ShipVariantAPI built = parent.build();
        NpcFitFacts facts = NpcFitFactSurvey.of(built);

        assertEquals(List.of(1f, 1f, 100f, 100f), List.of(facts.weights().fitted(), facts.weights().projectile(), facts.fluxDissipation(),
                facts.weaponFluxPerSecond()));
        assertEquals(List.of(true, true), List.of(holds(NpcRoleFact.BEAM_THIRD, NpcFitFactSurvey.shareOf(built)),
                holds(NpcRoleFact.SLOW_PROJECTILES, NpcFitFactSurvey.shareOf(built))));
    }

    @Test
    void aWeaponWhoseSpecCannotBeReadIsSkipped() {
        NpcFitFacts facts = NpcFitFactSurvey.of(variant(NO_DISSIPATION, 0, BROKEN_GUN, FAST_GUN));

        assertNull(NpcWeaponProfiles.of(BROKEN_GUN));
        assertEquals(1f, facts.weights().fitted());
    }

    @Test
    void aFitWithNoSurveyableWeaponsRulesNothingOut() {
        List<NpcWeaponShare> unsurveyed = List.of(NpcFitFactSurvey.shareOf(variant(100f, 0)), NpcFitFactSurvey.shareOf(variant(100f, 0, BROKEN_GUN)));
        List<String> held = new ArrayList<>();
        for (NpcWeaponShare weaponShare : unsurveyed) {
            for (NpcRoleFact fact : EnumSet.range(NpcRoleFact.SMALL_TURRETS, NpcRoleFact.FLUX_COMFORTABLE)) {
                if (holds(fact, weaponShare)) {
                    held.add(fact.id());
                }
            }
        }

        assertEquals(List.of(), held);
    }

    @Test
    void missilePrefabricationCountsOnlyRegeneratingMissilesOutsideBuiltInSlots() {
        TestVariant builtIn = TestVariant.variant().hullSpec(TestHullSpec.hullSpec().weaponSlots(TestWeaponSlot.slot("built_in").builtIn().build(),
                TestWeaponSlot.slot("rack").build()).build());
        builtIn.weapon("built_in", Global.getSettings().getWeaponSpec(REGENERATING_MISSILE));
        builtIn.weapon("rack", Global.getSettings().getWeaponSpec(TORPEDO));

        assertEquals(List.of(true, false, true), holds(NpcRoleFact.NO_REGENERATING_MISSILES, NpcFitFactSurvey.shareOf(builtIn.build()),
                surveyed(REGENERATING_MISSILE, TORPEDO), surveyed(REGENERATING_PULSER, TORPEDO)));
    }

    @Test
    void mountShareThresholdsReadTheWeaponShare() {
        NpcWeaponShare ballistic = surveyed(SLOW_GUN, FAST_GUN, BEAM);
        NpcWeaponShare beams = surveyed(BEAM, BEAM, FAST_GUN);
        NpcWeaponShare missiles = surveyed(TORPEDO, GUIDED_MISSILE, BEAM);

        assertEquals(List.of(true, false, false), holds(NpcRoleFact.BALLISTIC_HALF, ballistic, beams, missiles));
        assertEquals(List.of(false, true, false), holds(NpcRoleFact.ENERGY_HALF, ballistic, beams, missiles));
        assertEquals(List.of(true, true, false), holds(NpcRoleFact.BEAM_THIRD, ballistic, beams, surveyed(BEAM, FAST_GUN, FAST_GUN, FAST_GUN)));
        assertEquals(List.of(false, false, true), holds(NpcRoleFact.MISSILE_HALF, ballistic, beams, missiles));
    }

    @Test
    void unknownWeaponsAndUnsurveyedFitsHoldNoFitFact() {
        NpcWeaponShare unsurveyed = NpcWeaponShare.of(variant(NO_DISSIPATION, 0, SLOW_GUN, TORPEDO));
        List<NpcRoleFact> held = new ArrayList<>();
        for (NpcRoleFact fact : EnumSet.range(NpcRoleFact.SMALL_TURRETS, NpcRoleFact.FLUX_COMFORTABLE)) {
            if (holds(fact, unsurveyed)) {
                held.add(fact);
            }
        }

        assertEquals(List.of(), held);
        assertEquals(NpcFitFacts.NONE, NpcFitFactSurvey.of(List.of(new NpcFitFactSurvey.FittedWeapon("unknown_weapon", true, false)), 100f));
    }
}
