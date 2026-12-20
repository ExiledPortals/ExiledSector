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
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
import exiledsector.skills.npc.weapon.NpcWeaponRange;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static exiledsector.skills.npc.flux.NpcFluxWeapons.slot;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
    private final WeaponSpecAPI shortCannon = NpcFluxWeapons.categorised(TestWeaponSpec.weapon("shortcannon").size(WeaponSize.MEDIUM).damageType(DamageType.HIGH_EXPLOSIVE).range(400f)
            .damagePerShot(100f).dps(100f).fluxPerDamage(0.5f).ordnancePoints(10f), "kinetic10");

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, ProjectFiles.csvRows(NpcJobs.DATA_PATH));
        NpcJobs.load();
        List<WeaponSpecAPI> known = new ArrayList<>(weapons.all());
        known.add(shortCannon);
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
    void offFocusGunsGiveWayToFocusGunsUntilTheMainFamilyHoldsItsShare() {
        ShipVariantAPI variant = ship(Map.of(BALLISTIC_FIRST, weapons.autocannon, HYBRID_FIRST, weapons.tacticalBeam,
                HYBRID_SECOND, weapons.tacticalBeam));

        Set<NpcArmamentRules.Rule> broken = repair(variant, "escort", weapons.autocannon, weapons.tacticalBeam);

        assertEquals(Set.of(), broken);
        assertTrue(NpcArmamentRules.fittedWeapons(variant).stream().filter(weapon -> weapon == weapons.autocannon).count() >= 2,
                NpcArmamentRules.fittedWeapons(variant).toString());
    }
}
