package exiledsector.ui.refit;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.skilleffect.DamageMix;
import exiledsector.skills.skilleffect.DamageMixPreview;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DamageSplitTextTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static WeaponSpecAPI stormNeedler() {
        return TestWeaponSpec.weapon("storm_needler").type(WeaponType.BALLISTIC).size(WeaponSize.LARGE).damageType(DamageType.KINETIC)
                .damagePerShot(50f).dps(1000f).sustainedDps(500f).build();
    }

    private static WeaponSpecAPI ionCannon() {
        return TestWeaponSpec.weapon("ioncannon").type(WeaponType.ENERGY).size(WeaponSize.MEDIUM).damageType(DamageType.ENERGY)
                .damagePerShot(100f).emp(200f, 0f).dps(100f).sustainedDps(100f).build();
    }

    private static WeaponSpecAPI phaseLance() {
        return TestWeaponSpec.weapon("phasebeam").type(WeaponType.ENERGY).size(WeaponSize.MEDIUM).damageType(DamageType.ENERGY).beam()
                .dps(500f).sustainedDps(500f).build();
    }

    private static DamageMix halfToEmp(WeaponSpecAPI spec, float damage, float emp) {
        DamageMixPreview preview = new DamageMixPreview(spec.getDamageType(), damage, emp);
        preview.convertToEmp(null, 0.5f);
        return preview.mix(1f, 1f);
    }

    @Test
    void aWeaponWithoutConversionKeepsItsRows() {
        WeaponSpecAPI spec = stormNeedler();

        assertFalse(DamageSplitText.converts(spec, new DamageMixPreview(DamageType.KINETIC, 50f, 0f).mix(1f, 1f)));
        assertTrue(DamageSplitText.converts(spec, halfToEmp(spec, 50f, 0f)));
    }

    @Test
    void eachDamageTypeGetsItsOwnDamageAndDpsRow() {
        WeaponSpecAPI spec = stormNeedler();

        List<StatGrid.StatRow> rows = DamageSplitText.rows(spec, halfToEmp(spec, 50f, 0f),
                Map.of("Damage", "50 (47)", "D/s (sustained)", "1000 (940) (500 (470))"));

        assertEquals(List.of(new StatGrid.StatRow("Kinetic damage", "25"), new StatGrid.StatRow("EMP damage", "25"),
                new StatGrid.StatRow("Kinetic D/s (sustained)", "500 (250)"), new StatGrid.StatRow("EMP D/s (sustained)", "500 (250)")), rows);
    }

    @Test
    void aWeaponsOwnEmpJoinsTheConvertedEmp() {
        WeaponSpecAPI spec = ionCannon();

        List<StatGrid.StatRow> rows = DamageSplitText.rows(spec, halfToEmp(spec, 100f, 200f), Map.of("Damage", "100", "EMP damage", "200"));

        assertEquals(List.of(new StatGrid.StatRow("Energy damage", "50"), new StatGrid.StatRow("EMP damage", "250")), rows);
    }

    @Test
    void anotherDamageTypeKeepsTheShotCount() {
        WeaponSpecAPI spec = stormNeedler();
        DamageMixPreview preview = new DamageMixPreview(DamageType.KINETIC, 50f, 0f);
        preview.convert(DamageType.KINETIC, DamageType.HIGH_EXPLOSIVE, 0.4f);

        List<StatGrid.StatRow> rows = DamageSplitText.rows(spec, preview.mix(1f, 1f), Map.of("Damage", "50x3"));

        assertEquals(List.of(new StatGrid.StatRow("Kinetic damage", "30 x3"), new StatGrid.StatRow("High Explosive damage", "20 x3")), rows);
    }

    @Test
    void projectilesDealHardFluxAndBeamsSoftFluxOnly() {
        WeaponSpecAPI needler = stormNeedler();
        WeaponSpecAPI beam = phaseLance();

        assertEquals(new StatGrid.StatRow("Flux type", "Hard flux"), DamageSplitText.fluxTypeRow(needler, halfToEmp(needler, 50f, 0f)));
        assertEquals("Soft flux only", DamageSplitText.fluxTypeRow(beam, halfToEmp(beam, 500f, 0f)).value());
    }

    @Test
    void aBeamDealingSomeHardFluxShowsBothShares() {
        WeaponSpecAPI beam = phaseLance();
        DamageMixPreview preview = new DamageMixPreview(DamageType.ENERGY, 500f, 0f);
        preview.addBeamHardFlux(40f);
        DamageMix mix = preview.mix(1f, 1f);

        assertTrue(DamageSplitText.changesDamage(beam, mix));
        assertEquals("40% hard flux, 60% soft flux", DamageSplitText.fluxTypeRow(beam, mix).value());
    }

    @Test
    void aWeaponConvertedWhollyToEmpDealsEmpOnly() {
        WeaponSpecAPI spec = stormNeedler();
        DamageMixPreview preview = new DamageMixPreview(DamageType.KINETIC, 50f, 0f);
        preview.convertToEmp(null, 1f);

        assertEquals("EMP only", DamageSplitText.fluxTypeRow(spec, preview.mix(1f, 1f)).value());
    }

    @Test
    void specialDamageStaysAsShown() {
        WeaponSpecAPI spec = stormNeedler();
        Map<String, String> shownValues = Map.of("Damage", "Special", "Damage / second", "1000");

        assertFalse(DamageSplitText.replacedRows(shownValues).contains("Damage"));
        assertEquals(List.of(new StatGrid.StatRow("Kinetic D/s", "500"), new StatGrid.StatRow("EMP D/s", "500")),
                DamageSplitText.rows(spec, halfToEmp(spec, 50f, 0f), shownValues).subList(0, 2));
    }
}
