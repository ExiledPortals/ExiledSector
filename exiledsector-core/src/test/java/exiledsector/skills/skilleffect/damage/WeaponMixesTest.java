package exiledsector.skills.skilleffect.damage;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestWeaponSlot;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WeaponMixesTest {

    private static final float TOLERANCE = 1e-3f;
    private static final String SMALL_ENERGY_TO_EMP_FLAG = "exiledSector_damageConversion_smallEnergyMountDamageToEmp";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static WeaponSpecAPI pulseLaser() {
        return TestWeaponSpec.weapon("pulselaser").type(WeaponType.ENERGY).size(WeaponSize.SMALL).damageType(DamageType.ENERGY)
                .damagePerShot(100f).emp(20f, 0f).build();
    }

    private static WeaponSpecAPI lightAutocannon() {
        return TestWeaponSpec.weapon("lightac").type(WeaponType.BALLISTIC).size(WeaponSize.SMALL).damageType(DamageType.KINETIC)
                .damagePerShot(50f).build();
    }

    private static WeaponSlotAPI smallEnergySlot() {
        return TestWeaponSlot.slot("WS0001").type(WeaponType.ENERGY).size(WeaponSize.SMALL).build();
    }

    private static DamageMix mixOf(MutableShipStatsAPI shipStats, WeaponSpecAPI spec, WeaponSlotAPI slot, List<WeaponMixSource> sources) {
        return WeaponMixes.of(new WeaponMixContext(shipStats, spec, slot), sources);
    }

    @Test
    void withoutAShipTheMixIsTheWeaponsOwnDamage() {
        DamageMix mix = mixOf(null, pulseLaser(), smallEnergySlot(), List.of());

        assertEquals(100f, mix.damage(DamageType.ENERGY), TOLERANCE);
        assertEquals(20f, mix.emp(), TOLERANCE);
        assertEquals(100f, mix.totalDamage(), TOLERANCE);
    }

    @Test
    void aBeamMixesItsDamageAndEmpPerSecond() {
        WeaponSpecAPI ionBeam = TestWeaponSpec.weapon("ionbeam").type(WeaponType.ENERGY).size(WeaponSize.MEDIUM).damageType(DamageType.ENERGY)
                .beam().dps(50f).emp(0f, 300f).build();

        DamageMix mix = mixOf(null, ionBeam, smallEnergySlot(), List.of());

        assertEquals(50f, mix.damage(DamageType.ENERGY), TOLERANCE);
        assertEquals(300f, mix.emp(), TOLERANCE);
    }

    @Test
    void aNodeConversionMovesTheDamageItCovers() {
        MutableShipStatsAPI shipStats = TestStats.create();
        shipStats.getDynamic().getMod(SMALL_ENERGY_TO_EMP_FLAG).modifyFlat("test", 1f);

        DamageMix mix = mixOf(shipStats, pulseLaser(), smallEnergySlot(), List.of());

        assertEquals(0f, mix.damage(DamageType.ENERGY), TOLERANCE);
        assertEquals(120f, mix.emp(), TOLERANCE);
    }

    @Test
    void aConversionForAnotherMountLeavesTheDamageAlone() {
        MutableShipStatsAPI shipStats = TestStats.create();
        shipStats.getDynamic().getMod(SMALL_ENERGY_TO_EMP_FLAG).modifyFlat("test", 1f);
        WeaponSlotAPI ballisticSlot = TestWeaponSlot.slot("WS0002").type(WeaponType.BALLISTIC).size(WeaponSize.SMALL).build();

        DamageMix mix = mixOf(shipStats, lightAutocannon(), ballisticSlot, List.of());

        assertEquals(50f, mix.damage(DamageType.KINETIC), TOLERANCE);
        assertEquals(0f, mix.emp(), TOLERANCE);
    }

    @Test
    void increasedTypeDamageAndTheCategoryMultiplierBothCount() {
        MutableShipStatsAPI shipStats = TestStats.create();
        shipStats.getDynamic().getMod("exiledSector_kineticDamagePercent").modifyFlat("test", 50f);
        shipStats.getBallisticWeaponDamageMult().modifyPercent("test", 20f);

        DamageMix mix = mixOf(shipStats, lightAutocannon(), null, List.of());

        assertEquals(50f * 1.2f * (1.2f + 0.5f) / 1.2f, mix.damage(DamageType.KINETIC), TOLERANCE);
    }

    @Test
    void domainSourcesAddTheirConversions() {
        WeaponMixSource halfToFragmentation = (context, preview) -> preview.convert(null, DamageType.FRAGMENTATION, 0.5f);

        DamageMix mix = mixOf(null, lightAutocannon(), null, List.of(halfToFragmentation));

        assertEquals(25f, mix.damage(DamageType.KINETIC), TOLERANCE);
        assertEquals(25f, mix.damage(DamageType.FRAGMENTATION), TOLERANCE);
        assertEquals(0.5f, mix.share(DamageType.FRAGMENTATION), TOLERANCE);
    }

    @Test
    void gainedEmpComesOnTopOfTheDamage() {
        WeaponMixSource addedEmp = (context, preview) -> preview.gainEmp(0.3f);

        DamageMix mix = mixOf(null, lightAutocannon(), null, List.of(addedEmp));

        assertEquals(50f, mix.damage(DamageType.KINETIC), TOLERANCE);
        assertEquals(15f, mix.emp(), TOLERANCE);
    }
}
