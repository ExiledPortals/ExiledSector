package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.TestCsv;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NpcWeaponProfilesTest {

    private static final float TOLERANCE = 1e-5f;
    private static final float HIGH_SCORE = 0.75f;

    @RegisterExtension
    final TestGame game = new TestGame();

    private static WeaponSpecAPI vulcan() {
        return TestWeaponSpec.weapon("vulcan").damageType(DamageType.FRAGMENTATION).hints(AIHints.PD).range(250f).turnRate(75f)
                .damagePerShot(25f).dps(500f).fluxPerDamage(0.04f).build();
    }

    private static WeaponSpecAPI lightNeedler() {
        return TestWeaponSpec.weapon("lightneedler").range(700f).turnRate(20f).damagePerShot(50f).dps(150f).burst(750f, 0.7f)
                .fluxPerDamage(0.8f).build();
    }

    private static WeaponSpecAPI harpoon() {
        return TestWeaponSpec.weapon("harpoon").type(WeaponType.MISSILE).damageType(DamageType.HIGH_EXPLOSIVE).hints(AIHints.DO_NOT_AIM)
                .range(2500f).turnRate(30f).ammo(3, 0f).damagePerShot(750f).dps(750f).build();
    }

    private static WeaponSpecAPI antimatterBlaster() {
        return TestWeaponSpec.weapon("amblaster").type(WeaponType.ENERGY).damageType(DamageType.ENERGY).hints(AIHints.STRIKE)
                .range(400f).ammo(14, 0f).damagePerShot(1200f).dps(117f).fluxPerDamage(1.08f).build();
    }

    private static WeaponSpecAPI infraredPulseLaser() {
        return TestWeaponSpec.weapon("irpulse").type(WeaponType.ENERGY).damageType(DamageType.ENERGY).range(500f).damagePerShot(50f)
                .dps(214f).burst(150f, 0.2f).fluxPerDamage(1f).build();
    }

    private static WeaponSpecAPI lightMortar() {
        return TestWeaponSpec.weapon("lightmortar").damageType(DamageType.HIGH_EXPLOSIVE).range(600f).damagePerShot(110f).dps(137f)
                .fluxPerDamage(0.8f).build();
    }

    private static WeaponSpecAPI tacticalLaser() {
        return TestWeaponSpec.weapon("taclaser").type(WeaponType.ENERGY).damageType(DamageType.ENERGY).beam().range(750f).dps(75f)
                .fluxPerDamage(0.67f).build();
    }

    private static WeaponSpecAPI pointDefenseLaser() {
        return TestWeaponSpec.weapon("pdlaser").type(WeaponType.ENERGY).damageType(DamageType.ENERGY).beam().hints(AIHints.PD).range(400f)
                .turnRate(60f).dps(100f).fluxPerDamage(0.4f).build();
    }

    private static WeaponSpecAPI gravitonBeam() {
        return TestWeaponSpec.weapon("gravitonbeam").size(WeaponSize.MEDIUM).type(WeaponType.ENERGY).beam().range(1000f).turnRate(15f)
                .dps(100f).fluxPerDamage(0.75f).build();
    }

    private static WeaponSpecAPI heavyMauler() {
        return TestWeaponSpec.weapon("heavymauler").size(WeaponSize.MEDIUM).damageType(DamageType.HIGH_EXPLOSIVE).range(1000f)
                .damagePerShot(200f).dps(120f).burst(600f, 0.6f).fluxPerDamage(1f).build();
    }

    private static WeaponSpecAPI pulseLaser() {
        return TestWeaponSpec.weapon("pulselaser").size(WeaponSize.MEDIUM).type(WeaponType.ENERGY).damageType(DamageType.ENERGY)
                .range(600f).damagePerShot(50f).dps(150f).fluxPerDamage(1.1f).build();
    }

    private static WeaponSpecAPI heavyAutocannon() {
        return TestWeaponSpec.weapon("heavyac").size(WeaponSize.MEDIUM).range(800f).damagePerShot(40f).dps(120f).burst(80f, 0.1f)
                .fluxPerDamage(0.9f).build();
    }

    private static WeaponSpecAPI sabotPod() {
        return TestWeaponSpec.weapon("sabotpod").size(WeaponSize.MEDIUM).type(WeaponType.MISSILE).hints(AIHints.GUIDED_POOR).range(1200f)
                .ammo(12, 0f).damagePerShot(100f).dps(22f).burst(200f, 0.25f).build();
    }

    private static WeaponSpecAPI heavyBurstLaser() {
        return TestWeaponSpec.weapon("heavyburst").size(WeaponSize.MEDIUM).type(WeaponType.ENERGY).damageType(DamageType.ENERGY).beam()
                .hints(AIHints.PD, AIHints.ANTI_FTR).range(600f).turnRate(60f).dps(150f).burst(200f, 1f).fluxPerDamage(0.7f).build();
    }

    private static WeaponSpecAPI ionBeam() {
        return TestWeaponSpec.weapon("ionbeam").size(WeaponSize.MEDIUM).type(WeaponType.ENERGY).damageType(DamageType.ENERGY).beam()
                .range(1000f).dps(50f).emp(0f, 400f).fluxPerDamage(3f).build();
    }

    private static WeaponSpecAPI rangedSmall(String weaponId, float range) {
        return TestWeaponSpec.weapon(weaponId).range(range).damagePerShot(10f).dps(10f).build();
    }

    private void fitVanillaSamples() {
        game.weapons(vulcan(), lightNeedler(), harpoon(), antimatterBlaster(), infraredPulseLaser(), lightMortar(), tacticalLaser(),
                pointDefenseLaser(), gravitonBeam(), heavyMauler(), pulseLaser(), heavyAutocannon(), sabotPod(), heavyBurstLaser(), ionBeam());
    }

    @Test
    void planSamplesScoreTheRolesThePlanExpects() {
        fitVanillaSamples();

        for (String weaponId : new String[]{"amblaster", "harpoon"}) {
            NpcWeaponProfile profile = NpcWeaponProfiles.of(weaponId);
            assertTrue(profile.score(NpcWeaponAxis.BURST) >= HIGH_SCORE, weaponId + " burst: " + profile.scores());
            assertTrue(profile.score(NpcWeaponAxis.ARMOUR_CRACKING) >= HIGH_SCORE, weaponId + " armour cracking: " + profile.scores());
        }
        assertTrue(score("gravitonbeam", NpcWeaponAxis.SUSTAIN) > score("heavymauler", NpcWeaponAxis.SUSTAIN));
        assertTrue(score("gravitonbeam", NpcWeaponAxis.SHIELD_PRESSURE) > score("heavymauler", NpcWeaponAxis.SHIELD_PRESSURE));
        assertTrue(score("gravitonbeam", NpcWeaponAxis.SHIELD_PRESSURE) > score("ionbeam", NpcWeaponAxis.SHIELD_PRESSURE));
        assertTrue(score("gravitonbeam", NpcWeaponAxis.SHIELD_PRESSURE) < score("heavyac", NpcWeaponAxis.SHIELD_PRESSURE));
        assertTrue(score("vulcan", NpcWeaponAxis.POINT_DEFENSE) > score("pdlaser", NpcWeaponAxis.POINT_DEFENSE));
        assertTrue(score("ionbeam", NpcWeaponAxis.DISABLE) > score("heavymauler", NpcWeaponAxis.DISABLE));
    }

    private static float score(String weaponId, NpcWeaponAxis axis) {
        return NpcWeaponProfiles.of(weaponId).score(axis);
    }

    @Test
    void weaponsReadTheirFamilyAndMissileBehaviour() {
        fitVanillaSamples();

        assertEquals(NpcWeaponFamily.BEAM, NpcWeaponProfiles.familyOf("gravitonbeam"));
        assertEquals(NpcWeaponFamily.NON_BEAM_ENERGY, NpcWeaponProfiles.familyOf("amblaster"));
        assertEquals(NpcWeaponFamily.MISSILE, NpcWeaponProfiles.familyOf("harpoon"));
        assertEquals(NpcWeaponFamily.BALLISTIC, NpcWeaponProfiles.familyOf("vulcan"));
        assertTrue(NpcWeaponProfiles.of("harpoon").missileLike());
        assertTrue(NpcWeaponProfiles.of("harpoon").guided());
        assertTrue(NpcWeaponProfiles.of("harpoon").limitedAmmo());
        assertTrue(NpcWeaponProfiles.of("amblaster").limitedAmmo());
        assertEquals(0f, NpcWeaponProfiles.of("amblaster").score(NpcWeaponAxis.SUSTAIN));
        assertNull(NpcWeaponProfiles.familyOf("unknown_weapon"));
        assertNull(NpcWeaponProfiles.of(null));
    }

    @Test
    void axesArePercentilesAmongWeaponsOfTheSameSizeOnly() {
        game.weapons(rangedSmall("short", 300f), rangedSmall("middle", 600f), rangedSmall("long", 900f),
                TestWeaponSpec.weapon("huge").size(WeaponSize.LARGE).range(5000f).dps(10f).build());

        assertEquals(1f / 3f, NpcWeaponProfiles.of("short").score(NpcWeaponAxis.RANGE), TOLERANCE);
        assertEquals(2f / 3f, NpcWeaponProfiles.of("middle").score(NpcWeaponAxis.RANGE), TOLERANCE);
        assertEquals(1f, NpcWeaponProfiles.of("long").score(NpcWeaponAxis.RANGE), TOLERANCE);
        assertEquals(1f, NpcWeaponProfiles.of("huge").score(NpcWeaponAxis.RANGE), TOLERANCE);
    }

    @Test
    void tiedWeaponsShareTheirMiddleRankAndMissingAxesScoreNothing() {
        game.weapons(rangedSmall("first", 500f), rangedSmall("second", 500f), rangedSmall("third", 500f), rangedSmall("long", 1000f));

        assertEquals(0.5f, NpcWeaponProfiles.of("first").score(NpcWeaponAxis.RANGE), TOLERANCE);
        assertEquals(0.5f, NpcWeaponProfiles.of("third").score(NpcWeaponAxis.RANGE), TOLERANCE);
        assertEquals(1f, NpcWeaponProfiles.of("long").score(NpcWeaponAxis.RANGE), TOLERANCE);
        assertEquals(0f, NpcWeaponProfiles.of("first").score(NpcWeaponAxis.POINT_DEFENSE));
        assertEquals(0f, NpcWeaponProfiles.of("first").score(NpcWeaponAxis.DISABLE));
    }

    @Test
    void decorativeWeaponsGetNoProfile() {
        game.weapons(rangedSmall("short", 300f), TestWeaponSpec.weapon("decoration").type(WeaponType.DECORATIVE).range(3000f).build());

        assertNull(NpcWeaponProfiles.of("decoration"));
        assertEquals(1, NpcWeaponProfiles.all().size());
    }

    @Test
    void weaponsNoShipFitsAreProfiledAgainstThePoolsWithoutShapingThem() {
        WeaponSpecAPI fighterGun = rangedSmall("fighter_gun", 4000f);
        game.weapons(rangedSmall("short", 300f), rangedSmall("long", 900f), fighterGun,
                TestWeaponSpec.weapon("system_gun").range(2000f).hints(AIHints.SYSTEM).damagePerShot(10f).dps(10f).build(),
                TestWeaponSpec.weapon("omega_gun").range(3000f).tags("omega").damagePerShot(10f).dps(10f).build(),
                TestWeaponSpec.weapon("restricted_gun").range(3000f).tags("restricted").damagePerShot(10f).dps(10f).build(),
                TestWeaponSpec.weapon("contact_gun").range(10f).damagePerShot(10f).dps(10f).build(),
                TestWeaponSpec.weapon("mid_omega_gun").range(600f).tags("omega").damagePerShot(10f).dps(10f).build());
        game.fighterWing("talon_wing", TestVariant.variant().hullVariantId("talon_Interceptor").hullSpec(TestHullSpec.of(HullSize.FIGHTER))
                .weapon("gun", fighterGun).build());
        game.variants(TestVariant.variant().hullVariantId("lasher_CS").hullSpec(TestHullSpec.of(HullSize.FRIGATE))
                .weapon("left", rangedSmall("short", 300f)).build());

        assertEquals(0.5f, score("short", NpcWeaponAxis.RANGE), TOLERANCE);
        assertEquals(1f, score("long", NpcWeaponAxis.RANGE), TOLERANCE);
        assertEquals(1f, score("fighter_gun", NpcWeaponAxis.RANGE), TOLERANCE);
        assertEquals(1f, score("system_gun", NpcWeaponAxis.RANGE), TOLERANCE);
        assertEquals(1f, score("omega_gun", NpcWeaponAxis.RANGE), TOLERANCE);
        assertEquals(1f, score("restricted_gun", NpcWeaponAxis.RANGE), TOLERANCE);
        assertEquals(0.75f, score("mid_omega_gun", NpcWeaponAxis.RANGE), TOLERANCE);
        assertTrue(score("contact_gun", NpcWeaponAxis.RANGE) > 0f);
        assertEquals(Set.of("fighter_gun"), NpcFighterOnlyWeapons.of(game.settings()));
    }

    @Test
    void aWeaponShipsAlsoFitIsNotFighterOnly() {
        WeaponSpecAPI sharedGun = rangedSmall("shared_gun", 500f);
        game.weapons(sharedGun);
        game.fighterWing("broadsword_wing", TestVariant.variant().hullVariantId("broadsword_Fighter").hullSpec(TestHullSpec.of(HullSize.FIGHTER))
                .weapon("gun", sharedGun).build());
        game.variants(TestVariant.variant().hullVariantId("wolf_CS").hullSpec(TestHullSpec.of(HullSize.FRIGATE)).weapon("gun", sharedGun).build());

        assertEquals(Set.of(), NpcFighterOnlyWeapons.of(game.settings()));
    }

    @Test
    void missilesHaveNoGunReachSoTheLongestGunTopsRange() {
        fitVanillaSamples();

        assertEquals(0f, score("harpoon", NpcWeaponAxis.RANGE));
        assertEquals(0f, score("sabotpod", NpcWeaponAxis.RANGE));
        assertEquals(1f, score("taclaser", NpcWeaponAxis.RANGE), TOLERANCE);
        assertTrue(score("ionbeam", NpcWeaponAxis.RANGE) > score("heavyac", NpcWeaponAxis.RANGE));
    }

    @Test
    void submunitionsCrackArmourByEachHitButBurstByTheWholeVolley() {
        game.weapons(TestWeaponSpec.weapon("mirv").type(WeaponType.MISSILE).damageType(DamageType.HIGH_EXPLOSIVE).hints(AIHints.GUIDED_POOR)
                        .ammo(10, 0f).mirv(100f, 10).damagePerShot(1000f).dps(1000f).build(),
                TestWeaponSpec.weapon("torpedo").type(WeaponType.MISSILE).damageType(DamageType.HIGH_EXPLOSIVE).hints(AIHints.GUIDED_POOR)
                        .ammo(10, 0f).missile(800f).damagePerShot(800f).dps(800f).build(),
                TestWeaponSpec.weapon("linked_rockets").type(WeaponType.MISSILE).damageType(DamageType.HIGH_EXPLOSIVE).ammo(10, 0f)
                        .missile(200f).damagePerShot(1000f).dps(1000f).build());

        assertTrue(score("torpedo", NpcWeaponAxis.ARMOUR_CRACKING) > score("mirv", NpcWeaponAxis.ARMOUR_CRACKING));
        assertTrue(score("torpedo", NpcWeaponAxis.ARMOUR_CRACKING) > score("linked_rockets", NpcWeaponAxis.ARMOUR_CRACKING));
        assertTrue(score("torpedo", NpcWeaponAxis.STRIKE) > score("mirv", NpcWeaponAxis.STRIKE));
        assertTrue(score("mirv", NpcWeaponAxis.BURST) > score("torpedo", NpcWeaponAxis.BURST));
    }

    @Test
    void aWeaponWithOnlyEmpReadsItsEmpPerShot() {
        game.weapons(TestWeaponSpec.weapon("emp_only").type(WeaponType.ENERGY).damageType(DamageType.ENERGY).emp(300f, Float.NaN)
                        .rateOfFire(0.5f).fluxPerDamage(0f).build(),
                TestWeaponSpec.weapon("ion").type(WeaponType.ENERGY).damageType(DamageType.ENERGY).damagePerShot(20f).dps(20f).emp(100f, 100f)
                        .fluxPerDamage(1f).build());

        assertTrue(score("emp_only", NpcWeaponAxis.DISABLE) > 0f);
        assertTrue(score("ion", NpcWeaponAxis.DISABLE) > 0f);
    }

    @Test
    void overridesReplaceTheAxesAndFamilyTheyName() throws Exception {
        fitVanillaSamples();
        TestCsv.serve(game.settings(), NpcWeaponOverrides.WEAPON_COLUMN, NpcWeaponOverrides.DATA_PATH, new JSONArray("["
                + "{\"weapon\": \"gravitonbeam\", \"shield_pressure\": \"0.9\", \"disable\": \"0.2\"},"
                + "{\"weapon\": \"harpoon\", \"family\": \"ballistic\"},"
                + "{\"weapon\": \"vulcan\", \"family\": \"laser\", \"point_defense\": \"2\"}]"));
        NpcWeaponOverrides.load();

        NpcWeaponProfile graviton = NpcWeaponProfiles.of("gravitonbeam");
        assertEquals(0.9f, graviton.score(NpcWeaponAxis.SHIELD_PRESSURE), TOLERANCE);
        assertEquals(0.2f, graviton.score(NpcWeaponAxis.DISABLE), TOLERANCE);
        assertTrue(graviton.score(NpcWeaponAxis.SUSTAIN) > 0f);
        assertEquals(NpcWeaponFamily.BALLISTIC, NpcWeaponProfiles.familyOf("harpoon"));
        assertEquals(NpcWeaponFamily.BALLISTIC, NpcWeaponProfiles.familyOf("vulcan"));
        assertEquals(1f, NpcWeaponProfiles.of("vulcan").score(NpcWeaponAxis.POINT_DEFENSE), TOLERANCE);
    }

    @Test
    void profilesAreComputedOnceUntilTheCacheIsCleared() {
        fitVanillaSamples();

        assertNotNull(NpcWeaponProfiles.of("vulcan"));
        assertNotNull(NpcWeaponProfiles.of("harpoon"));
        verify(game.settings(), times(1)).getAllWeaponSpecs();

        NpcWeaponProfiles.clearCache();
        assertNotNull(NpcWeaponProfiles.of("vulcan"));
        verify(game.settings(), times(2)).getAllWeaponSpecs();
    }

    @Test
    void loadoutWeighsEachFittedWeaponByItsMountSize() {
        fitVanillaSamples();
        ShipVariantAPI variant = TestVariant.variant().weapon("small", tacticalLaser()).weapon("medium", gravitonBeam())
                .weapon("medium_missile", sabotPod()).build();
        NpcWeaponProfile tactical = NpcWeaponProfiles.of("taclaser");
        NpcWeaponProfile graviton = NpcWeaponProfiles.of("gravitonbeam");
        NpcWeaponProfile sabot = NpcWeaponProfiles.of("sabotpod");

        NpcLoadoutProfile whole = NpcWeaponProfiles.loadoutOf(variant);
        NpcLoadoutProfile beams = NpcWeaponProfiles.loadoutOf(variant, profile -> profile.family() == NpcWeaponFamily.BEAM);

        float expectedRange = (tactical.score(NpcWeaponAxis.RANGE) + 2f * graviton.score(NpcWeaponAxis.RANGE)
                + 2f * sabot.score(NpcWeaponAxis.RANGE)) / 5f;
        assertEquals(expectedRange, whole.profile().score(NpcWeaponAxis.RANGE), TOLERANCE);
        assertEquals(5f, whole.totalMountWeight(), TOLERANCE);
        assertEquals(1f, whole.countedShare(), TOLERANCE);
        assertEquals(0.6f, beams.countedShare(), TOLERANCE);
        assertEquals((tactical.score(NpcWeaponAxis.SUSTAIN) + 2f * graviton.score(NpcWeaponAxis.SUSTAIN)) / 5f,
                beams.profile().score(NpcWeaponAxis.SUSTAIN), TOLERANCE);
        assertEquals((tactical.score(NpcWeaponAxis.BURST) + 2f * graviton.score(NpcWeaponAxis.BURST) + 2f * sabot.score(NpcWeaponAxis.BURST)) / 5f,
                whole.profile().score(NpcWeaponAxis.BURST), TOLERANCE);
    }

    @Test
    void unprofiledWeaponsLeaveTheLoadoutAlone() {
        WeaponSpecAPI decoration = TestWeaponSpec.weapon("decoration").type(WeaponType.DECORATIVE).build();
        game.weapons(vulcan(), decoration);
        ShipVariantAPI variant = TestVariant.variant().weapon("pd", vulcan()).weapon("odd", decoration).build();

        NpcLoadoutProfile loadout = NpcWeaponProfiles.loadoutOf(variant);

        assertEquals(1f, loadout.totalMountWeight(), TOLERANCE);
        assertEquals(NpcWeaponProfiles.of("vulcan").scores(), loadout.profile());
        assertEquals(NpcLoadoutProfile.NONE, NpcWeaponProfiles.loadoutOf(null));
    }

    @Test
    void modulesCombineIntoOneLoadout() {
        fitVanillaSamples();
        NpcLoadoutProfile parent = NpcWeaponProfiles.loadoutOf(TestVariant.variant().weapon("small", vulcan()).build());
        NpcLoadoutProfile module = NpcWeaponProfiles.loadoutOf(TestVariant.variant().weapon("medium", gravitonBeam()).build());

        NpcLoadoutProfile combined = parent.plus(module);

        assertEquals(3f, combined.totalMountWeight(), TOLERANCE);
        assertEquals(NpcWeaponProfiles.of("vulcan").score(NpcWeaponAxis.POINT_DEFENSE) / 3f,
                combined.profile().score(NpcWeaponAxis.POINT_DEFENSE), TOLERANCE);
    }

    @Test
    void aSpecThatCannotBeReadIsSkippedWithoutLosingTheOthers() {
        WeaponSpecAPI broken = TestWeaponSpec.weapon("broken").range(800f).dps(10f).build();
        when(broken.getDerivedStats()).thenThrow(new IllegalStateException("modded spec"));
        game.weapons(rangedSmall("short", 300f), broken);

        assertNull(NpcWeaponProfiles.of("broken"));
        assertNotNull(NpcWeaponProfiles.of("short"));
    }

    @Test
    void percentilesRankAmongNonZeroValuesOnly() {
        assertEquals(0f, NpcWeaponProfiler.percentile(0f, new float[]{1f, 2f}));
        assertEquals(1f, NpcWeaponProfiler.percentile(1f, new float[0]));
        assertEquals(1f, NpcWeaponProfiler.percentile(1f, new float[]{1f}));
        assertEquals(0.25f, NpcWeaponProfiler.percentile(1f, new float[]{1f, 2f, 3f, 4f}), TOLERANCE);
        assertEquals(1f, NpcWeaponProfiler.percentile(9f, new float[]{1f, 2f, 3f, 4f}), TOLERANCE);
        assertEquals(0.625f, NpcWeaponProfiler.percentile(2.5f, new float[]{1f, 2f, 3f, 4f}), TOLERANCE);
    }
}
