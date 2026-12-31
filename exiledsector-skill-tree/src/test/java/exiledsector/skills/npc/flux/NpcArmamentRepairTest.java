package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.weapon.NpcArmamentRules;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.skills.npc.weapon.NpcWeaponCaps;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
import exiledsector.skills.npc.weapon.NpcSlotArmament;
import exiledsector.skills.npc.weapon.NpcWeaponRange;
import exiledsector.skills.npc.weapon.NpcWeaponRule;
import exiledsector.skills.npc.weapon.NpcWeaponRules;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static exiledsector.skills.npc.flux.NpcFluxWeapons.slot;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcArmamentRepairTest {

    private static final String BALLISTIC_FIRST = "BAL_1";
    private static final String BALLISTIC_SECOND = "BAL_2";
    private static final String BALLISTIC_THIRD = "BAL_3";
    private static final String HYBRID_FIRST = "HYB_1";
    private static final String HYBRID_SECOND = "HYB_2";
    private static final int SPARE_ORDNANCE = 30;

    @RegisterExtension
    final TestGame game = new TestGame();

    private final NpcFluxWeapons weapons = new NpcFluxWeapons();
    private final WeaponSpecAPI shortCannon = NpcFluxWeapons.categorised(TestWeaponSpec.weapon("shortcannon").size(WeaponSize.MEDIUM).damageType(DamageType.KINETIC).range(400f)
            .damagePerShot(100f).dps(100f).fluxPerDamage(0.5f).ordnancePoints(10f), "kinetic10");
    private final WeaponSpecAPI shortMortar = NpcFluxWeapons.categorised(TestWeaponSpec.weapon("shortmortar").size(WeaponSize.MEDIUM)
            .damageType(DamageType.HIGH_EXPLOSIVE).range(400f).damagePerShot(400f).dps(40f).fluxPerDamage(0.8f).ordnancePoints(8f), "he8");
    private final WeaponSpecAPI heavyMissile = NpcFluxWeapons.categorised(TestWeaponSpec.weapon("heavymissile").size(WeaponSize.MEDIUM)
            .type(WeaponType.MISSILE).damageType(DamageType.HIGH_EXPLOSIVE).missile(1500f).range(1500f).ammo(2, 0f).damagePerShot(1500f)
            .ordnancePoints(10f), "missile10");

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, ProjectFiles.csvRows(NpcJobs.DATA_PATH));
        NpcJobs.load();
        List<WeaponSpecAPI> known = new ArrayList<>(weapons.all());
        known.add(shortCannon);
        known.add(heavyMissile);
        known.add(shortMortar);
        game.weapons(known.toArray(new WeaponSpecAPI[0]));
    }

    private static ShipVariantAPI ship(Map<String, WeaponSpecAPI> weaponsBySlot) {
        int weaponOrdnance = weaponsBySlot.values().stream().mapToInt(weapon -> Math.round(weapon.getOrdnancePointCost(null, null))).sum();
        TestVariant variant = TestVariant.variant().hullSpec(TestHullSpec.hullSpec().hullSize(HullSize.DESTROYER)
                .ordnancePoints(weaponOrdnance + SPARE_ORDNANCE).weaponSlots(
                        slot(BALLISTIC_FIRST, WeaponType.BALLISTIC, WeaponSize.MEDIUM, 30f, 0f),
                        slot(BALLISTIC_SECOND, WeaponType.BALLISTIC, WeaponSize.MEDIUM, 20f, 0f),
                        slot(BALLISTIC_THIRD, WeaponType.BALLISTIC, WeaponSize.MEDIUM, 10f, 0f),
                        slot(HYBRID_FIRST, WeaponType.HYBRID, WeaponSize.MEDIUM, 0f, 0f),
                        slot(HYBRID_SECOND, WeaponType.HYBRID, WeaponSize.MEDIUM, -10f, 0f)).build());
        weaponsBySlot.forEach(variant::weapon);
        return variant.build();
    }

    private static Set<NpcArmamentRules.Rule> repair(ShipVariantAPI variant, String jobId, WeaponSpecAPI... palette) {
        Set<NpcWeaponFamily> focus = Set.of(NpcWeaponFamily.BALLISTIC);
        NpcFluxJudge judge = NpcFluxJudge.of(jobId, NpcWeaponProfiles.fittedWeaponIds(variant), focus, NpcBuildQuality.FACTION, false);
        NpcArmamentRules rules = NpcArmamentRules.of(focus, jobId, NpcWeaponRange.UNMODIFIED);
        NpcArmamentRepair.Setup setup = new NpcArmamentRepair.Setup(judge, new NpcFluxWeapons.HullOrdnance(), List.of(palette), Set.of(), rules,
                false);
        return new NpcArmamentRepair(variant, NpcFluxUnit.of(variant, true), setup).repair();
    }

    private static Set<NpcArmamentRules.Rule> repairForRules(ShipVariantAPI variant, List<String> ruleTexts, WeaponSpecAPI... palette) {
        Set<NpcWeaponFamily> groups = Set.of(NpcWeaponFamily.BALLISTIC);
        NpcFluxJudge judge = NpcFluxJudge.of("line", NpcWeaponProfiles.fittedWeaponIds(variant), groups, NpcBuildQuality.FACTION, false);
        NpcSlotArmament armament = new NpcSlotArmament(groups, Set.of(), Set.of(), 0f, Float.MAX_VALUE,
                new NpcWeaponRules(ruleTexts.stream().map(NpcWeaponRule::parse).toList()));
        NpcArmamentRules rules = NpcArmamentRules.forSlot(groups, armament, NpcWeaponRange.UNMODIFIED, NpcArmamentRules.ShipFacts.GUNSHIP);
        NpcArmamentRepair.Setup setup = new NpcArmamentRepair.Setup(judge, new NpcFluxWeapons.HullOrdnance(), List.of(palette), Set.of(), rules, false);
        return new NpcArmamentRepair(variant, NpcFluxUnit.of(variant, true), setup).repair();
    }

    @Test
    void aBuildaroundThatAsksForPointDefenseIsOfferedPointDefenseWeapons() {
        ShipVariantAPI variant = ship(Map.of(BALLISTIC_FIRST, weapons.autocannon, HYBRID_FIRST, weapons.autocannon, HYBRID_SECOND, weapons.autocannon));

        Set<NpcArmamentRules.Rule> broken = repairForRules(variant, List.of("point_defense>=0.2"), weapons.autocannon, weapons.pointDefenseLaser);

        assertFalse(broken.contains(NpcArmamentRules.Rule.BUILDAROUND), NpcArmamentRules.fittedWeapons(variant).toString());
        assertTrue(NpcArmamentRules.fittedWeapons(variant).contains(weapons.pointDefenseLaser));
    }

    @Test
    void aGunOutsideTheRangeSpreadIsSwappedForOneInsideIt() {
        ShipVariantAPI variant = ship(Map.of(BALLISTIC_FIRST, weapons.autocannon, BALLISTIC_SECOND, weapons.autocannon,
                BALLISTIC_THIRD, weapons.heavyMauler, HYBRID_FIRST, shortCannon));

        Set<NpcArmamentRules.Rule> broken = repair(variant, "escort", weapons.autocannon, weapons.heavyMauler);

        assertEquals(Set.of(), broken);
        assertEquals(weapons.autocannon.getWeaponId(), variant.getWeaponId(HYBRID_FIRST));
    }

    @Test
    void aLineShipWithOnlyShieldPressureTakesAnArmourCracker() {
        ShipVariantAPI variant = ship(Map.of(BALLISTIC_FIRST, weapons.autocannon, BALLISTIC_SECOND, weapons.autocannon,
                BALLISTIC_THIRD, weapons.autocannon));

        Set<NpcArmamentRules.Rule> broken = repair(variant, "line", weapons.autocannon, weapons.heavyMauler);

        assertEquals(Set.of(), broken);
        assertTrue(NpcArmamentRules.fittedWeapons(variant).contains(weapons.heavyMauler), NpcArmamentRules.fittedWeapons(variant).toString());
    }

    @Test
    void anAnchorWhoseArmourCrackersAreMissilesKeepsItsFit() {
        ShipVariantAPI variant = ship(Map.of(BALLISTIC_FIRST, weapons.autocannon, BALLISTIC_SECOND, weapons.autocannon,
                HYBRID_FIRST, heavyMissile, HYBRID_SECOND, heavyMissile));

        Set<NpcArmamentRules.Rule> broken = repair(variant, "anchor", weapons.autocannon, weapons.heavyMauler);

        assertEquals(Set.of(), broken);
        assertEquals(List.of(weapons.autocannon, weapons.autocannon, heavyMissile, heavyMissile), NpcArmamentRules.fittedWeapons(variant));
    }

    @Test
    void anEscortWithShieldPressureNeedsNoArmourCracker() {
        ShipVariantAPI variant = ship(Map.of(BALLISTIC_FIRST, weapons.autocannon, BALLISTIC_SECOND, weapons.autocannon,
                HYBRID_FIRST, weapons.pointDefenseLaser));

        Set<NpcArmamentRules.Rule> broken = repair(variant, "escort", weapons.autocannon, weapons.heavyMauler);

        assertEquals(Set.of(), broken);
        assertEquals(List.of(weapons.autocannon, weapons.autocannon, weapons.pointDefenseLaser), NpcArmamentRules.fittedWeapons(variant));
    }

    @Test
    void anArmourCrackerOutsideTheRangeWindowIsFittedEvenThoughItWidensTheRangeSpread() {
        ShipVariantAPI variant = ship(Map.of(BALLISTIC_FIRST, weapons.autocannon, BALLISTIC_SECOND, weapons.autocannon));

        Set<NpcArmamentRules.Rule> broken = repair(variant, "anchor", weapons.autocannon, shortMortar);

        assertEquals(Set.of(NpcArmamentRules.Rule.RANGE_SPREAD), broken);
        List<WeaponSpecAPI> fitted = NpcArmamentRules.fittedWeapons(variant);
        assertTrue(fitted.contains(weapons.autocannon) && fitted.contains(shortMortar), fitted.toString());
    }

    @Test
    void aPointDefenseEscortWithoutAntiShipGunsKeepsItsFit() {
        ShipVariantAPI variant = ship(Map.of(HYBRID_FIRST, weapons.pointDefenseLaser, HYBRID_SECOND, weapons.pointDefenseLaser));

        Set<NpcArmamentRules.Rule> broken = repair(variant, "escort", weapons.autocannon, weapons.heavyMauler);

        assertEquals(Set.of(), broken);
        assertEquals(List.of(weapons.pointDefenseLaser, weapons.pointDefenseLaser), NpcArmamentRules.fittedWeapons(variant));
    }

    @Test
    void offFocusGunsGiveWayToFocusGunsUntilTheMainFamilyHoldsItsShare() {
        ShipVariantAPI variant = ship(Map.of(BALLISTIC_FIRST, weapons.autocannon, HYBRID_FIRST, weapons.tacticalBeam,
                HYBRID_SECOND, weapons.tacticalBeam));

        Set<NpcArmamentRules.Rule> broken = repair(variant, "escort", weapons.autocannon, weapons.tacticalBeam);

        assertEquals(Set.of(), broken);
        assertTrue(NpcArmamentRules.fittedWeapons(variant).stream().filter(weapon -> weapon == weapons.autocannon).count() >= 2,
                NpcArmamentRules.fittedWeapons(variant).toString());
    }

    @Test
    void aLineShipThatCannotCarryBothKeepsFluxPressureOverArmourCracking() {
        ShipVariantAPI variant = ship(Map.of(BALLISTIC_FIRST, shortMortar));

        Set<NpcArmamentRules.Rule> broken = repair(variant, "line", weapons.autocannon, shortMortar);

        assertEquals(Set.of(NpcArmamentRules.Rule.DAMAGE_MIX), broken);
        assertEquals(List.of(weapons.autocannon), NpcArmamentRules.fittedWeapons(variant));
    }

    @Test
    void copiesOfACappedWeaponPastItsCapAreSwappedForTheNextBestGun() throws Exception {
        assertEquals(List.of(), NpcWeaponCaps.register(new JSONArray("[{\"weapon\": \"" + weapons.autocannon.getWeaponId() + "\", \"max_per_ship\": \"3\"}]")));
        ShipVariantAPI variant = ship(Map.of(BALLISTIC_FIRST, weapons.autocannon, BALLISTIC_SECOND, weapons.autocannon,
                BALLISTIC_THIRD, weapons.autocannon, HYBRID_FIRST, weapons.autocannon, HYBRID_SECOND, weapons.autocannon));

        repair(variant, "escort", weapons.autocannon, weapons.heavyMauler);

        List<WeaponSpecAPI> fitted = NpcArmamentRules.fittedWeapons(variant);
        assertEquals(3, fitted.stream().filter(weapon -> weapon == weapons.autocannon).count(), fitted.toString());
        assertEquals(5, fitted.size(), fitted.toString());
    }

    @Test
    void aRepairSwapNeverTakesAWeaponPastItsCap() throws Exception {
        assertEquals(List.of(), NpcWeaponCaps.register(new JSONArray("[{\"weapon\": \"" + weapons.autocannon.getWeaponId() + "\", \"max_per_ship\": \"2\"}]")));
        ShipVariantAPI variant = ship(Map.of(BALLISTIC_FIRST, weapons.autocannon, BALLISTIC_SECOND, weapons.autocannon,
                BALLISTIC_THIRD, weapons.heavyMauler, HYBRID_FIRST, shortCannon));

        repair(variant, "escort", weapons.autocannon, weapons.heavyMauler);

        assertEquals(2, NpcArmamentRules.fittedWeapons(variant).stream().filter(weapon -> weapon == weapons.autocannon).count());
    }
}
