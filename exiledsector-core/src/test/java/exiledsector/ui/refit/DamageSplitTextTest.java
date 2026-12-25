package exiledsector.ui.refit;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.skills.skilleffect.damage.DamageMix;
import exiledsector.skills.skilleffect.damage.DamageMixPreview;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.awt.Color;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DamageSplitTextTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void giveEachSettingsColourItsOwnValue() {
        when(game.settings().getColor(anyString())).thenAnswer(call -> new Color(call.<String>getArgument(0).hashCode()));
    }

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

        List<StatGrid.StatRow> rows = DamageSplitText.rows(spec, halfToEmp(spec, 50f, 0f), 1f,
                Map.of("Damage", "50 (47)", "D/s (sustained)", "1000 (940) (500 (470))"));

        assertEquals(List.of("Kinetic damage: 50 (25)", "EMP damage: 0 (25)", "Kinetic D/s (sustained): 1000 (500) (500 (250))",
                "EMP D/s (sustained): 0 (500) (0 (250))"), shown(rows));
    }

    @Test
    void lowerChangedValuesAreRedAndHigherOnesGreen() {
        WeaponSpecAPI spec = stormNeedler();

        List<StatGrid.StatRow> rows = DamageSplitText.rows(spec, halfToEmp(spec, 50f, 0f), 1f, Map.of("Damage", "50"));

        assertNotEquals(Misc.getPositiveHighlightColor(), Misc.getNegativeHighlightColor());
        assertEquals(List.of(new StatGrid.Highlight("(25)", Misc.getNegativeHighlightColor())), rows.get(0).highlights());
        assertEquals(List.of(new StatGrid.Highlight("(25)", Misc.getPositiveHighlightColor())), rows.get(1).highlights());
    }

    @Test
    void fireRateRaisesOnlyTheChangedDps() {
        WeaponSpecAPI spec = stormNeedler();

        List<StatGrid.StatRow> rows = DamageSplitText.rows(spec, halfToEmp(spec, 50f, 0f), 1.2f, Map.of("Damage / second (sustained)", "1000"));

        assertEquals(List.of("Kinetic D/s (sustained): 1000 (600) (500 (300))", "EMP D/s (sustained): 0 (600) (0 (300))"), shown(rows));
    }

    @Test
    void anUnchangedValueShowsNoBracket() {
        WeaponSpecAPI spec = ionCannon();
        DamageMixPreview preview = new DamageMixPreview(DamageType.ENERGY, 100f, 200f);
        preview.convert(DamageType.ENERGY, DamageType.KINETIC, 0.5f);

        List<StatGrid.StatRow> rows = DamageSplitText.rows(spec, preview.mix(1f, 1f), 1f, Map.of("Damage", "100"));

        assertEquals(List.of("Energy damage: 100 (50)", "Kinetic damage: 0 (50)", "EMP damage: 200"), shown(rows));
        assertEquals(List.of(), rows.get(2).highlights());
    }

    @Test
    void aWeaponsOwnEmpJoinsTheConvertedEmp() {
        WeaponSpecAPI spec = ionCannon();

        List<StatGrid.StatRow> rows = DamageSplitText.rows(spec, halfToEmp(spec, 100f, 200f), 1f, Map.of("Damage", "100", "EMP damage", "200"));

        assertEquals(List.of("Energy damage: 100 (50)", "EMP damage: 200 (250)"), shown(rows));
    }

    @Test
    void anotherDamageTypeKeepsTheShotCount() {
        WeaponSpecAPI spec = stormNeedler();
        DamageMixPreview preview = new DamageMixPreview(DamageType.KINETIC, 50f, 0f);
        preview.convert(DamageType.KINETIC, DamageType.HIGH_EXPLOSIVE, 0.4f);

        List<StatGrid.StatRow> rows = DamageSplitText.rows(spec, preview.mix(1f, 1f), 1f, Map.of("Damage", "50x3"));

        assertEquals(List.of("Kinetic damage: 50 (30) x3", "High Explosive damage: 0 (20) x3"), shown(rows));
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
        assertEquals(List.of("Kinetic D/s: 1000 (500)", "EMP D/s: 0 (500)"), shown(DamageSplitText.rows(spec, halfToEmp(spec, 50f, 0f), 1f, shownValues)));
    }

    private static List<String> shown(List<StatGrid.StatRow> rows) {
        return rows.stream().map(row -> row.name() + ": " + row.value()).toList();
    }
}
